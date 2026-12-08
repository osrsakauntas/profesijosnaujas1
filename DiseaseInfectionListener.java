package com.server.professions.listener;

import com.cryptomorin.xseries.XMaterial;
import com.server.professions.ProfessionPlugin;
import com.server.professions.disease.DiseaseType;
import lombok.RequiredArgsConstructor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerBedEnterEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.util.List;

@RequiredArgsConstructor
public class DiseaseInfectionListener implements Listener {
    private final ProfessionPlugin plugin;

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void consume(PlayerItemConsumeEvent event) {
        Player player = event.getPlayer();
        if (!plugin.getDiseaseManager().canBecomeIll(player)
                || plugin.getMedicineManager().medicineType(event.getItem()).isPresent()) return;
        String food = XMaterial.matchXMaterial(event.getItem().getType()).name();
        List<String> spoiled = plugin.getConfig().getStringList("diseases.spoiled-food");
        if (!spoiled.contains(food) && !plugin.getFoodQualityManager().isUnsafe(event.getItem())) return;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (event.isCancelled() || !player.isOnline() || !plugin.getDiseaseManager().canBecomeIll(player)) return;
            plugin.getDiseaseManager().infect(player, DiseaseType.FOOD_POISONING);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void move(PlayerMoveEvent event) {
        if (event instanceof PlayerTeleportEvent || event.getTo() == null) return;
        plugin.getDiseaseManager().recordMovement(event.getPlayer(), event.getFrom(), event.getTo());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void teleport(PlayerTeleportEvent event) {
        plugin.getDiseaseManager().forgetMovement(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        plugin.getDiseaseManager().forgetMovement(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void sleep(PlayerBedEnterEvent event) {
        if (event.getBedEnterResult() != PlayerBedEnterEvent.BedEnterResult.OK) return;
        Player player = event.getPlayer();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && player.isSleeping()) plugin.getDiseaseManager().rest(player);
        }, 80L);
    }

    @EventHandler
    public void respawn(PlayerRespawnEvent event) {
        plugin.getDiseaseManager().resetAfterRespawn(event.getPlayer());
    }
}