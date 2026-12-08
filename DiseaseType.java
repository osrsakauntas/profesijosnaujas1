package com.server.professions.disease;

import lombok.Getter;

@Getter
public enum DiseaseType {
    COLD("Peršalimas", "per ilgai būnant šaltame biome be pastogės", "šaltkrėtį ir čiaudulį", "Šildantis uogų nuoviras", 2, "SLOWNESS", 0),
    MIGRAINE("Migrena", "per ilgai keliaujant pėsčiomis be poilsio", "nuovargį ir galvos skausmą", "Raminanti kakavos trauktinė", 1, "WEAKNESS", 0),
    FOOD_POISONING("Apsinuodijimas", "suvalgius supuvusios mėsos ar kito nuodingo maisto", "pykinimą ir pilvo raižymą", "Anglies antitoksinas", 1, "NAUSEA", 0),
    SUNSTROKE("Saulės smūgis", "per ilgai būnant karštame biome tiesioginėje saulėje", "svaigimą ir galvos kaitimą", "Vėsinantis melionų gėrimas", 2, "SLOWNESS", 0);

    private final String displayName;
    private final String infectionCause;
    private final String symptoms;
    private final String medicineName;
    private final int requiredDoses;
    private final String effectType;
    private final int effectAmplifier;

    DiseaseType(String displayName, String infectionCause, String symptoms, String medicineName, int requiredDoses, String effectType, int effectAmplifier) {
        this.displayName = displayName;
        this.infectionCause = infectionCause;
        this.symptoms = symptoms;
        this.medicineName = medicineName;
        this.requiredDoses = requiredDoses;
        this.effectType = effectType;
        this.effectAmplifier = effectAmplifier;
    }
}