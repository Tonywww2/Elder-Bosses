import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.google.gson.GsonBuilder;
import com.tonywww.elder_bosses.combat.damage.DamageFormula;
import com.tonywww.elder_bosses.combat.mounted.MountedDamage;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import com.tonywww.elder_bosses.combat.mounted.MountedRanges;
import com.tonywww.elder_bosses.combat.mounted.MountedResistance;
import com.tonywww.elder_bosses.combat.targeting.CreatureCombatMode;
import com.tonywww.elder_bosses.item.EquipmentSettings;
import com.tonywww.elder_bosses.network.NetworkLimits;
import com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig;
import com.tonywww.elder_bosses.platforms.config.MountedBaseAttributes;
import com.tonywww.elder_bosses.platforms.config.MountedTrialSettings;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Inspect the real registered spec without reading a game config or starting a world. */
public final class ConfigPresentationCheck {
    private static Object invoke(Object object,String method) throws Exception {
        return object.getClass().getMethod(method).invoke(object);
    }
    private static Object plain(Object value) {
        if(value instanceof UnmodifiableConfig config) {
            var out=new LinkedHashMap<String,Object>();for(var e:config.entrySet()) out.put(e.getKey(),plain(e.getValue()));return out;
        }
        if(value instanceof List<?> list) return list.stream().map(ConfigPresentationCheck::plain).toList();
        return value;
    }
    private static void collect(UnmodifiableConfig config,String prefix,List<Map<String,Object>> rows) throws Exception {
        for(var entry:config.entrySet()) {
            String key=prefix+entry.getKey();Object value=entry.getValue();
            if(value instanceof UnmodifiableConfig child) {collect(child,key+".",rows);continue;}
            var row=new LinkedHashMap<String,Object>();row.put("path",key);row.put("default",plain(invoke(value,"getDefault")));
            row.put("comment",invoke(value,"getComment"));row.put("translation_key",invoke(value,"getTranslationKey"));
            Object range=invoke(value,"getRange");if(range!=null) row.put("range",range.toString());
            rows.add(row);
        }
    }
    private static void expectValidation(Object spec,String path,Object value,boolean valid) throws Exception {
        Object valueSpec=((UnmodifiableConfig)invoke(spec,"getSpec")).getRaw(path);
        boolean actual=(Boolean)valueSpec.getClass().getMethod("test",Object.class).invoke(valueSpec,value);
        if(actual!=valid) throw new AssertionError("Compound validation changed: "+path+" for "+value);
    }
    private static void loadMemoryConfig(Object spec,com.electronwill.nightconfig.core.CommentedConfig config) throws Exception {
        if(spec.getClass().getName().startsWith("net.minecraftforge.")) {
            spec.getClass().getMethod("setConfig",com.electronwill.nightconfig.core.CommentedConfig.class).invoke(spec,config);
        } else {
            Class<?> loaded=Class.forName("net.neoforged.fml.config.IConfigSpec$ILoadedConfig");
            var constructor=Class.forName("net.neoforged.fml.config.LoadedConfig").getDeclaredConstructor(
                    com.electronwill.nightconfig.core.CommentedConfig.class,Path.class,Class.forName("net.neoforged.fml.config.ModConfig"));
            constructor.setAccessible(true);
            Object memory=constructor.newInstance(config,null,null);
            spec.getClass().getMethod("acceptConfig",loaded).invoke(spec,memory);
        }
    }
    private static void checkComponentTimings(Object spec,List<Map<String,Object>> rows) throws Exception {
        var timings=rows.stream().filter(row->((String)row.get("path")).startsWith("malenia.skills.")
                && ((String)row.get("path")).contains(".components.")).toList();
        for(var row:timings) {
            String path=(String)row.get("path");var defaults=(List<?>)row.get("default");
            expectValidation(spec,path,defaults,true);
            expectValidation(spec,path,defaults.subList(0,defaults.size()-1),false);
            var extra=new ArrayList<Object>(defaults);extra.add(defaults.get(0));
            expectValidation(spec,path,extra,false);
            var negative=new ArrayList<Object>(defaults);negative.set(0,-1);
            expectValidation(spec,path,negative,false);
        }
        var config=com.electronwill.nightconfig.core.CommentedConfig.inMemory();
        spec.getClass().getMethod("correct",com.electronwill.nightconfig.core.CommentedConfig.class).invoke(spec,config);
        // Malformed lengths from the crash report must be rejected by the current spec before an encounter.
        String prefix="malenia.skills.scarlet_phantoms.components.";
        config.set(prefix+"windup_ticks",List.of(36,0,0,0,0,0));
        config.set(prefix+"active_ticks",List.of(8,8,8,8,8,32));
        config.set(prefix+"recovery_ticks",List.of(0,0,0,0,0,38));
        config.set("malenia.skills.single_slash.damage.flat",4.5);
        spec.getClass().getMethod("correct",com.electronwill.nightconfig.core.CommentedConfig.class).invoke(spec,config);
        for(var row:timings) {
            String path=(String)row.get("path");
            if(!row.get("default").equals(config.get(path))) throw new AssertionError("Malformed timing was not corrected: "+path);
        }
        loadMemoryConfig(spec,config);
        Object values=Class.forName("com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig").getField("VALUES").get(null);
        var snapshot=(com.tonywww.elder_bosses.boss.malenia.config.MaleniaSkillConfigSnapshot)invoke(values,"maleniaSkillSnapshot");
        var action=com.tonywww.elder_bosses.boss.malenia.domain.MaleniaActionId.SCARLET_PHANTOMS;
        if(snapshot.tuning(action).componentStages().size()!=5 || snapshot.scarletPhantoms().phantomCount()!=4)
            throw new AssertionError("Encounter did not receive the current phantom contract");
        if(snapshot.singleSlash().damage().flat()!=4.5) throw new AssertionError("Correction changed an unrelated valid setting");
        config.set(prefix+"active_ticks",List.of(9,9,9,9,13));
        spec.getClass().getMethod("afterReload").invoke(spec);
        var edited=(com.tonywww.elder_bosses.boss.malenia.config.MaleniaSkillConfigSnapshot)invoke(values,"maleniaSkillSnapshot");
        if(!edited.tuning(action).componentStages().stream().map(stage->stage.activeTicks()).toList().equals(List.of(9,9,9,9,13)))
            throw new AssertionError("Valid current timing edits were lost");
        System.out.println("Fixed component timing validation and encounter snapshot passed: "+timings.size()+" lists.");
    }
    private static void checkMountedTrial(Object spec,List<Map<String,Object>> rows) throws Exception {
        var values=ElderBossesCommonConfig.VALUES;
        var attacks=new java.util.EnumMap<MountedDamage,DamageFormula>(MountedDamage.class);
        for(var attack:MountedDamage.values()) attacks.put(attack,attack.defaults());
        attacks.put(MountedDamage.RUSH_THROW,new DamageFormula(2,0.82));
        attacks.put(MountedDamage.STOMP,new DamageFormula(2,0.83));
        attacks.put(MountedDamage.PUNISH,new DamageFormula(3,1.05));
        var resistances=new java.util.EnumMap<MountedResistance,Double>(Map.of(MountedResistance.PHYSICAL,0.8,MountedResistance.PIERCE,0.6,
                MountedResistance.MAGIC,0.8,MountedResistance.FIRE,1.0,MountedResistance.LIGHTNING,1.0,MountedResistance.HOLY,1.2,
                MountedResistance.BLEED_TRIGGER,0.0,MountedResistance.FROST_TRIGGER,0.0));
        var defaults=new MountedTrialSettings(CreatureCombatMode.DISABLED,0.1,60,true,0.2,50,80,40,0.25,0.65,1.0,0.30,300,480,
                180,260,145,70,105,105,130,74,76,145,170,35,220,100,true,100,34,40,22,200,60,3,60,100,
                MountedRanges.DEFAULTS,attacks,0.45,4,resistances);
        if(!values.mountedTrial().equals(defaults)) throw new AssertionError("Mounted trial defaults before load");
        String prefix="mounted_trial.";
        var fields=rows.stream().filter(row->((String)row.get("path")).startsWith(prefix)).toList();
        var dimensions=MountedRanges.Key.values();
        int scalarFields=MountedTrialSettings.class.getRecordComponents().length-3;
        if(fields.size()!=scalarFields+MountedBaseAttributes.class.getRecordComponents().length+dimensions.length+attacks.size()*2+resistances.size())
            throw new AssertionError("Unexpected mounted trial setting count");
        for(String locale:List.of("en_us","zh_cn")) {
            var lang=com.google.gson.JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/elder_bosses/lang/"+locale+".json"))).getAsJsonObject();
            for(var field:fields) {
                String key="config.elder_bosses."+field.get("path");
                if(!key.equals(field.get("translation_key")) || !lang.has(key) || lang.get(key+".tooltip").getAsString().isBlank())
                    throw new AssertionError("Missing "+locale+" trial translation for "+key);
            }
        }
        for(String mode:List.of("disabled","retaliate","all_living"))
            expectValidation(spec,prefix+"creature_combat_mode",mode,true);
        expectValidation(spec,prefix+"creature_combat_mode","unknown",false);
        var minimums=new LinkedHashMap<>(Map.of("disengage_grace_ticks",0,"stagger_duration_ticks",11,"stagger_immunity_ticks",1,"stagger_rapid_window_ticks",1,
                "frost_decay_delay_ticks",0,"frost_decay_interval_ticks",1,"frost_slow_ticks",1,"frost_immunity_ticks",1));
        for(var move:List.of(Move.SPLIT,Move.PULSE,Move.RELAY,Move.UNDERTOW,Move.FAN,Move.SWEEP,Move.GLIDE,
                Move.SPIT,Move.SLAM,Move.COUNTER,Move.HOOK,Move.BREAKOUT,Move.WHIRL,Move.ORBIT,Move.RUSH_THROW,Move.STOMP)) {
            minimums.put(move.name().toLowerCase(java.util.Locale.ROOT)+"_cooldown_ticks",MountedPattern.duration(move));
        }
        for(var entry:minimums.entrySet()) {
            expectValidation(spec,prefix+entry.getKey(),entry.getValue(),true);
            expectValidation(spec,prefix+entry.getKey(),entry.getValue()-1,false);
            expectValidation(spec,prefix+entry.getKey(),NetworkLimits.MAX_TICKS,true);
            expectValidation(spec,prefix+entry.getKey(),NetworkLimits.MAX_TICKS+1,false);
        }
        expectValidation(spec,prefix+"frost_enabled",false,true);
        expectValidation(spec,prefix+"frost_enabled","invalid",false);
        var frost=Map.of("frost_threshold",135,"pulse_frost",0,"undertow_frost",55,"fan_frost",15,
                "frost_decay_per_interval",12);
        for(String key:frost.keySet()) {
            int minimum=key.equals("frost_threshold")?1:0;
            expectValidation(spec,prefix+key,minimum,true);
            expectValidation(spec,prefix+key,minimum-1,false);
            expectValidation(spec,prefix+key,10_000,true);
            expectValidation(spec,prefix+key,10_001,false);
        }
        for(String key:List.of("stagger_capacity_health_ratio","phase_health_ratio")) {
            expectValidation(spec,prefix+key,0.0,false);
            expectValidation(spec,prefix+key,1.01,false);
        }
        for(double tier:List.of(0.0,0.001,0.999,1.0)) expectValidation(spec,prefix+"stagger_rapid_fraction",tier,tier>0 && tier<1);
        expectValidation(spec,prefix+"damage_multiplier",-0.1,false);
        for(double chance:List.of(-0.01,0.0,1.0,1.01)) expectValidation(spec,prefix+"magic_chance",chance,chance>=0 && chance<=1);
        for(var attack:MountedDamage.values()) {
            String path=prefix+"damage."+attack.key()+".";
            for(var limit:Map.of("flat",1_000_000.0,"attack_ratio",10.0).entrySet()) {
                expectValidation(spec,path+limit.getKey(),-0.01,false);
                expectValidation(spec,path+limit.getKey(),0.0,true);
                expectValidation(spec,path+limit.getKey(),limit.getValue(),true);
                expectValidation(spec,path+limit.getKey(),limit.getValue()+0.01,false);
            }
        }
        expectValidation(spec,prefix+"creature_target_weight",1.1,false);
        String extraHealth=prefix+"multiplayer.health_per_extra_player",scaledPlayers=prefix+"multiplayer.max_scaled_players";
        for(double bonus:List.of(-0.01,0.0,10.0,10.01)) expectValidation(spec,extraHealth,bonus,bonus>=0 && bonus<=10);
        for(int count:List.of(0,1,16,17)) expectValidation(spec,scaledPlayers,count,count>=1 && count<=16);
        for(var family:MountedResistance.values()) for(double multiplier:List.of(-0.01,0.0,100.0,100.01))
            expectValidation(spec,prefix+"resistance."+family.key(),multiplier,multiplier>=0 && multiplier<=100);
        var config=com.electronwill.nightconfig.core.CommentedConfig.inMemory();
        var base=new MountedBaseAttributes(1100,18,0.62,128,0.85,16,8);
        if(!MountedBaseAttributes.read(config).equals(base)) throw new AssertionError("Missing mounted attribute defaults");
        spec.getClass().getMethod("correct",com.electronwill.nightconfig.core.CommentedConfig.class).invoke(spec,config);
        if(!MountedBaseAttributes.read(config).equals(base)) throw new AssertionError("Mounted attribute defaults differ from registration");
        loadMemoryConfig(spec,config);
        if(!values.mountedTrial().equals(defaults)) throw new AssertionError("Mounted trial registered defaults");
        record Attribute(String key,double min,double max,double changed) {}
        for(var attr:List.of(new Attribute("base_health",1,1_000_000,1700.5),new Attribute("attack_damage",0,2048,25.0),
                new Attribute("movement_speed",0,4,0.42),new Attribute("follow_range",1,2048,85),
                new Attribute("knockback_resistance",0,1,0.75),new Attribute("armor",0,30,14),
                new Attribute("armor_toughness",0,20,7))) {
            String path=prefix+"attributes."+attr.key();
            expectValidation(spec,path,attr.min(),true);
            expectValidation(spec,path,attr.min()-0.01,false);
            expectValidation(spec,path,attr.max(),true);
            expectValidation(spec,path,attr.max()+0.01,false);
            config.set(path,attr.changed());
        }
        if(!MountedBaseAttributes.read(config).equals(new MountedBaseAttributes(1700.5,25,0.42,85,0.75,14,7)))
            throw new AssertionError("Configured registration attributes lost");
        var hitboxes=MountedRanges.read(k->k.min()+(k.max()-k.min())*(k.ordinal()+1.0)/(dimensions.length+1.0));
        for(var key:dimensions) {
            String path=prefix+"hitboxes."+key.key();
            expectValidation(spec,path,key.min(),true);
            expectValidation(spec,path,key.min()-0.01,false);
            expectValidation(spec,path,key.max(),true);
            expectValidation(spec,path,key.max()+0.01,false);
            config.set(path,hitboxes.get(key));
        }
        config.set(prefix+"creature_combat_mode","retaliate");
        config.set(prefix+"creature_target_weight",0.5);
        config.set(prefix+"unload_resets_fight",false);
        config.set(prefix+"stagger_capacity_health_ratio",0.25);
        config.set(prefix+"stagger_rapid_fraction",0.3);
        config.set(prefix+"phase_health_ratio",0.4);
        config.set(prefix+"damage_multiplier",0.0);
        config.set(prefix+"magic_chance",0.8);
        for(var attack:MountedDamage.values()) {
            var custom=new DamageFormula(attack.ordinal()+0.5,attack.ordinal()*0.1);
            String path=prefix+"damage."+attack.key()+".";
            config.set(path+"flat",custom.flat());
            config.set(path+"attack_ratio",custom.attackRatio());
            attacks.put(attack,custom);
        }
        config.set(extraHealth,0.3);config.set(scaledPlayers,6);
        for(var family:MountedResistance.values()) {
            resistances.put(family,0.25+family.ordinal()*0.5);
            config.set(prefix+"resistance."+family.key(),resistances.get(family));
        }
        config.set(prefix+"frost_enabled",false);
        for(var entry:frost.entrySet()) config.set(prefix+entry.getKey(),entry.getValue());
        for(var entry:minimums.entrySet()) config.set(prefix+entry.getKey(),entry.getValue());
        spec.getClass().getMethod("afterReload").invoke(spec);
        var edited=new MountedTrialSettings(CreatureCombatMode.RETALIATE,0.5,0,false,0.25,11,1,1,0.3,0.4,0.0,0.8,136,150,94,
                124,84,36,50,42,53,32,36,48,87,20,70,48,false,135,0,55,15,0,1,12,1,1,hitboxes,attacks,0.3,6,resistances);
        var current=values.mountedTrial();
        if(!current.equals(edited)) throw new AssertionError("Mounted trial settings lost on reload");
        for(var key:dimensions) {
            if(current.hitboxes().get(key)!=hitboxes.get(key) || defaults.hitboxes().get(key)!=key.defaultValue())
                throw new AssertionError("Incorrect mounted hitbox snapshot for "+key);
        }
        var opener=current.hitboxes().strike(Move.CRUSH,0);
        var slam=current.hitboxes().strike(Move.CRUSH,18);
        if(opener==null || !opener.sector() || opener.start()!=14 || opener.end()!=18 || opener.segment()!=0
                || opener.radius()!=hitboxes.get(MountedRanges.Key.SWEEP_RADIUS)
                || opener.halfAngle()!=Math.toRadians(hitboxes.get(MountedRanges.Key.SWEEP_HALF_ANGLE))
                || slam==null || !slam.line() || slam.start()!=32 || slam.end()!=36 || slam.segment()!=1
                || slam.radius()!=hitboxes.get(MountedRanges.Key.CRUSH_RADIUS)
                || slam.reach()!=hitboxes.get(MountedRanges.Key.CRUSH_REACH)
                || current.hitboxes().strike(Move.CRUSH,36)!=null)
            throw new AssertionError("Incorrect delayed crush warning windows or configured hitboxes");
        if(opener.damage()!=MountedDamage.CRUSH || slam.damage()!=MountedDamage.CRUSH
                || opener.damage().segmentShare(opener.segment())!=0.4 || slam.damage().segmentShare(slam.segment())!=0.6)
            throw new AssertionError("Delayed crush must split its damage formula between both hits");
        for(var attack:MountedDamage.values()) {
            if(!current.damage(attack).equals(attacks.get(attack)) || !defaults.damage(attack).equals(attack.defaults()))
                throw new AssertionError("Incorrect damage snapshot for "+attack);
        }
        System.out.println("Mounted trial registration attributes, "+dimensions.length+" hitbox settings, damage, resistances, player scaling, translations, limits and in-memory reload passed.");
    }
    private static void checkCreatureCombat(Object spec,List<Map<String,Object>> rows) throws Exception {
        String malenia="malenia.targeting.creature_combat_mode";
        String consort="promised_consort.targeting.creature_combat_mode";
        var modes=List.of("disabled","retaliate","all_living");
        for(String key:List.of(malenia,consort,"mounted_trial.creature_combat_mode")) {
            var row=rows.stream().filter(r->key.equals(r.get("path"))).findFirst().orElseThrow();
            if(!"disabled".equals(row.get("default"))) throw new AssertionError("Creature combat must be opt-in: "+key);
            for(String mode:modes) expectValidation(spec,key,mode,true);
            for(Object invalid:List.of(true,1,"unknown")) expectValidation(spec,key,invalid,false);
        }
        String maleniaGrace="malenia.arena.leash_grace_ticks";
        String consortGrace="promised_consort.encounter.disengage_grace_ticks";
        String mountedGrace="mounted_trial.disengage_grace_ticks";
        for(String key:List.of(maleniaGrace,consortGrace,mountedGrace)) {
            var row=rows.stream().filter(r->key.equals(r.get("path"))).findFirst().orElseThrow();
            if(!Integer.valueOf(60).equals(row.get("default"))) throw new AssertionError("Expected 60 ticks: "+key);
            expectValidation(spec,key,0,true);
            expectValidation(spec,key,-1,false);
            expectValidation(spec,key,NetworkLimits.MAX_TICKS,true);
            expectValidation(spec,key,NetworkLimits.MAX_TICKS+1,false);
        }
        var config=com.electronwill.nightconfig.core.CommentedConfig.inMemory();
        spec.getClass().getMethod("correct",com.electronwill.nightconfig.core.CommentedConfig.class).invoke(spec,config);
        loadMemoryConfig(spec,config);
        var values=com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig.VALUES;
        config.set(maleniaGrace,0);
        config.set(consortGrace,20);
        config.set(mountedGrace,40);
        spec.getClass().getMethod("afterReload").invoke(spec);
        if(values.maleniaArena().leashGraceTicks()!=0 || values.promisedConsortCombatSnapshot().encounter().disengageGraceTicks()!=20
                || values.mountedTrial().disengageGraceTicks()!=40) throw new AssertionError("Disengagement timers must reload independently");
        for(String first:modes) for(String second:modes) {
            boolean roster=!first.equals("retaliate");
            config.set(malenia,first);
            config.set(consort,second);
            config.set("promised_consort.encounter.roster_enabled",roster);
            spec.getClass().getMethod("afterReload").invoke(spec);
            var a=values.maleniaCombatSnapshot().targeting().creatureCombatMode();
            var b=values.promisedConsortCombatSnapshot();
            if(!a.name().equalsIgnoreCase(first) || !b.targeting().creatureCombatMode().name().equalsIgnoreCase(second)
                    || b.encounter().rosterEnabled()!=roster) throw new AssertionError("Creature modes must reload independently");
        }
        System.out.println("Creature combat defaults, validation, independent disengagement timers, modes and roster reload passed.");
    }
    private static void checkMeteorInvulnerability(Object spec,List<Map<String,Object>> rows) throws Exception {
        String path="promised_consort.meteor.invulnerable";
        var row=rows.stream().filter(value->path.equals(value.get("path"))).findFirst().orElseThrow();
        if(!Boolean.TRUE.equals(row.get("default"))) throw new AssertionError("Meteor protection must default to enabled");
        expectValidation(spec,path,true,true);
        expectValidation(spec,path,false,true);
        expectValidation(spec,path,"invalid",false);
        var config=com.electronwill.nightconfig.core.CommentedConfig.inMemory();
        spec.getClass().getMethod("correct",com.electronwill.nightconfig.core.CommentedConfig.class).invoke(spec,config);
        loadMemoryConfig(spec,config);
        Object values=Class.forName("com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig").getField("VALUES").get(null);
        var initial=(com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortCombatConfigSnapshot)invoke(values,"promisedConsortCombatSnapshot");
        if(!initial.meteor().invulnerable()) throw new AssertionError("Default did not reach encounter snapshot");
        var skills=(com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSkillConfigSnapshot)invoke(values,"promisedConsortSkillSnapshot");
        for(boolean enabled:List.of(false,true)) {
            config.set(path,enabled);
            spec.getClass().getMethod("afterReload").invoke(spec);
            var edited=(com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortCombatConfigSnapshot)invoke(values,"promisedConsortCombatSnapshot");
            if(edited.meteor().invulnerable()!=enabled) throw new AssertionError("Meteor toggle did not reach new snapshot");

        }
        // Columns: pending threshold, executing meteor, configured protection, expected protection.
        boolean[][] cases={
            {false,false,false,false},{false,false,true,false},
            {false,true,false,false},{false,true,true,true},
            {true,false,false,true},{true,false,true,true},
            {true,true,false,true},{true,true,true,true}
        };
        for(var state:cases) {
            if(com.tonywww.elder_bosses.boss.promisedconsort.execution.PromisedConsortPhaseGate.meteorProtectionActive(
                    state[0],state[1],state[2])!=state[3]) throw new AssertionError("Meteor protection policy changed");
        }
        for(String locale:List.of("en_us","zh_cn")) {
            var lang=com.google.gson.JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/elder_bosses/lang/"+locale+".json"))).getAsJsonObject();
            String key="config.elder_bosses."+path;
            if(!key.equals(row.get("translation_key")) || !lang.has(key) || !lang.has(key+".tooltip"))
                throw new AssertionError("Missing meteor toggle translation: "+locale);
        }
        System.out.println("Meteor invulnerability defaults, live configuration toggle and protection policy passed.");
    }
    private static void checkMaleniaDeflection(Object spec,List<Map<String,Object>> rows) throws Exception {
        String path="malenia.targeting.ranged_deflect_distance";
        var row=rows.stream().filter(r->path.equals(r.get("path"))).findFirst().orElseThrow();
        if(!row.get("default").equals(18.0)) throw new AssertionError("Deflection default must be18 blocks");
        for(Object invalid:List.of(0.0,-1.0,1024.1,Double.NaN,Double.POSITIVE_INFINITY,"bad"))
            expectValidation(spec,path,invalid,false);
        for(Object valid:List.of(0.1,18.0,1024.0)) expectValidation(spec,path,valid,true);
        var config=com.electronwill.nightconfig.core.CommentedConfig.inMemory();
        spec.getClass().getMethod("correct",com.electronwill.nightconfig.core.CommentedConfig.class).invoke(spec,config);
        loadMemoryConfig(spec,config);
        var values=com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig.VALUES;
        if(values.maleniaCombatSnapshot().targeting().rangedDeflectDistance()!=18.0)
            throw new AssertionError("Deflection default did not reach combat snapshot");
        for(double limit:List.of(4.5,16.0,18.0)) {
            config.set(path,limit);
            spec.getClass().getMethod("afterReload").invoke(spec);
            double configured=values.maleniaCombatSnapshot().targeting().rangedDeflectDistance();
            if(configured!=limit) throw new AssertionError("Deflection config reload ignored");
            for(double distance:List.of(-1.0,0.0,Math.nextDown(limit*limit),limit*limit,limit*limit+1)) {
                for(boolean projectile:List.of(false,true)) for(boolean excluded:List.of(false,true)) {
                    boolean actual=com.tonywww.elder_bosses.boss.malenia.server.MaleniaPassiveDefense.ranged(
                            projectile,excluded,distance,configured);
                    if(actual!=(!excluded && (projectile || distance>=limit*limit)))
                        throw new AssertionError("Deflection threshold or projectile/exclusion behavior changed");
                }
            }
        }
        for(String locale:List.of("en_us","zh_cn")) {
            var lang=com.google.gson.JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/elder_bosses/lang/"+locale+".json"))).getAsJsonObject();
            String key="config.elder_bosses."+path;
            if(!key.equals(row.get("translation_key")) || !lang.has(key) || !lang.has(key+".tooltip"))
                throw new AssertionError("Missing deflection translation: "+locale);
        }
        System.out.println("Malenia deflection defaults, range validation, config reload, threshold boundaries and translations passed.");
    }

    private static void checkOrdinaryDamageDefaults(Object spec,List<Map<String,Object>> rows) throws Exception {
        var defaults=new java.util.HashMap<String,Object>();
        for(var row:rows) defaults.put((String)row.get("path"),row.get("default"));
        java.util.function.ToDoubleFunction<String> number=path->((Number)defaults.get(path)).doubleValue();
        var source=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults();
        var originalRows=com.google.gson.JsonParser.parseString(Files.readString(Path.of(
                "src/main/resources/assets/elder_bosses/boss/promised_consort/source_runtime_contracts.json")))
                .getAsJsonObject().getAsJsonArray("attacks");
        var originalAttacks=new java.util.HashMap<Integer,com.google.gson.JsonObject>();
        for(var row:originalRows) originalAttacks.put(row.getAsJsonObject().get("id").getAsInt(),row.getAsJsonObject().getAsJsonObject("cells"));
        var mechanics=java.util.Set.of(5220280,5220281,5220282,5220440,5220441,5220442,5220850,5220851);
        String prefix="promised_consort.skills.attacks.";
        int consort=0,malenia=0;
        Double ordinaryScale=null;
        double maximumOrdinary=0;
        var ordinaryCoefficients=new java.util.HashSet<Double>();
        for(var row:rows) {
            String path=(String)row.get("path");
            if(path.startsWith(prefix) && path.endsWith(".attack_ratio")) {
                String attack=path.substring(prefix.length(),path.length()-".attack_ratio".length());
                int id=Integer.parseInt(attack.substring(1));
                String base=prefix+attack+".";
                double weight=0;
                for(String channel:List.of("atkPhys","atkMag","atkFire","atkThun","atkDark")) {
                    var original=originalAttacks.get(id);
                    double originalWeight=original.has(channel)?original.get(channel).getAsDouble():0;
                    if(number.applyAsDouble(base+channel)!=originalWeight)
                        throw new AssertionError("Original damage-channel weight changed: "+attack+" / "+channel);
                    weight+=number.applyAsDouble(base+channel);
                }
                double flat=number.applyAsDouble(base+"flat"),ratio=number.applyAsDouble(path);
                if(source.number("attacks."+attack+".attack_ratio")!=ratio || source.number("attacks."+attack+".flat")!=flat)
                    throw new AssertionError("Registered defaults differ from source definition: "+attack);
                if(mechanics.contains(id)) {
                    if(ratio!=1 || flat!=0) throw new AssertionError("Grab/starfall attack defaults changed: "+attack);
                    continue;
                }
                double effective=weight/100*ratio;
                if(effective>1.25+1e-9 || flat<0 || flat>6)
                    throw new AssertionError("Ordinary attack exceeds default balance: "+attack+" "+effective+" / flat "+flat);
                if(weight>0) {
                    if(ordinaryScale!=null && Math.abs(ordinaryScale-ratio)>1e-12)
                        throw new AssertionError("Original relative attack strength lost: "+attack);
                    ordinaryScale=ratio;
                    ordinaryCoefficients.add(effective);
                    maximumOrdinary=Math.max(maximumOrdinary,effective);
                }
                consort++;
            } else if(path.startsWith("malenia.skills.") && path.endsWith(".attack_ratio")
                    && !path.startsWith("malenia.skills.grab_impale.")) {
                if(number.applyAsDouble(path)>1.25) throw new AssertionError("Malenia ordinary attack exceeds 125%: "+path);
                malenia++;
            }
        }
        if(consort==0 || malenia==0) throw new AssertionError("Missing ordinary damage defaults");
        if(maximumOrdinary<1.24 || ordinaryCoefficients.size()<10)
            throw new AssertionError("Ordinary damage tiers were flattened or the strongest attack no longer approaches 125%");
        if(number.applyAsDouble("malenia.skills.scarlet_aeonia.explosion_damage.attack_ratio")!=1.25
                || number.applyAsDouble("malenia.skills.waterfowl_dance.slash_damage.attack_ratio")!=.30)
            throw new AssertionError("Malenia heavy/multihit balance changed");
        if(number.applyAsDouble("malenia.opening_sweep.damage.attack_ratio")!=4
                || number.applyAsDouble("malenia.opening_sweep.damage.flat")!=20
                || number.applyAsDouble("malenia.skills.grab_impale.impale_damage.attack_ratio")!=.95
                || number.applyAsDouble("malenia.skills.grab_impale.impale_damage.flat")!=6
                || number.applyAsDouble("malenia.scarlet_rot.damage.attack_ratio")!=.1
                || source.number("grab.damage.attack_ratio")!=2 || source.number("grab.damage.flat")!=20
                || source.number("bleed.health_ratio")!=.15 || source.number("bleed.flat")!=1)
            throw new AssertionError("Excluded opening/grab/status mechanics changed");
        // These are default balances, not caps on server owners' configuration.
        expectValidation(spec,prefix+"a5220100.attack_ratio",2.0,true);
        expectValidation(spec,"malenia.skills.single_slash.damage.attack_ratio",3.0,true);
        var config=com.electronwill.nightconfig.core.CommentedConfig.inMemory();
        spec.getClass().getMethod("correct",com.electronwill.nightconfig.core.CommentedConfig.class).invoke(spec,config);
        loadMemoryConfig(spec,config);
        config.set(prefix+"a5220100.attack_ratio",2.0);
        config.set("malenia.skills.single_slash.damage.attack_ratio",3.0);
        spec.getClass().getMethod("afterReload").invoke(spec);
        Object values=Class.forName("com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig").getField("VALUES").get(null);
        var edited=(com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot)invoke(values,"promisedConsortSourceSnapshot");
        var editedMalenia=(com.tonywww.elder_bosses.boss.malenia.config.MaleniaSkillConfigSnapshot)invoke(values,"maleniaSkillSnapshot");
        if(edited.number("attacks.a5220100.attack_ratio")!=2 || editedMalenia.singleSlash().damage().attackRatio()!=3)
            throw new AssertionError("Custom damage multiplier was clamped to the default balance");
        System.out.println("Ordinary damage defaults passed: Radahn "+consort+", Malenia "+malenia+"; excluded mechanics and custom multipliers preserved.");
    }

    public static void main(String[] args) throws Exception {
        Object spec=Class.forName("com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig").getField("SPEC").get(null);
        var rows=new ArrayList<Map<String,Object>>();collect((UnmodifiableConfig)invoke(spec,"getSpec"),"",rows);
        Files.writeString(Path.of(args[1]),new GsonBuilder().setPrettyPrinting().create().toJson(rows)+"\n",StandardCharsets.UTF_8);
        if(args[0].equals("--check-mounted-trial")) {
            checkMountedTrial(spec,rows);
            return;
        }
        if(args[0].equals("--check-creature-combat")) {
            checkCreatureCombat(spec,rows);
            return;
        }
        if(args[0].equals("--check-ordinary-damage-defaults")) {
            checkOrdinaryDamageDefaults(spec,rows);
            return;
        }
        if(args[0].equals("--check-consort-light-tuning")) {
            var config=com.electronwill.nightconfig.core.CommentedConfig.inMemory();
            spec.getClass().getMethod("correct",com.electronwill.nightconfig.core.CommentedConfig.class).invoke(spec,config);
            loadMemoryConfig(spec,config);
            Object values=Class.forName("com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig").getField("VALUES").get(null);
            var actual=(com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot)invoke(values,"promisedConsortSourceSnapshot");
            var defaults=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults();
            if(!actual.equals(defaults)) throw new AssertionError("Native main configuration differs from source defaults");
            if(actual.number("entries.act14.rain_tracking_chance")!=.1) throw new AssertionError("Default light rain tracking chance must be 10%");
            String path="promised_consort.skills.entries.light_of_miquella.rain_tracking_chance";
            for(double chance:List.of(0.0,.1,1.0)) {
                expectValidation(spec,path,chance,true);config.set(path,chance);
                spec.getClass().getMethod("afterReload").invoke(spec);
                actual=(com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot)invoke(values,"promisedConsortSourceSnapshot");
                if(actual.number("entries.act14.rain_tracking_chance")!=chance) throw new AssertionError("Tracking chance reload ignored");
            }
            for(double invalid:List.of(-.01,1.01,Double.NaN,Double.POSITIVE_INFINITY)) expectValidation(spec,path,invalid,false);
            System.out.println("Consort default schema, starfall/light defaults and live tracking chance passed.");
            return;
        }
        if(args[0].equals("--check-malenia-deflection")) {
            checkMaleniaDeflection(spec,rows);
            return;
        }
        if(args[0].equals("--check-live-boss-config")) {
            checkLiveBossConfig(spec);
            return;
        }
        if(args[0].equals("--check-meteor-invulnerability")) {
            checkMeteorInvulnerability(spec,rows);
            return;
        }
        if(args[0].equals("--check-boss-attributes")) {
            checkBossAttributes(spec);
            return;
        }
        if(args[0].equals("--check-arena-spawns")) {
            checkArenaSpawns(spec,rows);
            return;
        }
        if(args[0].equals("--check-component-timings")) {
            checkComponentTimings(spec,rows);
            return;
        }
        if(args[0].startsWith("--snapshot")) {
            var config=com.electronwill.nightconfig.core.CommentedConfig.inMemory();
            spec.getClass().getMethod("correct",com.electronwill.nightconfig.core.CommentedConfig.class).invoke(spec,config);
            loadMemoryConfig(spec,config);
            Object values=Class.forName("com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig").getField("VALUES").get(null);
            var snapshots=new LinkedHashMap<String,Object>();
            for(String method:List.of("maleniaCombatSnapshot","maleniaSkillSnapshot","promisedConsortCombatSnapshot","promisedConsortSourceSnapshot")) snapshots.put(method,invoke(values,method));
            Files.writeString(Path.of(args[1]),new GsonBuilder().serializeSpecialFloatingPointValues().setPrettyPrinting().create().toJson(snapshots)+"\n",StandardCharsets.UTF_8);
            if(args[0].equals("--snapshot-edit")) {
                config.set("malenia.skills.single_slash.damage.flat",4.5);
                config.set("malenia.skills.single_slash.damage.attack_ratio",0.25);
                config.set("promised_consort.stagger.distance_bands.stage1.max_distance",3.5);
                config.set("promised_consort.stagger.distance_bands.stage1.multiplier",0.6);
                spec.getClass().getMethod("afterReload").invoke(spec);
                Object damage=invoke(invoke(invoke(values,"maleniaSkillSnapshot"),"singleSlash"),"damage");
                if(!invoke(damage,"flat").equals(4.5) || !invoke(damage,"attackRatio").equals(0.25)) throw new AssertionError("Edited scalar formula did not reach skill snapshot");
                Object stagger=invoke(invoke(values,"promisedConsortCombatSnapshot"),"stagger");
                Object band=((List<?>)invoke(stagger,"distanceBands")).get(0);
                if(!invoke(band,"maximumDistance").equals(3.5) || !invoke(band,"multiplier").equals(0.6)) throw new AssertionError("Edited distance band did not reach combat snapshot");
            }
        }
        if(args[0].equals("--check")) {
            checkArenaSpawns(spec,rows);
            var json=com.google.gson.JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/elder_bosses/config/presentation.json"))).getAsJsonObject();
            var en=com.google.gson.JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/elder_bosses/lang/en_us.json"))).getAsJsonObject();
            var zh=com.google.gson.JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/elder_bosses/lang/zh_cn.json"))).getAsJsonObject();
            var baseline=com.google.gson.JsonParser.parseString(Files.readString(Path.of("tools/shared/config/registered_defaults.json"))).getAsJsonArray();
            var expected=new LinkedHashMap<String,com.google.gson.JsonObject>();
            for(var value:baseline) expected.put(value.getAsJsonObject().get("path").getAsString(),value.getAsJsonObject());
            if(rows.size()!=expected.size() || rows.size()!=json.getAsJsonObject("values").size()) throw new AssertionError("Registered config field count changed");
            for(String path:json.getAsJsonObject("fixed_values").keySet()) {
                if(((UnmodifiableConfig)invoke(spec,"getSpec")).getRaw(path)!=null) throw new AssertionError("Fixed implementation field is still editable: "+path);
            }
            for(var row:rows) {
                String path=(String)row.get("path"),key="config.elder_bosses."+path,comment=(String)row.get("comment");
                if(!key.equals(row.get("translation_key")) || !en.has(key) || !zh.has(key) || !en.has(key+".tooltip") || !zh.has(key+".tooltip")) throw new AssertionError("Missing translated value: "+path);
                if(comment==null || !comment.contains("English:") || !comment.contains("中文：")) throw new AssertionError("Missing bilingual TOML comment: "+path);
                if(!json.getAsJsonObject("values").has(path)) throw new AssertionError("Missing presentation metadata: "+path);
                var label=json.getAsJsonObject("values").getAsJsonObject(path);
                for(String language:List.of("zh_name","en_name","zh_help","en_help")) {
                    String text=label.get(language).getAsString();
                    if(text.contains("（") || text.contains("(") || text.contains("TAE") || text.contains("BulletParam") || text.contains("SpEffect")) throw new AssertionError("Verbose/source vocabulary remains: "+path);
                }
                Object defaultValue=row.get("default");
                if(defaultValue instanceof Map<?,?> || defaultValue instanceof List<?> list && list.stream().anyMatch(Map.class::isInstance)) throw new AssertionError("Configured cannot edit compound leaf: "+path);
                var original=expected.get(path);
                if(original==null || !new com.google.gson.Gson().toJsonTree(row.get("default")).equals(original.get("default"))) throw new AssertionError("Default changed: "+path);
                String range=(String)row.get("range");
                if(!java.util.Objects.equals(range,original.has("range")?original.get("range").getAsString():null)) throw new AssertionError("Range changed: "+path);
            }
            for(String group:json.getAsJsonObject("groups").keySet()) {
                String key="config.elder_bosses."+group;
                Object actual=spec.getClass().getMethod("getLevelTranslationKey",List.class).invoke(spec,List.of(group.split("\\.")));
                if(!key.equals(actual) || !en.has(key) || !zh.has(key) || !en.has(key+".tooltip") || !zh.has(key+".tooltip")) throw new AssertionError("Missing translated group: "+group);
            }
            for(Object invalid:List.of(-1.0,2049.0,Double.NaN,"bad")) expectValidation(spec,"malenia.skills.single_slash.damage.flat",invalid,false);
            for(Object valid:List.of(0.0,2048.0)) expectValidation(spec,"malenia.skills.single_slash.damage.flat",valid,true);
            expectValidation(spec,"malenia.skills.upward_combo.damage.stage1.attack_ratio",10.0,true);
            expectValidation(spec,"malenia.skills.upward_combo.damage.stage1.attack_ratio",11.0,false);
            for(String boss:List.of("malenia","promised_consort")) {
                String path=boss+".stagger.distance_bands.stage1.max_distance";
                expectValidation(spec,path,-1.0,true);expectValidation(spec,path,-0.5,false);expectValidation(spec,path,Double.POSITIVE_INFINITY,false);
            }
            expectValidation(spec,"malenia.stagger.distance_bands.stage1.max_distance",2049.0,false);
            expectValidation(spec,"promised_consort.stagger.distance_bands.stage1.max_distance",2049.0,true);
            // Write only to an isolated check directory, exercising the native comment correction.
            var config=com.electronwill.nightconfig.core.CommentedConfig.inMemory();
            spec.getClass().getMethod("correct",com.electronwill.nightconfig.core.CommentedConfig.class).invoke(spec,config);
            var writer=new java.io.StringWriter();new com.electronwill.nightconfig.toml.TomlWriter().write(config,writer);
            String toml=writer.toString();
            if(!toml.contains("中文：") || !toml.contains("English:")) throw new AssertionError("Native TOML writer omitted bilingual comments");
            Files.writeString(Path.of(args[1]+".toml"),toml,StandardCharsets.UTF_8);
            if(rows.stream().anyMatch(row->((String)row.get("path")).startsWith("promised_consort.rewards.")))
                throw new AssertionError("Rewards must be controlled by entity loot tables");
            loadMemoryConfig(spec,config);
            for(Object valid:List.of(0.0,1.0,2.0,16.0)) expectValidation(spec,"boss_music.volume",valid,true);
            for(Object invalid:List.of(-1.0,16.01,Double.NaN,Double.POSITIVE_INFINITY,"bad"))
                expectValidation(spec,"boss_music.volume",invalid,false);
            Object musicValues=Class.forName("com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig").getField("VALUES").get(null);
            var equipment=(com.tonywww.elder_bosses.item.EquipmentSettings)invoke(invoke(musicValues,"equipment"),"snapshot");
            if(!equipment.putrescence().equals(EquipmentSettings.DEFAULT.putrescence()))
                throw new AssertionError("Putrescence defaults did not reach equipment settings");
            if(!equipment.accessories().equals(com.tonywww.elder_bosses.item.AccessorySettings.DEFAULT))
                throw new AssertionError("Current accessory defaults did not reach equipment settings");
            var equipmentEdits=new LinkedHashMap<String,Object>();
            String needleHoly="equipment.curios.golden_needle.holy_resistance_bonus";
            String circletHoly="equipment.curios.circlet_of_fading_light.holy_resistance_bonus";
            if(equipment.needleHolyResistance()!=30.0) throw new AssertionError("Golden needle holy resistance default");
            if(equipment.accessories().circletHolyResistanceBonus()!=60.0) throw new AssertionError("Circlet holy resistance default");
            for(String bonus:List.of(needleHoly,circletHoly)) {
                expectValidation(spec,bonus,-0.01,false);
                expectValidation(spec,bonus,0.0,true);
                expectValidation(spec,bonus,1_000_000.0,true);
                expectValidation(spec,bonus,1_000_001.0,false);
            }
            equipmentEdits.put(needleHoly,42.5);
            String cleaverPrefix="equipment.curios.putrescence_cleaver.";
            String vortexPrefix="equipment.weapons.vortex_of_putrescence.";
            equipmentEdits.put(cleaverPrefix+"chop_damage_ratio",.8);
            equipmentEdits.put(cleaverPrefix+"chop_radius",4.25);
            equipmentEdits.put(cleaverPrefix+"chop_interval_ticks",7);
            equipmentEdits.put(cleaverPrefix+"cleaver_cooldown_ticks",140);
            equipmentEdits.put(vortexPrefix+"vortex_damage",15.0);
            equipmentEdits.put(vortexPrefix+"vortex_radius",9.5);
            equipmentEdits.put(vortexPrefix+"vortex_slow_ticks",0);
            equipmentEdits.put(vortexPrefix+"vortex_cooldown_ticks",160);
            expectValidation(spec,cleaverPrefix+"chop_damage_ratio",0.0,true);
            expectValidation(spec,cleaverPrefix+"chop_damage_ratio",10.01,false);
            expectValidation(spec,cleaverPrefix+"chop_radius",.99,false);
            expectValidation(spec,cleaverPrefix+"chop_radius",12.01,false);
            expectValidation(spec,cleaverPrefix+"chop_interval_ticks",0,false);
            expectValidation(spec,cleaverPrefix+"chop_interval_ticks",41,false);
            expectValidation(spec,cleaverPrefix+"cleaver_cooldown_ticks",0,false);
            expectValidation(spec,vortexPrefix+"vortex_radius",1.99,false);
            expectValidation(spec,vortexPrefix+"vortex_radius",12.01,false);
            expectValidation(spec,vortexPrefix+"vortex_slow_ticks",0,true);
            String bladePrefix="equipment.curios.consecrated_prosthetic_blade.";
            equipmentEdits.put(bladePrefix+"attack_speed_bonus",.25);
            equipmentEdits.put(bladePrefix+"combo_hits_per_stack",3);
            equipmentEdits.put(bladePrefix+"combo_duration_ticks",70);
            for(int i=1;i<=4;i++) equipmentEdits.put(bladePrefix+"combo_damage_bonus_level_"+i,.1*i);
            equipmentEdits.put("equipment.curios.unalloyed_winged_helm.rot_capacity_bonus",60.0);
            equipmentEdits.put("equipment.curios.unalloyed_winged_helm.rot_damage_reduction",.7);
            String swordPrefix="equipment.curios.young_lion_greatsword.";
            equipmentEdits.put(swordPrefix+"stagger_damage_bonus",.3);
            equipmentEdits.put(swordPrefix+"gravity_wave_chance",.4);
            equipmentEdits.put(swordPrefix+"gravity_wave_cooldown_ticks",160);
            equipmentEdits.put(swordPrefix+"gravity_wave_radius",8.0);
            equipmentEdits.put(swordPrefix+"gravity_wave_damage_ratio",1.5);
            equipmentEdits.put(swordPrefix+"gravity_wave_slow_level",3);
            equipmentEdits.put(swordPrefix+"gravity_wave_slow_ticks",60);
            equipmentEdits.put(circletHoly,105.5);
            equipmentEdits.put("equipment.curios.circlet_of_fading_light.holy_damage_ratio",.1);
            for(var edit:equipmentEdits.entrySet()) config.set(edit.getKey(),edit.getValue());
            spec.getClass().getMethod("afterReload").invoke(spec);
            var equipmentValues=(UnmodifiableConfig)invoke(spec,"getValues");
            for(String path:equipmentEdits.keySet()) invoke(equipmentValues.getRaw(path),"clearCache");
            var editedEquipment=(EquipmentSettings)invoke(invoke(musicValues,"equipment"),"snapshot");
            if(editedEquipment.needleHolyResistance()!=42.5 || editedEquipment.needleRotCapacity()!=equipment.needleRotCapacity())
                throw new AssertionError("Golden needle bonuses must be independent");
            if(!editedEquipment.putrescence().equals(new EquipmentSettings.Putrescence(.8,4.25,7,140,15.0,9.5,0,160)))
                throw new AssertionError("Edited putrescence values did not reach equipment settings");
            var accessories=editedEquipment.accessories();
            if(!accessories.equals(new com.tonywww.elder_bosses.item.AccessorySettings(.25,3,70,List.of(.1,.2,.1*3,.4),
                    60,.7,.3,.4,160,8,1.5,3,60,105.5,.1))) throw new AssertionError("Edited accessory values did not reach settings");
            expectValidation(spec,bladePrefix+"combo_hits_per_stack",0,false);
            expectValidation(spec,swordPrefix+"gravity_wave_chance",1.01,false);
            for(String removed:List.of(swordPrefix+"attack_damage_bonus",swordPrefix+"knockback_resistance_bonus",
                    "equipment.curios.circlet_of_fading_light.armor_bonus","equipment.curios.circlet_of_fading_light.luck_bonus"))
                if(((UnmodifiableConfig)invoke(spec,"getSpec")).getRaw(removed)!=null) throw new AssertionError("Replaced accessory field remains: "+removed);
            if(!equipment.greatRunes().equals(com.tonywww.elder_bosses.item.GreatRuneSettings.DEFAULT)) throw new AssertionError("Current great rune defaults did not reach equipment settings");
            expectValidation(spec,"equipment.great_runes.default_active_limit",0,false);
            expectValidation(spec,"equipment.great_runes.default_active_limit",2,true);
            expectValidation(spec,"equipment.great_runes.default_active_limit",129,false);
            config.set("equipment.great_runes.default_active_limit",2);
            config.set("equipment.great_runes.radahn_health_bonus",.3);
            config.set("equipment.great_runes.radahn_damage_bonus",.2);
            config.set("equipment.great_runes.rally_window_ticks",100);
            config.set("equipment.great_runes.rally_heal_ratio",.75);
            expectValidation(spec,"equipment.great_runes.rally_interval_ticks",-1,false);
            expectValidation(spec,"equipment.great_runes.rally_interval_ticks",0,true);
            expectValidation(spec,"equipment.great_runes.rally_per_second_max_health_ratio",10.01,false);
            config.set("equipment.great_runes.rally_interval_ticks",7);
            config.set("equipment.great_runes.rally_per_second_flat",3.5);
            config.set("equipment.great_runes.rally_per_second_max_health_ratio",.4);
            config.set("equipment.great_runes.tame_health",2.0);
            config.set("equipment.great_runes.taming_enabled",false);
            spec.getClass().getMethod("afterReload").invoke(spec);
            // Equipment requires restart: clear only these isolated check values to emulate startup.
            var registeredValues=(UnmodifiableConfig)invoke(spec,"getValues");
            for(String key:List.of("default_active_limit","radahn_health_bonus","radahn_damage_bonus",
                    "rally_window_ticks","rally_heal_ratio","rally_interval_ticks","rally_per_second_flat",
                    "rally_per_second_max_health_ratio","tame_health","taming_enabled"))
                invoke(registeredValues.getRaw("equipment.great_runes."+key),"clearCache");
            var editedRunes=((com.tonywww.elder_bosses.item.EquipmentSettings)invoke(invoke(musicValues,"equipment"),"snapshot")).greatRunes();
            if(!editedRunes.equals(new com.tonywww.elder_bosses.item.GreatRuneSettings(2,.3,.2,100,.75,7,3.5,.4,2,false))) throw new AssertionError("Edited great rune values did not reach equipment settings");
            if(!invoke(invoke(musicValues,"bossMusic"),"volume").equals(1.0)) throw new AssertionError("Boss music must default to full volume");
            config.set("boss_music.volume",2.0);
            spec.getClass().getMethod("afterReload").invoke(spec);
            if(!invoke(invoke(musicValues,"bossMusic"),"volume").equals(2.0)) throw new AssertionError("Boss music amplification did not reach client settings");
            for(String path:List.of("malenia.debug.state_output","malenia.debug.action_broadcast","promised_consort.debug.action_broadcast")) config.set(path,true);
            spec.getClass().getMethod("afterReload").invoke(spec);
            Object values=Class.forName("com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig").getField("VALUES").get(null);
            for(String method:List.of("maleniaDebugStateOutput","maleniaDebugActionBroadcast","promisedConsortDebugActionBroadcast"))
                if(!invoke(values,method).equals(true)) throw new AssertionError("Debug switch is not editable: "+method);
            Object combat=invoke(values,"promisedConsortCombatSnapshot");
            var ward=(com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortRangedConfig)invoke(invoke(combat,"targeting"),"rangedCounter");
            if(ward.damageReductionPercent()!=90 || ward.retaliationFlat()!=4 || ward.retaliationAttackRatio()!=.25)
                throw new AssertionError("Current ranged ward defaults did not reach the combat snapshot");
            if(ward.acceptOwnedProjectileEntity() || !ward.damageTypeTags().isEmpty())
                throw new AssertionError("Ranged mode must use distance-only classification by default");
            config.set("promised_consort.ranged_counter.projectile_detection",true);
            config.set("promised_consort.ranged_counter.damage_reduction_percent",35.0);
            config.set("promised_consort.ranged_counter.retaliation_flat",1.5);
            config.set("promised_consort.ranged_counter.retaliation_attack_ratio",.8);
            spec.getClass().getMethod("afterReload").invoke(spec);
            var changedWard=(com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortRangedConfig)invoke(invoke(invoke(values,"promisedConsortCombatSnapshot"),"targeting"),"rangedCounter");
            if(changedWard.damageReductionPercent()!=35 || changedWard.retaliationFlat()!=1.5 || changedWard.retaliationAttackRatio()!=.8
                    || Math.abs(changedWard.retaliationDamage(20)-17.5)>1e-10 || ward.damageReductionPercent()!=90)
                throw new AssertionError("Edited ward values did not reach a new isolated combat snapshot");
            if(!changedWard.acceptOwnedProjectileEntity() || ward.acceptOwnedProjectileEntity())
                throw new AssertionError("Projectile toggle did not reach the new frozen encounter snapshot");
            expectValidation(spec,"promised_consort.ranged_counter.projectile_detection",false,true);
            expectValidation(spec,"promised_consort.ranged_counter.damage_reduction_percent",-1.0,false);
            expectValidation(spec,"promised_consort.ranged_counter.damage_reduction_percent",101.0,false);
            if(!invoke(invoke(combat,"meteor"),"repeatMode").equals("cooldown_forced")) throw new AssertionError("Meteor must default to repeating after its cooldown");
            var original=(com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot)invoke(values,"promisedConsortSourceSnapshot");
            if(original.number("hit_detection.segment_immunity_ticks")!=10 || !original.flag("entries.act14.invulnerable")) throw new AssertionError("Current contact and light defaults are missing");
            if(original.transitionDurationTicks()!=140 || original.number("hit_detection.warning_lead_ticks")!=14)
                throw new AssertionError("Shared cinematic duration and warning defaults are missing");
            var rot=ElderBossesCommonConfig.VALUES.maleniaCombatSnapshot().scarletRot();
            var frost=ElderBossesCommonConfig.VALUES.mountedTrial();
            if(rot.decayDelayTicks()!=200 || rot.decayIntervalTicks()!=60 || rot.decayPerInterval()!=3
                    || frost.frostDecayDelayTicks()!=200 || frost.frostDecayIntervalTicks()!=60 || frost.frostDecayPerInterval()!=3
                    || original.number("bleed.decay_delay_ticks")!=200 || original.number("bleed.decay_interval_ticks")!=60
                    || original.number("bleed.decay_per_interval")!=3)
                throw new AssertionError("Rot, frost and bleed must share the 200/60/3 decay defaults");
            String bleed="promised_consort.skills.bleed.";
            for(var entry:Map.of("decay_delay_ticks",0,"decay_interval_ticks",1).entrySet()) {
                String key=bleed+entry.getKey();
                expectValidation(spec,key,entry.getValue(),true);
                expectValidation(spec,key,entry.getValue()-1,false);
                expectValidation(spec,key,NetworkLimits.MAX_TICKS,true);
                expectValidation(spec,key,NetworkLimits.MAX_TICKS+1,false);
            }
            for(double amount:List.of(-.01,0.0,100_000.0,100_000.01))
                expectValidation(spec,bleed+"decay_per_interval",amount,amount>=0 && amount<=100_000);
            for(var row:rows) {
                String path=(String)row.get("path");
                if(!path.startsWith("promised_consort.")) continue;
                if(path.startsWith("promised_consort.light_echo.") || path.startsWith("promised_consort.performance.")
                        || path.startsWith("promised_consort.phase_transition.return_")
                        || path.equals("promised_consort.dialogue.transition_call_tick") || path.equals("promised_consort.dialogue.phase_two_vow_tick")
                        || path.equals("promised_consort.visuals.clone_render_mode") || path.equals("promised_consort.visuals.visual_clones_enabled")
                        || path.endsWith(".max_hits_per_target") || path.endsWith(".target_lock_lead_ticks") || path.endsWith(".targeted_landing")
                        || path.startsWith("promised_consort.skills.animations.") && path.endsWith(".warning_lead_ticks")
                        || path.matches("promised_consort\\.skills\\.animations\\.a20011\\.(windup|active|recovery)_ticks"))
                    throw new AssertionError("Obsolete setting remains editable: "+path);
            }
            config.set("promised_consort.skills.hit_detection.segment_immunity_ticks",24.0);
            config.set("promised_consort.skills.entries.light_of_miquella.invulnerable",false);
            config.set("promised_consort.skills.range_percent",150.0);
            config.set("promised_consort.skills.hit_detection.warning_lead_ticks",12.0);
            config.set("promised_consort.phase_transition.duration_ticks",280);
            config.set(bleed+"decay_delay_ticks",17);
            config.set(bleed+"decay_interval_ticks",9);
            config.set(bleed+"decay_per_interval",4.5);
            spec.getClass().getMethod("afterReload").invoke(spec);
            var changed=(com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot)invoke(values,"promisedConsortSourceSnapshot");
            if(changed.number("bleed.decay_delay_ticks")!=17 || changed.number("bleed.decay_interval_ticks")!=9
                    || changed.number("bleed.decay_per_interval")!=4.5)
                throw new AssertionError("Custom bleed decay timing and fractional amount were lost on reload");
            if(changed.number("hit_detection.segment_immunity_ticks")!=24 || changed.flag("entries.act14.invulnerable") || changed.rangeFactor()!=1.5) throw new AssertionError("Edited current fields did not reach the encounter snapshot");
            if(changed.transitionDurationTicks()!=280 || changed.number("hit_detection.warning_lead_ticks")!=12
                    || !invoke(invoke(invoke(values,"promisedConsortCombatSnapshot"),"phaseTransition"),"durationTicks").equals(280))
                throw new AssertionError("Shared warning or cinematic duration did not reach the new snapshots");

            if(original.rangeFactor()!=1 || original.motionScale(3010)!=changed.motionScale(3010)) throw new AssertionError("Range changed the frozen motion base or an existing snapshot");
            for(String path:List.of("promised_consort.skills.projectiles.a205220400.flight_height","promised_consort.skills.projectiles.a205220400.initVellocity",
                    "promised_consort.skills.animations.a3010.range_multiplier","promised_consort.skills.animations.a3010.turn_speed_multiplier",
                    "promised_consort.skills.ground_areas.a3024_e0.angle","promised_consort.skills.ground_areas.a3024_e0.length"))
                if(rows.stream().anyMatch(row->path.equals(row.get("path")))) throw new AssertionError("Authored skill geometry/motion must not be editable: "+path);
            if(original.number("hit_detection.segment_immunity_ticks")!=10 || !original.flag("entries.act14.invulnerable")
                    || original.transitionDurationTicks()!=140 || original.number("hit_detection.warning_lead_ticks")!=14)
                throw new AssertionError("Reload changed an existing frozen snapshot");
            checkComponentTimings(spec,rows);
        }
        System.out.println("Registered config presentation "+args[0]+": "+rows.size()+" values; no game config or world opened.");
    }

    private static void checkBossAttributes(Object spec) throws Exception {
        var config=com.electronwill.nightconfig.core.CommentedConfig.inMemory();
        spec.getClass().getMethod("correct",com.electronwill.nightconfig.core.CommentedConfig.class).invoke(spec,config);
        String[] bosses={"malenia","promised_consort"};
        String[] fields={"attack_damage","movement_speed","follow_range","knockback_resistance","armor","armor_toughness"};
        double[][] edited={{3200.5,37.5,.42,144,.2,12.5,5.5},{4800.25,61.25,.51,160,.4,18.5,9.5}};
        for(int i=0;i<bosses.length;i++) {
            String prefix=bosses[i]+".general.";
            config.set(prefix+(i==0?"phase_one_health":"base_health"),edited[i][0]);
            for(int j=0;j<fields.length;j++) config.set(prefix+fields[j],edited[i][j+1]);
        }
        loadMemoryConfig(spec,config);
        Object values=Class.forName("com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig").getField("VALUES").get(null);
        String applicationPath="bosses.apply_configured_base_attributes";
        if(!Boolean.TRUE.equals(invoke(values,"applyConfiguredBossBaseAttributes")))
            throw new AssertionError("Configured boss bases must be applied by default");
        expectValidation(spec,applicationPath,true,true);
        expectValidation(spec,applicationPath,false,true);
        expectValidation(spec,applicationPath,"invalid",false);
        net.minecraft.SharedConstants.tryDetectVersion();
        // Only static vanilla attributes are needed; do not launch loader network hooks or a world.
        var bootstrap=net.minecraft.server.Bootstrap.class.getDeclaredField("isBootstrapped");bootstrap.setAccessible(true);bootstrap.setBoolean(null,true);
        var keys=List.of(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH,
                net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE,
                net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED,
                net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE,
                net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE,
                net.minecraft.world.entity.ai.attributes.Attributes.ARMOR,
                net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS);
        for(int i=0;i<bosses.length;i++) {
            String snapshotMethod=i==0?"maleniaCombatSnapshot":"promisedConsortCombatSnapshot";
            Object general=invoke(invoke(values,snapshotMethod),"general");
            String[] getters={i==0?"phaseOneHealth":"baseHealth","attackDamage","movementSpeed","followRange","knockbackResistance","armor","armorToughness"};
            var builder=net.minecraft.world.entity.ai.attributes.AttributeSupplier.builder();
            for(var key:keys) builder.add(key);
            var attributes=new net.minecraft.world.entity.ai.attributes.AttributeMap(builder.build());
            double[] actual=new double[7];
            for(int j=0;j<actual.length;j++) {
                actual[j]=((Number)invoke(general,getters[j])).doubleValue();
                if(actual[j]!=edited[i][j]) throw new AssertionError("Edited base value did not reach snapshot: "+bosses[i]+" / "+getters[j]);
            }
            if(!com.tonywww.elder_bosses.platforms.entity.PlatformBossAttributes.setBaseValues(attributes,
                    (Boolean)invoke(values,"applyConfiguredBossBaseAttributes"),actual[0],actual[1],actual[2],actual[3],actual[4],actual[5],actual[6]))
                throw new AssertionError("Enabled attribute application was skipped");
            for(int j=0;j<actual.length;j++) if(attributes.getBaseValue(keys.get(j))!=edited[i][j])
                throw new AssertionError("Loaded config did not replace registry defaults: "+bosses[i]+" / "+getters[j]);
            var operation=net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.values()[0];
            var modifierType=net.minecraft.world.entity.ai.attributes.AttributeModifier.class;
            net.minecraft.world.entity.ai.attributes.AttributeModifier modifier;
            if(spec.getClass().getName().startsWith("net.minecraftforge.")) {
                modifier=modifierType.getConstructor(java.util.UUID.class,String.class,double.class,operation.getClass())
                        .newInstance(java.util.UUID.randomUUID(),"base attribute check",3.0,operation);
            } else {
                modifier=modifierType.getConstructor(net.minecraft.resources.ResourceLocation.class,double.class,operation.getClass())
                        .newInstance(com.tonywww.elder_bosses.platforms.PlatformResourceLocation.id("base_attribute_check"),3.0,operation);
            }
            attributes.getInstance(keys.get(1)).addPermanentModifier(modifier);
            var saved=attributes.save();
            config.set(bosses[i]+".general.attack_damage",actual[1]+10);
            spec.getClass().getMethod("afterReload").invoke(spec);
            Object changed=invoke(invoke(values,snapshotMethod),"general");
            double newAttack=((Number)invoke(changed,"attackDamage")).doubleValue();
            if(newAttack!=actual[1]+10 || ((Number)invoke(general,"attackDamage")).doubleValue()!=actual[1])
                throw new AssertionError("Current config must apply edited bases without mutating an earlier immutable view");
            attributes.load(saved);
            double[] external={6500+i*100,91+i,.72,190,.65,7+i,3+i};
            for(int j=0;j<external.length;j++) attributes.getInstance(keys.get(j)).setBaseValue(external[j]);
            var externalSaved=attributes.save();
            config.set(applicationPath,false);
            spec.getClass().getMethod("afterReload").invoke(spec);
            if(!Boolean.FALSE.equals(invoke(values,"applyConfiguredBossBaseAttributes")))
                throw new AssertionError("Disabling attribute application did not reload");
            for(int attempt=0;attempt<2;attempt++) {
                if(attempt==1)attributes.load(externalSaved);
                if(com.tonywww.elder_bosses.platforms.entity.PlatformBossAttributes.setBaseValues(attributes,
                        (Boolean)invoke(values,"applyConfiguredBossBaseAttributes"),actual[0],newAttack,actual[2],actual[3],actual[4],actual[5],actual[6]))
                    throw new AssertionError("Disabled attribute application still reported a write");
                for(int j=0;j<external.length;j++) if(attributes.getBaseValue(keys.get(j))!=external[j])
                    throw new AssertionError("Disabled application overwrote an external base after start/load: "+bosses[i]+" / "+getters[j]);
                if(attributes.getValue(keys.get(1))!=external[1]+3 || attributes.getInstance(keys.get(1)).getModifiers().size()!=1)
                    throw new AssertionError("Disabled application changed an external modifier");
            }
            config.set(applicationPath,true);
            spec.getClass().getMethod("afterReload").invoke(spec);
            if(!com.tonywww.elder_bosses.platforms.entity.PlatformBossAttributes.setBaseValues(attributes,
                    (Boolean)invoke(values,"applyConfiguredBossBaseAttributes"),actual[0],newAttack,actual[2],actual[3],actual[4],actual[5],actual[6]))
                throw new AssertionError("Re-enabling attribute application was ignored");
            if(attributes.getValue(keys.get(1))!=newAttack+3 || attributes.getInstance(keys.get(1)).getModifiers().size()!=1)
                throw new AssertionError("Reapplying config after NBT must preserve external modifiers exactly once");
        }
        for(String locale:List.of("en_us","zh_cn")) {
            var lang=com.google.gson.JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/elder_bosses/lang/"+locale+".json"))).getAsJsonObject();
            for(String path:List.of("bosses",applicationPath))
                if(!lang.has("config.elder_bosses."+path) || !lang.has("config.elder_bosses."+path+".tooltip"))
                    throw new AssertionError("Missing boss attribute toggle translation: "+locale+" / "+path);
        }
        int[] dirtied={0};
        var range=new com.tonywww.elder_bosses.mixin.BossHealthAttributeMixin() {
            @Override protected void setDirty() {dirtied[0]++;}
        };
        var sanitize=range.getClass().getSuperclass().getDeclaredMethod("elderBosses$healthRange",net.minecraft.world.entity.ai.attributes.Attribute.class,double.class);
        sanitize.setAccessible(true);
        Object healthKey=keys.get(0);
        var healthAttribute=healthKey instanceof net.minecraft.world.entity.ai.attributes.Attribute attribute?attribute:
                (net.minecraft.world.entity.ai.attributes.Attribute)invoke(healthKey,"value");
        if(((Number)sanitize.invoke(range,healthAttribute,4800.25)).doubleValue()!=1024)
            throw new AssertionError("Ordinary entities must retain their vanilla health cap");
        range.elderBosses$enableBossHealthRange();range.elderBosses$enableBossHealthRange();
        for(double maximum:new double[]{1600,3200.5,4800.25,151_000_000})
            if(((Number)sanitize.invoke(range,healthAttribute,maximum)).doubleValue()!=maximum)
                throw new AssertionError("Marked boss health or participant scaling was capped: "+maximum);
        if(dirtied[0]!=1) throw new AssertionError("Marking boss health must invalidate the old cached maximum once");
        if(com.tonywww.elder_bosses.platforms.entity.PlatformBossAttributes.rescaleHealth(750,3000,6000)!=1500
                || com.tonywww.elder_bosses.platforms.entity.PlatformBossAttributes.rescaleHealth(0,3000,6000)!=0)
            throw new AssertionError("Attribute restoration must preserve remaining health percentage and death");
        System.out.println("Boss base attributes: enabled/disabled reload, external bases, NBT modifiers, current config and scoped health cap passed; no game config or world opened.");
    }

    private static void checkLiveBossConfig(Object spec) throws Exception {
        var memory=com.electronwill.nightconfig.core.CommentedConfig.inMemory();
        spec.getClass().getMethod("correct",com.electronwill.nightconfig.core.CommentedConfig.class).invoke(spec,memory);
        loadMemoryConfig(spec,memory);
        com.tonywww.elder_bosses.platforms.config.PlatformBossConfig.invalidate();
        var original=com.tonywww.elder_bosses.platforms.config.PlatformBossConfig.maleniaSkills();
        var source=com.tonywww.elder_bosses.platforms.config.PlatformBossConfig.consortSource();
        var combat=com.tonywww.elder_bosses.platforms.config.PlatformBossConfig.consortCombat();
        var malenia=new com.tonywww.elder_bosses.boss.malenia.action.MaleniaActionCatalog(original);
        var action=com.tonywww.elder_bosses.boss.malenia.domain.MaleniaActionId.SINGLE_SLASH;
        var runtime=new com.tonywww.elder_bosses.boss.malenia.runtime.MaleniaActionRuntime(malenia);
        var running=runtime.start(action,com.tonywww.elder_bosses.boss.malenia.domain.MaleniaPhase.PHASE_ONE,100,42,null);
        memory.set("malenia.skills.single_slash.damage.flat",17.0);
        memory.set("promised_consort.skills.grab.damage.flat",31.0);
        memory.set("promised_consort.skills.grab.damage.attack_ratio",3.0);
        memory.set("promised_consort.arena.logical_radius",92.0);
        memory.set("promised_consort.meteor.invulnerable",false);
        memory.set("promised_consort.phase_transition.duration_ticks",280);
        memory.set("promised_consort.stagger.capacity_health_ratio",.1);
        spec.getClass().getMethod("afterReload").invoke(spec);
        com.tonywww.elder_bosses.platforms.config.PlatformBossConfig.invalidate();
        var current=com.tonywww.elder_bosses.platforms.config.PlatformBossConfig.maleniaSkills();
        var currentSource=com.tonywww.elder_bosses.platforms.config.PlatformBossConfig.consortSource();
        var currentCombat=com.tonywww.elder_bosses.platforms.config.PlatformBossConfig.consortCombat();
        if(current.singleSlash().damage().flat()!=17 || currentCombat.arena().logicalRadius()!=92 || currentCombat.meteor().invulnerable())
            throw new AssertionError("Current cache retained earlier damage, radius, or protection");
        if(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrab.damage(currentSource,true).evaluate(24)!=206)
            throw new AssertionError("Repeated grab did not use the current complete damage formula");
        if(source==currentSource || combat==currentCombat || original==current)
            throw new AssertionError("A reload must replace current configuration views");
        if(current!=com.tonywww.elder_bosses.platforms.config.PlatformBossConfig.maleniaSkills())
            throw new AssertionError("Hot paths must share the current view without rebuilding configuration");
        malenia.configure(current);
        if(malenia.skillConfig().singleSlash().damage().flat()!=17 || runtime.snapshot(101).orElseThrow().sequence()!=running.sequence())
            throw new AssertionError("Refreshing the catalog lost action progress or retained old damage");

        var stagger=com.tonywww.elder_bosses.combat.state.StaggerTracker.<String>withDefaults(1000);
        stagger.applyHealthLoss("first",40,1,100);
        String saved=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortConfigNbt.writeStagger(stagger.persistentState(100));
        for(String forbidden:List.of("damageConversionRatio","capacityHealthRatio","distanceBands","decayPerTick","rapidFraction"))
            if(saved.contains(forbidden)) throw new AssertionError("Stagger saved a configuration value: "+forbidden);
        var restored=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortConfigNbt.readStagger(saved,currentCombat.stagger()).orElseThrow();
        if(restored.stagger()!=40 || restored.capacityHealthRatio()!=.1)
            throw new AssertionError("Stagger restore must keep accumulation and use current policy");

        var health=com.tonywww.elder_bosses.combat.state.PhaseHealthPool.withDefaultScaling(1000,1200,3);
        health.damage(250);
        health.configure(2,.25,.6);
        var healthCopy=com.tonywww.elder_bosses.combat.state.PhaseHealthPool.restore(health.persistentState());
        if(healthCopy.currentHealth()!=1750 || healthCopy.currentMaximum()!=2000)
            throw new AssertionError("Changed multiplayer rules must not invalidate existing health state");
        var budgetState=new com.tonywww.elder_bosses.combat.state.HealingBudget.PersistentState(1,10,1,0,1,
                List.of(new com.tonywww.elder_bosses.combat.state.HealingBudget.WindowEntryState(15,20)));
        com.tonywww.elder_bosses.combat.state.HealingBudget.restore(budgetState,100);

        var actor=new com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTimeline.Actor(1,0,-1,20011,20011,412);
        var playback=new com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourcePlayback(actor,100_000_000,1,0,source.warp(20011));
        var clock=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceClockState.capture(playback,100_500_000);
        var clockTag=clock.save();
        if(clockTag.contains("Warp")) throw new AssertionError("Playback persistence saved configured timing");
        var resumed=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceClockState.read(clockTag).restore(currentSource,200_500_000);
        if(Math.abs(resumed.sourceMicros(200_500_000)-clock.sourceMicros())>1 || !resumed.warp().equals(currentSource.warp(20011)))
            throw new AssertionError("Playback must preserve source progress and rebuild current timing");
        var bank=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceAssets.bank();
        var session=new com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceSession(source.configure(bank));
        var entry=new com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceAi.Entry(31,List.of(20011),java.util.Set.of(),null,"");
        session.start(entry,1,412,100_000_000,1);session.advance(100_500_000);
        var sessionSaved=session.save();
        var sessionCopy=new com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceSession(currentSource.configure(bank));
        sessionCopy.restore(sessionSaved,100_000_000);
        if(Math.abs(sessionCopy.snapshot(200_500_000).actors().get(0).sourceMicros()-session.snapshot(100_500_000).actors().get(0).sourceMicros())>1)
            throw new AssertionError("Session restoration lost source progress after a timing change");
        sessionCopy.advance(200_550_000);

        // Inspect every nested persistence record, including animation frames and detached hazards.
        int schemas=0;
        for(String type:List.of(
                "boss.promisedconsort.source.PromisedConsortSourceCombat$SavedState",
                "boss.promisedconsort.execution.PromisedConsortActionExecutor$PersistentState",
                "boss.promisedconsort.config.PromisedConsortConfigNbt$StaggerState")) {
            var seen=new java.util.HashSet<Class<?>>();
            checkRuntimeSchema(Class.forName("com.tonywww.elder_bosses."+type),seen); schemas+=seen.size();
        }
        for(String boss:List.of("Malenia","PromisedConsort")) {
            var metadata=new net.minecraft.nbt.CompoundTag(); metadata.putInt("Format",1); metadata.putLong("Origin",0);
            metadata.putString("Rotation","NONE");metadata.putString("RootHash","test-current-structure");
            var anchors=new net.minecraft.nbt.CompoundTag();
            for(String key:List.of("arena_origin","arena_center","boss_spawn","aeonia_opening","player_entry","fog_gate","exit_gate",
                    "phase_return","meteor_departure","summon_altar")) anchors.putLong(key,0);
            metadata.put("Anchors",anchors);metadata.putDouble("ArenaRadius",12);metadata.put("EncounterConfig",new net.minecraft.nbt.CompoundTag());
            var type=Class.forName("com.tonywww.elder_bosses.arena."+boss+"ArenaBinding");
            Object binding=type.getConstructor(net.minecraft.nbt.CompoundTag.class).newInstance(metadata);
            var tag=(net.minecraft.nbt.CompoundTag)invoke(binding,"save");
            if(tag.contains("ArenaRadius") || tag.contains("EncounterConfig") || !tag.getCompound("Anchors").equals(anchors))
                throw new AssertionError("Arena persistence must retain placement and exclude configuration");
        }
        System.out.println("Current boss configuration, action continuity, health/stagger restoration, arena metadata and "+schemas+" nested runtime schemas passed; no game config or world opened.");
    }

    private static void checkRuntimeSchema(java.lang.reflect.Type type,java.util.Set<Class<?>> seen) {
        if(type instanceof java.lang.reflect.ParameterizedType generic) {
            for(var argument:generic.getActualTypeArguments()) checkRuntimeSchema(argument,seen);
        } else if(type instanceof Class<?> raw) {
            if(raw.getSimpleName().endsWith("ConfigSnapshot") || raw.getSimpleName().equals("DamageFormula")
                    || raw.getSimpleName().equals("PromisedConsortSourceTimeWarp"))
                throw new AssertionError("Configuration nested in persisted runtime state: "+raw.getName());
            if(raw.isRecord() && seen.add(raw)) for(var component:raw.getRecordComponents()) checkRuntimeSchema(component.getGenericType(),seen);
        }
    }

    private static void checkArenaSpawns(Object spec,List<Map<String,Object>> rows) throws Exception {
        String path="arena.allow_natural_spawns";
        var row=rows.stream().filter(value->path.equals(value.get("path"))).findFirst().orElseThrow();
        if(!Boolean.FALSE.equals(row.get("default"))) throw new AssertionError("Arenas must block natural spawning by default");
        expectValidation(spec,path,false,true);
        expectValidation(spec,path,true,true);
        expectValidation(spec,path,"invalid",false);
        var config=com.electronwill.nightconfig.core.CommentedConfig.inMemory();
        spec.getClass().getMethod("correct",com.electronwill.nightconfig.core.CommentedConfig.class).invoke(spec,config);
        loadMemoryConfig(spec,config);
        Object values=Class.forName("com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig").getField("VALUES").get(null);
        for(boolean enabled:List.of(false,true,false)) {
            config.set(path,enabled);
            spec.getClass().getMethod("afterReload").invoke(spec);
            if(!Boolean.valueOf(enabled).equals(invoke(values,"arenaAllowsNaturalSpawns")))
                throw new AssertionError("Arena spawning did not update after config reload");
        }
        String key="config.elder_bosses."+path;
        if(!key.equals(row.get("translation_key"))) throw new AssertionError("Missing arena spawn translation key");
        for(String locale:List.of("en_us","zh_cn")) {
            var lang=com.google.gson.JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/elder_bosses/lang/"+locale+".json"))).getAsJsonObject();
            if(!lang.has(key) || !lang.has(key+".tooltip")) throw new AssertionError("Missing arena spawn localization: "+locale);
        }
        System.out.println("Arena natural spawning config: default, boolean validation, live reload and both translations passed; no game config or world opened.");
    }
}
