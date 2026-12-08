package com.server.professions.disease;

import lombok.Getter;
import lombok.Setter;

import java.util.EnumMap;
import java.util.Map;

@Getter
@Setter
public class DiseaseData {
    private Map<DiseaseType, Long> activeDiseases = new EnumMap<>(DiseaseType.class);
    private Map<DiseaseType, Integer> medicineDoses = new EnumMap<>(DiseaseType.class);
    private Map<DiseaseType, Double> exposureSeconds = new EnumMap<>(DiseaseType.class);
    private double travelledBlocks;
    private double restSeconds;

    public boolean hasDisease(DiseaseType disease) {
        return activeDiseases.containsKey(disease);
    }

    public boolean infect(DiseaseType disease) {
        if (hasDisease(disease)) {
            return false;
        }
        activeDiseases.put(disease, System.currentTimeMillis());
        medicineDoses.remove(disease);
        return true;
    }

    public int applyDose(DiseaseType disease) {
        int doses = medicineDoses.getOrDefault(disease, 0) + 1;
        medicineDoses.put(disease, doses);
        return doses;
    }

    public int doses(DiseaseType disease) {
        return medicineDoses.getOrDefault(disease, 0);
    }

    public void cure(DiseaseType disease) {
        activeDiseases.remove(disease);
        medicineDoses.remove(disease);
    }
}