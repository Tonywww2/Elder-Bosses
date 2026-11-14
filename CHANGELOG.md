# 0.1.6

- Added `promised_consort.encounter.roster_enabled` (enabled by default) to turn Radahn's participant roster on or off. When enabled, the roster keeps deciding which players join the fight and may damage him, as before.
- With the roster disabled, every player in the arena takes part, and any creature inside or outside the arena can damage Radahn without roster, slot or damage-source limits. The waking hit deals its damage instead of only registering.
- With the roster disabled, any creature's attack wakes a dormant Radahn, and continued attacks keep him from disengaging or resetting even when no player is in the arena. Combat-state invulnerability, ranged defense and fire immunity still apply. Malenia has no roster and is unchanged.

- 新增 `promised_consort.encounter.roster_enabled`（默认开启），控制拉塔恩是否使用参战名单。开启时仍由名单决定哪些玩家参战、能否对他造成伤害，与之前一致。
- 关闭名单后，场内玩家全部参战，场地内外任何生物都能不受名单、名额与伤害来源规则限制地伤害拉塔恩；唤醒他的首次命中直接造成伤害，不再只登记。
- 关闭名单后，任何生物的攻击都能唤醒休眠的拉塔恩；只要持续受到攻击，即使场内没有玩家也不会脱战或重置。战斗状态无敌、远程防御与火焰免疫仍然生效。玛莲妮亚没有参战名单，行为不变。
