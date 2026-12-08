package com.server.professions.event;

import com.server.professions.profession.ProfessionType;
import lombok.Getter;
import lombok.Setter;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

@Getter
public class ProfessionSelectEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Player player;
    private final ProfessionType profession;
    @Setter private boolean cancelled;
    public ProfessionSelectEvent(Player player, ProfessionType profession) { this.player = player; this.profession = profession; }
    @Override public HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}