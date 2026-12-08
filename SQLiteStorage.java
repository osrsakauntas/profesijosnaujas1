package com.server.professions.storage;

import com.server.professions.ProfessionPlugin;

import java.io.File;

public class SQLiteStorage extends AbstractJdbcStorage {
    public SQLiteStorage(ProfessionPlugin plugin) {
        super("jdbc:sqlite:" + new File(plugin.getDataFolder(), plugin.getConfig().getString("storage.sqlite-file", "professions.db")).getAbsolutePath(), null, null);
    }
}