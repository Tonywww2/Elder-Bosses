# 0.1.13

## Putrescent Knight

- Maximum health now rises by 45% for each extra player in the fight, counting up to 4 players. Late arrivals add health without undoing damage already dealt.
- Added damage resistances based on the original game. The knight takes less damage from melee, arrows, tridents and magic, takes extra holy damage, and is immune to freezing.
- Raised default armor from 12 to 16 and armor toughness from 5 to 8. Existing config files keep their old values.
- All of these can be adjusted under `[mounted_trial]` in the common config.

## Fixes for 1.21.1

- Malenia’s damage resistances now work on NeoForge, where they previously had no effect.
- Radahn’s ranged guard now reduces damage from attackers 18 or more blocks away by 90% as intended.

## 融泥骑士

- 新增多人血量加成。每多一名参战玩家，最大生命增加 45%，最多计入 4 人。中途加入只增加血量，不会抵消已造成的伤害。
- 新增参考原作的入伤抗性。近战、箭矢、三叉戟和魔法伤害降低，圣属性伤害提高，免疫冰冻伤害。
- 默认护甲由 12 提高到 16，盔甲韧性由 5 提高到 8。已有配置文件保留原来的数值。
- 以上数值均可在主配置的 `[mounted_trial]` 中调整。

## 1.21.1 修复

- 修复玛莲妮亚的入伤抗性在 NeoForge 上不生效的问题。
- 修复拉塔恩远程防御时，对 18 格外攻击的 90% 减伤不生效的问题。
