package com.server.professions.event;

import com.server.professions.profession.ProfessionType;
import com.server.professions.xp.XPSource;
import lombok.Getter;
import lombok.Setter;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

@Getter
public class ProfessionXPEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Player player;
    private final ProfessionType profession;
    private final XPSource source;
    @Setter private long amount;
    @Setter private boolean cancelled;

    public ProfessionXPEvent(Player player, ProfessionType profession, XPSource source, long amount) {
        this.player = player;
        this.profession = profession;
        this.source = source;
        this.amount = amount;
    }

    @Override public HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}