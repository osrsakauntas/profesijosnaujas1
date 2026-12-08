package com.server.professions.villager;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.bukkit.inventory.MerchantRecipe;

@Getter
@RequiredArgsConstructor
final class VillagerOffer {
    private final String id;
    private final int level;
    private final MerchantRecipe recipe;
}