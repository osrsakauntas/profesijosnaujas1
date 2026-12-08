package com.server.professions.command;

import com.server.professions.ProfessionPlugin;
import com.server.professions.disease.DiseaseType;
import lombok.RequiredArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

@RequiredArgsConstructor
public class SetDiseaseCommand implements CommandExecutor, TabCompleter {
    private final ProfessionPlugin plugin;

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.isOp()) {
            sender.sendMessage(plugin.getMessageUtil().chat("&d✘ &7Šią komandą gali naudoti tik OP."));
            return true;
        }
        if (args.length != 2) {
            sender.sendMessage(plugin.getMessageUtil().chat("&7Naudojimas: &f/uzdetiliga <nick> <liga>"));
            return true;
        }

        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            plugin.getMessageUtil().message(sender, "player-not-found", java.util.Map.of());
            return true;
        }

        DiseaseType disease;
        try {
            disease = DiseaseType.valueOf(args[1].toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            sender.sendMessage(plugin.getMessageUtil().chat("&d✘ &7Neteisinga liga. Galimos ligos: &f" + String.join(", ", Arrays.stream(DiseaseType.values()).map(DiseaseType::name).toList())));
            return true;
        }

        if (plugin.getDiseaseManager().infect(target, disease)) {
            sender.sendMessage(plugin.getMessageUtil().chat("&d✔ &7Žaidėjui &f" + target.getName() + " &7uždėta liga: &f" + disease.getDisplayName() + "&7."));
        } else {
            sender.sendMessage(plugin.getMessageUtil().chat("&d! &7Žaidėjas jau serga šia liga arba jo duomenys dar įkeliami."));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
        }
        if (args.length == 2) {
            return Arrays.stream(DiseaseType.values()).map(DiseaseType::name).toList();
        }
        return List.of();
    }
}