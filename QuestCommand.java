package com.server.professions.command;

import com.server.professions.ProfessionPlugin;
import com.server.professions.profession.PlayerProfessionProfile;
import com.server.professions.profession.ProfessionType;
import lombok.RequiredArgsConstructor;
import org.bukkit.command.Command; import org.bukkit.command.CommandExecutor; import org.bukkit.command.CommandSender; import org.bukkit.command.TabCompleter; import org.bukkit.entity.Player;
import java.util.List;

@RequiredArgsConstructor
public class QuestCommand implements CommandExecutor, TabCompleter {
    private final ProfessionPlugin plugin;

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.getMessageUtil().message(sender, "player-only", java.util.Map.of());
            return true;
        }

        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null) {
            return true;
        }

        if (args.length == 0) {
            plugin.getProfessionGui().openQuestCategories(player);
            return true;
        }

        ProfessionType type;
        if (args.length == 1) {
            type = ProfessionType.from(args[0]).orElse(null);
            if (type == null) {
                plugin.getMessageUtil().message(player, "invalid-profession");
                return true;
            }
        } else {
            return true;
        }
        if (type == null) {
            plugin.getMessageUtil().message(player, "profession-required");
            return true;
        }
        if (!profile.getSelectedProfessions().contains(type)) {
            plugin.getMessageUtil().message(player, "profession-required", java.util.Map.of("profession", plugin.getMessageUtil().professionName(type)));
            return true;
        }

        plugin.getProfessionGui().openQuests(player, type);
        return true;
    }

    @Override public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return args.length == 1 ? java.util.Arrays.stream(ProfessionType.values()).map(ProfessionType::key).toList() : List.of();
    }
}