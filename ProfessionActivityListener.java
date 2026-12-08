package com.server.professions.listener;

import com.cryptomorin.xseries.XMaterial;
import com.server.professions.ProfessionPlugin;
import com.server.professions.profession.PlayerProfessionProfile;
import com.server.professions.profession.ProfessionType;
import com.server.professions.quest.QuestType;
import com.server.professions.xp.XPSource;
import lombok.RequiredArgsConstructor;
import org.bukkit.NamespacedKey;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.BrewingStand;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.entity.Chicken;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Pig;
import org.bukkit.entity.Sheep;
import org.bukkit.entity.Wolf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityTameEvent;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.enchantment.PrepareItemEnchantEvent;
import org.bukkit.event.inventory.BrewEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.FurnaceExtractEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerShearEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantInventory;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.persistence.PersistentDataType;

import java.util.Collection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@RequiredArgsConstructor
public class ProfessionActivityListener implements Listener {
    private final ProfessionPlugin plugin;
    private final Map<org.bukkit.Location, UUID> brewingPlayers = new HashMap<>();
    private final Map<UUID, Set<Integer>> pendingTrades = new HashMap<>();
    private final Map<UUID, Set<String>> pendingCrafts = new HashMap<>();

    @EventHandler(priority = EventPriority.LOWEST)
    public void join(PlayerJoinEvent event) {
        plugin.getProfessionManager().loadPlayer(event.getPlayer());
    }

    @EventHandler public void quit(PlayerQuitEvent event) {
        plugin.getProfessionManager().savePlayer(event.getPlayer().getUniqueId());
        brewingPlayers.values().removeIf(uniqueId -> uniqueId.equals(event.getPlayer().getUniqueId()));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void breakBlock(BlockBreakEvent event) {
        if (event.isCancelled()) return;
        Player player = event.getPlayer();
        String material = XMaterial.matchXMaterial(event.getBlock().getType()).name();
        String cropAbove = XMaterial.matchXMaterial(event.getBlock().getRelative(org.bukkit.block.BlockFace.UP).getType()).name();
        if ((material.equals("DIRT") || material.equals("FARMLAND"))
                && isActivityConfigured(ProfessionType.FARMER, "harvest", cropAbove)
                && !hasProfession(player, ProfessionType.FARMER)) {
            event.setCancelled(true);
            return;
        }
        boolean farmerActivity = isActivityConfigured(ProfessionType.FARMER, "harvest", material);
        if (farmerActivity && !plugin.getAbilityManager().requireAction(player, ProfessionType.FARMER, XPSource.HARVEST_CROP, material)) {
            event.setCancelled(true);
            return;
        }
        boolean allowedToBreak = farmerActivity && plugin.getAbilityManager().hasWorkAccess(player, ProfessionType.FARMER);
        if (farmerActivity && !allowedToBreak) {
            event.setCancelled(true);
            plugin.getMessageUtil().message(player, "profession-required",
                    Map.of("profession", plugin.getMessageUtil().professionName(ProfessionType.FARMER)));
            return;
        }
        if ((material.equals("WHEAT") || material.equals("CARROTS") || material.equals("POTATOES")
                || material.equals("BEETROOTS") || material.equals("NETHER_WART") || material.equals("COCOA"))
                && event.getBlock().getBlockData() instanceof Ageable ageable && ageable.getAge() != ageable.getMaximumAge()) return;
        if (isCreative(player)) return;
        Collection<ItemStack> drops = event.getBlock().getDrops(player.getInventory().getItemInMainHand(), player);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (event.isCancelled() || !player.isOnline()) return;
            boolean placedFruit = (material.equals("PUMPKIN") || material.equals("MELON"))
                    && event.getBlock().getChunk().getPersistentDataContainer().has(fruitKey(event.getBlock()), PersistentDataType.BYTE);
            if (placedFruit) event.getBlock().getChunk().getPersistentDataContainer().remove(fruitKey(event.getBlock()));
            if (!placedFruit) applyDropAbilities(player, ProfessionType.FARMER, XPSource.HARVEST_CROP, "harvest", material, drops, event);
            if (!wasPlaced(event.getBlock())) {
                applyDropAbilities(player, ProfessionType.BLACKSMITH, XPSource.MINE_ORE, "mine", material, drops, event);
                if (!drops.isEmpty()) reward(player, ProfessionType.BLACKSMITH, "mine", material, XPSource.MINE_ORE, QuestType.MINE_ORE);
            }
            if (farmerActivity) replantCrop(player, event, material);
            if (!placedFruit) reward(player, ProfessionType.FARMER, "harvest", material, XPSource.HARVEST_CROP, QuestType.HARVEST_CROP);
            plugin.getQuestManager().recordDaily(player, QuestType.BREAK_BLOCK, material, 1);
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void placeBlock(BlockPlaceEvent event) {
        if (event.isCancelled()) return;
        Player player = event.getPlayer();
        String material = XMaterial.matchXMaterial(event.getBlockPlaced().getType()).name();
        if (isActivityConfigured(ProfessionType.FARMER, "harvest", material)
                || List.of("MELON_STEM", "PUMPKIN_STEM", "ATTACHED_MELON_STEM", "ATTACHED_PUMPKIN_STEM").contains(material)) {
            if (!plugin.getAbilityManager().requireAction(player, ProfessionType.FARMER, XPSource.HARVEST_CROP, material)) event.setCancelled(true);
            if (!event.isCancelled() && (material.equals("PUMPKIN") || material.equals("MELON"))) {
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (!event.isCancelled()) event.getBlockPlaced().getChunk().getPersistentDataContainer()
                            .set(fruitKey(event.getBlockPlaced()), PersistentDataType.BYTE, (byte) 1);
                });
            }
            return;
        }
        if (event.isCancelled() || isCreative(player)) return;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (event.isCancelled() || !player.isOnline()) return;
            if (!wasPlaced(event.getBlockPlaced())) {
                plugin.getQuestManager().recordDaily(player, QuestType.PLACE_BLOCK, material, 1);
            }
            markPlaced(event.getBlockPlaced());
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void markCreativePlacement(BlockPlaceEvent event) {
        if (isCreative(event.getPlayer())) markPlaced(event.getBlockPlaced());
    }

    private String blockPosition(org.bukkit.block.Block block) {
        return (block.getX() & 15) + "," + block.getY() + "," + (block.getZ() & 15);
    }

    private NamespacedKey fruitKey(org.bukkit.block.Block block) {
        return new NamespacedKey(plugin, "placed_fruit_" + (block.getX() & 15) + "_" + block.getY() + "_" + (block.getZ() & 15));
    }

    private boolean wasPlaced(org.bukkit.block.Block block) {
        String positions = block.getChunk().getPersistentDataContainer().get(new NamespacedKey(plugin, "worked_blocks"), PersistentDataType.STRING);
        return positions != null && positions.contains(";" + blockPosition(block) + ";");
    }

    private void markPlaced(org.bukkit.block.Block block) {
        if (wasPlaced(block)) return;
        NamespacedKey key = new NamespacedKey(plugin, "worked_blocks");
        String positions = block.getChunk().getPersistentDataContainer().getOrDefault(key, PersistentDataType.STRING, ";");
        block.getChunk().getPersistentDataContainer().set(key, PersistentDataType.STRING, positions + blockPosition(block) + ";");
    }

    @EventHandler(ignoreCancelled = true) public void plantCrop(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null || event.getItem() == null) return;
        String item = XMaterial.matchXMaterial(event.getItem().getType()).name();
        String soil = XMaterial.matchXMaterial(event.getClickedBlock().getType()).name();
        boolean planting = soil.equals("FARMLAND") && List.of("WHEAT_SEEDS", "CARROT", "POTATO", "BEETROOT_SEEDS", "MELON_SEEDS", "PUMPKIN_SEEDS").contains(item)
                || item.equals("NETHER_WART") && soil.equals("SOUL_SAND")
                || item.equals("COCOA_BEANS") && soil.equals("JUNGLE_LOG")
                || item.equals("SUGAR_CANE") && List.of("DIRT", "GRASS_BLOCK", "SAND", "RED_SAND", "SUGAR_CANE", "MUD").contains(soil);
        if (planting && !plugin.getAbilityManager().requireAction(event.getPlayer(), ProfessionType.FARMER, XPSource.HARVEST_CROP, item)) event.setCancelled(true);
    }

    @EventHandler public void trampleFarmland(PlayerInteractEvent event) {
        if (event.getAction() != Action.PHYSICAL || event.getClickedBlock() == null) return;
        if (!XMaterial.matchXMaterial(event.getClickedBlock().getType()).name().equals("FARMLAND")) return;
        if (!hasProfession(event.getPlayer(), ProfessionType.FARMER)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void openEnchantingTable(InventoryOpenEvent event) {
        if (event.getInventory().getType() != InventoryType.ENCHANTING
                || !(event.getPlayer() instanceof Player player)) return;
        if (!requireEnchantingTable(player)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void prepareEnchant(PrepareItemEnchantEvent event) {
        int limit = enchantingLevelLimit(event.getEnchanter());
        if (limit == 0) {
            event.setCancelled(true);
            return;
        }
        org.bukkit.enchantments.EnchantmentOffer[] offers = event.getOffers();
        for (int index = 0; index < offers.length; index++) {
            if (index >= limit) {
                offers[index] = null;
            } else if (offers[index] != null) {
                offers[index].setEnchantmentLevel(Math.min(offers[index].getEnchantmentLevel(), limit));
            }
        }
    }

    private int enchantingLevelLimit(Player player) {
        if (plugin.getAbilityManager().isRaceLeader(player)) return 3;
        return (int) plugin.getAbilityManager().bestValue(player, ProfessionType.ENCHANTER,
                "ENCHANT_LEVEL_LIMIT", XPSource.ENCHANT_ITEM);
    }

    private boolean requireEnchantingTable(Player player) {
        if (!hasProfession(player, ProfessionType.ENCHANTER)) return false;
        if (enchantingLevelLimit(player) > 0) return true;
        player.sendMessage(plugin.getMessageUtil().chat("&d🔒 &7Užbūrimo stalą gali naudoti nuo &f5 profesijos lygio&7. Atrakinimai: &f/profesijos"));
        return false;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true) public void enchant(EnchantItemEvent event) {
        if (!requireEnchantingTable(event.getEnchanter())) {
            event.setCancelled(true);
            return;
        }
        int limit = enchantingLevelLimit(event.getEnchanter());
        int tier = event.whichButton() + 1;
        if (tier < 1 || tier > 3) {
            event.setCancelled(true);
            return;
        }
        if (tier > limit) {
            event.setCancelled(true);
            int requiredLevel = tier == 2 ? 10 : 20;
            event.getEnchanter().sendMessage(plugin.getMessageUtil().chat("&d🔒 &7Šis užbūrimo stalo pasirinkimas atrakinamas nuo &f"
                    + requiredLevel + " profesijos lygio&7."));
            return;
        }
        event.getEnchantsToAdd().replaceAll((enchantment, level) -> Math.min(level, limit));
        if (isCreative(event.getEnchanter())) return;
        double reduction = plugin.getAbilityManager().bestValue(event.getEnchanter(), ProfessionType.ENCHANTER, "ENCHANT_COST_REDUCTION", XPSource.ENCHANT_ITEM);
        if (reduction > 0.0D) event.setExpLevelCost(Math.max(1, (int) Math.ceil(event.getExpLevelCost() * (1.0D - reduction / 100.0D))));
        long defaultXP = switch (tier) {
            case 1 -> 40L;
            case 2 -> 80L;
            default -> 140L;
        };
        long amount = plugin.getConfig().getLong("xp-sources.enchanter.enchant-tier-xp." + tier, defaultXP);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (event.isCancelled() || event.getEnchantsToAdd().isEmpty() || !event.getEnchanter().isOnline()) return;
            activity(event.getEnchanter(), ProfessionType.ENCHANTER, QuestType.ENCHANT_ITEM, "ENCHANT", 1, XPSource.ENCHANT_ITEM, amount);
            plugin.getQuestManager().recordDaily(event.getEnchanter(), QuestType.ENCHANT_ITEM, "ENCHANT", 1);
        });
    }
    @EventHandler(ignoreCancelled = true) public void useBrewingStand(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || !(event.getClickedBlock().getState() instanceof BrewingStand)) return;
        if (!hasProfession(event.getPlayer(), ProfessionType.ALCHEMIST)) {
            event.setCancelled(true);
            return;
        }
    }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void openBrewingStand(InventoryOpenEvent event) {
        if (event.getInventory().getType() == InventoryType.BREWING
                && event.getPlayer() instanceof Player player
                && !hasProfession(player, ProfessionType.ALCHEMIST)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void brewingInput(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)
                || !(event.getView().getTopInventory().getHolder() instanceof BrewingStand stand)) return;
        if (!hasProfession(player, ProfessionType.ALCHEMIST)) {
            event.setCancelled(true);
            return;
        }
        if (event.getRawSlot() < 0 || event.getRawSlot() >= 5 && !event.isShiftClick()) return;
        trackBrewingInput(player, stand, event);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void brewingInputDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)
                || !(event.getView().getTopInventory().getHolder() instanceof BrewingStand stand)) return;
        if (event.getRawSlots().stream().noneMatch(slot -> slot >= 0 && slot < 5)) return;
        if (!hasProfession(player, ProfessionType.ALCHEMIST)) {
            event.setCancelled(true);
            return;
        }
        trackBrewingInput(player, stand, event);
    }

    private void trackBrewingInput(Player player, BrewingStand stand, org.bukkit.event.Cancellable event) {
        if (!plugin.getAbilityManager().hasWorkAccess(player, ProfessionType.ALCHEMIST)) return;
        org.bukkit.inventory.BrewerInventory inventory = stand.getInventory();
        ItemStack[] before = new ItemStack[5];
        for (int slot = 0; slot < before.length; slot++) {
            ItemStack item = inventory.getItem(slot);
            before[slot] = item == null ? null : item.clone();
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (event.isCancelled() || !player.isOnline()) return;
            for (int slot = 0; slot < before.length; slot++) {
                ItemStack after = inventory.getItem(slot);
                if (after != null && !after.getType().isAir() && !after.equals(before[slot])) {
                    brewingPlayers.put(stand.getLocation(), player.getUniqueId());
                    return;
                }
            }
        });
    }

    @EventHandler public void brew(BrewEvent event) {
        if (event.isCancelled()) return;
        UUID uniqueId = brewingPlayers.get(event.getBlock().getLocation());
        Player player = uniqueId == null ? null : plugin.getServer().getPlayer(uniqueId);
        if (player == null || !plugin.getAbilityManager().hasWorkAccess(player, ProfessionType.ALCHEMIST)) {
            event.setCancelled(true);
            return;
        }
        List<ItemStack> results = new ArrayList<>();
        for (int slot = 0; slot < event.getResults().size(); slot++) {
            ItemStack result = event.getResults().get(slot);
            if (result == null || result.getType().isAir() || result.equals(event.getContents().getItem(slot))) continue;
            if (result != null && !result.getType().isAir() && !plugin.getAbilityManager().requireAction(player, ProfessionType.ALCHEMIST,
                    XPSource.BREW_POTION, XMaterial.matchXMaterial(result.getType()).name())) {
                event.setCancelled(true);
                return;
            }
            if (result.getItemMeta() instanceof org.bukkit.inventory.meta.PotionMeta meta && meta.getBasePotionType() != null) {
                String formula = meta.getBasePotionType().name();
                if (formula.startsWith("LONG_")) formula = formula.substring(5);
                if (!plugin.getAbilityManager().requireAction(player, ProfessionType.ALCHEMIST, XPSource.BREW_POTION, formula)) {
                    event.setCancelled(true);
                    return;
                }
            }
            results.add(result.clone());
        }
        if (isCreative(player)) return;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (event.isCancelled() || !player.isOnline()) return;
            if (!results.isEmpty() && plugin.getAbilityManager().roll(player, ProfessionType.ALCHEMIST, "BREW_FUEL_SAVE", XPSource.BREW_POTION)
                    && event.getBlock().getState() instanceof BrewingStand stand) {
                stand.setFuelLevel(Math.min(20, stand.getFuelLevel() + 1));
                stand.update();
            }
            for (ItemStack result : results) {
                if (!(result.getItemMeta() instanceof org.bukkit.inventory.meta.PotionMeta meta) || meta.getBasePotionType() == null
                        || java.util.Set.of("WATER", "AWKWARD", "MUNDANE", "THICK").contains(meta.getBasePotionType().name())) continue;
                String material = XMaterial.matchXMaterial(result.getType()).name();
                if (isActivityConfigured(ProfessionType.ALCHEMIST, "brew", material)) applyExtraBrew(player, result);
                String formula = meta.getBasePotionType().name();
                String baseFormula = formula.replaceFirst("^(LONG_|STRONG_)", "");
                Set<String> subjects = new HashSet<>(List.of(material, formula, baseFormula));
                if (isActivityConfigured(ProfessionType.ALCHEMIST, "brew", material)
                        && plugin.getAbilityManager().canPerform(player, ProfessionType.ALCHEMIST, XPSource.BREW_POTION, material)) {
                    plugin.getQuestManager().record(player, ProfessionType.ALCHEMIST, QuestType.BREW_POTION, subjects, result.getAmount());
                    plugin.getXPManager().addXP(player, ProfessionType.ALCHEMIST,
                            plugin.getXPManager().workXp(ProfessionType.ALCHEMIST, "brew", material) * result.getAmount(), XPSource.BREW_POTION);
                }
                plugin.getQuestManager().recordDaily(player, QuestType.BREW_POTION, subjects, result.getAmount());
            }
        });
    }
    @EventHandler public void craft(CraftItemEvent event) {
        if (event.isCancelled()) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;
        String material = XMaterial.matchXMaterial(event.getRecipe().getResult().getType()).name();
        if (isArmorOrTool(material) && !material.equals("FISHING_ROD") && !material.startsWith("WOODEN_")
                && (!hasProfession(player, ProfessionType.BLACKSMITH)
                || !plugin.getAbilityManager().requireAction(player, ProfessionType.BLACKSMITH, XPSource.CRAFT_ITEM, toolTier(material)))) {
            event.setCancelled(true);
            return;
        }
        if (isActivityConfigured(ProfessionType.BAKER, "craft", material)
                && !plugin.getAbilityManager().requireAction(player, ProfessionType.BAKER, XPSource.CRAFT_ITEM, material)) {
            event.setCancelled(true);
            return;
        }
        if (isCreative(player)) return;
        ItemStack current = event.getCurrentItem();
        if (current == null || current.getType().isAir()) return;
        if (!plugin.getFoodQualityManager().canCraft(player, current, event.getInventory().getMatrix())) {
            event.setCancelled(true);
            return;
        }
        ItemStack result = plugin.getFoodQualityManager().prepareCraft(player, current.clone(), event.getInventory().getMatrix());
        event.setCurrentItem(result);
        Set<String> pending = pendingCrafts.computeIfAbsent(player.getUniqueId(), ignored -> new HashSet<>());
        if (!pending.add(material)) return;
        long beforeAmount = playerItemAmount(player, result);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            pending.remove(material);
            if (pending.isEmpty()) pendingCrafts.remove(player.getUniqueId(), pending);
            if (event.isCancelled() || !player.isOnline()) return;
            long craftedAmount = playerItemAmount(player, result) - beforeAmount;
            if (craftedAmount > 0) {
                if (plugin.getMedicineManager().medicineType(result).isPresent()) {
                    long xp = plugin.getConfig().getLong("xp-sources.baker.medicine-xp", 30L);
                    plugin.getXPManager().addXP(player, ProfessionType.BAKER, xp * craftedAmount, XPSource.CRAFT_ITEM);
                } else {
                    recordCraft(player, material, result, craftedAmount);
                }
            }
        });
    }

    private void recordCraft(Player player, String material, ItemStack result, long craftedAmount) {
        if (isActivityConfigured(ProfessionType.BAKER, "craft", material)) applyExtraCraft(player, result);
        reward(player, ProfessionType.BAKER, "craft", material, XPSource.CRAFT_ITEM, QuestType.CRAFT_ITEM, craftedAmount);
        reward(player, ProfessionType.ALCHEMIST, "craft", material, XPSource.CRAFT_ITEM, QuestType.CRAFT_ITEM, craftedAmount);
        activity(player, ProfessionType.BLACKSMITH, QuestType.CRAFT_ITEM, material, craftedAmount);
        plugin.getQuestManager().record(player, ProfessionType.FARMER, QuestType.CRAFT_ITEM, material, craftedAmount);
        plugin.getQuestManager().record(player, ProfessionType.ENCHANTER, QuestType.CRAFT_ITEM, material, craftedAmount);
        if (!isActivityConfigured(ProfessionType.ALCHEMIST, "craft", material)) {
            plugin.getQuestManager().record(player, ProfessionType.ALCHEMIST, QuestType.CRAFT_ITEM, material, craftedAmount);
        }
        plugin.getQuestManager().record(player, ProfessionType.SHEPHERD, QuestType.CRAFT_ITEM, material, craftedAmount);
        plugin.getQuestManager().recordDaily(player, QuestType.CRAFT_ITEM, material, craftedAmount);
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void dropItem(PlayerDropItemEvent event) {
        event.getItemDrop().getPersistentDataContainer().set(new NamespacedKey(plugin, "player_dropped"), PersistentDataType.BYTE, (byte) 1);
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void mergeItem(ItemMergeEvent event) {
        NamespacedKey key = new NamespacedKey(plugin, "player_dropped");
        if (event.getEntity().getPersistentDataContainer().has(key, PersistentDataType.BYTE)) {
            event.getTarget().getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        }
    }
    @EventHandler public void collectItem(EntityPickupItemEvent event) {
        if (event.isCancelled() || !(event.getEntity() instanceof Player player) || isCreative(player)) return;
        if (event.getItem().getPersistentDataContainer().has(new NamespacedKey(plugin, "player_dropped"), PersistentDataType.BYTE)) return;
        ItemStack item = event.getItem().getItemStack();
        if (item == null || item.getType().isAir()) return;
        String material = XMaterial.matchXMaterial(item.getType()).name();
        plugin.getQuestManager().record(player, ProfessionType.FARMER, QuestType.COLLECT_ITEM, material, item.getAmount());
        plugin.getQuestManager().record(player, ProfessionType.ENCHANTER, QuestType.COLLECT_ITEM, material, item.getAmount());
        plugin.getQuestManager().record(player, ProfessionType.ALCHEMIST, QuestType.COLLECT_ITEM, material, item.getAmount());
        plugin.getQuestManager().record(player, ProfessionType.SHEPHERD, QuestType.COLLECT_ITEM, material, item.getAmount());
    }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void enterLoveMode(org.bukkit.event.entity.EntityEnterLoveModeEvent event) {
        if (event.getHumanEntity() instanceof Player player
                && !plugin.getAbilityManager().requireAction(player, ProfessionType.SHEPHERD,
                XPSource.BREED_ENTITY, event.getEntity().getType().name())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void breedAnimal(EntityBreedEvent event) {
        if (!(event.getBreeder() instanceof Player player)) return;
        String animal = event.getEntity().getType().name();
        if (!plugin.getAbilityManager().requireAction(player, ProfessionType.SHEPHERD, XPSource.BREED_ENTITY, animal)) {
            event.setCancelled(true);
            return;
        }
        if (isCreative(player)) return;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (event.isCancelled() || !player.isOnline()) return;
            double reduction = plugin.getAbilityManager().bestValue(player, ProfessionType.SHEPHERD, "BREED_COOLDOWN_REDUCTION", XPSource.BREED_ENTITY);
            for (org.bukkit.entity.LivingEntity parent : List.of(event.getMother(), event.getFather())) {
                if (parent instanceof org.bukkit.entity.Breedable animalParent && animalParent.getAge() > 0) {
                    animalParent.setAge((int) Math.round(animalParent.getAge() * (1.0D - reduction / 100.0D)));
                }
            }
            double growth = plugin.getAbilityManager().bestValue(player, ProfessionType.SHEPHERD, "BABY_GROWTH", XPSource.BREED_ENTITY);
            if (event.getEntity() instanceof org.bukkit.entity.Breedable child && child.getAge() < 0) {
                child.setAge((int) Math.round(child.getAge() * (1.0D - growth / 100.0D)));
            }
            activity(player, ProfessionType.SHEPHERD, QuestType.BREED_ENTITY, animal, 1);
            plugin.getQuestManager().recordDaily(player, QuestType.BREED_ENTITY, animal, 1);
        });
    }
    @EventHandler public void killAnimal(EntityDeathEvent event) {
        Player player = event.getEntity().getKiller();
        if (player == null || isCreative(player)) return;
        String animal = farmAnimal(event.getEntity());
        if (animal != null) plugin.getQuestManager().record(player, ProfessionType.FARMER, QuestType.KILL_ENTITY, animal, 1);
        plugin.getQuestManager().record(player, ProfessionType.SHEPHERD, QuestType.KILL_ENTITY, event.getEntity().getType().name(), 1);
        activity(player, ProfessionType.ENCHANTER, QuestType.KILL_ENTITY, event.getEntity().getType().name(), 1);
        activity(player, ProfessionType.ALCHEMIST, QuestType.KILL_ENTITY, event.getEntity().getType().name(), 1);
    }
    @EventHandler(ignoreCancelled = true) public void eatFood(PlayerItemConsumeEvent event) {
        if (isCreative(event.getPlayer()) || !event.getItem().getType().isEdible()) return;
        activity(event.getPlayer(), ProfessionType.FARMER, QuestType.EAT_FOOD, "FOOD", 1);
        activity(event.getPlayer(), ProfessionType.BAKER, QuestType.EAT_FOOD, "FOOD", 1);
        activity(event.getPlayer(), ProfessionType.MERCHANT, QuestType.EAT_FOOD, "FOOD", 1);
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void collectHoneyBottle(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null || event.getItem() == null || isCreative(event.getPlayer())) return;
        String itemMaterial = XMaterial.matchXMaterial(event.getItem().getType()).name();
        String blockMaterial = XMaterial.matchXMaterial(event.getClickedBlock().getType()).name();
        if ((!itemMaterial.equals("GLASS_BOTTLE") && !itemMaterial.equals("SHEARS"))
                || (!blockMaterial.equals("BEEHIVE") && !blockMaterial.equals("BEE_NEST"))
                || !(event.getClickedBlock().getBlockData() instanceof org.bukkit.block.data.type.Beehive hive)
                || hive.getHoneyLevel() < hive.getMaximumHoneyLevel()) return;
        Player player = event.getPlayer();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (event.isCancelled() || !player.isOnline()
                    || !(event.getClickedBlock().getBlockData() instanceof org.bukkit.block.data.type.Beehive after)
                    || after.getHoneyLevel() >= hive.getMaximumHoneyLevel()) return;
            if (itemMaterial.equals("GLASS_BOTTLE")) {
                activity(player, ProfessionType.FARMER, QuestType.COLLECT_ITEM, "HONEY_BOTTLE", 1);
            } else {
                long xp = plugin.getConfig().getLong("activity-xp.farmer.COLLECT_ITEM", 8L);
                if (plugin.getAbilityManager().canPerform(player, ProfessionType.FARMER, XPSource.COLLECT_ITEM, "HONEYCOMB")) {
                    plugin.getXPManager().addXP(player, ProfessionType.FARMER, xp * 3L, XPSource.COLLECT_ITEM);
                }
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void shearSheep(PlayerShearEntityEvent event) {
        if (!(event.getEntity() instanceof Sheep sheep) || isCreative(event.getPlayer()) || sheep.isSheared()) return;
        Player player = event.getPlayer();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (event.isCancelled() || !player.isOnline() || !sheep.isSheared()) return;
            plugin.getQuestManager().record(player, ProfessionType.SHEPHERD, QuestType.COLLECT_ITEM, "SHEAR_SHEEP", 1);
            if (plugin.getAbilityManager().roll(player, ProfessionType.SHEPHERD, "WOOL_BONUS", XPSource.COLLECT_ITEM)) {
                XMaterial.matchXMaterial(sheep.getColor().name() + "_WOOL").map(XMaterial::parseItem)
                        .ifPresent(wool -> sheep.getWorld().dropItemNaturally(sheep.getLocation(), wool));
            }
            if (!plugin.getAbilityManager().canPerform(player, ProfessionType.FARMER, XPSource.COLLECT_ITEM, "WOOL")) return;
            plugin.getXPManager().addXP(player, ProfessionType.FARMER,
                    plugin.getConfig().getLong("activity-xp.farmer.COLLECT_ITEM", 8L), XPSource.COLLECT_ITEM);
        });
    }
    @EventHandler public void fillMilkBucket(PlayerBucketFillEvent event) {
        if (event.isCancelled() || isCreative(event.getPlayer())) return;
        String material = XMaterial.matchXMaterial(event.getItemStack().getType()).name();
        activity(event.getPlayer(), ProfessionType.FARMER, QuestType.COLLECT_ITEM, material, event.getItemStack().getAmount());
        plugin.getQuestManager().record(event.getPlayer(), ProfessionType.SHEPHERD, QuestType.COLLECT_ITEM, material, event.getItemStack().getAmount());
    }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void tameAnimal(EntityTameEvent event) {
        if (!(event.getOwner() instanceof Player player)) return;
        String animal = event.getEntity().getType().name();
        if (!plugin.getAbilityManager().requireAction(player, ProfessionType.SHEPHERD, XPSource.TAME_ENTITY, animal)) {
            event.setCancelled(true);
            return;
        }
        if (isCreative(player)) return;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (event.isCancelled() || !player.isOnline()) return;
            activity(player, ProfessionType.SHEPHERD, QuestType.TAME_ENTITY, animal, 1);
            plugin.getQuestManager().recordDaily(player, QuestType.TAME_ENTITY, animal, 1);
        });
    }
    @EventHandler public void tradeWithVillager(PlayerInteractEntityEvent event) {
        if (event.getRightClicked() instanceof Villager && !hasProfession(event.getPlayer(), ProfessionType.MERCHANT)) {
            event.setCancelled(true);
        }
    }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void careForAnimal(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        if (event.getHand() != org.bukkit.inventory.EquipmentSlot.HAND || !player.isSneaking() || isCreative(player)
                || !(event.getRightClicked() instanceof org.bukkit.entity.Animals animal)
                || !plugin.getProfessionManager().hasProfession(player.getUniqueId(), ProfessionType.SHEPHERD)) return;
        ItemStack food = player.getInventory().getItemInMainHand();
        if (!XMaterial.matchXMaterial(food.getType()).name().equals("WHEAT")
                || !Set.of("COW", "SHEEP", "GOAT", "HORSE", "DONKEY", "MULE", "LLAMA", "TRADER_LLAMA", "MUSHROOM_COW", "MOOSHROOM").contains(animal.getType().name())) return;
        if (!plugin.getAbilityManager().requireAction(player, ProfessionType.SHEPHERD, XPSource.BREED_ENTITY, animal.getType().name())) {
            event.setCancelled(true);
            return;
        }
        double healing = plugin.getAbilityManager().bestValue(player, ProfessionType.SHEPHERD, "ANIMAL_CARE_HEAL", XPSource.COLLECT_ITEM);
        if (healing <= 0 || animal.getHealth() >= animal.getMaxHealth()) return;
        event.setCancelled(true);
        if (animal instanceof org.bukkit.entity.Tameable pet && pet.isTamed()
                && (pet.getOwner() == null || !player.getUniqueId().equals(pet.getOwner().getUniqueId()))) return;
        NamespacedKey key = new NamespacedKey(plugin, "animal_care_at");
        long now = System.currentTimeMillis();
        if (now - animal.getPersistentDataContainer().getOrDefault(key, PersistentDataType.LONG, 0L) < 60_000L) return;
        animal.setHealth(Math.min(animal.getMaxHealth(), animal.getHealth() + healing));
        animal.getPersistentDataContainer().set(key, PersistentDataType.LONG, now);
        food.setAmount(food.getAmount() - 1);
        activity(player, ProfessionType.SHEPHERD, QuestType.COLLECT_ITEM, "ANIMAL_CARE", 1);
        plugin.getMessageUtil().actionBar(player, "shepherd-animal-care", Map.of("health", String.valueOf((int) healing)));
    }
    @EventHandler public void completeMerchantTrade(InventoryClickEvent event) {
        if (event.isCancelled() || !(event.getWhoClicked() instanceof Player player) || isCreative(player)) return;
        if (event.getView().getTopInventory().getType() != InventoryType.MERCHANT || event.getSlotType() != InventoryType.SlotType.RESULT) return;
        if (!(event.getView().getTopInventory() instanceof MerchantInventory merchantInventory)) return;
        MerchantRecipe recipe = merchantInventory.getSelectedRecipe();
        if (recipe == null) return;
        if (!plugin.getAbilityManager().requireAction(player, ProfessionType.MERCHANT, XPSource.TRADE,
                XMaterial.matchXMaterial(recipe.getResult().getType()).name())) {
            event.setCancelled(true);
            return;
        }
        int recipeIndex = merchantInventory.getSelectedRecipeIndex();
        org.bukkit.inventory.Merchant merchant = merchantInventory.getMerchant();
        if (recipeIndex < 0 || recipeIndex >= merchant.getRecipeCount()) return;
        int usesBefore = merchant.getRecipe(recipeIndex).getUses();
        Set<Integer> pending = pendingTrades.computeIfAbsent(player.getUniqueId(), ignored -> new HashSet<>());
        if (!pending.add(recipeIndex)) return;
        ItemStack result = recipe.getResult();
        if (result == null || result.getType().isAir()) {
            pending.remove(recipeIndex);
            return;
        }
        String material = XMaterial.matchXMaterial(result.getType()).name();
        List<ItemStack> ingredients = new ArrayList<>();
        List<ItemStack> costs = recipe.getIngredients();
        for (int index = 0; index < costs.size(); index++) {
            ItemStack ingredient = index == 0 ? recipe.getAdjustedIngredient1() : costs.get(index);
            if (ingredient != null && !ingredient.getType().isAir()) ingredients.add(ingredient.clone());
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            pending.remove(recipeIndex);
            if (pending.isEmpty()) pendingTrades.remove(player.getUniqueId(), pending);
            if (event.isCancelled() || !player.isOnline()
                    || !plugin.getAbilityManager().canPerform(player, ProfessionType.MERCHANT, XPSource.TRADE, material)) return;
            if (recipeIndex >= merchant.getRecipeCount()) return;
            MerchantRecipe live = merchant.getRecipe(recipeIndex);
            if (!live.getResult().equals(result) || !live.getIngredients().equals(recipe.getIngredients())) return;
            long trades = live.getUses() - usesBefore;
            if (trades <= 0) return;
            long gainedAmount = trades * result.getAmount();
            if (plugin.getAbilityManager().roll(player, ProfessionType.MERCHANT, "BONUS_DROP_CHANCE", XPSource.TRADE)) {
                Map<Integer, ItemStack> overflow = player.getInventory().addItem(result.clone());
                overflow.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
            }
            activity(player, ProfessionType.MERCHANT, QuestType.TRADE, "VILLAGER", trades);
            double healing = plugin.getAbilityManager().bestValue(player, ProfessionType.MERCHANT, "TRADE_HEAL", XPSource.TRADE);
            if (healing > 0) player.setHealth(Math.min(player.getMaxHealth(), player.getHealth() + healing));
            plugin.getQuestManager().record(player, ProfessionType.MERCHANT, QuestType.BUY_ITEM, material, gainedAmount);
            plugin.getQuestManager().recordDaily(player, QuestType.BUY_ITEM, material, gainedAmount);
            if (material.equals("EMERALD")) {
                plugin.getQuestManager().record(player, ProfessionType.MERCHANT, QuestType.SELL_ITEM, material, gainedAmount);
            }
            for (ItemStack ingredient : ingredients) {
                String ingredientMaterial = XMaterial.matchXMaterial(ingredient.getType()).name();
                long ingredientAmount = (long) ingredient.getAmount() * trades;
                if (!ingredientMaterial.equals("EMERALD")) {
                    plugin.getQuestManager().record(player, ProfessionType.MERCHANT, QuestType.SELL_ITEM, ingredientMaterial, ingredientAmount);
                } else {
                    plugin.getQuestManager().record(player, ProfessionType.MERCHANT, QuestType.BUY_ITEM, ingredientMaterial, ingredientAmount);
                }
            }
        });
    }
    @EventHandler public void takeSmeltedItem(FurnaceExtractEvent event) {
        Player player = event.getPlayer();
        if (isCreative(player)) return;
        String material = XMaterial.matchXMaterial(event.getItemType()).name();
        long amount = event.getItemAmount();
        if (isActivityConfigured(ProfessionType.BLACKSMITH, "smelt", material)
                && plugin.getAbilityManager().canPerform(player, ProfessionType.BLACKSMITH, XPSource.SMELT_ITEM, material)
                && plugin.getAbilityManager().roll(player, ProfessionType.BLACKSMITH, "BONUS_DROP_CHANCE", XPSource.SMELT_ITEM)) {
            player.getWorld().dropItemNaturally(player.getLocation(), new ItemStack(event.getItemType(), 1));
        }
        if (isActivityConfigured(ProfessionType.BLACKSMITH, "smelt", material)
                && plugin.getAbilityManager().canPerform(player, ProfessionType.BLACKSMITH, XPSource.SMELT_ITEM, material)
                && plugin.getAbilityManager().roll(player, ProfessionType.BLACKSMITH, "DOUBLE_DROP_CHANCE", XPSource.SMELT_ITEM)) {
            player.getWorld().dropItemNaturally(player.getLocation(), new ItemStack(event.getItemType(), 1));
        }
        reward(player, ProfessionType.BLACKSMITH, "smelt", material, XPSource.SMELT_ITEM, QuestType.SMELT_ITEM, amount);
        if (isActivityConfigured(ProfessionType.BAKER, "smelt", material)
                && plugin.getAbilityManager().roll(player, ProfessionType.BAKER, "BONUS_DROP_CHANCE", XPSource.SMELT_ITEM)) {
            player.getWorld().dropItemNaturally(player.getLocation(), plugin.getFoodQualityManager()
                    .prepareFood(player, new ItemStack(event.getItemType(), 1), true));
        }
        reward(player, ProfessionType.BAKER, "smelt", material, XPSource.SMELT_ITEM, QuestType.SMELT_ITEM, amount);
        reward(player, ProfessionType.ALCHEMIST, "smelt", material, XPSource.SMELT_ITEM, QuestType.SMELT_ITEM, amount);
        plugin.getQuestManager().recordDaily(player, QuestType.SMELT_ITEM, material, amount);
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void catchFish(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH
                || !(event.getCaught() instanceof org.bukkit.entity.Item caught)) return;
        Player player = event.getPlayer();
        if (isCreative(player)) return;
        ItemStack item = caught.getItemStack();
        String material = XMaterial.matchXMaterial(item.getType()).name();
        if (!Set.of("COD", "SALMON", "TROPICAL_FISH", "PUFFERFISH").contains(material)) return;
        int amount = item.getAmount();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (event.isCancelled() || !player.isOnline()) return;
            PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
            if (profile == null) return;
            for (ProfessionType profession : new ArrayList<>(profile.getSelectedProfessions())) {
                plugin.getQuestManager().record(player, profession, QuestType.FISH, material, amount);
            }
            plugin.getQuestManager().recordDaily(player, QuestType.FISH, material, amount);
        });
    }

    private void reward(Player player, ProfessionType profession, String group, String material, XPSource source, QuestType questType) {
        reward(player, profession, group, material, source, questType, 1);
    }

    private void reward(Player player, ProfessionType profession, String group, String material, XPSource source, QuestType questType, long questAmount) {
        if (!isActivityConfigured(profession, group, material)) return;
        long amount = plugin.getXPManager().workXp(profession, group, material);
        activity(player, profession, questType, material, questAmount, source, amount);
        if (questType == QuestType.HARVEST_CROP || questType == QuestType.MINE_ORE) {
            plugin.getQuestManager().recordDaily(player, questType, material, questAmount);
        }
    }

    private void activity(Player player, ProfessionType profession, QuestType questType, String subject, long amount) {
        long xp = plugin.getConfig().getLong("activity-xp." + profession.key() + "." + questType.name(), 0L);
        String group = switch (questType) {
            case CRAFT_ITEM -> "craft";
            case SMELT_ITEM -> "smelt";
            case KILL_ENTITY -> "kill";
            default -> null;
        };
        if (group != null) xp = plugin.getConfig().getLong("xp-sources." + profession.key() + "." + group + "." + subject, xp);
        activity(player, profession, questType, subject, amount, sourceFor(questType), xp);
    }

    private void activity(Player player, ProfessionType profession, QuestType questType, String subject, long amount, XPSource source, long xpPerAction) {
        if (amount <= 0) return;
        if (!plugin.getAbilityManager().canPerform(player, profession, source,
                profession == ProfessionType.BLACKSMITH && source == XPSource.CRAFT_ITEM ? toolTier(subject) : subject)) return;
        plugin.getQuestManager().record(player, profession, questType, subject, amount);
        if (xpPerAction > 0 && plugin.getXPManager().acceptsActivity(profession, source, subject)) {
            plugin.getXPManager().addXP(player, profession, xpPerAction * amount, source);
        }
    }

    private XPSource sourceFor(QuestType questType) {
        return switch (questType) {
            case BREAK_BLOCK -> XPSource.BREAK_BLOCK;
            case BREED_ENTITY -> XPSource.BREED_ENTITY;
            case KILL_ENTITY -> XPSource.KILL_ENTITY;
            case COLLECT_ITEM -> XPSource.COLLECT_ITEM;
            case EAT_FOOD -> XPSource.EAT_FOOD;
            case TAME_ENTITY -> XPSource.TAME_ENTITY;
            case WALK_DISTANCE -> XPSource.WALK_DISTANCE;
            case SWIM_DISTANCE -> XPSource.SWIM_DISTANCE;
            case BOAT_DISTANCE -> XPSource.BOAT_DISTANCE;
            case TRADE -> XPSource.TRADE;
            case SELL_ITEM -> XPSource.SELL_ITEM;
            case BUY_ITEM -> XPSource.BUY_ITEM;
            case CRAFT_ITEM, CONVERT_ITEM -> XPSource.CRAFT_ITEM;
            case SMELT_ITEM -> XPSource.SMELT_ITEM;
            case FISH -> XPSource.FISH;
            case ENCHANT_ITEM -> XPSource.ENCHANT_ITEM;
            case BREW_POTION -> XPSource.BREW_POTION;
            case HARVEST_CROP -> XPSource.HARVEST_CROP;
            case MINE_ORE -> XPSource.MINE_ORE;
            case PLACE_BLOCK -> XPSource.PLACE_BLOCK;
            case HEAL_PLAYER -> XPSource.HEAL_PLAYER;
            case EARN_MONEY -> XPSource.SELL_ITEM;
        };
    }

    private long playerItemAmount(Player player, ItemStack target) {
        if (target == null) return 0;
        long amount = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && (item.isSimilar(target) || plugin.getFoodQualityManager().isManagedFood(target)
                    && item.getType() == target.getType())) amount += item.getAmount();
        }
        ItemStack cursor = player.getItemOnCursor();
        if (cursor != null && (cursor.isSimilar(target) || plugin.getFoodQualityManager().isManagedFood(target)
                && cursor.getType() == target.getType())) amount += cursor.getAmount();
        return amount;
    }

    private boolean isActivityConfigured(ProfessionType profession, String group, String material) {
        return plugin.getXPManager().workXp(profession, group, material) > 0L;
    }

    private boolean isArmorOrTool(String material) {
        return material.endsWith("_HELMET")
                || material.endsWith("_CHESTPLATE")
                || material.endsWith("_LEGGINGS")
                || material.endsWith("_BOOTS")
                || material.endsWith("_SWORD")
                || material.endsWith("_PICKAXE")
                || material.endsWith("_AXE")
                || material.endsWith("_SHOVEL")
                || material.endsWith("_HOE")
                || material.equals("BOW")
                || material.equals("CROSSBOW")
                || material.equals("TRIDENT")
                || material.equals("MACE")
                || material.equals("SHEARS")
                || material.equals("FLINT_AND_STEEL")
                || material.equals("FISHING_ROD")
                || material.equals("BRUSH")
                || material.equals("SHIELD")
                || material.equals("ELYTRA");
    }

    private String toolTier(String material) {
        if (material.equals("SHIELD") || material.equals("SHEARS")) return "IRON";
        int separator = material.indexOf('_');
        return separator < 0 ? material : material.substring(0, separator);
    }

    private boolean hasProfession(Player player, ProfessionType profession) {
        if (plugin.getAbilityManager().hasWorkAccess(player, profession)) return true;
        plugin.getMessageUtil().message(player, "profession-required", Map.of("profession", plugin.getMessageUtil().professionName(profession)));
        return false;
    }

    private boolean isCreative(Player player) {
        return "CREATIVE".equals(player.getGameMode().name());
    }

    private String farmAnimal(org.bukkit.entity.Entity entity) {
        if (entity instanceof Chicken) return "CHICKEN";
        if (entity instanceof Sheep) return "SHEEP";
        if (entity instanceof Cow) return "COW";
        if (entity instanceof Pig) return "PIG";
        return null;
    }

    private void applyDropAbilities(Player player, ProfessionType profession, XPSource source, String group, String material, Collection<ItemStack> drops, BlockBreakEvent event) {
        if (!isActivityConfigured(profession, group, material)
                || !plugin.getAbilityManager().canPerform(player, profession, source, material)) return;
        int copies = 0;
        if (plugin.getAbilityManager().roll(player, profession, "BONUS_DROP_CHANCE", source)) copies++;
        if (plugin.getAbilityManager().roll(player, profession, "DOUBLE_DROP_CHANCE", source)) copies++;
        if (plugin.getAbilityManager().roll(player, profession, "TRIPLE_DROP_CHANCE", source)) copies += 2;
        for (int copy = 0; copy < copies; copy++) {
            for (ItemStack drop : drops) event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), drop.clone());
        }
    }

    private void replantCrop(Player player, BlockBreakEvent event, String material) {
        if (!List.of("WHEAT", "CARROTS", "POTATOES", "BEETROOTS", "NETHER_WART").contains(material)
                || !(event.getBlock().getBlockData() instanceof Ageable)) return;
        boolean grown = plugin.getAbilityManager().roll(player, ProfessionType.FARMER, "CROP_GROW_CHANCE", XPSource.HARVEST_CROP);
        if (!grown && !plugin.getAbilityManager().roll(player, ProfessionType.FARMER, "AUTO_REPLANT_CHANCE", XPSource.HARVEST_CROP)) return;
        org.bukkit.Location location = event.getBlock().getLocation();
        String seedName = switch (material) {
            case "WHEAT" -> "WHEAT_SEEDS";
            case "CARROTS" -> "CARROT";
            case "POTATOES" -> "POTATO";
            case "BEETROOTS" -> "BEETROOT_SEEDS";
            default -> "NETHER_WART";
        };
        XMaterial.matchXMaterial(material).map(XMaterial::parseMaterial).ifPresent(crop -> plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (event.isCancelled() || !player.isOnline() || !location.getBlock().getType().isAir()
                    || !plugin.getAbilityManager().canPerform(player, ProfessionType.FARMER, XPSource.HARVEST_CROP, material)) return;
            ItemStack seed = XMaterial.matchXMaterial(seedName).map(XMaterial::parseItem).orElse(null);
            if (seed == null || !player.getInventory().containsAtLeast(seed, 1)) return;
            player.getInventory().removeItem(seed);
            location.getBlock().setType(crop);
            if (grown && location.getBlock().getBlockData() instanceof Ageable ageable) {
                ageable.setAge(Math.min(1, ageable.getMaximumAge()));
                location.getBlock().setBlockData(ageable);
            }
        }));
    }

    private void applyExtraCraft(Player player, ItemStack result) {
        if (!plugin.getAbilityManager().roll(player, ProfessionType.BAKER, "BONUS_DROP_CHANCE", XPSource.CRAFT_ITEM)) return;
        Map<Integer, ItemStack> overflow = player.getInventory().addItem(result.clone());
        overflow.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
    }

    private void applyExtraBrew(Player player, ItemStack result) {
        if (!plugin.getAbilityManager().roll(player, ProfessionType.ALCHEMIST, "BONUS_DROP_CHANCE", XPSource.BREW_POTION)) return;
        Map<Integer, ItemStack> overflow = player.getInventory().addItem(result.clone());
        overflow.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
    }

}