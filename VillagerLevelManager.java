package com.server.professions.villager;

import com.cryptomorin.xseries.XEnchantment;
import com.cryptomorin.xseries.XMaterial;
import com.cryptomorin.xseries.XSound;
import com.server.professions.ProfessionPlugin;
import com.server.professions.profession.ProfessionType;
import io.papermc.paper.event.player.PlayerTradeEvent;
import lombok.RequiredArgsConstructor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.entity.ZombieVillager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.VillagerAcquireTradeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantInventory;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;

public final class VillagerLevelManager implements Listener {
    private static final long[] THRESHOLDS = {0, 100, 300, 650, 1100};
    private static final int[] VANILLA_THRESHOLDS = {0, 10, 70, 150, 250};
    private static final String[] DEFAULT_NAMES = {"Pradedantysis", "Mokinys", "Samdinys", "Ekspertas", "Meistras"};
    private final ProfessionPlugin plugin;
    private final NamespacedKey xpKey;
    private final NamespacedKey professionKey;
    private final NamespacedKey offersKey;
    private final NamespacedKey masterItemKey;
    private final Map<String, TradeBatch> pending = new HashMap<>();
    private final Map<String, List<VillagerOffer>> catalog = new HashMap<>();
    private YamlConfiguration config;
    private boolean scheduled;

    public VillagerLevelManager(ProfessionPlugin plugin) {
        this.plugin = plugin;
        xpKey = new NamespacedKey(plugin, "villager_trade_xp");
        professionKey = new NamespacedKey(plugin, "villager_catalog_profession");
        offersKey = new NamespacedKey(plugin, "villager_catalog_offers");
        masterItemKey = new NamespacedKey(plugin, "villager_master_item");
        reload();
    }

    public void reload() {
        flush();
        File file = new File(plugin.getDataFolder(), "villagers.yml");
        if (!file.exists()) plugin.saveResource("villagers.yml", false);
        YamlConfiguration loaded = new YamlConfiguration();
        try {
            loaded.load(file);
        } catch (Exception exception) {
            throw new IllegalStateException("Nepavyko perskaityti villagers.yml", exception);
        }
        boolean updated = false;
        boolean oldRequirements = true;
        for (int level = 1; level <= 5; level++) {
            if (loaded.getInt("merchant-level-required." + level, -1) != Math.max(1, (level - 1) * 20)) {
                oldRequirements = false;
                break;
            }
        }
        if (oldRequirements) {
            for (int level = 1; level <= 5; level++) {
                loaded.set("merchant-level-required." + level, Math.max(1, (level - 1) * 10));
            }
            updated = true;
        }
        String tomePath = "offers.LIBRARIAN.master_tome";
        if ("&6Bibliotekininko meistro tomas".equals(loaded.getString(tomePath + ".name"))) {
            loaded.set(tomePath + ".name", "&6Užburta knyga: Efektyvumas V + Patvarumas III");
            if (!loaded.contains(tomePath + ".lore")) {
                loaded.set(tomePath + ".lore", List.of("&7Efektyvumas V — greitesnis blokų kasimas.",
                        "&7Patvarumas III — įrankis lėčiau dėvisi.",
                        "&ePriekale sujunk knygą su tinkamu įrankiu."));
            }
            updated = true;
        }
        if (updated) {
            try {
                loaded.save(file);
            } catch (java.io.IOException exception) {
                throw new IllegalStateException("Nepavyko atnaujinti villagers.yml", exception);
            }
        }
        Map<String, List<VillagerOffer>> nextCatalog = new HashMap<>();
        ConfigurationSection professions = loaded.getConfigurationSection("offers");
        if (professions != null) {
            for (String profession : professions.getKeys(false)) {
                ConfigurationSection entries = professions.getConfigurationSection(profession);
                if (entries == null) continue;
                List<VillagerOffer> offers = new ArrayList<>();
                for (String id : entries.getKeys(false)) {
                    try {
                        if (id.contains(";")) throw new IllegalArgumentException("Pasiūlymo ID negali turėti ;");
                        ConfigurationSection section = entries.getConfigurationSection(id);
                        if (section == null) throw new IllegalArgumentException("Trūksta pasiūlymo aprašo");
                        int level = section.getInt("level", 1);
                        if (level < 1 || level > 5) throw new IllegalArgumentException("Lygis turi būti 1–5");
                        ItemStack result = item(section.getString("result", ""));
                        ItemMeta meta = result.getItemMeta();
                        if (meta != null) {
                            if (section.contains("name")) meta.setDisplayName(plugin.getMessageUtil().guiName(section.getString("name")));
                            if (section.contains("lore")) meta.setLore(plugin.getMessageUtil().guiLore(section.getStringList("lore")));
                            ConfigurationSection enchants = section.getConfigurationSection("enchants");
                            if (enchants != null) {
                                for (String enchant : enchants.getKeys(false)) {
                                    var matched = XEnchantment.matchXEnchantment(enchant)
                                            .orElseThrow(() -> new IllegalArgumentException("Nežinomas užbūrimas: " + enchant));
                                    int power = enchants.getInt(enchant, 1);
                                    if (power < 1 || power > matched.getEnchant().getMaxLevel()) {
                                        throw new IllegalArgumentException("Netinkamas užbūrimo lygis: " + enchant);
                                    }
                                    if (meta instanceof EnchantmentStorageMeta book) book.addStoredEnchant(matched.getEnchant(), power, false);
                                    else meta.addEnchant(matched.getEnchant(), power, false);
                                }
                            }
                            if (section.getBoolean("special", false)) {
                                meta.getPersistentDataContainer().set(masterItemKey, PersistentDataType.STRING, profession + ":" + id);
                            }
                            result.setItemMeta(meta);
                        }
                        MerchantRecipe recipe = new MerchantRecipe(result, 0, Math.max(1, section.getInt("uses", 12)), true, 0, 0.0F);
                        recipe.setIgnoreDiscounts(true);
                        List<String> costs = section.getStringList("cost");
                        if (costs.isEmpty() || costs.size() > 2) throw new IllegalArgumentException("Reikia 1 arba 2 ingredientų");
                        for (String cost : costs) recipe.addIngredient(item(cost));
                        offers.add(new VillagerOffer(id, level, recipe));
                    } catch (IllegalArgumentException exception) {
                        throw new IllegalStateException("Netinkamas villagers.yml pasiūlymas: " + profession + "." + id + ": " + exception.getMessage(), exception);
                    }
                }
                if (offers.stream().noneMatch(offer -> offer.getLevel() == 1)) {
                    throw new IllegalStateException("villagers.yml profesijai " + profession + " trūksta I lygio pasiūlymų");
                }
                nextCatalog.put(profession.toUpperCase(Locale.ROOT), offers);
            }
        }
        config = loaded;
        catalog.clear();
        catalog.putAll(nextCatalog);
    }

    private ItemStack item(String specification) {
        String[] parts = specification.split(":", 2);
        ItemStack item = XMaterial.matchXMaterial(parts[0].trim()).map(XMaterial::parseItem)
                .orElseThrow(() -> new IllegalArgumentException("Nežinomas daiktas: " + specification));
        int amount = parts.length > 1 ? Integer.parseInt(parts[1].trim()) : 1;
        if (amount < 1 || amount > item.getMaxStackSize()) throw new IllegalArgumentException("Netinkamas daiktų kiekis: " + specification);
        item.setAmount(amount);
        return item;
    }

    private boolean supported(Villager villager) {
        return config.getBoolean("enabled", true) && catalog.containsKey(villager.getProfession().getKey().getKey().toUpperCase(Locale.ROOT));
    }

    private long xp(Villager villager) {
        return Math.max(0L, villager.getPersistentDataContainer().getOrDefault(xpKey, PersistentDataType.LONG, 0L));
    }

    private int level(long experience) {
        int level = 1;
        while (level < 5 && experience >= THRESHOLDS[level]) level++;
        return level;
    }

    private void prepare(Villager villager) {
        if (!supported(villager)) return;
        PersistentDataContainer data = villager.getPersistentDataContainer();
        String profession = villager.getProfession().getKey().getKey().toUpperCase(Locale.ROOT);
        int level = level(xp(villager));
        Map<String, MerchantRecipe> previous = new HashMap<>();
        if (profession.equals(data.get(professionKey, PersistentDataType.STRING))) {
            String ids = data.getOrDefault(offersKey, PersistentDataType.STRING, "");
            List<MerchantRecipe> old = villager.getRecipes();
            String[] names = ids.split(";");
            for (int i = 0; i < Math.min(names.length, old.size()); i++) previous.put(names[i], old.get(i));
        }
        List<MerchantRecipe> recipes = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        for (VillagerOffer offer : catalog.get(profession)) {
            if (offer.getLevel() > level) continue;
            MerchantRecipe recipe = new MerchantRecipe(offer.getRecipe());
            MerchantRecipe old = previous.get(offer.getId());
            if (old != null) recipe.setUses(Math.min(recipe.getMaxUses(), old.getUses()));
            recipes.add(recipe);
            ids.add(offer.getId());
        }
        villager.setRecipes(recipes);
        data.set(xpKey, PersistentDataType.LONG, xp(villager));
        data.set(professionKey, PersistentDataType.STRING, profession);
        data.set(offersKey, PersistentDataType.STRING, String.join(";", ids));
        syncDisplay(villager);
    }

    private void syncDisplay(Villager villager) {
        long experience = xp(villager);
        int level = level(experience);
        villager.setVillagerLevel(level);
        int displayXp = VANILLA_THRESHOLDS[level - 1];
        if (level < 5) {
            double progress = (double) (experience - THRESHOLDS[level - 1]) / (THRESHOLDS[level] - THRESHOLDS[level - 1]);
            int width = VANILLA_THRESHOLDS[level] - displayXp;
            displayXp += Math.min(width - 1, (int) (progress * width));
        }
        // Vanilla XP is only a progress-bar mirror, kept below every native promotion threshold.
        villager.setVillagerExperience(experience > 0 ? Math.max(1, displayXp) : displayXp);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void open(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player)
                || !(event.getInventory() instanceof MerchantInventory inventory)
                || !(inventory.getMerchant() instanceof Villager villager) || !supported(villager)) return;
        flush();
        prepare(villager);
        String title = plugin.getMessageUtil().format(config.getString("messages.gui-title",
                "&6%level% &8%name% &2%xp%/%next% XP"), placeholders(villager, 0));
        event.titleOverride(LegacyComponentSerializer.legacySection().deserialize(title));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void preventNativeXp(PlayerTradeEvent event) {
        if (!(event.getVillager() instanceof Villager villager) || !supported(villager)) return;
        if (!requireTradeAccess(event.getPlayer(), villager)) {
            event.setCancelled(true);
            return;
        }
        event.getTrade().setVillagerExperience(0);
    }

    int requiredMerchantLevel(int villagerLevel) {
        threshold(villagerLevel);
        return Math.max(1, Math.min(100, config.getInt("merchant-level-required." + villagerLevel,
                Math.max(1, (villagerLevel - 1) * 10))));
    }

    private boolean requireTradeAccess(Player player, Villager villager) {
        if (!(player.getOpenInventory().getTopInventory() instanceof MerchantInventory inventory)
                || !villager.equals(inventory.getMerchant())) return false;
        int index = inventory.getSelectedRecipeIndex();
        String[] ids = villager.getPersistentDataContainer()
                .getOrDefault(offersKey, PersistentDataType.STRING, "").split(";");
        if (index < 0 || index >= ids.length || index >= villager.getRecipeCount()) return false;
        VillagerOffer offer = catalog.get(profession(villager)).stream()
                .filter(entry -> entry.getId().equals(ids[index])).findFirst().orElse(null);
        if (offer == null) return false;
        if (plugin.getAbilityManager().isRaceLeader(player)) return true;
        var profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        int current = profile != null && profile.getSelectedProfessions().contains(ProfessionType.MERCHANT)
                ? profile.data(ProfessionType.MERCHANT).getLevel() : 0;
        int required = requiredMerchantLevel(offer.getLevel());
        if (current >= required) return true;
        player.sendMessage(plugin.getMessageUtil().chat(config.getString("messages.offer-level-required",
                "&cŠiam %offer_level% lygio pasiūlymui reikia Prekeivio %required% lygio. Tavo lygis: %current%."),
                Map.of("offer_level", String.valueOf(offer.getLevel()), "required", String.valueOf(required),
                        "current", String.valueOf(current))));
        return false;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void trade(InventoryClickEvent event) {
        if (event.getRawSlot() != 2 || !(event.getWhoClicked() instanceof Player player)
                || !(event.getView().getTopInventory() instanceof MerchantInventory inventory)
                || !(inventory.getMerchant() instanceof Villager villager) || !supported(villager)
                || player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) return;
        int index = inventory.getSelectedRecipeIndex();
        if (index < 0 || index >= villager.getRecipeCount()) return;
        MerchantRecipe recipe = villager.getRecipe(index);
        pending.computeIfAbsent(villager.getUniqueId() + ":" + index,
                ignored -> new TradeBatch(villager, player, recipe, index, recipe.getUses(), tradeXp(recipe)));
        if (!scheduled) {
            scheduled = true;
            plugin.getServer().getScheduler().runTask(plugin, this::flush);
        }
    }

    public void flush() {
        scheduled = false;
        if (pending.isEmpty()) return;
        List<TradeBatch> batches = new ArrayList<>(pending.values());
        pending.clear();
        Map<Villager, Long> earned = new IdentityHashMap<>();
        Map<Villager, Player> players = new IdentityHashMap<>();
        for (TradeBatch batch : batches) {
            if (batch.villager.isDead() || batch.index >= batch.villager.getRecipeCount()) continue;
            MerchantRecipe live = batch.villager.getRecipe(batch.index);
            if (!live.getResult().equals(batch.recipe.getResult()) || !live.getIngredients().equals(batch.recipe.getIngredients())) continue;
            // Read the villager's actual offer after the complete shift-click transaction.
            int completed = live.getUses() - batch.usesBefore;
            if (completed <= 0) continue;
            earned.merge(batch.villager, (long) completed * batch.xpPerTrade, Long::sum);
            players.put(batch.villager, batch.player);
        }
        earned.forEach((villager, gained) -> {
            if (villager.isDead()) return;
            try {
                long before = xp(villager);
                long after = Math.min(Integer.MAX_VALUE, before + gained);
                villager.getPersistentDataContainer().set(xpKey, PersistentDataType.LONG, after);
                syncDisplay(villager);
                Player player = players.get(villager);
                if (player == null || !player.isOnline()) return;
                if (level(after) > level(before)) {
                    player.sendMessage(plugin.getMessageUtil().chat(config.getString("messages.level-up", ""), placeholders(villager, gained)));
                    XSound.matchXSound("ENTITY_VILLAGER_YES").ifPresent(sound -> sound.play(player));
                }
            } catch (RuntimeException exception) {
                plugin.getLogger().log(Level.SEVERE, "Nepavyko atnaujinti villagerio " + villager.getUniqueId() + " progreso", exception);
            }
        });
    }

    private int tradeXp(MerchantRecipe recipe) {
        ItemMeta meta = recipe.getResult().getItemMeta();
        if (meta != null && meta.getPersistentDataContainer().has(masterItemKey, PersistentDataType.STRING)) {
            return Math.max(1, config.getInt("xp.special", 15));
        }
        double inputValue = 0;
        List<ItemStack> ingredients = recipe.getIngredients();
        for (int i = 0; i < ingredients.size(); i++) {
            ItemStack ingredient = i == 0 ? recipe.getAdjustedIngredient1() : ingredients.get(i);
            if (ingredient != null) inputValue += value(ingredient);
        }
        double value = Math.max(inputValue, value(recipe.getResult()));
        if (value >= config.getDouble("xp.expensive-min-value", 12.0)) return Math.max(1, config.getInt("xp.expensive", 10));
        if (value >= config.getDouble("xp.medium-min-value", 4.0)) return Math.max(1, config.getInt("xp.medium", 5));
        return Math.max(1, config.getInt("xp.small", 2));
    }

    private double value(ItemStack item) {
        String material = XMaterial.matchXMaterial(item.getType()).name();
        double value = Math.max(0.0, config.getDouble("values." + material, 0.05));
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof EnchantmentStorageMeta book) {
            value += book.getStoredEnchants().values().stream().mapToInt(Integer::intValue).sum() * 1.5;
        } else if (meta != null) {
            value += meta.getEnchants().values().stream().mapToInt(Integer::intValue).sum();
        }
        return value * item.getAmount();
    }

    private Map<String, String> placeholders(Villager villager, long gained) {
        int level = level(xp(villager));
        return Map.of("level", String.valueOf(level), "name", config.getString("level-names." + level, DEFAULT_NAMES[level - 1]),
                "xp", String.valueOf(xp(villager)), "next", level == 5 ? "MAX" : String.valueOf(THRESHOLDS[level]),
                "gained", String.valueOf(gained));
    }

    List<String> professions() {
        return catalog.keySet().stream().sorted().toList();
    }

    List<VillagerOffer> offers(String profession, int level, boolean cumulative) {
        return catalog.getOrDefault(profession, List.of()).stream()
                .filter(offer -> cumulative ? offer.getLevel() <= level : offer.getLevel() == level)
                .map(offer -> new VillagerOffer(offer.getId(), offer.getLevel(), new MerchantRecipe(offer.getRecipe())))
                .toList();
    }

    long experience(Villager villager) {
        return xp(villager);
    }

    int villagerLevel(Villager villager) {
        return level(xp(villager));
    }

    long threshold(int level) {
        if (level < 1 || level > 5) throw new IllegalArgumentException("Lygis turi būti nuo 1 iki 5.");
        return THRESHOLDS[level - 1];
    }

    String levelName(int level) {
        threshold(level);
        return config.getString("level-names." + level, DEFAULT_NAMES[level - 1]);
    }

    int offerXp(MerchantRecipe recipe) {
        return tradeXp(recipe);
    }

    String profession(Villager villager) {
        return villager.getProfession().getKey().getKey().toUpperCase(Locale.ROOT);
    }

    boolean managed(Villager villager) {
        return supported(villager);
    }

    private void editable(Villager villager) {
        if (!villager.isValid() || villager.isDead()) throw new IllegalArgumentException("Villageris nebeprieinamas.");
        if (!supported(villager)) throw new IllegalArgumentException("Sistema išjungta arba ši villagerio profesija neturi pasiūlymų.");
        if (villager.isTrading()) throw new IllegalArgumentException("Villageris dabar prekiauja. Pirmiausia uždarykite prekybos langą.");
        flush();
    }

    void setExperience(Villager villager, long experience) {
        if (experience < 0 || experience > Integer.MAX_VALUE) throw new IllegalArgumentException("XP turi būti nuo 0 iki " + Integer.MAX_VALUE + ".");
        editable(villager);
        villager.getPersistentDataContainer().set(xpKey, PersistentDataType.LONG, experience);
        prepare(villager);
    }

    void setLevel(Villager villager, int level) {
        setExperience(villager, threshold(level));
    }

    void addExperience(Villager villager, long amount) {
        editable(villager);
        long current = xp(villager);
        long updated = amount > 0 ? current + Math.min(amount, Integer.MAX_VALUE - current)
                : current + Math.max(amount, -current);
        setExperience(villager, updated);
    }

    void restock(Villager villager) {
        editable(villager);
        prepare(villager);
        List<MerchantRecipe> recipes = villager.getRecipes();
        recipes.forEach(recipe -> recipe.setUses(0));
        villager.setRecipes(recipes);
    }

    void reset(Villager villager) {
        editable(villager);
        villager.getPersistentDataContainer().set(xpKey, PersistentDataType.LONG, 0L);
        villager.getPersistentDataContainer().remove(offersKey);
        prepare(villager);
    }

    void changeProfession(Villager villager, String profession) {
        if (!config.getBoolean("enabled", true) || !catalog.containsKey(profession)) {
            throw new IllegalArgumentException("Sistema išjungta arba nežinoma profesija.");
        }
        if (!villager.isValid() || villager.isDead() || villager.isTrading()) {
            throw new IllegalArgumentException("Villageris nebeprieinamas arba šiuo metu prekiauja.");
        }
        flush();
        villager.setProfession(Villager.Profession.valueOf(profession));
        villager.getPersistentDataContainer().remove(professionKey);
        villager.getPersistentDataContainer().remove(offersKey);
        prepare(villager);
    }

    void refreshLoaded() {
        flush();
        plugin.getServer().getWorlds().forEach(world -> world.getEntitiesByClass(Villager.class).stream()
                .filter(villager -> villager.getPersistentDataContainer().has(xpKey, PersistentDataType.LONG))
                .filter(villager -> !villager.isTrading()).forEach(this::prepare));
    }

    @EventHandler
    public void close(InventoryCloseEvent event) {
        if (!(event.getInventory() instanceof MerchantInventory inventory)
                || !(inventory.getMerchant() instanceof Villager villager) || !supported(villager)) return;
        flush();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (villager.isValid() && !villager.isTrading()) prepare(villager);
        });
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void acquire(VillagerAcquireTradeEvent event) {
        if (event.getEntity() instanceof Villager villager && supported(villager)
                && villager.getPersistentDataContainer().has(xpKey, PersistentDataType.LONG)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void transform(EntityTransformEvent event) {
        Entity original = event.getEntity();
        if (!(original instanceof Villager) && !(original instanceof ZombieVillager)) return;
        flush();
        Long experience = original.getPersistentDataContainer().get(xpKey, PersistentDataType.LONG);
        if (experience == null) return;
        for (Entity transformed : event.getTransformedEntities()) {
            if (!(transformed instanceof Villager) && !(transformed instanceof ZombieVillager)) continue;
            transformed.getPersistentDataContainer().set(xpKey, PersistentDataType.LONG, experience);
        }
    }

    @RequiredArgsConstructor
    private static final class TradeBatch {
        private final Villager villager;
        private final Player player;
        private final MerchantRecipe recipe;
        private final int index;
        private final int usesBefore;
        private final int xpPerTrade;
    }
}