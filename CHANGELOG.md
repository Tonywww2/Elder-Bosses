# 0.1.5

- All Malenia and Radahn skills now hit non-player creatures, including Radahn's simple range checks and simple-mode projectiles. Light of Miquella's falling light can track any current combat target.
- When another mod or a command sets a boss's target to a creature, the boss locks on and attacks it until it dies, leaves the arena or becomes ineligible.
- Creatures that damage a boss now draw aggro even while players are present, at a much lower weight than players (`targeting.creature_target_weight`, default 0.1; 0 disables retaliation). By default Radahn still only takes damage from arena players and the entities they own.
- Malenia's grab and Radahn's Miquella grab can now seize non-player creatures, including charm and the repeated-grab instant kill (`grab_creatures`, enabled by default). Camera and input locks still apply only to players.

- 玛莲妮亚与拉塔恩的全部技能现在都能命中非玩家生物，包括拉塔恩的简单范围判定与简单弹体；米凯拉之光的落光可追踪当前任一战斗目标。
- 其他模组或指令把 Boss 的目标设为某个生物时，Boss 会锁定并攻击它，直到其死亡、离场或失去资格。
- 伤害过 Boss 的生物在玩家在场时也会获得仇恨，但权重远低于玩家（`targeting.creature_target_weight`，默认 0.1，设为 0 关闭受击转仇恨）。拉塔恩默认仍只接受场内玩家及其所属实体的伤害。
- 玛莲妮亚的抓取刺击与拉塔恩的米凯拉投技现在也能抓住非玩家生物，并同样施加魅惑与重复抓取秒杀（`grab_creatures`，默认开启）；视角与输入锁定仍只作用于玩家。
