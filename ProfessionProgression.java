package com.server.professions.ability;

import com.server.professions.ProfessionPlugin;
import com.server.professions.profession.ProfessionType;
import com.server.professions.xp.XPSource;
import org.bukkit.configuration.ConfigurationSection;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

public final class ProfessionProgression {
    private ProfessionProgression() { }

    public static void install(ProfessionPlugin plugin) {
        if (plugin.getConfig().getInt("progression-version", 0) >= 2) {
            rebalanceWorkXP(plugin);
            updateMerchantProgression(plugin);
            updateEnchanterEnchanting(plugin);
            installSpecializations(plugin);
            updateAlchemistProgression(plugin);
            updateShepherdProgression(plugin);
            moveLecternRituals(plugin);
            installFoodQuality(plugin);
            return;
        }
        try {
            plugin.getConfig().save(new File(plugin.getDataFolder(), "config-before-progression.yml"));
        } catch (IOException exception) {
            throw new IllegalStateException("Nepavyko sukurti konfigūracijos kopijos prieš lygių atnaujinimą", exception);
        }
        plugin.getConfig().set("abilities", null);
        ProfessionType p = ProfessionType.FARMER;
        unlock(plugin, p, 5, "Morkų lysvė", XPSource.HARVEST_CROP, "CARROTS,CARROT", "Gali sodinti ir rinkti morkas.");
        unlock(plugin, p, 10, "Bulvių ūkis", XPSource.HARVEST_CROP, "POTATOES,POTATO", "Gali sodinti ir rinkti bulves.");
        unlock(plugin, p, 15, "Burokėlių lysvė", XPSource.HARVEST_CROP, "BEETROOTS,BEETROOT_SEEDS", "Gali sodinti ir rinkti burokėlius.");
        effect(plugin, p, 20, "Derliaus sėkmė I", "BONUS_DROP_CHANCE", 5, "5% tikimybė gauti papildomą derliaus kopiją.", XPSource.HARVEST_CROP);
        unlock(plugin, p, 25, "Cukraus plantacija", XPSource.HARVEST_CROP, "SUGAR_CANE", "Gali sodinti ir rinkti cukranendres.");
        effect(plugin, p, 30, "Sėjėjo ranka I", "AUTO_REPLANT_CHANCE", 20, "20% tikimybė atsodinti pasėlį sunaudojant sėklą.", XPSource.HARVEST_CROP);
        unlock(plugin, p, 35, "Moliūgų laukas", XPSource.HARVEST_CROP, "PUMPKIN,PUMPKIN_STEM,ATTACHED_PUMPKIN_STEM,PUMPKIN_SEEDS", "Gali sodinti ir rinkti moliūgus.");
        effect(plugin, p, 40, "Ūkio išmintis I", "XP_MULTIPLIER", 10, "+10% derliaus XP.", XPSource.HARVEST_CROP);
        unlock(plugin, p, 45, "Melionų plantacija", XPSource.HARVEST_CROP, "MELON,MELON_STEM,ATTACHED_MELON_STEM,MELON_SEEDS", "Gali sodinti ir rinkti melionus.");
        effect(plugin, p, 50, "Derliaus sėkmė II", "BONUS_DROP_CHANCE", 10, "Papildomo derliaus tikimybė padidėja iki 10%.", XPSource.HARVEST_CROP);
        unlock(plugin, p, 55, "Kakavos sodas", XPSource.HARVEST_CROP, "COCOA,COCOA_BEANS", "Gali sodinti ir rinkti kakavą.");
        effect(plugin, p, 60, "Sėjėjo ranka II", "AUTO_REPLANT_CHANCE", 40, "40% tikimybė atsodinti pasėlį sunaudojant sėklą.", XPSource.HARVEST_CROP);
        unlock(plugin, p, 65, "Nether sodas", XPSource.HARVEST_CROP, "NETHER_WART", "Gali sodinti ir rinkti Nether karpas.");
        effect(plugin, p, 70, "Dvigubas derlius", "DOUBLE_DROP_CHANCE", 8, "Atskira 8% tikimybė gauti dar vieną derliaus kopiją.", XPSource.HARVEST_CROP);
        effect(plugin, p, 75, "Ūkio išmintis II", "XP_MULTIPLIER", 20, "+20% derliaus XP.", XPSource.HARVEST_CROP);
        effect(plugin, p, 80, "Žaliasis prisilietimas", "CROP_GROW_CHANCE", 30, "30% tikimybė atsodinti pasėlį su vienu augimo etapu.", XPSource.HARVEST_CROP);
        effect(plugin, p, 85, "Derliaus sėkmė III", "BONUS_DROP_CHANCE", 15, "Papildomo derliaus tikimybė padidėja iki 15%.", XPSource.HARVEST_CROP);
        effect(plugin, p, 90, "Sėjėjo ranka III", "AUTO_REPLANT_CHANCE", 75, "75% tikimybė atsodinti pasėlį sunaudojant sėklą.", XPSource.HARVEST_CROP);
        effect(plugin, p, 95, "Trigubas derlius", "TRIPLE_DROP_CHANCE", 5, "5% tikimybė gauti dvi papildomas derliaus kopijas.", XPSource.HARVEST_CROP);
        effect(plugin, p, 100, "Žemvaldžio meistrystė", "AUTO_REPLANT_CHANCE", 100, "Visada atsodini tinkamą pasėlį, jei inventoriuje turi sėklą.", XPSource.HARVEST_CROP);

        p = ProfessionType.BLACKSMITH;
        unlock(plugin, p, 5, "Vario gyslos", XPSource.MINE_ORE, "COPPER_ORE,DEEPSLATE_COPPER_ORE", "Atrakinamas vario rūdos kasimas su XP.");
        unlock(plugin, p, 10, "Geležies gyslos", XPSource.MINE_ORE, "IRON_ORE,DEEPSLATE_IRON_ORE", "Atrakinamas geležies rūdos kasimas su XP.");
        unlock(plugin, p, 15, "Geležies kalvė", XPSource.CRAFT_ITEM, "IRON", "Gali gaminti geležinius įrankius, šarvus ir skydus.");
        effect(plugin, p, 20, "Taupus įrankis I", "DURABILITY_SAVE", 5, "5% tikimybė neprarasti daikto patvarumo.", XPSource.CRAFT_ITEM);
        unlock(plugin, p, 25, "Aukso gyslos", XPSource.MINE_ORE, "GOLD_ORE,DEEPSLATE_GOLD_ORE,NETHER_GOLD_ORE", "Atrakinamas aukso rūdos kasimas su XP.");
        unlock(plugin, p, 30, "Auksakalystė", XPSource.CRAFT_ITEM, "GOLDEN", "Gali gaminti auksinius įrankius ir šarvus.");
        unlock(plugin, p, 35, "Lazurito gyslos", XPSource.MINE_ORE, "LAPIS_ORE,DEEPSLATE_LAPIS_ORE", "Atrakinamas lazurito rūdos kasimas su XP.");
        effect(plugin, p, 40, "Rūdos sėkmė I", "BONUS_DROP_CHANCE", 8, "8% tikimybė gauti papildomą rūdos laimikį.", XPSource.MINE_ORE);
        unlock(plugin, p, 45, "Raudonųjų dulkių gyslos", XPSource.MINE_ORE, "REDSTONE_ORE,DEEPSLATE_REDSTONE_ORE", "Atrakinamas redstone rūdos kasimas su XP.");
        effect(plugin, p, 50, "Kalvio išmintis I", "XP_MULTIPLIER", 15, "+15% kasimo ir lydymo XP.", XPSource.MINE_ORE, XPSource.SMELT_ITEM);
        unlock(plugin, p, 55, "Deimantų gyslos", XPSource.MINE_ORE, "DIAMOND_ORE,DEEPSLATE_DIAMOND_ORE", "Atrakinamas deimantų rūdos kasimas su XP.");
        unlock(plugin, p, 60, "Deimantinė kalvė", XPSource.CRAFT_ITEM, "DIAMOND", "Gali gaminti deimantinius įrankius ir šarvus.");
        unlock(plugin, p, 65, "Smaragdų gyslos", XPSource.MINE_ORE, "EMERALD_ORE,DEEPSLATE_EMERALD_ORE", "Atrakinamas smaragdų rūdos kasimas su XP.");
        effect(plugin, p, 70, "Taupus įrankis II", "DURABILITY_SAVE", 15, "Patvarumo išsaugojimo tikimybė padidėja iki 15%.", XPSource.CRAFT_ITEM);
        effect(plugin, p, 75, "Lydymo sėkmė", "BONUS_DROP_CHANCE", 15, "15% tikimybė gauti papildomą luitą iš krosnies.", XPSource.SMELT_ITEM);
        unlock(plugin, p, 80, "Senovinės liekanos", XPSource.MINE_ORE, "ANCIENT_DEBRIS", "Atrakinamas senovinių liekanų kasimas su XP.");
        effect(plugin, p, 85, "Rūdos sėkmė II", "BONUS_DROP_CHANCE", 18, "Papildomo rūdos laimikio tikimybė: 18%.", XPSource.MINE_ORE);
        effect(plugin, p, 90, "Dviguba gysla", "DOUBLE_DROP_CHANCE", 10, "Atskira 10% tikimybė gauti dar vieną rūdos laimikį.", XPSource.MINE_ORE);
        effect(plugin, p, 95, "Taupus įrankis III", "DURABILITY_SAVE", 25, "Patvarumo išsaugojimo tikimybė padidėja iki 25%.", XPSource.CRAFT_ITEM);
        effect(plugin, p, 100, "Runakalio meistrystė", "DURABILITY_SAVE", 35, "Patvarumo išsaugojimo tikimybė padidėja iki 35%.", XPSource.CRAFT_ITEM);

        p = ProfessionType.ENCHANTER;
        effect(plugin, p, 5, "Arkaninės žinios I", "XP_MULTIPLIER", 5, "+5% užbūrimo ir ritualų XP.", XPSource.ENCHANT_ITEM);
        effect(plugin, p, 10, "Arkaninė medžioklė I", "XP_MULTIPLIER", 5, "+5% magijos monstrų medžioklės XP.", XPSource.KILL_ENTITY);
        effect(plugin, p, 15, "Taupūs burtai I", "ENCHANT_COST_REDUCTION", 5, "Užbūrimo stalo reikalaujamas XP lygis sumažėja 5%.", XPSource.ENCHANT_ITEM);
        unlock(plugin, p, 20, "Runų ritualai", XPSource.ENCHANT_ITEM, "RITUAL", "Prie pulto (lectern) gali pradėti runų minižaidimą.");
        effect(plugin, p, 25, "Magiškas skydas I", "MAGIC_REDUCTION", 10, "Gauni 10% mažiau magijos ir nuodų žalos.", XPSource.ENCHANT_ITEM);
        effect(plugin, p, 30, "Arkaninė medžioklė II", "XP_MULTIPLIER", 10, "+10% magijos monstrų medžioklės XP.", XPSource.KILL_ENTITY);
        effect(plugin, p, 35, "Runų išmintis I", "XP_MULTIPLIER", 8, "+8% užbūrimo ir ritualų XP.", XPSource.ENCHANT_ITEM);
        effect(plugin, p, 40, "Arkaninės žinios II", "XP_MULTIPLIER", 10, "+10% užbūrimo ir ritualų XP.", XPSource.ENCHANT_ITEM);
        effect(plugin, p, 45, "Taupūs burtai II", "ENCHANT_COST_REDUCTION", 10, "Užbūrimo stalo reikalaujamas XP lygis sumažėja 10%.", XPSource.ENCHANT_ITEM);
        effect(plugin, p, 50, "Magiškas skydas II", "MAGIC_REDUCTION", 20, "Gauni 20% mažiau magijos ir nuodų žalos.", XPSource.ENCHANT_ITEM);
        effect(plugin, p, 55, "Runų išmintis II", "XP_MULTIPLIER", 15, "+15% užbūrimo ir ritualų XP.", XPSource.ENCHANT_ITEM);
        effect(plugin, p, 60, "Arkaninė medžioklė III", "XP_MULTIPLIER", 15, "+15% magijos monstrų medžioklės XP.", XPSource.KILL_ENTITY);
        effect(plugin, p, 65, "Arkaninės žinios III", "XP_MULTIPLIER", 20, "+20% užbūrimo ir ritualų XP.", XPSource.ENCHANT_ITEM);
        effect(plugin, p, 70, "Taupūs burtai III", "ENCHANT_COST_REDUCTION", 15, "Užbūrimo stalo reikalaujamas XP lygis sumažėja 15%.", XPSource.ENCHANT_ITEM);
        effect(plugin, p, 75, "Magiškas skydas III", "MAGIC_REDUCTION", 30, "Gauni 30% mažiau magijos ir nuodų žalos.", XPSource.ENCHANT_ITEM);
        effect(plugin, p, 80, "Arkaninė medžioklė IV", "XP_MULTIPLIER", 20, "+20% magijos monstrų medžioklės XP.", XPSource.KILL_ENTITY);
        effect(plugin, p, 85, "Arkaninės žinios IV", "XP_MULTIPLIER", 25, "+25% užbūrimo ir ritualų XP.", XPSource.ENCHANT_ITEM);
        effect(plugin, p, 90, "Taupūs burtai IV", "ENCHANT_COST_REDUCTION", 20, "Užbūrimo stalo reikalaujamas XP lygis sumažėja 20%.", XPSource.ENCHANT_ITEM);
        effect(plugin, p, 95, "Magiškas skydas IV", "MAGIC_REDUCTION", 40, "Gauni 40% mažiau magijos ir nuodų žalos.", XPSource.ENCHANT_ITEM);
        effect(plugin, p, 100, "Orakulo meistrystė", "XP_MULTIPLIER", 30, "+30% užbūrimo ir ritualų XP.", XPSource.ENCHANT_ITEM);

        p = ProfessionType.BAKER;
        unlock(plugin, p, 5, "Sausainių receptas", XPSource.CRAFT_ITEM, "COOKIE", "Gali gaminti sausainius.");
        unlock(plugin, p, 10, "Moliūgų pyragas", XPSource.CRAFT_ITEM, "PUMPKIN_PIE", "Gali gaminti moliūgų pyragus.");
        effect(plugin, p, 15, "Virtuvės sėkmė I", "BONUS_DROP_CHANCE", 5, "5% tikimybė gauti papildomą pagamintą ar iškeptą maistą.", XPSource.CRAFT_ITEM, XPSource.SMELT_ITEM);
        unlock(plugin, p, 20, "Šventinis tortas", XPSource.CRAFT_ITEM, "CAKE", "Gali gaminti tortus.");
        effect(plugin, p, 25, "Sotus patiekalas I", "MEAL_SATURATION", 1, "Suvalgęs maistą atgauni papildomą 1 sotumo tašką.", XPSource.CRAFT_ITEM);
        unlock(plugin, p, 30, "Burokėlių sriuba", XPSource.CRAFT_ITEM, "BEETROOT_SOUP", "Gali gaminti burokėlių sriubą.");
        effect(plugin, p, 35, "Gydantis kąsnis I", "MEAL_HEAL", 1, "Suvalgęs maistą atgauni papildomą pusę širdelės.", XPSource.CRAFT_ITEM);
        unlock(plugin, p, 40, "Triušienos troškinys", XPSource.CRAFT_ITEM, "RABBIT_STEW", "Gali gaminti triušienos troškinį.");
        effect(plugin, p, 45, "Virtuvės išmintis I", "XP_MULTIPLIER", 10, "+10% maisto gaminimo ir kepimo XP.", XPSource.CRAFT_ITEM, XPSource.SMELT_ITEM);
        unlock(plugin, p, 50, "Auksinės morkos", XPSource.CRAFT_ITEM, "GOLDEN_CARROT", "Gali gaminti auksines morkas.");
        effect(plugin, p, 55, "Virtuvės sėkmė II", "BONUS_DROP_CHANCE", 10, "Papildomo pagaminto ar iškepto maisto tikimybė: 10%.", XPSource.CRAFT_ITEM, XPSource.SMELT_ITEM);
        unlock(plugin, p, 60, "Auksiniai obuoliai", XPSource.CRAFT_ITEM, "GOLDEN_APPLE", "Gali gaminti auksinius obuolius.");
        effect(plugin, p, 65, "Sotus patiekalas II", "MEAL_SATURATION", 2, "Suvalgęs maistą atgauni papildomus 2 sotumo taškus.", XPSource.CRAFT_ITEM);
        unlock(plugin, p, 70, "Žvilgantys melionai", XPSource.CRAFT_ITEM, "GLISTERING_MELON_SLICE", "Gali gaminti žvilgančius melionų griežinėlius.");
        effect(plugin, p, 75, "Gydantis kąsnis II", "MEAL_HEAL", 2, "Suvalgęs maistą atgauni papildomą širdelę.", XPSource.CRAFT_ITEM);
        unlock(plugin, p, 80, "Paslaptingas troškinys", XPSource.CRAFT_ITEM, "SUSPICIOUS_STEW", "Gali gaminti paslaptingą troškinį.");
        effect(plugin, p, 85, "Virtuvės išmintis II", "XP_MULTIPLIER", 25, "+25% maisto gaminimo ir kepimo XP.", XPSource.CRAFT_ITEM, XPSource.SMELT_ITEM);
        effect(plugin, p, 90, "Virtuvės sėkmė III", "BONUS_DROP_CHANCE", 20, "Papildomo maisto tikimybė: 20%.", XPSource.CRAFT_ITEM, XPSource.SMELT_ITEM);
        effect(plugin, p, 95, "Sotus patiekalas III", "MEAL_SATURATION", 4, "Suvalgęs maistą atgauni papildomus 4 sotumo taškus.", XPSource.CRAFT_ITEM);
        effect(plugin, p, 100, "Gyduonio puota", "MEAL_HEAL", 4, "Suvalgęs maistą atgauni papildomas 2 širdeles.", XPSource.CRAFT_ITEM);

        p = ProfessionType.MERCHANT;
        effect(plugin, p, 5, "Derybų žinios I", "XP_MULTIPLIER", 5, "+5% sėkmingos prekybos XP.", XPSource.TRADE);
        effect(plugin, p, 10, "Sėkmingas sandoris I", "BONUS_DROP_CHANCE", 3, "3% tikimybė gauti papildomą nupirktą prekę.", XPSource.TRADE);
        unlock(plugin, p, 15, "Knygų prekyba", XPSource.TRADE, "BOOK,BOOKSHELF", "Gali pirkti knygas ir knygų lentynas iš kaimiečių.");
        effect(plugin, p, 20, "Prekybininko poilsis I", "TRADE_HEAL", 1, "Po sėkmingos prekybos atgauni pusę širdelės.", XPSource.TRADE);
        effect(plugin, p, 25, "Derybų žinios II", "XP_MULTIPLIER", 10, "+10% sėkmingos prekybos XP.", XPSource.TRADE);
        effect(plugin, p, 30, "Sėkmingas sandoris II", "BONUS_DROP_CHANCE", 5, "Papildomos nupirktos prekės tikimybė: 5%.", XPSource.TRADE);
        unlock(plugin, p, 35, "Magijos prekių prekyba", XPSource.TRADE, "REDSTONE,LAPIS_LAZULI", "Gali pirkti redstone ir lazuritą iš kaimiečių.");
        effect(plugin, p, 40, "Prekybininko poilsis II", "TRADE_HEAL", 2, "Po sėkmingos prekybos atgauni širdelę.", XPSource.TRADE);
        effect(plugin, p, 45, "Derybų žinios III", "XP_MULTIPLIER", 15, "+15% sėkmingos prekybos XP.", XPSource.TRADE);
        effect(plugin, p, 50, "Sėkmingas sandoris III", "BONUS_DROP_CHANCE", 8, "Papildomos nupirktos prekės tikimybė: 8%.", XPSource.TRADE);
        unlock(plugin, p, 55, "Keliautojų prekyba", XPSource.TRADE, "ENDER_PEARL,GLOWSTONE", "Gali pirkti enderio perlus ir švytakmenį iš kaimiečių.");
        effect(plugin, p, 60, "Prekybininko poilsis III", "TRADE_HEAL", 3, "Po sėkmingos prekybos atgauni pusantros širdelės.", XPSource.TRADE);
        effect(plugin, p, 65, "Derybų žinios IV", "XP_MULTIPLIER", 20, "+20% sėkmingos prekybos XP.", XPSource.TRADE);
        effect(plugin, p, 70, "Sėkmingas sandoris IV", "BONUS_DROP_CHANCE", 10, "Papildomos nupirktos prekės tikimybė: 10%.", XPSource.TRADE);
        effect(plugin, p, 75, "Patyrusio pirklio įžvalga", "XP_MULTIPLIER", 22, "Sėkmingos prekybos profesijos XP priedas padidėja nuo 20% iki 22%.", XPSource.TRADE);
        effect(plugin, p, 80, "Prekybininko poilsis IV", "TRADE_HEAL", 4, "Po sėkmingos prekybos atgauni 2 širdeles.", XPSource.TRADE);
        effect(plugin, p, 85, "Derybų žinios V", "XP_MULTIPLIER", 25, "+25% sėkmingos prekybos XP.", XPSource.TRADE);
        effect(plugin, p, 90, "Sėkmingas sandoris V", "BONUS_DROP_CHANCE", 15, "Papildomos nupirktos prekės tikimybė: 15%.", XPSource.TRADE);
        effect(plugin, p, 95, "Prekybininko poilsis V", "TRADE_HEAL", 5, "Po sėkmingos prekybos atgauni pustrečios širdelės.", XPSource.TRADE);
        effect(plugin, p, 100, "Magnato meistrystė", "BONUS_DROP_CHANCE", 20, "Papildomos nupirktos prekės tikimybė: 20%.", XPSource.TRADE);

        plugin.getConfig().set("xp-sources.farmer.harvest.NETHER_WART", 10);
        plugin.getConfig().set("xp-sources.blacksmith.mine.NETHER_GOLD_ORE", 12);
        for (String material : List.of("SUGAR", "MUSHROOM_STEW", "BEETROOT_SOUP", "RABBIT_STEW", "GOLDEN_CARROT", "GOLDEN_APPLE", "GLISTERING_MELON_SLICE", "SUSPICIOUS_STEW")) {
            plugin.getConfig().set("xp-sources.baker.craft." + material, material.equals("SUGAR") ? 1 : 12);
        }
        for (String material : List.of("IRON_INGOT", "GOLD_INGOT", "COPPER_INGOT", "NETHERITE_SCRAP")) plugin.getConfig().set("xp-sources.blacksmith.smelt." + material, 4);
        for (String material : List.of("COOKED_BEEF", "COOKED_PORKCHOP", "COOKED_CHICKEN", "COOKED_MUTTON", "COOKED_RABBIT", "COOKED_COD", "COOKED_SALMON", "BAKED_POTATO")) plugin.getConfig().set("xp-sources.baker.smelt." + material, 5);
        plugin.getConfig().set("activity-xp.blacksmith.CRAFT_ITEM", 8);
        plugin.getConfig().set("activity-xp.farmer.COLLECT_ITEM", 4);
        for (ProfessionType profession : ProfessionType.values()) plugin.getConfig().set("activity-xp." + profession.key() + ".EAT_FOOD", null);
        plugin.getConfig().set("activity-xp.farmer.KILL_ENTITY", null);
        plugin.getConfig().set("professions.farmer.description", List.of("&7Pradžia: kviečiai, pieno ir medaus rinkimas.", "&7XP už derlių gauni tik nuėmęs subrendusius augalus.", "&7Morkos nuo 5, bulvės nuo 10 lygio; kiti pasėliai vėliau.", "&7Gyvūnų veisimas ir jaukinimas priklauso Piemeniui."));
        plugin.getConfig().set("professions.blacksmith.description", List.of("&7Pradžia: akmuo, anglis, mediniai ir akmeniniai įrankiai.", "&7XP: leistinų rūdų kasimas, luitų lydymas ir kalvystė.", "&7Vario kasimas nuo 5, geležies nuo 10 lygio.", "&7Žaidėjo padėta rūda nesuteikia kasimo XP ar papildomo grobio."));
        plugin.getConfig().set("professions.enchanter.description", List.of("&7Pradžia: magijos monstrų medžioklė; užbūrimo stalas nuo 5 lygio.", "&7Runų ritualai nuo 20 lygio.", "&7Atrakink pigesnius užbūrimus ir magišką skydą.", "&7Eliksyrų virimas priklauso Eliksyrininkui / Alchemikui."));
        plugin.getConfig().set("professions.baker.description", List.of("&7Pradžia: duona, cukrus, grybų sriuba ir maisto kepimas.", "&7XP gauni tik už maisto gaminimą ir kepimą, ne valgymą.", "&7Sausainiai nuo 5, pyragai nuo 10, tortai nuo 20 lygio.", "&7Vėliau atrakinsi auksinį maistą, gydantį kąsnį ir sotumą."));
        plugin.getConfig().set("professions.merchant.description", List.of("&7XP gauni už sėkmingą prekybą su kaimiečiais.", "&7Prekių grupės atsirakina kylant profesijos lygiui.", "&7Knygos nuo 15, magijos žaliavos nuo 35 lygio.", "&7Atrakink papildomas prekes ir gijimą po sandorių."));
        plugin.getConfig().set("progression-version", 2);
        plugin.saveConfig();
        rebalanceWorkXP(plugin);
        updateMerchantProgression(plugin);
        updateEnchanterEnchanting(plugin);
        installSpecializations(plugin);
        updateAlchemistProgression(plugin);
        updateShepherdProgression(plugin);
        moveLecternRituals(plugin);
        installFoodQuality(plugin);
    }

    private static void installFoodQuality(ProfessionPlugin plugin) {
        if (plugin.getConfig().getInt("food-quality.progression-version", 0) >= 1) return;
        ConfigurationSection tiers = plugin.getConfig().getConfigurationSection("food-quality.levels");
        if (tiers != null) {
            for (String key : tiers.getKeys(false)) {
                ConfigurationSection tier = tiers.getConfigurationSection(key);
                if (tier == null) continue;
                int level;
                try {
                    level = Integer.parseInt(key);
                } catch (NumberFormatException ignored) {
                    continue;
                }
                ConfigurationSection ability = plugin.getConfig().createSection("abilities.baker.food-quality-" + key);
                ability.set("id", "baker_food_quality_" + key);
                ability.set("unlock-level", Math.max(5, level));
                ability.set("name", "&dVirtuvės meistrystė " + (level == 1 ? "I" : level));
                ability.set("type", "FOOD_QUALITY");
                ability.set("enabled", true);
                ability.set("sources", List.of("CRAFT_ITEM", "SMELT_ITEM"));
                ability.set("description", List.of(
                        "&7Kepimo pridegimo tikimybė: &f" + tier.getInt("burn-chance") + "%.",
                        "&7Puikaus patiekalo tikimybė: &f" + tier.getInt("excellent-chance") + "%.",
                        "&7Maistas galioja &f" + tier.getInt("shelf-life-hours") + " val. &7tikro laiko.",
                        "&7Puikus maistas galioja 50% ilgiau ir suteikia daugiau sotumo.",
                        level == 1 ? "&7Pagrindinė kokybės sistema veikia jau nuo 1 lygio." : "&7Kokybė priklauso nuo maistą gaminusio Kepėjo."));
            }
        }
        List<String> description = new java.util.ArrayList<>(plugin.getConfig().getStringList("professions.baker.description"));
        description.add("&7Kylant lygiui maistas rečiau pridega ir ilgiau išlieka šviežias.");
        description.add("&7Puikūs patiekalai sotesni; sugedę sukelia apsinuodijimą.");
        plugin.getConfig().set("professions.baker.description", description);
        plugin.getConfig().set("food-quality.progression-version", 1);
        plugin.saveConfig();
    }

    private static void moveLecternRituals(ProfessionPlugin plugin) {
        if (plugin.getConfig().getInt("alchemist-lectern-version", 0) >= 1) return;
        ConfigurationSection enchanter = plugin.getConfig().getConfigurationSection("abilities.enchanter");
        if (enchanter != null) {
            for (String key : new java.util.ArrayList<>(enchanter.getKeys(false))) {
                ConfigurationSection ability = enchanter.getConfigurationSection(key);
                if (ability == null) continue;
                if (ability.getString("type", "").equals("ACTION_UNLOCK") && ability.getStringList("subjects").contains("RITUAL")) {
                    List<String> subjects = new java.util.ArrayList<>(ability.getStringList("subjects"));
                    subjects.remove("RITUAL");
                    if (subjects.isEmpty()) enchanter.set(key, null);
                    else ability.set("subjects", subjects);
                    continue;
                }
                ability.set("name", ability.getString("name", "").replace("Runų išmintis", "Užbūrimo išmintis"));
                ability.set("description", ability.getStringList("description").stream()
                        .map(line -> line.replace(" ir ritualų", "").replace(" ir ritualams", "")).toList());
            }
        }
        plugin.getConfig().set("professions.enchanter.description", List.of(
                "&7Žynys užburia daiktus ir medžioja magijos monstrus.",
                "&7Stalo pasirinkimai: I nuo 5, II nuo 10, III nuo 20 lygio.",
                "&7Atrakink magišką skydą ir pigesnius užbūrimus.",
                "&7Eliksyrų virimas ir lecterno ritualai priklauso Eliksyrininkui."));
        ConfigurationSection ritual = plugin.getConfig().createSection("abilities.alchemist.lectern-ritual");
        ritual.set("unlock-level", 1);
        ritual.set("name", "&bAlchemijos runų tyrimai");
        ritual.set("type", "ACTION_UNLOCK");
        ritual.set("subjects", List.of("RITUAL"));
        ritual.set("sources", List.of("ENCHANT_ITEM"));
        ritual.set("description", List.of("&7Nuo 1 lygio prie lecterno kartok runas, gauk reagentų ir profesijos XP."));
        for (String id : List.of("alchemist-rituals", "shepherd-animal-care")) {
            ConfigurationSection defaults = plugin.getConfig().getDefaults().getConfigurationSection("quests." + id);
            if (defaults != null && !plugin.getConfig().contains("quests." + id, true)) {
                for (String key : defaults.getKeys(true)) {
                    if (!defaults.isConfigurationSection(key)) plugin.getConfig().set("quests." + id + "." + key, defaults.get(key));
                }
            }
        }
        plugin.getConfig().set("alchemist-lectern-version", 1);
        plugin.saveConfig();
    }

    private static void updateShepherdProgression(ProfessionPlugin plugin) {
        if (plugin.getConfig().getInt("shepherd-progression-version", 0) >= 1) return;
        ProfessionType p = ProfessionType.SHEPHERD;
        plugin.getConfig().set("abilities.shepherd", null);
        unlock(plugin, p, 5, "Karvių banda", XPSource.BREED_ENTITY, "COW", "Gali veisti karves; sužeistus žolėdžius gydyk pritūpęs su kviečiais.");
        unlock(plugin, p, 10, "Avių ganykla", XPSource.BREED_ENTITY, "SHEEP", "Gali veisti avis.");
        unlock(plugin, p, 15, "Kiaulių aptvaras", XPSource.BREED_ENTITY, "PIG", "Gali veisti kiaules.");
        unlock(plugin, p, 20, "Triušių šeimyna", XPSource.BREED_ENTITY, "RABBIT", "Gali veisti triušius; jaukinti papūgas.");
        unlock(plugin, p, 25, "Kačių draugas", XPSource.BREED_ENTITY, "CAT,OCELOT", "Gali veisti kates ir ocelotus; jaukinti kates.");
        unlock(plugin, p, 30, "Vilkų gauja", XPSource.BREED_ENTITY, "WOLF", "Gali veisti ir jaukinti vilkus.");
        unlock(plugin, p, 35, "Žirgynas", XPSource.BREED_ENTITY, "HORSE", "Gali veisti ir jaukinti arklius.");
        unlock(plugin, p, 40, "Asilų karavanas", XPSource.BREED_ENTITY, "DONKEY,MULE", "Gali veisti asilus, kryžminti juos su arkliais; jaukinti asilus ir mulus.");
        unlock(plugin, p, 45, "Lamų karavanas", XPSource.BREED_ENTITY, "LLAMA,TRADER_LLAMA", "Gali veisti ir jaukinti lamas.");
        unlock(plugin, p, 50, "Kalnų banda", XPSource.BREED_ENTITY, "GOAT", "Gali veisti ožkas; nuo 51 lygio tampi Ganytoju.");
        unlock(plugin, p, 55, "Lapių prieglobstis", XPSource.BREED_ENTITY, "FOX", "Gali veisti lapes.");
        unlock(plugin, p, 60, "Bičių šeimynos", XPSource.BREED_ENTITY, "BEE", "Gali veisti bites.");
        unlock(plugin, p, 65, "Paplūdimio globėjas", XPSource.BREED_ENTITY, "TURTLE", "Gali veisti vėžlius.");
        unlock(plugin, p, 70, "Bambukų draugai", XPSource.BREED_ENTITY, "PANDA", "Gali veisti pandas.");
        unlock(plugin, p, 75, "Vandens augintiniai", XPSource.BREED_ENTITY, "AXOLOTL", "Gali veisti aksolotlius.");
        unlock(plugin, p, 80, "Pelkių šeimynos", XPSource.BREED_ENTITY, "FROG", "Gali veisti varles.");
        unlock(plugin, p, 85, "Karštųjų kraštų karavanas", XPSource.BREED_ENTITY, "CAMEL,STRIDER", "Gali veisti kupranugarius ir lavos žingsniuotojus.");
        unlock(plugin, p, 90, "Senovės augintiniai", XPSource.BREED_ENTITY, "SNIFFER,ARMADILLO", "Gali veisti uostiklius ir šarvuočius.");
        unlock(plugin, p, 95, "Grybų salos banda", XPSource.BREED_ENTITY, "MUSHROOM_COW,MOOSHROOM", "Gali veisti grybines karves.");
        effect(plugin, p, 100, "Ganytojo meistrystė", "XP_MULTIPLIER", 40, "+40% veisimo, jaukinimo ir priežiūros XP.", XPSource.BREED_ENTITY, XPSource.TAME_ENTITY, XPSource.COLLECT_ITEM);
        String[] tameSubjects = {"PARROT", "CAT", "WOLF", "HORSE", "DONKEY,MULE", "LLAMA,TRADER_LLAMA"};
        String[] tameNames = {"Papūgų", "Kačių", "Vilkų", "Arklių", "Asilų ir mulų", "Lamų"};
        int[] tameLevels = {20, 25, 30, 35, 40, 45};
        for (int index = 0; index < tameLevels.length; index++) {
            ConfigurationSection section = plugin.getConfig().createSection("abilities.shepherd.taming-" + tameLevels[index]);
            section.set("unlock-level", tameLevels[index]);
            section.set("name", "&6" + tameNames[index] + " jaukinimas");
            section.set("type", "ACTION_UNLOCK");
            section.set("subjects", Arrays.asList(tameSubjects[index].split(",")));
            section.set("sources", List.of("TAME_ENTITY"));
            section.set("description", List.of("&7Atrakinamas šiame lygyje aprašytų gyvūnų jaukinimas."));
        }
        String[] effectTypes = {"BREED_COOLDOWN_REDUCTION", "BABY_GROWTH", "WOOL_BONUS", "ANIMAL_CARE_HEAL"};
        int[][] levels = {{25, 60, 100}, {45, 70, 95}, {20, 50, 80}, {5, 40, 75}};
        int[][] values = {{20, 40, 60}, {20, 40, 60}, {10, 20, 30}, {2, 4, 6}};
        String[] names = {"Rami banda", "Sveiki jaunikliai", "Vešli vilna", "Rūpestingos rankos"};
        for (int index = 0; index < effectTypes.length; index++) {
            for (int tier = 0; tier < 3; tier++) {
                int value = values[index][tier];
                String description = switch (index) {
                    case 0 -> "Po sėkmingo veisimo tėvų poilsis trumpesnis " + value + "%.";
                    case 1 -> "Tavo išveistų jauniklių augimo laikas trumpesnis " + value + "%.";
                    case 2 -> value + "% tikimybė kerpant avį gauti papildomą jos spalvos vilną.";
                    default -> "Pritūpęs su kviečiais gydai sužeistus žolėdžius: " + value + " gyvybės taškai; tam pačiam gyvūnui kas 60 s.";
                };
                ConfigurationSection section = plugin.getConfig().createSection("abilities.shepherd." + effectTypes[index].toLowerCase(java.util.Locale.ROOT) + "-" + tier);
                section.set("unlock-level", levels[index][tier]);
                section.set("name", "&6" + names[index] + " " + (tier + 1));
                section.set("type", effectTypes[index]);
                section.set("value", value);
                section.set("sources", List.of(index < 2 ? "BREED_ENTITY" : "COLLECT_ITEM"));
                section.set("description", List.of("&7" + description));
            }
        }
        plugin.getConfig().set("activity-xp.shepherd.COLLECT_ITEM", 25);
        plugin.getConfig().set("professions.shepherd.description", List.of(
                "&7Pradžia: vištų veisimas. Karvės nuo 5, avys nuo 10, kiaulės nuo 15.",
                "&7Katės nuo 25, vilkai nuo 30, arkliai nuo 35 lygio.",
                "&7Nuo 5 lygio gydyk sužeistus žolėdžius: pritūpk ir spausk su kviečiais.",
                "&7Atrakink papildomą vilną, trumpesnį tėvų poilsį ir greitesnį jauniklių augimą.",
                "&7Nuo 51 lygio tampi Ganytoju."));
        plugin.getConfig().set("shepherd-progression-version", 1);
        plugin.saveConfig();
    }

    private static void updateAlchemistProgression(ProfessionPlugin plugin) {
        if (plugin.getConfig().getInt("alchemist-progression-version", 0) >= 1) return;
        ProfessionType p = ProfessionType.ALCHEMIST;
        plugin.getConfig().set("abilities.alchemist", null);
        unlock(plugin, p, 5, "Gydomieji mišiniai", XPSource.BREW_POTION, "HEALING,SLOWNESS", "Atrakinami gydymo I ir lėtumo eliksyrai.");
        unlock(plugin, p, 10, "Ugnies bandymai", XPSource.BREW_POTION, "FIRE_RESISTANCE", "Gali virti atsparumo ugniai eliksyrus.");
        unlock(plugin, p, 15, "Jėgos formulė", XPSource.BREW_POTION, "STRENGTH", "Gali virti jėgos I eliksyrus.");
        unlock(plugin, p, 20, "Vėjo žingsnis", XPSource.BREW_POTION, "SWIFTNESS", "Gali virti greičio I eliksyrus.");
        unlock(plugin, p, 25, "Nakties akys", XPSource.BREW_POTION, "NIGHT_VISION", "Gali virti naktinio matymo eliksyrus.");
        unlock(plugin, p, 30, "Metamoji alchemija", XPSource.BREW_POTION, "SPLASH_POTION", "Gali virti sprogstamuosius jau atrakintų rūšių eliksyrus.");
        unlock(plugin, p, 35, "Gelmių kvėpavimas", XPSource.BREW_POTION, "WATER_BREATHING", "Gali virti kvėpavimo po vandeniu eliksyrus.");
        unlock(plugin, p, 40, "Šuolio formulė", XPSource.BREW_POTION, "LEAPING", "Gali virti šoklumo I eliksyrus.");
        unlock(plugin, p, 45, "Gyvybės esencija", XPSource.BREW_POTION, "REGENERATION", "Gali virti regeneracijos I eliksyrus.");
        unlock(plugin, p, 50, "Nuodų pažinimas", XPSource.BREW_POTION, "POISON", "Gali virti nuodų I eliksyrus.");
        unlock(plugin, p, 55, "Nematomumo paslaptis", XPSource.BREW_POTION, "INVISIBILITY", "Gali virti nematomumo eliksyrus.");
        unlock(plugin, p, 60, "Ilgalaikė alchemija", XPSource.BREW_POTION, "LINGERING_POTION", "Gali virti ilgai išliekančius jau atrakintų rūšių eliksyrus.");
        unlock(plugin, p, 65, "Plunksnos lengvumas", XPSource.BREW_POTION, "SLOW_FALLING", "Gali virti lėto kritimo eliksyrus.");
        unlock(plugin, p, 70, "Sustiprintos formulės", XPSource.BREW_POTION, "STRONG_STRENGTH,STRONG_SWIFTNESS,STRONG_HEALING,STRONG_LEAPING", "Atrakinami jėgos II, greičio II, gydymo II ir šoklumo II eliksyrai.");
        unlock(plugin, p, 75, "Vėžlio šarvas", XPSource.BREW_POTION, "TURTLE_MASTER", "Gali virti vėžlio meistro eliksyrus.");
        unlock(plugin, p, 80, "Eksperimentinė alchemija", XPSource.BREW_POTION, "WIND_CHARGED,WEAVING,OOZING,INFESTED", "Atrakinami vėjo, voratinklių, gleivių ir užkrėtimo eliksyrai.");
        unlock(plugin, p, 85, "Koncentruotos esencijos", XPSource.BREW_POTION, "STRONG_REGENERATION,STRONG_POISON,STRONG_HARMING,HARMING", "Atrakinami regeneracijos II, nuodų II ir žalos eliksyrai.");
        unlock(plugin, p, 90, "Meistro koncentratai", XPSource.BREW_POTION, "STRONG_TURTLE_MASTER,STRONG_SLOWNESS", "Atrakinami sustiprinti vėžlio meistro ir lėtumo eliksyrai.");
        effect(plugin, p, 95, "Gausus distiliavimas", "BONUS_DROP_CHANCE", 25, "25% tikimybė gauti papildomą išvirtą eliksyrą.", XPSource.BREW_POTION);
        effect(plugin, p, 100, "Didžioji alchemijos meistrystė", "XP_MULTIPLIER", 40, "+40% alchemijos darbų ir ritualų XP.", XPSource.BREW_POTION, XPSource.CRAFT_ITEM, XPSource.SMELT_ITEM, XPSource.KILL_ENTITY, XPSource.ENCHANT_ITEM);
        for (int level : List.of(10, 35, 60, 85)) {
            int chance = level == 10 ? 5 : level == 35 ? 10 : level == 60 ? 15 : 20;
            ConfigurationSection section = plugin.getConfig().createSection("abilities.alchemist.extra-brew-" + level);
            section.set("unlock-level", level);
            section.set("name", "&bDistiliavimo sėkmė " + chance + "%");
            section.set("type", "BONUS_DROP_CHANCE");
            section.set("value", chance);
            section.set("sources", List.of("BREW_POTION"));
            section.set("description", List.of("&7" + chance + "% tikimybė gauti papildomą išvirtą eliksyrą."));
        }
        for (int level : List.of(25, 50, 75, 100)) {
            int chance = level / 5;
            ConfigurationSection section = plugin.getConfig().createSection("abilities.alchemist.efficient-fuel-" + level);
            section.set("unlock-level", level);
            section.set("name", "&bTaupus kaitinimas " + chance + "%");
            section.set("type", "BREW_FUEL_SAVE");
            section.set("value", chance);
            section.set("sources", List.of("BREW_POTION"));
            section.set("description", List.of("&7" + chance + "% tikimybė po virimo atgauti vieną kuro įkrovą."));
        }
        plugin.getConfig().set("professions.alchemist.description", List.of(
                "&7Pradžia: silpnumo eliksyrai, reagentai, buteliukai ir stiklo lydymas.",
                "&7Gydymas I nuo 5, atsparumas ugniai nuo 10, jėga I nuo 15, greitis I nuo 20.",
                "&7XP taip pat suteikia vorų, liepsnų, raganų ir kitų reagentų monstrų medžioklė.",
                "&7Iki 20 lygio darbų XP +50%, iki 50 lygio +25%.",
                "&7Lecterno ritualai nuo 1 lygio; nuo 51 tampi Alchemiku."));
        for (String group : List.of("brew", "craft", "smelt", "kill")) {
            ConfigurationSection defaults = plugin.getConfig().getDefaults().getConfigurationSection("xp-sources.alchemist." + group);
            if (defaults != null) defaults.getValues(false).forEach((key, value) -> plugin.getConfig().set("xp-sources.alchemist." + group + "." + key, value));
        }
        ConfigurationSection quests = plugin.getConfig().getConfigurationSection("quests");
        if (quests != null) {
            for (String key : quests.getKeys(false)) {
                if (quests.getStringList(key + ".materials").equals(List.of("FERMENTED_SPIDER_EYE"))
                        && "enchanter".equals(quests.getString(key + ".profession"))) quests.set(key + ".profession", "alchemist");
            }
        }
        for (String id : List.of("alchemist-bottles", "alchemist-reagents", "alchemist-glass", "alchemist-hunting")) {
            ConfigurationSection defaults = plugin.getConfig().getDefaults().getConfigurationSection("quests." + id);
            if (defaults != null && !plugin.getConfig().contains("quests." + id, true)) {
                for (String key : defaults.getKeys(true)) {
                    if (!defaults.isConfigurationSection(key)) plugin.getConfig().set("quests." + id + "." + key, defaults.get(key));
                }
            }
        }
        plugin.getConfig().set("alchemist-progression-version", 1);
        plugin.saveConfig();
    }

    private static void installSpecializations(ProfessionPlugin plugin) {
        if (plugin.getConfig().getInt("specializations-progression-version", 0) >= 1) return;
        for (ProfessionType profession : List.of(ProfessionType.ENCHANTER, ProfessionType.FARMER)) {
            ConfigurationSection abilities = plugin.getConfig().getConfigurationSection("abilities." + profession.key());
            if (abilities == null) continue;
            for (String key : new java.util.ArrayList<>(abilities.getKeys(false))) {
                ConfigurationSection ability = abilities.getConfigurationSection(key);
                if (ability == null) continue;
                List<String> sources = new java.util.ArrayList<>(ability.getStringList("sources"));
                boolean changed = profession == ProfessionType.ENCHANTER
                        ? sources.remove(XPSource.BREW_POTION.name())
                        : sources.removeAll(List.of(XPSource.BREED_ENTITY.name(), XPSource.TAME_ENTITY.name()));
                if (!changed) continue;
                if (sources.isEmpty()) {
                    int level = ability.getInt("unlock-level", key.matches("\\d+") ? Integer.parseInt(key) : 0);
                    abilities.set(key, null);
                    if (profession == ProfessionType.ENCHANTER && level >= 5) {
                        XPSource source = level == 35 || level == 55 || level == 100 ? XPSource.ENCHANT_ITEM : XPSource.KILL_ENTITY;
                        int bonus = Math.min(30, Math.max(5, level / 4));
                        effect(plugin, profession, level, "Arkaninė išmintis " + level, "XP_MULTIPLIER", bonus,
                                "+" + bonus + "% " + (source == XPSource.ENCHANT_ITEM ? "užbūrimo ir ritualų" : "magijos monstrų medžioklės") + " XP.", source);
                    }
                } else {
                    ability.set("sources", sources);
                    ability.set("description", List.of(profession == ProfessionType.FARMER
                            ? "&7Profesijos priedas taikomas derliui, ne gyvūnų veisimui ar jaukinimui."
                            : "&7Profesijos priedas taikomas užbūrimams ir ritualams, ne eliksyrų virimui."));
                }
            }
        }
        for (int level = 5; level <= 100; level += 5) {
            int shepherdBonus = Math.min(25, level / 4 + 1);
            effect(plugin, ProfessionType.SHEPHERD, level, "Bandos išmintis " + level, "XP_MULTIPLIER", shepherdBonus,
                    "+" + shepherdBonus + "% gyvūnų veisimo ir jaukinimo XP.", XPSource.BREED_ENTITY, XPSource.TAME_ENTITY);
            if (level == 30) {
                unlock(plugin, ProfessionType.ALCHEMIST, level, "Metamoji alchemija", XPSource.BREW_POTION,
                        "SPLASH_POTION", "Gali virti sprogstamuosius eliksyrus.");
            } else if (level == 60) {
                unlock(plugin, ProfessionType.ALCHEMIST, level, "Ilgalaikė alchemija", XPSource.BREW_POTION,
                        "LINGERING_POTION", "Gali virti ilgai išliekančius eliksyrus.");
            } else if (level % 10 == 0) {
                int chance = Math.max(1, (int) Math.round(level / 4.0));
                effect(plugin, ProfessionType.ALCHEMIST, level, "Alchemiko sėkmė " + level, "BONUS_DROP_CHANCE", chance,
                        chance + "% tikimybė gauti papildomą išvirtą eliksyrą.", XPSource.BREW_POTION);
            } else {
                int bonus = 4 + level / 5;
                effect(plugin, ProfessionType.ALCHEMIST, level, "Alchemijos žinios " + level, "XP_MULTIPLIER", bonus,
                        "+" + bonus + "% eliksyrų virimo XP.", XPSource.BREW_POTION);
            }
        }
        plugin.getConfig().set("professions.enchanter.description", List.of(
                "&7Žynys užburia daiktus, atlieka ritualus ir medžioja magijos monstrus.",
                "&7Stalo pasirinkimai: I nuo 5, II nuo 10, III nuo 20 lygio.",
                "&7Runų ritualai nuo 20 lygio; atrakink magišką skydą ir pigesnius užbūrimus.",
                "&7Eliksyrų virimas priklauso Eliksyrininkui / Alchemikui."));
        List<String> farmerDescription = new java.util.ArrayList<>(plugin.getConfig().getStringList("professions.farmer.description"));
        farmerDescription.removeIf(line -> line.toLowerCase(java.util.Locale.ROOT).matches(".*(veisim|jaukin|gyvulių|gyvūnų|vilkų).*"));
        farmerDescription.add("&7Gyvūnus veisia ir jaukina Piemuo / Ganytojas.");
        plugin.getConfig().set("professions.farmer.description", farmerDescription);
        plugin.getConfig().set("specializations-progression-version", 1);
        plugin.saveConfig();
    }

    private static void updateEnchanterEnchanting(ProfessionPlugin plugin) {
        if (plugin.getConfig().getInt("enchanter-table-progression-version", 0) >= 2) return;
        int[] levels = {5, 10, 20};
        String[] ranks = {"I", "II", "III"};
        for (int index = 0; index < levels.length; index++) {
            ConfigurationSection section = plugin.getConfig().createSection("abilities.enchanter.table-enchanting-" + (index + 1));
            section.set("id", "enchanter_table_enchanting_" + (index + 1));
            section.set("unlock-level", levels[index]);
            section.set("name", "&dUžbūrimo stalas " + ranks[index]);
            section.set("type", "ENCHANT_LEVEL_LIMIT");
            section.set("value", index + 1);
            section.set("description", List.of("&7Atrakinamas &f" + ranks[index] + " &7užbūrimo stalo pasirinkimas.",
                    "&7Gali suteikti iki &f" + ranks[index] + " &7lygio užkeikimus."));
            section.set("enabled", true);
            section.set("sources", List.of(XPSource.ENCHANT_ITEM.name()));
        }
        List<String> description = plugin.getConfig().getStringList("professions.enchanter.description");
        description.replaceAll(line -> line.equals("&7Pradžia: užbūrimo stalas ir alchemijos monstrų medžioklė.")
                ? "&7Pradžia: alchemijos monstrų medžioklė; užbūrimo stalas nuo 5 lygio." : line);
        description.remove("&7Stalo užkeikimai: I nuo 5, II nuo 10, III nuo 20 profesijos lygio.");
        String tableDescription = "&7Stalo pasirinkimai: I nuo 5, II nuo 10, III nuo 20 profesijos lygio.";
        if (!description.contains(tableDescription)) description.add(tableDescription);
        plugin.getConfig().set("professions.enchanter.description", description);
        plugin.getConfig().set("enchanter-table-progression-version", 2);
        plugin.saveConfig();
    }

    private static void updateMerchantProgression(ProfessionPlugin plugin) {
        if (plugin.getConfig().getInt("merchant-progression-version", 0) >= 1) return;
        ConfigurationSection books = plugin.getConfig().createSection("abilities.merchant.enchanted-books");
        books.set("id", "merchant_enchanted_books");
        books.set("unlock-level", 40);
        books.set("name", "&eUžburtų knygų prekyba");
        books.set("type", "ACTION_UNLOCK");
        books.set("subjects", List.of("ENCHANTED_BOOK"));
        books.set("sources", List.of(XPSource.TRADE.name()));
        books.set("enabled", true);
        books.set("description", List.of("&7Gali pirkti užburtas knygas iš kaimiečių nuo 40 Prekeivio lygio."));
        effect(plugin, ProfessionType.MERCHANT, 75, "Patyrusio pirklio įžvalga", "XP_MULTIPLIER", 22,
                "Sėkmingos prekybos profesijos XP priedas padidėja nuo 20% iki 22%.", XPSource.TRADE);
        plugin.getConfig().set("merchant-progression-version", 1);
        plugin.saveConfig();
    }

    private static void rebalanceWorkXP(ProfessionPlugin plugin) {
        if (plugin.getConfig().contains("levels.work-balance-version", true)
                && plugin.getConfig().getInt("levels.work-balance-version", 0) >= 1) return;
        File backup = new File(plugin.getDataFolder(), "config-before-work-xp-balance.yml");
        try {
            if (!backup.exists()) Files.copy(new File(plugin.getDataFolder(), "config.yml").toPath(), backup.toPath());
        } catch (IOException exception) {
            throw new IllegalStateException("Nepavyko sukurti konfigūracijos kopijos prieš darbų XP atnaujinimą", exception);
        }
        for (String path : List.of("xp-sources", "activity-xp")) {
            ConfigurationSection defaults = plugin.getConfig().getDefaults().getConfigurationSection(path);
            defaults.getValues(true).forEach((key, value) -> {
                if (!(value instanceof ConfigurationSection)) plugin.getConfig().set(path + "." + key, value);
            });
        }
        plugin.getConfig().set("levels.work-xp-multiplier", 1.25D);
        plugin.getConfig().set("levels.work-balance-version", 1);
        plugin.saveConfig();
    }

    private static void unlock(ProfessionPlugin plugin, ProfessionType profession, int level, String name, XPSource source, String subjects, String description) {
        ConfigurationSection section = entry(plugin, profession, level, name, "ACTION_UNLOCK", 0, description, source);
        section.set("subjects", Arrays.asList(subjects.split(",")));
    }

    private static void effect(ProfessionPlugin plugin, ProfessionType profession, int level, String name, String type, double value, String description, XPSource... sources) {
        entry(plugin, profession, level, name, type, value, description, sources);
    }

    private static ConfigurationSection entry(ProfessionPlugin plugin, ProfessionType profession, int level, String name, String type, double value, String description, XPSource... sources) {
        ConfigurationSection section = plugin.getConfig().createSection("abilities." + profession.key() + "." + level);
        section.set("id", profession.key() + "_milestone_" + level);
        section.set("name", "&e" + name);
        section.set("type", type);
        section.set("value", value);
        section.set("description", List.of("&7" + description));
        section.set("enabled", true);
        section.set("sources", Arrays.stream(sources).map(Enum::name).toList());
        return section;
    }
}