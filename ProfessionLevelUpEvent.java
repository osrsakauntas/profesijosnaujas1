package com.server.professions.event;

import com.server.professions.profession.ProfessionType;
import lombok.Getter;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

@Getter
public class ProfessionLevelUpEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Player player;
    private final ProfessionType profession;
    private final int level;
    public ProfessionLevelUpEvent(Player player, ProfessionType profession, int level) { this.player = player; this.profession = profession; this.level = level; }
    @Override public HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}