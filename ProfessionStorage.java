package com.server.professions.storage;

import com.server.professions.profession.PlayerProfessionProfile;
import org.bukkit.Location;

import java.util.UUID;

public interface ProfessionStorage {
    void initialize();
    PlayerProfessionProfile load(UUID uniqueId);
    void save(PlayerProfessionProfile profile);
    void recordPlacedBlacksmithOre(Location location);
    boolean consumePlacedBlacksmithOre(Location location);
    void close();
}