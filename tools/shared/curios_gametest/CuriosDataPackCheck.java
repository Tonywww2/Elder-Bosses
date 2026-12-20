import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Checks appended equipment tags and the single dedicated great-rune slot, without a world. */
public final class CuriosDataPackCheck {
    private static final Path DATA=Path.of("src/main/resources/data");
    private static int checks;
    private static void check(boolean value,String message) {
        checks++;
        if(!value) throw new AssertionError(message);
    }
    private static JsonObject read(String path) throws Exception {
        return JsonParser.parseString(Files.readString(DATA.resolve(path))).getAsJsonObject();
    }
    public static void main(String[] args) throws Exception {
        Set<String> resources=new HashSet<>();
        try(var files=Files.walk(DATA)) {
            for(var file:files.filter(Files::isRegularFile).toList()) {
                String path=DATA.relativize(file).toString().replace('\\','/');
                if(path.startsWith("curios/") || path.contains("/curios/")) {
                    check(path.matches("curios/tags/(item|items)/(head|charm|great_rune)\\.json")
                            || path.equals("elder_bosses/curios/slots/great_rune.json")
                            || path.equals("elder_bosses/curios/entities/great_rune_players.json"),"Unexpected Curios data: "+path);
                    resources.add(path);
                }
            }
        }
        check(resources.equals(Set.of("curios/tags/item/head.json","curios/tags/item/charm.json",
                "curios/tags/items/head.json","curios/tags/items/charm.json",
                "curios/tags/item/great_rune.json","curios/tags/items/great_rune.json",
                "elder_bosses/curios/slots/great_rune.json","elder_bosses/curios/entities/great_rune_players.json")),"Both versions ship the expected tags and dedicated slot");
        Map<String,Set<String>> equipment=Map.of(
                "great_rune",Set.of("elder_bosses:great_rune_arc"),
                "head",Set.of("elder_bosses:circlet_of_fading_light","elder_bosses:unalloyed_winged_helm"),
                "charm",Set.of("elder_bosses:golden_needle","elder_bosses:consecrated_prosthetic_blade",
                        "elder_bosses:young_lion_greatsword","elder_bosses:putrescence_cleaver"));
        for(String slot:equipment.keySet()) {
            for(String directory:Set.of("item","items")) {
                var tag=read("curios/tags/"+directory+"/"+slot+".json");
                check(tag.keySet().equals(Set.of("replace","values")),"Tags only specify append behavior and items: "+directory+"/"+slot);
                check(!tag.get("replace").getAsBoolean(),"Foreign item tags remain present: "+directory+"/"+slot);
                Set<String> items=new HashSet<>();
                for(var item:tag.getAsJsonArray("values")) items.add(item.getAsString());
                check(items.equals(equipment.get(slot)),"Tags contain exactly this slot's equipment: "+directory+"/"+slot);
                check(items.size()==tag.getAsJsonArray("values").size(),"No duplicate tag entries: "+directory+"/"+slot);
            }
            check(read("curios/tags/item/"+slot+".json").equals(read("curios/tags/items/"+slot+".json")),"Both versions agree: "+slot);
        }
        var special=read("elder_bosses/curios/slots/great_rune.json");
        check(special.get("size").getAsInt()==1 && special.get("operation").getAsString().equals("SET"),"Special slot has exactly one functional position");
        check(!special.get("add_cosmetic").getAsBoolean(),"No extra cosmetic special slot");
        var players=read("elder_bosses/curios/entities/great_rune_players.json");
        check(players.getAsJsonArray("slots").size()==1 && players.getAsJsonArray("slots").get(0).getAsString().equals("great_rune"),"Only the new special slot is assigned");
        check(players.getAsJsonArray("entities").size()==1 && players.getAsJsonArray("entities").get(0).getAsString().equals("minecraft:player"),"Special slot assigned to players");
        System.out.println("Curios datapack checks passed: "+checks+"; one special slot; no world launched.");
    }
}
