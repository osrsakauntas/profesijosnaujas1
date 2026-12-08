package com.server.professions.profession;

import com.server.professions.quest.DailyQuestData;
import com.server.professions.disease.DiseaseData;
import lombok.Getter;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Getter
public class PlayerProfessionProfile {
    private final UUID uniqueId;
    private final EnumMap<ProfessionType, ProfessionData> professions = new EnumMap<>(ProfessionType.class);
    private final Set<ProfessionType> selectedProfessions = new HashSet<>();
    private final Set<String> discoveredFish = new HashSet<>();
    private final DailyQuestData dailyQuests = new DailyQuestData();
    private final DiseaseData diseases = new DiseaseData();

    public PlayerProfessionProfile(UUID uniqueId) {
        this.uniqueId = uniqueId;
        for (ProfessionType type : ProfessionType.values()) {
            professions.put(type, new ProfessionData());
        }
    }

    public ProfessionData data(ProfessionType type) {
        return professions.get(type);
    }
}