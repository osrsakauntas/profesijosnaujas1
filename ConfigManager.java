package com.server.professions.util;

import com.server.professions.ProfessionPlugin;
import lombok.RequiredArgsConstructor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

@RequiredArgsConstructor
public class ConfigManager {
    private final ProfessionPlugin plugin;
    public void load() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        if (!plugin.getConfig().contains("food-quality", true)) {
            ConfigurationSection defaults = plugin.getConfig().getDefaults().getConfigurationSection("food-quality");
            if (defaults != null) {
                for (String key : defaults.getKeys(true)) {
                    if (!defaults.isConfigurationSection(key)) plugin.getConfig().set("food-quality." + key, defaults.get(key));
                }
                plugin.saveConfig();
            }
        }
        boolean shepherdHuntingAdded = false;
        for (String id : java.util.List.of("shepherd-cattle-hunt", "shepherd-sheep-hunt", "shepherd-pig-hunt",
                "shepherd-chicken-hunt", "shepherd-rabbit-hunt", "shepherd-livestock-hunt")) {
            String path = "quests." + id;
            if (plugin.getConfig().contains(path, true)) continue;
            ConfigurationSection defaults = plugin.getConfig().getDefaults().getConfigurationSection(path);
            if (defaults == null) continue;
            for (String key : defaults.getKeys(true)) {
                if (!defaults.isConfigurationSection(key)) {
                    plugin.getConfig().set(path + "." + key, defaults.get(key));
                }
            }
            shepherdHuntingAdded = true;
        }
        if (shepherdHuntingAdded) plugin.saveConfig();
        if (!plugin.getConfig().contains("diseases.dehydration-removal-version", true)) {
            File messagesFile = new File(plugin.getDataFolder(), "messages.yml");
            if (messagesFile.exists()) {
                YamlConfiguration messages = YamlConfiguration.loadConfiguration(messagesFile);
                messages.set("disease-water-help", null);
                messages.set("disease-water-drunk", null);
                String removedMessage = messages.getString("disease-removed");
                if (removedMessage != null) {
                    messages.set("disease-removed", removedMessage.replace(
                            "šalčio, karščio, nuovargio bei troškulio", "šalčio, karščio ir nuovargio"));
                }
                try {
                    messages.save(messagesFile);
                } catch (IOException exception) {
                    throw new IllegalStateException("Nepavyko pašalinti dehidratacijos pranešimų", exception);
                }
            }
            plugin.getConfig().set("diseases.thirst", null);
            plugin.getConfig().set("diseases.dehydration-removal-version", 1);
            plugin.saveConfig();
        }
        String deepslateQuestPath = "quests.blacksmith-deepslate";
        if (!plugin.getConfig().contains(deepslateQuestPath, true)) {
            ConfigurationSection defaults = plugin.getConfig().getDefaults().getConfigurationSection(deepslateQuestPath);
            for (String key : defaults.getKeys(true)) {
                if (!defaults.isConfigurationSection(key)) {
                    plugin.getConfig().set(deepslateQuestPath + "." + key, defaults.get(key));
                }
            }
            plugin.saveConfig();
        }
        if (!plugin.getConfig().contains("gui.professions-layout-version", true)
                || plugin.getConfig().getInt("gui.professions-layout-version") < 1) {
            plugin.getConfig().set("gui.professions.merchant.slot", 4);
            plugin.getConfig().set("gui.professions-layout-version", 1);
            plugin.saveConfig();
        }
        if (plugin.getConfig().getInt("fisherman-removal-version", 0) < 1) {
            File backup = new File(plugin.getDataFolder(), "config-before-fisherman-removal.yml");
            try {
                if (!backup.exists()) Files.copy(new File(plugin.getDataFolder(), "config.yml").toPath(), backup.toPath());
            } catch (IOException exception) {
                throw new IllegalStateException("Nepavyko sukurti konfigūracijos kopijos prieš Žūklio pašalinimą", exception);
            }
            for (String root : java.util.List.of("gui.professions", "professions", "xp-sources", "activity-xp", "abilities", "level-rewards")) {
                plugin.getConfig().set(root + ".fisherman", null);
            }
            for (String root : java.util.List.of("quests", "daily-quests", "daily-quests-v2", "weekly-quests")) {
                ConfigurationSection section = plugin.getConfig().getConfigurationSection(root);
                if (section == null) continue;
                for (String id : new java.util.ArrayList<>(section.getKeys(false))) {
                    String profession = section.getString(id + ".profession", "");
                    if (java.util.List.of("fisherman", "žvejys", "zvejys", "žūklys", "zuklys", "gelmėnas", "gelmenas")
                            .contains(profession.toLowerCase(java.util.Locale.ROOT))) section.set(id, null);
                }
            }
            plugin.getConfig().set("fisherman-removal-version", 1);
            plugin.saveConfig();
        }
        if (plugin.getConfig().getInt("architect-removal-version", 0) < 1) {
            File backup = new File(plugin.getDataFolder(), "config-before-architect-removal.yml");
            try {
                if (!backup.exists()) Files.copy(new File(plugin.getDataFolder(), "config.yml").toPath(), backup.toPath());
            } catch (IOException exception) {
                throw new IllegalStateException("Nepavyko sukurti konfigūracijos kopijos prieš Architekto pašalinimą", exception);
            }
            for (String root : java.util.List.of("gui.professions", "professions", "xp-sources", "activity-xp", "abilities", "level-rewards")) {
                plugin.getConfig().set(root + ".architect", null);
            }
            for (String root : java.util.List.of("quests", "daily-quests", "daily-quests-v2", "weekly-quests")) {
                ConfigurationSection section = plugin.getConfig().getConfigurationSection(root);
                if (section == null) continue;
                for (String id : new java.util.ArrayList<>(section.getKeys(false))) {
                    String profession = section.getString(id + ".profession", "");
                    if (java.util.List.of("architect", "architektas", "mūrininkas", "murininkas")
                            .contains(profession.toLowerCase(java.util.Locale.ROOT))) section.set(id, null);
                }
            }
            plugin.getConfig().set("architect-woodcutting-version", null);
            plugin.getConfig().set("architect-removal-version", 1);
            plugin.saveConfig();
        }
        if (plugin.getConfig().getInt("race-leader-migration-version", 0) < 1) {
            File backup = new File(plugin.getDataFolder(), "config-before-race-leader.yml");
            try {
                if (!backup.exists()) Files.copy(new File(plugin.getDataFolder(), "config.yml").toPath(), backup.toPath());
            } catch (IOException exception) {
                throw new IllegalStateException("Nepavyko sukurti konfigūracijos kopijos prieš Valdovo pašalinimą", exception);
            }
            for (String root : java.util.List.of("gui.professions", "professions", "xp-sources", "activity-xp", "abilities", "level-rewards")) {
                plugin.getConfig().set(root + ".lyderis", null);
            }
            for (String root : java.util.List.of("quests", "daily-quests", "daily-quests-v2", "weekly-quests")) {
                ConfigurationSection section = plugin.getConfig().getConfigurationSection(root);
                if (section == null) continue;
                for (String id : new java.util.ArrayList<>(section.getKeys(false))) {
                    if ("lyderis".equalsIgnoreCase(section.getString(id + ".profession", ""))) section.set(id, null);
                }
            }
            plugin.getConfig().set("race-leader-migration-version", 1);
            plugin.saveConfig();
        }
        if (!plugin.getConfig().contains("levels.balance-version", true) || plugin.getConfig().getInt("levels.balance-version", 0) < 2) {
            File backup = new File(plugin.getDataFolder(), "config-before-medium-leveling.yml");
            try {
                if (!backup.exists()) Files.copy(new File(plugin.getDataFolder(), "config.yml").toPath(), backup.toPath());
            } catch (IOException exception) {
                throw new IllegalStateException("Nepavyko sukurti konfigūracijos kopijos prieš XP balanso atnaujinimą", exception);
            }
            plugin.getConfig().set("levels.formula-enabled", true);
            plugin.getConfig().set("levels.base-xp", 600);
            plugin.getConfig().set("levels.xp-per-level", 90);
            plugin.getConfig().set("levels.quadratic-xp", 9);
            plugin.getConfig().set("levels.work-xp-multiplier", 1.25);
            plugin.getConfig().set("levels.quest-xp-multiplier", 0.75);
            plugin.getConfig().set("levels.balance-version", 2);
            plugin.saveConfig();
        }
        if (!plugin.getConfig().contains("levels.mission-reward-version", true)
                || plugin.getConfig().getInt("levels.mission-reward-version") < 1) {
            File backup = new File(plugin.getDataFolder(), "config-before-mission-rewards.yml");
            try {
                if (!backup.exists()) Files.copy(new File(plugin.getDataFolder(), "config.yml").toPath(), backup.toPath());
            } catch (IOException exception) {
                throw new IllegalStateException("Nepavyko sukurti kopijos prieš misijų XP atnaujinimą", exception);
            }
            plugin.getConfig().set("levels.quest-xp-multiplier", 2.0D);
            plugin.getConfig().set("levels.weekly-quest-xp-multiplier", 2.5D);
            plugin.getConfig().set("levels.daily-quest-level-share", 0.08D);
            plugin.getConfig().set("levels.weekly-quest-level-share", 0.25D);
            plugin.getConfig().set("levels.mission-reward-version", 1);
            plugin.saveConfig();
        }
        String bakerName = plugin.getConfig().getString("professions.baker.display-name", "");
        if (bakerName.contains("Keporius")) {
            plugin.getConfig().set("professions.baker.display-name", bakerName.replace("Keporius", "Kepėjas"));
            plugin.saveConfig();
        }
        if (!plugin.getConfig().contains("diseases.system-version", true)
                || plugin.getConfig().getInt("diseases.system-version") < 2) {
            File backup = new File(plugin.getDataFolder(), "config-before-diseases-v2.yml");
            try {
                if (!backup.exists()) Files.copy(new File(plugin.getDataFolder(), "config.yml").toPath(), backup.toPath());
            } catch (IOException exception) {
                throw new IllegalStateException("Nepavyko sukurti konfigūracijos kopijos prieš ligų atnaujinimą", exception);
            }
            ConfigurationSection defaults = plugin.getConfig().getDefaults().getConfigurationSection("diseases");
            plugin.getConfig().set("diseases", null);
            for (String key : defaults.getKeys(true)) {
                if (!defaults.isConfigurationSection(key)) {
                    plugin.getConfig().set("diseases." + key, defaults.get(key));
                }
            }
            plugin.saveConfig();
            File messagesFile = new File(plugin.getDataFolder(), "messages.yml");
            if (messagesFile.exists()) {
                YamlConfiguration messages = YamlConfiguration.loadConfiguration(messagesFile);
                for (String key : java.util.List.of("disease-baker-required", "medicine-baker-required")) {
                    String text = messages.getString(key);
                    if (text != null) messages.set(key, text.replace("Keporiaus", "Kepėjo"));
                }
                messages.set("disease-symptoms", null);
                for (String key : java.util.List.of("disease-removed", "disease-removed-admin")) {
                    String text = messages.getString(key, "");
                    if (text.contains("laukian")) messages.set(key, null);
                }
                try {
                    messages.save(messagesFile);
                } catch (IOException exception) {
                    throw new IllegalStateException("Nepavyko atnaujinti ligų žinučių", exception);
                }
            }
        }
        if (plugin.getConfig().getInt("gui.missions-text-version", 0) < 1) {
            String title = plugin.getConfig().getString("gui.quests-title", "&5✦ &fMisijos: %profession%");
            plugin.getConfig().set("gui.quests-title", title.replace("Questai", "Misijos").replace("questai", "misijos"));
            plugin.getConfig().set("gui.missions-text-version", 1);
            plugin.saveConfig();
            File messagesFile = new File(plugin.getDataFolder(), "messages.yml");
            if (messagesFile.exists()) {
                YamlConfiguration messages = YamlConfiguration.loadConfiguration(messagesFile);
                for (String key : java.util.List.of("quest-started", "quest-cancelled", "quest-stage-completed", "quest-completed", "quest-limit")) {
                    messages.set(key, null);
                }
                try {
                    messages.save(messagesFile);
                } catch (IOException exception) {
                    throw new IllegalStateException("Nepavyko atnaujinti misijų žinučių", exception);
                }
            }
        }
        boolean addedWorkDefaults = false;
        for (String path : java.util.List.of("xp-sources.baker.medicine-xp", "xp-sources.blacksmith.mine.NETHER_QUARTZ_ORE",
                "xp-sources.blacksmith.mine.DEEPSLATE",
                "xp-sources.enchanter.enchant-tier-xp.1", "xp-sources.enchanter.enchant-tier-xp.2",
                "xp-sources.enchanter.enchant-tier-xp.3")) {
            if (!plugin.getConfig().contains(path, true)) {
                plugin.getConfig().set(path, plugin.getConfig().getDefaults().get(path));
                addedWorkDefaults = true;
            }
        }
        if (plugin.getConfig().getLong("xp-sources.blacksmith.mine.DEEPSLATE") == 2L) {
            plugin.getConfig().set("xp-sources.blacksmith.mine.DEEPSLATE", 3L);
            addedWorkDefaults = true;
        }
        if (addedWorkDefaults) plugin.saveConfig();
        boolean addedProfessionColors = false;
        ConfigurationSection professions = plugin.getConfig().getDefaults().getConfigurationSection("professions");
        for (String profession : professions.getKeys(false)) {
            String path = "professions." + profession + ".color";
            if (!plugin.getConfig().contains(path, true)) {
                plugin.getConfig().set(path, professions.getString(profession + ".color", "&f"));
                addedProfessionColors = true;
            }
        }
        if (addedProfessionColors) plugin.saveConfig();
        migrateSpecializations();
        if (!plugin.getConfig().contains("profession-quest-expansion-version", true)
                || plugin.getConfig().getInt("profession-quest-expansion-version") < 1) {
            ConfigurationSection defaults = plugin.getConfig().getDefaults().getConfigurationSection("quests");
            if (defaults != null) {
                for (String id : defaults.getKeys(false)) {
                    if (!id.startsWith("alchemist-") && !id.startsWith("shepherd-")) continue;
                    String path = "quests." + id;
                    if (plugin.getConfig().contains(path, true)) continue;
                    ConfigurationSection quest = defaults.getConfigurationSection(id);
                    if (quest == null) continue;
                    for (String key : quest.getKeys(true)) {
                        if (!quest.isConfigurationSection(key)) plugin.getConfig().set(path + "." + key, quest.get(key));
                    }
                }
            }
            plugin.getConfig().set("profession-quest-expansion-version", 1);
            plugin.saveConfig();
        }
        boolean addedFishingQuests = false;
        ConfigurationSection fishingDefaults = plugin.getConfig().getDefaults().getConfigurationSection("profession-fishing-quests");
        if (fishingDefaults != null) {
            for (String id : fishingDefaults.getKeys(false)) {
                String path = "profession-fishing-quests." + id;
                if (plugin.getConfig().contains(path, true)) continue;
                ConfigurationSection quest = fishingDefaults.getConfigurationSection(id);
                if (quest == null) continue;
                for (String key : quest.getKeys(true)) {
                    if (!quest.isConfigurationSection(key)) plugin.getConfig().set(path + "." + key, quest.get(key));
                }
                addedFishingQuests = true;
            }
        }
        if (addedFishingQuests) plugin.saveConfig();
        if (plugin.getConfig().getInt("alchemist-messages-version", 0) < 1) {
            File messagesFile = new File(plugin.getDataFolder(), "messages.yml");
            if (messagesFile.exists()) {
                YamlConfiguration messages = YamlConfiguration.loadConfiguration(messagesFile);
                String success = messages.getString("lectern-minigame-success");
                if (success != null) messages.set("lectern-minigame-success", success.replace("Žynio XP", "%profession% XP").replace("Būrėjo XP", "%profession% XP"));
                for (String key : java.util.List.of("lectern-energy", "lectern-energy-insufficient")) {
                    String text = messages.getString(key);
                    if (text != null) messages.set(key, text.replace("Būrimo", "Alchemijos").replace("būrimo", "alchemijos"));
                }
                try {
                    messages.save(messagesFile);
                } catch (IOException exception) {
                    throw new IllegalStateException("Nepavyko atnaujinti alchemijos ritualų žinučių", exception);
                }
            }
            plugin.getConfig().set("alchemist-messages-version", 1);
            plugin.saveConfig();
        }
        plugin.saveResource("messages.yml", false);
    }

    private void migrateSpecializations() {
        if (plugin.getConfig().contains("specializations-version", true)
                && plugin.getConfig().getInt("specializations-version") >= 1) return;
        File backup = new File(plugin.getDataFolder(), "config-before-specializations.yml");
        try {
            if (!backup.exists()) Files.copy(new File(plugin.getDataFolder(), "config.yml").toPath(), backup.toPath());
        } catch (IOException exception) {
            throw new IllegalStateException("Nepavyko sukurti kopijos prieš profesijų atskyrimą", exception);
        }
        for (String path : java.util.List.of("professions.alchemist", "professions.shepherd",
                "gui.professions.alchemist", "gui.professions.shepherd")) {
            ConfigurationSection defaults = plugin.getConfig().getDefaults().getConfigurationSection(path);
            for (String key : defaults.getKeys(true)) {
                if (!defaults.isConfigurationSection(key)) plugin.getConfig().set(path + "." + key, defaults.get(key));
            }
        }
        for (String material : java.util.List.of("POTION", "SPLASH_POTION", "LINGERING_POTION")) {
            String oldPath = "xp-sources.enchanter.brew." + material;
            String newPath = "xp-sources.alchemist.brew." + material;
            plugin.getConfig().set(newPath, plugin.getConfig().getLong(oldPath,
                    plugin.getConfig().getDefaults().getLong(newPath)));
        }
        plugin.getConfig().set("xp-sources.enchanter.brew", null);
        for (String source : java.util.List.of("BREED_ENTITY", "TAME_ENTITY")) {
            String oldPath = "activity-xp.farmer." + source;
            String newPath = "activity-xp.shepherd." + source;
            plugin.getConfig().set(newPath, plugin.getConfig().getLong(oldPath,
                    plugin.getConfig().getDefaults().getLong(newPath)));
            plugin.getConfig().set(oldPath, null);
        }
        for (String root : java.util.List.of("quests", "daily-quests", "daily-quests-v2", "weekly-quests")) {
            ConfigurationSection quests = plugin.getConfig().getConfigurationSection(root);
            if (quests == null) continue;
            for (String id : quests.getKeys(false)) {
                ConfigurationSection quest = quests.getConfigurationSection(id);
                if (quest == null) continue;
                com.server.professions.profession.ProfessionType profession =
                        com.server.professions.profession.ProfessionType.from(quest.getString("profession")).orElse(null);
                String type = quest.getString("type", "");
                if (profession == com.server.professions.profession.ProfessionType.ENCHANTER && type.equalsIgnoreCase("BREW_POTION")) {
                    quest.set("profession", "alchemist");
                } else if (profession == com.server.professions.profession.ProfessionType.FARMER
                        && (type.equalsIgnoreCase("BREED_ENTITY") || type.equalsIgnoreCase("TAME_ENTITY"))) {
                    quest.set("profession", "shepherd");
                }
            }
        }
        plugin.getConfig().set("specializations-version", 1);
        plugin.saveConfig();
    }
}