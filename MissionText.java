package com.server.professions.quest;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class MissionText {
    private static final List<String[]> REPLACEMENTS = List.of(
            new String[]{"Lyderio užduotis", "Valdovo misija"},
            new String[]{"Ūkininko užduotis", "Žemdirbio misija"},
            new String[]{"Kalvio užduotis", "Amatininko misija"},
            new String[]{"Būrėjo užduotis", "Žynio misija"},
            new String[]{"Kepėjo užduotis", "Kepėjo misija"},
            new String[]{"Pirklio užduotis", "Prekeivio misija"},
            new String[]{"Ūkininko pietūs", "Žemdirbio pietūs"},
            new String[]{"Nulaužti", "Išgriauti"},
            new String[]{"nulaužti", "išgriauti"},
            new String[]{"Nulaužk", "Išgriauk"},
            new String[]{"Subreedinti", "Išveisti"},
            new String[]{"subreedinti", "išveisti"},
            new String[]{"Subreedink", "Veisk"},
            new String[]{"subreedink", "veisk"},
            new String[]{"Crafting lentelėje", "Darbastalyje"},
            new String[]{"crafting lentelėje", "darbastalyje"},
            new String[]{"Brewing stande", "Eliksyrų virimo stove"},
            new String[]{"brewing stande", "eliksyrų virimo stove"},
            new String[]{"alchemijos stende", "eliksyrų virimo stove"},
            new String[]{"Potionų", "Eliksyrų"},
            new String[]{"potionų", "eliksyrų"},
            new String[]{"potionus", "eliksyrus"},
            new String[]{"potionai", "eliksyrai"},
            new String[]{"Metami eliksyrai", "Sprogstamieji eliksyrai"},
            new String[]{"metamų eliksyrų", "sprogstamųjų eliksyrų"},
            new String[]{"metamiems eliksyrams", "sprogstamiesiems eliksyrams"},
            new String[]{"sprogstamuosius eliksyrus metimui", "sprogstamuosius eliksyrus"},
            new String[]{"pūstažuv", "pūsliažuv"},
            new String[]{"Endermenų", "Endermanų"},
            new String[]{"nautilus kriaukl", "nautilų kriaukl"},
            new String[]{"medžių rastus", "medžių rąstus"},
            new String[]{"ingotų", "luitų"},
            new String[]{"ingotus", "luitus"},
            new String[]{"Paversk geležies luitus į grynuolius", "Paversk geležies luitus grynuoliais"},
            new String[]{"Paversk aukso luitus į grynuolius", "Paversk aukso luitus grynuoliais"},
            new String[]{"į grynuolius", "grynuoliais"},
            new String[]{"prekybų", "sandorių"},
            new String[]{"prekybas", "sandorius"},
            new String[]{"Cobblestone", "Skaldyto akmens"},
            new String[]{"cobblestone", "skaldyto akmens"},
            new String[]{"akmenukų", "skaldyto akmens"},
            new String[]{"akmenukus", "skaldytą akmenį"},
            new String[]{"dirt", "žemės"},
            new String[]{"Tuff", "Tufo"},
            new String[]{"tuff", "tufo"},
            new String[]{"lapis lazuli", "lazurito"},
            new String[]{"Lapis", "Lazurito"},
            new String[]{"Redstone", "Raudonakmenio"},
            new String[]{"redstone", "raudonakmenio"},
            new String[]{"ender perl", "enderio perl"},
            new String[]{"smooth stone", "glotnų akmenį"},
            new String[]{"stone", "akmens"},
            new String[]{"Akmens degimas", "Akmens deginimas"},
            new String[]{"Krosnyje iškepk skaldyto akmens į akmens.", "Krosnyje išdek skaldytą akmenį, kad gautum akmens."},
            new String[]{"Krosnyje iškepk akmens į glotnų akmenį.", "Krosnyje išdek akmenį, kad gautum glotnaus akmens."},
            new String[]{"Krosnyje iškepk smėlį į stiklą.", "Krosnyje išlydyk smėlį, kad gautum stiklo."},
            new String[]{"Iškepk smėlį krosnyje.", "Išlydyk smėlį krosnyje."},
            new String[]{"Krosnyje išlydyk molį į plytas statyboms.", "Krosnyje išdek molį ir pagamink plytų statyboms."},
            new String[]{"Krosnyje išlydyk skaldytą akmenį į akmenį statybų projektams.", "Krosnyje išdek skaldytą akmenį statybų projektams."},
            new String[]{"Darbastalyje iškepk", "Darbastalyje pagamink"},
            new String[]{"krosnių maistui ir rūdoms lydyti", "krosnių maistui kepti ir rūdoms lydyti"},
            new String[]{"Išvalyk medžių lapus", "Pašalink medžių lapus"},
            new String[]{"keptos vištienos", "vištienos"},
            new String[]{"keptos kiaulienos", "kiaulienos"},
            new String[]{"medžio anglių", "medžio anglies"}
    );
    private static final Map<Pattern, String[]> COUNTED_NOUNS = new LinkedHashMap<>();

    static {
        for (String material : List.of("geležies", "anglies", "vario", "aukso", "deimantų", "smaragdų", "lazurito", "raudonakmenio")) {
            noun(material + " rūd(?:ą|as|ų|os)(?: bloką| blokus| blokų)?",
                    material + " rūdos bloką", material + " rūdos blokus", material + " rūdos blokų");
        }
        for (String material : List.of("skaldyto akmens", "akmens", "smėlio", "žemės", "tufo", "granito", "diorito", "vilnos",
                "medaus", "plytų", "stiklo", "lapų", "žvyro", "molio")) {
            noun(material + "(?: bloką| blokus| blokų)?", material + " bloką", material + " blokus", material + " blokų");
        }
        for (String material : List.of("geležies", "aukso", "vario")) {
            noun(material + " luit(?:ą|us|ų)", material + " luitą", material + " luitus", material + " luitų");
        }
        for (String material : List.of("žalios jautienos", "žalios kiaulienos", "žalios vištienos", "žalios avienos",
                "jautienos", "kiaulienos", "vištienos", "bet kokios mėsos")) {
            noun(material + "(?: gabalėlį| gabalėlius| gabalėlių)?",
                    material + " gabalėlį", material + " gabalėlius", material + " gabalėlių");
        }
        noun("bet kokio maisto(?: produktą| produktus| produktų)?", "bet kokio maisto produktą", "bet kokio maisto produktus", "bet kokio maisto produktų");
        noun("maisto produkt(?:ą|us|ų)", "maisto produktą", "maisto produktus", "maisto produktų");
        noun("duon(?:ą|as|ų)|duonos(?: kepalą| kepalus| kepalų)?", "duonos kepalą", "duonos kepalus", "duonos kepalų");
        for (String material : List.of("cukraus", "parako", "medžio anglies")) {
            noun(material + "(?: vienetą| vienetus| vienetų)?", material + " vienetą", material + " vienetus", material + " vienetų");
        }
        noun("(?:lazurit(?:ą|us|ų|o))(?! rūd)(?: vienetą| vienetus| vienetų)?", "lazurito vienetą", "lazurito vienetus", "lazurito vienetų");
        noun("(?:raudonąsias dulkes|raudonųjų dulkių|raudonakmenio dulkių)(?: vienetą| vienetus| vienetų)?",
                "raudonųjų dulkių vienetą", "raudonųjų dulkių vienetus", "raudonųjų dulkių vienetų");
        noun("med(?:žių|žio) rąst(?:ą|us|ų)", "medžio rąstą", "medžių rąstus", "medžių rąstų");
        noun("medin(?:ę lentą|es lentas|ių lentų)", "medinę lentą", "medines lentas", "medinių lentų");
        noun("ąžuolin(?:ę lentą|es lentas|ių lentų)", "ąžuolinę lentą", "ąžuolines lentas", "ąžuolinių lentų");
        noun("(?:laiptus|laiptų)(?: bloką| blokus| blokų)?", "laiptų bloką", "laiptų blokus", "laiptų blokų");
        noun("(?:kopėčias|kopėčių)(?: bloką| blokus| blokų)?", "kopėčių bloką", "kopėčių blokus", "kopėčių blokų");
        noun("(?:duris|durų)(?: komplektą| komplektus| komplektų)?", "durų komplektą", "durų komplektus", "durų komplektų");
        noun("pieno kibir(?:ą|us|ų)", "pieno kibirą", "pieno kibirus", "pieno kibirų");
        noun("medaus buteliuk(?:ą|us|ų)", "medaus buteliuką", "medaus buteliukus", "medaus buteliukų");
        noun("kakavos pupel(?:ę|es|ių)", "kakavos pupelę", "kakavos pupeles", "kakavos pupelių");
        noun("auksin(?:ę morką|es morkas|ių morkų)", "auksinę morką", "auksines morkas", "auksinių morkų");
        noun("auksin(?:į obuolį|ius obuolius|ių obuolių)", "auksinį obuolį", "auksinius obuolius", "auksinių obuolių");
        noun("žvilgan(?:tį melionų griežinėlį|čius melionų griežinėlius|čių melionų griežinėlių)",
                "žvilgantį melionų griežinėlį", "žvilgančius melionų griežinėlius", "žvilgančių melionų griežinėlių");
        noun("paprast(?:ą eliksyrą|us eliksyrus|ų eliksyrų)", "paprastą eliksyrą", "paprastus eliksyrus", "paprastų eliksyrų");
        noun("sprogstam(?:ąjį eliksyrą|uosius eliksyrus|ųjų eliksyrų)", "sprogstamąjį eliksyrą", "sprogstamuosius eliksyrus", "sprogstamųjų eliksyrų");
        noun("fermentuot(?:ą vorų akį|as vorų akis|ų vorų akių)", "fermentuotą vorų akį", "fermentuotas vorų akis", "fermentuotų vorų akių");
        noun("vor(?:o akį|o akis|ų akis|ų akių)", "voro akį", "vorų akis", "vorų akių");
        noun("tropin(?:ę žuvį|es žuvis|ių žuvų)", "tropinę žuvį", "tropines žuvis", "tropinių žuvų");
        noun("žali(?:ą menkę|as menkes|ų menkių)", "žalią menkę", "žalias menkes", "žalių menkių");
        noun("žali(?:ą lašišą|as lašišas|ų lašišų)", "žalią lašišą", "žalias lašišas", "žalių lašišų");
        noun("įvair(?:ų lobį|ius lobius|ių lobių)", "įvairų lobį", "įvairius lobius", "įvairių lobių");
        noun("ūkio gyvūn(?:ą|us|ų)", "ūkio gyvūną", "ūkio gyvūnus", "ūkio gyvūnų");
        noun("vor(?:ą|us|ų)", "vorą", "vorus", "vorų");
        noun("zombi(?:į|us|ų)", "zombį", "zombius", "zombių");
        noun("skelet(?:ą|us|ų)", "skeletą", "skeletus", "skeletų");
        noun("enderman(?:ą|us|ų)", "endermaną", "endermanus", "endermanų");
        noun("creeper(?:į|ius|ių)", "creeperį", "creeperius", "creeperių");
        noun("ragan(?:ą|as|ų)", "raganą", "raganas", "raganų");
        noun("kalmar(?:ą|us|ų)", "kalmarą", "kalmarus", "kalmarų");
        noun("skenduol(?:į|ius|ių)", "skenduolį", "skenduolius", "skenduolių");
        noun("arkl(?:į|ius|ių)", "arklį", "arklius", "arklių");
        noun("višt(?:ą|as|ų)", "vištą", "vištas", "vištų");
        noun("av(?:į|is|ių)", "avį", "avis", "avių");
        noun("karv(?:ę|es|ių)", "karvę", "karves", "karvių");
        noun("kiaul(?:ę|es|ių)", "kiaulę", "kiaules", "kiaulių");
        noun("šun(?:į|is)|šunų", "šunį", "šunis", "šunų");
        noun("mork(?:ą|as|ų)", "morką", "morkas", "morkų");
        noun("bulv(?:ę|es|ių)", "bulvę", "bulves", "bulvių");
        noun("burokėl(?:į|ius|ių)", "burokėlį", "burokėlius", "burokėlių");
        noun("cukranendr(?:ę|es|ių)", "cukranendrę", "cukranendres", "cukranendrių");
        noun("melion(?:ą|us|ų)", "melioną", "melionus", "melionų");
        noun("od(?:ą|as|ų)", "odą", "odas", "odų");
        noun("kiaušin(?:į|ius|ių)", "kiaušinį", "kiaušinius", "kiaušinių");
        noun("kor(?:į|ius|ių)", "korį", "korius", "korių");
        noun("tort(?:ą|us|ų)", "tortą", "tortus", "tortų");
        noun("sausain(?:į|ius|ių)", "sausainį", "sausainius", "sausainių");
        noun("moliūgų pyrag(?:ą|us|ų)", "moliūgų pyragą", "moliūgų pyragus", "moliūgų pyragų");
        noun("žuv(?:į|is|ų)", "žuvį", "žuvis", "žuvų");
        noun("menk(?:ę|es|ių)", "menkę", "menkes", "menkių");
        noun("lašiš(?:ą|as|ų)", "lašišą", "lašišas", "lašišų");
        noun("pūsliažuv(?:ę|es|ių)", "pūsliažuvę", "pūsliažuves", "pūsliažuvių");
        noun("lelijų lap(?:ą|us|ų)", "lelijų lapą", "lelijų lapus", "lelijų lapų");
        noun("vardų žym(?:ą|as|ų)", "vardų žymą", "vardų žymas", "vardų žymų");
        noun("nautilų kriaukl(?:ę|es|ių)", "nautilo kriauklę", "nautilų kriaukles", "nautilų kriauklių");
        noun("lank(?:ą|us|ų)", "lanką", "lankus", "lankų");
        noun("valt(?:į|is)|valčių", "valtį", "valtis", "valčių");
        noun("mešker(?:ę|es|ių)", "meškerę", "meškeres", "meškerių");
        noun("plokšt(?:ę|es)|plokščių", "plokštę", "plokštes", "plokščių");
        noun("žibint(?:ą|us|ų)", "žibintą", "žibintus", "žibintų");
        noun("fakel(?:ą|us|ų)", "fakelą", "fakelus", "fakelų");
        noun("skryni(?:ą|as|ų)", "skrynią", "skrynias", "skrynių");
        noun("pagaliuk(?:ą|us|ų)", "pagaliuką", "pagaliukus", "pagaliukų");
        noun("lazd(?:ą|as|ų)", "lazdą", "lazdas", "lazdų");
        noun("dubenėl(?:į|ius|ių)", "dubenėlį", "dubenėlius", "dubenėlių");
        noun("popieriaus lap(?:ą|us|ų)", "popieriaus lapą", "popieriaus lapus", "popieriaus lapų");
        noun("plyt(?:ą|as|ų)", "plytą", "plytas", "plytų");
        noun("tvor(?:ą|as|ų)", "tvorą", "tvoras", "tvorų");
        noun("darbastal(?:į|ius|ių)", "darbastalį", "darbastalius", "darbastalių");
        noun("krosn(?:į|is|ių)", "krosnį", "krosnis", "krosnių");
        noun("daikt(?:ą|us|ų)", "daiktą", "daiktus", "daiktų");
        noun("eliksyr(?:ą|us|ų)", "eliksyrą", "eliksyrus", "eliksyrų");
        noun("sandor(?:į|ius|ių)", "sandorį", "sandorius", "sandorių");
        noun("smaragd(?:ą|us|ų)", "smaragdą", "smaragdus", "smaragdų");
        noun("knyg(?:ą|as|ų)", "knygą", "knygas", "knygų");
        noun("enderio perl(?:ą|us|ų)", "enderio perlą", "enderio perlus", "enderio perlų");
        noun("gėl(?:ę|es|ių)", "gėlę", "gėles", "gėlių");
    }

    private MissionText() {}

    static String correct(String text) {
        for (String[] replacement : REPLACEMENTS) text = text.replace(replacement[0], replacement[1]);
        text = text.replaceAll("Išgriauti (\\d+) gėles", "Nuskinti $1 gėles")
                .replaceAll("Pakeisti (\\d+) ((?:geležies|aukso) luitų)", "Paversti $1 $2")
                .replaceAll("Atlikti (\\d+) (sandorių|sandorius)", "Sudaryti $1 $2")
                .replaceAll("Iškepti (\\d+) (smėlio)", "Išlydyti $1 $2")
                .replaceAll("Iškepti (\\d+) (skaldyto akmens|akmens)", "Išdegti $1 $2")
                .replaceAll("Išlydyti (\\d+) plytas", "Išdegti $1 plytas")
                .replaceAll("Išlydyti (\\d+) medžio anglies", "Pagaminti $1 medžio anglies");
        for (Map.Entry<Pattern, String[]> entry : COUNTED_NOUNS.entrySet()) {
            String[] forms = entry.getValue();
            text = entry.getKey().matcher(text).replaceAll(match -> {
                String number = match.group(1);
                int lastTwo = Integer.parseInt(number.substring(Math.max(0, number.length() - 2)));
                int last = lastTwo % 10;
                int form = last == 0 || lastTwo >= 11 && lastTwo <= 19 ? 2 : last == 1 ? 0 : 1;
                return Matcher.quoteReplacement(number + " " + forms[form]);
            });
        }
        return text;
    }

    private static void noun(String aliases, String singular, String plural, String genitive) {
        COUNTED_NOUNS.put(Pattern.compile("(?<![\\p{L}\\p{N}_])(\\d+)\\s+(?:" + aliases
                        + ")(?=$|\\s*[.,;:!?]|\\s+(?:į|su|grynuoliais|pirkiniams|arba)(?=\\s|$))"),
                new String[]{singular, plural, genitive});
    }
}