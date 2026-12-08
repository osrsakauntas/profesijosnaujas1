package com.server.professions.food;

import com.cryptomorin.xseries.XMaterial;
import com.server.professions.ProfessionPlugin;
import com.server.professions.profession.PlayerProfessionProfile;
import com.server.professions.profession.ProfessionType;
import org.bukkit.NamespacedKey;
import org.bukkit.Location;
import org.bukkit.block.Furnace;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.ChatColor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockCookEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.FurnaceSmeltEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.FurnaceInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class FoodQualityManager implements Listener {
    private static final DateTimeFormatter EXPIRY_FORMAT = DateTimeFormatter.ofPattern("MM-dd HH:mm")
            .withZone(ZoneId.systemDefault());
    private final ProfessionPlugin plugin;
    private final NamespacedKey qualityKey;
    private final NamespacedKey expiryKey;
    private final NamespacedKey cookKey;
    private final NamespacedKey levelKey;
    private final NamespacedKey loreKey;
    private final NamespacedKey displayKey;
    private final NamespacedKey batchKey;
    private final NamespacedKey preparedKey;
    private final NamespacedKey originalNameKey;
    private final NamespacedKey portionsKey;
    private final Map<Location, ItemStack> breakingBatches = new HashMap<>();
    private final Map<Location, ItemStack> pendingBatches = new HashMap<>();
    private final Map<UUID, Map<ItemStack, ItemStack>> craftBatches = new HashMap<>();
    private BukkitTask refreshTask;

    public FoodQualityManager(ProfessionPlugin plugin) {
        this.plugin = plugin;
        qualityKey = new NamespacedKey(plugin, "food_quality");
        expiryKey = new NamespacedKey(plugin, "food_expiry");
        cookKey = new NamespacedKey(plugin, "food_cook");
        levelKey = new NamespacedKey(plugin, "food_cook_level");
        loreKey = new NamespacedKey(plugin, "food_lore_lines");
        displayKey = new NamespacedKey(plugin, "food_display");
        batchKey = new NamespacedKey(plugin, "food_batch");
        preparedKey = new NamespacedKey(plugin, "food_prepared_at");
        originalNameKey = new NamespacedKey(plugin, "food_original_name");
        portionsKey = new NamespacedKey(plugin, "food_pending_portions");
    }

    public void start() {
        stop();
        refreshTask = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            if (!enabled()) return;
            for (Player player : plugin.getServer().getOnlinePlayers()) {
                refreshInventory(player.getInventory());
                refreshInventory(player.getOpenInventory().getTopInventory());
                refreshCursor(player);
            }
        }, 1L, 20L);
    }

    public void stop() {
        if (refreshTask != null) refreshTask.cancel();
        refreshTask = null;
        breakingBatches.clear();
        pendingBatches.clear();
        craftBatches.clear();
    }

    private boolean enabled() {
        return plugin.getConfig().getBoolean("food-quality.enabled", true);
    }

    public boolean isManagedFood(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(qualityKey, PersistentDataType.STRING);
    }

    public boolean isUnsafe(ItemStack item) {
        return enabled() && isManagedFood(item) && (state(item).equals("BURNT") || state(item).equals("SPOILED"));
    }

    public boolean canCraft(Player player, ItemStack result, ItemStack[] ingredients) {
        if (!enabled() || result == null || !result.getType().isEdible()) return true;
        for (ItemStack ingredient : ingredients) {
            if (isUnsafe(ingredient)) {
                player.sendMessage(plugin.getMessageUtil().chat("&d✘ &7Pridegęs arba sugedęs maistas netinka naujam patiekalui."));
                return false;
            }
        }
        return true;
    }

    public ItemStack prepareCraft(Player player, ItemStack result, ItemStack[] ingredients) {
        ItemStack food = prepareFood(player, result, false);
        if (!isManagedFood(food)) return food;
        ItemMeta meta = food.getItemMeta();
        long expiry = meta.getPersistentDataContainer().getOrDefault(expiryKey, PersistentDataType.LONG, Long.MAX_VALUE);
        for (ItemStack ingredient : ingredients) {
            if (!isManagedFood(ingredient)) continue;
            expiry = Math.min(expiry, ingredient.getItemMeta().getPersistentDataContainer()
                    .getOrDefault(expiryKey, PersistentDataType.LONG, Long.MAX_VALUE));
        }
        meta.getPersistentDataContainer().set(expiryKey, PersistentDataType.LONG, expiry);
        meta.getPersistentDataContainer().remove(displayKey);
        food.setItemMeta(meta);
        refresh(food);
        return food;
    }

    public ItemStack prepareFood(Player player, ItemStack item, boolean oven) {
        int level = bakerLevel(player);
        if (!enabled() || !supported(item) || isManagedFood(item)) return item;
        return createFood(item, level, player.getName(), oven);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void prepareRecipe(PrepareItemCraftEvent event) {
        if (!enabled() || event.getRecipe() == null || !(event.getView().getPlayer() instanceof Player player)) return;
        ItemStack result = event.getInventory().getResult();
        int level = bakerLevel(player);
        if (!supported(result)) return;
        for (ItemStack ingredient : event.getInventory().getMatrix()) {
            if (isUnsafe(ingredient)) {
                event.getInventory().setResult(null);
                return;
            }
        }
        ItemStack key = event.getRecipe().getResult().clone();
        key.setAmount(1);
        Map<ItemStack, ItemStack> batches = craftBatches.computeIfAbsent(player.getUniqueId(), ignored -> new HashMap<>());
        ItemStack template = batches.get(key);
        long now = System.currentTimeMillis();
        if (template == null || template.getItemMeta().getPersistentDataContainer()
                .getOrDefault(levelKey, PersistentDataType.INTEGER, 0) != level
                || now - template.getItemMeta().getPersistentDataContainer()
                .getOrDefault(preparedKey, PersistentDataType.LONG, 0L) >= 60_000L) {
            template = createFood(event.getRecipe().getResult(), level, player.getName(), false);
            ItemMeta meta = template.getItemMeta();
            meta.getPersistentDataContainer().set(preparedKey, PersistentDataType.LONG, now / 60_000L * 60_000L);
            template.setItemMeta(meta);
            batches.put(key, template);
        }
        ItemStack food = template.clone();
        food.setAmount(result.getAmount());
        event.getInventory().setResult(prepareCraft(player, food, event.getInventory().getMatrix()));
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        refreshInventory(event.getPlayer().getInventory());
        refreshCursor(event.getPlayer());
        craftBatches.remove(event.getPlayer().getUniqueId());
    }

    private boolean supported(ItemStack item) {
        return item != null && !item.getType().isAir()
                && (item.getType().isEdible() || XMaterial.matchXMaterial(item.getType()).name().equals("CAKE"));
    }

    private int bakerLevel(Player player) {
        if ("CREATIVE".equals(player.getGameMode().name()) || "SPECTATOR".equals(player.getGameMode().name())) return 0;
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile != null && profile.getSelectedProfessions().contains(ProfessionType.BAKER)) {
            return profile.data(ProfessionType.BAKER).getLevel();
        }
        return plugin.getAbilityManager().isRaceLeader(player) ? 1 : 0;
    }

    private ItemStack createFood(ItemStack original, int level, String cook, boolean oven) {
        return createFood(original, level, cook, oven, System.currentTimeMillis());
    }

    private ItemStack createFood(ItemStack original, int level, String cook, boolean oven, long preparedAt) {
        ItemStack item = original.clone();
        ConfigurationSection tiers = plugin.getConfig().getConfigurationSection("food-quality.levels");
        ConfigurationSection tier = null;
        int bestLevel = 0;
        if (tiers != null) {
            for (String key : tiers.getKeys(false)) {
                try {
                    int required = Integer.parseInt(key);
                    if (required <= level && required > bestLevel && tiers.isConfigurationSection(key)) {
                        bestLevel = required;
                        tier = tiers.getConfigurationSection(key);
                    }
                } catch (NumberFormatException ignored) { }
            }
        }
        double burn = tier == null ? 20 : Math.max(0, Math.min(100, tier.getDouble("burn-chance", 20)));
        double excellent = tier == null ? 0 : Math.max(0, Math.min(100 - burn, tier.getDouble("excellent-chance", 0)));
        double roll = ThreadLocalRandom.current().nextDouble(100);
        String quality = oven && roll < burn ? "BURNT" : roll >= 100 - excellent ? "EXCELLENT" : "GOOD";
        if (plugin.getConfig().getStringList("diseases.spoiled-food")
                .contains(XMaterial.matchXMaterial(item.getType()).name())) quality = "SPOILED";
        double hours = tier == null ? 6 : Math.max(1, Math.min(8760, tier.getDouble("shelf-life-hours", 6)));
        if (quality.equals("EXCELLENT")) hours *= 1.5;
        long expiry = ((preparedAt + (long) (hours * 3_600_000L)) / 60_000L) * 60_000L;
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(qualityKey, PersistentDataType.STRING, quality);
        meta.getPersistentDataContainer().set(expiryKey, PersistentDataType.LONG, expiry);
        meta.getPersistentDataContainer().set(cookKey, PersistentDataType.STRING, cook);
        meta.getPersistentDataContainer().set(levelKey, PersistentDataType.INTEGER, level);
        meta.getPersistentDataContainer().set(preparedKey, PersistentDataType.LONG, preparedAt);
        item.setItemMeta(meta);
        refresh(item);
        return item;
    }

    private String state(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        String quality = meta.getPersistentDataContainer().getOrDefault(qualityKey, PersistentDataType.STRING, "GOOD");
        if (quality.equals("BURNT")) return quality;
        long expiry = meta.getPersistentDataContainer().getOrDefault(expiryKey, PersistentDataType.LONG, Long.MAX_VALUE);
        return System.currentTimeMillis() >= expiry ? "SPOILED" : quality;
    }

    private boolean refresh(ItemStack item) {
        if (hasPortions(item)) return false;
        if (!isManagedFood(item)) {
            if (!supported(item)) return false;
            item.setItemMeta(createFood(item, 0, "Nežinomas", false).getItemMeta());
            return true;
        }
        ItemMeta meta = item.getItemMeta();
        String state = state(item);
        String displayVersion = state + ":2";
        if (displayVersion.equals(meta.getPersistentDataContainer().get(displayKey, PersistentDataType.STRING))) return false;
        List<String> lore = meta.hasLore() ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
        int oldLines = meta.getPersistentDataContainer().getOrDefault(loreKey, PersistentDataType.INTEGER, 0);
        if (oldLines > 0 && oldLines <= lore.size()) lore.subList(lore.size() - oldLines, lore.size()).clear();
        int baseSize = lore.size();
        lore.add("");
        String label = switch (state) {
            case "BURNT" -> "Sudegęs";
            case "SPOILED" -> "Sugedęs";
            case "EXCELLENT" -> "Puikiai paruoštas";
            default -> "Geros būklės";
        };
        String color = switch (state) {
            case "BURNT", "SPOILED" -> "&c&l";
            case "EXCELLENT" -> "&a";
            default -> "&f";
        };
        String baseName = meta.getPersistentDataContainer().get(originalNameKey, PersistentDataType.STRING);
        if (baseName == null) {
            baseName = meta.hasDisplayName() ? meta.getDisplayName() : foodName(item);
            meta.getPersistentDataContainer().set(originalNameKey, PersistentDataType.STRING, baseName);
        }
        meta.setDisplayName(ChatColor.translateAlternateColorCodes('&', color + label + " &8— &r"
                + (state.equals("BURNT") || state.equals("SPOILED") ? "&c" + ChatColor.stripColor(baseName) : baseName)));
        lore.add(plugin.getMessageUtil().format("&dBūklė: ")
                + ChatColor.translateAlternateColorCodes('&', color + label));
        int level = meta.getPersistentDataContainer().getOrDefault(levelKey, PersistentDataType.INTEGER, 0);
        lore.add(plugin.getMessageUtil().format((level > 0 ? "&7Kepėjas: &f" : "&7Paruošė / kilmė: &f")
                + meta.getPersistentDataContainer().getOrDefault(cookKey, PersistentDataType.STRING, "Nežinomas")));
        long expiry = meta.getPersistentDataContainer().getOrDefault(expiryKey, PersistentDataType.LONG, 0L);
        if (!state.equals("BURNT")) lore.add(plugin.getMessageUtil().format("&7Galioja iki: &f" + EXPIRY_FORMAT.format(Instant.ofEpochMilli(expiry))));
        lore.add(plugin.getMessageUtil().format(switch (state) {
            case "BURNT" -> "&7Nevalgomas — nepavykęs kepinys.";
            case "SPOILED" -> "&7Pavojinga valgyti: sukelia apsinuodijimą.";
            case "EXCELLENT" -> "&7Ilgiau išlieka šviežias ir suteikia papildomo sotumo.";
            default -> "&7Tinkamas valgyti iki galiojimo pabaigos.";
        }));
        meta.setLore(lore);
        meta.getPersistentDataContainer().set(loreKey, PersistentDataType.INTEGER, lore.size() - baseSize);
        meta.getPersistentDataContainer().set(displayKey, PersistentDataType.STRING, displayVersion);
        item.setItemMeta(meta);
        return true;
    }

    private void refreshInventory(Inventory inventory) {
        boolean physicalInventory = inventory.getHolder() instanceof org.bukkit.block.BlockState
                || inventory.getHolder() instanceof org.bukkit.block.DoubleChest
                || inventory.getHolder() instanceof org.bukkit.entity.Entity;
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            // Furnace output must stay stackable with the vanilla recipe until it is extracted.
            if (inventory instanceof FurnaceInventory && slot == 2) continue;
            ItemStack item = inventory.getItem(slot);
            if (hasPortions(item)) {
                Location location = inventory.getLocation();
                if (location == null && !inventory.getViewers().isEmpty()) {
                    location = inventory.getViewers().get(0).getLocation();
                }
                if (location == null) continue;
                List<ItemStack> portions = splitPortions(item);
                item = portions.remove(0);
                inventory.setItem(slot, item);
                storePortions(inventory, portions, location);
            }
            if (!physicalInventory && !isManagedFood(item)) continue;
            if (refresh(item)) inventory.setItem(slot, item);
        }
        int slots = foodStorageSlots(inventory);
        for (int slot = 0; slot < slots; slot++) {
            ItemStack target = inventory.getItem(slot);
            if (!isManagedFood(target) || target.getAmount() >= target.getMaxStackSize()) continue;
            for (int next = slot + 1; next < slots && target.getAmount() < target.getMaxStackSize(); next++) {
                ItemStack source = inventory.getItem(next);
                if (mergeFood(target, source, Integer.MAX_VALUE) == 0) continue;
                inventory.setItem(slot, target);
                inventory.setItem(next, source.getAmount() == 0 ? null : source);
            }
        }
    }

    private int foodStorageSlots(Inventory inventory) {
        return switch (inventory.getType().name()) {
            case "PLAYER", "CHEST", "ENDER_CHEST", "BARREL", "HOPPER", "DROPPER", "DISPENSER", "SHULKER_BOX" ->
                    inventory.getStorageContents().length;
            default -> 0;
        };
    }

    private ItemStack foodIdentity(ItemStack item) {
        ItemStack identity = item.clone();
        identity.setAmount(1);
        ItemMeta meta = identity.getItemMeta();
        List<String> lore = meta.hasLore() ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
        int lines = meta.getPersistentDataContainer().getOrDefault(loreKey, PersistentDataType.INTEGER, 0);
        if (lines > 0 && lines <= lore.size()) lore.subList(lore.size() - lines, lore.size()).clear();
        meta.setLore(lore.isEmpty() ? null : lore);
        meta.setDisplayName(meta.getPersistentDataContainer().get(originalNameKey, PersistentDataType.STRING));
        meta.getPersistentDataContainer().remove(expiryKey);
        meta.getPersistentDataContainer().remove(preparedKey);
        meta.getPersistentDataContainer().remove(levelKey);
        meta.getPersistentDataContainer().remove(displayKey);
        meta.getPersistentDataContainer().remove(loreKey);
        meta.getPersistentDataContainer().set(qualityKey, PersistentDataType.STRING, state(item));
        identity.setItemMeta(meta);
        return identity;
    }

    private int mergeFood(ItemStack target, ItemStack source, int limit) {
        if (!isManagedFood(target) || !isManagedFood(source) || target.getType() != source.getType()
                || target.getAmount() >= target.getMaxStackSize() || !state(target).equals(state(source))) return 0;
        String cook = target.getItemMeta().getPersistentDataContainer().get(cookKey, PersistentDataType.STRING);
        if (cook == null || !cook.equals(source.getItemMeta().getPersistentDataContainer()
                .get(cookKey, PersistentDataType.STRING)) || !foodIdentity(target).isSimilar(foodIdentity(source))) return 0;
        int moved = Math.min(limit, Math.min(source.getAmount(), target.getMaxStackSize() - target.getAmount()));
        if (moved <= 0) return 0;
        ItemMeta meta = target.getItemMeta();
        ItemMeta sourceMeta = source.getItemMeta();
        long expiry = Math.min(meta.getPersistentDataContainer().getOrDefault(expiryKey, PersistentDataType.LONG, Long.MAX_VALUE),
                sourceMeta.getPersistentDataContainer().getOrDefault(expiryKey, PersistentDataType.LONG, Long.MAX_VALUE));
        long preparedAt = Math.min(meta.getPersistentDataContainer().getOrDefault(preparedKey, PersistentDataType.LONG, Long.MAX_VALUE),
                sourceMeta.getPersistentDataContainer().getOrDefault(preparedKey, PersistentDataType.LONG, Long.MAX_VALUE));
        meta.getPersistentDataContainer().set(expiryKey, PersistentDataType.LONG, expiry);
        meta.getPersistentDataContainer().set(preparedKey, PersistentDataType.LONG, preparedAt);
        meta.getPersistentDataContainer().remove(displayKey);
        target.setItemMeta(meta);
        target.setAmount(target.getAmount() + moved);
        source.setAmount(source.getAmount() - moved);
        refresh(target);
        return moved;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void stackFood(InventoryClickEvent event) {
        if (!enabled() || !(event.getWhoClicked() instanceof Player player)) return;
        Inventory clicked = event.getClickedInventory();
        if (clicked == null || event.getSlot() >= foodStorageSlots(clicked)) return;
        ItemStack current = event.getCurrentItem();
        if (!isManagedFood(current)) return;
        if (event.isShiftClick() && event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY) {
            Inventory top = event.getView().getTopInventory();
            Inventory destination = clicked == player.getInventory() ? top : player.getInventory();
            int slots = foodStorageSlots(destination);
            if (slots == 0) return;
            event.setCancelled(true);
            ItemStack remaining = current.clone();
            for (int slot = 0; slot < slots && remaining.getAmount() > 0; slot++) {
                ItemStack target = destination.getItem(slot);
                if (mergeFood(target, remaining, Integer.MAX_VALUE) > 0) destination.setItem(slot, target);
            }
            for (int slot = 0; slot < slots && remaining.getAmount() > 0; slot++) {
                ItemStack target = destination.getItem(slot);
                if (target != null && !target.getType().isAir()) continue;
                ItemStack placed = remaining.clone();
                int amount = Math.min(remaining.getAmount(), remaining.getMaxStackSize());
                placed.setAmount(amount);
                destination.setItem(slot, placed);
                remaining.setAmount(remaining.getAmount() - amount);
            }
            event.setCurrentItem(remaining.getAmount() == 0 ? null : remaining);
            return;
        }
        if (!event.isLeftClick() && !event.isRightClick()) return;
        if (event.getAction() != InventoryAction.SWAP_WITH_CURSOR
                && event.getAction() != InventoryAction.PLACE_ALL
                && event.getAction() != InventoryAction.PLACE_SOME
                && event.getAction() != InventoryAction.PLACE_ONE) return;
        ItemStack cursor = player.getItemOnCursor();
        if (mergeFood(current, cursor, event.isRightClick() ? 1 : Integer.MAX_VALUE) == 0) return;
        event.setCancelled(true);
        event.setCurrentItem(current);
        player.setItemOnCursor(cursor.getAmount() == 0 ? null : cursor);
    }

    private boolean hasPortions(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(portionsKey, PersistentDataType.BYTE_ARRAY);
    }

    private ItemStack markPortions(Furnace furnace, ItemStack original) {
        if (!supported(original) || isManagedFood(original) || hasPortions(original)) return original.clone();
        ItemStack item = original.clone();
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(portionsKey, PersistentDataType.BYTE_ARRAY,
                batchFood(furnace, original).serializeAsBytes());
        item.setItemMeta(meta);
        return item;
    }

    private List<ItemStack> splitPortions(ItemStack item) {
        ItemStack template = ItemStack.deserializeBytes(item.getItemMeta().getPersistentDataContainer()
                .get(portionsKey, PersistentDataType.BYTE_ARRAY));
        ItemMeta templateMeta = template.getItemMeta();
        int level = templateMeta.getPersistentDataContainer().getOrDefault(levelKey, PersistentDataType.INTEGER, 0);
        String cook = templateMeta.getPersistentDataContainer().getOrDefault(cookKey, PersistentDataType.STRING, "Nežinomas");
        long preparedAt = templateMeta.getPersistentDataContainer()
                .getOrDefault(preparedKey, PersistentDataType.LONG, System.currentTimeMillis());
        ItemStack raw = item.clone();
        raw.setAmount(1);
        ItemMeta rawMeta = raw.getItemMeta();
        rawMeta.getPersistentDataContainer().remove(portionsKey);
        raw.setItemMeta(rawMeta);
        List<ItemStack> portions = new ArrayList<>();
        for (int i = 0; i < item.getAmount(); i++) {
            ItemStack food = createFood(raw, level, cook, true, preparedAt);
            ItemStack matching = null;
            for (ItemStack portion : portions) {
                if (portion.isSimilar(food) && portion.getAmount() < portion.getMaxStackSize()) {
                    matching = portion;
                    break;
                }
            }
            if (matching == null) portions.add(food);
            else matching.setAmount(matching.getAmount() + 1);
        }
        return portions;
    }

    private void storePortions(Inventory inventory, List<ItemStack> portions, Location location) {
        for (ItemStack portion : portions) {
            for (ItemStack leftover : inventory.addItem(portion).values()) {
                location.getWorld().dropItemNaturally(location, leftover);
            }
        }
    }

    private void refreshCursor(Player player) {
        ItemStack cursor = player.getItemOnCursor();
        if (hasPortions(cursor)) {
            List<ItemStack> portions = splitPortions(cursor);
            player.setItemOnCursor(portions.remove(0));
            storePortions(player.getInventory(), portions, player.getLocation());
        } else if (refresh(cursor)) {
            player.setItemOnCursor(cursor);
        }
    }

    private void splitDroppedFood(org.bukkit.entity.Item entity) {
        if (!hasPortions(entity.getItemStack())) return;
        List<ItemStack> portions = splitPortions(entity.getItemStack());
        entity.setItemStack(portions.remove(0));
        for (ItemStack portion : portions) {
            entity.getWorld().dropItemNaturally(entity.getLocation(), portion);
        }
    }

    private String foodName(ItemStack item) {
        return switch (XMaterial.matchXMaterial(item.getType()).name()) {
            case "COOKED_BEEF" -> "Kepta jautiena";
            case "COOKED_PORKCHOP" -> "Kepta kiauliena";
            case "COOKED_CHICKEN" -> "Kepta vištiena";
            case "COOKED_MUTTON" -> "Kepta aviena";
            case "COOKED_RABBIT" -> "Kepta triušiena";
            case "COOKED_COD" -> "Kepta menkė";
            case "COOKED_SALMON" -> "Kepta lašiša";
            case "BAKED_POTATO" -> "Kepta bulvė";
            case "BREAD" -> "Duona";
            case "COOKIE" -> "Sausainis";
            case "PUMPKIN_PIE" -> "Moliūgų pyragas";
            case "CAKE" -> "Tortas";
            case "MUSHROOM_STEW" -> "Grybų sriuba";
            case "BEETROOT_SOUP" -> "Burokėlių sriuba";
            case "RABBIT_STEW" -> "Triušienos troškinys";
            case "SUSPICIOUS_STEW" -> "Įtartinas troškinys";
            case "DRIED_KELP" -> "Džiovinti dumbliai";
            case "BEEF" -> "Žalia jautiena";
            case "PORKCHOP" -> "Žalia kiauliena";
            case "CHICKEN" -> "Žalia vištiena";
            case "MUTTON" -> "Žalia aviena";
            case "RABBIT" -> "Žalia triušiena";
            case "COD" -> "Menkė";
            case "SALMON" -> "Lašiša";
            case "TROPICAL_FISH" -> "Tropinė žuvis";
            case "PUFFERFISH" -> "Pūsliažuvė";
            case "APPLE" -> "Obuolys";
            case "GOLDEN_APPLE" -> "Auksinis obuolys";
            case "ENCHANTED_GOLDEN_APPLE" -> "Užburtas auksinis obuolys";
            case "CARROT" -> "Morka";
            case "GOLDEN_CARROT" -> "Auksinė morka";
            case "POTATO" -> "Bulvė";
            case "POISONOUS_POTATO" -> "Nuodinga bulvė";
            case "BEETROOT" -> "Burokėlis";
            case "MELON_SLICE" -> "Meliono riekė";
            case "SWEET_BERRIES" -> "Saldžios uogos";
            case "GLOW_BERRIES" -> "Švytinčios uogos";
            case "HONEY_BOTTLE" -> "Medaus buteliukas";
            case "ROTTEN_FLESH" -> "Supuvusi mėsa";
            case "SPIDER_EYE" -> "Voro akis";
            default -> XMaterial.matchXMaterial(item.getType()).name().replace('_', ' ');
        };
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void join(PlayerJoinEvent event) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (enabled() && event.getPlayer().isOnline()) refreshInventory(event.getPlayer().getInventory());
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void pickup(EntityPickupItemEvent event) {
        if (!enabled()) return;
        ItemStack item = event.getItem().getItemStack();
        if (refresh(item)) event.getItem().setItemStack(item);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void inventoryChange(InventoryClickEvent event) {
        if (!enabled() || !(event.getWhoClicked() instanceof Player player)) return;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) return;
            refreshInventory(player.getInventory());
            refreshInventory(event.getView().getTopInventory());
            refreshCursor(player);
        });
    }

    private void rememberCook(org.bukkit.block.TileState furnace, Player player) {
        int level = bakerLevel(player);
        if (!enabled()) return;
        if (!(furnace.getBlock().getState() instanceof org.bukkit.block.TileState current)
                || current.getType() != furnace.getType()) return;
        current.getPersistentDataContainer().set(levelKey, PersistentDataType.INTEGER, level);
        current.getPersistentDataContainer().set(cookKey, PersistentDataType.STRING, player.getName());
        current.update();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void place(BlockPlaceEvent event) {
        if (event.getBlockPlaced().getState() instanceof org.bukkit.block.TileState tile
                && (tile instanceof Furnace || tile instanceof org.bukkit.block.Campfire)) rememberCook(tile, event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void campfireUse(PlayerInteractEvent event) {
        if (event.getAction() == org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null
                && event.getClickedBlock().getState() instanceof org.bukkit.block.Campfire campfire) {
            rememberCook(campfire, event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void campfireCook(BlockCookEvent event) {
        if (!enabled() || !supported(event.getResult())
                || !(event.getBlock().getState() instanceof org.bukkit.block.Campfire campfire)) return;
        int level = campfire.getPersistentDataContainer().getOrDefault(levelKey, PersistentDataType.INTEGER, 0);
        event.setResult(createFood(event.getResult(), level,
                campfire.getPersistentDataContainer().getOrDefault(cookKey, PersistentDataType.STRING, "Nežinomas"), true));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void open(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player) || !enabled()) return;
        if (event.getInventory().getHolder() instanceof Furnace furnace) rememberCook(furnace, player);
        plugin.getServer().getScheduler().runTask(plugin, () -> refreshInventory(event.getInventory()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void smelt(FurnaceSmeltEvent event) {
        if (!enabled() || !supported(event.getResult()) || !(event.getBlock().getState() instanceof Furnace furnace)) return;
        ItemStack output = furnace.getInventory().getResult();
        if (output != null && !output.getType().isAir()) return;
        int level = furnace.getPersistentDataContainer().getOrDefault(levelKey, PersistentDataType.INTEGER, 0);
        ItemStack batch = createFood(event.getResult(), level,
                furnace.getPersistentDataContainer().getOrDefault(cookKey, PersistentDataType.STRING, "Nežinomas"), true);
        batch.setAmount(1);
        // Keep the live output vanilla: custom result metadata can prevent the next smelt from stacking.
        Location location = event.getBlock().getLocation();
        pendingBatches.put(location, batch);
        // FurnaceSmeltEvent runs before the output is committed; updating its snapshot here overwrites the inventory.
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!pendingBatches.remove(location, batch) || event.isCancelled()) return;
            if (!(event.getBlock().getState() instanceof Furnace current)
                    || current.getType() != furnace.getType()) return;
            ItemStack result = current.getInventory().getResult();
            if (result == null || result.getType() != batch.getType()) return;
            current.getPersistentDataContainer().set(batchKey, PersistentDataType.BYTE_ARRAY, batch.serializeAsBytes());
            current.update();
        });
    }

    private ItemStack batchFood(Furnace furnace, ItemStack original) {
        if (!supported(original)) return original;
        if (isManagedFood(original)) {
            ItemStack food = original.clone();
            refresh(food);
            return food;
        }
        ItemStack batch = pendingBatches.get(furnace.getLocation());
        if (batch == null) {
            byte[] bytes = furnace.getPersistentDataContainer().get(batchKey, PersistentDataType.BYTE_ARRAY);
            if (bytes == null) return createFood(original,
                    furnace.getPersistentDataContainer().getOrDefault(levelKey, PersistentDataType.INTEGER, 0),
                    furnace.getPersistentDataContainer().getOrDefault(cookKey, PersistentDataType.STRING, "Nežinomas"), true);
            batch = ItemStack.deserializeBytes(bytes);
        } else {
            batch = batch.clone();
        }
        if (batch.getType() != original.getType()) return createFood(original,
                furnace.getPersistentDataContainer().getOrDefault(levelKey, PersistentDataType.INTEGER, 0),
                furnace.getPersistentDataContainer().getOrDefault(cookKey, PersistentDataType.STRING, "Nežinomas"), true);
        batch.setAmount(original.getAmount());
        refresh(batch);
        return batch;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void click(InventoryClickEvent event) {
        if (!enabled() || !(event.getWhoClicked() instanceof Player player)
                || !(event.getView().getTopInventory() instanceof FurnaceInventory inventory)) return;
        Furnace furnace = inventory.getHolder();
        if (furnace == null) return;
        rememberCook(furnace, player);
        if (event.getAction() == InventoryAction.COLLECT_TO_CURSOR && supported(inventory.getResult())) {
            event.setCancelled(true);
            return;
        }
        if (event.getRawSlot() != 2 || event.getAction() == InventoryAction.NOTHING) return;
        ItemStack original = event.getCurrentItem();
        if (!supported(original) || isManagedFood(original)) return;
        // Let vanilla extract the full amount so furnace XP and profession quests remain accurate.
        event.setCurrentItem(markPortions(furnace, original));
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (furnace.getBlock().getState() instanceof Furnace current) {
                ItemStack remaining = current.getInventory().getResult();
                if (hasPortions(remaining)) {
                    ItemMeta meta = remaining.getItemMeta();
                    meta.getPersistentDataContainer().remove(portionsKey);
                    remaining.setItemMeta(meta);
                    current.getInventory().setResult(remaining);
                }
            }
            refreshInventory(player.getInventory());
            refreshCursor(player);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void drag(InventoryDragEvent event) {
        if (enabled() && event.getWhoClicked() instanceof Player player
                && event.getView().getTopInventory().getHolder() instanceof Furnace furnace) rememberCook(furnace, player);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void hopper(InventoryMoveItemEvent event) {
        if (!enabled() || !(event.getSource() instanceof FurnaceInventory source)) return;
        Furnace furnace = source.getHolder();
        if (furnace == null) return;
        if (!supported(event.getItem())) return;
        ItemStack food = markPortions(furnace, event.getItem());
        if (!hasPortions(food)) return;
        event.setCancelled(true);
        // A hopper may already have removed the item; wait for cancellation to restore its source slot.
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!(furnace.getBlock().getState() instanceof Furnace current)) return;
            Inventory destination = event.getDestination();
            if (destination.getHolder() instanceof org.bukkit.block.BlockState block
                    && block.getType() != block.getBlock().getType()) return;
            if (destination.getHolder() instanceof org.bukkit.entity.Entity entity && !entity.isValid()) return;
            ItemStack output = current.getInventory().getResult();
            if (output == null || output.getType() != food.getType()) return;
            ItemStack transfer = markPortions(current, output);
            int requested = Math.min(food.getAmount(), output.getAmount());
            transfer.setAmount(requested);
            int remaining = destination.addItem(transfer).values().stream().mapToInt(ItemStack::getAmount).sum();
            int moved = requested - remaining;
            if (moved == 0) return;
            output.setAmount(output.getAmount() - moved);
            current.getInventory().setResult(output.getAmount() == 0 ? null : output);
            refreshInventory(destination);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void movedFood(InventoryMoveItemEvent event) {
        if (!enabled()) return;
        plugin.getServer().getScheduler().runTask(plugin, () -> refreshInventory(event.getDestination()));
    }

    private void rememberBreaking(org.bukkit.block.Block block) {
        if (!enabled() || !(block.getState() instanceof Furnace furnace)) return;
        ItemStack result = furnace.getInventory().getResult();
        if (!supported(result)) return;
        ItemStack food = markPortions(furnace, result);
        Location location = block.getLocation();
        breakingBatches.put(location, food);
        plugin.getServer().getScheduler().runTask(plugin, () -> breakingBatches.remove(location, food));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void breaking(BlockBreakEvent event) {
        rememberBreaking(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void explosion(BlockExplodeEvent event) {
        event.blockList().forEach(this::rememberBreaking);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void explosion(EntityExplodeEvent event) {
        event.blockList().forEach(this::rememberBreaking);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void droppedFood(ItemSpawnEvent event) {
        if (!enabled()) return;
        ItemStack template = breakingBatches.get(event.getLocation().getBlock().getLocation());
        ItemStack item = event.getEntity().getItemStack();
        if (hasPortions(item)) {
            splitDroppedFood(event.getEntity());
            return;
        }
        if (template == null || template.getType() != item.getType()) {
            if (refresh(item)) event.getEntity().setItemStack(item);
            return;
        }
        ItemStack food = template.clone();
        food.setAmount(item.getAmount());
        refresh(food);
        event.getEntity().setItemStack(food);
        splitDroppedFood(event.getEntity());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void breakFurnace(BlockDropItemEvent event) {
        if (!enabled() || !(event.getBlockState() instanceof Furnace furnace)) return;
        for (org.bukkit.entity.Item drop : event.getItems()) {
            drop.setItemStack(markPortions(furnace, drop.getItemStack()));
            splitDroppedFood(drop);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void eat(PlayerItemConsumeEvent event) {
        if (!enabled()) return;
        ItemStack item = event.getItem();
        if (refresh(item)) event.setItem(item);
        if (!isManagedFood(item)) return;
        if (state(event.getItem()).equals("BURNT")) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(plugin.getMessageUtil().chat("&d✘ &7Šis maistas sudegęs ir nevalgomas."));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void excellentMeal(PlayerItemConsumeEvent event) {
        if (!enabled() || !isManagedFood(event.getItem()) || !state(event.getItem()).equals("EXCELLENT")) return;
        Player player = event.getPlayer();
        float bonus = (float) Math.max(0, Math.min(20, plugin.getConfig().getDouble("food-quality.excellent-saturation", 2)));
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!event.isCancelled() && player.isOnline() && !player.isDead()) {
                player.setSaturation(Math.min(player.getFoodLevel(), player.getSaturation() + bonus));
            }
        });
    }
}