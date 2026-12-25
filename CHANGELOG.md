# 0.1.14

## Putrescent Knight

- Fixed the stagger bar almost never filling. It now starts to drain after 30 seconds without a hit instead of 6, and hits from up to 8 blocks away count in full, up from 4. Existing config files need no changes.
- Raised the top of the fight area from 10 to 16 blocks above the arena center, so jumping or being launched no longer takes you out of the fight as easily.

## Bosses without an arena

- When a boss has no arena, such as one summoned by command, the red boundary ring now appears once you are within 24 blocks of the edge. It used to appear only after you had left.
- Malenia’s range is centered on herself in this case, so the ring moves with her.

## 融泥骑士

- 修复韧性条几乎填不满的问题。现在连续 30 秒没有命中才开始衰减，原来是 6 秒。全额计入的攻击距离由 4 格提高到 8 格。已有配置文件不用修改。
- 战斗范围的上限由场地中心以上 10 格提高到 16 格，跳跃或被击飞时不容易再被判定出界。

## 没有场地的 Boss

- Boss 没有绑定场地时（例如用指令召唤），玩家距离边界不足 24 格就会看到红色边界圈。原来只有出界后才会显示。
- 这种情况下玛莲妮亚的战斗范围以她自己为中心，边界圈会跟着她移动。
