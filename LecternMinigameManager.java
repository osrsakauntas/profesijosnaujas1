package com.server.professions.enchanter;

import com.cryptomorin.xseries.XMaterial;
import com.cryptomorin.xseries.XPotion;
import com.cryptomorin.xseries.XSound;
import com.server.professions.ProfessionPlugin;
import com.server.professions.profession.ProfessionType;
import com.server.professions.quest.QuestType;
import com.server.professions.xp.XPSource;
import lombok.RequiredArgsConstructor;
import org.bukkit.NamespacedKey;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@RequiredArgsConstructor
public class LecternMinigameManager implements Listener {
    private static final String RITUAL_TITLE = "Runų ritualas";
    private static final int[] RUNE_SLOTS = {11, 13, 22, 31, 33};
    private static final long RITUAL_TIMEOUT_TICKS = 360L;
    private static final long RUNE_RESPONSE_TICKS = 100L;
    private static final int MAX_RITUAL_ENERGY = 100;
    private static final int RITUAL_ENERGY_COST = 10;
    private static final int SUCCESS_ENERGY_REFUND = 5;
    private static final int ENERGY_RECHARGE_AMOUNT = 10;
    private static final long ENERGY_RECHARGE_MILLIS = 60_000L;

    private final ProfessionPlugin plugin;
    private final Map<UUID, ActiveRitual> activeRituals = new HashMap<>();
    private final Map<UUID, RitualEnergy> ritualEnergy = new HashMap<>();

    @EventHandler
    public void interact(PlayerInteractEvent event) {
        if (event.getHand() == null || !event.getHand().name().equals("HAND")) return;
        Player player = event.getPlayer();
        ActiveRitual ritual = activeRituals.get(player.getUniqueId());
        if (ritual != null) {
            return;
        }

        if (isArcaneRune(player.getInventory().getItemInMainHand())) return;
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null
                || !XMaterial.matchXMaterial(event.getClickedBlock().getType()).name().equals("LECTERN")) return;
        event.setCancelled(true);
        if (!plugin.getAbilityManager().hasWorkAccess(player, ProfessionType.ALCHEMIST)) {
            plugin.getMessageUtil().message(player, "profession-required", Map.of(
                    "profession", plugin.getMessageUtil().professionName(ProfessionType.ALCHEMIST)
            ));
            return;
        }
        start(player);
    }

    @EventHandler
    public void useArcaneRune(PlayerInteractEvent event) {
        if (event.getHand() == null || !event.getHand().name().equals("HAND")
                || (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK)) return;
        if (activeRituals.containsKey(event.getPlayer().getUniqueId())) return;
        ItemStack item = event.getPlayer().getInventory().getItemInMainHand();
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;
        Integer charges = meta.getPersistentDataContainer().get(new NamespacedKey(plugin, "arcane_rune_charges"), PersistentDataType.INTEGER);
        if (charges == null) return;
        event.setCancelled(true);
        playerRune(event.getPlayer(), item, meta, charges);
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        activeRituals.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void clickRitualRune(InventoryClickEvent event) {
        Player player = (Player) event.getWhoClicked();
        ActiveRitual ritual = activeRituals.get(player.getUniqueId());
        if (ritual == null || event.getView().getTopInventory() != ritual.inventory) return;
        event.setCancelled(true);
        if (!ritual.acceptingInput || event.getClickedInventory() != ritual.inventory) return;

        int runeIndex = runeIndex(event.getSlot());
        if (runeIndex < 0 || ritual.sequence.get(ritual.completedRunes) != runeIndex) {
            fail(player.getUniqueId());
            return;
        }

        ritual.completedRunes++;
        ritual.responseId++;
        if (ritual.completedRunes >= ritual.requiredRunes) {
            activeRituals.remove(player.getUniqueId());
            player.closeInventory();
            reward(player, ritual.hardRitual);
            return;
        }

        plugin.getMessageUtil().actionBar(player, "lectern-minigame-progress", Map.of(
                "current", String.valueOf(ritual.completedRunes),
                "runes", String.valueOf(ritual.requiredRunes)
        ));
        highlightRune(ritual, runeIndex, false);
    }

    @EventHandler
    public void closeRitual(InventoryCloseEvent event) {
        ActiveRitual ritual = activeRituals.get(event.getPlayer().getUniqueId());
        if (ritual != null && event.getInventory() == ritual.inventory && !ritual.completed) {
            activeRituals.remove(event.getPlayer().getUniqueId());
        }
    }

    private void start(Player player) {
        if (!plugin.getAbilityManager().requireAction(player, ProfessionType.ALCHEMIST, XPSource.ENCHANT_ITEM, "RITUAL")) return;
        int energy = currentEnergy(player.getUniqueId());
        if (energy < RITUAL_ENERGY_COST) {
            plugin.getMessageUtil().message(player, "lectern-energy-insufficient", Map.of(
                    "energy", String.valueOf(energy),
                    "maximum", String.valueOf(MAX_RITUAL_ENERGY),
                    "cost", String.valueOf(RITUAL_ENERGY_COST)
            ));
            return;
        }
        spendEnergy(player.getUniqueId());
        FlashSpeed speed = FlashSpeed.random();
        int runes = 5;
        Inventory inventory = Bukkit.createInventory(null, 45, plugin.getMessageUtil().guiTitle(RITUAL_TITLE + " (" + speed.displayName + ")"));
        ActiveRitual ritual = new ActiveRitual(runes, inventory, speed);
        fillRitualInventory(ritual);
        activeRituals.put(player.getUniqueId(), ritual);
        player.openInventory(inventory);
        plugin.getMessageUtil().message(player, "lectern-minigame-start", Map.of("runes", String.valueOf(runes)));
        plugin.getMessageUtil().actionBar(player, "lectern-energy", Map.of(
                "energy", String.valueOf(currentEnergy(player.getUniqueId())),
                "maximum", String.valueOf(MAX_RITUAL_ENERGY)
        ));
        showSequence(player.getUniqueId(), ritual, 0);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (activeRituals.get(player.getUniqueId()) == ritual) fail(player.getUniqueId());
        }, RITUAL_TIMEOUT_TICKS);
    }

    private void showSequence(UUID uniqueId, ActiveRitual expectedRitual, int sequenceIndex) {
        if (sequenceIndex >= expectedRitual.sequence.size()) {
            Player player = plugin.getServer().getPlayer(uniqueId);
            if (player == null || !player.isOnline() || activeRituals.get(uniqueId) != expectedRitual) return;
            expectedRitual.acceptingInput = true;
            plugin.getMessageUtil().actionBar(player, "lectern-minigame-rune", Map.of());
            XSound.matchXSound("BLOCK_BEACON_ACTIVATE").ifPresent(sound -> sound.play(player));
            scheduleResponseTimeout(uniqueId, expectedRitual);
            return;
        }

        int runeIndex = expectedRitual.sequence.get(sequenceIndex);
        highlightRune(expectedRitual, runeIndex, true);
        Player player = plugin.getServer().getPlayer(uniqueId);
        if (player != null && player.isOnline()) {
            XSound.matchXSound("BLOCK_ENCHANTMENT_TABLE_USE").ifPresent(sound -> sound.play(player));
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            ActiveRitual ritual = activeRituals.get(uniqueId);
            if (ritual != expectedRitual) return;
            highlightRune(expectedRitual, runeIndex, false);
            plugin.getServer().getScheduler().runTaskLater(plugin,
                    () -> showSequence(uniqueId, expectedRitual, sequenceIndex + 1), expectedRitual.speed.pauseTicks);
        }, expectedRitual.speed.flashTicks);
    }

    private void scheduleResponseTimeout(UUID uniqueId, ActiveRitual expectedRitual) {
        int responseId = ++expectedRitual.responseId;
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (activeRituals.get(uniqueId) == expectedRitual && expectedRitual.acceptingInput
                    && expectedRitual.responseId == responseId) {
                fail(uniqueId);
            }
        }, RUNE_RESPONSE_TICKS);
    }

    private void fillRitualInventory(ActiveRitual ritual) {
        ItemStack background = item("BLACK_STAINED_GLASS_PANE", "&0");
        for (int slot = 0; slot < ritual.inventory.getSize(); slot++) {
            ritual.inventory.setItem(slot, background);
        }
        for (int index = 0; index < RUNE_SLOTS.length; index++) {
            ritual.inventory.setItem(RUNE_SLOTS[index], runeItem(index, false));
        }
    }

    private void highlightRune(ActiveRitual ritual, int runeIndex, boolean highlighted) {
        ritual.inventory.setItem(RUNE_SLOTS[runeIndex], runeItem(runeIndex, highlighted));
    }

    private ItemStack runeItem(int runeIndex, boolean highlighted) {
        String[] materials = {"AMETHYST_SHARD", "LAPIS_LAZULI", "REDSTONE", "EMERALD", "QUARTZ"};
        String[] names = {"Ametisto", "Lazurito", "Raudonoji", "Smaragdo", "Kvarco"};
        if (!highlighted) {
            return item(materials[runeIndex], "&5✦ " + names[runeIndex] + " runa");
        }

        ItemStack item = item("GLOWSTONE", "&e&l✦ ŠVIEČIANTI RUNA ✦");
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setLore(plugin.getMessageUtil().guiLore(List.of(
                    plugin.getMessageUtil().format("&f" + names[runeIndex] + " runa"),
                    plugin.getMessageUtil().format("&d▶ &fPakartok šią vietą eilėje.")
            )));
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack item(String materialName, String name) {
        ItemStack item = XMaterial.matchXMaterial(materialName).map(XMaterial::parseItem)
                .orElseThrow(() -> new IllegalStateException("Nerastas ritualo simbolis: " + materialName));
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(plugin.getMessageUtil().guiName(name));
            item.setItemMeta(meta);
        }
        return item;
    }

    private int runeIndex(int slot) {
        for (int index = 0; index < RUNE_SLOTS.length; index++) {
            if (RUNE_SLOTS[index] == slot) return index;
        }
        return -1;
    }

    private void reward(Player player, boolean hardRitual) {
        if (!plugin.getAbilityManager().canWork(player, ProfessionType.ALCHEMIST, XPSource.ENCHANT_ITEM, "RITUAL")) return;
        restoreEnergy(player.getUniqueId(), SUCCESS_ENERGY_REFUND);
        ItemStack reward = hardRitual ? createHardRitualReward() : createIngredient();
        give(player, reward);
        long xp = plugin.getAbilityManager().canPerform(player, ProfessionType.ALCHEMIST, XPSource.ENCHANT_ITEM, "RITUAL")
                ? (hardRitual ? 200L : 100L) : 0L;
        plugin.getQuestManager().record(player, ProfessionType.ALCHEMIST, QuestType.ENCHANT_ITEM, "RITUAL", 1);
        plugin.getQuestManager().recordDaily(player, QuestType.ENCHANT_ITEM, "RITUAL", 1);
        if (!plugin.getXPManager().addXP(player, ProfessionType.ALCHEMIST, xp, XPSource.ENCHANT_ITEM)) xp = 0L;
        String rewardName = reward.hasItemMeta() && reward.getItemMeta().hasDisplayName()
                ? reward.getItemMeta().getDisplayName() : XMaterial.matchXMaterial(reward.getType()).name();
        plugin.getMessageUtil().message(player, "lectern-minigame-success", Map.of("reward", rewardName, "xp", String.valueOf(xp),
                "profession", plugin.getMessageUtil().professionName(ProfessionType.ALCHEMIST)));
        XSound.matchXSound("ENTITY_PLAYER_LEVELUP").ifPresent(sound -> sound.play(player));
    }

    private ItemStack createIngredient() {
        String[] ingredients = {"NETHER_WART", "BLAZE_POWDER", "BLAZE_ROD", "MAGMA_CREAM", "GLISTERING_MELON_SLICE", "GHAST_TEAR", "FERMENTED_SPIDER_EYE"};
        String ingredient = ingredients[ThreadLocalRandom.current().nextInt(ingredients.length)];
        ItemStack item = XMaterial.matchXMaterial(ingredient).map(XMaterial::parseItem)
                .orElseThrow(() -> new IllegalStateException("Nerastas ritualo ingredientas: " + ingredient));
        item.setAmount(ThreadLocalRandom.current().nextInt(1, ingredient.equals("BLAZE_ROD") ? 3 : 4));
        return item;
    }

    private ItemStack createHardRitualReward() {
        double roll = ThreadLocalRandom.current().nextDouble();
        if (roll < 0.05D) return createArcaneRune(RuneType.BATTLE);
        if (roll < 0.10D) return createArcaneRune(RuneType.HEALING);
        if (roll < 0.15D) return createArcaneRune(RuneType.WARD);
        if (roll < 0.20D) return createArcaneRune(RuneType.WIND);
        return createIngredient();
    }

    private ItemStack createArcaneRune(RuneType type) {
        ItemStack item = XMaterial.matchXMaterial("NETHER_STAR").map(XMaterial::parseItem)
                .orElseThrow(() -> new IllegalStateException("Nerastas runos pagrindas"));
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;
        int charges = 5;
        meta.setDisplayName(plugin.getMessageUtil().guiName(type.displayName));
        meta.setLore(plugin.getMessageUtil().guiLore(List.of(
                "&8RIBOTO NAUDOJIMO RUNA",
                "",
                "&dRunos galia",
                plugin.getMessageUtil().format(type.description),
                "",
                plugin.getMessageUtil().format("&7Naudojimai: &f" + charges + "&7/" + charges),
                "&d▶ &fDešiniuoju mygtuku &7— panaudoti",
                plugin.getMessageUtil().format("&8Suyra po paskutinio panaudojimo.")
        )));
        meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "arcane_rune_charges"), PersistentDataType.INTEGER, charges);
        meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "arcane_rune_type"), PersistentDataType.STRING, type.name());
        item.setItemMeta(meta);
        return item;
    }

    private void playerRune(Player player, ItemStack item, ItemMeta meta, int charges) {
        String typeName = meta.getPersistentDataContainer().get(new NamespacedKey(plugin, "arcane_rune_type"), PersistentDataType.STRING);
        RuneType type = RuneType.from(typeName);
        useRunePower(player, type);
        charges--;
        if (charges <= 0) {
            item.setAmount(item.getAmount() - 1);
            player.getInventory().setItemInMainHand(item);
            plugin.getMessageUtil().message(player, "arcane-rune-broken", Map.of());
            return;
        }
        meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "arcane_rune_charges"), PersistentDataType.INTEGER, charges);
        meta.setDisplayName(plugin.getMessageUtil().guiName(type.displayName));
        meta.setLore(plugin.getMessageUtil().guiLore(List.of(
                "&8RIBOTO NAUDOJIMO RUNA",
                "",
                "&dRunos galia",
                plugin.getMessageUtil().format(type.description),
                "",
                plugin.getMessageUtil().format("&7Naudojimai liko: &f" + charges),
                "&d▶ &fDešiniuoju mygtuku &7— panaudoti",
                plugin.getMessageUtil().format("&8Suyra po paskutinio panaudojimo.")
        )));
        item.setItemMeta(meta);
        plugin.getMessageUtil().message(player, "arcane-rune-used", Map.of("charges", String.valueOf(charges)));
        XSound.matchXSound("ENTITY_ENDER_PEARL_THROW").ifPresent(sound -> sound.play(player));
    }

    private void useRunePower(Player player, RuneType type) {
        switch (type) {
            case BATTLE -> player.launchProjectile(org.bukkit.entity.SmallFireball.class);
            case HEALING -> XPotion.matchXPotion("REGENERATION")
                    .map(potion -> potion.buildPotionEffect(80, 1)).ifPresent(player::addPotionEffect);
            case WARD -> XPotion.matchXPotion("ABSORPTION")
                    .map(potion -> potion.buildPotionEffect(160, 1)).ifPresent(player::addPotionEffect);
            case WIND -> player.setVelocity(player.getLocation().getDirection().normalize().multiply(1.35D).setY(0.45D));
        }
    }

    private boolean isArcaneRune(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.getPersistentDataContainer().has(
                new NamespacedKey(plugin, "arcane_rune_charges"), PersistentDataType.INTEGER);
    }

    private void fail(UUID uniqueId) {
        ActiveRitual ritual = activeRituals.remove(uniqueId);
        Player player = plugin.getServer().getPlayer(uniqueId);
        if (ritual == null || player == null || !player.isOnline()) return;
        ritual.completed = true;
        player.closeInventory();
        plugin.getMessageUtil().message(player, "lectern-minigame-failed", Map.of());
        XSound.matchXSound("BLOCK_NOTE_BLOCK_BASS").ifPresent(sound -> sound.play(player));
    }

    private void give(Player player, ItemStack item) {
        player.getInventory().addItem(item).values()
                .forEach(overflow -> player.getWorld().dropItemNaturally(player.getLocation(), overflow));
    }

    private int currentEnergy(UUID uniqueId) {
        long now = System.currentTimeMillis();
        RitualEnergy energy = ritualEnergy.computeIfAbsent(uniqueId, ignored -> new RitualEnergy(MAX_RITUAL_ENERGY, now));
        long rechargeCycles = (now - energy.lastRecharge) / ENERGY_RECHARGE_MILLIS;
        if (rechargeCycles > 0L && energy.amount < MAX_RITUAL_ENERGY) {
            energy.amount = Math.min(MAX_RITUAL_ENERGY, energy.amount + (int) rechargeCycles * ENERGY_RECHARGE_AMOUNT);
            energy.lastRecharge += rechargeCycles * ENERGY_RECHARGE_MILLIS;
        }
        return energy.amount;
    }

    private void spendEnergy(UUID uniqueId) {
        RitualEnergy energy = ritualEnergy.get(uniqueId);
        if (energy != null) energy.amount -= RITUAL_ENERGY_COST;
    }

    private void restoreEnergy(UUID uniqueId, int amount) {
        RitualEnergy energy = ritualEnergy.get(uniqueId);
        if (energy != null) energy.amount = Math.min(MAX_RITUAL_ENERGY, energy.amount + amount);
    }

    private static class RitualEnergy {
        private int amount;
        private long lastRecharge;

        private RitualEnergy(int amount, long lastRecharge) {
            this.amount = amount;
            this.lastRecharge = lastRecharge;
        }
    }

    private static class ActiveRitual {
        private final int requiredRunes;
        private final Inventory inventory;
        private final FlashSpeed speed;
        private final boolean hardRitual;
        private final List<Integer> sequence = new ArrayList<>();
        private int completedRunes;
        private int responseId;
        private boolean acceptingInput;
        private boolean completed;

        private ActiveRitual(int requiredRunes, Inventory inventory, FlashSpeed speed) {
            this.requiredRunes = requiredRunes;
            this.inventory = inventory;
            this.speed = speed;
            this.hardRitual = speed == FlashSpeed.VERY_FAST;
            int previousRune = -1;
            for (int index = 0; index < requiredRunes; index++) {
                int rune;
                do {
                    rune = ThreadLocalRandom.current().nextInt(RUNE_SLOTS.length);
                } while (rune == previousRune);
                sequence.add(rune);
                previousRune = rune;
            }
        }
    }

    private enum FlashSpeed {
        SLOW("&aLėtas", 20L, 6L),
        MEDIUM("&eVidutinis", 14L, 4L),
        FAST("&6Greitas", 9L, 3L),
        VERY_FAST("&cLabai greitas", 5L, 2L);

        private final String displayName;
        private final long flashTicks;
        private final long pauseTicks;

        FlashSpeed(String displayName, long flashTicks, long pauseTicks) {
            this.displayName = displayName;
            this.flashTicks = flashTicks;
            this.pauseTicks = pauseTicks;
        }

        private static FlashSpeed random() {
            FlashSpeed[] speeds = values();
            return speeds[ThreadLocalRandom.current().nextInt(speeds.length)];
        }
    }

    private enum RuneType {
        BATTLE("&d✦ Mūšio runa", "&7Paleidžia ugnies magijos sviedinį."),
        HEALING("&a✦ Gydymo runa", "&7Trumpam atstato gyvybingumą."),
        WARD("&b✦ Skydo runa", "&7Trumpam suteikia apsauginį skydą."),
        WIND("&f✦ Vėjo runa", "&7Nuneša tave žvilgsnio kryptimi.");

        private final String displayName;
        private final String description;

        RuneType(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        private static RuneType from(String name) {
            if (name == null) return BATTLE;
            try {
                return valueOf(name);
            } catch (IllegalArgumentException exception) {
                return BATTLE;
            }
        }
    }
}