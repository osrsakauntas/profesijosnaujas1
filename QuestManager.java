package com.server.professions.quest;

import com.server.professions.ProfessionPlugin;
import com.server.professions.event.QuestCompleteEvent;
import com.server.professions.event.QuestProgressEvent;
import com.server.professions.event.QuestStartEvent;
import com.server.professions.profession.PlayerProfessionProfile;
import com.server.professions.profession.ProfessionData;
import com.server.professions.profession.ProfessionType;
import com.server.professions.xp.XPSource;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.time.LocalDate;
import java.time.ZoneId;

public class QuestManager {
    private static final long QUEST_CANCEL_COOLDOWN_MILLIS = 10L * 60L * 1000L;
    private static final long WEEKLY_QUEST_COOLDOWN_MILLIS = 7L * 24L * 60L * 60L * 1000L;
    private final ProfessionPlugin plugin;
    private final Map<String, QuestDefinition> quests = new LinkedHashMap<>();
    public QuestManager(ProfessionPlugin plugin) { this.plugin = plugin; reload(); }

    public void reload() {
        quests.clear();
        loadSection("quests", false); loadSection("daily-quests", true); loadSection("daily-quests-v2", true); loadSection("weekly-quests", true);
        for (ProfessionType profession : ProfessionType.values()) {
            loadSection("profession-fishing-quests", false, profession);
        }
    }

    private void loadSection(String path, boolean daily) {
        loadSection(path, daily, null);
    }

    private void loadSection(String path, boolean daily, ProfessionType sharedProfession) {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection(path);
        if (section == null) return;
        for (String key : section.getKeys(false)) {
            String id = sharedProfession == null ? key : sharedProfession.key() + "-" + key;
            ConfigurationSection quest = section.getConfigurationSection(key);
            if (quest == null) continue;
            List<QuestStage> stages = new ArrayList<>();
            for (Map<?, ?> stage : quest.getMapList("stages")) {
                Object targetValue = stage.get("target");
                Object xpRewardValue = stage.get("xp-reward");
                Object descriptionValue = stage.get("target-description");
                long target = targetValue instanceof Number number ? number.longValue() : 1L;
                long xpReward = xpRewardValue instanceof Number number ? number.longValue() : 0L;
                stages.add(new QuestStage(target, balancedQuestXp(xpReward), MissionText.correct(descriptionValue == null ? "Įvykdyti misijos tikslą" : String.valueOf(descriptionValue))));
            }
            QuestType.from(quest.getString("type", "")).ifPresent(type -> {
                ProfessionType profession = sharedProfession == null
                        ? ProfessionType.from(quest.getString("profession")).orElse(null) : sharedProfession;
                if (profession == null && !quest.getString("profession", "").isBlank()) return;
                if (profession == null && !daily) return;

                List<String> materials = quest.getStringList("materials");
                List<String> commands = quest.getStringList("commands");
                String displayName = quest.getString("display.name", "&6&lUžduotis");
                if (daily) displayName = displayName.replace("Kasdienis", "Savaitinis").replace("kasdienis", "savaitinis").replace("KASDIENIS", "SAVAITINIS");
                displayName = displayName.replace("Savaitinis questas", "Savaitinė misija")
                        .replace("savaitinis questas", "savaitinė misija").replace("SAVAITINIS QUESTAS", "SAVAITINĖ MISIJA")
                        .replace("questas", "misija").replace("Questas", "Misija");
                displayName = MissionText.correct(displayName);
                if (profession == ProfessionType.ALCHEMIST) displayName = displayName.replace("Žynio misija", "Eliksyrininko misija");
                if (profession == ProfessionType.SHEPHERD) displayName = displayName.replace("Žemdirbio misija", "Piemens misija");
                String description = MissionText.correct(quest.getString("display.description", "&7Įvykdyk misijos tikslą ir gauk atlygį."));
                String icon = quest.getString("display.icon", "BOOK");
                String accent = quest.getString("display.accent", "&6");
                String prerequisite = quest.getString("requires", "");
                if (sharedProfession != null && !prerequisite.isEmpty()) prerequisite = sharedProfession.key() + "-" + prerequisite;

                if (stages.size() > 1) {
                    String previousQuestId = prerequisite;
                    for (int index = 0; index < stages.size(); index++) {
                        QuestStage stage = stages.get(index);
                        String stageId = index == 0 ? id : id + "-" + (index + 1);
                        String stageName = displayName + " &8" + (index + 1) + "/" + stages.size();
                        quests.put(stageId, new QuestDefinition(
                                stageId, profession, type, materials, stage.getTarget(), stage.getXpReward(), commands,
                                stageName, description, stage.getTargetDescription(), icon, accent, previousQuestId, List.of(stage), daily
                        ));
                        previousQuestId = stageId;
                    }
                    return;
                }

                QuestStage stage = stages.isEmpty() ? null : stages.get(0);
                quests.put(id, new QuestDefinition(
                        id, profession, type, materials, stage == null ? quest.getLong("target", 1) : stage.getTarget(),
                        stage == null ? balancedQuestXp(quest.getLong("xp-reward", 0)) : stage.getXpReward(), commands,
                        displayName, description, stage == null ? MissionText.correct(quest.getString("display.target", "Įvykdyti misijos tikslą")) : stage.getTargetDescription(),
                        icon, accent, prerequisite, stage == null ? List.of() : List.of(stage), daily
                ));
            });
        }
    }

    private long balancedQuestXp(long amount) {
        double multiplier = Math.max(0.0D, plugin.getConfig().getDouble("levels.quest-xp-multiplier", 2.0D));
        return amount <= 0L || multiplier == 0.0D ? 0L : Math.max(1L, Math.round(amount * multiplier));
    }

    public long rewardXp(Player player, QuestDefinition quest, QuestStage stage) {
        long base = stage.getXpReward();
        if (base <= 0L) return 0L;
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null || profile.getSelectedProfessions().isEmpty()) return 0L;
        ProfessionType profession = quest.getProfession() == null ? profile.getSelectedProfessions().iterator().next() : quest.getProfession();
        if (!profile.getSelectedProfessions().contains(profession)) return 0L;
        double multiplier = Math.max(0.0D, plugin.getConfig().getDouble("levels.quest-xp-multiplier", 2.0D));
        if (multiplier == 0.0D) return 0L;
        double difficulty = Math.max(0.5D, Math.min(2.0D, base / (200.0D * multiplier)));
        double share = Math.max(0.0D, plugin.getConfig().getDouble(quest.isDaily()
                ? "levels.weekly-quest-level-share" : "levels.daily-quest-level-share", quest.isDaily() ? 0.25D : 0.08D));
        double periodMultiplier = quest.isDaily()
                ? Math.max(0.0D, plugin.getConfig().getDouble("levels.weekly-quest-xp-multiplier", 2.5D)) : 1.0D;
        if (periodMultiplier == 0.0D) return 0L;
        long required = plugin.getXPManager().requiredXp(profile.data(profession).getLevel());
        return Math.max(Math.round(base * periodMultiplier), Math.round(required * share * difficulty));
    }

    public void record(Player player, ProfessionType profession, QuestType activity, String subject, long amount) {
        record(player, profession, activity, List.of(subject), amount);
    }

    public void record(Player player, ProfessionType profession, QuestType activity, Collection<String> subjects, long amount) {
        if (amount <= 0L || "CREATIVE".equals(player.getGameMode().name()) || "SPECTATOR".equals(player.getGameMode().name())) return;
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null) return;
        if (!profile.getSelectedProfessions().contains(profession)) return;
        if (subjects.stream().noneMatch(subject -> plugin.getAbilityManager().canPerform(player, profession, activitySource(activity), subject))) return;
        ProfessionData data = prepareQuests(profile, profession);
        for (QuestDefinition quest : quests.values()) {
            if (quest.isDaily() || quest.getProfession() != profession || subjects.stream().noneMatch(subject -> quest.matches(activity, subject)) || !data.getActiveQuests().contains(quest.getId())) continue;
            long previousProgress = data.getQuestProgress().getOrDefault(quest.getId(), 0L);
            long progress = data.getQuestProgress().merge(quest.getId(), amount, Long::sum);
            Bukkit.getPluginManager().callEvent(new QuestProgressEvent(player, quest, progress));
            for (QuestStage stage : quest.getStages()) {
                if (previousProgress < stage.getTarget() && progress >= stage.getTarget()) {
                    completeStage(player, data, quest, stage, stage == quest.getStages().get(quest.getStages().size() - 1));
                }
            }
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof com.server.professions.gui.ProfessionMenuHolder holder) {
                if (holder.type() == com.server.professions.gui.ProfessionMenuHolder.MenuType.QUESTS && holder.profession() == profession) {
                    plugin.getProfessionGui().openQuests(player, profession);
                } else if (holder.type() == com.server.professions.gui.ProfessionMenuHolder.MenuType.ACTIVE_QUESTS) {
                    plugin.getProfessionGui().openActiveQuests(player, holder.page());
                }
            }
        }
    }

    public void recordDaily(Player player, QuestType activity, String subject, long amount) {
        recordDaily(player, activity, List.of(subject), amount);
    }

    public void recordDaily(Player player, QuestType activity, Collection<String> subjects, long amount) {
        if (amount <= 0L || "CREATIVE".equals(player.getGameMode().name()) || "SPECTATOR".equals(player.getGameMode().name())) return;
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null || profile.getSelectedProfessions().isEmpty()) return;
        DailyQuestData data = prepareDailyQuests(profile);
        boolean changed = false;
        for (QuestDefinition quest : dailyQuests()) {
            if (quest.getProfession() != null && !profile.getSelectedProfessions().contains(quest.getProfession())) continue;
            if (quest.getProfession() != null && subjects.stream().noneMatch(subject -> plugin.getAbilityManager().canPerform(player, quest.getProfession(), activitySource(activity), subject))) continue;
            if (subjects.stream().noneMatch(subject -> quest.matches(activity, subject)) || !data.getActiveQuests().contains(quest.getId())) continue;
            long previousProgress = data.getQuestProgress().getOrDefault(quest.getId(), 0L);
            long progress = data.getQuestProgress().merge(quest.getId(), amount, Long::sum);
            Bukkit.getPluginManager().callEvent(new QuestProgressEvent(player, quest, progress));
            for (QuestStage stage : quest.getStages()) {
                if (previousProgress < stage.getTarget() && progress >= stage.getTarget()) {
                    completeDailyStage(player, data, quest, stage, stage == quest.getStages().get(quest.getStages().size() - 1));
                }
            }
            changed = true;
        }
        if (changed && player.getOpenInventory().getTopInventory().getHolder() instanceof com.server.professions.gui.ProfessionMenuHolder holder) {
            if (holder.type() == com.server.professions.gui.ProfessionMenuHolder.MenuType.DAILY_QUESTS) {
                plugin.getProfessionGui().openDailyQuests(player, holder.page());
            } else if (holder.type() == com.server.professions.gui.ProfessionMenuHolder.MenuType.ACTIVE_QUESTS) {
                plugin.getProfessionGui().openActiveQuests(player, holder.page());
            }
        }
    }

    public boolean start(Player player, ProfessionType profession, String questId) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        QuestDefinition quest = quests.get(questId);
        if (profile == null || quest == null || quest.isDaily() || quest.getProfession() != profession || !profile.getSelectedProfessions().contains(profession)) return false;

        ProfessionData data = prepareQuests(profile, profession);
        if (data.getActiveQuests().contains(questId) || data.getCompletedQuests().contains(questId)) return false;
        long cooldownUntil = data.getQuestCooldowns().getOrDefault(questId, 0L);
        if (cooldownUntil > System.currentTimeMillis()) return false;
        if (!isUnlocked(quest, data.getCompletedQuests())) return false;
        if (data.getActiveQuests().size() >= 3) {
            plugin.getMessageUtil().message(player, "quest-limit", Map.of("amount", "3"));
            return false;
        }

        data.getQuestCooldowns().remove(questId);
        data.getQuestProgress().remove(questId);
        data.getActiveQuests().add(questId);
        Bukkit.getPluginManager().callEvent(new QuestStartEvent(player, profession, quest));
        plugin.getMessageUtil().message(player, "quest-started", Map.of("quest", quest.getDisplayName()));
        return true;
    }

    public boolean cancel(Player player, ProfessionType profession, String questId) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        QuestDefinition quest = quests.get(questId);
        if (profile == null || quest == null || quest.isDaily() || quest.getProfession() != profession || !profile.getSelectedProfessions().contains(profession)) return false;

        ProfessionData data = prepareQuests(profile, profession);
        if (!data.getActiveQuests().remove(questId)) return false;

        data.getQuestProgress().remove(questId);
        data.getQuestCooldowns().put(questId, System.currentTimeMillis() + QUEST_CANCEL_COOLDOWN_MILLIS);
        plugin.getMessageUtil().message(player, "quest-cancelled", Map.of("quest", quest.getDisplayName()));
        return true;
    }

    public boolean startDaily(Player player, String questId) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        QuestDefinition quest = quests.get(questId);
        if (profile == null || quest == null || !quest.isDaily() || profile.getSelectedProfessions().isEmpty()) return false;
        if (quest.getProfession() != null && !profile.getSelectedProfessions().contains(quest.getProfession())) return false;

        DailyQuestData data = prepareDailyQuests(profile);
        if (data.getActiveQuests().contains(questId) || data.getCompletedQuests().contains(questId)) return false;
        long cooldownUntil = data.getQuestCooldowns().getOrDefault(questId, 0L);
        if (cooldownUntil > System.currentTimeMillis()) return false;
        if (!isUnlocked(quest, data.getCompletedQuests())) return false;
        if (data.getActiveQuests().size() >= 3) {
            plugin.getMessageUtil().message(player, "quest-limit", Map.of("amount", "3"));
            return false;
        }

        data.getQuestProgress().remove(questId);
        data.getQuestCooldowns().remove(questId);
        data.getActiveQuests().add(questId);
        Bukkit.getPluginManager().callEvent(new QuestStartEvent(player, profile.getSelectedProfessions().iterator().next(), quest));
        plugin.getMessageUtil().message(player, "quest-started", Map.of("quest", quest.getDisplayName()));
        return true;
    }

    public boolean cancelDaily(Player player, String questId) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        QuestDefinition quest = quests.get(questId);
        if (profile == null || quest == null || !quest.isDaily()) return false;

        DailyQuestData data = prepareDailyQuests(profile);
        if (!data.getActiveQuests().remove(questId)) return false;
        data.getQuestProgress().remove(questId);
        data.getQuestCooldowns().put(questId, System.currentTimeMillis() + QUEST_CANCEL_COOLDOWN_MILLIS);
        plugin.getMessageUtil().message(player, "quest-cancelled", Map.of("quest", quest.getDisplayName()));
        return true;
    }

    private void completeStage(Player player, ProfessionData data, QuestDefinition quest, QuestStage stage, boolean finalStage) {
        long reward = rewardXp(player, quest, stage);
        if (finalStage) {
            data.getActiveQuests().remove(quest.getId());
            data.getCompletedQuests().add(quest.getId());
            data.getQuestCooldowns().put(quest.getId(), nextMidnightMillis());
            Bukkit.getPluginManager().callEvent(new QuestCompleteEvent(player, quest));
        }
        plugin.getXPManager().addXP(player, quest.getProfession(), reward, XPSource.QUEST_REWARD);
        Map<String, String> placeholders = Map.of(
                "quest", quest.getDisplayName(),
                "player", player.getName(),
                "stage", String.valueOf(quest.getStages().indexOf(stage) + 1),
                "stages", String.valueOf(quest.getStages().size()),
                "xp", String.valueOf(reward)
        );
        plugin.getMessageUtil().message(player, "quest-stage-completed", placeholders);
        if (finalStage) {
            quest.getCommands().forEach(command -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), plugin.getMessageUtil().replace(command, placeholders)));
            plugin.getMessageUtil().message(player, "quest-completed", placeholders);
        }
    }

    private void completeDailyStage(Player player, DailyQuestData data, QuestDefinition quest, QuestStage stage, boolean finalStage) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null || profile.getSelectedProfessions().isEmpty()) return;
        ProfessionType profession = quest.getProfession() == null ? profile.getSelectedProfessions().iterator().next() : quest.getProfession();
        if (!profile.getSelectedProfessions().contains(profession)) return;
        long reward = rewardXp(player, quest, stage);
        if (finalStage) {
            data.getActiveQuests().remove(quest.getId());
            data.getCompletedQuests().add(quest.getId());
            data.getQuestCooldowns().put(quest.getId(), data.getQuestCooldowns().getOrDefault(
                    chainRoot(quest), System.currentTimeMillis() + WEEKLY_QUEST_COOLDOWN_MILLIS));
            Bukkit.getPluginManager().callEvent(new QuestCompleteEvent(player, quest));
        }
        plugin.getXPManager().addXP(player, profession, reward, XPSource.QUEST_REWARD);
        Map<String, String> placeholders = Map.of(
                "quest", quest.getDisplayName(),
                "player", player.getName(),
                "stage", String.valueOf(quest.getStages().indexOf(stage) + 1),
                "stages", String.valueOf(quest.getStages().size()),
                "xp", String.valueOf(reward)
        );
        plugin.getMessageUtil().message(player, "quest-stage-completed", placeholders);
        if (finalStage) {
            quest.getCommands().forEach(command -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), plugin.getMessageUtil().replace(command, placeholders)));
            plugin.getMessageUtil().message(player, "quest-completed", placeholders);
        }
    }

    public Collection<QuestDefinition> quests(ProfessionType type) {
        List<QuestDefinition> result = new ArrayList<>();
        quests.values().stream().filter(quest -> !quest.isDaily() && quest.getProfession() == type).forEach(result::add);
        return result;
    }

    private XPSource activitySource(QuestType type) {
        if (type == QuestType.CONVERT_ITEM) return XPSource.CRAFT_ITEM;
        if (type == QuestType.EARN_MONEY) return XPSource.SELL_ITEM;
        return XPSource.valueOf(type.name());
    }

    public Collection<QuestDefinition> dailyQuests() {
        return quests.values().stream().filter(QuestDefinition::isDaily).toList();
    }

    public Collection<QuestDefinition> dailyQuests(ProfessionType profession) {
        return dailyQuests().stream().filter(quest -> quest.getProfession() == profession).toList();
    }

    public QuestDefinition get(String id) {
        return quests.get(id);
    }

    private long nextMidnightMillis() {
        ZoneId zone = ZoneId.systemDefault();
        return LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
    }

    public ProfessionData prepareQuests(PlayerProfessionProfile profile, ProfessionType profession) {
        ProfessionData data = profile.data(profession);
        prepareQuestChains(quests(profession), data.getCompletedQuests(), data.getActiveQuests(),
                data.getQuestProgress(), data.getQuestCooldowns(), nextMidnightMillis());
        return data;
    }

    public DailyQuestData prepareDailyQuests(PlayerProfessionProfile profile) {
        DailyQuestData data = profile.getDailyQuests();
        Set<String> available = new HashSet<>();
        for (QuestDefinition quest : dailyQuests()) available.add(quest.getId());
        data.getActiveQuests().retainAll(available);
        data.getCompletedQuests().retainAll(available);
        data.getQuestProgress().keySet().retainAll(available);
        data.getQuestCooldowns().keySet().retainAll(available);
        prepareQuestChains(dailyQuests(), data.getCompletedQuests(), data.getActiveQuests(),
                data.getQuestProgress(), data.getQuestCooldowns(), System.currentTimeMillis() + WEEKLY_QUEST_COOLDOWN_MILLIS);
        return data;
    }

    public boolean isUnlocked(QuestDefinition quest, Set<String> completed) {
        Set<String> visited = new HashSet<>();
        while (!quest.getPrerequisite().isEmpty()) {
            String prerequisite = quest.getPrerequisite();
            if (!visited.add(prerequisite) || !completed.contains(prerequisite)) return false;
            quest = quests.get(prerequisite);
            if (quest == null) return true;
        }
        return true;
    }

    private String chainRoot(QuestDefinition quest) {
        Set<String> visited = new HashSet<>();
        while (visited.add(quest.getId())) {
            QuestDefinition previous = quests.get(quest.getPrerequisite());
            if (previous == null || previous.isDaily() != quest.isDaily() || previous.getProfession() != quest.getProfession()) break;
            quest = previous;
        }
        return quest.getId();
    }

    private void prepareQuestChains(Collection<QuestDefinition> definitions, Set<String> completed, Set<String> active,
                                    Map<String, Long> progress, Map<String, Long> cooldowns, long fallbackReset) {
        Map<String, List<QuestDefinition>> chains = new LinkedHashMap<>();
        for (QuestDefinition quest : definitions) {
            chains.computeIfAbsent(chainRoot(quest), id -> new ArrayList<>()).add(quest);
        }
        long now = System.currentTimeMillis();
        for (List<QuestDefinition> chain : chains.values()) {
            long resetAt = Long.MAX_VALUE;
            boolean restarted = false;
            for (QuestDefinition quest : chain) {
                if (!completed.contains(quest.getId())) continue;
                Long cooldown = cooldowns.get(quest.getId());
                if (cooldown != null) resetAt = Math.min(resetAt, cooldown);
                if (active.contains(quest.getId())) restarted = true;
            }
            if (resetAt <= now || restarted) {
                for (QuestDefinition quest : chain) {
                    completed.remove(quest.getId());
                    active.remove(quest.getId());
                    progress.remove(quest.getId());
                    cooldowns.remove(quest.getId());
                }
                continue;
            }
            if (resetAt == Long.MAX_VALUE) resetAt = fallbackReset;
            for (QuestDefinition quest : chain) {
                String id = quest.getId();
                if (!isUnlocked(quest, completed)) {
                    completed.remove(id);
                    active.remove(id);
                    progress.remove(id);
                    cooldowns.remove(id);
                } else if (completed.contains(id)) {
                    cooldowns.put(id, resetAt);
                }
            }
        }
    }
}