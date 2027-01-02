# Encumbrance

**Carry weight that finally matters.**

Encumbrance is a Forge 1.20.1 mod that adds a configurable inventory weight system for survival-focused servers and modpacks. Players can carry freely up to a configured threshold, then gradually receive movement penalties as their load gets heavier.

Built for server owners, pack makers, and survival communities that want logistics, preparation, and inventory choices to feel meaningful without turning gameplay into a spreadsheet.

## Highlights

- Configurable carried-weight system
- Balanced default weights for vanilla Minecraft items
- Automatic config generation for every vanilla item
- Weights for modded items, one by one or by mod or item tag
- Smooth movement penalties above the configured threshold
- Optional realism mode for heavier sprint, jump, and hunger effects
- Multiplayer-safe server-side calculation
- Runtime reload command for quick tuning

## Requirements

- Minecraft `1.20.1`
- Forge `47.4.20`
- Java `17`

## Installation

1. Install Minecraft Forge `47.4.20` for Minecraft `1.20.1`.
2. Download or build the Encumbrance jar.
3. Place the jar into the `mods` folder on the server and each client.
4. Start the game or server once to generate the config.
5. Edit `config/encumbrance-common.toml` to tune weights and penalties.
6. Restart, or run `/encumbrance reload` in game.

## Player Experience

Encumbrance is designed to be felt, not fought.

Players below the configured weight threshold move normally. As they carry more, movement slows gradually until the configured maximum penalty is reached. This keeps the system readable and fair while still rewarding planning, storage, mounts, roads, and teamwork.

## Commands

`/encumbrance weight`

Shows the player's current carried weight, the weights where the slowdown starts and peaks, and how much slower they are right now. With the default settings the penalty tops out at 25%.

Permission: all players

`/encumbrance reload`

Reloads the common config and clears cached weight totals.

Permission: operator level 2

## Configuration

The config is generated at:

```text
config/encumbrance-common.toml
```

Default general settings:

```toml
enableSystem = true
realismMode = false
maxWeightBeforePenalty = 640.0
fullPenaltyWeight = 2560.0
maxMovementPenalty = 0.25
updateIntervalTicks = 20
affectCreative = false
affectSpectator = false
```

The slowdown begins at `maxWeightBeforePenalty` and grows evenly until `fullPenaltyWeight`. A stack of stone weighs 128, so by default you can carry five stacks before you feel anything, and twenty before you hit the limit.

Updating from 0.1.x keeps your balance. Your file gets `fullPenaltyWeight = 0.0`, which means twice the starting weight, the way it always worked. To try the new balance, set the two weights to the values above. To get the new item weights too, rename the old file and let the mod write a fresh one.

### Item Weight Scale

```text
0.0 = Weightless / ignored
0.1 to 0.2 = Feather, seeds, paper
0.6 = Food, leather, wool
1.0 = Most common items
2.0 = Stone, logs, ores
3.0 = Very heavy items like anvils, obsidian, metal blocks
```

Example modded entry for `itemWeights`:

```toml
"modid:steel_ingot = 1.8"
```

To cover a whole mod or item tag at once, use `groupWeights`:

```toml
groupWeights = ["create:* = 1.5", "#forge:ingots = 1.8"]
```

An item's own line wins, then tags in list order, then its mod, then `defaultItemWeight`. Every vanilla item already has its own line, so change those in `itemWeights`. Invalid entries are ignored with a warning in the log.

## Realism Mode

When `realismMode=true`, Encumbrance can apply extra survival pressure:

- Sprinting under heavy load is penalized more aggressively, up to `maxSprintPenalty` (37.5% by default).
- Jump height is reduced slightly. Players need the mod installed to feel this one.
- Optional hunger exhaustion can be added while sprinting encumbered.

When `realismMode=false`, only movement speed is affected.

## Building From Source

Use the included Gradle wrapper:

```powershell
.\gradlew.bat build
```

The built mod jar will be created under:

```text
build/libs/
```

## Project Status

Encumbrance is currently focused on a clean, configurable foundation:

- Common Forge config
- Vanilla and modded item weight support
- Server-side player weight calculation
- Movement speed penalties
- Optional realism effects
- Commands for inspection and reloads

Future-friendly by design, simple enough to ship today.
