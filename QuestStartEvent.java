package com.server.professions.event;

import com.server.professions.profession.ProfessionType;
import com.server.professions.quest.QuestDefinition;
import lombok.Getter;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

@Getter
public class QuestStartEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Player player; private final ProfessionType profession; private final QuestDefinition quest;
    public QuestStartEvent(Player player, ProfessionType profession, QuestDefinition quest) { this.player = player; this.profession = profession; this.quest = quest; }
    @Override public HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}