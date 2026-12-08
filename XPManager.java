package com.server.professions.xp;

import com.cryptomorin.xseries.XSound;
import com.cryptomorin.xseries.particles.XParticle;
import com.server.professions.ProfessionPlugin;
import com.server.professions.event.ProfessionLevelUpEvent;
import com.server.professions.event.ProfessionXPEvent;
import com.server.professions.profession.PlayerProfessionProfile;
import com.server.professions.profession.ProfessionData;
import com.server.professions.profession.ProfessionType;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Map;

public class XPManager {
    private final ProfessionPlugin plugin;
    public XPManager(ProfessionPlugin plugin) { this.plugin = plugin; }

    public boolean addXP(Player player, ProfessionType type, long amount, XPSource source) {
        if (!acceptsSource(type, source) || source != XPSource.ADMIN
                && ("CREATIVE".equals(player.getGameMode().name()) || "SPECTATOR".equals(player.getGameMode().name()))) return false;
        if (amount <= 0 || !plugin.getProfessionManager().hasProfession(player.getUniqueId(), type)) return false;
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null || profile.data(type).getLevel() >= plugin.getConfig().getInt("levels.max-level", 100)) return false;
        if (source != XPSource.ADMIN && source != XPSource.QUEST_REWARD) {
            double multiplier = Math.max(0.0D, plugin.getConfig().getDouble("levels.work-xp-multiplier", 1.25D));
            if (multiplier == 0.0D) return false;
            amount = Math.max(1L, Math.round(amount * multiplier));
            if (type == ProfessionType.ALCHEMIST) {
                int level = profile.data(type).getLevel();
                amount = Math.max(1L, Math.round(amount * (level <= 20 ? 1.5D : level <= 50 ? 1.25D : 1.0D)));
            }
        }
        if (source != XPSource.QUEST_REWARD && source != XPSource.ADMIN && !plugin.getAntiFarmManager().allow(player, type, source, amount)) {
            debug(player, type, amount, source, "anti-farm");
            return false;
        }
        ProfessionXPEvent event = new ProfessionXPEvent(player, type, source, amount);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled() || event.getAmount() <= 0) return false;
        ProfessionData data = profile.data(type);
        data.setXp(data.getXp() + event.getAmount());
        data.setTotalXp(data.getTotalXp() + event.getAmount());
        data.getStatistics().merge(source.name(), event.getAmount(), Long::sum);
        levelUp(player, type, data);
        plugin.updateProfessionSuffix(player.getUniqueId());
        long required = requiredXp(data.getLevel());
        plugin.getMessageUtil().actionBar(player, "xp-gained", Map.of("xp", String.valueOf(event.getAmount()), "profession", plugin.getMessageUtil().professionName(type, data.getLevel()), "current", String.valueOf(data.getXp()), "required", required <= 0 ? "MAX" : String.valueOf(required)));
        debug(player, type, event.getAmount(), source, "granted");
        return true;
    }

    public boolean acceptsSource(ProfessionType profession, XPSource source) {
        if (source == XPSource.ADMIN || source == XPSource.QUEST_REWARD) return true;
        return switch (profession) {
            case FARMER -> source == XPSource.HARVEST_CROP || source == XPSource.COLLECT_ITEM;
            case BLACKSMITH -> source == XPSource.MINE_ORE || source == XPSource.SMELT_ITEM || source == XPSource.CRAFT_ITEM;
            case ENCHANTER -> source == XPSource.ENCHANT_ITEM || source == XPSource.KILL_ENTITY;
            case BAKER -> source == XPSource.CRAFT_ITEM || source == XPSource.SMELT_ITEM;
            case MERCHANT -> source == XPSource.TRADE || source == XPSource.SELL_ITEM || source == XPSource.BUY_ITEM;
            case ALCHEMIST -> source == XPSource.BREW_POTION || source == XPSource.CRAFT_ITEM
                    || source == XPSource.SMELT_ITEM || source == XPSource.KILL_ENTITY || source == XPSource.ENCHANT_ITEM;
            case SHEPHERD -> source == XPSource.BREED_ENTITY || source == XPSource.TAME_ENTITY || source == XPSource.COLLECT_ITEM;
        };
    }

    public boolean acceptsActivity(ProfessionType profession, XPSource source, String subject) {
        if (!acceptsSource(profession, source)) return false;
        return switch (profession) {
            case FARMER -> switch (source) {
                case HARVEST_CROP -> configured(profession, "harvest", subject);
                case COLLECT_ITEM -> java.util.Set.of("MILK_BUCKET", "HONEY_BOTTLE", "HONEYCOMB", "WOOL").contains(subject);
                default -> false;
            };
            case BLACKSMITH -> switch (source) {
                case MINE_ORE -> configured(profession, "mine", subject);
                case SMELT_ITEM -> configured(profession, "smelt", subject);
                case CRAFT_ITEM -> subject.matches("(WOODEN|STONE|IRON|GOLDEN|DIAMOND|NETHERITE)_(SWORD|PICKAXE|AXE|SHOVEL|HOE|HELMET|CHESTPLATE|LEGGINGS|BOOTS)")
                        || java.util.Set.of("SHIELD", "SHEARS", "ANVIL", "CHAIN", "IRON_BARS").contains(subject);
                default -> false;
            };
            case ENCHANTER -> source == XPSource.ENCHANT_ITEM && subject.equals("ENCHANT")
                    || source == XPSource.KILL_ENTITY && java.util.Set.of("SPIDER", "CAVE_SPIDER", "WITCH", "BLAZE", "CREEPER").contains(subject);
            case BAKER -> source == XPSource.CRAFT_ITEM && configured(profession, "craft", subject)
                    || source == XPSource.SMELT_ITEM && configured(profession, "smelt", subject);
            case MERCHANT -> source == XPSource.TRADE && subject.equals("VILLAGER");
            case ALCHEMIST -> switch (source) {
                case BREW_POTION -> configured(profession, "brew", subject);
                case CRAFT_ITEM -> configured(profession, "craft", subject);
                case SMELT_ITEM -> configured(profession, "smelt", subject);
                case KILL_ENTITY -> configured(profession, "kill", subject);
                case ENCHANT_ITEM -> subject.equals("RITUAL");
                default -> false;
            };
            case SHEPHERD -> source == XPSource.BREED_ENTITY || source == XPSource.TAME_ENTITY
                    || source == XPSource.COLLECT_ITEM && subject.equals("ANIMAL_CARE");
        };
    }

    public long workXp(ProfessionType profession, String group, String material) {
        String path = "xp-sources." + profession.key() + "." + group + "." + material;
        if (plugin.getConfig().contains(path)) return Math.max(0L, plugin.getConfig().getLong(path));
        return 0L;
    }

    private boolean configured(ProfessionType profession, String group, String material) {
        return workXp(profession, group, material) > 0L;
    }

    public void setLevel(Player player, ProfessionType type, int level) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null) return;
        int maximum = plugin.getConfig().getInt("levels.max-level", 100);
        profile.data(type).setLevel(Math.max(1, Math.min(level, maximum)));
        profile.data(type).setXp(0);
        plugin.updateProfessionSuffix(player.getUniqueId());
    }

    public boolean prestige(Player player, ProfessionType type) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null || !profile.getSelectedProfessions().contains(type)) return false;
        ProfessionData data = profile.data(type);
        if (data.getLevel() < plugin.getConfig().getInt("levels.max-level", 100) || data.getPrestige() >= 2) return false;
        data.setPrestige(data.getPrestige() + 1);
        data.setLevel(1);
        data.setXp(0);
        data.getUnlockedPerks().clear();
        data.getCompletedQuests().clear();
        data.getActiveQuests().clear();
        data.getQuestProgress().clear();
        data.getQuestCooldowns().clear();
        plugin.updateProfessionSuffix(player.getUniqueId());
        plugin.getMessageUtil().message(player, "prestige-success", Map.of("profession", plugin.getMessageUtil().professionName(type), "prestige", String.valueOf(data.getPrestige())));
        return true;
    }

    public void removeXP(Player player, ProfessionType type, long amount) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile != null) profile.data(type).setXp(Math.max(0, profile.data(type).getXp() - amount));
    }

    public long requiredXp(int level) {
        if (level < 1 || level >= plugin.getConfig().getInt("levels.max-level", 100)) return 0;
        if (plugin.getConfig().getBoolean("levels.formula-enabled", true)) {
            double step = level - 1.0D;
            return Math.max(1L, Math.round(plugin.getConfig().getDouble("levels.base-xp", 600.0D)
                    + plugin.getConfig().getDouble("levels.xp-per-level", 90.0D) * step
                    + plugin.getConfig().getDouble("levels.quadratic-xp", 9.0D) * step * step));
        }
        java.util.List<Long> requirements = plugin.getConfig().getLongList("levels.requirements");
        return requirements.size() >= level ? requirements.get(level - 1) : 0;
    }

    private void levelUp(Player player, ProfessionType type, ProfessionData data) {
        int maximum = plugin.getConfig().getInt("levels.max-level", 100);
        long required;
        while (data.getLevel() < maximum && (required = requiredXp(data.getLevel())) > 0 && data.getXp() >= required) {
            data.setXp(data.getXp() - required);
            data.setLevel(data.getLevel() + 1);
            if (data.getLevel() == maximum) data.setXp(0);
            Bukkit.getPluginManager().callEvent(new ProfessionLevelUpEvent(player, type, data.getLevel()));
            handleLevelUp(player, type, data.getLevel());
            if (data.getLevel() == maximum && data.getPrestige() < 2) {
                plugin.getMessageUtil().message(player, "prestige-ready", Map.of("profession", plugin.getMessageUtil().professionName(type)));
            }
        }
    }

    private void handleLevelUp(Player player, ProfessionType type, int level) {
        Map<String, String> placeholders = Map.of("profession", plugin.getMessageUtil().professionName(type, level), "level", String.valueOf(level));
        plugin.getMessageUtil().message(player, "level-up", placeholders);
        plugin.getAbilityManager().announceUnlocks(player, type, level);
        if (plugin.getConfig().getBoolean("effects.level-up.enabled", true)) {
            player.sendTitle(plugin.getMessageUtil().format(plugin.getConfig().getString("effects.level-up.title", ""), placeholders), plugin.getMessageUtil().format(plugin.getConfig().getString("effects.level-up.subtitle", ""), placeholders), 10, 50, 20);
            XSound.matchXSound(plugin.getConfig().getString("effects.level-up.sound", "ENTITY_PLAYER_LEVELUP")).ifPresent(sound -> sound.play(player));
            XParticle.of(plugin.getConfig().getString("effects.level-up.particle", "END_ROD")).ifPresent(particle -> player.getWorld().spawnParticle(particle.get(), player.getLocation().add(0, 1, 0), plugin.getConfig().getInt("effects.level-up.particle-count", 30)));
        }
        for (String command : plugin.getConfig().getStringList("level-rewards." + type.key() + "." + level + ".commands")) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), plugin.getMessageUtil().replace(command, placeholders));
        }
    }

    private void debug(Player player, ProfessionType type, long amount, XPSource source, String reason) {
        if (plugin.isDebug()) plugin.getLogger().info(player.getName() + " " + type.key() + " " + source + " " + amount + " " + reason);
    }
}