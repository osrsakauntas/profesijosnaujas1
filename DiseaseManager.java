package com.server.professions.disease;

import com.cryptomorin.xseries.XPotion;
import com.server.professions.ProfessionPlugin;
import com.server.professions.profession.PlayerProfessionProfile;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class DiseaseManager {
    private final ProfessionPlugin plugin;
    private final Map<UUID, Double> movement = new HashMap<>();
    private final Map<UUID, BukkitTask> warningTasks = new HashMap<>();
    private BukkitTask exposureTask;
    private long intervalSeconds;

    public DiseaseManager(ProfessionPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        intervalSeconds = Math.max(1, Math.min(30, plugin.getConfig().getLong("diseases.check-interval-seconds", 5)));
        exposureTask = Bukkit.getScheduler().runTaskTimer(plugin, this::checkExposures,
                intervalSeconds * 20L, intervalSeconds * 20L);
    }

    public void stop() {
        if (exposureTask != null) {
            exposureTask.cancel();
            exposureTask = null;
        }
        warningTasks.values().forEach(BukkitTask::cancel);
        warningTasks.clear();
        movement.clear();
    }

    public boolean canBecomeIll(Player player) {
        return !player.isDead() && player.getGameMode() != GameMode.CREATIVE
                && player.getGameMode() != GameMode.SPECTATOR
                && plugin.getProfessionManager().getProfile(player.getUniqueId()) != null;
    }

    public boolean infect(Player player, DiseaseType disease) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null || !profile.getDiseases().infect(disease)) return false;
        hideExposureWarning(player.getUniqueId());
        plugin.getMessageUtil().message(player, "disease-infected", Map.of(
                "disease", disease.getDisplayName(), "cause", disease.getInfectionCause()));
        plugin.getMessageUtil().message(player, "disease-medicine-help", Map.of("medicine", disease.getMedicineName()));
        applyDiseaseEffects(player);
        return true;
    }

    public boolean clearDiseases(Player player) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null) return false;
        DiseaseData data = profile.getDiseases();
        var oldDiseases = java.util.List.copyOf(data.getActiveDiseases().keySet());
        data.getActiveDiseases().clear();
        data.getMedicineDoses().clear();
        data.getExposureSeconds().clear();
        resetTravel(data);
        movement.remove(player.getUniqueId());
        hideExposureWarning(player.getUniqueId());
        oldDiseases.forEach(disease -> reduceDiseaseEffect(player, disease));
        return true;
    }

    public void cure(Player player, DiseaseType disease) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null) return;
        DiseaseData data = profile.getDiseases();
        data.cure(disease);
        data.getExposureSeconds().remove(disease);
        if (disease == DiseaseType.MIGRAINE) resetTravel(data);
        reduceDiseaseEffect(player, disease);
    }

    public void reduceDiseaseEffect(Player player, DiseaseType disease) {
        XPotion.matchXPotion(disease.getEffectType())
                .map(effect -> effect.buildPotionEffect(60, disease.getEffectAmplifier()))
                .ifPresent(effect -> {
                    player.removePotionEffect(effect.getType());
                    player.addPotionEffect(effect);
                });
        applyDiseaseEffects(player);
    }

    public void recordMovement(Player player, Location from, Location to) {
        if (!canBecomeIll(player) || player.isInsideVehicle() || player.isFlying() || player.isGliding()
                || !from.getWorld().equals(to.getWorld())) return;
        double distance = from.distance(to);
        if (distance > 0 && distance <= 10) {
            movement.merge(player.getUniqueId(), distance, Double::sum);
        }
    }

    public void forgetMovement(UUID uniqueId) {
        movement.remove(uniqueId);
        hideExposureWarning(uniqueId);
    }

    public void rest(Player player) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null) return;
        resetTravel(profile.getDiseases());
        movement.remove(player.getUniqueId());
    }

    public void resetAfterRespawn(Player player) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null) return;
        profile.getDiseases().getExposureSeconds().clear();
        resetTravel(profile.getDiseases());
        movement.remove(player.getUniqueId());
        hideExposureWarning(player.getUniqueId());
    }

    private void checkExposures() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            double distance = movement.getOrDefault(player.getUniqueId(), 0.0);
            movement.remove(player.getUniqueId());
            if (!canBecomeIll(player)) continue;
            DiseaseData data = plugin.getProfessionManager().getProfile(player.getUniqueId()).getDiseases();
            double temperature = player.getLocation().getBlock().getTemperature();
            boolean outdoors = player.getLocation().getBlock().getLightFromSky() >= 14
                    && player.getWorld().getHighestBlockYAt(player.getLocation()) <= player.getLocation().getBlockY();
            boolean cold = outdoors && temperature <= plugin.getConfig().getDouble("diseases.cold-temperature", 0.25);
            long time = player.getWorld().getTime();
            boolean hotSun = outdoors && player.getWorld().getEnvironment() == World.Environment.NORMAL
                    && time >= 0 && time < 12300 && !player.getWorld().hasStorm()
                    && temperature >= plugin.getConfig().getDouble("diseases.hot-temperature", 1.5);

            environmentalExposure(player, data, DiseaseType.COLD, cold,
                    minutes("cold-exposure-minutes", 15), "Susirask pastogę arba šiltesnį biomą.");
            environmentalExposure(player, data, DiseaseType.SUNSTROKE, hotSun,
                    minutes("sun-exposure-minutes", 12), "Pasitrauk į pavėsį arba pastogę.");

            if (player.isSleeping() && player.getSleepTicks() >= 80) {
                resetTravel(data);
            } else if (distance >= 0.5 && !player.isInsideVehicle() && !player.isFlying() && !player.isGliding()) {
                data.setRestSeconds(0);
                data.setTravelledBlocks(data.getTravelledBlocks() + Math.min(distance, intervalSeconds * 12.0));
                accumulate(player, data, DiseaseType.MIGRAINE, intervalSeconds,
                        minutes("travel.minutes-without-rest", 30), "Sustok pailsėti arba pamiegok.",
                        data.getTravelledBlocks() >= Math.max(100, plugin.getConfig().getDouble("diseases.travel.required-blocks", 4000)));
            } else {
                data.setRestSeconds(data.getRestSeconds() + intervalSeconds);
                if (data.getRestSeconds() >= Math.max(10, plugin.getConfig().getDouble("diseases.travel.rest-seconds", 120))) {
                    resetTravel(data);
                }
            }
            applyDiseaseEffects(player);
        }
    }

    private void environmentalExposure(Player player, DiseaseData data, DiseaseType disease,
                                       boolean exposed, double threshold, String prevention) {
        if (exposed) {
            accumulate(player, data, disease, intervalSeconds, threshold, prevention, true);
        } else {
            double previous = data.getExposureSeconds().getOrDefault(disease, 0.0);
            data.getExposureSeconds().put(disease, Math.max(0, previous - intervalSeconds * 2.0));
        }
    }

    private void accumulate(Player player, DiseaseData data, DiseaseType disease, double amount,
                            double threshold, String prevention, boolean additionalCondition) {
        if (data.hasDisease(disease)) return;
        double previous = data.getExposureSeconds().getOrDefault(disease, 0.0);
        double current = Math.min(threshold, previous + amount);
        data.getExposureSeconds().put(disease, current);
        if (current >= threshold && additionalCondition) {
            infect(player, disease);
        } else if (previous < threshold * 0.75 && current >= threshold * 0.75) {
            showExposureWarning(player, disease, prevention);
        }
    }

    private void showExposureWarning(Player player, DiseaseType disease, String prevention) {
        UUID uniqueId = player.getUniqueId();
        hideExposureWarning(uniqueId);
        Map<String, String> placeholders = Map.of(
                "disease", disease.getDisplayName(), "symptoms", disease.getSymptoms(), "prevention", prevention);
        warningTasks.put(uniqueId, new BukkitRunnable() {
            private int remainingDisplays = 30;

            @Override
            public void run() {
                if (!player.isOnline() || remainingDisplays-- <= 0) {
                    hideExposureWarning(uniqueId);
                    return;
                }
                plugin.getMessageUtil().actionBar(player, "disease-exposure-warning", placeholders);
            }
        }.runTaskTimer(plugin, 0L, 20L));
    }

    private void hideExposureWarning(UUID uniqueId) {
        BukkitTask task = warningTasks.remove(uniqueId);
        if (task != null) task.cancel();
    }

    private double minutes(String path, double defaultValue) {
        return Math.max(1, plugin.getConfig().getDouble("diseases." + path, defaultValue)) * 60;
    }

    private void resetTravel(DiseaseData data) {
        data.getExposureSeconds().remove(DiseaseType.MIGRAINE);
        data.setTravelledBlocks(0);
        data.setRestSeconds(0);
    }

    private void applyDiseaseEffects(Player player) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null) return;
        int durationTicks = Math.max((int) intervalSeconds + 5,
                plugin.getConfig().getInt("diseases.effect-duration-seconds", 75)) * 20;
        for (DiseaseType disease : profile.getDiseases().getActiveDiseases().keySet()) {
            XPotion.matchXPotion(disease.getEffectType())
                    .map(effect -> effect.buildPotionEffect(durationTicks, disease.getEffectAmplifier()))
                    .ifPresent(player::addPotionEffect);
        }
    }
}