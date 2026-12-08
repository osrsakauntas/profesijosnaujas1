package com.server.professions.suffix;

import com.server.professions.ProfessionPlugin;
import com.server.professions.profession.PlayerProfessionProfile;
import com.server.professions.profession.ProfessionType;
import lombok.RequiredArgsConstructor;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.node.NodeType;
import net.luckperms.api.node.types.SuffixNode;

import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

@RequiredArgsConstructor
public class ProfessionSuffixManager {
    private final ProfessionPlugin plugin;
    private final LuckPerms luckPerms = LuckPermsProvider.get();
    private final Map<UUID, CompletableFuture<Void>> pendingUpdates = new ConcurrentHashMap<>();

    public void update(UUID uniqueId) {
        boolean enabled = plugin.getConfig().getBoolean("luckperms.suffix.enabled", true);
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(uniqueId);
        int priority = plugin.getConfig().getInt("luckperms.suffix.priority", 100);
        String suffix = enabled && profile != null
                ? profile.getSelectedProfessions().stream()
                .min(Comparator.comparingInt(Enum::ordinal))
                .map(type -> format(type, profile))
                .orElse(null)
                : null;

        pendingUpdates.compute(uniqueId, (id, previous) -> {
            CompletableFuture<Void> before = previous == null
                    ? CompletableFuture.completedFuture(null)
                    : previous.exceptionally(throwable -> null);
            CompletableFuture<Void> update = before.thenCompose(ignored -> luckPerms.getUserManager()
                    .modifyUser(id, user -> {
                        user.data().clear(NodeType.SUFFIX.predicate(node -> true));
                        if (suffix == null) {
                            return;
                        }
                        user.data().add(SuffixNode.builder(suffix, priority).build());
                    })
                    .thenApply(user -> null));
            update.whenComplete((ignored, throwable) -> pendingUpdates.remove(id, update));
            return update;
        });
    }

    private String format(ProfessionType type, PlayerProfessionProfile profile) {
        return plugin.getMessageUtil().format(plugin.getConfig().getString("luckperms.suffix.format", " &8[&a%profession% &7%level% lygis&8]"), Map.of(
                "profession", plugin.getMessageUtil().professionName(type, profile.data(type).getLevel()),
                "level", String.valueOf(profile.data(type).getLevel()),
                "prestige", profile.data(type).getPrestige() > 0 ? " &6P" + profile.data(type).getPrestige() : ""
        ));
    }
}