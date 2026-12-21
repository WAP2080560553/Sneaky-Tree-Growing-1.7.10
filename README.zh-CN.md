# Sneaky Tree Growing — Minecraft 1.7.10 移植版

简体中文 | [English](README.md)

这是 [Qubik-Studios/Sneaky-Tree-Growing](https://github.com/Qubik-Studios-old-do-not-use/Sneaky-Tree-Growing)
从 Minecraft 1.19（Forge 41）到 Minecraft 1.7.10（Forge 10.13.4.1614）的移植版本。

潜行站在可生长方块附近，它们就会被缓慢施加骨粉效果，与原版行为一致：
`Tree-Meal-Chance` 的值除以 120 即为每 tick 的触发概率，扫描范围是以玩家上方一格为中心、
边长为 `Tree-Meal-Radius` 的立方体。

## 下载

从 [Releases](https://github.com/WAP2080560553/Sneaky-Tree-Growing-1.7.10/releases/latest) 下载 jar，
或从任意一次 [Actions 构建](https://github.com/WAP2080560553/Sneaky-Tree-Growing-1.7.10/actions/workflows/build.yml)
的 `sneaky_tree_growing-1.7.10` 产物下载。

放入 1.7.10 Forge 客户端或服务端的 `.minecraft/mods` 目录即可。

每次推送到 `main` 都会由 CI 构建；推送 `v*` 标签会额外发布一个附带 jar 的 Release。

## 运行要求

| 项目 | 要求 |
|---|---|
| Minecraft | 1.7.10 |
| Forge | 10.13.4.1614 或更新 |
| Java | 8（构建模组需要 JDK 25） |

## 项目说明
本项目主要由 AI 生成代码开发，兼容性和使用体验可能不够完善。欢迎提交 Issue 或 PR。

### 版本号说明

版本号为 `0.0.2-GTNH`，遵循 GTNH 附属模组的命名约定
（`<mc版本>-<模组版本>`，因此游戏内显示为 `1.7.10-0.0.2-GTNH`）。
起始版本定为 `0.0.1` 而不是 `1.10.0`，因为这是独立的移植版、有自己的更新历史，
并非 1.19 发布线的延续。

## 工作原理

每个玩家 tick（服务端，`TickEvent.Phase.END`）：

1. 若玩家未潜行，清除其 Forge 实体数据上的 `isSneaked` 闩锁，本次不做任何事。
2. 否则以 `Tree-Meal-Chance / 120` 的概率，且仅在闩锁尚未置位时，置位闩锁并执行扫描。
3. 扫描以玩家上方一格为中心、边长 `Tree-Meal-Radius` 的立方体。每个匹配
   `Block-List` 或 `Tag-List` 的非空气方块会被施加一次骨粉效果。
4. 若开启 `Use-Inventory-Bone-Meal`，每次成功生效消耗一个骨粉，背包耗尽时提示玩家。
5. 若开启 `Remove-Hunger`，成功生效时额外扣除饥饿值。

`isSneaked` 闩锁意味着效果在一次潜行过程中只触发一次，而非每 tick 触发——这是原版行为，
刻意保留。

## 配置

首次启动时会在 `config/Qubik Studios Mods/SneakyTreeGrowing/` 下生成两个文件。

### `main.cfg`

| 键 | 默认值 | 范围 | 含义 |
|---|---|---|---|
| `Tree-Meal-Radius` | `6` | 1–1000 | 扫描立方体的边长 |
| `Tree-Meal-Chance` | `15` | 1–100 | 除以 120 得到每 tick 触发概率 |
| `Use-Inventory-Bone-Meal` | `false` | | 每次生效消耗一个骨粉 |
| `Remove-Hunger` | `true` | | 生效时扣除饥饿值 |

### `blockList.cfg`

| 键 | 默认值 |
|---|---|
| `Block-List` | `minecraft:brown_mushroom`、`minecraft:red_mushroom`、`minecraft:wheat`、`minecraft:carrots`、`minecraft:potatoes`、`minecraft:melon_stem`、`minecraft:pumpkin_stem`、`minecraft:nether_wart`、`minecraft:cocoa`、`minecraft:reeds` |
| `Tag-List` | `minecraft:crops`、`minecraft:saplings` |

`Block-List` 的条目是方块注册名，例如 `minecraft:wheat` 或 `myMod:myCrop`。
匹配基于注册名，部分匹配同样有效。

## 与 1.19 版本的差异

以下差异由目标平台决定，并非风格选择。

### 1.7.10 没有方块标签（block tag）

1.19 通过方块标签系统解析 `Tag-List` 条目。1.7.10 没有标签，因此上游默认值中用到的两个标签
改为依据方块类层次来模拟——这也正是 1.7.10 中模组作物实际构建的方式：

| `Tag-List` 条目 | 匹配对象 |
|---|---|
| `minecraft:crops` | 所有 `BlockCrops` 子类，加上注册了 `crop*` 矿辞名的方块，加上类名含 "crop" 的方块，再加上树上挂的果子（见 `minecraft:fruits`） |
| `minecraft:saplings` | 所有 `BlockSapling` 子类，加上 `treeSapling` 矿辞名，加上类名含 "sapling" 的方块 |
| `minecraft:fruits` | 类名含 "fruit" 的方块——即 Pam's HarvestCraft 果树上挂的果子 |
| 其它任意值 | 该 **矿辞名**，例如 `treeSapling`、`cropWheat`、`logWood` |

类层次匹配是模组作物无需逐个登记就能生效的原因：Pam's HarvestCraft 的 120 种作物
全部是 `BlockPamCrop extends BlockCrops`，所以 `minecraft:crops` 一次性覆盖了它们全部。
Pam 的水果树苗继承的是 `BlockFlower` 而非 `BlockSapling`（为了支持花盆），
这就是类名检查与 `instanceof` 判断并存的原因。

`minecraft:fruits` 的存在是因为果子根本不属于作物。Pam 的 `BlockPamFruit extends Block`、
`BlockPamFruitingLog extends BlockRotatedPillar`——两者都没有实现 `IGrowable`、`IPlantable`
或 `BlockCrops`，HarvestCraft 也没有为它们注册任何矿辞名。但它们会通过 HarvestCraft 自己的
`BonemealEvent` 处理器响应骨粉，所以只要在这里被选中，就能正常生长。
1.7.10 唯一可用的判断信号就是类名，这与上面作物、树苗所用的是同一套启发式判断。

因此 `Tag-List` 是 1.7.10 上做跨模组兼容的天然位置，因为大多数 1.7.10 模组
都会把作物和树苗注册进矿辞。

需要注意，Forge 注册的 `cropWheat` / `cropPotato` / `cropCarrot` 矿辞名指向的是
**食物物品**（`Items.wheat`、`Items.potato`、`Items.carrot`），而不是作物方块。
因此它们永远无法匹配方块，这也是这里必须用 `BlockCrops` 检查来覆盖原版作物的原因。

### 1.7.10 中不存在的方块

上游默认列表包含 `minecraft:bamboo`、`minecraft:big_dripleaf`、
`minecraft:small_dripleaf` 和 `minecraft:beetroots`。它们都是 1.9+ 的内容，
已从本移植版的默认值中移除。

上游默认值还使用了 `minecraft:wheat_seeds`，但那是物品而非方块。1.7.10 匹配的是方块，
因此默认值改为 `minecraft:wheat`。

### 配置格式

1.7.10 的 `net.minecraftforge.common.config.Configuration` 只能写出旧式 `.cfg` 格式，
所以文件是 `main.cfg` 和 `blockList.cfg`，而非 `main.toml` 和 `blockList.toml`。
键名与默认值除此之外完全一致。

### Tick 事件总线

在 1.7.10 中 `TickEvent` 发布在 `FMLCommonHandler.instance().bus()` 上，
而不是 `MinecraftForge.EVENT_BUS`。注册到 Forge 总线上能正常编译、正常加载，
但监听器永远不会被触发。本模组注册在 FML 总线上。

### 饥饿值

1.7.10 的 `FoodStats#setFoodLevel` 标注为 `@SideOnly(Side.CLIENT)`，无法在服务端调用。
本移植版通过给 `FoodStats#addStats` 传入负值达到相同效果。

### 骨粉物品

1.7.10 没有 `Items.BONE_MEAL`；骨粉是 `new ItemStack(Items.dye, 1, 15)`。

## 修复的上游缺陷

以下都是 1.19 代码中的真实缺陷，逐字移植会被一并带入。

1. **每个匹配条目都会触发一次效果。** 上游 `Core.execute` 遍历 `Block-List` 与 `Tag-List`
   的每个条目并逐个调用 `mealLocation`，于是一个同时命中方块条目和标签条目的方块
   每轮扫描会被施加两次骨粉。本移植版只匹配一次、施加一次。
2. **即使没有生长也会消耗骨粉。** 上游先调用 `boneMealEffect`、之后才检查背包，
   于是在开启 `Use-Inventory-Bone-Meal` 时，背包空了仍能免费施肥，
   而施肥失败反而照样扣掉一个物品。本移植版先检查背包，且仅在成功时消耗。
3. **`Math.random() * 1` 恒为 `0`。** 上游的
   `int remove = food.getFoodLevel() - ((int)(Math.random() * (1)) + 1)`
   永远得到 `foodLevel - 1`，所谓"随机"扣饥饿其实是固定值。
   为保持行为一致此处原样保留，但在此注明。
4. **`addChatMessage` 对无网络处理器的玩家抛 NPE。**
   `EntityPlayerMP#addChatMessage` 直接解引用 `playerNetServerHandler` 而不判空，
   对尚未完全连接的玩家会抛异常。本移植版加了保护。

## 构建

构建需要 JDK 25 来**运行 Gradle**（RetroFuturaGradle 编译于较新的 JVM），
以及 JDK 8 toolchain 来编译模组。toolchain 自动探测会找到本机已安装的 JDK 8；
在 CI 上 JDK 位于工具缓存而非厂商目录，因此工作流通过
`org.gradle.java.installations.paths` 显式传入 JDK 8 路径。

```bash
export JAVA_HOME="C:/Program Files/Zulu/zulu-25"
./gradlew build
```

产物位于 `build/libs/`。

在开发客户端中试用：

```bash
./gradlew runClient
```

`runServer` 需要 `run/eula.txt` 内容为 `eula=true`。

## 验证情况

本移植版在真实 `WorldServer` 的超平坦世界上测试过，不只是编译通过：

| 场景 | 结果 |
|---|---|
| `Use-Inventory-Bone-Meal = false` | 9/9 未成熟小麦推进生长，石头对照方块未被影响，饥饿 20 → 19 |
| `Use-Inventory-Bone-Meal = true`，5 个骨粉 | 恰好 5 株作物生长，背包清空至 0 |
| 松开潜行后的闩锁复位 | `isSneaked` 恢复为 `false` |
| 模组作物（`minecraft:` 之外的 `BlockCrops` 子类） | 匹配成功，9/9 生长，石头/泥土未匹配 |
| HarvestCraft 式树上果子（普通 `Block`，类名 `*Fruit`，通过 `BonemealEvent` 生长） | 匹配成功，5/5 成熟，无关对照方块未被影响 |
| 同样的果子测试，但关闭果子匹配 | 400 次扫描中 0/5 成熟——精确复现了用户报告的缺陷 |

## 与 Pam's HarvestCraft 的兼容性

已针对 `harvestcraft-1.3.15-GTNH.jar` 测试。

**作物。** `BlockPamCrop extends BlockCrops implements IPlantable`，
因此默认 `Tag-List` 无需任何配置即可覆盖全部 120 种作物。

**树苗。** 继承 `BlockFlower`，由 `saplings` 的类名检查覆盖。

**树上果子。** 成熟果树上挂的果子是 `BlockPamFruit extends Block`；挂果原木的树干是
`BlockPamFruitingLog extends BlockRotatedPillar`。两者都不是作物，都没有实现 `IGrowable`，
HarvestCraft 也没有为它们注册矿辞名，所以早先的版本完全跳过了它们——从来没有给它们施过骨粉。
现在通过 `minecraft:fruits` 处理，它已在默认 `Tag-List` 中，同时也包含在
`minecraft:crops` 条目里，因此已有配置无需修改即可生效。
只要方块被选中，实际的生长由 HarvestCraft 自己的 `BonemealEvent` 处理器完成。

如果某个模组的作物仍然不受影响，可以把它的方块注册名加入 `Block-List`
（例如 `harvestcraft:pamblackberryCrop`），或把它的矿辞名加入 `Tag-List`。

## 许可协议

LGPL-3.0，与上游一致。详见 [LICENSE](LICENSE)。

本移植版基于 Qubik Studios 的 Sneaky Tree Growing 修改而来，
原项目以 LGPL-3.0 授权。依据 LGPL-3.0，本移植版的完整源代码随附提供，
修改记录见本文件与版本历史。

> 本衍生作品的作者本人支持 [MIT + NO CLAUDE 协议（MITNC-1.0）](https://github.com/the-shop/mitnc)。
> 本声明不改变本移植版的许可协议，本移植版仍按上游要求保持 LGPL-3.0。
