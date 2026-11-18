# 0.1.7

- Client performance: grab checks for the local player now read the shared per-tick boss index instead of scanning every entity section within 192 blocks (Radahn) or 48 blocks (Malenia) on each frame and tick. With no boss nearby they return immediately. Grab ranges, timing, input locks, camera, hand and pose behavior are unchanged.

- 客户端性能：本地玩家的抓取判定改为读取每 tick 共享的 Boss 索引，不再在每帧和每 tick 扫描 192 格（拉塔恩）或 48 格（玛莲妮亚）内的全部实体区段；附近没有 Boss 时直接返回。抓取范围、时机、输入锁定、视角、手部与姿态表现均不变。
