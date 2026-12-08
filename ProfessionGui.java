package com.server.professions.gui;

import com.server.professions.ProfessionPlugin;
import com.server.professions.ability.AbilityDefinition;
import com.server.professions.disease.DiseaseType;
import com.server.professions.profession.PlayerProfessionProfile;
import com.server.professions.profession.ProfessionData;
import com.server.professions.profession.ProfessionType;
import com.server.professions.quest.DailyQuestData;
import com.server.professions.quest.QuestDefinition;
import com.cryptomorin.xseries.XEnchantment;
import com.cryptomorin.xseries.XItemFlag;
import com.cryptomorin.xseries.XMaterial;
import lombok.RequiredArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RequiredArgsConstructor
public class ProfessionGui implements Listener {
    private static final int[] MILESTONE_SLOTS = {9, 18, 27, 36, 45, 46, 47, 38, 29, 20, 11, 12, 13, 22, 31, 40, 49, 50, 51, 42};
    private final ProfessionPlugin plugin;

    public void openMain(Player player) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        Map<Integer, ProfessionType> professionSlots = new HashMap<>();
        String title = plugin.getMessageUtil().guiTitle(plugin.getConfig().getString("gui.professions-title", "&8Profesijos"));
        Inventory inventory = Bukkit.createInventory(new ProfessionMenuHolder(ProfessionMenuHolder.MenuType.MAIN, null, Map.of(), professionSlots, 0), 27, title);
        fill(inventory);
        for (ProfessionType type : ProfessionType.values()) {
            ProfessionData data = profile.data(type);
            long required = plugin.getXPManager().requiredXp(data.getLevel());
            boolean selected = profile.getSelectedProfessions().contains(type);
            ConfigurationSection section = plugin.getConfig().getConfigurationSection("gui.professions." + type.key());
            if (section == null) continue;
            int slot = section.getInt("slot", 0);
            ItemStack professionItem = item(section.getString("icon", "BOOK"));
            ItemMeta meta = professionItem.getItemMeta();
            meta.setDisplayName(plugin.getMessageUtil().professionGuiName(type, data.getLevel()));
            List<String> lore = new ArrayList<>();
            lore.add(plugin.getMessageUtil().format("&8PROFESIJA"));
            lore.add("");
            lore.addAll(professionDescription(type));
            lore.add("");
            lore.add(plugin.getMessageUtil().format("&dPažanga"));
            lore.add(plugin.getMessageUtil().format("&7Lygis: &f" + data.getLevel()));
            lore.add(plugin.getMessageUtil().format("&7Prestižas: &f" + data.getPrestige() + "&8 / &f2"));
            lore.add(plugin.getMessageUtil().format("&7XP: &f" + data.getXp() + "/" + (required == 0 ? "MAX" : required)));
            lore.add(plugin.getMessageUtil().format(selected ? "&d✔ &fProfesija priskirta" : "&8✘ &7Profesija nepriskirta"));
            lore.add("");
            lore.add(plugin.getMessageUtil().format("&d▶ &fPeržiūrėti profesijos lygius"));
            meta.setLore(plugin.getMessageUtil().guiLore(lore));
            professionItem.setItemMeta(meta);
            inventory.setItem(slot, professionItem);
            professionSlots.put(slot, type);
        }
        player.openInventory(inventory);
    }

    public void openInfo(Player player, ProfessionType type) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        ProfessionData data = profile.data(type);
        long required = plugin.getXPManager().requiredXp(data.getLevel());
        int abilityCount = plugin.getAbilityManager().getAbilities(type).size();
        String professionName = plugin.getMessageUtil().professionName(type, data.getLevel());
        String title = plugin.getMessageUtil().guiTitle(plugin.getConfig().getString("gui.info-title", "&8%profession%")).replace("%profession%", professionName);
        Inventory inventory = Bukkit.createInventory(new ProfessionMenuHolder(ProfessionMenuHolder.MenuType.INFO, type, Map.of(), Map.of(), 0), 54, title);
        fill(inventory);

        ItemStack header = item("BOOK");
        ItemMeta headerMeta = header.getItemMeta();
        headerMeta.setDisplayName(plugin.getMessageUtil().professionGuiName(type, data.getLevel()));
        List<String> headerLore = new ArrayList<>(professionDescription(type));
        headerLore.add("");
        headerLore.add(plugin.getMessageUtil().format("&dTavo pažanga"));
        headerLore.add(plugin.getMessageUtil().format("&7Tavo lygis: &f" + data.getLevel()));
        headerLore.add(plugin.getMessageUtil().format("&7Prestižas: &f" + data.getPrestige() + "&8 / &f2"));
        headerLore.add(plugin.getMessageUtil().format("&7Dabartinis XP: &f" + data.getXp() + "&8 / " + (required == 0 ? "&fMAX" : "&f" + required)));
        headerLore.add(plugin.getMessageUtil().format("&7Viso surinkta XP: &f" + data.getTotalXp()));
        headerLore.add(plugin.getMessageUtil().format("&7Atrakinta patobulinimų: &f" + plugin.getAbilityManager().getUnlockedCount(player, type) + "&8 / &f" + abilityCount));
        headerLore.add("");
        headerLore.add(plugin.getMessageUtil().format("&dProfesijos kelias"));
        headerLore.add(plugin.getMessageUtil().format("&7Kas 5 lygius — naujas veiksmas arba galia."));
        headerLore.add(plugin.getMessageUtil().format("&7Vienodo tipo bonusai nesumuojami: veikia stipriausias."));
        headerLore.add(plugin.getMessageUtil().format("&7Galia veikia automatiškai, kol profesija priskirta."));
        headerLore.add(plugin.getMessageUtil().format("&7Prestižas grąžina lygių atrakinimus į pradžią."));
        headerLore.add("");
        headerMeta.setLore(plugin.getMessageUtil().guiLore(headerLore));
        header.setItemMeta(headerMeta);
        inventory.setItem(4, header);

        ItemStack prestigeItem = item("NETHER_STAR");
        ItemMeta prestigeMeta = prestigeItem.getItemMeta();
        prestigeMeta.setDisplayName(plugin.getMessageUtil().guiName("PRESTIŽAS " + data.getPrestige() + "/2"));
        prestigeMeta.setLore(plugin.getMessageUtil().guiLore(List.of(
                plugin.getMessageUtil().format("&7Po 100 lygio gali pakelti prestižą."),
                plugin.getMessageUtil().format("&7Lygis grįžta į 1, questai atsistato."),
                plugin.getMessageUtil().format("&7Už kiekvieną prestižą: &f+10% XP"),
                plugin.getMessageUtil().format("&7ir profesijos papildoma galia."),
                plugin.getMessageUtil().format(data.getPrestige() >= 2 ? "&aPasiektas maksimalus prestižas!"
                        : data.getLevel() >= 100 ? "&eNaudok /profesijos prestizas " + type.commandName()
                        : "&8🔒 &7Atrakins pasiekus &f100 lygį&7."))));
        prestigeItem.setItemMeta(prestigeMeta);
        inventory.setItem(6, prestigeItem);

        ItemStack back = item("ARROW");
        ItemMeta backMeta = back.getItemMeta();
        backMeta.setDisplayName(plugin.getMessageUtil().guiName("← Grįžti į profesijas"));
        back.setItemMeta(backMeta);
        inventory.setItem(0, back);

        for (int index = 0; index < MILESTONE_SLOTS.length; index++) {
            int level = (index + 1) * 5;
            List<AbilityDefinition> abilities = plugin.getAbilityManager().getAbilities(type).stream()
                    .filter(ability -> ability.getUnlockLevel() == level)
                    .toList();
            boolean reached = profile.getSelectedProfessions().contains(type) && data.getLevel() >= level;
            ItemStack levelItem = item(reached ? "LIME_STAINED_GLASS_PANE" : "RED_STAINED_GLASS_PANE");
            ItemMeta meta = levelItem.getItemMeta();
            meta.setDisplayName(plugin.getMessageUtil().guiName("Lygis " + level));
            List<String> lore = new ArrayList<>();
            lore.add(plugin.getMessageUtil().format(reached ? "&d✔ &fGalia aktyvi" : "&8🔒 &7Reikia priskirtos profesijos ir &f" + level + " lygio"));
            lore.add("");
            if (abilities.isEmpty()) {
                lore.add(plugin.getMessageUtil().format("&7Šiame lygyje nėra profesijos galios."));
            } else {
                for (AbilityDefinition ability : abilities) {
                    boolean unlocked = reached && ability.isEnabled();
                    lore.add(plugin.getMessageUtil().format((unlocked ? "&d✔ &f" : "&8🔒 &7") + ability.getName()));
                    if (ability.isEnabled()) {
                        ability.getDescription().forEach(description -> lore.add(plugin.getMessageUtil().format("&7" + description)));
                    } else {
                        lore.add(plugin.getMessageUtil().format("&8Ši ability šiuo metu išjungta."));
                    }
                }
            }
            meta.setLore(plugin.getMessageUtil().guiLore(lore));
            levelItem.setItemMeta(meta);
            inventory.setItem(MILESTONE_SLOTS[index], levelItem);
        }
        player.openInventory(inventory);
    }

    public void openMedicines(Player player) {
        Map<Integer, String> medicineSlots = new HashMap<>();
        Inventory inventory = Bukkit.createInventory(new ProfessionMenuHolder(ProfessionMenuHolder.MenuType.MEDICINES, null, medicineSlots, Map.of(), 0), 27, plugin.getMessageUtil().guiTitle("Vaistai"));
        fill(inventory);

        ItemStack header = item("ENCHANTED_BOOK");
        ItemMeta headerMeta = header.getItemMeta();
        headerMeta.setDisplayName(plugin.getMessageUtil().guiName("VAISTŲ KNYGA"));
        headerMeta.setLore(plugin.getMessageUtil().guiLore(List.of(
                plugin.getMessageUtil().format("&7Vaistus gali gaminti tik Kepėjas / Gyduonis."),
                plugin.getMessageUtil().format("&7Vaistus išgerti ir gydytis gali kiekvienas."),
                plugin.getMessageUtil().format("&7Kepėjas taip pat gali sugirdyti juos kitiems.")
        )));
        header.setItemMeta(headerMeta);
        inventory.setItem(4, header);

        int slot = 10;
        for (DiseaseType disease : DiseaseType.values()) {
            ItemStack medicine = plugin.getMedicineManager().createMedicine(disease);
            ItemMeta meta = medicine.getItemMeta();
            List<String> lore = new ArrayList<>(meta.getLore());
            lore.add("");
            lore.add(plugin.getMessageUtil().format("&7Priežastis: &f" + disease.getInfectionCause()));
            lore.add("");
            lore.add(plugin.getMessageUtil().format("&d▶ &fPeržiūrėti receptą"));
            meta.setLore(plugin.getMessageUtil().guiLore(lore));
            medicine.setItemMeta(meta);
            inventory.setItem(slot, medicine);
            medicineSlots.put(slot, disease.name());
            slot = slot % 9 == 7 ? slot + 3 : slot + 1;
        }
        player.openInventory(inventory);
    }

    public void openMedicineRecipe(Player player, DiseaseType disease) {
        Inventory inventory = Bukkit.createInventory(new ProfessionMenuHolder(ProfessionMenuHolder.MenuType.MEDICINE_RECIPE, null, Map.of(), Map.of(), 0), 27, plugin.getMessageUtil().guiTitle("Receptas: " + disease.getMedicineName()));
        fill(inventory);

        ItemStack back = item("ARROW");
        ItemMeta backMeta = back.getItemMeta();
        backMeta.setDisplayName(plugin.getMessageUtil().guiName("← Grįžti į vaistus"));
        back.setItemMeta(backMeta);
        inventory.setItem(0, back);

        List<String> ingredients = plugin.getMedicineManager().ingredients(disease);
        int[] ingredientSlots = {10, 12, 14};
        for (int index = 0; index < ingredients.size() && index < ingredientSlots.length; index++) {
            inventory.setItem(ingredientSlots[index], plugin.getMedicineManager().createIngredientDisplay(ingredients.get(index)));
        }

        ItemStack arrow = item("ARROW");
        ItemMeta arrowMeta = arrow.getItemMeta();
        arrowMeta.setDisplayName(plugin.getMessageUtil().guiName("Sukurk crafting lentelėje →"));
        arrow.setItemMeta(arrowMeta);
        inventory.setItem(16, arrow);

        ItemStack medicine = plugin.getMedicineManager().createMedicine(disease);
        ItemMeta medicineMeta = medicine.getItemMeta();
        List<String> lore = new ArrayList<>(medicineMeta.getLore());
        lore.add("");
        lore.add(plugin.getMessageUtil().format("&7Po vieną ingredientą sudėk bet kokia tvarka."));
        lore.add(plugin.getMessageUtil().format("&7Gamina tik Kepėjas / Gyduonis. Naudok tikrą vandens buteliuką."));
        lore.add(plugin.getMessageUtil().format("&7Reikia dozių: &f" + disease.getRequiredDoses()));
        medicineMeta.setLore(plugin.getMessageUtil().guiLore(lore));
        medicine.setItemMeta(medicineMeta);
        inventory.setItem(17, medicine);
        player.openInventory(inventory);
    }

    public void openQuestCategories(Player player) {
        String title = plugin.getMessageUtil().guiTitle("Misijos");
        Inventory inventory = Bukkit.createInventory(new ProfessionMenuHolder(ProfessionMenuHolder.MenuType.QUEST_CATEGORIES, null, Map.of(), Map.of(), 0), 27, title);
        fill(inventory);

        ItemStack professionQuests = item("ENCHANTED_BOOK");
        ItemMeta professionMeta = professionQuests.getItemMeta();
        professionMeta.setDisplayName(plugin.getMessageUtil().guiName("DIENINĖS PROFESIJOS MISIJOS"));
        professionMeta.setLore(plugin.getMessageUtil().guiLore(List.of(
                plugin.getMessageUtil().format("&7Užduotys pagal tavo pasirinktą profesiją."),
                "",
                plugin.getMessageUtil().format("&d▶ &fAtidaryti profesijos užduotis")
        )));
        professionQuests.setItemMeta(professionMeta);
        inventory.setItem(11, professionQuests);

        ItemStack activeQuests = item("DIAMOND");
        ItemMeta activeMeta = activeQuests.getItemMeta();
        activeMeta.setDisplayName(plugin.getMessageUtil().guiName("VYKDOMOS MISIJOS"));
        activeMeta.setLore(plugin.getMessageUtil().guiLore(List.of(
                plugin.getMessageUtil().format("&7Peržiūrėk visas šiuo metu"),
                plugin.getMessageUtil().format("&7vykdomas profesijos ir savaitines misijas."),
                "",
                plugin.getMessageUtil().format("&d▶ &fPeržiūrėti vykdomas užduotis")
        )));
        activeQuests.setItemMeta(activeMeta);
        inventory.setItem(13, activeQuests);

        ItemStack dailyQuests = item("CLOCK");
        ItemMeta dailyMeta = dailyQuests.getItemMeta();
        dailyMeta.setDisplayName(plugin.getMessageUtil().guiName("SAVAITINĖS MISIJOS"));
        dailyMeta.setLore(plugin.getMessageUtil().guiLore(List.of(
                plugin.getMessageUtil().format("&7Savaitinės užduotys, kurias gali atlikti"),
                plugin.getMessageUtil().format("&7su bet kuria pasirinkta profesija."),
                "",
                plugin.getMessageUtil().format("&d▶ &fAtidaryti savaitines užduotis")
        )));
        dailyQuests.setItemMeta(dailyMeta);
        inventory.setItem(15, dailyQuests);
        player.openInventory(inventory);
    }

    public void openActiveQuests(Player player) {
        openActiveQuests(player, 0);
    }

    public void openActiveQuests(Player player, int page) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null) return;
        DailyQuestData dailyData = plugin.getQuestManager().prepareDailyQuests(profile);
        List<QuestDefinition> quests = new ArrayList<>();
        for (ProfessionType type : ProfessionType.values()) {
            if (!profile.getSelectedProfessions().contains(type)) continue;
            ProfessionData data = plugin.getQuestManager().prepareQuests(profile, type);
            for (String questId : data.getActiveQuests()) {
                QuestDefinition quest = plugin.getQuestManager().get(questId);
                if (quest != null) quests.add(quest);
            }
        }
        for (String questId : dailyData.getActiveQuests()) {
            QuestDefinition quest = plugin.getQuestManager().get(questId);
            if (quest != null && (quest.getProfession() == null
                    || profile.getSelectedProfessions().contains(quest.getProfession()))) quests.add(quest);
        }

        int pageCount = Math.max(1, (quests.size() + 34) / 35);
        page = Math.max(0, Math.min(page, pageCount - 1));
        Map<Integer, String> questSlots = new HashMap<>();
        Inventory inventory = Bukkit.createInventory(new ProfessionMenuHolder(ProfessionMenuHolder.MenuType.ACTIVE_QUESTS, null, questSlots, Map.of(), page), 54, plugin.getMessageUtil().guiTitle("Vykdomos misijos"));
        fill(inventory);

        ItemStack header = item("DIAMOND");
        ItemMeta headerMeta = header.getItemMeta();
        headerMeta.setDisplayName(plugin.getMessageUtil().guiName("VYKDOMOS MISIJOS"));
        headerMeta.setLore(plugin.getMessageUtil().guiLore(List.of(
                plugin.getMessageUtil().format("&7Šiuo metu vykdomos užduotys: &f" + quests.size()),
                plugin.getMessageUtil().format("&7Puslapis: &f" + (page + 1) + "&7/&f" + pageCount),
                plugin.getMessageUtil().format("&d↪ &7Dešiniu pelės mygtuku atšauksi misiją.")
        )));
        header.setItemMeta(headerMeta);
        inventory.setItem(4, header);

        ItemStack back = item("ARROW");
        ItemMeta backMeta = back.getItemMeta();
        backMeta.setDisplayName(plugin.getMessageUtil().guiName("← Grįžti į misijų kategorijas"));
        back.setItemMeta(backMeta);
        inventory.setItem(0, back);

        if (page > 0) {
            ItemStack previous = item("ARROW");
            ItemMeta previousMeta = previous.getItemMeta();
            previousMeta.setDisplayName(plugin.getMessageUtil().guiName("← Ankstesnis puslapis"));
            previous.setItemMeta(previousMeta);
            inventory.setItem(45, previous);
        }
        if (page < pageCount - 1) {
            ItemStack next = item("ARROW");
            ItemMeta nextMeta = next.getItemMeta();
            nextMeta.setDisplayName(plugin.getMessageUtil().guiName("Kitas puslapis →"));
            next.setItemMeta(nextMeta);
            inventory.setItem(53, next);
        }

        int slot = 10;
        int startIndex = page * 35;
        int endIndex = Math.min(startIndex + 35, quests.size());
        for (int index = startIndex; index < endIndex; index++) {
            QuestDefinition quest = quests.get(index);
            long progress = quest.isDaily() ? dailyData.getQuestProgress().getOrDefault(quest.getId(), 0L) : profile.data(quest.getProfession()).getQuestProgress().getOrDefault(quest.getId(), 0L);
            com.server.professions.quest.QuestStage stage = quest.currentStage(progress);
            long stageProgress = quest.stageProgress(progress);
            ItemStack questItem = item(quest.getIcon());
            ItemMeta meta = questItem.getItemMeta();
            meta.setDisplayName(plugin.getMessageUtil().guiName(quest.getDisplayName()));
            XEnchantment.matchXEnchantment("DURABILITY").ifPresent(enchantment -> meta.addEnchant(enchantment.getEnchant(), 1, true));
            XItemFlag.of("HIDE_ENCHANTS").ifPresent(flag -> flag.set(meta));
            List<String> lore = new ArrayList<>();
            lore.add(plugin.getMessageUtil().format(quest.getDescription()));
            lore.add("");
            lore.add(plugin.getMessageUtil().format(quest.isDaily() ? "&7Tipas: &fSavaitinė misija" : "&7Profesija: &f" + plugin.getMessageUtil().professionName(quest.getProfession(), profile.data(quest.getProfession()).getLevel())));
            lore.add(plugin.getMessageUtil().format("&dUžduotis"));
            lore.add(plugin.getMessageUtil().format("&7Tikslas: &f" + stage.getTargetDescription()));
            lore.add(plugin.getMessageUtil().format("&7Progresas: &f" + stageProgress + "&8 / &f" + stage.getTarget()));
            lore.add("");
            lore.add(plugin.getMessageUtil().format("&dAtlygis"));
            lore.add(plugin.getMessageUtil().format("&7Bazinis profesijos XP: &f+" + plugin.getQuestManager().rewardXp(player, quest, stage)));
            if (quest.getProfession() == null) lore.add(plugin.getMessageUtil().format("&7XP skiriamas tavo pasirinktai profesijai."));
            lore.add("");
            lore.add(plugin.getMessageUtil().format("&d▲ &fAktyvi užduotis"));
            lore.add(plugin.getMessageUtil().format("&d↪ &fDešiniuoju mygtuku &7— atšaukti"));
            lore.add(plugin.getMessageUtil().format("&8Atšaukus progresas prarandamas."));
            meta.setLore(plugin.getMessageUtil().guiLore(lore));
            questItem.setItemMeta(meta);
            inventory.setItem(slot, questItem);
            questSlots.put(slot, quest.getId());
            slot = slot % 9 == 7 ? slot + 3 : slot + 1;
        }
        player.openInventory(inventory);
    }

    public void openQuests(Player player, ProfessionType type) {
        openQuests(player, type, 0);
    }

    public void openQuests(Player player, ProfessionType type, int page) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null) return;
        ProfessionData data = plugin.getQuestManager().prepareQuests(profile, type);
        List<QuestDefinition> quests = new ArrayList<>(plugin.getQuestManager().quests(type));
        int pageCount = Math.max(1, (quests.size() + 34) / 35);
        page = Math.max(0, Math.min(page, pageCount - 1));
        String professionName = plugin.getMessageUtil().professionName(type, data.getLevel());
        String title = plugin.getMessageUtil().guiTitle(plugin.getConfig().getString("gui.quests-title", "&5✦ &fMisijos: %profession%")).replace("%profession%", professionName);
        Map<Integer, String> questSlots = new HashMap<>();
        Inventory inventory = Bukkit.createInventory(new ProfessionMenuHolder(ProfessionMenuHolder.MenuType.QUESTS, type, questSlots, Map.of(), page), 54, title);
        ItemStack header = item("BOOK");
        ItemMeta headerMeta = header.getItemMeta();
        headerMeta.setDisplayName(plugin.getMessageUtil().professionGuiName(type, data.getLevel()) + " misijos");
        headerMeta.setLore(plugin.getMessageUtil().guiLore(List.of(
                plugin.getMessageUtil().format("&7Įvykdyta: &f" + data.getCompletedQuests().size()),
                plugin.getMessageUtil().format("&7Užduočių sąrašas tavo profesijai."),
                plugin.getMessageUtil().format("&7Puslapis: &f" + (page + 1) + "&8 / &f" + pageCount)
        )));
        header.setItemMeta(headerMeta);
        inventory.setItem(4, header);

        ItemStack back = item("ARROW");
        ItemMeta backMeta = back.getItemMeta();
        backMeta.setDisplayName(plugin.getMessageUtil().guiName("← Grįžti į misijų kategorijas"));
        back.setItemMeta(backMeta);
        inventory.setItem(0, back);

        if (page > 0) {
            ItemStack previous = item("ARROW");
            ItemMeta previousMeta = previous.getItemMeta();
            previousMeta.setDisplayName(plugin.getMessageUtil().guiName("← Ankstesnis puslapis"));
            previous.setItemMeta(previousMeta);
            inventory.setItem(45, previous);
        }
        if (page < pageCount - 1) {
            ItemStack next = item("ARROW");
            ItemMeta nextMeta = next.getItemMeta();
            nextMeta.setDisplayName(plugin.getMessageUtil().guiName("Kitas puslapis →"));
            next.setItemMeta(nextMeta);
            inventory.setItem(53, next);
        }

        int slot = 10;
        int startIndex = page * 35;
        int endIndex = Math.min(startIndex + 35, quests.size());
        for (int index = startIndex; index < endIndex; index++) {
            QuestDefinition quest = quests.get(index);
            long progress = data.getQuestProgress().getOrDefault(quest.getId(), 0L);
            com.server.professions.quest.QuestStage stage = quest.currentStage(progress);
            long stageProgress = quest.stageProgress(progress);
            boolean completed = data.getCompletedQuests().contains(quest.getId());
            boolean active = data.getActiveQuests().contains(quest.getId());
            boolean locked = !plugin.getQuestManager().isUnlocked(quest, data.getCompletedQuests());
            long cooldownRemaining = Math.max(0L, data.getQuestCooldowns().getOrDefault(quest.getId(), 0L) - System.currentTimeMillis());
            boolean onCooldown = cooldownRemaining > 0L;
            ItemStack questItem = item(completed ? "LIME_STAINED_GLASS_PANE" : locked ? "RED_STAINED_GLASS_PANE" : quest.getIcon());
            ItemMeta meta = questItem.getItemMeta();
            meta.setDisplayName(plugin.getMessageUtil().guiName((completed ? "✔ " : "") + quest.getDisplayName()));
            if (active) {
                XEnchantment.matchXEnchantment("DURABILITY").ifPresent(enchantment -> meta.addEnchant(enchantment.getEnchant(), 1, true));
                XItemFlag.of("HIDE_ENCHANTS").ifPresent(flag -> flag.set(meta));
            }
            List<String> lore = new ArrayList<>();
            if (locked) {
                lore.add(plugin.getMessageUtil().format("&8🔒 &fUžrakinta užduotis"));
                lore.add("");
                lore.add(plugin.getMessageUtil().format("&7Jis atsirakins užbaigus ankstesnę"));
                lore.add(plugin.getMessageUtil().format("&7šios grandinės užduotį."));
            } else {
                lore.add(plugin.getMessageUtil().format(quest.getDescription()));
                lore.add("");
                lore.add(plugin.getMessageUtil().format("&dUžduotis"));
                lore.add(plugin.getMessageUtil().format("&7Tikslas: &f" + stage.getTargetDescription()));
                lore.add(plugin.getMessageUtil().format("&7Progresas: &f" + stageProgress + "&8 / &f" + stage.getTarget()));
                if (quest.isProgressive()) lore.add(plugin.getMessageUtil().format("&7Etapas: &f" + (quest.currentStageIndex(progress) + 1) + "&8 / &f" + quest.getStages().size()));
                lore.add("");
                lore.add(plugin.getMessageUtil().format("&dAtlygis"));
                lore.add(plugin.getMessageUtil().format("&7Bazinis profesijos XP: &f+" + plugin.getQuestManager().rewardXp(player, quest, stage)));
                lore.add("");
                lore.add(plugin.getMessageUtil().format(active ? "&d▲ &fAktyvi užduotis" : completed ? "&d✔ &7Užbaigta. Grandinė atsinaujins po: &f" + formatDuration(cooldownRemaining) : onCooldown ? "&8⏳ &7Prieinama po: &f" + formatDuration(cooldownRemaining) : "&d▶ &fSpustelėk pradėti"));
                if (active) {
                    lore.add(plugin.getMessageUtil().format("&d↪ &fDešiniuoju mygtuku &7— atšaukti"));
                    lore.add(plugin.getMessageUtil().format("&8Atšaukus progresas prarandamas."));
                }
            }
            meta.setLore(plugin.getMessageUtil().guiLore(lore));
            questItem.setItemMeta(meta);
            inventory.setItem(slot, questItem);
            questSlots.put(slot, quest.getId());
            slot = slot % 9 == 7 ? slot + 3 : slot + 1;
        }
        player.openInventory(inventory);
    }

    public void openDailyQuests(Player player) {
        openDailyQuests(player, 0);
    }

    public void openDailyQuests(Player player, int page) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null) return;
        if (profile.getSelectedProfessions().isEmpty()) {
            plugin.getMessageUtil().message(player, "profession-required", Map.of("profession", "nepasirinkta"));
            return;
        }
        DailyQuestData data = plugin.getQuestManager().prepareDailyQuests(profile);
        List<QuestDefinition> available = plugin.getQuestManager().dailyQuests().stream()
                .filter(quest -> quest.getProfession() == null || profile.getSelectedProfessions().contains(quest.getProfession()))
                .toList();
        int pageCount = Math.max(1, (available.size() + 34) / 35);
        page = Math.max(0, Math.min(page, pageCount - 1));
        Map<Integer, String> questSlots = new HashMap<>();
        Inventory inventory = Bukkit.createInventory(new ProfessionMenuHolder(ProfessionMenuHolder.MenuType.DAILY_QUESTS, null, questSlots, Map.of(), page), 54, plugin.getMessageUtil().guiTitle("Savaitinės misijos"));
        fill(inventory);
        ItemStack header = item("CLOCK");
        ItemMeta headerMeta = header.getItemMeta();
        headerMeta.setDisplayName(plugin.getMessageUtil().guiName("SAVAITINĖS MISIJOS"));
        headerMeta.setLore(plugin.getMessageUtil().guiLore(List.of(
                plugin.getMessageUtil().format("&7Bendros ir tavo profesijos užduotys."),
                plugin.getMessageUtil().format("&7Atlygis skiriamas tavo pasirinktai profesijai."),
                plugin.getMessageUtil().format("&7Grandinė atsinaujina po 7 dienų nuo pirmo įvykdymo."),
                plugin.getMessageUtil().format("&7Puslapis: &f" + (page + 1) + "&8 / &f" + pageCount)
        )));
        header.setItemMeta(headerMeta);
        inventory.setItem(4, header);

        ItemStack back = item("ARROW");
        ItemMeta backMeta = back.getItemMeta();
        backMeta.setDisplayName(plugin.getMessageUtil().guiName("← Grįžti į misijų kategorijas"));
        back.setItemMeta(backMeta);
        inventory.setItem(0, back);

        if (page > 0) inventory.setItem(45, item("ARROW"));
        if (page < pageCount - 1) inventory.setItem(53, item("ARROW"));
        int slot = 10;
        for (int index = page * 35; index < Math.min((page + 1) * 35, available.size()); index++) {
            QuestDefinition quest = available.get(index);
            long progress = data.getQuestProgress().getOrDefault(quest.getId(), 0L);
            com.server.professions.quest.QuestStage stage = quest.currentStage(progress);
            long stageProgress = quest.stageProgress(progress);
            boolean completed = data.getCompletedQuests().contains(quest.getId());
            boolean active = data.getActiveQuests().contains(quest.getId());
            boolean locked = !plugin.getQuestManager().isUnlocked(quest, data.getCompletedQuests());
            long cooldownRemaining = Math.max(0L, data.getQuestCooldowns().getOrDefault(quest.getId(), 0L) - System.currentTimeMillis());
            boolean onCooldown = cooldownRemaining > 0L;
            ItemStack questItem = item(completed ? "LIME_STAINED_GLASS_PANE" : locked ? "RED_STAINED_GLASS_PANE" : quest.getIcon());
            ItemMeta meta = questItem.getItemMeta();
            meta.setDisplayName(plugin.getMessageUtil().guiName((completed ? "✔ " : "") + quest.getDisplayName()));
            if (active) {
                XEnchantment.matchXEnchantment("DURABILITY").ifPresent(enchantment -> meta.addEnchant(enchantment.getEnchant(), 1, true));
                XItemFlag.of("HIDE_ENCHANTS").ifPresent(flag -> flag.set(meta));
            }
            List<String> lore = new ArrayList<>();
            if (locked) {
                lore.add(plugin.getMessageUtil().format("&8🔒 &fUžrakinta užduotis"));
                lore.add("");
                lore.add(plugin.getMessageUtil().format("&7Atsirakins užbaigus ankstesnę"));
                lore.add(plugin.getMessageUtil().format("&7šios grandinės užduotį."));
            } else {
                lore.add(plugin.getMessageUtil().format(quest.getDescription()));
                lore.add("");
                lore.add(plugin.getMessageUtil().format("&dUžduotis"));
                lore.add(plugin.getMessageUtil().format("&7Tikslas: &f" + stage.getTargetDescription()));
                lore.add(plugin.getMessageUtil().format("&7Progresas: &f" + stageProgress + "&8 / &f" + stage.getTarget()));
                lore.add("");
                lore.add(plugin.getMessageUtil().format("&dAtlygis"));
                lore.add(plugin.getMessageUtil().format("&7Bazinis profesijos XP: &f+" + plugin.getQuestManager().rewardXp(player, quest, stage)));
                if (quest.getProfession() == null) lore.add(plugin.getMessageUtil().format("&7XP skiriamas tavo pasirinktai profesijai."));
                lore.add("");
                lore.add(plugin.getMessageUtil().format(active ? "&d▲ &fAktyvi užduotis" : completed ? "&d✔ &7Užbaigta. Grandinė atsinaujins po: &f" + formatDuration(cooldownRemaining) : onCooldown ? "&8⏳ &7Prieinama po: &f" + formatDuration(cooldownRemaining) : "&d▶ &fSpustelėk pradėti"));
                if (active) {
                    lore.add(plugin.getMessageUtil().format("&d↪ &fDešiniuoju mygtuku &7— atšaukti"));
                    lore.add(plugin.getMessageUtil().format("&8Atšaukus progresas prarandamas."));
                }
            }
            meta.setLore(plugin.getMessageUtil().guiLore(lore));
            questItem.setItemMeta(meta);
            inventory.setItem(slot, questItem);
            questSlots.put(slot, quest.getId());
            slot = slot % 9 == 7 ? slot + 3 : slot + 1;
        }
        player.openInventory(inventory);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof ProfessionMenuHolder holder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || event.getRawSlot() < 0 || event.getRawSlot() >= event.getView().getTopInventory().getSize()) return;
        if (holder.type() == ProfessionMenuHolder.MenuType.QUEST_CATEGORIES) {
            if (event.getRawSlot() == 13) {
                openActiveQuests(player);
                return;
            }
            if (event.getRawSlot() == 11) {
                PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
                if (profile == null) {
                    return;
                }
                if (profile.getSelectedProfessions().isEmpty()) {
                    plugin.getMessageUtil().message(player, "profession-required", Map.of("profession", "nepasirinkta"));
                    return;
                }
                ProfessionType profession = profile.getSelectedProfessions().stream()
                        .sorted()
                        .findFirst()
                        .orElseThrow();
                Bukkit.getScheduler().runTask(plugin, () -> openQuests(player, profession));
            }
            if (event.getRawSlot() == 15) openDailyQuests(player);
            return;
        }
        if (holder.type() == ProfessionMenuHolder.MenuType.MAIN) {
            ProfessionType profession = holder.professionSlots().get(event.getRawSlot());
            if (profession != null) openInfo(player, profession);
            return;
        }
        if (holder.type() == ProfessionMenuHolder.MenuType.INFO) {
            if (event.getRawSlot() == 0) openMain(player);
            return;
        }
        if (holder.type() == ProfessionMenuHolder.MenuType.MEDICINES) {
            String diseaseId = holder.questSlots().get(event.getRawSlot());
            if (diseaseId == null) return;
            try {
                openMedicineRecipe(player, DiseaseType.valueOf(diseaseId));
            } catch (IllegalArgumentException ignored) {
            }
            return;
        }
        if (holder.type() == ProfessionMenuHolder.MenuType.MEDICINE_RECIPE) {
            if (event.getRawSlot() == 0) openMedicines(player);
            return;
        }
        if (holder.type() == ProfessionMenuHolder.MenuType.QUESTS) {
            if (event.getRawSlot() == 0) {
                openQuestCategories(player);
                return;
            }
            if (event.getRawSlot() == 45 && holder.page() > 0) {
                openQuests(player, holder.profession(), holder.page() - 1);
                return;
            }
            if (event.getRawSlot() == 53) {
                openQuests(player, holder.profession(), holder.page() + 1);
                return;
            }
            String questId = holder.questSlots().get(event.getRawSlot());
            if (questId == null) return;
            PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
            if (profile == null) return;
            ProfessionData data = profile.data(holder.profession());
            boolean active = data.getActiveQuests().contains(questId);
            boolean changed;
            if (active && event.isRightClick()) {
                changed = plugin.getQuestManager().cancel(player, holder.profession(), questId);
            } else if (!active && event.isLeftClick()) {
                changed = plugin.getQuestManager().start(player, holder.profession(), questId);
            } else {
                return;
            }
            if (changed) openQuests(player, holder.profession(), holder.page());
            return;
        }
        if (holder.type() == ProfessionMenuHolder.MenuType.ACTIVE_QUESTS) {
            if (event.getRawSlot() == 0) {
                openQuestCategories(player);
                return;
            }
            if (event.getRawSlot() == 45 && holder.page() > 0) {
                openActiveQuests(player, holder.page() - 1);
                return;
            }
            if (event.getRawSlot() == 53) {
                openActiveQuests(player, holder.page() + 1);
                return;
            }
            if (!event.isRightClick()) return;
            String questId = holder.questSlots().get(event.getRawSlot());
            QuestDefinition quest = questId == null ? null : plugin.getQuestManager().get(questId);
            if (quest == null) return;
            boolean changed = quest.isDaily()
                    ? plugin.getQuestManager().cancelDaily(player, questId)
                    : plugin.getQuestManager().cancel(player, quest.getProfession(), questId);
            if (changed) openActiveQuests(player, holder.page());
            return;
        }
        if (holder.type() == ProfessionMenuHolder.MenuType.DAILY_QUESTS) {
            if (event.getRawSlot() == 0) {
                openQuestCategories(player);
                return;
            }
            if (event.getRawSlot() == 45 && holder.page() > 0) {
                openDailyQuests(player, holder.page() - 1);
                return;
            }
            if (event.getRawSlot() == 53) {
                openDailyQuests(player, holder.page() + 1);
                return;
            }
            String questId = holder.questSlots().get(event.getRawSlot());
            if (questId == null) return;
            DailyQuestData data = plugin.getQuestManager().prepareDailyQuests(plugin.getProfessionManager().getProfile(player.getUniqueId()));
            boolean active = data.getActiveQuests().contains(questId);
            boolean changed;
            if (active && event.isRightClick()) {
                changed = plugin.getQuestManager().cancelDaily(player, questId);
            } else if (!active && event.isLeftClick()) {
                changed = plugin.getQuestManager().startDaily(player, questId);
            } else {
                return;
            }
            if (changed) openDailyQuests(player, holder.page());
        }
    }

    private ItemStack item(String material) {
        return XMaterial.matchXMaterial(material)
                .map(XMaterial::parseItem)
                .orElseGet(() -> XMaterial.matchXMaterial("STONE").map(XMaterial::parseItem).orElseThrow());
    }

    private String formatDuration(long millis) {
        long totalSeconds = (millis + 999L) / 1000L;
        long days = totalSeconds / 86400L;
        long hours = totalSeconds % 86400L / 3600L;
        long minutes = totalSeconds % 3600L / 60L;
        long seconds = totalSeconds % 60L;
        return (days > 0L ? days + " d. " : "") + String.format("%02d:%02d:%02d", hours, minutes, seconds);
    }

    private void fill(Inventory inventory) {
        ItemStack filler = item(plugin.getConfig().getString("gui.filler", "GRAY_STAINED_GLASS_PANE"));
        ItemMeta meta = filler.getItemMeta();
        meta.setDisplayName(" ");
        filler.setItemMeta(meta);
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, filler);
        }
    }

    private List<String> professionDescription(ProfessionType type) {
        String path = "professions." + type.key() + ".description";
        List<String> description = plugin.getConfig().getStringList(path);
        if (description.isEmpty()) description = List.of(plugin.getConfig().getString(path, ""));
        return description.stream().map(plugin.getMessageUtil()::format).toList();
    }

}