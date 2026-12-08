package com.server.professions.command;

import com.server.professions.ProfessionPlugin;
import lombok.RequiredArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Map;

@RequiredArgsConstructor
public class RemoveDiseaseCommand implements CommandExecutor {
    private final ProfessionPlugin plugin;

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.isOp()) {
            sender.sendMessage(plugin.getMessageUtil().chat("&d✘ &7Šią komandą gali naudoti tik OP."));
            return true;
        }
        if (args.length != 1) {
            sender.sendMessage(plugin.getMessageUtil().chat("&7Naudojimas: &f/nuimtiliga <nick>"));
            return true;
        }

        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            plugin.getMessageUtil().message(sender, "player-not-found", Map.of());
            return true;
        }
        if (!plugin.getDiseaseManager().clearDiseases(target)) {
            sender.sendMessage(plugin.getMessageUtil().chat("&d⌛ &7Žaidėjo duomenys dar įkeliami."));
            return true;
        }

        plugin.getMessageUtil().message(target, "disease-removed", Map.of());
        plugin.getMessageUtil().message(sender, "disease-removed-admin", Map.of("player", target.getName()));
        return true;
    }
}