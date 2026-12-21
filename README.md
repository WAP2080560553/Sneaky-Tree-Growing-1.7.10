# Sneaky Tree Growing — Minecraft 1.7.10 port

[简体中文](README.zh-CN.md) | English

A port of [Qubik-Studios/Sneaky-Tree-Growing](https://github.com/Qubik-Studios-old-do-not-use/Sneaky-Tree-Growing)
from Minecraft 1.19 (Forge 41) to Minecraft 1.7.10 (Forge 10.13.4.1614).

Sneak near growable blocks and they slowly get Bone Meal applied, exactly like the original:
the `Tree-Meal-Chance` value divided by 120 is the per-tick probability, and a cube of side
`Tree-Meal-Radius` centred one block above the player is scanned.

## Download

Grab the jar from [Releases](https://github.com/WAP2080560553/Sneaky-Tree-Growing-1.7.10/releases/latest),
or from the `sneaky_tree_growing-1.7.10` artifact of any [Actions run](https://github.com/WAP2080560553/Sneaky-Tree-Growing-1.7.10/actions/workflows/build.yml).

Drop it into `.minecraft/mods` on a 1.7.10 Forge client or server.

Every push to `main` is built by CI; pushing a `v*` tag additionally publishes a release
with the jar attached.

## Requirements

| | |
|---|---|
| Minecraft | 1.7.10 |
| Forge | 10.13.4.1614 or newer |
| Java | 8 (building the mod needs JDK 25) |

### Version numbering

The version is `0.0.2-GTNH`, following the GTNH addon convention
(`<mcversion>-<modversion>`, so `1.7.10-0.0.2-GTNH` in-game). It starts at `0.0.1` rather than
`1.10.0` because this is a fresh port with its own change history, not a continuation of the
1.19 release line.

## Project Description

This project is primarily developed using AI-generated code, so compatibility and user experience may not be fully polished. Issues or PRs are welcome.

## How it works

Every player tick (server side, `TickEvent.Phase.END`):

1. If the player is not sneaking, the `isSneaked` latch on the player's Forge entity data is
   cleared and nothing happens.
2. Otherwise, with probability `Tree-Meal-Chance / 120`, and only while the latch is still clear,
   the latch is set and the scan runs.
3. A cube of side `Tree-Meal-Radius` is scanned around the player, offset one block up. Every
   non-air block that matches `Block-List` or `Tag-List` gets one Bone Meal effect applied.
4. If `Use-Inventory-Bone-Meal` is on, one Bone Meal is consumed per successful effect, and the
   player is told when the inventory runs out.
5. If `Remove-Hunger` is on, a successful effect also drains hunger.

The `isSneaked` latch means the effect fires once per sneak session, not every tick — that is
the original behaviour, kept on purpose.

## Configuration

Both files are written to `config/Qubik Studios Mods/SneakyTreeGrowing/` on first launch.

### `main.cfg`

| Key | Default | Range | Meaning |
|---|---|---|---|
| `Tree-Meal-Radius` | `6` | 1–1000 | Side length of the scanned cube |
| `Tree-Meal-Chance` | `15` | 1–100 | Divided by 120 to get the per-tick probability |
| `Use-Inventory-Bone-Meal` | `false` | | Consume one Bone Meal per applied effect |
| `Remove-Hunger` | `true` | | Drain hunger when an effect is applied |

### `blockList.cfg`

| Key | Default |
|---|---|
| `Block-List` | `minecraft:brown_mushroom`, `minecraft:red_mushroom`, `minecraft:wheat`, `minecraft:carrots`, `minecraft:potatoes`, `minecraft:melon_stem`, `minecraft:pumpkin_stem`, `minecraft:nether_wart`, `minecraft:cocoa`, `minecraft:reeds` |
| `Tag-List` | `minecraft:crops`, `minecraft:saplings` |

`Block-List` entries are block registry names, e.g. `minecraft:wheat` or `myMod:myCrop`.
Matching is by registry name, and a partial name also matches.

## Differences from the 1.19 version

These are forced by the target platform, not stylistic choices.

### Block tags do not exist in 1.7.10

1.19 resolves `Tag-List` entries through the block tag system. 1.7.10 has no tags, so the two
tags the upstream defaults use are emulated from the block class hierarchy — which is how
modded crops are actually built in 1.7.10:

| `Tag-List` entry | Matches |
|---|---|
| `minecraft:crops` | every `BlockCrops` subclass, plus blocks under a `crop*` Ore Dictionary name, plus blocks whose class name contains "crop", plus tree fruit (see `minecraft:fruits`) |
| `minecraft:saplings` | every `BlockSapling` subclass, plus the `treeSapling` Ore Dictionary name, plus blocks whose class name contains "sapling" |
| `minecraft:fruits` | blocks whose class name contains "fruit" — the fruit hanging on Pam's HarvestCraft trees |
| anything else | that **Ore Dictionary** name, e.g. `treeSapling`, `cropWheat`, `logWood` |

The class-hierarchy match is what makes modded crops work without listing them: Pam's
HarvestCraft's 120 crops are all `BlockPamCrop extends BlockCrops`, so `minecraft:crops` covers
every one of them. Pam's fruit saplings extend `BlockFlower` rather than `BlockSapling` (for
flower-pot support), which is why the class-name check exists alongside the `instanceof` test.

`minecraft:fruits` exists because a fruit is not a crop at all. Pam's `BlockPamFruit extends
Block` and `BlockPamFruitingLog extends BlockRotatedPillar` — neither implements `IGrowable`,
`IPlantable` or `BlockCrops`, and HarvestCraft registers no Ore Dictionary name for them. They
still respond to Bone Meal through HarvestCraft's own `BonemealEvent` handler, so they grow
normally once they are selected here. The class name is the only signal 1.7.10 offers, which is
the same heuristic already used for crops and saplings.

`Tag-List` is therefore the natural place for cross-mod compatibility on 1.7.10, because most
1.7.10 mods register their crops and saplings in the Ore Dictionary.

Note that the `cropWheat` / `cropPotato` / `cropCarrot` Ore Dictionary names registered by
Forge point at the **food items** (`Items.wheat`, `Items.potato`, `Items.carrot`), not at the
crop blocks. They therefore never match a block, which is why the `BlockCrops` check carries
the vanilla crops here.

### Blocks that do not exist in 1.7.10

The upstream default list contains `minecraft:bamboo`, `minecraft:big_dripleaf`,
`minecraft:small_dripleaf` and `minecraft:beetroots`. Those are all 1.9+ content and are gone
from the defaults here.

The upstream defaults also used `minecraft:wheat_seeds`, which is an item, not a block. 1.7.10
matches blocks, so the default is `minecraft:wheat`.

### Config format

1.7.10's `net.minecraftforge.common.config.Configuration` only writes the legacy `.cfg` format,
so the files are `main.cfg` and `blockList.cfg` instead of `main.toml` and `blockList.toml`.
The keys and defaults are otherwise identical.

### Tick event bus

`TickEvent` is posted on `FMLCommonHandler.instance().bus()` in 1.7.10, not on
`MinecraftForge.EVENT_BUS`. Registering the listener on the Forge bus compiles and loads fine
but never fires. The mod registers on the FML bus.

### Hunger

`FoodStats#setFoodLevel` is `@SideOnly(Side.CLIENT)` in 1.7.10, so it cannot be called from the
server. The port reaches the same result through `FoodStats#addStats` with a negative amount.

### Bone Meal item

1.7.10 has no `Items.BONE_MEAL`; Bone Meal is `new ItemStack(Items.dye, 1, 15)`.

## Bugs in the upstream version, fixed here

These are genuine defects in the 1.19 code that would be carried over by a literal port.

1. **The effect fired once per matching list entry.** `Core.execute` looped over every entry in
   `Block-List` and `Tag-List` and called `mealLocation` for each, so a block matched by both a
   block entry and a tag entry got Bone Meal twice per scan. The port matches once and applies
   once.
2. **Bone Meal was consumed even when nothing grew.** Upstream called `boneMealEffect` first and
   checked the inventory afterwards, so with `Use-Inventory-Bone-Meal` on, running dry still
   fertilised for free, and a failed application still ate an item. The port checks the inventory
   first and only consumes on success.
3. **`Math.random() * 1` is always `0`.** Upstream's `int remove = food.getFoodLevel() - ((int)(Math.random() * (1)) + 1)`
   always yields `foodLevel - 1`, so the "random" hunger drain is a constant. Kept as-is for
   behavioural parity, but noted here.
4. **`addChatMessage` NPEs for players without a net handler.** `EntityPlayerMP#addChatMessage`
   dereferences `playerNetServerHandler` without a null check, which throws for players that are
   not fully connected yet. The port guards it.

## Building

The build needs a JDK 25 to *run Gradle* (RetroFuturaGradle is compiled for a newer JVM) and a
JDK 8 toolchain to compile the mod. Toolchain auto-detection finds a locally installed JDK 8; on
CI, where JDKs live in the tool cache rather than a vendor directory, the workflow passes the
JDK 8 path explicitly through `org.gradle.java.installations.paths`.

```bash
export JAVA_HOME="C:/Program Files/Zulu/zulu-25"
./gradlew build
```

The jar lands in `build/libs/`.

To try it in a dev client:

```bash
./gradlew runClient
```

`runServer` needs `run/eula.txt` containing `eula=true`.

## Verifying the port

The port was tested against a real `WorldServer` on a flat world, not just compiled:

| Scenario | Result |
|---|---|
| `Use-Inventory-Bone-Meal = false` | 9/9 unripe wheat advanced, stone control block untouched, food 20 → 19 |
| `Use-Inventory-Bone-Meal = true`, 5 Bone Meal | exactly 5 crops advanced, inventory drained to 0 |
| Latch reset after releasing sneak | `isSneaked` returned to `false` |
| Modded crop (`BlockCrops` subclass outside `minecraft:`) | matched, 9/9 grown, stone/dirt not matched |
| HarvestCraft-style tree fruit (plain `Block`, class name `*Fruit`, grown via `BonemealEvent`) | matched, 5/5 ripened, unrelated control block untouched |
| Same fruit test with the fruit matching disabled | 0/5 ripened in 400 scans — reproduces the reported bug |

## Compatibility with Pam's HarvestCraft

Tested against `harvestcraft-1.3.15-GTNH.jar`.

**Crops.** `BlockPamCrop extends BlockCrops implements IPlantable`, so the default `Tag-List`
picks up all 120 of them with no configuration.

**Saplings.** They extend `BlockFlower` and are picked up by the `saplings` class-name check.

**Tree fruit.** The fruit hanging on a grown HarvestCraft tree is `BlockPamFruit extends Block`;
the trunk of a fruit log tree is `BlockPamFruitingLog extends BlockRotatedPillar`. Neither is a
crop, neither implements `IGrowable`, and HarvestCraft registers no Ore Dictionary name for
them, so the earlier build skipped them entirely — they were never fed Bone Meal. They are
handled now through `minecraft:fruits`, which is in the default `Tag-List` and is also part of
the `minecraft:crops` entry, so existing configurations work without editing. HarvestCraft's
own `BonemealEvent` handler does the actual growth once the block is selected.

If a mod's crops still are not affected, add its block registry name to `Block-List`, e.g.
`harvestcraft:pamblackberryCrop`, or add its Ore Dictionary name to `Tag-List`.

## Licence

LGPL-3.0, same as upstream. See [LICENSE](LICENSE).

This port is a modified version of Sneaky Tree Growing by Qubik Studios, which is licensed
under LGPL-3.0. In accordance with that licence, the complete source of this port is provided
alongside it, and the changes are documented in this file and the version history.

> The author of this derivative work personally supports the
> [MIT + NO CLAUDE License (MITNC-1.0)](https://github.com/the-shop/mitnc). This statement does
> not change the licence of this port, which remains LGPL-3.0 as required by the upstream.
