package com.server.professions.command;

import com.server.professions.ProfessionPlugin;
import com.server.professions.profession.ProfessionType;
import lombok.RequiredArgsConstructor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

@RequiredArgsConstructor
public class ProfessionCommand implements CommandExecutor, TabCompleter {
    private final ProfessionPlugin plugin;
    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length > 0 && (args[0].equalsIgnoreCase("priskirti") || args[0].equalsIgnoreCase("nuimti"))) {
            return handleAdministration(sender, args);
        }
        if (!(sender instanceof Player player)) {
            send(sender, "player-only", Map.of());
            return true;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("prestizas")) {
            ProfessionType type = args.length > 1 ? ProfessionType.from(args[1]).orElse(null)
                    : plugin.getProfessionManager().getProfile(player.getUniqueId()).getSelectedProfessions().stream().findFirst().orElse(null);
            if (type == null) {
                send(player, "prestige-usage", Map.of());
            } else if (!plugin.getProfessionManager().hasProfession(player.getUniqueId(), type)) {
                send(player, "profession-required", Map.of("profession", plugin.getMessageUtil().professionName(type)));
            } else if (plugin.getProfessionManager().getProfile(player.getUniqueId()).data(type).getPrestige() >= 2) {
                send(player, "prestige-max", Map.of());
            } else if (!plugin.getXPManager().prestige(player, type)) {
                send(player, "prestige-locked", Map.of("profession", plugin.getMessageUtil().professionName(type)));
            }
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("info")) {
            plugin.getProfessionGui().openMain(player);
        } else {
            ProfessionType.from(args[0]).ifPresentOrElse(type -> plugin.getProfessionGui().openInfo(player, type), () -> plugin.getMessageUtil().message(player, "invalid-profession"));
        }
        return true;
    }

    private boolean handleAdministration(CommandSender sender, String[] args) {
        if (!sender.hasPermission("professions.admin")) {
            send(sender, "no-permission", Map.of());
            return true;
        }
        if (args[0].equalsIgnoreCase("priskirti")) {
            if (args.length != 3) {
                send(sender, "usage-profession-assign", Map.of());
                return true;
            }
            Player target = org.bukkit.Bukkit.getPlayer(args[1]);
            if (target == null) {
                send(sender, "player-not-found", Map.of());
                return true;
            }
            ProfessionType.from(args[2]).ifPresentOrElse(type -> {
                if (plugin.getProfessionManager().assign(target.getUniqueId(), type)) {
                    send(sender, "profession-assigned", Map.of("player", target.getName(), "profession", plugin.getMessageUtil().professionName(type)));
                    send(target, "profession-assigned-player", Map.of("profession", plugin.getMessageUtil().professionName(type)));
                } else {
                    send(sender, "profession-assign-failed", Map.of("player", target.getName()));
                }
            }, () -> send(sender, "invalid-profession", Map.of()));
            return true;
        }
        if (args.length != 2) {
            send(sender, "usage-profession-remove", Map.of());
            return true;
        }
        Player target = org.bukkit.Bukkit.getPlayer(args[1]);
        if (target == null) {
            send(sender, "player-not-found", Map.of());
            return true;
        }
        if (plugin.getProfessionManager().removeAll(target.getUniqueId())) {
            send(sender, "profession-removed", Map.of("player", target.getName()));
            send(target, "profession-removed-player", Map.of());
        } else {
            send(sender, "profession-not-assigned", Map.of("player", target.getName()));
        }
        return true;
    }

    private void send(CommandSender sender, String key, Map<String, String> placeholders) {
        plugin.getMessageUtil().message(sender, key, placeholders);
    }

    @Override public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) return Stream.concat(Stream.of("info", "prestizas", "priskirti", "nuimti"), Arrays.stream(ProfessionType.values()).map(ProfessionType::commandName)).toList();
        if (args.length == 2 && args[0].equalsIgnoreCase("prestizas")) return Arrays.stream(ProfessionType.values()).map(ProfessionType::commandName).toList();
        if (args.length == 2 && (args[0].equalsIgnoreCase("priskirti") || args[0].equalsIgnoreCase("nuimti"))) return org.bukkit.Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
        if (args.length == 3 && args[0].equalsIgnoreCase("priskirti")) return Arrays.stream(ProfessionType.values()).map(ProfessionType::commandName).toList();
        return Collections.emptyList();
    }
}