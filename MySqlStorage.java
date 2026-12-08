package com.server.professions.storage;

import com.server.professions.ProfessionPlugin;
import org.bukkit.configuration.ConfigurationSection;

public class MySqlStorage extends AbstractJdbcStorage {
    public MySqlStorage(ProfessionPlugin plugin) {
        super(url(plugin), credentials(plugin, "username"), credentials(plugin, "password"));
    }

    private static String url(ProfessionPlugin plugin) {
        ConfigurationSection mysql = plugin.getConfig().getConfigurationSection("storage.mysql");
        String host = mysql == null ? "localhost" : mysql.getString("host", "localhost");
        int port = mysql == null ? 3306 : mysql.getInt("port", 3306);
        String database = mysql == null ? "minecraft" : mysql.getString("database", "minecraft");
        String parameters = mysql == null ? "" : mysql.getString("parameters", "");
        if (!("&" + parameters).contains("&connectTimeout=")) {
            parameters += (parameters.isEmpty() ? "" : "&") + "connectTimeout=10000";
        }
        if (!("&" + parameters).contains("&socketTimeout=")) {
            parameters += (parameters.isEmpty() ? "" : "&") + "socketTimeout=10000";
        }
        return "jdbc:mysql://" + host + ":" + port + "/" + database + (parameters.isEmpty() ? "" : "?" + parameters);
    }

    private static String credentials(ProfessionPlugin plugin, String key) {
        ConfigurationSection mysql = plugin.getConfig().getConfigurationSection("storage.mysql");
        return mysql == null ? "" : mysql.getString(key, "");
    }
}