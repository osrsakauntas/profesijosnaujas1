package com.server.professions.disease;

import com.cryptomorin.xseries.XMaterial;
import com.server.professions.ProfessionPlugin;
import com.server.professions.profession.PlayerProfessionProfile;
import com.server.professions.profession.ProfessionType;
import lombok.RequiredArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionType;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@RequiredArgsConstructor
public class MedicineManager implements Listener {
    private final ProfessionPlugin plugin;

    public void registerRecipes() {
        for (String removed : List.of("allergy", "cough", "fatigue", "dehydration")) {
            Bukkit.removeRecipe(new NamespacedKey(plugin, "medicine_" + removed));
        }
        for (DiseaseType disease : DiseaseType.values()) {
            NamespacedKey key = new NamespacedKey(plugin, "medicine_" + disease.name().toLowerCase(Locale.ROOT));
            Bukkit.removeRecipe(key);
            ShapelessRecipe recipe = new ShapelessRecipe(key, createMedicine(disease));
            for (String ingredient : ingredients(disease)) {
                if (ingredient.equals("WATER_BOTTLE")) {
                    recipe.addIngredient(new RecipeChoice.ExactChoice(waterBottle()));
                } else {
                    recipe.addIngredient(XMaterial.matchXMaterial(ingredient).map(XMaterial::parseMaterial).orElseThrow());
                }
            }
            Bukkit.addRecipe(recipe);
        }
    }

    public ItemStack createMedicine(DiseaseType disease) {
        ItemStack item = waterBottle();
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(plugin.getMessageUtil().guiName(disease.getMedicineName()));
        meta.setLore(plugin.getMessageUtil().guiLore(List.of(
                "&8GYDOMOJI PRIEMONĖ", "", "&dPaskirtis",
                "&7Gydo: &f" + disease.getDisplayName(),
                "&7Reikia dozių: &f" + disease.getRequiredDoses(), "",
                "&7Gamina tik Kepėjas / Gyduonis. Vienas gėrimas — viena dozė.",
                "&d▶ &fIšgerk, kai sergi šia liga."
        )));
        meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "medicine"), PersistentDataType.STRING, disease.name());
        item.setItemMeta(meta);
        return item;
    }

    public Optional<DiseaseType> medicineType(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return Optional.empty();
        String id = item.getItemMeta().getPersistentDataContainer().get(new NamespacedKey(plugin, "medicine"), PersistentDataType.STRING);
        if (id == null) return Optional.empty();
        try {
            return Optional.of(DiseaseType.valueOf(id));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    public List<String> ingredients(DiseaseType disease) {
        return switch (disease) {
            case COLD -> List.of("WATER_BOTTLE", "SWEET_BERRIES", "HONEY_BOTTLE");
            case MIGRAINE -> List.of("WATER_BOTTLE", "POPPY", "COCOA_BEANS");
            case FOOD_POISONING -> List.of("WATER_BOTTLE", "CHARCOAL", "SUGAR");
            case SUNSTROKE -> List.of("WATER_BOTTLE", "MELON_SLICE", "SNOWBALL");
        };
    }

    public String recipeText(DiseaseType disease) {
        return ingredients(disease).stream().map(this::displayIngredient)
                .reduce((first, second) -> first + " &7+ &f" + second).orElse("");
    }

    public ItemStack createIngredientDisplay(String ingredient) {
        ItemStack item = ingredient.equals("WATER_BOTTLE") ? waterBottle()
                : XMaterial.matchXMaterial(ingredient).map(XMaterial::parseItem).orElseThrow();
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(plugin.getMessageUtil().guiName(displayIngredient(ingredient)));
        item.setItemMeta(meta);
        return item;
    }

    @EventHandler(ignoreCancelled = true)
    public void craftMedicine(CraftItemEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)
                || medicineType(event.getRecipe().getResult()).isEmpty()) return;
        if (!plugin.getAbilityManager().hasWorkAccess(player, ProfessionType.BAKER)) {
            event.setCancelled(true);
            plugin.getMessageUtil().message(player, "medicine-baker-required");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void automatedMedicine(CrafterCraftEvent event) {
        if (medicineType(event.getResult()).isPresent()) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void checkMedicine(PlayerItemConsumeEvent event) {
        DiseaseType disease = medicineType(event.getItem()).orElse(null);
        if (disease == null) return;
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(event.getPlayer().getUniqueId());
        if (profile == null || !profile.getDiseases().hasDisease(disease)) {
            event.setCancelled(true);
            plugin.getMessageUtil().message(event.getPlayer(), "medicine-not-needed", Map.of("disease", disease.getDisplayName()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void consumeMedicine(PlayerItemConsumeEvent event) {
        DiseaseType disease = medicineType(event.getItem()).orElse(null);
        if (disease == null) return;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!event.isCancelled() && event.getPlayer().isOnline()) applyMedicine(event.getPlayer(), disease);
        });
    }

    @EventHandler(ignoreCancelled = true)
    public void healPlayer(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof Player patient)) return;
        Player healer = event.getPlayer();
        DiseaseType disease = medicineType(heldItem(healer, event.getHand())).orElse(null);
        if (disease == null) return;
        event.setCancelled(true);
        if (!plugin.getAbilityManager().hasWorkAccess(healer, ProfessionType.BAKER)) {
            plugin.getMessageUtil().message(healer, "medicine-baker-required");
            return;
        }
        if (!applyMedicine(patient, disease)) return;
        consumeHeldItem(healer, event.getHand());
        plugin.getMessageUtil().message(healer, "medicine-given", Map.of("player", patient.getName(), "disease", disease.getDisplayName()));
    }

    private boolean applyMedicine(Player patient, DiseaseType disease) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(patient.getUniqueId());
        if (profile == null || !profile.getDiseases().hasDisease(disease)) {
            plugin.getMessageUtil().message(patient, "medicine-not-needed", Map.of("disease", disease.getDisplayName()));
            return false;
        }
        int doses = profile.getDiseases().applyDose(disease);
        if (doses >= disease.getRequiredDoses()) {
            plugin.getDiseaseManager().cure(patient, disease);
            plugin.getMessageUtil().message(patient, "disease-cured", Map.of("disease", disease.getDisplayName()));
        } else {
            plugin.getMessageUtil().message(patient, "medicine-dose", Map.of(
                    "disease", disease.getDisplayName(), "current", String.valueOf(doses),
                    "required", String.valueOf(disease.getRequiredDoses())));
        }
        return true;
    }

    private ItemStack heldItem(Player player, EquipmentSlot hand) {
        return hand == EquipmentSlot.HAND ? player.getInventory().getItemInMainHand() : player.getInventory().getItemInOffHand();
    }

    private void consumeHeldItem(Player player, EquipmentSlot hand) {
        ItemStack held = heldItem(player, hand);
        held.setAmount(held.getAmount() - 1);
        if (hand == EquipmentSlot.HAND) {
            player.getInventory().setItemInMainHand(held);
        } else {
            player.getInventory().setItemInOffHand(held);
        }
    }

    private ItemStack waterBottle() {
        ItemStack item = XMaterial.matchXMaterial("POTION").map(XMaterial::parseItem).orElseThrow();
        PotionMeta meta = (PotionMeta) item.getItemMeta();
        meta.setBasePotionType(PotionType.WATER);
        item.setItemMeta(meta);
        return item;
    }

    private String displayIngredient(String ingredient) {
        return switch (ingredient) {
            case "WATER_BOTTLE" -> "Vandens buteliukas";
            case "SWEET_BERRIES" -> "Saldžios uogos";
            case "HONEY_BOTTLE" -> "Medaus buteliukas";
            case "MELON_SLICE" -> "Meliono riekė";
            case "SNOWBALL" -> "Sniego gniūžtė";
            case "POPPY" -> "Aguona";
            case "CHARCOAL" -> "Medžio anglis";
            case "SUGAR" -> "Cukrus";
            case "COCOA_BEANS" -> "Kakavos pupelės";
            default -> ingredient;
        };
    }
}