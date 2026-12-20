# 设计说明

## 配色与状态

绿充沿用 Material 3 的颜色角色（`background`、`surface`、`primary`、`primaryContainer`、`secondaryContainer`、`onSurface`、`outlineVariant` 等），并给每个角色准备了灰白、红白、绿白三组值。主题定义在 `app/res/values/{colors,attrs,styles}.xml`。

| 状态判定 | 主题 | 主色 |
|---|---|---|
| `plugged == 0` 且 `percent > 20` | `Theme.GreenCharge.Gray` | `#4B5059` |
| `plugged == 0` 且 `percent <= 20` | `Theme.GreenCharge.Low` | `#B3261E` |
| `plugged != 0`（含已充满） | `Theme.GreenCharge.Charging` | `#146C43` |

所有主题都是高对比度浅色主题，并设置 `forceDarkAllowed=false`，以免系统深色模式改变规定的三套配色。

### 三套颜色

| 角色 | 灰白 | 红白 | 绿白 |
|---|---|---|---|
| background | `#F5F5F7` | `#FFF8F7` | `#F5FAF4` |
| surface | `#FFFFFF` | `#FFFFFF` | `#FFFFFF` |
| surfaceContainer | `#ECEEF1` | `#FBEDEA` | `#EAF3E9` |
| surfaceContainerHigh | `#E4E6EA` | `#F8E4E1` | `#E0EDE0` |
| onSurface | `#1B1D21` | `#221A19` | `#191D19` |
| onSurfaceVariant | `#5B5F66` | `#5D3F3C` | `#404A41` |
| primary | `#4B5059` | `#B3261E` | `#146C43` |
| onPrimary | `#FFFFFF` | `#FFFFFF` | `#FFFFFF` |
| primaryContainer | `#E1E3E8` | `#FFDAD6` | `#B9F2CC` |
| onPrimaryContainer | `#191C20` | `#410002` | `#00210F` |
| secondaryContainer | `#E2E5EA` | `#FFDAD6` | `#D0E8D4` |
| outline | `#8E9299` | `#8C716D` | `#6E7A71` |
| outlineVariant | `#D5D7DC` | `#E4C9C5` | `#BEC9BF` |

## 界面结构

- **顶部应用栏**：只显示当前页面名称（仪表盘 / 节电 / 设置）；充电记录页保留返回键、页面名、次数与清空操作。
- **仪表盘**：主色容器卡片（状态 + 环形电量仪表 + 3 项指标）、填充/描边按钮、六项「电池详情」数据卡片、曲线卡片、建议卡片。
- **节电页**：节电模式主卡片、按需出现的授权卡片、开关选项（亮度滑块 5%–50%，锁屏时长 5/15/30/60 秒，暂停自动同步，关闭触感与按键音，免打扰）、系统省电设置入口和原理说明。
- **设置页**：只保留充电提醒（80/90/100% 与 42°C）、可选的通知权限提示和关于卡片；关于卡片只显示版本与源码入口，不描述设计语言。
- **充电记录页**：进行中的充电置顶，其后是最多 20 条已结束记录；每条卡片显示时间、电量区间、时长、最高温度、平均功率与曲线。

控件都使用代码设置圆角、描边与主题色，避免依赖第三方 Material Components 库。环形仪表、曲线与背景光晕由自定义 `View` 绘制。

## 高斯模糊背景

- `BlurredAuraView` 位于主界面和充电记录页的最底层，铺满屏幕。
- 它先生成两张只含透明度的环境形状蒙版，再用 Android 框架的 `RenderScript` + `ScriptIntrinsicBlur` 做高斯模糊，缓存为 180×320 的位图。
- 绘制时用 `PorterDuffColorFilter(SRC_IN)` 把模糊蒙版染成当前实时调色板的 `primaryContainer` 与 `primary`，因此主题渐变时只需改颜色，不必每帧重新模糊。
- 主界面内容层背景透明，顶部栏透出光晕；底部导航使用 90% 不透明度的 `surfaceContainer` 叠加在光晕上。
- 如果设备或 ROM 不提供 RenderScript，`BlurredAuraView` 自动退回用 `RadialGradient` 绘制同样的环境光。

## 主题切换流程

1. 电池快照由 `ACTION_BATTERY_CHANGED` 的粘性广播和 `BatteryManager` 读取。
2. 当前状态映射为 `AppTheme.Mode`。Activity 只在 `onCreate` 时按初始模式 `setTheme`，之后不再因模式变化调用 `recreate()`。
3. 布局中由主题属性着色的 `TextView`/`ImageView` 在启动时记录各自对应的颜色角色；`AppTheme.findRole()` 把初始解析出的颜色映射回角色。
4. 模式改变时，`ValueAnimator` 在 520ms 内对 16 个颜色角色逐通道插值；每帧把文字色、图标色、卡片、按钮、分段控件、开关、滑块、系统栏、仪表、曲线和模糊光晕一起更新。
5. 不使用 `recreate()`，因此当前页签、滚动位置和插拔电瞬间的画面都不会丢失，也不会出现黑屏闪烁。
6. 充电记录页使用同一套插值逻辑；当充电状态变化时还会重建列表，让「进行中」记录及时变成已完成。

## 节电设置的生命周期

- **应用**：在 `OptimizeManager.sync()` 中，仅当「节电模式开 + 已接通电源 + 对应权限已授予」时修改系统设置。
- **保存原值**：第一次真正修改前，把原亮度、原亮度模式、原锁屏时间、自动同步开关、触感/系统音效开关或原勿扰过滤器保存到本地。
- **恢复**：模式关闭、拔下电源、应用回到前台检测到过期的活动状态或重启后发现未充电时恢复。所有设置写入都用 `SecurityException` 保护；权限被撤销时不会崩溃。
- **范围**：亮度、自动亮度模式、锁屏超时、账户自动同步、触感与系统按键音、勿扰状态。应用不会尝试关闭网络、杀进程或修改 CPU 调度。
- **默认策略**：节电模式本身默认关闭；开启后原来的调暗屏幕和缩短锁屏默认启用，新增加的「暂停自动同步」和「关闭触感与按键音」默认启用，免打扰仍为可选。每项都可以在节电页单独关闭。

## 页面切换动画

- 三个底部导航页始终留在视图树中，切换时只改变可见性、透明度与水平位移，不重建页面。
- 过渡分两段：当前页在 90ms 内淡出并反向侧移 55% 的距离，随后目标页在 250ms 内从导航方向滑入并淡入（共 340ms）。
- 目标页按页签顺序决定方向：向右切换时从右侧进入，向左切换时从左侧进入；使用 `AccelerateInterpolator` / `DecelerateInterpolator` 模拟 Material 的加速淡出、减速进入。
- 动画期间为页面启用临时硬件层，结束后移除；每次切换递增令牌，快速连点时旧动画的回调会失效，新动画从当前逻辑页签重新开始。
- 顶部页面名淡入并上移归位，底部导航选中胶囊缩放淡入。主题渐变与页面切换动画可以同时运行，互不覆盖状态。
- 充电记录页是独立 Activity，使用 `overridePendingTransition` 与四份 `res/anim/page_*.xml` 实现左右滑动加透明度过渡。

## 充电记录

记录保存在 `SharedPreferences("greencharge_sessions")` 的 JSON 中：

- `active_session`：当前正在进行的充电。
- `finished_sessions`：最多 20 条已结束记录。
- 采样：电量变化、温度变化 ≥ 1°C，或到达采样间隔（常规 60 秒；样本超过 240 条后放慢到 180 秒）时追加；达到 420 条时把较早的样本做一次二分抽稀。长时间充电不会无限增长。
- 拔下电源或服务被重建时自动补上结束样本；过期的活动记录会以最后一次样本结束，避免记录丢失。

## 剩余时间估算

1. 优先使用 `BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER`（或只读 sysfs 中的 `charge_counter` / `charge_full`）和当前电流，计算剩余容量与满电容量。
2. 如果只有库仑计与当前电量百分比，则按比例推算满电容量。
3. 都没有时，若本次充电已经有至少 3 分钟的采样并且电量上涨 ≥ 1%，用百分比对时间的斜率估算。
4. 前 10 分钟内仍无可用数据时显示「计算中」，之后显示「—」。

## 通知

- `charging_monitor`：低重要性、无声音、无震动、不可滑除的前台服务通知，内容为电量、功率、温度与预计时间。
- `charging_alerts`：高重要性的提醒渠道，用于目标电量与高温提醒。
- 每轮充电对每个提醒只触发一次；提醒开关或目标值改变时会重置对应标志。
