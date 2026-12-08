package com.server.professions.storage;

import com.server.professions.profession.PlayerProfessionProfile;
import com.server.professions.profession.ProfessionData;
import com.server.professions.profession.ProfessionType;
import com.server.professions.disease.DiseaseType;
import com.server.professions.quest.DailyQuestData;
import org.bukkit.Location;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public abstract class AbstractJdbcStorage implements ProfessionStorage {
    private final String url;
    private final String username;
    private final String password;

    protected AbstractJdbcStorage(String url, String username, String password) {
        this.url = url;
        this.username = username;
        this.password = password;
    }

    protected Connection connection() throws SQLException {
        return username == null ? DriverManager.getConnection(url) : DriverManager.getConnection(url, username, password);
    }

    @Override
    public void initialize() {
        try (Connection connection = connection();
             PreparedStatement professions = connection.prepareStatement("CREATE TABLE IF NOT EXISTS profession_data (uuid VARCHAR(36) NOT NULL, profession VARCHAR(32) NOT NULL, level_value INT NOT NULL, xp BIGINT NOT NULL, total_xp BIGINT NOT NULL, selected_value BOOLEAN NOT NULL, completed TEXT NOT NULL, active TEXT NOT NULL, perks TEXT NOT NULL, progress TEXT NOT NULL, quest_cooldowns TEXT NOT NULL, statistics TEXT NOT NULL, fish_discoveries TEXT NOT NULL, PRIMARY KEY (uuid, profession))");
             PreparedStatement dailyQuests = connection.prepareStatement("CREATE TABLE IF NOT EXISTS daily_quest_data (uuid VARCHAR(36) NOT NULL PRIMARY KEY, reset_day BIGINT NOT NULL, completed TEXT NOT NULL, active TEXT NOT NULL, progress TEXT NOT NULL, quest_cooldowns TEXT NOT NULL)");
             PreparedStatement diseases = connection.prepareStatement("CREATE TABLE IF NOT EXISTS disease_data (uuid VARCHAR(36) NOT NULL PRIMARY KEY, active_diseases TEXT NOT NULL)");
             PreparedStatement placedOres = connection.prepareStatement("CREATE TABLE IF NOT EXISTS placed_blacksmith_ores (world_name VARCHAR(128) NOT NULL, x INT NOT NULL, y INT NOT NULL, z INT NOT NULL, PRIMARY KEY (world_name, x, y, z))")) {
            professions.executeUpdate();
            try (PreparedStatement prestigeMigration = connection.prepareStatement("ALTER TABLE profession_data ADD COLUMN prestige INT NOT NULL DEFAULT 0")) {
                prestigeMigration.executeUpdate();
            } catch (SQLException ignored) {
            }
            try (PreparedStatement cooldownMigration = connection.prepareStatement("ALTER TABLE profession_data ADD COLUMN quest_cooldowns TEXT NOT NULL DEFAULT ''")) {
                cooldownMigration.executeUpdate();
            } catch (SQLException ignored) {
            }
            try (PreparedStatement discoveriesMigration = connection.prepareStatement("ALTER TABLE profession_data ADD COLUMN fish_discoveries TEXT NOT NULL DEFAULT ''")) {
                discoveriesMigration.executeUpdate();
            } catch (SQLException ignored) {
            }
            dailyQuests.executeUpdate();
            try (PreparedStatement cooldownMigration = connection.prepareStatement("ALTER TABLE daily_quest_data ADD COLUMN quest_cooldowns TEXT NOT NULL DEFAULT ''")) {
                cooldownMigration.executeUpdate();
            } catch (SQLException ignored) {
            }
            diseases.executeUpdate();
            placedOres.executeUpdate();
        } catch (SQLException exception) {
            throw new IllegalStateException("Nepavyko inicializuoti profesijų duomenų bazės", exception);
        }
    }

    @Override
    public PlayerProfessionProfile load(UUID uniqueId) {
        PlayerProfessionProfile profile = new PlayerProfessionProfile(uniqueId);
        try (Connection connection = connection(); PreparedStatement statement = connection.prepareStatement("SELECT * FROM profession_data WHERE uuid = ?")) {
            statement.setString(1, uniqueId.toString());
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    ProfessionType type = ProfessionType.from(result.getString("profession")).orElse(null);
                    if (type == null) {
                        continue;
                    }
                    ProfessionData data = profile.data(type);
                    data.setLevel(result.getInt("level_value"));
                    data.setPrestige(Math.max(0, Math.min(2, result.getInt("prestige"))));
                    data.setXp(result.getLong("xp"));
                    data.setTotalXp(result.getLong("total_xp"));
                    data.setCompletedQuests(decodeSet(result.getString("completed")));
                    data.setActiveQuests(decodeSet(result.getString("active")));
                    data.setUnlockedPerks(decodeSet(result.getString("perks")));
                    data.setQuestProgress(decodeMap(result.getString("progress")));
                    data.setQuestCooldowns(decodeMap(result.getString("quest_cooldowns")));
                    data.setStatistics(decodeMap(result.getString("statistics")));
                    if (result.getBoolean("selected_value")) {
                        profile.getSelectedProfessions().add(type);
                    }
                }
            }
            try (PreparedStatement dailyStatement = connection.prepareStatement("SELECT * FROM daily_quest_data WHERE uuid = ?")) {
                dailyStatement.setString(1, uniqueId.toString());
                try (ResultSet result = dailyStatement.executeQuery()) {
                    if (result.next()) {
                        DailyQuestData data = profile.getDailyQuests();
                        data.setResetDay(result.getLong("reset_day"));
                        data.setCompletedQuests(decodeSet(result.getString("completed")));
                        data.setActiveQuests(decodeSet(result.getString("active")));
                        data.setQuestProgress(decodeMap(result.getString("progress")));
                        data.setQuestCooldowns(decodeMap(result.getString("quest_cooldowns")));
                    }
                }
            }
            try (PreparedStatement diseaseStatement = connection.prepareStatement("SELECT active_diseases FROM disease_data WHERE uuid = ?")) {
                diseaseStatement.setString(1, uniqueId.toString());
                try (ResultSet result = diseaseStatement.executeQuery()) {
                    if (result.next()) {
                        for (Map.Entry<String, Long> entry : decodeMap(result.getString("active_diseases")).entrySet()) {
                            try {
                                if (entry.getKey().endsWith("_DOSES")) {
                                    DiseaseType disease = DiseaseType.valueOf(entry.getKey().substring(0, entry.getKey().length() - 6));
                                    profile.getDiseases().getMedicineDoses().put(disease, entry.getValue().intValue());
                                } else {
                                    profile.getDiseases().getActiveDiseases().put(DiseaseType.valueOf(entry.getKey()), entry.getValue());
                                }
                            } catch (IllegalArgumentException ignored) {
                            }
                        }
                    }
                }
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Nepavyko užkrauti profesijų duomenų", exception);
        }
        return profile;
    }

    @Override
    public void save(PlayerProfessionProfile profile) {
        try (Connection connection = connection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement delete = connection.prepareStatement("DELETE FROM profession_data WHERE uuid = ?")) {
                delete.setString(1, profile.getUniqueId().toString());
                delete.executeUpdate();
            }
            try (PreparedStatement delete = connection.prepareStatement("DELETE FROM daily_quest_data WHERE uuid = ?")) {
                delete.setString(1, profile.getUniqueId().toString());
                delete.executeUpdate();
            }
            try (PreparedStatement delete = connection.prepareStatement("DELETE FROM disease_data WHERE uuid = ?")) {
                delete.setString(1, profile.getUniqueId().toString());
                delete.executeUpdate();
            }
            try (PreparedStatement insert = connection.prepareStatement("INSERT INTO profession_data (uuid, profession, level_value, xp, total_xp, selected_value, completed, active, perks, progress, quest_cooldowns, statistics, fish_discoveries, prestige) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                for (ProfessionType type : ProfessionType.values()) {
                    ProfessionData data = profile.data(type);
                    insert.setString(1, profile.getUniqueId().toString());
                    insert.setString(2, type.key());
                    insert.setInt(3, data.getLevel());
                    insert.setLong(4, data.getXp());
                    insert.setLong(5, data.getTotalXp());
                    insert.setBoolean(6, profile.getSelectedProfessions().contains(type));
                    insert.setString(7, encodeSet(data.getCompletedQuests()));
                    insert.setString(8, encodeSet(data.getActiveQuests()));
                    insert.setString(9, encodeSet(data.getUnlockedPerks()));
                    insert.setString(10, encodeMap(data.getQuestProgress()));
                    insert.setString(11, encodeMap(data.getQuestCooldowns()));
                    insert.setString(12, encodeMap(data.getStatistics()));
                    insert.setString(13, "");
                    insert.setInt(14, data.getPrestige());
                    insert.addBatch();
                }
                insert.executeBatch();
            }
            try (PreparedStatement insert = connection.prepareStatement("INSERT INTO daily_quest_data (uuid, reset_day, completed, active, progress, quest_cooldowns) VALUES (?, ?, ?, ?, ?, ?)")) {
                DailyQuestData data = profile.getDailyQuests();
                insert.setString(1, profile.getUniqueId().toString());
                insert.setLong(2, data.getResetDay());
                insert.setString(3, encodeSet(data.getCompletedQuests()));
                insert.setString(4, encodeSet(data.getActiveQuests()));
                insert.setString(5, encodeMap(data.getQuestProgress()));
                insert.setString(6, encodeMap(data.getQuestCooldowns()));
                insert.executeUpdate();
            }
            try (PreparedStatement insert = connection.prepareStatement("INSERT INTO disease_data (uuid, active_diseases) VALUES (?, ?)")) {
                Map<String, Long> diseases = new HashMap<>();
                profile.getDiseases().getActiveDiseases().forEach((disease, infectedAt) -> diseases.put(disease.name(), infectedAt));
                profile.getDiseases().getMedicineDoses().forEach((disease, doses) -> diseases.put(disease.name() + "_DOSES", doses.longValue()));
                insert.setString(1, profile.getUniqueId().toString());
                insert.setString(2, encodeMap(diseases));
                insert.executeUpdate();
            }
            connection.commit();
        } catch (SQLException exception) {
            throw new IllegalStateException("Nepavyko išsaugoti profesijų duomenų", exception);
        }
    }

    @Override
    public void recordPlacedBlacksmithOre(Location location) {
        try (Connection connection = connection(); PreparedStatement statement = connection.prepareStatement("INSERT INTO placed_blacksmith_ores (world_name, x, y, z) VALUES (?, ?, ?, ?)")) {
            statement.setString(1, location.getWorld().getName());
            statement.setInt(2, location.getBlockX());
            statement.setInt(3, location.getBlockY());
            statement.setInt(4, location.getBlockZ());
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new IllegalStateException("Nepavyko pažymėti padėtos rūdos", exception);
        }
    }

    @Override
    public boolean consumePlacedBlacksmithOre(Location location) {
        try (Connection connection = connection(); PreparedStatement statement = connection.prepareStatement("DELETE FROM placed_blacksmith_ores WHERE world_name = ? AND x = ? AND y = ? AND z = ?")) {
            statement.setString(1, location.getWorld().getName());
            statement.setInt(2, location.getBlockX());
            statement.setInt(3, location.getBlockY());
            statement.setInt(4, location.getBlockZ());
            return statement.executeUpdate() > 0;
        } catch (SQLException exception) {
            throw new IllegalStateException("Nepavyko patikrinti padėtos rūdos", exception);
        }
    }

    private String encodeSet(Set<String> values) {
        return String.join(";", values.stream().map(value -> value.replace(";", "")).toList());
    }

    private Set<String> decodeSet(String value) {
        Set<String> values = new HashSet<>();
        if (value != null && !value.isEmpty()) {
            for (String entry : value.split(";")) {
                if (!entry.isEmpty()) values.add(entry);
            }
        }
        return values;
    }

    private String encodeMap(Map<String, Long> values) {
        return String.join(";", values.entrySet().stream().map(entry -> entry.getKey().replace(";", "") + "=" + entry.getValue()).toList());
    }

    private Map<String, Long> decodeMap(String value) {
        Map<String, Long> values = new HashMap<>();
        if (value == null || value.isEmpty()) return values;
        for (String entry : value.split(";")) {
            String[] parts = entry.split("=", 2);
            if (parts.length == 2) {
                try {
                    values.put(parts[0], Long.parseLong(parts[1]));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return values;
    }

    @Override
    public void close() {
    }
}