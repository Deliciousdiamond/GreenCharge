# 绿充 · GreenCharge

一款在手机上本地运行的充电监测与轻量节电工具。Material Design 3 风格，使用纯 Android 框架 API 编写，**不申请联网权限，也没有广告或统计**。

`Android 8.0+` · `targetSdk 29` · `Material 3` · `MIT`

## 功能

- **仪表盘**：大号环形仪表实时显示电量、充电功率、电池温度、充电类型与充满时间估算；下方「电池详情」还列出电池电压、充电电流、电池健康、电池技术、本次充电时长与本次充入电量。
- **三套自适应配色**：界面随电池状态自动切换，配色完全由 Material 3 颜色角色驱动。切换时所有颜色在约 0.5 秒内平滑渐变，不重建界面，插上充电器时不会黑屏闪烁。
- **高斯模糊背景**：顶部与底部有由 RenderScript 高斯模糊生成的环境光晕，顶栏与底部导航透出柔和的主题色；不支持 RenderScript 的设备自动回退到柔和径向渐变。
- **丝滑的页面切换**：底部导航切换采用「旧页淡出 → 新页按方向滑入并淡入」的 340ms 过渡，顶部标题和导航胶囊联动；进入/退出充电记录页也有滑动淡入淡出。切换过程中保留各页滚动位置，不会重建界面。

  | 状态 | 配色 |
  |---|---|
  | 未在充电，电量高于 20% | 灰白 |
  | 未在充电，电量 ≤ 20% | 红白 |
  | 接通电源（包括已充满） | 绿白 |

- **强力充电节电**：接通电源后可按选择自动调暗屏幕（最低 5%）、关闭自动亮度、缩短自动锁屏（5 / 15 / 30 / 60 秒）、暂停账户自动同步、关闭触感与系统按键音，以及开启免打扰。暂停自动同步和关闭触感/按键音默认开启，可在节电页单独关闭；拔下电源、关闭模式或重启后会自动恢复原系统设置。
- **充电记录**：自动记录每次充电的起止时间、电量区间、时长、最高温度、平均功率与电量曲线；保留最近 20 次已结束记录，并显示正在进行的充电。记录可一键清空。
- **充电提醒**：到达 80% / 90% / 100% 目标电量时提醒一次；电池达到 42°C 时提醒一次。目标电量只提醒，不会强制停止充电。
- **后台充电守护**：连接电源时启动低打扰的前台服务，拔下后自动结束；重启后若仍在充电会恢复监测。不使用常驻唤醒锁。
- **本地与隐私**：不申请 `INTERNET` 权限；所有设置和充电记录都只保存在本机的 `SharedPreferences` 中。

## 界面预览

应用使用单 Activity 加三个底部导航页：**仪表盘**、**节电**、**设置**，另有充电记录页。顶部栏只显示当前页面名称（如「仪表盘」），不再显示应用名、副标题或品牌图标。核心组件遵循 Material 3 的视觉语言：

- 圆角卡片（24–28dp）、色调容器、描边卡片与胶囊按钮；
- 环形电量仪表、平滑的面积折线图、六项电池详情数据；
- 半透明底部导航与高斯模糊环境光晕；
- 淡出—滑入式页面切换动画与联动标题、导航胶囊；
- 带胶囊选中指示器的底部导航、MD3 风格分段按钮、开关和滑块；
- 顶部应用栏、历史记录页与原生通知。

详细配色值、阈值与设计说明见 [docs/DESIGN.md](docs/DESIGN.md)。

## 安装

从 [Releases](https://github.com/Deliciousdiamond/GreenCharge/releases/tag/v1.3.0) 下载 [GreenCharge-1.3.0.apk](https://github.com/Deliciousdiamond/GreenCharge/releases/download/v1.3.0/GreenCharge-1.3.0.apk) 后安装即可。要求 Android 8.0（API 26）或更高版本。对应的 SHA-256 校验文件也随 Release 提供。

- 首次开启「充电节电模式」时，应用会把您带到系统的「修改系统设置」页面。只有允许后，调暗屏幕、缩短锁屏、关闭触感与系统按键音才会生效；暂停自动同步不需要这项特殊权限。
- 开启免打扰时，需要额外允许「勿扰权限」。
- 在 Android 13 及以上版本首次启动时，系统会请求通知权限；若误点拒绝，可在绿充的「设置 → 通知权限」中前往开启。
- 如果曾经安装过用其他签名构建的版本，需要先卸载旧版再安装。

## 权限说明

| 权限 | 用途 |
|---|---|
| `FOREGROUND_SERVICE` | 充电期间在后台持续监测并显示状态通知 |
| `WRITE_SETTINGS` | 仅在节电模式开启且充电时调整亮度、锁屏时间、触感与系统按键音，随后恢复 |
| `READ_SYNC_SETTINGS` / `WRITE_SYNC_SETTINGS` | 仅在节电模式开启且充电时暂停账户自动同步，随后恢复；用于读取原来的同步状态 |
| `ACCESS_NOTIFICATION_POLICY` | 仅在勾选「免打扰」并获授权后临时切换勿扰状态 |
| `POST_NOTIFICATIONS` | 显示充电状态通知与到达目标电量/高温提醒 |
| `RECEIVE_BOOT_COMPLETED` | 重启后恢复充电监测，或恢复遗留在系统里的节电设置 |

应用**没有**声明网络、短信、通讯录、位置、存储或无障碍权限。

## 节电原理与系统边界

绿充只使用 Android 允许普通应用修改的设置：

- 屏幕通常是手机最大的耗电来源。调暗屏幕、关闭自动亮度、缩短亮屏时间能直接降低充电时使用手机的功耗。
- 免打扰可以减少通知亮屏、声音和震动带来的唤醒。
- 暂停账户自动同步能减少后台联网与周期唤醒；关闭触感与系统按键音可减少震动马达和扬声器耗电。
- 监测服务本身不联网、不持有常驻唤醒锁，大部分数据来自系统电池广播，通知也只在内容变化时更新。
- 剩余时间优先用库仑计数据（`BatteryManager` 的充电电流，以及计数/满电容量；若系统属性不提供，会尝试只读 `sysfs`）估算；都不可用时，才使用本次充电已记录的电量斜率。因此它只是一个估计值。

Android 不允许没有 Root 的普通应用直接关闭 Wi‑Fi/移动数据、强制停止其他应用或限制 CPU。绿充不会绕过这些限制，也没有 Root 功能。

## 构建

项目故意不使用 Gradle：只有 Java、Android SDK 命令行工具和 bash。构建方法与环境变量见 [BUILDING.md](BUILDING.md)。

```bash
mkdir -p keystore && cp .env.example .env   # 填写 KEYSTORE_PASS
./scripts/generate-keystore.sh
export ANDROID_JAR="$HOME/Android/Sdk/platforms/android-29/android.jar"
export PATH="$HOME/Android/Sdk/build-tools/34.0.0:$PATH"
export LAMBDA_STUBS="$HOME/Android/Sdk/build-tools/34.0.0/core-lambda-stubs.jar"
./build.sh
```

产物位于 `build/GreenCharge-1.3.0.apk`。构建脚本会读取本地 `.env`；`keystore/`、`.env` 和 `build/` 都已在 `.gitignore` 中排除。

## 项目结构

```text
app/
  AndroidManifest.xml
  res/
    layout/      三个页面、顶部栏、底部导航、历史记录与列表项
    anim/        充电记录页进入/退出的滑动淡入淡出
    values/      Material 3 角色 → 灰白/红白/绿白三套主题、字符串、样式
    drawable/    自绘矢量图标与自适应启动图标
  src/com/deliciousdiamond/greencharge/
    MainActivity.java          三页主界面、运行时主题渐变与仪表盘
    HistoryActivity.java       充电记录页（同样支持主题渐变）
    MonitorService.java        充电监测前台服务
    OptimizeManager.java       节电设置的保存、应用与恢复
    BatterySnapshot.java       电池快照与充满时间估算
    SessionStore.java          充电记录持久化
    SysfsBattery.java          可选的只读库仑计回退
    NotificationHelper.java    通知渠道与通知构建
    PowerConnectionReceiver.java / BootReceiver.java
    BatteryGaugeView.java / SparklineView.java / BlurredAuraView.java
docs/DESIGN.md
build.sh
scripts/generate-keystore.sh
```

## 已知边界

- 部分设备不提供充电电流或库仑计，此时功率会显示「—」，充满时间会先显示「计算中」，待本次采样出现足够变化后改为估算值或「—」。
- 高斯模糊依赖 Android 框架的 RenderScript（API 26+）。如果设备或 ROM 不支持，会退回不使用 RenderScript 的径向渐变背景，界面功能不受影响。
- 暂停自动同步可能延后邮件、云备份等账户同步；关闭触感与按键音会关闭系统触摸震动和按键音。两项都可在节电页随时关闭；若在充电期间强制卸载应用，系统设置可能需要到系统设置中手动恢复。
- 系统或厂商对后台服务的限制可能影响长时间锁屏后的监测；应用已使用前台服务并在充电时自动启动，但不会申请忽略电池优化。
- 本版本面向手机，最低 Android 8.0，目标 API 29。

## 许可

[MIT](LICENSE)
