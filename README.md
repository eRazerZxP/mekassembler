# Mekanism Assembler (NeoForge 1.21.1)

> ⚠️ **Requires Mekanism 10.7.19 or newer.** This is a Mekanism addon; NeoForge refuses to start without Mekanism and shows a missing-dependency screen.

A Mekanism addon with one machine, the **Assembler**. It is a tiered, shapeless mega crafter for modpacks, built to replace Avaritia-style extreme crafting with recipes that are datapack/KubeJS-driven and can be automated.

The Assembler is a **real Mekanism machine** (built on `TileEntityConfigurableMachine`, `MachineBuilder` and `GuiConfigurableTile`). Its GUI, tabs, upgrades, side configuration, auto-eject, redstone control, security, energy units and "keep contents when broken" all come straight from Mekanism.

| Feature | Details |
|---|---|
| Item inputs | 36 slots, shapeless, any count (spread over several slots), items **and tags** |
| Item output | 1 slot |
| Catalyst | 1 slot below the progress arrow. Hand-insert only; it is checked, **not consumed** (like AE2 presses) |
| Fluids | 2 input tanks + 1 output tank |
| Mekanism chemicals | 2 input tanks + 1 output tank (gases, infuse types, pigments, slurries) |
| Energy | Mekanism Joules. Usage per tick is set **per recipe** (`energy_per_tick`) |
| Duration | Set **per recipe** (`duration`, in ticks) |
| Upgrades | Speed, Energy, Muffling (Mekanism upgrade window) |
| Tiers | Basic (1), Advanced (2), Elite (3) |

**Contents**
1. [Installation and dependencies](#installation-and-dependencies)
2. [Machine tiers](#machine-tiers)
3. [Creating recipes](#creating-recipes), the full guide
4. [How the machine picks a recipe](#how-the-machine-picks-a-recipe)
5. [Avaritia import](#avaritia-import)
6. [Automation (AE2, pipes)](#automation-ae2-pipes)
7. [Player features](#player-features)
8. [Configuration](#configuration)
9. [Building from source](#building-from-source)
10. [Known limitations](#known-limitations)

---

## Installation and dependencies

| Mod | Required? | Notes |
|---|---|---|
| NeoForge 21.1.x (MC 1.21.1) | yes | |
| Mekanism 10.7.19+ | **yes** | The machine uses Mekanism's machine framework |
| JEI | optional | Recipe page, "+" transfer button, click area on the progress arrow |
| Jade | optional | Shows the current recipe, progress and usage |
| Re:Avaritia | optional | Its extreme crafting recipes are imported automatically |
| KubeJS | optional | Recipes can be added with `event.custom(...)`, see below |

### Machine crafting recipes

Each tier is crafted from the one below it:

```
C T C     C = control circuit of the tier (c:circuits/basic | advanced | elite)
G A G     T = fluid tank of the tier   (mekanism:<tier>_fluid_tank)
C T C     G = chemical tank of the tier (mekanism:<tier>_chemical_tank)
          A = Basic: Formulaic Assemblicator, Advanced: Basic Assembler, Elite: Advanced Assembler
```

The upgrade recipes use Mekanism's `mekanism:mek_data` recipe type, so the machine keeps its energy, upgrades and contents when it is upgraded. The recipes are in `data/mekassembler/recipe/` and can be replaced with a datapack or KubeJS (`event.remove({ id: 'mekassembler:advanced_assembler' })`).

---

## Machine tiers

A machine processes every recipe whose `tier` is **less than or equal to** its own tier. An Elite Assembler can therefore craft every recipe.

| | Basic | Advanced | Elite |
|---|---|---|---|
| Recipe tier | 1 | 1-2 | 1-3 |
| Energy storage | 10,000,000 J | 40,000,000 J | 160,000,000 J |
| Capacity per fluid tank | 32,000 mB | 64,000 mB | 128,000 mB |
| Capacity per chemical tank | 32,000 mB | 64,000 mB | 128,000 mB |
| Speed multiplier | 1.0× | 1.5× | 2.0× |

These are the defaults. All values can be changed in the config.

---

## Creating recipes

Recipes use the type **`mekassembler:assembling`**. You can add them with a **datapack** or with **KubeJS**. Ready-to-use examples are in `examples/`:
- `examples/datapack/mekassembler_examples/` is a datapack with three recipes.
- `examples/kubejs/server_scripts/mekassembler.js` is a KubeJS script with a shorthand helper.

### 1. Where recipe files go

In a datapack, recipes go into the **`recipe`** folder (singular, as in 1.21):

```
<world>/datapacks/my_pack/
├── pack.mcmeta
└── data/
    └── <namespace>/
        └── recipe/
            └── assembler/
                └── my_recipe.json        → recipe ID: <namespace>:assembler/my_recipe
```

`pack.mcmeta` for 1.21.1:

```json
{ "pack": { "pack_format": 48, "description": "My Assembler recipes" } }
```

Run `/reload` after changing files. Use your own namespace (for example `modpack`), not `mekassembler`.

### 2. A complete recipe

This example uses every field:

```json
{
  "type": "mekassembler:assembling",

  "item_inputs": [
    { "item": "minecraft:nether_star", "count": 4 },
    { "tag": "c:storage_blocks/diamond", "count": 64 },
    { "tag": "c:ingots/refined_obsidian", "count": 128 }
  ],
  "fluid_inputs": [
    { "fluid": "minecraft:lava", "amount": 16000 }
  ],
  "chemical_inputs": [
    { "chemical": "mekanism:antimatter", "amount": 1000 },
    { "chemical": "mekanism:polonium", "amount": 2000 }
  ],

  "item_output": { "id": "minecraft:dragon_egg", "count": 1 },
  "fluid_output": { "id": "minecraft:water", "amount": 1000 },
  "chemical_output": { "chemical": "mekanism:oxygen", "amount": 500 },

  "catalyst": { "item": "minecraft:dragon_head" },

  "tier": 3,
  "duration": 2400,
  "energy_per_tick": 100000
}
```

### 3. Field reference

| Field | Type | Required | Default | Limits | Meaning |
|---|---|---|---|---|---|
| `type` | string | **yes** | | | Always `mekassembler:assembling` |
| `item_inputs` | list | no* | `[]` | max. **36** entries | Item ingredients with counts |
| `fluid_inputs` | list | no* | `[]` | max. **2** entries | Fluid ingredients with amounts (mB) |
| `chemical_inputs` | list | no* | `[]` | max. **2** entries | Mekanism chemical ingredients with amounts (mB) |
| `item_output` | item stack | no** | | | Item result |
| `fluid_output` | fluid stack | no** | | | Fluid result |
| `chemical_output` | chemical stack | no** | | | Chemical result |
| `catalyst` | ingredient | no | none | | Must be in the catalyst slot, **not consumed** |
| `tier` | int | no | `1` | 1 to 3 | Minimum machine tier (1 Basic, 2 Advanced, 3 Elite) |
| `duration` | int | no | `200` | > 0 | Base duration in ticks (20 ticks = 1 second) |
| `energy_per_tick` | long | no | `100` | ≥ 0 | Energy in **Joules** per tick |

\* At least **one input** (item, fluid or chemical) is required.
\** At least **one output** (item, fluid or chemical) is required.

### 4. Item ingredients (`item_inputs`)

Each entry is one ingredient with a count. The count may be **larger than 64**: the machine spreads it over several slots.

```json
{ "item": "minecraft:diamond", "count": 64 }        // a specific item
{ "tag": "c:ingots/iron", "count": 128 }            // any item in the tag
{ "item": "minecraft:nether_star" }                 // count defaults to 1
```

NeoForge's custom ingredient types also work, for example matching an item with specific data components:

```json
{
  "type": "neoforge:components",
  "items": "minecraft:enchanted_book",
  "components": { "minecraft:stored_enchantments": { "levels": { "minecraft:mending": 1 } } },
  "count": 1
}
```

Rules and tips:
- **The order does not matter.** The recipe is shapeless.
- **List each item only once.** Write `{ "item": "x", "count": 9 }`, not nine separate entries.
- **Mind the slot space.** 36 slots × 64 = 2,304 items at most per run. Items that don't stack (tools, armor) take one slot each.
- **Avoid overlapping ingredients.** Don't make one ingredient part of another, such as `#c:ingots` together with `minecraft:iron_ingot`. The matcher is greedy, so the tag could use up the iron that the second entry needs.

### 5. Fluid ingredients (`fluid_inputs`)

```json
{ "fluid": "minecraft:lava", "amount": 16000 }      // a specific fluid, amount in mB
{ "tag": "c:water", "amount": 4000 }                // any fluid in the tag
```

- `amount` defaults to 1000 mB.
- **The amount must fit in one tank of the tier** (by default 32,000 / 64,000 / 128,000 mB). A recipe needing 200,000 mB lava can never run.
- The two input tanks **cannot hold the same fluid**. To get more of one fluid, raise its `amount` instead of listing it twice.

### 6. Chemical ingredients (`chemical_inputs`)

Mekanism 10.7 combines gases, infuse types, pigments and slurries into one type, *chemicals*.

```json
{ "chemical": "mekanism:hydrogen", "amount": 1000 }  // a specific chemical, amount in mB
{ "tag": "mekanism:example_tag", "amount": 500 }     // any chemical in the tag
```

- Use either `chemical` or `tag`, never both.
- `amount` defaults to 1000 and must be > 0.
- As with fluids, the amount must fit in one tank, and the two input tanks cannot hold the same chemical.

### 7. Outputs

```json
"item_output":     { "id": "minecraft:nether_star", "count": 2 }
"item_output":     { "id": "minecraft:diamond_sword", "count": 1,
                     "components": { "minecraft:enchantments": { "levels": { "minecraft:sharpness": 5 } } } }
"fluid_output":    { "id": "minecraft:water", "amount": 1000 }
"chemical_output": { "chemical": "mekanism:oxygen", "amount": 500 }
```

- You can combine all three outputs in one recipe.
- The machine only finishes a run when **all outputs fit**: there must be room in the output slot and in the output tanks. Empty them with auto-eject, pipes or AE2.

### 8. Catalyst (`catalyst`)

A catalyst is an item that must sit in the **catalyst slot** below the progress arrow. It is **never consumed**, like the presses in AE2's Inscriber. Use it to tie a recipe to a key item, or to tell apart two recipes that would otherwise have the same ingredients.

```json
"catalyst": { "item": "ae2:silicon_press" }
"catalyst": { "tag": "c:nether_stars" }
"catalyst": [ { "item": "minecraft:dragon_head" }, { "item": "minecraft:wither_skeleton_skull" } ]   // either of them
```

- The catalyst slot only accepts items that are a catalyst in some recipe of the machine's tier.
- The slot can only be filled **by hand**. Pipes and AE2 cannot reach it, so a catalyst stays in the machine permanently.
- The catalyst is **not** part of the AE2 pattern when you encode it from JEI.

### 9. Tier, time and energy

**Tier.** `tier` sets the minimum machine: 1 = Basic, 2 = Advanced, 3 = Elite.

**Duration.** The real duration is:

```
ticks = duration ÷ speedMultiplier(machine tier)   → then Mekanism speed upgrades shorten it further
```

For example, a recipe with `"duration": 800` takes 800 t (40 s) on Basic, 533 t on Advanced and 400 t (20 s) on Elite, before upgrades.

**Energy.** `energy_per_tick` is in **Joules**. The machine uses

```
energy per tick = energy_per_tick + energyUsage (config, default 0)   → scaled by speed/energy upgrades like any Mekanism machine
```

JEI and Jade show the value in **FE/t** using Mekanism's conversion rate (default **2.5 J = 1 FE**). Make sure the machine can store and receive enough energy for a full run:

| Wanted in JEI | `energy_per_tick` |
|---|---|
| 400 FE/t | 1,000 |
| 4,000 FE/t | 10,000 |
| 40,000 FE/t | 100,000 |

The default storage is 10M / 40M / 160M J. A recipe at 100,000 J/t with 400 ticks needs 40M J in total, so it relies on a steady power supply.

### 10. Recipes with KubeJS

**Raw JSON.** This works in any `server_scripts` file:

```js
ServerEvents.recipes(event => {
  event.custom({
    type: 'mekassembler:assembling',
    item_inputs: [ { tag: 'c:gems/emerald', count: 9 } ],
    item_output: { id: 'minecraft:emerald_block', count: 1 },
    duration: 40,
    energy_per_tick: 20
  }).id('modpack:assembler/emerald_block')
})
```

**Shorthand.** `examples/kubejs/server_scripts/mekassembler.js` contains an `assembler()` helper:

```js
assembler(event, 'modpack:assembler/infinity_core', {
  items: [ '4x minecraft:nether_star', '64x #c:storage_blocks/diamond' ],
  fluids: [ { fluid: 'minecraft:lava', amount: 16000 } ],
  chemicals: [ { chemical: 'mekanism:antimatter', amount: 1000 } ],
  output: 'minecraft:dragon_egg',
  catalyst: 'minecraft:dragon_head',
  tier: 3,
  time: 2400,      // ticks
  energy: 100000   // Joules per tick
})
```

**Removing recipes:**

```js
event.remove({ type: 'mekassembler:assembling' })        // all Assembler recipes from datapacks/KubeJS
event.remove({ id: 'modpack:assembler/emerald_block' })   // a single one
event.remove({ id: 'avaritia:some_recipe' })              // removes the Avaritia recipe AND its imported copy
```

Always give your recipes an `.id(...)`. Without one, KubeJS generates IDs that change between reloads.

### 11. Overriding and replacing recipes

- **Datapack:** a file with the same namespace and path replaces the original.
- **Imported Avaritia recipes:** if any own Assembler recipe produces the same item, the imported recipe for it is skipped (config `skipIfOutputExists`, on by default). This is the easiest way to rebalance a single Avaritia recipe.

### 12. Testing a recipe

1. Run `/reload` (or rejoin the world).
2. Open JEI on the result, or press `U` on the Assembler. The recipe should appear on the **Assembler** page with its tier, time and FE/t.
3. If it doesn't, check `logs/latest.log` for `Parsing error loading recipe` followed by your recipe ID. The message tells you which field is wrong, for example `Too many item_inputs (max 36)` or `Assembler recipe needs at least one output`.
4. Check that your machine's tier is high enough and that fluid and chemical amounts fit in its tanks.

---

## How the machine picks a recipe

A recipe is **possible** when:
- the machine tier is high enough,
- the contents cover at least one run, and
- **every item type in the slots belongs to that recipe**. Extra amounts are fine, foreign items are not.

So if you put 64 of every ingredient in, the machine crafts as many runs as possible. A smaller recipe that only uses some of those item types (for example plates made from infinity ingots alone) is not possible, because other item types would be left over.

The possible results are shown in the **selection bar** below the input slots. The machine runs:
1. the result you **clicked** in the selection bar (green frame; click again to go back to automatic). The JEI "+" button selects its recipe automatically.
2. otherwise, a recipe whose ingredients are present **exactly once**. This is what AE2 delivers in blocking mode.
3. otherwise, the **only** possible recipe.

If several recipes are possible and none is selected, the machine waits and the selection bar gets a yellow frame. When an ingredient runs out, the machine does **not** switch to another recipe on its own. Leftovers stay until you change something.

Recipes with **identical ingredients** (also tag vs. item) can't be told apart. The mod detects them on load and logs a warning. Give one of them a catalyst or different counts.

---

## Avaritia import

If **Re:Avaritia** is installed, the recipes of its crafting tables (3×3 up to the 9×9 Extreme Crafting Table) are converted into Assembler recipes when recipes load. Everything is controlled by one switch per table (`importSculkTable`, `importNetherTable`, `importEndTable`, `importExtremeTable`):
- `true`: the table's recipes move into the Assembler, the table can no longer be opened and its JEI page is hidden.
- `false`: nothing is imported from that table and it keeps working normally.
- **Shape:** the pattern is dropped and identical ingredients are counted together.
- **Tier:** 3×3 and 5×5 → Basic, 7×7 → Advanced, 9×9 → Elite (`tierMapping`).
- **Time and energy:** set per tier in the config (`duration`, `energyPerTick`).
- **Kept ingredients:** recipes where Avaritia keeps an ingredient (for example the upgrade smithing template) get that ingredient as the catalyst.
- **Recipe IDs:** `mekassembler:avaritia/<namespace>/<path>`.
- **Not imported:** the Extreme Smithing Table and the Neutronium Compressor.

The log shows `Avaritia import: N recipes imported, M skipped`. Recipes with more than 36 different ingredients, or with the same ingredients as another recipe, are skipped with a warning.

---

## Automation (AE2, pipes)

- **Inputs and outputs:** the Assembler exposes item, fluid, chemical and energy handlers according to Mekanism's side configuration. By default, input is on every side except the front, and output is on the right. Mekanism pipes, AE2 and Applied Mekanistics work without extra setup.
- **`strictInputValidation`** (on by default): the machine only accepts things that appear in a recipe of its tier. This keeps pipes and AE2 from filling it with junk.

**AE2 setup:**
1. Put a **Pattern Provider** against the Assembler.
2. In the Pattern Encoding Terminal, switch to *Processing*, open the Assembler recipe in JEI and click **+**. AE2 copies all ingredients with counts, including fluids and chemicals with Applied Mekanistics, and the outputs.
3. Turn on **Blocking Mode** on the Pattern Provider. Then the machine always holds exactly one batch, and you always get the output the pattern defines.
4. Send results back with auto-eject into an ME Interface, or with an Import Bus.

The catalyst is not part of the pattern. Put it into the machine by hand once.

---

## Player features

- **JEI "+" button:** with the Assembler open, **+** moves the item ingredients from your inventory into the slots. **Shift + click** fills as many runs as fit. Whatever was in the input slots goes back to your inventory. Missing items are marked red.
- **Tanks and the mouse:** hold a container (bucket, Mekanism tank, any fluid or chemical item) on the cursor and click a tank.
  - Input tank: **left click** empties the container into the tank, **right click** fills it back.
  - Output tank: a click fills the container.
  - Mekanism's gauge dropper works as usual.
- **Jade:** shows the current result, whether it was selected by hand, the progress and FE/t, or that a result needs to be chosen.
- **Selection bar:** shows all possible results. Click one to select it, scroll if there are more than 9.

---

## Configuration

File: `config/mekassembler-common.toml`

### `[assembler]`

| Key | Default | Meaning |
|---|---|---|
| `energyUsage` | 0 | Base usage in J/t, added to every recipe's `energy_per_tick` |
| `strictInputValidation` | true | Only accept inputs used by a recipe of the machine's tier |
| `startDelay` | 10 | Ticks to wait after an external insert before searching a recipe (prevents partial recipes while filling by hand) |

### `[assembler.basic]`, `[assembler.advanced]`, `[assembler.elite]`

| Key | Basic | Advanced | Elite |
|---|---|---|---|
| `energyStorage` (J) | 10,000,000 | 40,000,000 | 160,000,000 |
| `fluidTankCapacity` (mB) | 32,000 | 64,000 | 128,000 |
| `chemicalTankCapacity` (mB) | 32,000 | 64,000 | 128,000 |
| `speedMultiplier` | 1.0 | 1.5 | 2.0 |

### `[avaritiaImport]`

| Key | Default | Meaning |
|---|---|---|
| `skipIfOutputExists` | true | Skip if an own Assembler recipe already makes the same item |
| `importSculkTable` | true | Sculk Crafting Table (3×3): `true` = import its recipes and disable the table, `false` = leave it alone |
| `importNetherTable` | true | Nether Crafting Table (5×5), same as above |
| `importEndTable` | true | End Crafting Table (7×7), same as above |
| `importExtremeTable` | true | Extreme Crafting Table (9×9), same as above |
| `tierMapping` | `[1, 1, 2, 3]` | Avaritia tier 3×3 / 5×5 / 7×7 / 9×9 → Assembler tier |
| `advancedFromSlots` / `eliteFromSlots` | 26 / 50 | Fallback for recipes without an Avaritia tier: estimate from the grid size |
| `duration` | `[200, 400, 800]` | Ticks per imported recipe for Basic / Advanced / Elite |
| `energyPerTick` | `[2000, 10000, 40000]` | J/t for Basic / Advanced / Elite (= 800 / 4,000 / 16,000 FE/t) |

---

## Building from source

Requires JDK 21.

```bash
./gradlew build        # → build/libs/mekassembler-neoforge-1.21.1-<version>.jar
./gradlew runClient    # dev client with Mekanism, JEI and Jade
```

Versions are set in `gradle.properties` (NeoForge 21.1.200, Mekanism 1.21.1-10.7.19.85, JEI 19.22.1.316, Jade 15.10.6).

To release: raise `mod_version`, add an entry to `CHANGELOG.md`, run `./gradlew clean build` and upload the jar. `DESCRIPTION.md` has the text for the mod page.

```
src/main/java/dev/mekassembler/
  MekAssembler.java            mod entry point
  AssemblerConfig.java         configuration
  AssemblerTier.java           tiers
  registry/                    Mekanism registrations (block types, blocks, tiles, containers) + recipe type
  tile/                        the machine (slots, tanks, side config, processing) and its energy container
  recipe/                      recipe, codecs, shapeless matching, cache, Avaritia import, JEI fill helper
  client/                      Mekanism GUI with the selection bar
  network/                     packets: JEI "+", recipe selection, tank clicks
  compat/jei/                  JEI integration (optional)
  compat/jade/                 Jade integration (optional)
  compat/avaritia/             disabling Avaritia's crafting tables
examples/                      example datapack and KubeJS script (not part of the jar)
```

---

## Known limitations

- **Crafting remainders** (for example an empty bucket when a water bucket is an ingredient) are not returned. Ask for the fluid through `fluid_inputs` instead.
- **Imported Avaritia recipes** with special logic (for example results that depend on item data) are imported with their default result.
- **Input validation** (`strictInputValidation`) checks the item type, not its data components.
- The mod uses Mekanism's internal machine classes, so large Mekanism updates may need an update of this mod. It is built against 1.21.1-10.7.19.

## License and credits

MIT, see `LICENSE`. The block textures are based on textures from [Mekanism](https://github.com/mekanism/Mekanism), which is also MIT licensed.
