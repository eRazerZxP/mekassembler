# Mekanism Assembler

**Take extreme crafting to the next level!**

Mekanism Assembler is an addon for Mekanism that introduces a powerful, tiered mega-crafting machine designed for modpack makers and players who love complex automation.

Forget massive crafting tables and complicated Avaritia-style crafting grids. The Assembler brings extreme crafting into your Mekanism and Applied Energistics 2 infrastructure, allowing you to combine huge amounts of items, fluids, and chemicals into powerful end-game products – fully automated!

## Features

- **A True Mekanism Machine:** Fully integrated into Mekanism, featuring its familiar GUI, side configuration, auto-eject, redstone control, security, upgrades, and inventory retention when broken.
- **Three Machine Tiers:** Basic, Advanced, and Elite Assemblers, each with configurable energy storage, tank capacity, and processing speed.
- **Massive Shapeless Crafting:** Combine up to 36 different item inputs, 2 fluids, and 2 Mekanism chemicals in a single recipe.
- **Flexible Recipes:** Support for item counts, item tags, fluids, chemicals, and individual energy and processing time requirements.
- **Catalyst Slot:** Similar to AE2 crafting presses, catalysts are required for recipes but are not consumed.
- **Smart Recipe Selection:** Insert large quantities of ingredients and let the machine craft as many times as possible. When multiple recipes match, simply select the desired one from the selection bar.
- **AE2 Integration:** Fully compatible with Applied Energistics 2 Pattern Providers in blocking mode, ensuring that the Assembler always produces exactly the output requested by the pattern.
- **Re:Avaritia Integration (Optional):** Automatically converts Extreme Crafting Table recipes into Assembler recipes, combining identical ingredients and ignoring the original crafting layout. You can also disable Avaritia's crafting tables if you want the Assembler to handle all extreme crafting.
- **JEI Integration:** Mekanism-style recipe displays with machine tier, processing time, and FE/t information. Includes a convenient ingredient transfer button and clickable progress arrow for quick recipe lookup.
- **Jade Integration:** Displays the current recipe, processing progress, and energy consumption directly in the world.
- **Convenient Tank Filling:** Fill machine tanks by clicking them with buckets or Mekanism fluid/chemical tanks.
- **Datapack & KubeJS Support:** Create your own recipes using the `mekassembler:assembling` recipe type. Example recipes are included in the source files.

## Machine Tiers

The Assembler comes in three tiers:

- **Basic Assembler**
- **Advanced Assembler**
- **Elite Assembler**

Each tier has its own configurable energy capacity, tank size, and processing speed. Recipes can specify the minimum tier required, allowing modpack developers to create meaningful progression.

## Modpack Developer Information

The Assembler is designed with modpack customization in mind.

All recipes can be defined through datapacks or KubeJS using the `mekassembler:assembling` recipe type.

**Important:** The Assembler blocks do not have default crafting recipes. Modpack developers can add their own recipes using KubeJS or datapacks.

Available item IDs:

- `mekassembler:basic_assembler`
- `mekassembler:advanced_assembler`
- `mekassembler:elite_assembler`

## Requirements

**Required:**
- Minecraft 1.21.1
- NeoForge
- Mekanism 10.7 or newer

**Optional Integrations:**
- Just Enough Items (JEI)
- Jade
- Re:Avaritia

## Recipe Example

```json
{
  "type": "mekassembler:assembling",
  "item_inputs": [
    { "item": "minecraft:nether_star", "count": 4 },
    { "tag": "c:storage_blocks/diamond", "count": 64 }
  ],
  "fluid_inputs": [
    { "fluid": "minecraft:lava", "amount": 16000 }
  ],
  "chemical_inputs": [
    { "chemical": "mekanism:antimatter", "amount": 1000 }
  ],
  "item_output": {
    "id": "minecraft:dragon_egg",
    "count": 1
  },
  "catalyst": {
    "item": "minecraft:dragon_head"
  },
  "tier": 3,
  "duration": 2400,
  "energy_per_tick": 100000
}
```

Energy values are specified in Joules. With Mekanism's default conversion rate, **2.5 J = 1 FE**.

## License

**MIT License**
You are free to use, modify, distribute, and copy the source code, including incorporating it into your own mods.
Block textures are based on textures from [Mekanism](https://github.com/mekanism/Mekanism), licensed under the MIT License.

## Source Code & Issues
[GitHub – Powah: Engineered](https://github.com/eRazerZxP/powah-engineered)

Found a bug or have a suggestion? Feel free to open an issue on GitHub!

---

Made by **eRazerZxP** with AI (Claude by Anthropic)
