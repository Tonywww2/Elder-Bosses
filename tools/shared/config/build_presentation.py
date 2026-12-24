"""Build both Configured languages and bilingual TOML from the registered native spec.

Refresh registered_defaults.json with ConfigPresentationCheck --export after schema changes.
This script never reads or writes a player's config or world.
"""
from pathlib import Path
import json
import re
import tomllib

ROOT = Path(__file__).resolve().parents[3]
HERE = Path(__file__).resolve().parent
ASSETS = ROOT / "src/main/resources/assets/elder_bosses"
PREFIX = "config.elder_bosses."


def catalog(name):
    return {parts[0]: parts[1:] for line in (HERE / name).read_text(encoding="utf-8").splitlines()
            if line and not line.startswith("#") for parts in [line.split("|")]}


NAMES = catalog("field_names.tsv")
HELP = catalog("field_help.tsv")
GROUP_NAMES = {
    "bosses": ("Boss属性应用", "Boss attribute application"),
    "unalloyed_winged_helm": ("无垢金翼盔", "Unalloyed winged helm"),
    "great_runes": ("大卢恩与神授", "Great runes and attunement"),
    "equipment": ("装备与饰品", "Equipment and curios"),
    "weapons": ("武器属性", "Weapon attributes"),
    "curios": ("Curios功能槽加成", "Functional Curios slot bonuses"),
    "consecrated_prosthetic_blade": ("玛莲妮亚的义手刀", "Hand of Malenia"),
    "young_lion_greatsword": ("拉塔恩的大剑（光）", "Greatsword of Radahn, Light"),
    "putrescence_cleaver": ("融泥大柴刀", "Putrescence Cleaver"),
    "vortex_of_putrescence": ("融泥漩涡", "Vortex of Putrescence"),
    "golden_needle": ("金针", "Golden needle"),
    "circlet_of_fading_light": ("渐隐光冠", "Circlet of fading light"),
    "boss_music": ("Boss音乐（客户端）", "Boss music (client)"),
    "indicators": ("地面技能范围指示器（客户端）", "Ground skill indicators (client)"),
    "skill_vfx": ("技能粒子预算（客户端）", "Skill particle budget (client)"),
    "malenia": ("玛莲妮亚／腐败女神", "Malenia / Goddess of Rot"),
    "promised_consort": ("约定之王拉塔恩", "Radahn, Promised Consort"),
    "mounted_trial": ("融泥骑士", "Putrescent Knight"),
    "general": ("基础属性", "Base attributes"), "debug": ("调试输出", "Debug output"),
    "multiplayer": ("多人缩放与轮换目标", "Multiplayer scaling and target rotation"),
    "targeting": ("锁定与远程判断", "Targeting and ranged detection"),
    "ranged_counter": ("远程应对", "Ranged response"),
    "arena": ("竞技场与位置", "Arena and positioning"),
    "stagger": ("架势与失衡", "Stagger"), "instant_guard": ("瞬防与提示", "Instant guard and cues"),
    "healing": ("命中回血", "Healing on hit"), "resistance": ("入伤抗性", "Incoming damage resistance"),
    "source_multiplier": ("入伤来源倍率", "Incoming damage source multipliers"),
    "phase_one": ("一阶段", "Phase one"), "phase_two": ("二阶段", "Phase two"),
    "scarlet_rot": ("猩红腐败状态", "Scarlet rot status"),
    "phase_two_rot": ("二阶段腐败累积", "Phase two rot buildup"),
    "selector": ("选招与连段", "Action selection and combos"),
    "phase_transition": ("转阶段保护与演出", "Phase transition protection and presentation"),
    "opening_sweep": ("开场清场", "Opening sweep"),
    "performance": ("运行预算", "Runtime budgets"), "dialogue": ("台词与字幕", "Dialogue and subtitles"),
    "nonverbal_audio": ("动作与非语言音效", "Action and nonverbal audio"),
    "skills": ("技能参数", "Skill parameters"), "components": ("组成段时间", "Component timing"),
    "encounter": ("参战、脱战与恢复", "Joining, disengagement and recovery"),
    "incoming_damage": ("受伤来源资格（原版结算）", "Damage eligibility (vanilla resolution)"),
    "presentation": ("血条与架势显示对象", "Boss bar and stagger audience"),
    "burst": ("连续释放节奏", "Burst cadence"), "meteor": ("大荒星陨触发保护", "Consort meteor protection"),
    "light_echo": ("圣光余波", "Holy light echoes"), "visuals": ("重力、陨石与圣光外观", "Gravity, meteor and holy visuals"),
    "hit_detection": ("命中判定模式", "Hit detection mode"), "grab": ("投技与重复魅惑", "Grab and repeated charm"),
    "ground_areas": ("各攻击段的地面范围", "Ground area per attack segment"),
    "entries": ("选招", "Action selection"),
    "animations": ("动画段", "Animation segments"),
    "attacks": ("攻击", "Attacks"),
    "projectiles": ("弹丸", "Projectiles"),
    "effects": ("效果", "Effects"),
    "bleed": ("出血累积与脉冲", "Bleed buildup and pulses"), "terrain": ("贴地与台阶适配", "Grounding and step adaptation"),
    "spacing": ("近战站位与间距", "Melee positioning and spacing"),
    "holy_columns": ("双层光柱", "Two-layer light columns"),
    "weapon": ("剑击", "Weapon"), "impact": ("落点", "Impact"),
    "great_light": ("大范围光芒", "Great light"), "ring": ("移动光环", "Moving ring"),
    "clone": ("分身", "Clone"), "starfall": ("星陨", "Starfall"),
    "gate": ("神门", "Gate"), "back": ("背部光芒", "Back light"),
}
MOUNTED_ATTRIBUTE_HELP = {
    "base_health": ("骑士的基础最大生命值。", "The knight's base maximum health."),
    "attack_damage": ("分段伤害公式使用的基础攻击力。", "Base attack damage for the per-strike damage formulas."),
    "movement_speed": ("控制常规追击速度，技能位移独立计算。", "Controls pursuit speed outside of skill movement."),
    "follow_range": ("限制生物索敌距离，战斗场地边界独立计算。", "Limits creature targeting distance independently of the arena boundary."),
    "knockback_resistance": ("0 表示无击退抗性，1 表示完全抵抗普通击退。", "Ranges from no resistance at 0 to full resistance to ordinary knockback at 1."),
    "armor": ("骑士的基础护甲值。", "The knight's base armor points."),
    "armor_toughness": ("降低高伤害单次攻击对护甲减伤的影响。", "Helps armor retain its effectiveness against heavy hits."),
}
MOUNTED_RESISTANCE_HELP = {
    "physical": ("近战等普通物理和未归类伤害的入伤倍率，1 为正常，0 为免疫。", "Multiplier for melee, other ordinary physical and uncategorized damage, where 1 is normal and 0 is immune."),
    "pierce": ("箭矢、三叉戟等穿刺伤害的入伤倍率，1 为正常，0 为免疫。", "Multiplier for arrows, tridents and other piercing damage, where 1 is normal and 0 is immune."),
    "magic": ("药水等魔法伤害的入伤倍率，此类伤害无视护甲，1 为正常，0 为免疫。", "Multiplier for potions and other magic damage, which ignores armor, where 1 is normal and 0 is immune."),
    "fire": ("火焰、岩浆和燃烧伤害的入伤倍率，1 为正常，0 为免疫。", "Multiplier for fire, lava and burning damage, where 1 is normal and 0 is immune."),
    "lightning": ("雷电伤害的入伤倍率，1 为正常，0 为免疫。", "Multiplier for lightning damage, where 1 is normal and 0 is immune."),
    "holy": ("圣属性伤害的入伤倍率，大于 1 为弱点，1 为正常，0 为免疫。", "Multiplier for holy damage, where above 1 is a weakness, 1 is normal and 0 is immune."),
    "bleed_trigger": ("出血触发伤害的入伤倍率，默认免疫，1 为正常。", "Multiplier for bleed damage, immune by default, where 1 is normal."),
    "frost_trigger": ("细雪等冻伤触发伤害的入伤倍率，默认免疫，1 为正常。", "Multiplier for powder snow and other frost damage, immune by default, where 1 is normal."),
}
MOUNTED_ATTACKS = {
    "sweep": ("鞍侧横扫", "Mounted sweep"),
    "backswing": ("反扫", "Backswing"),
    "chase": ("追斩", "Pursuit slash"),
    "slam": ("立马重劈", "Rearing slam"),
    "crush": ("延迟重砸", "Delayed crush"),
    "counter": ("短反侧扫", "Short counter"),
    "wide_counter": ("大幅反侧扫", "Wide counter"),
    "glide": ("贴地掠斩", "Gliding slash"),
    "cutback": ("回切", "Cutback"),
    "hook": ("追身钩斩", "Hook slash"),
    "spit": ("马首喷泥", "Steed's mud spray"),
    "breakout": ("双切突围", "Breakout slash"),
    "reentry": ("回身切入", "Reentry slash"),
    "whirl_first": ("盘身三斩 · 首斩", "Whirl · First slash"),
    "whirl_second": ("盘身三斩 · 次斩", "Whirl · Second slash"),
    "whirl_finish": ("盘身三斩 · 终斩", "Whirl · Final slash"),
    "split_impact": ("人马分袭 · 跃砸", "Split charge · Landing"),
    "roll": ("人马分袭 · 翻滚", "Split charge · Roll"),
    "charge": ("人马分袭 · 马匹冲锋", "Split charge · Steed rush"),
    "finish": ("人马分袭 · 收尾横扫", "Split charge · Final sweep"),
    "pulse": ("脉冲波", "Pulse wave"),
    "undertow": ("融泥漩", "Vortex of Putrescence"),
    "fan": ("裂扇", "Split fan"),
    "outbound": ("回旋掷刀 · 去程", "Cleaver throw · Outbound"),
    "returning": ("回旋掷刀 · 返程", "Cleaver throw · Return"),
    "rush_throw": ("突进掷刀", "Rushing cleaver throw"),
    "stomp": ("落蹄震泥", "Hoof stomp"),
    "punish": ("追击砸地", "Pursuit slam"),
}
MOVES = {
    "swing_combo": ("横斩连段", "Swing combo"), "vertical_slash": ("竖斩", "Vertical slash"),
    "cross_slash": ("快斩／十字斩", "Quick cross slash"), "stomp": ("踏地", "Stomp"),
    "lion_claw": ("狮子斩", "Lion's claw"), "gravity_pull": ("重力牵引", "Gravity pull"),
    "uppercut_slam": ("上挑掀地", "Uppercut slam"), "vertical_followup": ("竖斩后续", "Vertical follow-up"),
    "bloodflame": ("血焰", "Bloodflame"), "gravity_dive": ("重力突进", "Gravity dive"),
    "cross_swing": ("横扫", "Cross swing"), "clone_slam": ("分身下砸", "Clone slam"),
    "gravity_meteor": ("重力陨石", "Gravity meteor"), "light_of_miquella": ("米凯拉之光", "Light of Miquella"),
    "ring_of_light": ("光环", "Ring of light"), "holy_burst": ("圣光爆发", "Holy burst"),
    "miquella_grab": ("米凯拉抓取", "Miquella grab"), "forward_dash": ("正向光速突进", "Forward light dash"),
    "side_dash": ("侧向光速突进", "Side light dash"), "consort_combo": ("约定之王连段", "Consort combo"),
    "consort_meteor": ("大荒星陨", "Consort meteor"), "charm_death": ("重复魅惑死亡", "Repeated charm death"),
    "single_slash": ("单斩", "Single slash"), "double_slash": ("双斩", "Double slash"),
    "rapid_slashes": ("连续快斩", "Rapid slashes"), "running_slash": ("奔跑斩", "Running slash"),
    "upward_combo": ("上挑连段", "Upward combo"), "kick": ("踢击", "Kick"), "thrust": ("突刺", "Thrust"),
    "grab_impale": ("抓取穿刺", "Grab impale"), "retreat_slash": ("后退斩", "Retreat slash"),
    "waterfowl_dance": ("水鸟乱舞", "Waterfowl dance"), "scarlet_aeonia": ("猩红艾奥尼亚", "Scarlet aeonia"),
    "scarlet_plunge": ("猩红俯冲", "Scarlet plunge"), "flying_slash": ("飞身斩", "Flying slash"),
    "scarlet_phantoms": ("猩红分身", "Scarlet phantoms"), "winged_sweep": ("展翼横扫", "Winged sweep"),
}
ENUM_ZH = {
    "arena_player_and_owned": "场内玩家及其所属实体", "player_only": "仅玩家", "immune": "免疫", "normal": "正常处理",
    "register_only": "只登记参战", "register_then_damage": "先登记再结算伤害", "damage_then_register": "先伤害再登记",
    "damage_without_registration": "结算伤害但不登记", "ignore": "忽略", "allow_without_scaling": "允许但不增加多人缩放",
    "reject_damage": "拒绝伤害", "never_reopen": "退出后不释放名额", "reopen_on_exit": "退出后释放名额",
    "cumulative_unique": "累计不同玩家人数", "current_active": "当前活跃人数", "high_water_mark": "历史最高同时人数",
    "cancel_and_freeze": "中断动作后冻结", "finish_action_then_freeze": "完成当前动作后冻结", "continue": "继续行动",
    "freeze": "冻结冷却", "elapse": "冷却继续流逝", "clear": "清除", "resume": "恢复战斗",
    "reset_dormant": "重置为待战", "remove": "移除Boss", "force_load": "保持区块加载",
    "allow_combat": "允许战斗", "dormant": "保持待战", "allow": "允许", "reject_new": "拒绝新战斗", "replace_old": "替换旧战斗",
    "participants_only": "仅参战玩家", "all_non_immune": "全部符合非免疫条件的来源",
    "nearest_legal_path_then_center": "优先最近合法路径，再返回场心", "center": "返回场心", "cancel": "取消",
    "players_only": "仅玩家", "all_living": "全部生物",
    "players_and_owned": "玩家及其所属实体", "arena": "场内玩家", "participants": "参战玩家", "follow_range": "追踪范围内玩家",
    "boss_bar": "血条可见玩家", "tracking": "追踪此实体的玩家", "persist": "保留", "stomp": "踏地",
    "continue_combo": "继续连段", "weighted": "按权重选择", "current_action": "当前动作", "same_target": "同一目标", "encounter": "整场战斗",
    "truncate": "伤害截断到门槛", "full_damage": "完整伤害", "leave_one_health": "至少保留1生命", "invulnerable": "无敌",
    "cooldown_forced": "冷却结束后强制释放", "once": "只释放一次", "empty_geo_entity": "使用分身实体渲染", "paths_only": "只显示轨迹",
}


def human(key):
    return re.sub(r"([a-z])([A-Z])", r"\1 \2", key).replace("_", " ").capitalize()


source_dir = ASSETS / "boss/promised_consort"
source = json.loads((source_dir / "source_config_defaults.json").read_text(encoding="utf-8"))
contracts = json.loads((source_dir / "source_contracts.json").read_text(encoding="utf-8"))
runtime = json.loads((source_dir / "source_runtime_contracts.json").read_text(encoding="utf-8"))
TAE_NAMES = {}
for entry in contracts["original_ai_entries"]:
    match = re.search(r"Act(\d+)$", entry["function"])
    if match and str(int(match[1])) in source["entries"]:
        move = source["entries"][str(int(match[1]))]
        for tae in entry["source_ids"]:
            TAE_NAMES.setdefault(tae, MOVES[move])
for tae in [3000, 3001, 3002, 3003]: TAE_NAMES[tae] = MOVES["swing_combo"]
for tae in [3010, 3011]: TAE_NAMES[tae] = MOVES["lion_claw"]
for tae in [3015, 3016]: TAE_NAMES[tae] = MOVES["gravity_dive"]
for tae in [3025, 3028, 3030, 20005, 20006]: TAE_NAMES[tae] = MOVES["clone_slam"]
for tae in [3033, 3034, 3035, 3036]: TAE_NAMES[tae] = MOVES["consort_combo"]
for tae in [3021, 3024, 20007, 20008, 20009, 20013]: TAE_NAMES[tae] = MOVES["consort_meteor"]
for tae in [20002, 20003]: TAE_NAMES[tae] = MOVES["forward_dash"]
TAE_NAMES[20004] = MOVES["side_dash"]
for tae in [3020, 4100]: TAE_NAMES[tae] = MOVES["miquella_grab"]
TAE_NAMES[20012] = MOVES["charm_death"]
TAE_NAMES.update({20: ("战斗待机", "Battle idle"), 2000: ("前行", "Walk forward"),
                  2002: ("侧移", "Strafe"), 2003: ("侧移", "Strafe"), 2100: ("跑动", "Run")})

# Associate parameter IDs with source animation events/launches, without inventing a skill assignment.
REFERENCES = {}
for animation in contracts["animations"]:
    for event in animation["events"]:
        ref = event.get("reference_id", -1)
        if ref > 0: REFERENCES.setdefault(ref, set()).add(animation["tae_id"])
for launch in runtime["launches"]:
    REFERENCES.setdefault(launch["bullet_id"], set()).add(launch["tae_id"])
for bullet in runtime["bullets"]:
    attack = bullet["cells"].get("atkId_Bullet", -1)
    if attack > 0: REFERENCES.setdefault(attack, set()).update(REFERENCES.get(bullet["id"], set()))


def parameter_name(kind, identity):
    return (f"a{identity}", f"a{identity}")


def group_name(path):
    parts = path.split("."); key = parts[-1]
    if path == "mounted_trial.attributes": return ("基础属性 · 重启生效", "Base attributes · Restart required")
    if path == "mounted_trial.multiplayer": return ("多人血量加成", "Multiplayer health scaling")
    if path == "mounted_trial.hitboxes": return ("技能命中范围", "Skill hitboxes")
    if path == "mounted_trial.damage": return ("分段伤害", "Damage per strike")
    if path.startswith("mounted_trial.damage."): return MOUNTED_ATTACKS[key]
    if path=="promised_consort.skills.grab.damage": return ("投技伤害", "Grab damage")
    if path.startswith("malenia.skills.") and key=="components":
        return ("动作节奏参考", "Cadence reference")
    if len(parts)>1 and parts[-2]=="entries": return (key,key)
    if key=="burst" and ".holy_columns." in path: return ("圣光爆发","Holy burst")
    if key in GROUP_NAMES: return GROUP_NAMES[key]
    if key in MOVES: return MOVES[key]
    if key in NAMES:
        labels = NAMES[key]
        return labels[0], labels[1] if len(labels) > 1 else human(key)
    if re.fullmatch(r"stage\d+", key):
        number = key[5:]
        if ".distance_bands." in path:
            return (f"距离档位{number}", f"Distance band {number}")
        return (f"第{number}段", f"Stage {number}")
    if key.startswith("act"):
        code = source["entries"][key[3:]]
        return (code, code)
    if parts[-2] == "animations":
        return (key, key)
    if parts[-2] == "ground_areas":
        return (key, key)
    if parts[-2] in ["attacks", "projectiles", "effects"]: return parameter_name(parts[-2], int(key[1:]))
    raise ValueError(f"Untranslated group {path}")


def timing(path):
    if path.startswith("arena."):
        return ("生效：服务端配置重载后，下一次自然生成判定。", "Applies to the next natural spawn check after server config reload.")
    if path.startswith("equipment."):
        return ("生效：重启游戏／服务器；装备值由服务端同步。", "Applies after game/server restart; equipment values are synchronized by the server.")
    if path.split(".")[0] in ["boss_music", "indicators", "skill_vfx"]:
        return ("生效：本地客户端配置重载后。", "Applies locally after client config reload.")
    if path.startswith("mounted_trial.attributes.") or re.fullmatch(r"(malenia|promised_consort)\.general\.(base_health|phase_one_health|attack_damage|movement_speed|follow_range|knockback_resistance|armor|armor_toughness)", path):
        return ("生效：重启游戏／服务器后，作为新生成实体的基础属性。", "Applies after game/server restart as the base attribute for newly spawned entities.")
    if path.startswith("malenia.arena."):
        return ("此玛莲妮亚竞技场参数当前为预留项。", "This Malenia arena parameter is currently reserved.")
    if ".debug." in path:
        return ("用途：调试信息输出。", "Purpose: debug information output.")
    return ("生效：服务端配置重载后；现有Boss与进行中的战斗读取当前配置。", "Applies after server config reload; existing bosses and ongoing fights read the current configuration.")


def group_help(path):
    if path == "arena":
        return ("两个Boss场地共用；服务端配置重载后生效。", "Shared by both boss arenas; applies after server config reload.")
    if path.startswith("malenia.skills.") and path.endswith(".components"):
        return ("各段时间之和调节整套动作速度，命中时刻随动作同步。", "The sum sets the whole action speed; contacts follow the animation.")
    notes = {
        "equipment": ("修改后重启。", "Restart after changes."),
        "putrescence_cleaver": ("调整跳劈暴击触发的三次追加斩击。", "Adjust the three extra slashes triggered by a falling critical hit."),
        "vortex_of_putrescence": ("调整灵火的伤害、范围、缓慢时间和施法冷却。", "Adjust ghostflame damage, range, Slowness duration and cooldown."),
        "promised_consort": ("战斗设置在开战时生效。", "Combat settings apply when an encounter starts."),
        "mounted_trial": ("石棺大洞与骑战试炼共用。基础属性需要重启，战斗设置支持服务端重载。", "Shared by the Stone Coffin Fissure and mounted trials. Base attributes require a restart. Combat settings support server reloads."),
        "mounted_trial.attributes": ("仅在注册实体时读取，重启游戏或服务器后对新生成的骑士生效。", "Read at entity registration. Restart the game or server to apply changes to newly spawned knights."),
        "mounted_trial.multiplayer": ("按本场同时参战的最高人数增加最大生命，有人离场或阵亡时不回落，脱战后重置。", "Maximum health follows the most players fighting at once, never drops mid-fight and resets after disengagement."),
        "mounted_trial.resistance": ("各类伤害先乘对应倍率再计算护甲，1 为正常，0 为免疫，大于 1 为弱点。", "Each damage type is multiplied before armor, where 1 is normal, 0 is immune and above 1 is a weakness."),
        "mounted_trial.hitboxes": ("调整骑士及坐骑的技能命中范围，服务端重载配置后生效。", "Adjust hitboxes for the knight and steed after a server config reload."),
        "mounted_trial.damage": ("固定值加攻击力乘系数，最后乘总伤害倍率。", "Add flat damage to scaled attack damage, then apply the overall damage multiplier."),
        "mounted_trial.damage.crush": ("整招伤害由起手横扫和后续重砸按 40% 和 60% 分摊。", "The opening sweep deals 40% of the total damage and the finishing slam deals 60%."),
        "malenia": ("战斗设置在开战时生效。", "Combat settings apply when an encounter starts."),
        "incoming_damage": ("伤害使用原版结算。", "Damage uses vanilla resolution."),
        "opening_sweep": ("开场结束后，一秒内逐个攻击场内非玩家生物，再返回原点。", "After the intro, strike each non-player creature in the arena within one second, then return."),
        "skills": ("时间用tick，距离用格。", "Time in ticks, distance in blocks."),
        "animations": ("动画段代号。20tick为1秒。", "Animation segment codes. 20 ticks = 1 second."),
        "entries": ("技能代号。控制选招和冷却。", "Skill codes. Selection and cooldowns."),
        "attacks": ("攻击代号。伤害为固定值加攻击力乘总权重乘系数除100。", "Attack codes. Damage = flat + attack damage × total channel weight / 100 × attack ratio."),
        "projectiles": ("弹丸代号。时间用秒。", "Projectile codes. Time in seconds."),
        "ground_areas": ("命中范围与地面预警共用。", "Shared by collision and ground warnings."),
        "distance_bands": ("最后一档距离为-1时不限距离。", "A final distance of -1 has no limit."),
    }
    return notes.get(path, notes.get(path.rsplit(".",1)[-1], ("", "")))


def unit(key, path):
    if key.endswith("ticks") or key.endswith("tick") or key in ["start_tick", "end_tick"]:
        return ("单位：游戏tick，20tick＝1秒。", "Unit: game ticks; 20 ticks = 1 second.")
    if key in ["life", "shootInterval", "accelTime", "spreadTime", "intervalCreateWaitTime", "intervalCreateTimeMin", "intervalCreateTimeMax"]:
        return ("单位：秒。", "Unit: seconds.")
    if key in ["initVellocity", "maxVellocity", "minVellocity"]:
        return ("单位：格／秒；保留原参数拼写。", "Unit: blocks/second; source parameter spelling is retained.")
    if key in ["accelInRange", "accelOutRange", "gravityInRange", "gravityOutRange"]:
        return ("单位：格／秒²。", "Unit: blocks/second².")
    if key == "homingAngle": return ("单位：度／秒。", "Unit: degrees/second.")
    if key in ["angle", "yaw", "arc_degrees", "shootAngle", "shootAngleXZ", "shootAngleInterval", "shootAngleXInterval"]:
        return ("单位：度。", "Unit: degrees.")
    if any(t in key for t in ["ratio", "chance", "fraction", "reduction"]) and key != "attack_ratio":
        return ("比例：0.10＝10%。", "Ratio: 0.10 = 10%.")
    if "multiplier" in key: return ("倍率：1为原值，2为两倍。", "Multiplier: 1 preserves the base value; 2 doubles it.")
    if key in ["forward", "width", "length", "height", "dist", "range", "distance", "radius", "surface_offset", "max_step_up", "ground_search_depth", "foot_clearance", "max_ground_drop_per_tick", "hitRadius", "hitRadiusMax", "homingBeginDist", "hit0_Radius", "hit1_Radius", "hit2_Radius", "hit3_Radius"] or key.endswith(("_distance", "_radius", "_range", "_width", "_height", "_extension")):
        return ("单位：格。", "Unit: blocks.")
    return None


choices = {}
text = (ROOT / "src/main/java/com/tonywww/elder_bosses/platforms/config/PromisedConsortConfigValues.java").read_text(encoding="utf-8")
for match in re.finditer(r'putString\("([^"]+)", builder\.choice\(([^\n]+)\)\);', text):
    choices["promised_consort." + match[1]] = re.findall(r'"([^"]+)"', match[2])[2:]


def concise(text):
    text = re.sub(r"（[^）]*）|\([^)]*\)", "", text)
    text = text.replace("原作", "").replace("原参数", "基准参数").replace("Source ", "").replace("source ", "")
    text = text.replace("原BulletParam", "弹丸").replace("BulletParam", "Projectile").replace("原SpEffect", "效果").replace("SpEffect", "Effect")
    return text.strip()


def mounted_hitbox(key):
    # Match the segment names in the damage groups and spell out radius vs. full width.
    if key == "physical_height":
        zh, en = "物理攻击高度", "Physical attack height"
        tips = ("从目标下方地面算起的最大命中高度。找不到地面时以骑士或坐骑的脚底为准。喷泥和蓝火单独设置。",
                "Maximum hit height above the ground under the target. Over gaps, use the knight's or steed's foot level. Mud spray and ghostflame have separate heights.")
    elif key == "undertow_gap_half_angle":
        zh, en = "融泥漩安全缺口半角", "Vortex safe gap half-angle"
        tips = ("从缺口中心线到任一侧边缘的角度，增大会扩大安全缺口。",
                "Angle from the center of the safe gap to either edge. Higher values widen the gap.")
    elif key == "fan_channel_half_width":
        zh, en = "裂扇安全通道半宽", "Split fan safe lane half-width"
        tips = ("从中线到一侧蓝火边缘的距离，完整通道宽度是该值的两倍。",
                "Distance from the centerline to either flame edge. The full safe lane is twice this wide.")
    else:
        attack, dimension = re.fullmatch(r"(.+)_(half_angle|height|width|reach|radius)", key).groups()
        name_zh, name_en = MOUNTED_ATTACKS[attack]
        label_zh, label_en = {
            "half_angle": ("半角", "half-angle"), "height": ("高度", "height"),
            "width": ("波带宽度", "wave width"), "reach": ("前伸距离", "reach"),
            "radius": ("半径", "radius"),
        }[dimension]
        zh, en = name_zh + label_zh, name_en + " " + label_en
        if dimension == "half_angle":
            tips = ("从攻击中线到一侧的角度，完整扇形角度是该值的两倍。",
                    "Angle from the attack centerline to one edge. Double it for the total arc.")
        elif dimension == "width":
            tips = ("沿蓝火传播方向测量的整条伤害带宽度。",
                    "Full width of the damaging band along the direction of wave travel.")
        elif dimension == "height" and attack == "spit":
            tips = ("从目标下方地面算起的喷泥最大命中高度。找不到地面时以骑士的脚底为准。",
                    "Maximum mud spray hit height above the ground under the target. Over gaps, use the knight's foot level.")
        elif dimension == "height":
            tips = ("蓝火从目标脚下地面算起的命中高度，增大后更难跳过。",
                    "Ghostflame hit height above local ground. Taller flames are harder to jump over.")
        elif dimension == "reach":
            tips = ("从骑士到直线攻击终点的距离，末端的圆形判定另计半径。",
                    "Distance from the knight to the end of the attack line, before the rounded tip.")
        elif attack in {"outbound", "returning"}:
            tips = ("飞行中刀轮的球形命中半径，去程和返程可分别调整。",
                    "Hit radius around the flying cleaver. Outbound and return passes are independent.")
        elif attack in {"split_impact", "stomp"}:
            tips = ("从落点向四周扩散的圆形伤害范围半径。",
                    "Radius of the circular damage area around the impact point.")
        elif attack in {"sweep", "backswing", "counter", "wide_counter", "hook", "whirl_first", "whirl_second", "whirl_finish", "finish"}:
            tips = ("从骑士到扇形攻击外缘的水平距离。", "Horizontal distance from the knight to the outer edge of the arc.")
        else:
            tips = ("攻击路径两侧的命中半径，完整宽度是该值的两倍。",
                    "Hit radius on either side of the attack path. The full width is twice this value.")
        if attack == "sweep":
            tips = (tips[0] + "延迟重砸的起手横扫共用此值。", tips[1] + " The delayed crush opens with a sweep using this setting.")
        elif attack == "crush":
            tips = (tips[0] + "仅影响第二击。", tips[1] + " Applies only to the second strike.")
    unit_zh, unit_en = ("度", "degrees") if key.endswith("_half_angle") else ("格", "blocks")
    return dict(zh_name=f"{zh} · {unit_zh}", en_name=f"{en} · {unit_en}", zh_help=tips[0], en_help=tips[1])


def value_row(row):
    path=row["path"]; key=path.rsplit(".",1)[-1]
    if path.startswith("mounted_trial.hitboxes."): return mounted_hitbox(key)
    labels=NAMES[key]; zh=concise(labels[0]); en=concise(labels[1] if len(labels)>1 else human(key))
    help_pair=HELP.get(key, ("", ""))
    zh_help, en_help = map(concise, help_pair)
    if path in {"malenia.scarlet_rot.decay_delay_ticks", "promised_consort.skills.bleed.decay_delay_ticks"}:
        zh, en = "首次衰减前的等待时间", "Initial buildup decay delay"
        zh_help = "每次新增积累都会重新计时，等待结束时首次扣除积累值。"
        en_help = "Buildup decays once when the delay ends, and each new gain restarts the delay."
    if path.startswith("mounted_trial.attributes."):
        zh_help, en_help = MOUNTED_ATTRIBUTE_HELP[key]
    if path.startswith("mounted_trial.resistance."):
        zh = zh.replace("来源倍率", "抗性")
        zh_help, en_help = MOUNTED_RESISTANCE_HELP[key]
    if path == "mounted_trial.multiplayer.health_per_extra_player":
        zh_help = "0.45 表示每多一名玩家增加基础最大生命的 45%，中途加入时当前生命同步增加，设为 0 关闭。"
        en_help = "0.45 adds 45% of base maximum health per extra player, raises current health by the same amount for late arrivals, and 0 disables scaling."
    if path == "mounted_trial.unload_resets_fight":
        en = "Reset fight on chunk unload"
        zh_help = "重新加载石棺大洞时重置存活骑士的战斗状态，关闭时保留生命值和阶段。"
        en_help = "Reset the living knight when the fissure reloads, or disable to retain health and phase."
    if path.startswith("malenia.skills.") and key in ["windup_ticks", "active_ticks", "recovery_ticks"]:
        zh_help = "同技能各段时间合计控制整体节奏，默认值保持基准速度。"
        en_help = "Combined timing sets the action cadence; defaults preserve the base speed."
    if path=="malenia.skills.thrust.width":
        zh_help,en_help="调整刺击的整体范围倍率。","Adjusts the thrust's overall range multiplier."
    if path == "boss_music.volume":
        zh_help = "音量增益：1为正常，2为两倍，0为静音；仍受音乐和主音量滑块控制。"
        en_help = "Gain: 1 is normal, 2 doubles the amplitude, 0 mutes; music and master sliders still apply."
    if path == "promised_consort.general.meteor_health_ratio":
        zh_help = "按总体剩余生命比例触发，默认85%；与二阶段门槛分别计算。"
        en_help = "Remaining total health for the first meteor, default 85%, independent of the phase-two threshold."
    if path == "promised_consort.meteor.invulnerable":
        zh,en="大荒星陨期间无敌","Invulnerable during Consort Meteor"
        zh_help="启用后在升空至落地收招期间免疫伤害；关闭后按正常受伤规则结算，服务端配置重载后生效。"
        en_help="Immune from ascent through landing recovery when enabled; otherwise use normal damage rules. Applies after server config reload."
    if path == "promised_consort.skills.grab.instant_kill_enabled":
        zh_help="再次抓住已魅惑玩家时执行秒杀；关闭后造成首次投技的2倍伤害，首次投技始终造成普通伤害。"
        en_help="Instantly kills an already charmed victim on a repeated grab; when disabled, deals twice the first grab's damage. The first grab always deals normal damage."
    if path.startswith("promised_consort.skills.grab.damage."):
        zh_help="每次投技结算一次，首次默认20加攻击力的200%；关闭秒杀时重复投技在此基础上再加一倍，即总伤害乘2。"
        en_help="Applies once per grab: the first defaults to 20 plus 200% attack damage; repeated grabs deal 2x total when instant kill is disabled."
    light_stages={
        205220310:("升空预警时长","Ascent warning duration","升空后地面预警从小到大扩张，尚不造成伤害。","The expanding ascent warning does not deal damage."),
        205220311:("主光柱扩张时长","Main column growth duration","脚下细高光柱持续扩大，范围内持续造成伤害。","The tall column expands continuously and damages targets inside it."),
        205220312:("最大光柱维持时长","Full column duration","主光柱保持最大范围并持续造成伤害。","The main column stays at maximum size and deals repeated damage."),
        205220314:("落光预警时长","Light rain warning duration","小光柱下落并追踪目标，落地前不造成伤害。","Small columns descend and track targets without dealing damage before landing."),
        205220316:("小光柱维持时长","Small column duration","落地后固定位置，在可见范围内持续造成伤害。","After landing, columns lock their position and deal repeated damage within their visible area."),
        205220317:("小光柱消散时长","Small column fade duration","小光柱短暂消散，结束时停止伤害。","Small columns fade briefly; damage stops when they disappear."),
    }
    for identity,labels in light_stages.items():
        if path==f"promised_consort.skills.projectiles.a{identity}.life":
            zh,en,zh_help,en_help=labels
            zh_help+="使用原作时钟秒，随动作变速同步；0跳过该阶段。"
            en_help+=" Uses source-clock seconds, retimed with the action; 0 skips this stage."
    if path=="promised_consort.skills.projectiles.a205220310.numShoot":
        zh_help,en_help="0关闭米凯拉之光，1启用一套连续光柱流程。","0 disables Light of Miquella; 1 enables one continuous column sequence."
    if path=="promised_consort.skills.projectiles.a205220314.numShoot":
        zh,en="每波落光数量","Columns per rain wave"
        zh_help,en_help="每波随机小光柱的数量，默认2根，每波最多8根、同时最多64根。","Random columns per wave, default 2, capped at 8 per wave and 64 active columns."
    if path.startswith("promised_consort.skills.projectiles.a205220313.intervalCreateTime"):
        zh,en=("落光最短间隔","Minimum rain interval") if path.endswith("Min") else ("落光最长间隔","Maximum rain interval")
        zh_help,en_help="随机落光波次间隔，使用动作时钟秒，最短0.05秒。","Random delay between rain waves in action-clock seconds, at least 0.05 seconds."
    if path == "promised_consort.phase_transition.duration_ticks":
        zh_help = "统一缩放转场动作、光效、米凯拉出现及台词时刻，默认7秒。"
        en_help = "Scales the entire cinematic, lights, Miquella appearance and dialogue timing; default 7 seconds."
    if path == "promised_consort.skills.entries.consort_meteor.cooldown_ticks":
        zh_help = "首次星陨不受此值限制；0关闭后续重复，正数从收招结束开始计时。"
        en_help = "The first meteor is unaffected; 0 disables repeats, positive values count from recovery completion."
    if ".holy_columns." in path:
        if key=="width": zh_help,en_help="外层方形光柱的边长。","Side length of the outer square column."
        if key=="height": zh_help,en_help="光柱初始高度。","Initial column height."
    # Units belong in labels; Configured already supplies defaults and bounds.
    units=unit(key,path)
    if units:
        uzh, uen=units
        if "tick" in uzh: suffix=("tick", "ticks")
        elif "格／秒²" in uzh: suffix=("格/秒²", "blocks/s²")
        elif "格／秒" in uzh: suffix=("格/秒", "blocks/s")
        elif "度／秒" in uzh: suffix=("度/秒", "degrees/s")
        elif "单位：秒" in uzh: suffix=("秒", "seconds")
        elif "单位：度" in uzh: suffix=("度", "degrees")
        elif "单位：格" in uzh: suffix=("格", "blocks")
        else: suffix=None
        if suffix: zh+=" · "+suffix[0]; en+=" · "+suffix[1]
    if key in ["flat", "attack_ratio"] and not path.startswith("promised_consort.skills.grab.damage."):
        zh_help, en_help = (("固定加值。", "Flat addition.") if key=="flat" else ("攻击力系数。", "Attack damage coefficient."))
    if path.startswith("mounted_trial.damage."):
        if key == "flat":
            zh_help, en_help = "计算攻击力加成后增加的伤害，仍受总伤害倍率影响。", "Added to scaled attack damage before the overall damage multiplier."
        else:
            zh_help, en_help = "1 表示融泥骑士当前攻击力的 100%。", "1 uses 100% of the knight's current attack damage."
        if path.startswith("mounted_trial.damage.crush."):
            if key == "flat":
                zh_help, en_help = "整招固定伤害，起手横扫取 40%，后续重砸取 60%。", "The opening sweep uses 40% of the total flat damage and the finishing slam uses 60%."
            else:
                zh_help, en_help = "整招攻击力系数，起手横扫取 40%，后续重砸取 60%。", "The opening sweep uses 40% of the attack ratio and the finishing slam uses 60%."
    if key in ["atkPhys","atkMag","atkFire","atkThun","atkDark"]:
        kind={"atkPhys":("物理","Physical"),"atkMag":("魔法","Magic"),"atkFire":("火焰","Fire"),"atkThun":("雷电","Lightning"),"atkDark":("圣属性","Holy")}[key]
        zh=kind[0]+"权重";en=kind[1]+" weight"
        zh_help,en_help=("雷电合入魔法伤害。", "Lightning joins magic damage.") if key=="atkThun" else ("", "")
    if ".resistance." in path and path.startswith("malenia."):
        zh_help,en_help="入伤倍率：1正常，0免疫。", "Incoming multiplier: 1 normal, 0 immune."
    if path in choices:
        options=choices[path]
        zh_help="；".join(f"{v}: {ENUM_ZH[v]}" for v in options)
        en_help="; ".join(options)
    # Keep semantic notes short; lifecycle and ranges are documented once.
    zh_help=zh_help.split("。",1)[0]+"。" if zh_help else ""
    en_help=en_help.split(". ",1)[0] if en_help else ""
    return dict(zh_name=zh,en_name=en,zh_help=zh_help,en_help=en_help)


def fixed_value(row):
    path=row["path"]; key=path.rsplit(".",1)[-1]
    if path in ["promised_consort.meteor.damage_gate", "promised_consort.meteor.damage_gate_mode"]: return True
    if key.endswith("_tag") or key in ["cue_sound","gravity_projectile_block"]: return True
    if path.startswith("malenia.arena."): return key != "leash_grace_ticks"
    if path.startswith("promised_consort.selector."): return True
    if path.startswith("promised_consort.nonverbal_audio.") and key in ["intro_roar_tick","victory_roar_delay_ticks","hurt_cooldown_ticks"]: return True
    if key in ["projectile_detection","damage_reduction_percent","retaliation_flat","retaliation_attack_ratio"]: return False
    if ".ranged_counter." in path:
        # Removed project-only selector/history knobs; retain live detection and cooldowns.
        return key not in ["enabled","exit_distance","global_cooldown_ticks","defense_shared_cooldown_ticks","accept_owned_projectile_entity","damage_type_tags","additional_damage_type_ids","additional_damage_type_tags","excluded_damage_type_ids","excluded_damage_type_tags"]
    if not path.startswith("promised_consort.skills."): return False
    if ".skills.effects." in path: return True  # State markers are internal, not balance settings.
    match=re.search(r"\.animations\.a(\d+)\.",path)
    if match:
        if key=="targeted_landing" and int(match[1]) in [3028,3031,3032]: return True
        clip=next(a for a in contracts["animations"] if a["tae_id"]==int(match[1]))
        events=clip["events"]
        strikes=any(e["type"]==1 for e in events)
        launches=any(e["type"]==2 for e in events)
        targeted=strikes and any(e["type"]==760 for e in events)
        if key in ["targeted_landing","target_standoff","target_lock_lead_ticks"] and not targeted: return True
        if key=="hyper_armor_active" and not any(e["type"]==0 and e.get("fields",{}).get("Jump Table ID")==24 for e in events): return True
        if not strikes and not launches and int(match[1]) not in [20011,4100,8700]: return True
    return key=="approach_guard_chance"


def toml_value(value):
    if isinstance(value, dict): return "{ " + ", ".join(f"{k} = {toml_value(v)}" for k, v in value.items()) + " }"
    if isinstance(value, list): return "[" + ", ".join(toml_value(v) for v in value) + "]"
    return json.dumps(value, ensure_ascii=False, allow_nan=False)


def main():
    rows = json.loads((HERE / "registered_defaults.json").read_text(encoding="utf-8"))
    fixed_file=HERE / "fixed_defaults.json"
    all_rows=rows+(json.loads(fixed_file.read_text(encoding="utf-8")) if fixed_file.exists() else [])
    for row in all_rows:
        match=re.search(r"\.skills\.entries\.act(\d+)\.",row["path"])
        if match: row["path"]=row["path"].replace(".entries.act"+match[1]+".",".entries."+source["entries"][match[1]]+".")
    # Obsolete public settings are removed, including metadata, rather than retained as aliases.
    def obsolete(path):
        common=path.removeprefix("promised_consort.")
        if not path.startswith("promised_consort."): return False
        if common.startswith(("light_echo.","performance.","phase_transition.return_physical_damage.","phase_transition.return_holy_damage.")): return True
        if common in ["phase_transition.return_impact_tick","dialogue.transition_call_tick","dialogue.phase_two_vow_tick","visuals.visual_clones_enabled","visuals.clone_render_mode"]: return True
        return common.startswith("skills.") and (
            common.endswith((".max_hits_per_target",".target_lock_lead_ticks",".targeted_landing"))
            or common.startswith("skills.animations.") and common.endswith(".warning_lead_ticks")
            or common in ["skills.animations.a20011."+part for part in ["windup_ticks","active_ticks","recovery_ticks"]])
    all_rows=[row for row in all_rows if not obsolete(row["path"])]
    rows=[row for row in all_rows if not fixed_value(row)]
    fixed=[row for row in all_rows if fixed_value(row)]
    (HERE / "registered_defaults.json").write_text(json.dumps(rows,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
    fixed_file.write_text(json.dumps(fixed,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
    groups = {}; values = {}; sections = {}
    for row in rows:
        path = row["path"]; parts = path.split(".")
        for depth in range(1, len(parts)):
            group = ".".join(parts[:depth])
            if group not in groups:
                zh, en = map(concise, group_name(group)); zh_help, en_help = group_help(group)
                groups[group] = dict(zh_name=zh, en_name=en, zh_help=zh_help, en_help=en_help)
        values[path] = {**value_row(row), 'default':row['default']}
        sections.setdefault(path.rsplit(".", 1)[0], []).append(row)
    output = ASSETS / "config/presentation.json"; output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(dict(groups=groups, values=values, fixed_values={r["path"]:r["default"] for r in fixed}), ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    for locale, lang in [("zh_cn", "zh"), ("en_us", "en")]:
        p = ASSETS / f"lang/{locale}.json"; data = json.loads(p.read_text(encoding="utf-8"))
        data = {k: v for k, v in data.items() if not k.startswith(PREFIX)}
        for path, row in {**groups, **values}.items():
            data[PREFIX + path] = row[lang + "_name"]
            data[PREFIX + path + ".tooltip"] = row[lang + "_help"]
        p.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    lines = ["# Elder Bosses / 主配置", "# config/elder_bosses-common.toml",
             "# 20tick = 1秒 / second. 距离 / distance: 格 / blocks.",
             "# 装备需重启；Boss基础属性按实体规则应用；其他战斗设置在服务端配置重载后生效。",
             "# Restart for equipment; boss base attributes follow entity rules; other combat settings apply after server config reload.", ""]
    for section, entries in sections.items():
        group=groups[section]
        lines += ["# "+group["zh_name"]+" / "+group["en_name"], "["+section+"]"]
        for row in entries:
            meta=values[row["path"]]
            comment=meta["zh_name"]+" / "+meta["en_name"]
            if meta["zh_help"]: comment+=" — "+meta["zh_help"]+" / "+meta["en_help"]
            lines += ["# "+comment, row["path"].rsplit(".",1)[-1]+" = "+toml_value(row["default"])]
        lines.append("")
    example = ROOT / "docs/config/elder-bosses-common.example.toml"
    example.write_text("\n".join(lines), encoding="utf-8")
    parsed = tomllib.loads(example.read_text(encoding="utf-8"))
    for row in rows:
        actual = parsed
        for key in row["path"].split("."): actual = actual[key]
        assert actual == row["default"], row["path"]
    print(f"Generated {len(values)} bilingual fields and {len(groups)} translated groups; TOML defaults match the native spec.")


if __name__ == "__main__": main()
