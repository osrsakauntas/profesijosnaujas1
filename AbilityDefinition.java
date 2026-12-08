package com.server.professions.ability;

import com.server.professions.profession.ProfessionType;
import com.server.professions.xp.XPSource;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.List;
import java.util.Set;

@Getter
@RequiredArgsConstructor
public class AbilityDefinition {
    private final String id;
    private final String name;
    private final ProfessionType profession;
    private final int unlockLevel;
    private final String type;
    private final double value;
    private final double bonusDropValue;
    private final List<String> description;
    private final boolean enabled;
    private final Set<XPSource> sources;
    private final Set<String> subjects;

    public boolean appliesTo(XPSource source) {
        return sources.isEmpty() || sources.contains(source);
    }
}