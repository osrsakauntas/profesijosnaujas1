package com.server.professions.villager;

import com.cryptomorin.xseries.XMaterial;
import com.server.professions.ProfessionPlugin;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

public final class VillagerAdmin implements CommandExecutor, TabCompleter, Listener {
    private static final String PERMISSION = "professions.admin.villagers";
    private static final int[] LEVEL_SLOTS = {10, 11, 12, 13, 14};
    private static final List<String> COMMANDS = List.of("nearby", "offers", "info", "setlevel", "setxp", "addxp", "restock", "reset", "profession", "reload");
    private final ProfessionPlugin plugin;
    private final VillagerLevelManager manager;

    public VillagerAdmin(ProfessionPlugin plugin) {
        this.plugin = plugin;
        manager = plugin.getVillagerLevelManager();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(PERMISSION)) {
            tell(sender, "&cNeturi leidimo valdyti villagerių.");
            return true;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            reload(sender);
            return true;
        }
        if (!(sender instanceof Player player)) {
            tell(sender, "&cGUI ir villagerių pasirinkimas galimas tik žaidime. Konsolėje: /villageradmin reload");
            return true;
        }
        try {
            if (args.length == 0) {
                home(player);
                return true;
            }
            switch (args[0].toLowerCase(Locale.ROOT)) {
                case "nearby" -> nearby(player, 0);
                case "offers" -> professions(player, null, false);
                case "info" -> villager(player, target(player).getUniqueId());
                case "setlevel", "setxp", "addxp", "profession" -> {
                    if (args.length != 2) throw new IllegalArgumentException("Naudojimas: /villageradmin " + args[0] + " <reikšmė>, žiūrint į villagerį.");
                    Villager selected = target(player);
                    switch (args[0].toLowerCase(Locale.ROOT)) {
                        case "setlevel" -> manager.setLevel(selected, Integer.parseInt(args[1]));
                        case "setxp" -> manager.setExperience(selected, Long.parseLong(args[1]));
                        case "addxp" -> manager.addExperience(selected, Long.parseLong(args[1]));
                        case "profession" -> {
                            confirm(player, selected.getUniqueId(), args[1].toUpperCase(Locale.ROOT), false);
                            return true;
                        }
                        default -> throw new IllegalArgumentException("Nežinomas veiksmas.");
                    }
                    tell(player, "&aVillagerio duomenys atnaujinti. Žaidėjo profesijos XP nepakeistas.");
                    villager(player, selected.getUniqueId());
                }
                case "restock" -> {
                    Villager selected = target(player);
                    manager.restock(selected);
                    villager(player, selected.getUniqueId());
                }
                case "reset" -> confirm(player, target(player).getUniqueId(), "", true);
                default -> tell(player, "&e/villageradmin &7— GUI; &e/villageradmin " + String.join("|", COMMANDS));
            }
        } catch (NumberFormatException exception) {
            tell(player, "&cĮvesk sveiką skaičių. Lygis: 1–5; XP: 0–2147483647.");
        } catch (IllegalArgumentException exception) {
            tell(player, "&c" + exception.getMessage());
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission(PERMISSION)) return List.of();
        List<String> choices = List.of();
        if (args.length == 1) choices = COMMANDS;
        if (args.length == 2) choices = switch (args[0].toLowerCase(Locale.ROOT)) {
            case "setlevel" -> List.of("1", "2", "3", "4", "5");
            case "setxp" -> List.of("0", "100", "300", "650", "1100");
            case "addxp" -> List.of("10", "100", "1000", "-10", "-100");
            case "profession" -> manager.professions();
            default -> List.of();
        };
        String prefix = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        return choices.stream().filter(value -> value.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }

    private void home(Player player) {
        Menu menu = menu(Screen.HOME, null, "", 1, 0, true, "Villagerių administravimas");
        put(menu, 20, "VILLAGER_SPAWN_EGG", "&eVillageris, į kurį žiūri", "&7Pasirinkimas iki 12 blokų atstumu.", "&7Keisti lygį, XP, profesiją ir atsargas.");
        put(menu, 22, "COMPASS", "&eNetoliese esantys villageriai", "&7Sąrašas 32 blokų spinduliu.");
        put(menu, 24, "BOOK", "&eProfesijos ir pasiūlymai", "&7Visų profesijų I–V lygių katalogas.", "&7Peržiūra tikra prekyba nelaikoma.");
        put(menu, 40, "REDSTONE", "&ePerkrauti villagers.yml", "&7Pritaiko kainas, pasiūlymus ir tekstus.", "&7Villagerių sukaupto XP nenulina.");
        player.openInventory(menu.getInventory());
    }

    private void nearby(Player player, int requestedPage) {
        List<Villager> villagers = player.getNearbyEntities(32, 32, 32).stream()
                .filter(entity -> entity instanceof Villager && entity.getLocation().distanceSquared(player.getLocation()) <= 1024)
                .map(entity -> (Villager) entity)
                .sorted(Comparator.comparingDouble(entity -> entity.getLocation().distanceSquared(player.getLocation()))).toList();
        int page = page(requestedPage, villagers.size());
        Menu menu = menu(Screen.NEARBY, null, "", 1, page, true, "Villageriai netoliese | " + (page + 1));
        for (int slot = 0, index = page * 45; slot < 45 && index < villagers.size(); slot++, index++) {
            Villager selected = villagers.get(index);
            menu.entities.put(slot, selected.getUniqueId());
            menu.getInventory().setItem(slot, icon("VILLAGER_SPAWN_EGG", "&e" + manager.profession(selected), info(selected)));
        }
        if (villagers.isEmpty()) put(menu, 22, "BARRIER", "&c32 blokų spinduliu villagerių nėra.");
        navigation(menu, villagers.size());
        put(menu, 49, "COMPASS", "&eAtnaujinti sąrašą");
        player.openInventory(menu.getInventory());
    }

    private void villager(Player player, UUID id) {
        manager.flush();
        Villager selected = resolve(id);
        Menu menu = menu(Screen.VILLAGER, id, manager.profession(selected), 1, 0, true, "Villagerio valdymas");
        menu.getInventory().setItem(4, icon("VILLAGER_SPAWN_EGG", "&e" + manager.profession(selected), info(selected)));
        for (int i = 0; i < 5; i++) {
            int level = i + 1;
            put(menu, LEVEL_SLOTS[i], "EXPERIENCE_BOTTLE", "&e" + level + " — " + manager.levelName(level),
                    "&7Nustato lygį ir bendrą XP į &f" + manager.threshold(level) + ".", "&7Perskaičiuoja atrakintus pasiūlymus.");
        }
        put(menu, 20, "BOOK", "&eŠios profesijos pasiūlymai");
        put(menu, 22, "CRAFTING_TABLE", "&ePakeisti profesiją", "&7XP ir lygis išliks; pasiūlymai bus pakeisti.", "&7Pakeisk ir darbo vietą, kad profesija išliktų.");
        put(menu, 24, "CHEST", "&aPapildyti prekybos atsargas", "&7Visų aktyvių pasiūlymų panaudojimai → 0.");
        put(menu, 28, "REDSTONE", "&c−10 XP", "&7SHIFT: −100 XP");
        put(menu, 29, "REDSTONE_BLOCK", "&c−100 XP", "&7SHIFT: −1000 XP");
        put(menu, 30, "EMERALD", "&a+10 XP", "&7SHIFT: +100 XP");
        put(menu, 31, "EMERALD_BLOCK", "&a+100 XP", "&7SHIFT: +1000 XP");
        put(menu, 32, "EXPERIENCE_BOTTLE", "&a+1000 XP", "&7SHIFT: +10000 XP");
        put(menu, 40, "BARRIER", "&cAtstatyti villagerį į I lygį", "&7Pašalina tik šio villagerio XP ir atnaujina atsargas.", "&cReikės patvirtinimo.");
        put(menu, 49, "CLOCK", "&eAtnaujinti duomenis");
        put(menu, 45, "ARROW", "&eĮ pagrindinį meniu");
        player.openInventory(menu.getInventory());
    }

    private void professions(Player player, UUID selected, boolean change) {
        Menu menu = menu(change ? Screen.CHANGE_PROFESSION : Screen.PROFESSIONS, selected, "", 1, 0, true,
                change ? "Pasirink naują profesiją" : "Villagerių profesijos");
        List<String> professions = manager.professions();
        for (int slot = 0; slot < Math.min(45, professions.size()); slot++) {
            String profession = professions.get(slot);
            menu.professions.put(slot, profession);
            put(menu, slot, professionIcon(profession), "&e" + profession,
                    change ? "&7Pakeisti pasirinkto villagerio profesiją." : "&7Peržiūrėti I–V lygių pasiūlymus.",
                    "&7Pasiūlymų: &f" + manager.offers(profession, 5, true).size());
        }
        put(menu, 45, "ARROW", "&eAtgal");
        player.openInventory(menu.getInventory());
    }

    private void levels(Player player, UUID selected, String profession) {
        Menu menu = menu(Screen.LEVELS, selected, profession, 1, 0, true, profession + " | lygiai");
        for (int i = 0; i < 5; i++) {
            int level = i + 1;
            put(menu, LEVEL_SLOTS[i], "EXPERIENCE_BOTTLE", "&e" + level + " — " + manager.levelName(level),
                    "&7Reikia bendro XP: &f" + manager.threshold(level),
                    "&7Naujų pasiūlymų: &f" + manager.offers(profession, level, false).size(),
                    "&7Iš viso atrakinta: &f" + manager.offers(profession, level, true).size(), "&eSpausk pasiūlymams peržiūrėti.");
        }
        put(menu, 45, "ARROW", "&eAtgal");
        player.openInventory(menu.getInventory());
    }

    private void offers(Player player, UUID selected, String profession, int level, int requestedPage, boolean cumulative) {
        List<VillagerOffer> offers = manager.offers(profession, level, cumulative);
        int page = page(requestedPage, offers.size());
        Menu menu = menu(Screen.OFFERS, selected, profession, level, page, cumulative, profession + " | " + level + " lygis");
        for (int slot = 0, index = page * 45; slot < 45 && index < offers.size(); slot++, index++) {
            VillagerOffer offer = offers.get(index);
            ItemStack display = offer.getRecipe().getResult().clone();
            List<String> lore = new ArrayList<>();
            ItemMeta meta = display.getItemMeta();
            if (meta != null && meta.hasLore()) lore.addAll(meta.getLore());
            lore.addAll(offerInfo(offer));
            lore.add("&eSpausk ingredientams ir rezultatui peržiūrėti.");
            setLore(display, lore);
            menu.getInventory().setItem(slot, display);
            menu.offers.put(slot, offer.getId());
        }
        navigation(menu, offers.size());
        put(menu, 49, "BOOK", cumulative ? "&eRodomi visi iki šio lygio" : "&eRodomi tik šio lygio nauji",
                "&7Spausk peržiūros režimui pakeisti.");
        if (offers.isEmpty()) put(menu, 22, "BARRIER", "&7Šiame lygyje pasiūlymų nėra.");
        player.openInventory(menu.getInventory());
    }

    private void offer(Player player, Menu previous, String id) {
        VillagerOffer offer = manager.offers(previous.profession, previous.level, true).stream()
                .filter(entry -> entry.getId().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Pasiūlymas pašalintas. Atnaujink katalogą."));
        Menu menu = menu(Screen.OFFER, previous.selected, previous.profession, previous.level, previous.page, previous.cumulative, "Pasiūlymo peržiūra");
        MerchantRecipe recipe = offer.getRecipe();
        List<ItemStack> ingredients = recipe.getIngredients();
        menu.getInventory().setItem(20, ingredients.get(0).clone());
        if (ingredients.size() > 1) menu.getInventory().setItem(21, ingredients.get(1).clone());
        put(menu, 23, "ARROW", "&eUž šiuos ingredientus gaunama →");
        menu.getInventory().setItem(24, recipe.getResult().clone());
        menu.getInventory().setItem(4, icon("BOOK", "&e" + offer.getId(), offerInfo(offer)));
        put(menu, 40, "BARRIER", "&7Tik peržiūra — daiktų pasiimti negalima.");
        put(menu, 45, "ARROW", "&eAtgal į pasiūlymus");
        player.openInventory(menu.getInventory());
    }

    private void confirm(Player player, UUID id, String profession, boolean reset) {
        resolve(id);
        if (!reset && !manager.professions().contains(profession)) throw new IllegalArgumentException("Nežinoma profesija: " + profession);
        Menu menu = menu(reset ? Screen.RESET : Screen.CONFIRM_PROFESSION, id, profession, 1, 0, true, "Patvirtinti pakeitimą?");
        put(menu, 20, "LIME_WOOL", "&aPatvirtinti", reset ? "&cXP → 0, lygis → I, atnaujinami pasiūlymai." : "&7Nauja profesija: &e" + profession,
                reset ? "&7Žaidėjo profesijos duomenys neliečiami." : "&7Villagerio XP išliks, ankstesnės prekės bus pakeistos.");
        put(menu, 24, "RED_WOOL", "&cAtšaukti");
        player.openInventory(menu.getInventory());
    }

    @EventHandler
    public void click(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Menu menu)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!player.hasPermission(PERMISSION)) {
            Bukkit.getScheduler().runTask(plugin, () -> player.closeInventory());
            return;
        }
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= 54) return;
        Inventory current = event.getView().getTopInventory();
        boolean shift = event.isShiftClick();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline() || !player.hasPermission(PERMISSION) || player.getOpenInventory().getTopInventory() != current) return;
            try {
                handle(player, menu, slot, shift);
            } catch (IllegalArgumentException exception) {
                tell(player, "&c" + exception.getMessage());
            }
        });
    }

    private void handle(Player player, Menu menu, int slot, boolean shift) {
        switch (menu.screen) {
            case HOME -> {
                switch (slot) {
                    case 20 -> villager(player, target(player).getUniqueId());
                    case 22 -> nearby(player, 0);
                    case 24 -> professions(player, null, false);
                    case 40 -> { reload(player); home(player); }
                    default -> { }
                }
            }
            case NEARBY -> {
                if (menu.entities.containsKey(slot)) villager(player, menu.entities.get(slot));
                else if (slot == 45) home(player);
                else if (slot == 48) nearby(player, menu.page - 1);
                else if (slot == 50) nearby(player, menu.page + 1);
                else if (slot == 49) nearby(player, menu.page);
            }
            case VILLAGER -> manage(player, menu, slot, shift);
            case PROFESSIONS, CHANGE_PROFESSION -> {
                String profession = menu.professions.get(slot);
                if (profession != null) {
                    if (menu.screen == Screen.CHANGE_PROFESSION) confirm(player, menu.selected, profession, false);
                    else levels(player, menu.selected, profession);
                } else if (slot == 45) {
                    if (menu.selected != null) villager(player, menu.selected); else home(player);
                }
            }
            case LEVELS -> {
                for (int i = 0; i < 5; i++) if (slot == LEVEL_SLOTS[i]) {
                    offers(player, menu.selected, menu.profession, i + 1, 0, true);
                    return;
                }
                if (slot == 45) {
                    if (menu.selected != null) villager(player, menu.selected); else professions(player, null, false);
                }
            }
            case OFFERS -> {
                if (menu.offers.containsKey(slot)) offer(player, menu, menu.offers.get(slot));
                else if (slot == 45) levels(player, menu.selected, menu.profession);
                else if (slot == 48 || slot == 50 || slot == 49) offers(player, menu.selected, menu.profession, menu.level,
                        slot == 48 ? menu.page - 1 : slot == 50 ? menu.page + 1 : 0, slot == 49 ? !menu.cumulative : menu.cumulative);
            }
            case OFFER -> {
                if (slot == 45) offers(player, menu.selected, menu.profession, menu.level, menu.page, menu.cumulative);
            }
            case RESET, CONFIRM_PROFESSION -> {
                if (slot == 20) {
                    Villager selected = resolve(menu.selected);
                    if (menu.screen == Screen.RESET) manager.reset(selected); else manager.changeProfession(selected, menu.profession);
                    tell(player, "&aVillageris atnaujintas.");
                    villager(player, menu.selected);
                } else if (slot == 24) villager(player, menu.selected);
            }
        }
    }

    private void manage(Player player, Menu menu, int slot, boolean shift) {
        if (slot == 45) { home(player); return; }
        if (slot == 49) { villager(player, menu.selected); return; }
        Villager selected = resolve(menu.selected);
        for (int i = 0; i < 5; i++) if (slot == LEVEL_SLOTS[i]) {
            manager.setLevel(selected, i + 1);
            villager(player, menu.selected);
            return;
        }
        switch (slot) {
            case 20 -> levels(player, menu.selected, manager.profession(selected));
            case 22 -> professions(player, menu.selected, true);
            case 24 -> { manager.restock(selected); villager(player, menu.selected); }
            case 28, 29, 30, 31, 32 -> {
                long amount = switch (slot) { case 28 -> -10; case 29 -> -100; case 30 -> 10; case 31 -> 100; default -> 1000; };
                manager.addExperience(selected, amount * (shift ? 10 : 1));
                villager(player, menu.selected);
            }
            case 40 -> confirm(player, menu.selected, "", true);
            default -> { }
        }
    }

    @EventHandler
    public void drag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Menu) event.setCancelled(true);
    }

    private Villager target(Player player) {
        Entity target = player.getTargetEntity(12);
        if (!(target instanceof Villager villager)) throw new IllegalArgumentException("Žiūrėk į villagerį iki 12 blokų atstumu arba rinkis jį iš netoliese esančių sąrašo.");
        return villager;
    }

    private Villager resolve(UUID id) {
        Entity entity = id == null ? null : Bukkit.getEntity(id);
        if (!(entity instanceof Villager villager) || !villager.isValid() || villager.isDead()) {
            throw new IllegalArgumentException("Villageris nebeprieinamas arba jo chunk neįkeltas. Prieik arčiau ir pasirink iš naujo.");
        }
        return villager;
    }

    private List<String> info(Villager villager) {
        int level = manager.villagerLevel(villager);
        return List.of("&8VILLAGERIO DUOMENYS", "", "&dPažanga",
                "&7Lygis: &f" + level + " &8— &f" + manager.levelName(level),
                "&7Bendras XP: &f" + manager.experience(villager) + (level < 5 ? " &8/ &f" + manager.threshold(level + 1) : " &8(MAX)"),
                "&7Prekybai reikia Prekeivio lygio: &f" + manager.requiredMerchantLevel(level),
                "&7Pasiūlymų: &f" + villager.getRecipeCount(),
                "&7Sistema šiai profesijai: " + (manager.managed(villager) ? "&faktyvi" : "&8neaktyvi"),
                "", "&dVieta",
                "&7Pasaulis: &f" + villager.getWorld().getName(),
                "&7XYZ: &f" + villager.getLocation().getBlockX() + " " + villager.getLocation().getBlockY() + " " + villager.getLocation().getBlockZ(),
                "&8" + villager.getUniqueId(), "&7Keičiamas tik villageris, ne žaidėjo profesija.");
    }

    private List<String> offerInfo(VillagerOffer offer) {
        MerchantRecipe recipe = offer.getRecipe();
        List<String> lines = new ArrayList<>();
        lines.add("&8PREKYBOS PASIŪLYMAS");
        lines.add("");
        lines.add("&dReikalavimai");
        lines.add("&7ID: &f" + offer.getId());
        lines.add("&7Atrakinama nuo: &e" + offer.getLevel() + " lygio");
        lines.add("&7Min. Prekeivio lygis: &e" + manager.requiredMerchantLevel(offer.getLevel()));
        lines.add("&8Prekybos reikalavimą lemia dabartinis villagerio lygis.");
        for (ItemStack ingredient : recipe.getIngredients()) lines.add("&7Kaina: &f" + itemName(ingredient));
        lines.add("&7Gaunama: &f" + itemName(recipe.getResult()));
        ItemMeta resultMeta = recipe.getResult().getItemMeta();
        if (resultMeta instanceof EnchantmentStorageMeta book) {
            book.getStoredEnchants().forEach((enchantment, power) -> {
                String name = switch (enchantment.getKey().getKey()) {
                    case "efficiency" -> "Efektyvumas";
                    case "unbreaking" -> "Patvarumas";
                    case "mending" -> "Taisymas";
                    case "sharpness" -> "Aštrumas";
                    case "protection" -> "Apsauga";
                    default -> enchantment.getKey().getKey().replace('_', ' ');
                };
                String rank = switch (power) {
                    case 1 -> "I";
                    case 2 -> "II";
                    case 3 -> "III";
                    case 4 -> "IV";
                    case 5 -> "V";
                    default -> String.valueOf(power);
                };
                lines.add("&7Knygos užbūrimas: &b" + name + " " + rank);
            });
            lines.add("&7Knyga naudojama priekale su tinkamu daiktu.");
        }
        lines.add("");
        lines.add("&dSandorio duomenys");
        lines.add("&7Villagerio XP už 1 sandorį: &f" + manager.offerXp(recipe));
        lines.add("&7Sandorių iki atsargų papildymo: &f" + recipe.getMaxUses());
        return lines;
    }

    private String itemName(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        String name = meta != null && meta.hasDisplayName() ? meta.getDisplayName() : XMaterial.matchXMaterial(item.getType()).name();
        return item.getAmount() + " × " + name;
    }

    private String professionIcon(String profession) {
        return switch (profession) {
            case "FARMER" -> "WHEAT";
            case "FISHERMAN" -> "FISHING_ROD";
            case "FLETCHER" -> "BOW";
            case "SHEPHERD" -> "WHITE_WOOL";
            case "LIBRARIAN" -> "ENCHANTED_BOOK";
            case "CARTOGRAPHER" -> "MAP";
            case "CLERIC" -> "BREWING_STAND";
            case "ARMORER" -> "IRON_CHESTPLATE";
            case "WEAPONSMITH" -> "IRON_SWORD";
            case "TOOLSMITH" -> "IRON_PICKAXE";
            case "BUTCHER" -> "COOKED_BEEF";
            case "LEATHERWORKER" -> "LEATHER";
            case "MASON" -> "BRICKS";
            default -> "VILLAGER_SPAWN_EGG";
        };
    }

    private void reload(CommandSender sender) {
        try {
            manager.reload();
            manager.refreshLoaded();
            tell(sender, "&aVillagers.yml perkrautas. Įkeltų villagerių pasiūlymai atnaujinti; prekiaujantiems — uždarius langą.");
        } catch (RuntimeException exception) {
            tell(sender, "&cKonfigūracijos perkrauti nepavyko. Patikrink villagers.yml ir konsolę.");
            plugin.getLogger().log(Level.SEVERE, "Nepavyko perkrauti villagers.yml", exception);
        }
    }

    private int page(int requested, int count) {
        return Math.max(0, Math.min(requested, Math.max(0, (count - 1) / 45)));
    }

    private void navigation(Menu menu, int count) {
        put(menu, 45, "ARROW", "&eAtgal");
        if (menu.page > 0) put(menu, 48, "ARROW", "&eAnkstesnis puslapis");
        if ((menu.page + 1) * 45 < count) put(menu, 50, "ARROW", "&eKitas puslapis");
    }

    private Menu menu(Screen screen, UUID selected, String profession, int level, int page, boolean cumulative, String title) {
        Menu menu = new Menu(screen, selected, profession, level, page, cumulative);
        menu.inventory = Bukkit.createInventory(menu, 54, plugin.getMessageUtil().guiTitle(title));
        return menu;
    }

    private void put(Menu menu, int slot, String material, String title, String... lore) {
        menu.getInventory().setItem(slot, icon(material, title, List.of(lore)));
    }

    private ItemStack icon(String material, String title, List<String> lore) {
        ItemStack item = XMaterial.matchXMaterial(material).map(XMaterial::parseItem)
                .orElseGet(() -> XMaterial.matchXMaterial("PAPER").map(XMaterial::parseItem).orElseThrow());
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(plugin.getMessageUtil().guiName(title));
            meta.setLore(plugin.getMessageUtil().guiLore(lore));
            item.setItemMeta(meta);
        }
        return item;
    }

    private void setLore(ItemStack item, List<String> lore) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            if (meta.hasDisplayName()) meta.setDisplayName(plugin.getMessageUtil().guiName(meta.getDisplayName()));
            meta.setLore(plugin.getMessageUtil().guiLore(lore));
            item.setItemMeta(meta);
        }
    }

    private String color(String text) {
        return plugin.getMessageUtil().chat(text);
    }

    private void tell(CommandSender sender, String text) {
        sender.sendMessage(color(text));
    }

    private enum Screen { HOME, NEARBY, VILLAGER, PROFESSIONS, CHANGE_PROFESSION, LEVELS, OFFERS, OFFER, RESET, CONFIRM_PROFESSION }

    @Getter
    @RequiredArgsConstructor
    private static final class Menu implements InventoryHolder {
        private final Screen screen;
        private final UUID selected;
        private final String profession;
        private final int level;
        private final int page;
        private final boolean cumulative;
        private final Map<Integer, UUID> entities = new HashMap<>();
        private final Map<Integer, String> professions = new HashMap<>();
        private final Map<Integer, String> offers = new HashMap<>();
        private Inventory inventory;
    }
}