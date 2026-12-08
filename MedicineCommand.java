package com.server.professions.command;

import com.server.professions.ProfessionPlugin;
import com.server.professions.profession.ProfessionType;
import lombok.RequiredArgsConstructor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

@RequiredArgsConstructor
public class MedicineCommand implements CommandExecutor {
    private final ProfessionPlugin plugin;

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.getMessageUtil().message(sender, "player-only", java.util.Map.of());
            return true;
        }
        plugin.getProfessionGui().openMedicines(player);
        return true;
    }
}