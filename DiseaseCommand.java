package com.server.professions.command;

import com.server.professions.ProfessionPlugin;
import com.server.professions.disease.DiseaseType;
import com.server.professions.profession.PlayerProfessionProfile;
import com.server.professions.profession.ProfessionType;
import lombok.RequiredArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;

@RequiredArgsConstructor
public class DiseaseCommand implements CommandExecutor, TabCompleter {
    private final ProfessionPlugin plugin;

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.getMessageUtil().message(sender, "player-only", java.util.Map.of());
            return true;
        }
        if (!player.isOp() && !plugin.getAbilityManager().hasWorkAccess(player, ProfessionType.BAKER)) {
            plugin.getMessageUtil().message(player, "profession-required", java.util.Map.of(
                    "profession", plugin.getMessageUtil().professionName(ProfessionType.BAKER)
            ));
            return true;
        }

        Player target;
        if (args.length == 0) {
            target = player;
        } else if (args.length == 1) {
            target = Bukkit.getPlayerExact(args[0]);
        } else {
            plugin.getMessageUtil().message(sender, "disease-usage", java.util.Map.of());
            return true;
        }

        if (target == null) {
            plugin.getMessageUtil().message(sender, "player-not-found", java.util.Map.of());
            return true;
        }

        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(target.getUniqueId());
        if (profile == null) {
            return true;
        }

        if (profile.getDiseases().getActiveDiseases().isEmpty()) {
            plugin.getMessageUtil().message(sender, "disease-healthy", java.util.Map.of("player", target.getName()));
            return true;
        }

        sender.sendMessage(plugin.getMessageUtil().format("&8&m────────────────────────"));
        sender.sendMessage(plugin.getMessageUtil().chat("&dDiagnozė &8• &f" + target.getName()));
        for (DiseaseType disease : profile.getDiseases().getActiveDiseases().keySet()) {
            sender.sendMessage(plugin.getMessageUtil().format("&d • &f" + disease.getDisplayName()
                    + " &8— &f" + disease.getMedicineName() + " &7(" + profile.getDiseases().doses(disease) + "/" + disease.getRequiredDoses() + " doz.)"));
            sender.sendMessage(plugin.getMessageUtil().format("  &7Priežastis: &f" + disease.getInfectionCause()));
        }
        sender.sendMessage(plugin.getMessageUtil().format("&8&m────────────────────────"));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return args.length == 1 ? Bukkit.getOnlinePlayers().stream().map(Player::getName).toList() : List.of();
    }
}