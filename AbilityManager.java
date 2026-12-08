package com.server.professions.ability;

import com.server.professions.ProfessionPlugin;
import com.server.professions.event.ProfessionLevelUpEvent;
import com.server.professions.event.ProfessionXPEvent;
import com.server.professions.profession.PlayerProfessionProfile;
import com.server.professions.profession.ProfessionData;
import com.server.professions.profession.ProfessionType;
import com.server.professions.xp.XPSource;
import lombok.RequiredArgsConstructor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

@RequiredArgsConstructor
public class AbilityManager implements Listener {
    private final ProfessionPlugin plugin;
    private final Map<ProfessionType, List<AbilityDefinition>> abilities = new EnumMap<>(ProfessionType.class);

    public void reload() {
        ProfessionProgression.install(plugin);
        plugin.getQuestManager().reload();
        abilities.clear();
        ConfigurationSection abilitiesSection = plugin.getConfig().getConfigurationSection("abilities");
        for (ProfessionType profession : ProfessionType.values()) {
            List<AbilityDefinition> definitions = new ArrayList<>();
            ConfigurationSection professionSection = abilitiesSection == null ? null : abilitiesSection.getConfigurationSection(profession.key());
            if (professionSection != null) {
                for (String levelKey : professionSection.getKeys(false)) {
                    try {
                        ConfigurationSection section = professionSection.getConfigurationSection(levelKey);
                        if (section == null) continue;
                        int level = section.contains("unlock-level")
                                ? section.getInt("unlock-level") : Integer.parseInt(levelKey);
                        definitions.add(loadAbility(profession, level, section));
                    } catch (IllegalArgumentException ignored) {
                        plugin.getLogger().warning("Neteisingas ability lygis: " + profession.key() + "." + levelKey);
                    }
                }
            }
            abilities.put(profession, definitions);
        }
    }

    public List<AbilityDefinition> getAbilities(ProfessionType profession) {
        return abilities.getOrDefault(profession, List.of());
    }

    public List<AbilityDefinition> getUnlockedAbilities(Player player, ProfessionType profession) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null || !profile.getSelectedProfessions().contains(profession)) return List.of();
        return getUnlockedAbilities(profile.data(profession), profession);
    }

    public int getUnlockedCount(Player player, ProfessionType profession) {
        return getUnlockedAbilities(player, profession).size();
    }

    public List<AbilityDefinition> getAbilitiesUnlockedAt(ProfessionType profession, int level) {
        return getAbilities(profession).stream()
                .filter(ability -> ability.getUnlockLevel() == level)
                .toList();
    }

    public void announceUnlocks(Player player, ProfessionType profession, int level) {
        for (AbilityDefinition ability : getAbilitiesUnlockedAt(profession, level)) {
            if (!ability.isEnabled()) continue;
            player.sendMessage(plugin.getMessageUtil().chat("&d✦ &fNaujas atrakinimas &8• &f" + ability.getName()));
            ability.getDescription().forEach(line -> player.sendMessage(plugin.getMessageUtil().format("&8  ↳ &7" + line)));
        }
    }

    @EventHandler
    public void onLevelUp(ProfessionLevelUpEvent event) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(event.getPlayer().getUniqueId());
        if (profile == null) return;
        ProfessionData data = profile.data(event.getProfession());
        for (AbilityDefinition ability : getUnlockedAbilities(data, event.getProfession())) {
            data.getUnlockedPerks().add(ability.getId());
        }
    }

    @EventHandler
    public void onProfessionXp(ProfessionXPEvent event) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(event.getPlayer().getUniqueId());
        double bonus = bestValue(event.getPlayer(), event.getProfession(), "XP_MULTIPLIER", event.getSource())
                + (profile == null ? 0 : profile.data(event.getProfession()).getPrestige() * 10.0D);
        if (bonus > 0.0D) {
            event.setAmount(Math.max(1L, Math.round(event.getAmount() * (1.0D + bonus / 100.0D))));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onProfessionDamaged(org.bukkit.event.entity.EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        double reduction = 0;
        if (event.getCause() == org.bukkit.event.entity.EntityDamageEvent.DamageCause.MAGIC
                || event.getCause() == org.bukkit.event.entity.EntityDamageEvent.DamageCause.POISON) {
            reduction = Math.max(reduction, bestValue(player, ProfessionType.ENCHANTER, "MAGIC_REDUCTION", XPSource.ENCHANT_ITEM));
        }
        event.setDamage(event.getDamage() * (1.0D - Math.min(75, reduction) / 100.0D));
    }

    @EventHandler(ignoreCancelled = true)
    public void onToolDamage(org.bukkit.event.player.PlayerItemDamageEvent event) {
        if (roll(event.getPlayer(), ProfessionType.BLACKSMITH, "DURABILITY_SAVE", XPSource.CRAFT_ITEM)) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true, priority = org.bukkit.event.EventPriority.MONITOR)
    public void onMeal(org.bukkit.event.player.PlayerItemConsumeEvent event) {
        if (!event.getItem().getType().isEdible()) return;
        if (plugin.getFoodQualityManager().isUnsafe(event.getItem())) return;
        double healing = bestValue(event.getPlayer(), ProfessionType.BAKER, "MEAL_HEAL", XPSource.CRAFT_ITEM);
        double saturation = bestValue(event.getPlayer(), ProfessionType.BAKER, "MEAL_SATURATION", XPSource.CRAFT_ITEM);
        if (healing <= 0 && saturation <= 0) return;
        Player player = event.getPlayer();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!player.isOnline() || player.isDead() || !plugin.getProfessionManager().hasProfession(player.getUniqueId(), ProfessionType.BAKER)) return;
            player.setHealth(Math.min(player.getMaxHealth(), player.getHealth() + healing));
            player.setSaturation(Math.min(player.getFoodLevel(), player.getSaturation() + (float) saturation));
        });
    }

    public int requiredLevel(ProfessionType profession, XPSource source, String subject) {
        for (AbilityDefinition ability : getAbilities(profession)) {
            if (ability.getType().equals("ACTION_UNLOCK") && ability.appliesTo(source) && ability.getSubjects().contains(subject)) {
                return ability.isEnabled() ? ability.getUnlockLevel() : Integer.MAX_VALUE;
            }
        }
        return 1;
    }

    public boolean canPerform(Player player, ProfessionType profession, XPSource source, String subject) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        return profile != null && profile.getSelectedProfessions().contains(profession)
                && profile.data(profession).getLevel() >= requiredLevel(profession, source, subject);
    }

    public boolean isRaceLeader(Player player) {
        return plugin.getRaceLeaderManager() != null && plugin.getRaceLeaderManager().isLeader(player);
    }

    public boolean hasWorkAccess(Player player, ProfessionType profession) {
        return plugin.getProfessionManager().hasProfession(player.getUniqueId(), profession) || isRaceLeader(player);
    }

    public boolean canWork(Player player, ProfessionType profession, XPSource source, String subject) {
        return canPerform(player, profession, source, subject) || isRaceLeader(player);
    }

    public boolean requireAction(Player player, ProfessionType profession, XPSource source, String subject) {
        if (canWork(player, profession, source, subject)) return true;
        if (!plugin.getProfessionManager().hasProfession(player.getUniqueId(), profession)) {
            plugin.getMessageUtil().message(player, "profession-required", Map.of("profession", plugin.getMessageUtil().professionName(profession)));
        } else {
            player.sendMessage(plugin.getMessageUtil().chat("&d🔒 &7Šis veiksmas užrakintas! &f" + plugin.getMessageUtil().professionName(profession)
                    + " &7reikia &f" + requiredLevel(profession, source, subject) + " lygio&7. Atrakinimai: &f/profesijos"));
        }
        return false;
    }

    public boolean roll(Player player, ProfessionType profession, String abilityType, XPSource source) {
        double chance = bestValue(player, profession, abilityType, source);
        return chance > 0.0D && ThreadLocalRandom.current().nextDouble(100.0D) < chance;
    }

    public double bestValue(Player player, ProfessionType profession, String abilityType, XPSource source) {
        double highest = 0.0D;
        for (AbilityDefinition ability : getUnlockedAbilities(player, profession)) {
            if (!ability.isEnabled() || !ability.appliesTo(source)) continue;
            if (ability.getType().equals(abilityType)) {
                highest = Math.max(highest, ability.getValue());
            }
            if (ability.getType().equals("MASTER") && abilityType.equals("BONUS_DROP_CHANCE")) {
                highest = Math.max(highest, ability.getBonusDropValue());
            }
            if (ability.getType().equals("MASTER") && abilityType.equals("XP_MULTIPLIER")) highest = Math.max(highest, ability.getValue());
        }
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile != null && profile.getSelectedProfessions().contains(profession) && prestigeApplies(profession, abilityType, source)) {
            highest += profile.data(profession).getPrestige() * 5.0D;
        }
        return highest;
    }

    private boolean prestigeApplies(ProfessionType profession, String abilityType, XPSource source) {
        if (!abilityType.equals("BONUS_DROP_CHANCE")) return false;
        return switch (profession) {
            case FARMER -> source == XPSource.HARVEST_CROP;
            case BLACKSMITH -> source == XPSource.MINE_ORE;
            case ALCHEMIST -> source == XPSource.BREW_POTION;
            case BAKER -> source == XPSource.CRAFT_ITEM;
            case MERCHANT -> source == XPSource.TRADE;
            default -> false;
        };
    }

    private AbilityDefinition loadAbility(ProfessionType profession, int level, ConfigurationSection section) {
        Set<XPSource> sources = EnumSet.noneOf(XPSource.class);
        for (String sourceName : section.getStringList("sources")) {
            try {
                sources.add(XPSource.valueOf(sourceName));
            } catch (IllegalArgumentException ignored) {
                plugin.getLogger().warning("Neteisingas ability XP šaltinis: " + sourceName);
            }
        }
        return new AbilityDefinition(
                section.getString("id", profession.key() + "_" + level),
                section.getString("name", "&fPatobulinimas"),
                profession,
                level,
                section.getString("type", "COSMETIC"),
                section.getDouble("value", 0.0D),
                section.getDouble("bonus-drop-value", 0.0D),
                section.getStringList("description"),
                section.getBoolean("enabled", true),
                sources,
                Set.copyOf(section.getStringList("subjects"))
        );
    }

    private List<AbilityDefinition> getUnlockedAbilities(ProfessionData data, ProfessionType profession) {
        return getAbilities(profession).stream()
                .filter(ability -> ability.isEnabled() && data.getLevel() >= ability.getUnlockLevel())
                .toList();
    }
}