package com.server.professions.event;

import com.server.professions.quest.QuestDefinition;
import lombok.Getter;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

@Getter
public class QuestProgressEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Player player; private final QuestDefinition quest; private final long progress;
    public QuestProgressEvent(Player player, QuestDefinition quest, long progress) { this.player = player; this.quest = quest; this.progress = progress; }
    @Override public HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}