package com.server.professions.quest;

import lombok.Getter;
import lombok.Setter;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@Getter
@Setter
public class DailyQuestData {
    private long resetDay = -1L;
    private Set<String> completedQuests = new HashSet<>();
    private Set<String> activeQuests = new HashSet<>();
    private Map<String, Long> questProgress = new HashMap<>();
    private Map<String, Long> questCooldowns = new HashMap<>();
}