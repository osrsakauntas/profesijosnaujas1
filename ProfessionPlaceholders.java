package com.server.professions.placeholder;

import com.server.professions.ProfessionPlugin;
import com.server.professions.profession.PlayerProfessionProfile;
import com.server.professions.profession.ProfessionData;
import com.server.professions.profession.ProfessionType;
import lombok.RequiredArgsConstructor;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

@RequiredArgsConstructor
public class ProfessionPlaceholders extends PlaceholderExpansion {
    private final ProfessionPlugin plugin;
    @Override public @NotNull String getIdentifier() { return "professions"; }
    @Override public @NotNull String getAuthor() { return "Kodari"; }
    @Override public @NotNull String getVersion() { return plugin.getDescription().getVersion(); }
    @Override public String onRequest(OfflinePlayer player, @NotNull String params) {
        if (player == null) return ""; PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId()); if (profile == null) return "0";
        if (params.equals("total_level")) return String.valueOf(profile.getProfessions().values().stream().mapToInt(ProfessionData::getLevel).sum());
        if (params.equals("active_professions")) return String.valueOf(profile.getSelectedProfessions().size());
        for (ProfessionType type : ProfessionType.values()) if (params.startsWith(type.key() + "_")) { ProfessionData data = profile.data(type); String field = params.substring(type.key().length() + 1); if (field.equals("level")) return String.valueOf(data.getLevel()); if (field.equals("prestige")) return String.valueOf(data.getPrestige()); if (field.equals("xp")) return String.valueOf(data.getXp()); if (field.equals("progress")) { long required = plugin.getXPManager().requiredXp(data.getLevel()); return required == 0 ? "100" : String.valueOf((int) (data.getXp() * 100D / required)); } }
        return null;
    }
}