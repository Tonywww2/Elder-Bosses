# 0.1.10

- Malenia and Radahn can now fight other creatures, including bosses from other mods. Both can stay in combat without players nearby. Creatures do not count toward multiplayer scaling.
- Set `creature_combat_mode` under `[malenia.targeting]` or `[promised_consort.targeting]` in `elder_bosses-common.toml`. Each boss defaults to `disabled`. Use `retaliate` to respond to attacks or targets assigned by other mods, or `all_living` to also seek out nearby creatures, including neutral mobs.
- Radahn’s `roster_enabled` now controls player participation only. Use `creature_combat_mode` in place of `primary_target_policy` for creature battles.
- Malenia skips her opening arena sweep when creature combat is enabled, giving opponents a chance to fight back.

- 玛莲妮亚和拉塔恩现在可以与其他生物对战，包括其他模组的 Boss。没有玩家在场时也能持续战斗，参战生物不计入多人难度缩放。
- 在 `elder_bosses-common.toml` 的 `[malenia.targeting]` 和 `[promised_consort.targeting]` 下分别设置 `creature_combat_mode`。两位 Boss 均默认关闭（`disabled`）。`retaliate` 仅反击或接受其他模组指派的目标，`all_living` 还会主动攻击附近可战斗的生物，包括中立生物。
- 拉塔恩的 `roster_enabled` 现在只管理玩家参战名单。生物对战改用 `creature_combat_mode`，原有的 `primary_target_policy` 已移除。
- 开启生物对战后，玛莲妮亚会跳过开场清场，避免对手在正式交战前就被击杀。
