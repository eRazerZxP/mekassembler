# Mekanism Assembler

> ⚠️ **Requires [Mekanism](https://www.curseforge.com/minecraft/mc-mods/mekanism) 10.7.19 or newer** (NeoForge 1.21.1). The game will not start without it.

A **Mekanism addon** for modpack makers: the **Assembler**, a tiered, shapeless mega crafter that combines many items, fluids and chemicals into one product. It is meant to replace Avaritia-style extreme crafting with recipes that fit into a Mekanism/AE2 base and can be automated.

## Features

- **A real Mekanism machine.** It uses Mekanism's GUI, side configuration, auto-eject, redstone control, security and upgrades (speed, energy, muffling), and keeps its contents when broken.
- **Three tiers** (Basic, Advanced, Elite). Each has its own energy storage, tank size and speed, set in the config. A recipe states which tier it needs.
- **Shapeless recipes with counts and tags.**
  - Inputs: up to 36 item stacks of any size, 2 fluids and 2 Mekanism chemicals.
  - Outputs: 1 item, 1 fluid and 1 chemical.
  - Each recipe sets its own energy per tick and duration.
- **Catalyst slot**, like AE2 presses: the item is required but not used up.
- **Smart recipe choice.** Put in 64 of everything and the machine crafts as often as possible. If several results fit the inputs, pick one in the selection bar.
- **AE2-friendly.** A Pattern Provider in blocking mode always gets exactly the output its pattern defines.
- **Re:Avaritia import (optional).**
  - All Extreme Crafting Table recipes are turned into Assembler recipes automatically: the shape is dropped and identical ingredients are counted together.
  - Avaritia's crafting tables can be switched off.
- **JEI:**
  - a Mekanism-style recipe page showing tier, time and FE/t
  - a **+** button that moves the ingredients from your inventory into the machine
  - a click area on the progress arrow that opens the recipe page
- **Jade:** shows the current recipe, progress and power use.
- **Fill tanks with the mouse:** click a tank with a bucket or a Mekanism tank.
- **Recipes from datapacks or KubeJS** (`mekassembler:assembling`). Example files are included in the source.

## Notes

- **Crafting:** Basic Assembler = Formulaic Assemblicator surrounded by basic circuits, basic fluid tanks and basic chemical tanks. Each higher tier uses the previous Assembler in the center with that tier's circuits and tanks, and keeps its contents and upgrades. All recipes can be changed with datapacks or KubeJS.
- **Required:** Mekanism 10.7.19+ on NeoForge 1.21.1.
- **Optional:** JEI, Jade and Re:Avaritia.

## Recipe example

```json
{
  "type": "mekassembler:assembling",
  "item_inputs": [
    { "item": "minecraft:nether_star", "count": 4 },
    { "tag": "c:storage_blocks/diamond", "count": 64 }
  ],
  "fluid_inputs": [ { "fluid": "minecraft:lava", "amount": 16000 } ],
  "chemical_inputs": [ { "chemical": "mekanism:antimatter", "amount": 1000 } ],
  "item_output": { "id": "minecraft:dragon_egg", "count": 1 },
  "catalyst": { "item": "minecraft:dragon_head" },
  "tier": 3,
  "duration": 2400,
  "energy_per_tick": 100000
}
```

`energy_per_tick` is given in Joules. With Mekanism's default conversion, 2.5 J = 1 FE.

## Credits

The block textures are based on textures from [Mekanism](https://github.com/mekanism/Mekanism), which is licensed under MIT.
