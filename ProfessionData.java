package com.server.professions.profession;

import lombok.Getter;
import lombok.Setter;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@Getter
@Setter
public class ProfessionData {
    private int level = 1;
    private int prestige;
    private long xp;
    private long totalXp;
    private Set<String> completedQuests = new HashSet<>();
    private Set<String> activeQuests = new HashSet<>();
    private Set<String> unlockedPerks = new HashSet<>();
    private Map<String, Long> questProgress = new HashMap<>();
    private Map<String, Long> questCooldowns = new HashMap<>();
    private Map<String, Long> statistics = new HashMap<>();
}