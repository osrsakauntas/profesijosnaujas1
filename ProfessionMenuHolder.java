package com.server.professions.gui;

import com.server.professions.profession.ProfessionType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

public record ProfessionMenuHolder(MenuType type, ProfessionType profession, Map<Integer, String> questSlots,
                                  Map<Integer, ProfessionType> professionSlots, int page) implements InventoryHolder {
    public enum MenuType { MAIN, INFO, QUESTS, QUEST_CATEGORIES, DAILY_QUESTS, ACTIVE_QUESTS, MEDICINES, MEDICINE_RECIPE }
    @Override public @NotNull Inventory getInventory() { throw new UnsupportedOperationException(); }
}