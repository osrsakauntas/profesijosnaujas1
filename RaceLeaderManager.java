package com.server.professions.race;

import com.server.professions.ProfessionPlugin;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.node.types.PrefixNode;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.server.PluginEnableEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.RegisteredListener;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public final class RaceLeaderManager implements Listener, CommandExecutor, TabCompleter {
    private static final String RACE_PLUGIN = "RaceBorderProgression";
    private final ProfessionPlugin plugin;
    private final LuckPerms luckPerms = LuckPermsProvider.get();
    private final Map<String, UUID> leaders = new LinkedHashMap<>();
    private final Map<RegisteredListener, RegisteredListener> clickGuards = new LinkedHashMap<>();
    private final Map<UUID, CompletableFuture<Void>> prefixUpdates = new ConcurrentHashMap<>();
    private final Path file;
    private JavaPlugin racePlugin;
    private Object races;
    private Object database;
    private PluginCommand raceCommand;
    private CommandExecutor originalExecutor;
    private TabCompleter originalCompleter;
    private BukkitTask syncTask;

    public RaceLeaderManager(ProfessionPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "race-leaders.yml").toPath();
        if (Files.notExists(file)) return;
        YamlConfiguration config = new YamlConfiguration();
        config.options().pathSeparator('/');
        try {
            config.load(file.toFile());
            ConfigurationSection section = config.getConfigurationSection("leaders");
            if (section != null) {
                for (String id : section.getKeys(false)) leaders.put(id, UUID.fromString(section.getString(id, "")));
            }
        } catch (IOException | InvalidConfigurationException | IllegalArgumentException exception) {
            throw new IllegalStateException("Nepavyko nuskaityti rasių lyderių failo", exception);
        }
    }

    public void start() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTask(plugin, this::connect);
        syncTask = Bukkit.getScheduler().runTaskTimer(plugin, this::sync, 40L, 40L);
    }

    @EventHandler
    public void onPluginEnable(PluginEnableEvent event) {
        if (event.getPlugin().getName().equals(RACE_PLUGIN)) Bukkit.getScheduler().runTask(plugin, this::connect);
    }

    @EventHandler
    public void onPluginDisable(PluginDisableEvent event) {
        if (event.getPlugin() == racePlugin) disconnect(false);
    }

    private void connect() {
        if (racePlugin != null) return;
        if (!(Bukkit.getPluginManager().getPlugin(RACE_PLUGIN) instanceof JavaPlugin dependency) || !dependency.isEnabled()) return;
        try {
            races = call(dependency, "getRaceManager");
            database = call(dependency, "getDatabaseManager");
            Object gui = call(dependency, "getGuiManager");
            raceCommand = dependency.getCommand("rase");
            if (raceCommand == null || raceCommand.getExecutor() == null) throw new IllegalStateException("Nerasta /rase komanda");
            for (RegisteredListener registered : InventoryClickEvent.getHandlerList().getRegisteredListeners()) {
                if (registered.getPlugin() != dependency || registered.getListener() != gui) continue;
                // The native GUI does not expose a cancellable quest-take event, so guard its handler before it runs.
                RegisteredListener guard = new RegisteredListener(registered.getListener(), (listener, event) -> {
                    if (event instanceof InventoryClickEvent click && !allowQuestClick(click)) return;
                    registered.callEvent(event);
                }, registered.getPriority(), dependency, registered.isIgnoringCancelled());
                clickGuards.put(registered, guard);
            }
            if (clickGuards.isEmpty()) throw new IllegalStateException("Nerastas rasių misijų meniu įvykių apdorojimas");
            racePlugin = dependency;
            clickGuards.forEach((original, guard) -> {
                InventoryClickEvent.getHandlerList().unregister(original);
                InventoryClickEvent.getHandlerList().register(guard);
            });
            originalExecutor = raceCommand.getExecutor();
            originalCompleter = raceCommand.getTabCompleter();
            raceCommand.setExecutor(this);
            raceCommand.setTabCompleter(this);
            plugin.getLogger().info("Valdovo vaidmuo susietas su RaceBorderProgression: /rase paskirti <rasė> lyderis <žaidėjas>");
            sync();
        } catch (ReflectiveOperationException | RuntimeException exception) {
            disconnect(true);
            plugin.getLogger().log(Level.SEVERE, "Nepavyko prijungti rasių lyderių integracijos", exception);
        }
    }

    private Object call(Object target, String method) throws ReflectiveOperationException {
        return target.getClass().getMethod(method).invoke(target);
    }

    private Object configuredRace(String id) throws ReflectiveOperationException {
        return races.getClass().getMethod("getConfiguredRace", String.class).invoke(races, id);
    }

    private Object playerRace(UUID uuid) throws ReflectiveOperationException {
        return races.getClass().getMethod("getRace", UUID.class).invoke(races, uuid);
    }

    private Collection<?> configuredRaces() throws ReflectiveOperationException {
        return (Collection<?>) call(races, "getConfiguredRaces");
    }

    private String raceId(Object race) throws ReflectiveOperationException {
        return (String) call(race, "getId");
    }

    private Object findRace(String name) throws ReflectiveOperationException {
        for (Object race : configuredRaces()) {
            if (raceId(race).equalsIgnoreCase(name) || plain((String) call(race, "getDisplayName")).equalsIgnoreCase(name)) return race;
        }
        return null;
    }

    public boolean isLeader(Player player) {
        for (Map.Entry<String, UUID> entry : leaders.entrySet()) {
            if (entry.getValue().equals(player.getUniqueId())) return isLeader(player, entry.getKey());
        }
        return false;
    }

    public boolean isLeader(Player player, String id) {
        if (racePlugin == null || !player.getUniqueId().equals(leaders.get(id))) return false;
        try {
            Object race = playerRace(player.getUniqueId());
            return race != null && raceId(race).equals(id);
        } catch (ReflectiveOperationException exception) {
            plugin.getLogger().log(Level.SEVERE, "Nepavyko patikrinti rasės lyderio", exception);
            return false;
        }
    }

    private String questRace(Inventory inventory) throws ReflectiveOperationException {
        InventoryHolder holder = inventory.getHolder();
        if (racePlugin == null || holder == null || holder.getClass().getClassLoader() != racePlugin.getClass().getClassLoader()) return null;
        boolean quests = false;
        String id = "";
        for (Field field : holder.getClass().getDeclaredFields()) {
            if (!field.getType().isEnum() && field.getType() != String.class) continue;
            field.setAccessible(true);
            Object value = field.get(holder);
            if (value instanceof Enum<?> type && type.name().equals("QUESTS_INFO")) quests = true;
            if (value instanceof String candidate && configuredRace(candidate) != null) id = candidate;
        }
        return quests ? id : null;
    }

    private boolean allowQuestClick(InventoryClickEvent event) {
        try {
            String id = questRace(event.getView().getTopInventory());
            if (id == null) return true;
            if (event.isCancelled()) return false;
            if (!(event.getWhoClicked() instanceof Player player)) {
                event.setCancelled(true);
                return false;
            }
            if (event.getRawSlot() == 49) return true;
            if (event.getRawSlot() < 0 || event.getRawSlot() >= event.getView().getTopInventory().getSize()) {
                event.setCancelled(true);
                return false;
            }
            if (isLeader(player, id)) return true;
            event.setCancelled(true);
            send(player, "&d🔒 &7Rasės misijas pasiimti ir atšaukti gali tik paskirtas šios rasės &fValdovas&7.");
            return false;
        } catch (ReflectiveOperationException | RuntimeException exception) {
            event.setCancelled(true);
            plugin.getLogger().log(Level.SEVERE, "Nepavyko patikrinti rasių misijų meniu prieigos", exception);
            return false;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onQuestMenuOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;
        try {
            String id = questRace(event.getInventory());
            if (id == null || isLeader(player, id)) return;
            for (int slot = 0; slot < Math.min(45, event.getInventory().getSize()); slot++) {
                ItemStack item = event.getInventory().getItem(slot);
                if (item == null || !item.hasItemMeta()) continue;
                ItemMeta meta = item.getItemMeta();
                List<String> lore = meta.hasLore() ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
                lore.removeIf(line -> plain(line).toLowerCase(Locale.ROOT).contains("spustelėk paimti")
                        || plain(line).toLowerCase(Locale.ROOT).contains("spustelėk atšaukti"));
                String notice = color("&7Misijas pasiimti ir atšaukti gali tik &fValdovas&7.");
                if (!lore.contains(notice)) lore.add(notice);
                meta.setLore(lore);
                item.setItemMeta(meta);
            }
        } catch (ReflectiveOperationException | RuntimeException exception) {
            plugin.getLogger().log(Level.WARNING, "Nepavyko atnaujinti rasės misijų aprašymo", exception);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        boolean appoint = args.length >= 3 && args[0].equalsIgnoreCase("paskirti") && args[2].equalsIgnoreCase("lyderis");
        boolean remove = args.length >= 3 && args[0].equalsIgnoreCase("nuimti") && args[2].equalsIgnoreCase("lyderis");
        if (!appoint && !remove) return originalExecutor.onCommand(sender, command, label, args);
        if (!canManage(sender)) {
            send(sender, "&d✘ &7Rasių lyderius gali paskirti tik administratorius.");
            return true;
        }
        if (args.length != (appoint ? 4 : 3)) {
            send(sender, appoint ? "&7Naudojimas: &f/rase paskirti <rasė> lyderis <žaidėjas>" : "&7Naudojimas: &f/rase nuimti <rasė> lyderis");
            return true;
        }
        try {
            Object race = findRace(args[1]);
            if (race == null) {
                send(sender, "&d✘ &7Tokia rasė nerasta.");
                return true;
            }
            String id = raceId(race);
            UUID previous = leaders.get(id);
            Map<String, UUID> updated = new LinkedHashMap<>(leaders);
            Player target = appoint ? Bukkit.getPlayerExact(args[3]) : null;
            if (appoint) {
                if (target == null) {
                    send(sender, "&d✘ &7Žaidėjas turi būti prisijungęs.");
                    return true;
                }
                Object membership = playerRace(target.getUniqueId());
                if (membership == null || !raceId(membership).equals(id)) {
                    send(sender, "&d✘ &7Žaidėjas pirmiausia turi priklausyti šiai rasei.");
                    return true;
                }
                UUID uuid = target.getUniqueId();
                updated.values().removeIf(uuid::equals);
                updated.put(id, uuid);
            } else {
                updated.remove(id);
            }
            save(updated);
            leaders.clear();
            leaders.putAll(updated);
            if (previous != null) {
                refreshPrefix(previous);
                Player oldLeader = Bukkit.getPlayer(previous);
                if (oldLeader != null && (target == null || !previous.equals(target.getUniqueId()))) send(oldLeader, "&7Tavo &fValdovo &7pareigos šioje rasėje baigtos.");
            }
            String name = plain((String) call(race, "getDisplayName"));
            if (target != null) {
                refreshPrefix(target.getUniqueId());
                send(target, "&7Esi paskirtas rasės &f" + name + " &7valdovu. Bendras rasės misijas valdyk per &f/rases info&7.");
                send(sender, "&7Žaidėjas &f" + target.getName() + " &7paskirtas rasės &f" + name + " &7valdovu.");
            } else {
                send(sender, "&7Rasės &f" + name + " &7valdovo pareigos nuimtos.");
            }
        } catch (ReflectiveOperationException | IOException exception) {
            plugin.getLogger().log(Level.SEVERE, "Nepavyko pakeisti rasės lyderio", exception);
            send(sender, "&d✘ &7Nepavyko pakeisti rasės lyderio. Patikrink serverio žurnalą.");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> suggestions = new ArrayList<>();
        if (originalCompleter != null) {
            List<String> original = originalCompleter.onTabComplete(sender, command, alias, args);
            if (original != null) suggestions.addAll(original);
        }
        if (!canManage(sender) || args.length < 2 || !(args[0].equalsIgnoreCase("paskirti") || args[0].equalsIgnoreCase("nuimti"))) return suggestions;
        try {
            if (args.length == 2) {
                for (Object race : configuredRaces()) suggestions.add(raceId(race));
            } else if (args.length == 3 && findRace(args[1]) != null) {
                suggestions.add("lyderis");
            } else if (args.length == 4 && args[0].equalsIgnoreCase("paskirti") && args[2].equalsIgnoreCase("lyderis")) {
                Object race = findRace(args[1]);
                if (race != null) {
                    String id = raceId(race);
                    for (Player player : Bukkit.getOnlinePlayers()) {
                        Object membership = playerRace(player.getUniqueId());
                        if (membership != null && raceId(membership).equals(id)) suggestions.add(player.getName());
                    }
                }
            }
        } catch (ReflectiveOperationException exception) {
            plugin.getLogger().log(Level.WARNING, "Nepavyko gauti rasių komandų pasiūlymų", exception);
        }
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        return suggestions.stream().filter(value -> value.toLowerCase(Locale.ROOT).startsWith(prefix)).distinct().toList();
    }

    private boolean canManage(CommandSender sender) {
        return sender.isOp() || sender.hasPermission("raceborder.admin") || sender.hasPermission("professions.admin.race-leaders");
    }

    private void save(Map<String, UUID> values) throws IOException {
        YamlConfiguration config = new YamlConfiguration();
        config.options().pathSeparator('/');
        ConfigurationSection section = config.createSection("leaders");
        values.forEach((id, uuid) -> section.set(id, uuid.toString()));
        Path temporary = Files.createTempFile(plugin.getDataFolder().toPath(), "race-leaders-", ".tmp");
        try {
            Files.writeString(temporary, config.saveToString(), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private void sync() {
        if (racePlugin == null) return;
        try {
            Map<String, UUID> updated = new LinkedHashMap<>(leaders);
            for (Player player : Bukkit.getOnlinePlayers()) {
                Object race = playerRace(player.getUniqueId());
                String id = race == null ? null : raceId(race);
                updated.entrySet().removeIf(entry -> entry.getValue().equals(player.getUniqueId()) && !entry.getKey().equals(id));
            }
            if (!updated.equals(leaders)) {
                save(updated);
                leaders.clear();
                leaders.putAll(updated);
            }
            for (Player player : Bukkit.getOnlinePlayers()) updatePrefix(player.getUniqueId(), playerRace(player.getUniqueId()), false);
        } catch (ReflectiveOperationException | IOException exception) {
            plugin.getLogger().log(Level.SEVERE, "Nepavyko sinchronizuoti rasių lyderių", exception);
        }
    }

    private void refreshPrefix(UUID uuid) throws ReflectiveOperationException {
        Object race;
        if (Bukkit.getPlayer(uuid) != null) {
            race = playerRace(uuid);
        } else {
            String id = (String) database.getClass().getMethod("findRace", UUID.class).invoke(database, uuid);
            race = id == null ? null : configuredRace(id);
        }
        updatePrefix(uuid, race, true);
    }

    private void updatePrefix(UUID uuid, Object race, boolean force) throws ReflectiveOperationException {
        boolean leader = race != null && uuid.equals(leaders.get(raceId(race)));
        String name = race == null ? "" : plain((String) call(race, "getDisplayName"));
        String raceColor = race == null ? "&f" : (String) call(race, "getPrefixColor");
        if (raceColor == null || raceColor.isBlank()) raceColor = "&f";
        String normal = race == null ? null : color("&8[" + raceColor + name + "&8] &r");
        String desired = !leader ? normal : color("&8[ " + raceColor + "Valdovas " + raceColor + name + "&8 ] &r");
        var loaded = luckPerms.getUserManager().getUser(uuid);
        if (!force) {
            if (loaded == null || prefixUpdates.containsKey(uuid)) return;
            List<PrefixNode> nodes = loaded.data().toCollection().stream()
                    .filter(node -> node instanceof PrefixNode).map(node -> (PrefixNode) node)
                    .filter(node -> node.getPriority() == 100).toList();
            boolean oldLeader = nodes.stream().anyMatch(node -> leaderPrefix(node.getMetaValue()));
            if (!leader && !oldLeader) return;
            if (leader && nodes.stream().anyMatch(node -> node.getMetaValue().equals(desired))
                    && nodes.stream().noneMatch(node -> plain(node.getMetaValue()).equals(plain(normal)))) return;
        }
        CompletableFuture<Void> update = prefixUpdates.compute(uuid, (id, previous) -> {
            CompletableFuture<Void> before = previous == null ? CompletableFuture.completedFuture(null) : previous.exceptionally(error -> null);
            return before.thenCompose(ignored -> luckPerms.getUserManager().modifyUser(id, user -> {
                user.data().toCollection().stream()
                        .filter(node -> node instanceof PrefixNode prefix && prefix.getPriority() == 100
                                && (leaderPrefix(prefix.getMetaValue()) || normal != null && plain(prefix.getMetaValue()).equals(plain(normal))))
                        .toList().forEach(user.data()::remove);
                if (desired != null) user.data().add(PrefixNode.builder(desired, 100).build());
            }).thenApply(ignoredUser -> (Void) null));
        });
        update.whenComplete((ignored, error) -> {
            prefixUpdates.remove(uuid, update);
            if (error != null) plugin.getLogger().log(Level.SEVERE, "Nepavyko atnaujinti Valdovo prefixo: " + uuid, error);
        });
    }

    private boolean leaderPrefix(String value) {
        String text = plain(value).toLowerCase(Locale.ROOT);
        return text.startsWith("[ valdovas ") && text.endsWith(" ]");
    }

    private String color(String value) {
        return ChatColor.translateAlternateColorCodes('&', value);
    }

    private String plain(String value) {
        return value == null ? "" : ChatColor.stripColor(color(value)).trim();
    }

    private void send(CommandSender sender, String text) {
        sender.sendMessage(plugin.getMessageUtil().chat(text));
    }

    public void close() {
        if (syncTask != null) syncTask.cancel();
        disconnect(true);
    }

    private void disconnect(boolean restore) {
        clickGuards.forEach((original, guard) -> {
            InventoryClickEvent.getHandlerList().unregister(guard);
            if (restore && original.getPlugin().isEnabled()) {
                InventoryClickEvent.getHandlerList().unregister(original);
                InventoryClickEvent.getHandlerList().register(original);
            }
        });
        clickGuards.clear();
        if (raceCommand != null && raceCommand.getExecutor() == this) {
            raceCommand.setExecutor(originalExecutor);
            raceCommand.setTabCompleter(originalCompleter);
        }
        racePlugin = null;
        races = null;
        database = null;
        raceCommand = null;
    }
}