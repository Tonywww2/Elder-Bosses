# 0.1.4

- Fixed Malenia's flower occasionally rendering white and corrected petal brightness.
- Malenia now defaults to 10 armor and 4 armor toughness; Radahn defaults to 16 armor and 8 armor toughness. Both are configurable under each boss's `general` section.
- Skip empty Boss VFX passes and unnecessary OpenGL state queries; active effects still capture the current render state for shader-pack compatibility.
- Share per-tick entity lookups across Boss VFX renderers, with immediate invalidation when bosses, phantoms or gravity rocks spawn or despawn. Preserve Great Rune halos, lingering effects and parry cues independently of Boss proximity.
- Release unused indicator geometry and clear encounter VFX caches when their Boss leaves tracking or the client leaves the world.
- Rescaled 82 nonzero ordinary Radahn attack records proportionally to their original damage-channel weights, with the strongest hit approaching 125% attack scaling. Weak hits, clones and heavy finishers retain different effective multipliers; existing 0–6 flat additions preserve attack strength differences.
- Increased 22 ordinary Malenia damage coefficients to 20%–125%: single slash 65%, thrust 100%, phantom finisher 105%, Scarlet Aeonia explosion 125%, and Waterfowl Dance 30% per hit. Existing flat damage is preserved.
- Grab attacks, opening arena clearing, charm, starfall and status mechanics retain their damage defaults. These are configurable defaults, not runtime damage caps; existing player configurations are not rewritten.

- 修复玛莲妮亚的花朵偶尔显示为白色及花瓣亮度异常的问题。
- 玛莲妮亚默认拥有 10 点护甲和 4 点盔甲韧性；约定之王拉塔恩默认拥有 16 点护甲和 8 点盔甲韧性，均可在各自的 `general` 配置中调整。
- 跳过空闲 Boss 特效通道与不必要的 OpenGL 状态查询；实际绘制仍读取当前状态，保持光影兼容。
- Boss 特效共用每 tick 的实体检索缓存，Boss、幻影及重力陨石生成或移除时立即失效；大卢恩光环、残留效果与格挡提示独立保留。
- 无需绘制时释放预警几何，并在 Boss 停止追踪或退出世界时清理相关特效缓存。
- 按原作伤害通道权重等比缩放拉塔恩 82 条有伤害的普通攻击，最重单次命中的攻击力加成接近 125%；轻击、分身与重终结保留不同的实际倍率，并以原有 0–6 点固定伤害保留轻重差异。
- 提升玛莲妮亚 22 项普通伤害系数至 20%–125%：单次斩击 65%、突刺 100%、幻影终结俯冲 105%、猩红艾奥尼亚爆炸 125%、水鸟乱舞每段 30%，保留原固定伤害。
- 投技、开场清场、魅惑、大荒星陨及状态机制保留原伤害默认值。所有公式仍可配置，不增加运行时伤害上限，也不自动改写玩家已有配置。
