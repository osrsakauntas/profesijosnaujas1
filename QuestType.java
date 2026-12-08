package com.server.professions.quest;

import java.util.Optional;

public enum QuestType {
    BREAK_BLOCK, PLACE_BLOCK, MINE_ORE, HARVEST_CROP, CRAFT_ITEM, SMELT_ITEM, FISH, KILL_ENTITY, TRADE, SELL_ITEM, BUY_ITEM, HEAL_PLAYER, BREW_POTION, ENCHANT_ITEM, EARN_MONEY, COLLECT_ITEM, BREED_ENTITY, EAT_FOOD, TAME_ENTITY, WALK_DISTANCE, SWIM_DISTANCE, BOAT_DISTANCE, CONVERT_ITEM;
    public static Optional<QuestType> from(String value) { try { return Optional.of(valueOf(value)); } catch (Exception ignored) { return Optional.empty(); } }
}