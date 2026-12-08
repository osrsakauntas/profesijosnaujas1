package com.server.professions.xp;

import com.server.professions.ProfessionPlugin;
import com.server.professions.profession.ProfessionType;
import org.bukkit.entity.Player;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class AntiFarmManager {
    private final ProfessionPlugin plugin;
    private final Map<String, Long> cooldowns = new ConcurrentHashMap<>();
    private final Map<UUID, Deque<Entry>> rewards = new ConcurrentHashMap<>();
    private boolean enabled;
    private long cooldownMillis;
    private long minuteLimit;
    private long hourLimit;

    public AntiFarmManager(ProfessionPlugin plugin) { this.plugin = plugin; reload(); }

    public void reload() {
        enabled = plugin.getConfig().getBoolean("anti-farm.enabled", true);
        cooldownMillis = plugin.getConfig().getLong("anti-farm.cooldown-seconds", 3L) * 1000L;
        minuteLimit = plugin.getConfig().getLong("anti-farm.xp-limit-per-minute", 600L);
        hourLimit = plugin.getConfig().getLong("anti-farm.xp-limit-per-hour", 10000L);
    }

    public boolean allow(Player player, ProfessionType type, XPSource source, long amount) {
        if (!enabled || player.hasPermission("professions.bypass") || source == XPSource.MINE_ORE) return true;
        long now = System.currentTimeMillis();
        String key = player.getUniqueId() + ":" + type + ":" + source;
        Long previous = cooldowns.put(key, now);
        if (previous != null && now - previous < cooldownMillis) return false;
        Deque<Entry> entries = rewards.computeIfAbsent(player.getUniqueId(), ignored -> new ArrayDeque<>());
        while (!entries.isEmpty() && now - entries.peekFirst().time > 3_600_000L) entries.removeFirst();
        long minute = 0; long hour = 0;
        for (Entry entry : entries) { hour += entry.amount; if (now - entry.time <= 60_000L) minute += entry.amount; }
        if (minute + amount > minuteLimit || hour + amount > hourLimit) return false;
        entries.addLast(new Entry(now, amount));
        return true;
    }

    private record Entry(long time, long amount) { }
}