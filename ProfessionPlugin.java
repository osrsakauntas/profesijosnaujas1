package com.server.professions;

import com.server.professions.command.ProfAdminCommand;
import com.server.professions.command.DiseaseCommand;
import com.server.professions.command.RemoveDiseaseCommand;
import com.server.professions.command.SetDiseaseCommand;
import com.server.professions.command.MedicineCommand;
import com.server.professions.command.ProfessionCommand;
import com.server.professions.command.QuestCommand;
import com.server.professions.ability.AbilityManager;
import com.server.professions.enchanter.LecternMinigameManager;
import com.server.professions.disease.DiseaseManager;
import com.server.professions.disease.MedicineManager;
import com.server.professions.food.FoodQualityManager;
import com.server.professions.gui.ProfessionGui;
import com.server.professions.listener.DiseaseInfectionListener;
import com.server.professions.listener.ProfessionActivityListener;
import com.server.professions.placeholder.ProfessionPlaceholders;
import com.server.professions.profession.ProfessionManager;
import com.server.professions.quest.QuestManager;
import com.server.professions.race.RaceLeaderManager;
import com.server.professions.suffix.ProfessionSuffixManager;
import com.server.professions.util.ConfigManager;
import com.server.professions.util.MessageUtil;
import com.server.professions.villager.VillagerAdmin;
import com.server.professions.villager.VillagerLevelManager;
import com.server.professions.xp.AntiFarmManager;
import com.server.professions.xp.XPManager;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

@Getter
public final class ProfessionPlugin extends JavaPlugin {
    private ConfigManager configManager;
    private MessageUtil messageUtil;
    private ProfessionManager professionManager;
    private AntiFarmManager antiFarmManager;
    private QuestManager questManager;
    private XPManager xpManager;
    private AbilityManager abilityManager;
    private LecternMinigameManager lecternMinigameManager;
    private DiseaseManager diseaseManager;
    private MedicineManager medicineManager;
    private FoodQualityManager foodQualityManager;
    private ProfessionGui professionGui;
    private ProfessionSuffixManager professionSuffixManager;
    private RaceLeaderManager raceLeaderManager;
    private VillagerLevelManager villagerLevelManager;
    private BukkitTask profileSaveTask;
    private boolean debug;

    public XPManager getXPManager() {
        return xpManager;
    }

    public void setDebug(boolean debug) {
        this.debug = debug;
    }

    @Override
    public void onEnable() {
        this.configManager = new ConfigManager(this);
        this.configManager.load();
        this.messageUtil = new MessageUtil(this);
        this.villagerLevelManager = new VillagerLevelManager(this);
        this.professionManager = new ProfessionManager(this);
        this.antiFarmManager = new AntiFarmManager(this);
        this.questManager = new QuestManager(this);
        this.xpManager = new XPManager(this);
        this.abilityManager = new AbilityManager(this);
        this.abilityManager.reload();
        this.lecternMinigameManager = new LecternMinigameManager(this);
        this.diseaseManager = new DiseaseManager(this);
        this.medicineManager = new MedicineManager(this);
        this.medicineManager.registerRecipes();
        this.foodQualityManager = new FoodQualityManager(this);
        this.professionGui = new ProfessionGui(this);
        if (Bukkit.getPluginManager().getPlugin("LuckPerms") != null) {
            this.professionSuffixManager = new ProfessionSuffixManager(this);
            this.raceLeaderManager = new RaceLeaderManager(this);
            this.raceLeaderManager.start();
        }

        ProfessionCommand professionCommand = new ProfessionCommand(this);
        getCommand("profesijos").setExecutor(professionCommand);
        getCommand("profesijos").setTabCompleter(professionCommand);
        QuestCommand questCommand = new QuestCommand(this);
        getCommand("misijos").setExecutor(questCommand);
        getCommand("misijos").setTabCompleter(questCommand);
        ProfAdminCommand adminCommand = new ProfAdminCommand(this);
        getCommand("profadmin").setExecutor(adminCommand);
        getCommand("profadmin").setTabCompleter(adminCommand);
        VillagerAdmin villagerAdmin = new VillagerAdmin(this);
        getCommand("villageradmin").setExecutor(villagerAdmin);
        getCommand("villageradmin").setTabCompleter(villagerAdmin);
        Bukkit.getPluginManager().registerEvents(villagerAdmin, this);
        DiseaseCommand diseaseCommand = new DiseaseCommand(this);
        getCommand("liga").setExecutor(diseaseCommand);
        getCommand("liga").setTabCompleter(diseaseCommand);
        getCommand("vaistai").setExecutor(new MedicineCommand(this));
        SetDiseaseCommand setDiseaseCommand = new SetDiseaseCommand(this);
        getCommand("uzdetiliga").setExecutor(setDiseaseCommand);
        getCommand("uzdetiliga").setTabCompleter(setDiseaseCommand);
        getCommand("nuimtiliga").setExecutor(new RemoveDiseaseCommand(this));

        Bukkit.getPluginManager().registerEvents(new ProfessionActivityListener(this), this);
        Bukkit.getPluginManager().registerEvents(villagerLevelManager, this);
        Bukkit.getPluginManager().registerEvents(new DiseaseInfectionListener(this), this);
        Bukkit.getPluginManager().registerEvents(abilityManager, this);
        Bukkit.getPluginManager().registerEvents(lecternMinigameManager, this);
        Bukkit.getPluginManager().registerEvents(professionGui, this);
        Bukkit.getPluginManager().registerEvents(medicineManager, this);
        Bukkit.getPluginManager().registerEvents(foodQualityManager, this);
        foodQualityManager.start();
        for (org.bukkit.entity.Player player : Bukkit.getOnlinePlayers()) {
            professionManager.loadPlayer(player);
        }
        long saveIntervalTicks = Math.max(1L, getConfig().getInt("save-interval-seconds", 300)) * 20L;
        profileSaveTask = Bukkit.getScheduler().runTaskTimer(this, professionManager::saveAll, saveIntervalTicks, saveIntervalTicks);
        diseaseManager.start();

        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new ProfessionPlaceholders(this).register();
        }
    }

    @Override
    public void onDisable() {
        if (raceLeaderManager != null) {
            raceLeaderManager.close();
        }
        if (villagerLevelManager != null) {
            villagerLevelManager.flush();
        }
        if (profileSaveTask != null) {
            profileSaveTask.cancel();
        }
        if (diseaseManager != null) {
            diseaseManager.stop();
        }
        if (foodQualityManager != null) {
            foodQualityManager.stop();
        }
        if (professionManager != null) {
            professionManager.saveAll();
        }
    }

    public void reloadPluginConfiguration() {
        configManager.load();
        messageUtil.reload();
        antiFarmManager.reload();
        questManager.reload();
        abilityManager.reload();
        villagerLevelManager.reload();
        medicineManager.registerRecipes();
        diseaseManager.start();
    }

    public void updateProfessionSuffix(java.util.UUID uniqueId) {
        if (professionSuffixManager != null) {
            professionSuffixManager.update(uniqueId);
        }
    }

}