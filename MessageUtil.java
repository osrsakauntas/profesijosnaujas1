package com.server.professions.util;

import com.server.professions.ProfessionPlugin;
import com.server.professions.profession.ProfessionType;
import lombok.RequiredArgsConstructor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.md_5.bungee.api.ChatColor;
import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RequiredArgsConstructor
public class MessageUtil {
    private static final Pattern HEX = Pattern.compile("(?i)#[0-9a-f]{6}");
    private static final Pattern LEGACY_HEX = Pattern.compile("(?i)[&§]x(?:[&§][0-9a-f]){6}");
    private static final Pattern COLOR = Pattern.compile("(?i)&([0-9a-f])");
    private static final String LORE_DIVIDER = "────────────────────────";
    private final ProfessionPlugin plugin;
    private YamlConfiguration cachedMessages;
    public void message(Player player, String key) { message(player, key, Map.of()); }
    public void message(Player player, String key, Map<String, String> placeholders) { player.sendMessage(chat(Objects.requireNonNullElse(messages().getString(key), "&d✘ &7Trūksta žinutės: &f" + key), placeholders)); }
    public void message(CommandSender sender, String key, Map<String, String> placeholders) { sender.sendMessage(chat(Objects.requireNonNullElse(messages().getString(key), "&d✘ &7Trūksta žinutės: &f" + key), placeholders)); }
    public void actionBar(Player player, String key, Map<String, String> placeholders) { player.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(format(Objects.requireNonNullElse(messages().getString(key), ""), placeholders))); }
    public BossBar bossBar(Player player, String key, Map<String, String> placeholders) {
        BossBar bar = Bukkit.createBossBar(format(Objects.requireNonNullElse(messages().getString(key), ""), placeholders),
                BarColor.PURPLE, BarStyle.SOLID);
        bar.addPlayer(player);
        return bar;
    }
    public String professionName(ProfessionType type) { return professionColor(type) + ChatColor.stripColor(format(plugin.getConfig().getString("professions." + type.key() + ".display-name", type.key()))); }
    public String professionName(ProfessionType type, int level) {
        if (level >= plugin.getConfig().getInt("professions." + type.key() + ".title-level", 50)) {
            String title = plugin.getConfig().getString("professions." + type.key() + ".level-50-title");
            if (title != null && !title.isBlank()) return professionColor(type) + ChatColor.stripColor(format(title));
        }
        return professionName(type);
    }
    private String professionColor(ProfessionType type) {
        return ChatColor.translateAlternateColorCodes('&', plugin.getConfig().getString("professions." + type.key() + ".color", "&f"));
    }
    public String professionGuiName(ProfessionType type, int level) {
        return professionColor(type) + ChatColor.BOLD + ChatColor.stripColor(professionName(type, level));
    }
    public String replace(String value, Map<String, String> placeholders) { for (Map.Entry<String, String> entry : placeholders.entrySet()) value = value.replace("%" + entry.getKey() + "%", entry.getValue()); return value; }
    public String format(String value) { return format(value, Map.of()); }
    public String format(String value, Map<String, String> placeholders) {
        String text = palette(value == null ? "" : value);
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            text = text.replace("%" + entry.getKey() + "%", entry.getKey().equals("bar")
                    ? entry.getValue() : palette(entry.getValue()));
        }
        return ChatColor.translateAlternateColorCodes('&', text);
    }
    public String chat(String value) { return chat(value, Map.of()); }
    public String chat(String value, Map<String, String> placeholders) {
        String body = format(value, placeholders);
        if (ChatColor.stripColor(body).startsWith("[Profesijos]")) {
            body = body.substring(body.indexOf(']') + 1).stripLeading();
        }
        String prefix = messages().getString("prefix", "&5✦ &dProfesijos &8» &7");
        if (ChatColor.stripColor(format(prefix)).trim().equals("[Profesijos]")) prefix = "&5✦ &dProfesijos &8» &7";
        return format(prefix) + body;
    }
    private String palette(String value) {
        String text = LEGACY_HEX.matcher(HEX.matcher(value).replaceAll("&d")).replaceAll("&d");
        // Preserve rendered section-code colors when profession labels are formatted again.
        Matcher matcher = COLOR.matcher(text);
        StringBuffer output = new StringBuffer();
        while (matcher.find()) {
            char color = Character.toLowerCase(matcher.group(1).charAt(0));
            char replacement = switch (color) {
                case '5', '7', '8', 'd', 'f' -> color;
                case '0' -> '8';
                case '1', '3' -> '5';
                case '6', '9' -> 'd';
                case 'b', 'e' -> 'f';
                default -> '7';
            };
            matcher.appendReplacement(output, Matcher.quoteReplacement("&" + replacement));
        }
        matcher.appendTail(output);
        return output.toString();
    }
    public String guiTitle(String value) {
        String text = ChatColor.stripColor(format(value)).replaceFirst("^✦\\s*", "");
        return format("&5✦ &f" + text);
    }
    public String guiName(String value) {
        String text = ChatColor.stripColor(format(value));
        return text.isBlank() ? text : format("&d&l" + text);
    }
    public List<String> guiLore(List<String> lines) {
        if (lines == null || lines.isEmpty()) return List.of();
        List<String> lore = new ArrayList<>();
        for (String line : lines) {
            if (ChatColor.stripColor(format(line)).matches("[-─━]{3,}")) continue;
            if (ChatColor.stripColor(format(line)).isBlank()) {
                lore.add("");
                continue;
            }
            StringBuilder wrapped = new StringBuilder();
            for (String word : format("&r&7" + line).split(" ")) {
                if (ChatColor.stripColor(wrapped.toString()).length() + ChatColor.stripColor(word).length() + 1 > 48
                        && !ChatColor.stripColor(wrapped.toString()).isBlank()) {
                    lore.add(wrapped.toString());
                    String continuation = org.bukkit.ChatColor.getLastColors(wrapped.toString());
                    wrapped = new StringBuilder(continuation).append(word);
                } else {
                    if (!wrapped.isEmpty()) wrapped.append(' ');
                    wrapped.append(word);
                }
            }
            lore.add(wrapped.toString());
        }
        while (!lore.isEmpty() && lore.get(0).isBlank()) lore.remove(0);
        while (!lore.isEmpty() && lore.get(lore.size() - 1).isBlank()) lore.remove(lore.size() - 1);
        if (lore.isEmpty()) return List.of();
        lore.add(0, format("&8&m" + LORE_DIVIDER));
        lore.add(format("&8&m" + LORE_DIVIDER));
        return lore;
    }
    public void reload() { cachedMessages = null; }
    private YamlConfiguration messages() {
        if (cachedMessages != null) return cachedMessages;
        YamlConfiguration custom = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "messages.yml"));
        try (InputStreamReader reader = new InputStreamReader(plugin.getResource("messages.yml"), StandardCharsets.UTF_8)) {
            custom.setDefaults(YamlConfiguration.loadConfiguration(reader));
        } catch (java.io.IOException exception) {
            plugin.getLogger().warning("Nepavyko perskaityti numatytųjų žinučių: " + exception.getMessage());
        }
        cachedMessages = custom;
        return cachedMessages;
    }
}