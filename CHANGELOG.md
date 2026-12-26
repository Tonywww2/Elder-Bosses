# 0.1.15

## Stagger

- Malenia and Radahn are much easier to stagger. Once steady hits trigger the buildup limit, the bar can fill by 25% every 2 seconds instead of every 12. Malenia’s bar is now 25% of her maximum health instead of 50%.
- Stagger now counts a hit’s damage before the boss’s armor and resistances, so a better-armored boss is no longer harder to stagger. This applies to all three bosses.
- The Putrescent Knight’s stagger bar is now 20% of his maximum health, up from 16%. Most weapons still stagger him faster than before, since armor no longer slows the buildup.
- Added `stagger_rapid_window_ticks` and `stagger_rapid_fraction` under `[mounted_trial]`, so the Knight’s buildup limit can be adjusted like the other two bosses’.
- Fixed some `rapid_fraction` values, such as 0.1 or 0.3, occasionally leaving the stagger bar unable to fill completely. The default of 0.25 was not affected.

## Config changes

Four options have new names so that existing config files pick up the new defaults. The old lines are removed automatically the next time the game starts. If you had customized any of them, set the value again under its new name.

- `[malenia.stagger]`: `capacity_health_ratio` is now `capacity_ratio`, default 0.25
- `[malenia.stagger]`: `rapid_window_ticks` is now `rapid_protection_window_ticks`, default 40
- `[promised_consort.stagger]`: `rapid_window_ticks` is now `rapid_protection_window_ticks`, default 40
- `[mounted_trial]`: `stagger_capacity_ratio` is now `stagger_capacity_health_ratio`, default 0.2

## 韧性

- 玛莲妮亚和拉塔恩更容易破韧。连续攻击触发限速后，韧性条每 2 秒最多涨 25%，原来是每 12 秒。玛莲妮亚的韧性条由最大生命的 50% 降到 25%。
- 三个 Boss 的韧性改按护甲和抗性减免前的伤害累计，护甲高的 Boss 不再更难破韧。
- 融泥骑士的韧性条由最大生命的 16% 提高到 20%。由于护甲不再拖慢累计，大多数武器仍比之前更快破韧。
- `[mounted_trial]` 新增 `stagger_rapid_window_ticks` 和 `stagger_rapid_fraction`，融泥骑士的韧性限速也能像另外两个 Boss 一样调整。
- 修复 `rapid_fraction` 设为 0.1、0.3 等数值时，韧性条有时无法涨满的问题。默认值 0.25 不受影响。

## 配置变更

以下四项换了新名称，已有配置文件会自动用上新的默认值。旧的配置行会在下次启动时自动移除。如果改过这些数值，请在新名称下重新填写。

- `[malenia.stagger]`：`capacity_health_ratio` 改为 `capacity_ratio`，默认 0.25
- `[malenia.stagger]`：`rapid_window_ticks` 改为 `rapid_protection_window_ticks`，默认 40
- `[promised_consort.stagger]`：`rapid_window_ticks` 改为 `rapid_protection_window_ticks`，默认 40
- `[mounted_trial]`：`stagger_capacity_ratio` 改为 `stagger_capacity_health_ratio`，默认 0.2
