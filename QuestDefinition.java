package com.server.professions.quest;

import com.server.professions.profession.ProfessionType;
import lombok.Getter;

import java.util.List;

@Getter
public class QuestDefinition {
    private final String id;
    private final ProfessionType profession;
    private final QuestType type;
    private final List<String> materials;
    private final long target;
    private final long xpReward;
    private final List<String> commands;
    private final String displayName;
    private final String description;
    private final String targetDescription;
    private final String icon;
    private final String accent;
    private final String prerequisite;
    private final List<QuestStage> stages;
    private final boolean daily;

    public QuestDefinition(String id, ProfessionType profession, QuestType type, List<String> materials, long target, long xpReward, List<String> commands, String displayName, String description, String targetDescription, String icon, String accent, String prerequisite, List<QuestStage> stages, boolean daily) {
        this.id = id; this.profession = profession; this.type = type; this.materials = materials; this.target = target; this.xpReward = xpReward; this.commands = commands;
        this.displayName = displayName; this.description = description; this.targetDescription = targetDescription; this.icon = icon; this.accent = accent;
        this.prerequisite = prerequisite; this.stages = stages.isEmpty() ? List.of(new QuestStage(target, xpReward, targetDescription)) : stages; this.daily = daily;
    }

    public boolean matches(QuestType activity, String subject) { return type == activity && (materials.isEmpty() || materials.contains(subject)); }
    public QuestStage currentStage(long progress) { return stages.get(currentStageIndex(progress)); }
    public int currentStageIndex(long progress) {
        for (int index = 0; index < stages.size(); index++) {
            if (progress < stages.get(index).getTarget()) return index;
        }
        return stages.size() - 1;
    }
    public long stageProgress(long progress) {
        return Math.min(Math.max(0, progress), currentStage(progress).getTarget());
    }
    public boolean isProgressive() { return stages.size() > 1; }
}