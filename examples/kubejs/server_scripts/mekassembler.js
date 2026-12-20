// =====================================================================
//  Mekanism Assembler - KubeJS recipes (KubeJS 2101.x / NeoForge 1.21.1)
//  Copy this file to  kubejs/server_scripts/  and run /reload in game.
//  Full format reference: README.md -> "Creating recipes"
// =====================================================================

/**
 * Shorthand for Assembler recipes.
 *
 * items:     array of strings: '64x minecraft:diamond', '#c:ingots/iron' (tag), '16x #c:gems/emerald'   (max. 36)
 * fluids:    array of { fluid | tag, amount }                                                           (max. 2)
 * chemicals: array of { chemical | tag, amount }                                                        (max. 2)
 * output:    string '2x minecraft:nether_star'   (optional, item output)
 * fluidOut:  { id, amount }                      (optional)
 * chemOut:   { chemical, amount }                (optional)
 * catalyst:  'ae2:silicon_press' or '#c:tag'     (optional, NOT consumed)
 * tier:      required machine tier 1 (Basic), 2 (Advanced), 3 (Elite) - default 1
 * time:      duration in ticks (20 ticks = 1 s; tier speed and speed upgrades shorten it)
 * energy:    Joules per tick (Mekanism default: 2.5 J = 1 FE; JEI shows FE/t)
 */
function assembler(event, id, def) {
  const parseCount = (s) => {
    const m = s.match(/^(\d+)x\s+(.+)$/)
    return m ? { count: parseInt(m[1]), name: m[2] } : { count: 1, name: s }
  }
  const json = {
    type: 'mekassembler:assembling',
    item_inputs: (def.items || []).map(s => {
      const { count, name } = parseCount(s)
      return name.startsWith('#') ? { tag: name.substring(1), count: count } : { item: name, count: count }
    }),
    fluid_inputs: def.fluids || [],
    chemical_inputs: def.chemicals || [],
    duration: def.time || 200,
    energy_per_tick: def.energy || 100,
    tier: def.tier || 1
  }
  if (def.output) {
    const { count, name } = parseCount(def.output)
    json.item_output = { id: name, count: count }
  }
  if (def.catalyst) {
    json.catalyst = def.catalyst.startsWith('#') ? { tag: def.catalyst.substring(1) } : { item: def.catalyst }
  }
  if (def.fluidOut) json.fluid_output = def.fluidOut
  if (def.chemOut) json.chemical_output = def.chemOut
  event.custom(json).id(id)
}

ServerEvents.recipes(event => {

  // --- Example 1: Avaritia-style endgame recipe, shapeless with counts ---
  assembler(event, 'modpack:assembler/infinity_core', {
    items: [
      '4x minecraft:nether_star',
      '64x #c:storage_blocks/diamond',
      '64x #c:storage_blocks/netherite',
      '32x mekanism:pellet_antimatter',
      '16x mekanism:ultimate_control_circuit',
      '128x #c:ingots/refined_obsidian'
    ],
    fluids: [ { fluid: 'minecraft:lava', amount: 16000 } ],
    chemicals: [
      { chemical: 'mekanism:antimatter', amount: 1000 },
      { chemical: 'mekanism:polonium', amount: 2000 }
    ],
    output: 'minecraft:dragon_egg',
    catalyst: 'minecraft:dragon_head',
    tier: 3,
    time: 2400,
    energy: 100000
  })

  // --- Example 2: fluid and chemical output ---
  assembler(event, 'modpack:assembler/steam_cell', {
    items: [ '8x #c:ingots/steel' ],
    fluids: [ { fluid: 'minecraft:water', amount: 4000 } ],
    chemicals: [ { chemical: 'mekanism:hydrogen', amount: 1000 } ],
    output: 'mekanism:steel_casing',
    chemOut: { chemical: 'mekanism:steam', amount: 2000 },
    time: 200,
    energy: 800
  })

  // --- Example 3: plain JSON works too ---
  event.custom({
    type: 'mekassembler:assembling',
    item_inputs: [ { tag: 'c:gems/emerald', count: 9 } ],
    item_output: { id: 'minecraft:emerald_block', count: 1 },
    duration: 40,
    energy_per_tick: 20
  }).id('modpack:assembler/emerald_block')

  // --- Example 4: replacing the machine recipe (the mod ships one for every tier) ---
  // event.remove({ id: 'mekassembler:basic_assembler' })
  // event.shaped('mekassembler:basic_assembler', ['ACA', 'CMC', 'ACA'], {
  //   A: 'mekanism:alloy_infused', C: '#c:circuits/basic', M: 'mekanism:formulaic_assemblicator'
  // })

  // --- Removing Avaritia table recipes is NOT needed: the Assembler imports them automatically
  //     and the config option disableAvaritiaTables turns the tables off. ---
})
