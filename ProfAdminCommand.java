package com.server.professions.command;

import com.server.professions.ProfessionPlugin;
import com.server.professions.profession.ProfessionType;
import com.server.professions.xp.XPSource;
import lombok.RequiredArgsConstructor;
import org.bukkit.Bukkit; import org.bukkit.command.Command; import org.bukkit.command.CommandExecutor; import org.bukkit.command.CommandSender; import org.bukkit.command.TabCompleter; import org.bukkit.entity.Player;
import java.util.List;

@RequiredArgsConstructor
public class ProfAdminCommand implements CommandExecutor, TabCompleter {
    private final ProfessionPlugin plugin;
    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("professions.admin")) { if (sender instanceof Player player) plugin.getMessageUtil().message(player, "no-permission"); return true; }
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) { plugin.reloadPluginConfiguration(); if (sender instanceof Player player) plugin.getMessageUtil().message(player, "reloaded"); return true; }
        if (args.length == 1 && args[0].equalsIgnoreCase("debug")) { plugin.setDebug(!plugin.isDebug()); if (sender instanceof Player player) plugin.getMessageUtil().message(player, plugin.isDebug() ? "debug-enabled" : "debug-disabled"); return true; }
        if (args.length < 3) return true; Player target = Bukkit.getPlayer(args[1]); if (target == null) { if (sender instanceof Player player) plugin.getMessageUtil().message(player, "player-not-found"); return true; } ProfessionType type = ProfessionType.from(args[2]).orElse(null); if (type == null) { if (sender instanceof Player player) plugin.getMessageUtil().message(player, "invalid-profession"); return true; }
        if (args[0].equalsIgnoreCase("reset")) { plugin.getProfessionManager().reset(target.getUniqueId(), type); return true; }
        if (args.length < 4) return true; long amount; try { amount = Long.parseLong(args[3]); } catch (NumberFormatException exception) { return true; }
        if (args[0].equalsIgnoreCase("setlevel")) plugin.getXPManager().setLevel(target, type, (int) amount); else if (args[0].equalsIgnoreCase("addxp")) plugin.getXPManager().addXP(target, type, amount, XPSource.ADMIN); else if (args[0].equalsIgnoreCase("removexp")) plugin.getXPManager().removeXP(target, type, amount); return true;
    }
    @Override public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) { if (args.length == 1) return List.of("reload", "debug", "setlevel", "addxp", "removexp", "reset"); if (args.length == 2) return null; if (args.length == 3) return java.util.Arrays.stream(ProfessionType.values()).map(ProfessionType::key).toList(); return List.of(); }
}