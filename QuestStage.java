package com.server.professions.quest;

import lombok.Getter;

@Getter
public class QuestStage {
    private final long target;
    private final long xpReward;
    private final String targetDescription;

    public QuestStage(long target, long xpReward, String targetDescription) {
        this.target = target;
        this.xpReward = xpReward;
        this.targetDescription = targetDescription;
    }
}