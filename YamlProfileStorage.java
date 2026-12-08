package com.server.professions.storage;

import com.server.professions.disease.DiseaseType;
import com.server.professions.profession.PlayerProfessionProfile;
import com.server.professions.profession.ProfessionData;
import com.server.professions.profession.ProfessionType;
import com.server.professions.quest.DailyQuestData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;

public class YamlProfileStorage {
    private final Path directory;

    public YamlProfileStorage(File dataFolder) {
        this.directory = new File(dataFolder, "playerdata").toPath();
    }

    public PlayerProfessionProfile load(UUID uniqueId) {
        Path file = directory.resolve(uniqueId + ".yml");
        PlayerProfessionProfile profile = new PlayerProfessionProfile(uniqueId);
        if (Files.notExists(file)) {
            return profile;
        }
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.options().pathSeparator('/');
        try {
            configuration.load(file.toFile());
        } catch (IOException | InvalidConfigurationException exception) {
            throw new IllegalStateException("Nepavyko nuskaityti profesijų failo: " + file, exception);
        }
        if (configuration.getInt("format-version") != 1
                || !uniqueId.toString().equals(configuration.getString("uuid"))
                || !configuration.isList("selected-professions")) {
            throw new IllegalStateException("Netinkamas profesijų failas: " + file);
        }
        for (String key : configuration.getStringList("selected-professions")) {
            if (key.equalsIgnoreCase("lyderis") || key.equalsIgnoreCase("architect")
                    || key.equalsIgnoreCase("architektas") || key.equalsIgnoreCase("mūrininkas")
                    || key.equalsIgnoreCase("murininkas") || key.equalsIgnoreCase("fisherman")
                    || key.equalsIgnoreCase("žvejys") || key.equalsIgnoreCase("zvejys")
                    || key.equalsIgnoreCase("žūklys") || key.equalsIgnoreCase("zuklys")
                    || key.equalsIgnoreCase("gelmėnas") || key.equalsIgnoreCase("gelmenas")) continue;
            ProfessionType type = ProfessionType.from(key)
                    .orElseThrow(() -> new IllegalStateException("Nežinoma profesija faile " + file + ": " + key));
            profile.getSelectedProfessions().add(type);
        }
        ConfigurationSection professions = requiredSection(configuration, "professions");
        for (ProfessionType type : ProfessionType.values()) {
            if ((type == ProfessionType.ALCHEMIST || type == ProfessionType.SHEPHERD)
                    && !professions.isConfigurationSection(type.key())) continue;
            ConfigurationSection section = requiredSection(professions, type.key());
            ProfessionData data = profile.data(type);
            data.setLevel(section.getInt("level", 1));
            data.setPrestige(section.getInt("prestige"));
            data.setXp(section.getLong("xp"));
            data.setTotalXp(section.getLong("total-xp"));
            data.setCompletedQuests(new HashSet<>(section.getStringList("completed-quests")));
            data.setActiveQuests(new HashSet<>(section.getStringList("active-quests")));
            data.setUnlockedPerks(new HashSet<>(section.getStringList("unlocked-perks")));
            data.setQuestProgress(readLongMap(section, "quest-progress"));
            data.setQuestCooldowns(readLongMap(section, "quest-cooldowns"));
            data.setStatistics(readLongMap(section, "statistics"));
        }
        profile.getDiscoveredFish().addAll(configuration.getStringList("discovered-fish"));
        ConfigurationSection daily = requiredSection(configuration, "daily-quests");
        DailyQuestData dailyData = profile.getDailyQuests();
        dailyData.setResetDay(daily.getLong("reset-day", -1L));
        dailyData.setCompletedQuests(new HashSet<>(daily.getStringList("completed-quests")));
        dailyData.setActiveQuests(new HashSet<>(daily.getStringList("active-quests")));
        dailyData.setQuestProgress(readLongMap(daily, "quest-progress"));
        dailyData.setQuestCooldowns(readLongMap(daily, "quest-cooldowns"));
        ConfigurationSection diseases = requiredSection(configuration, "diseases");
        if (diseases.getInt("system-version") >= 2) {
            readLongMap(diseases, "active").forEach((key, value) -> {
                try {
                    profile.getDiseases().getActiveDiseases().put(DiseaseType.valueOf(key), value);
                } catch (IllegalArgumentException ignored) {
                }
            });
            readLongMap(diseases, "medicine-doses").forEach((key, value) -> {
                try {
                    DiseaseType disease = DiseaseType.valueOf(key);
                    if (profile.getDiseases().hasDisease(disease)) {
                        profile.getDiseases().getMedicineDoses().put(disease, Math.toIntExact(value));
                    }
                } catch (IllegalArgumentException ignored) {
                }
            });
            ConfigurationSection exposure = diseases.getConfigurationSection("exposure-seconds");
            for (DiseaseType disease : DiseaseType.values()) {
                profile.getDiseases().getExposureSeconds().put(disease,
                        exposure == null ? 0.0 : Math.max(0, exposure.getDouble(disease.name())));
            }
            profile.getDiseases().setTravelledBlocks(Math.max(0, diseases.getDouble("travelled-blocks")));
            profile.getDiseases().setRestSeconds(Math.max(0, diseases.getDouble("rest-seconds")));
        }
        return profile;
    }

    public void save(PlayerProfessionProfile profile) {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.options().pathSeparator('/');
        configuration.set("format-version", 1);
        configuration.set("uuid", profile.getUniqueId().toString());
        configuration.set("selected-professions", profile.getSelectedProfessions().stream().map(ProfessionType::key).toList());
        ConfigurationSection professions = configuration.createSection("professions");
        for (ProfessionType type : ProfessionType.values()) {
            ConfigurationSection section = professions.createSection(type.key());
            ProfessionData data = profile.data(type);
            section.set("level", data.getLevel());
            section.set("prestige", data.getPrestige());
            section.set("xp", data.getXp());
            section.set("total-xp", data.getTotalXp());
            section.set("completed-quests", new ArrayList<>(data.getCompletedQuests()));
            section.set("active-quests", new ArrayList<>(data.getActiveQuests()));
            section.set("unlocked-perks", new ArrayList<>(data.getUnlockedPerks()));
            section.createSection("quest-progress", data.getQuestProgress());
            section.createSection("quest-cooldowns", data.getQuestCooldowns());
            section.createSection("statistics", data.getStatistics());
        }
        configuration.set("discovered-fish", new ArrayList<>(profile.getDiscoveredFish()));
        ConfigurationSection daily = configuration.createSection("daily-quests");
        DailyQuestData dailyData = profile.getDailyQuests();
        daily.set("reset-day", dailyData.getResetDay());
        daily.set("completed-quests", new ArrayList<>(dailyData.getCompletedQuests()));
        daily.set("active-quests", new ArrayList<>(dailyData.getActiveQuests()));
        daily.createSection("quest-progress", dailyData.getQuestProgress());
        daily.createSection("quest-cooldowns", dailyData.getQuestCooldowns());
        ConfigurationSection diseases = configuration.createSection("diseases");
        diseases.set("system-version", 2);
        diseases.set("travelled-blocks", profile.getDiseases().getTravelledBlocks());
        diseases.set("rest-seconds", profile.getDiseases().getRestSeconds());
        ConfigurationSection exposure = diseases.createSection("exposure-seconds");
        profile.getDiseases().getExposureSeconds().forEach((type, seconds) -> exposure.set(type.name(), seconds));
        ConfigurationSection active = diseases.createSection("active");
        profile.getDiseases().getActiveDiseases().forEach((type, time) -> active.set(type.name(), time));
        ConfigurationSection doses = diseases.createSection("medicine-doses");
        profile.getDiseases().getMedicineDoses().forEach((type, count) -> doses.set(type.name(), count));

        Path file = directory.resolve(profile.getUniqueId() + ".yml");
        try {
            Files.createDirectories(directory);
            Path temporary = Files.createTempFile(directory, profile.getUniqueId() + "-", ".tmp");
            try {
                Files.writeString(temporary, configuration.saveToString(), StandardCharsets.UTF_8);
                try {
                    Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException exception) {
                    Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Nepavyko išsaugoti profesijų failo: " + file, exception);
        }
    }

    private ConfigurationSection requiredSection(ConfigurationSection parent, String key) {
        ConfigurationSection section = parent.getConfigurationSection(key);
        if (section == null) {
            throw new IllegalStateException("Profesijų faile trūksta skyriaus: " + parent.getCurrentPath() + "/" + key);
        }
        return section;
    }

    private Map<String, Long> readLongMap(ConfigurationSection parent, String key) {
        ConfigurationSection section = requiredSection(parent, key);
        Map<String, Long> values = new HashMap<>();
        section.getValues(false).forEach((name, value) -> {
            if (!(value instanceof Number number)) {
                throw new IllegalStateException("Netinkama skaitinė reikšmė profesijų faile: " + key + "/" + name);
            }
            values.put(name, number.longValue());
        });
        return values;
    }
}