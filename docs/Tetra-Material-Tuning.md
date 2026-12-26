> Written by maxgamer134 (MIT) for Legacy Connector's `content-changes` branch; carried over unchanged except for these paths. Extras only ports the
> metal, gem and stone rows (see the README); the hide, scale, fibre, bone and rod sections describe work that is not moved yet.

# Tetra material tuning

Legacy Connector Extras turns other mods' ingots, gems, rocks, hides, scales, fibres, bones and rods into Tetra materials
(feature `tetra_materials`). Their stats are tuned **by hand**, row by row, in
[`tetra-material-stats.tsv`](../src/main/resources/extras/tetra-material-stats.tsv). Formulas only fill in a
material that has no row yet. This page explains the scale the table uses, how a material's cheapest way into the game
sets its tier, and how to tune a new material. The research behind every row is at the end.

The rule: **a material's tier follows the CHEAPEST way to make or get its item, across every mod in the pack.** Read
every recipe and every source of the item (crafting, smelting, machines, alloying, rituals, trades, drops, ore
generation in each dimension). The cheapest of them sets the tier, whatever the material's own mod made of it. If a
second mod in the pack adds a cheaper route (Artifice smelts steel from an iron ingot in a plain furnace), that route
counts.

## What Tetra shows

| On screen | Data field | Meaning |
|---|---|---|
| big centre number, "ttir" (tool tier) | `toolLevel` | the harvest tier a head made of it starts with |
| red hammer (or axe, shears) number under the icon | `requiredTools` | the tier of hammer (axe, shears) the workbench needs to work it |
| durability, integrity, magic capacity, primary/secondary/tertiary, efficiency | same names | see the table below |

Tetra stores both tiers as an **index** into its tier list, `data/tetra/tiers/vanilla.json` (`se.mickelus.tetra.util.TierHelper`):

| index | 0 | 1 | 2 | 3 | 4 | 5 | 6 |
|---|---|---|---|---|---|---|---|
| tier | wood | gold | stone | iron | diamond | netherite | `tetra:maxed_forge_hammer` |

So "ttir 3" is iron and a hammer 4 means a diamond-tier hammer. The material page shows the number red because it
compares it with no hammer at all; in the workbench it is red only when your hammer is below it. Some schematics add
an offset to the material's requirement (`toolOffset` in `data/tetra/schematics`: bow and crossbow staves +2 or +3,
the unbound earthpiercer and stonecutter heads +3, shield bosses, spikes and straps +1), so the same material can ask
for a higher hammer there.

The index comes from Forge's tier ordering (`TierSortingRegistry.getSortedTiers()`, filtered to the tiers Tetra
lists). Forge 1.20.1 sorts gold right after wood. If the ordering is wrong, every number on screen is wrong with it,
whatever the table says.

### What the stats and effects mean (Tetra's own descriptions)

Tetra describes each base stat on its material page (`tetra.holo.craft.materials.stat.*.tooltip`). The table follows
those meanings, not the source mod's numbers alone:

| Stat | Tetra's description, in short | How the table uses it |
|---|---|---|
| primary (Hardness) | hardness or sharpness: how well it holds a hard, sharp edge | rank first, then hard metals and gems a little higher |
| secondary (Density) | density, rigidity or weight: how much force a swing carries | real weight: gold 4.6, copper 4.2, iron 3.8, diamond and netherite 2.9, obsidian 5.5. Heavy metals (platinum, iridium, TAIGA's Superheavy eezo and solarium) 4.8; light ones (titanium, mithril) about 3 |
| tertiary (Flexibility) | flexibility or tensile strength: how fast it springs back when bent | gems and stones 0, gold 1, copper 2.5, iron 3, netherite 3.5; soft or brittle metals (lead, silver, platinum, iridium) about 2 |
| durability, integrity (gain / cost), magic capacity, tool tier and efficiency | as named | by rank (see Ranks); magic capacity higher for precious and magical materials |

**Modifiers** (`improvements`) are Tetra's own, used as Tetra uses them on its materials:

| Modifier | Tetra's description | Tetra puts it on | Table puts it on |
|---|---|---|---|
| Workable | easily worked, honing takes less time | copper, flint | soft metals: lead, silver, electrum |
| Arrested | will not settle over time | diamond, emerald, obsidian, forged mesh (not amethyst) | the generated gems (coralium, azurite, umarite), obsidiorite (an obsidian alloy) and the four obsidian rods |
| Hollow | flat speed increase, 10% less durability | bamboo | Thaumcraft's reed rod (a hollow reed) |

**Effects.** Tetra's material page shows an effect's description from `tetra.stats.<effect>.tooltip_short`. Tetra itself
writes that key only for the effects its own materials carry (stabilizing, unstable, fierySelf, enderReverb), so any other
effect showed the raw key there. Legacy Connector's lang file (`assets/legacyconnector/lang/en_us.json`) now has one for
every effect a generated material can carry. The text follows what each effect does in code (Tetra's effect classes, the
layer's `TetraTraits` and `EnergizedTools`). Levels add up over every part made of the material. What a level means:

| Effect | Level means (from the code) | Table values |
|---|---|---|
| stabilizing | magic capacity bonus (gold 15) | 10-45 |
| crushing | minimum damage of a hit, in health points, whatever the armor | 1-4 (4: solarium) |
| armorPenetration | percent of the target's armor ignored | 30 (mauftrium) |
| stun | level = percent chance, strength = seconds | 8 / 1 |
| janking | level x 0.5 = pull radius in blocks, strength = endermite chance (as Tetra's ender pearl socket) | 2 / 0.01 |
| intuit | experience-to-honing ratio (Tetra's lapis socket: 1) | 1 |
| satiating | food points spared per kill | 1 |
| unbreaking | as the enchantment | 1 (ethaxium) |
| frostbite, irradiated | Slowness or Wither for 2 + level seconds; stronger from level 2 | 1 (nucleum: irradiated 2) |
| smiting | +1.5 damage per level to the undead | 1 |
| vampiric | heals 5% of damage dealt per level, at most a heart per level | 1 |
| regenerating | repairs level points on a quarter of the ticks while held and not swinging | 1 |
| stonebound / jagged | Tinkers' formula: 2 ln(uses / 72 + 1) per level, with the uses Tetra counts since the last honing instead of the damage | 1 |
| energized | holds Forge Energy, spent instead of durability | 1 (gelid enderium and rod: 2) |
| mirebound | the tool is not weakened in The Betweenlands (feature `betweenlands_tools`); any level | 1 (octine, valonite and its socket) |

**Source traits.** An effect is given only where the source mod's own trait description matches a Tetra effect. A trait
named like a Tetra effect is not enough. TAIGA's Crushing drops sand and gravel from stone, so it is no Tetra Crushing.
Solarium carries Crushing for its Superheavy trait instead. TAIGA traits and their matches:

| Trait (material) | TAIGA's description | Tetra effect |
|---|---|---|
| Arcane (aurorium, violium) | nighttime is good for the tool health (repairs it) | regenerating |
| Naturebound (yrdeen) | repairs the tool on several blocks | regenerating |
| Reviving (niob) | killed enemies revive like zombies | none (was regenerating by mistake) |
| Analysing (duranite) | fewer drops, more experience | intuit |
| Decay (nucleum) | radioactive, the tool fades over time | irradiated |
| Superheavy (eezo, solarium) | weighs over 9000, digging tires you | density 4.8, heavy texture; solarium also crushing |
| Dense (PlusTiC iridium) | wears slower | durability 3600 (see Reinforced below) |
| Mana (PlusTiC mirion) | repairs with Botania mana | stabilizing (as manasteel and terrasteel) |
| Instable, Blind, Catcher, Congenial, Resonance, Heroic, Slaughtering, Dark, Cursed, Diffuse, Softy, Dissolving, Fragile, Fracture, Curvature, Whirl, Melting, Garishly, Hollow, Souleater, Berserk, Tantrum, Bright, Glimmer, Cascade, Ported, Crumbling, Pulverizing, Alien | explosions, mob catching, AI removal, area mining, teleporting out of caves and so on | none: no Tetra effect does the same. Curvature's teleport was checked against Reverb, but Reverb only angers Endermen |

**Other mods' own texts.** These were read from the 1.7.10 jars: Tinkers' material registry, TF's Tinkers plugin, Thaumcraft research pages, the Botania lexicon, Alfheim's research pages and the Necronomicon.

| Material | What its mod says | Result |
|---|---|---|
| void | Thaumcraft: "all but the most devastating damage soon repairs itself" | regenerating (was stabilizing) |
| electrum | TF's Tinkers electrum: Reinforced I, Stonebound I | stabilizing + stonebound |
| lead | TF's Tinkers lead: Stonebound I | stonebound (unchanged) |
| ardite | Tinkers: Stonebound 2.0 | stonebound 1: Tinkers averages over the parts, Tetra adds the level per part, so 1 on every part of a tool comes close |
| pig iron, thaumium | Tinkers: Tasty, Thaumic (+1 modifier) | satiating; +1 integrity (unchanged) |
| cobalt, alumite, steel, platinum | Tinkers / TF: Reinforced II, 20% less wear | durability toward the top of the rank; no Unbreaking |
| bronze | Tinkers: 550 uses, more than iron's 250 | 300, above iron, R1 |
| manasteel | Botania: "like Iron, albeit somewhat superior in enchantability and durability"; repairs with mana | iron stats, more uses and magic, stabilizing for the mana |
| terrasteel | Botania: on par with a Diamond sword, armor like Diamond | diamond-like (unchanged) |
| elven elementium | Botania: durability "about half of that of diamond" | 1700, the R4 floor; tier and magic by rank |
| elvorium | Alfheim: "as strong as terrasteel" | 3100 / 9 (terrasteel is 2500 / 8; its route stays R5) |
| ethaxium | Necronomicon: "extremely hard", "almost indestructible" | 4000 / 10 and Unbreaking 1, top of R5 |
| abyssalnite | Necronomicon: "stronger than diamonds" | 800 / 6, top of R2: the cheap overworld route keeps it R2 |

**Every older mod's tool material for the same metal.** All 1.7.10 and 1.12.2 jars in the pack were scanned for
`EnumHelper.addToolMaterial` (harvest / uses / speed / damage / enchantability). Magic capacity follows Tetra's own rule,
enchantability x 6 (iron 14 -> 84, diamond 10 -> 60), raised by rank, unless the mod's text says otherwise:

| Material | Older mods' tool material | Row |
|---|---|---|
| thaumium | Thaumcraft 3 / 400 / 7 / 2 / 22; "harder than iron", enchants beyond iron | hardness 5.8, magic 144 |
| void | Thaumcraft 4 / 150 / 8 / 3 / 10, but its text: harder to enchant than thaumium, still better than iron | magic 114 |
| thauminite | Thaumic Bases 3 / 974 / 7 / 2.8 / 15; vis "not that much better" than thaumium | magic 150, stabilizing 20, a step over thaumium |
| shadow | Tainted Magic 3 / 2500 / 17 / 6 / 30 | magic 168 |
| manasteel, elementium, terrasteel | Botania 300 / 720 / 2300 uses, enchantability 20 / 20 / 26 | magic 132 / 150 / 180 |
| abyssalnite, refined coralium, dreadium, ethaxium | AbyssalCraft 1261 / 1800 / 2300 / 2800 uses, enchantability 13 / 14 / 15 / 20 | magic 84 / 96 / 108 / 150 |
| elvorium, mauftrium | Alfheim 2400 / 3000 uses, enchantability 30 / 40 | magic 200 / 240 |
| azurite, umarite, bloodstone | Shadow World 500 / 4000 / 1500 uses, enchantability 25 / 14 / 16 | magic 162 / 90 / 108 |
| meteorite | TAIGA's Tinkers meteorite and Shadow World's METEORITE (5 / 3000 / 20 / 4 / 10, Shadow dimension ore) share the name | R3 either way: the Shadow dimension is R3 too |
| gelid enderium | Redstone Armory: unbreakable while charged, enchantability 15 | magic 126, energized 2 |
| dark steel | Ender IO 4 / 2000 / 8 / 3 / 25 | its own: 6 / 2000 / 8, magic 150, energized |

Other older-mod tool materials, and why they have no row: Gamandium (200 uses) is under
the 250-use floor. Electroblob's MAGICAL, Forbidden Magic's Bloodsucker and Magic Cookies are single tools or items with no
ingot to match. Endium, CandyCraft PEZ and honeycomb and Thaumic Tinkerer's ichorium have rows since 2026-12-23. Twilight Forest 1.12.2's ironwood, steeleaf,
knightmetal and fiery: with Tetranomicon in the pack its own `twilightforest_*` materials claim the ingots and win; without it
(the LC Test Pack) they get this table's rows (see "LC Test Pack" below).

**Reinforced and Unbreaking.** Tinkers' Reinforced takes the best level among a tool's parts and skips 10% of wear per
level. Tinkers' iron is Reinforced I, and Tetra's iron carries no effect, so only level II and up counts. Tetra's
Unbreaking is the enchantment's chance (level 1 skips half the wear), and Tetra adds it once for each part made of the
material. One level on a material would save far more than Reinforced II does, so Reinforced and Dense are shown as
durability instead.

No description was found for Shadow World's bloodstone, LOTR mithril, RotaryCraft HSLA, Artifice steel, Mariculture
titanium, or the hides, scales and rods of Natura, Eternal Frost, CandyCraft, HEE and TF. They keep their route-based
rows. Their effects follow the mob or item they come from: Blizz cold, Blitz lightning, Basalz earth, necrotic bone
(Tinkers' Necrotic modifier steals life).

## Tetra's own scale

Tetra's own materials (6.17.0, `data/tetra/materials`) are the anchors. The columns are the material JSON fields.

| material | prim | sec | tert | dur | int cost / gain | magic | ttir | eff | needs | effects / improvements |
|---|---|---|---|---|---|---|---|---|---|---|
| gold | 3 | 4.6 | 1 | 32 | 2 / 3 | 132 | gold | 12 | hammer wood | stabilizing 15 |
| copper | 4 | 4.2 | 2.5 | 180 | 1 / 5 | 78 | iron | 5 | hammer wood | workable 1 |
| iron | 5 | 3.8 | 3 | 250 | 2 / 5 | 84 | iron | 6 | hammer gold | |
| netherite | 7.24 | 2.9 | 3.5 | 2031 | 2 / 8 | 90 | netherite | 9 | hammer iron | |
| amethyst | 5 | 2.7 | 0 | 850 | 2 / 2 | 72 | iron | 7 | hammer stone | |
| emerald | 5.5 | 2.5 | 0 | 850 | 2 / 2 | 72 | iron | 7 | hammer stone | arrested |
| diamond | 6 | 2.9 | 0 | 1561 | 2 / 2 | 60 | diamond | 8 | hammer stone | arrested |
| stone | 4 | 3 | 0 | 131 | 1 / 4 | 90 | stone | 4 | hammer wood | |
| flint | 5 | 2.3 | 0 | 131 | 1 / 4 | 80 | stone | 5 | hammer gold | workable 1 |
| blackstone | 4.5 | 4.5 | 0 | 500 | 1 / 4 | 90 | iron | 5 | hammer stone | |
| obsidian | 6 | 5.5 | 0 | 580 | 3 / 1 | 90 | diamond | 9 | hammer diamond | arrested |
| bone | 5 | 1.9 | 4.5 | 120 | 1 / 5 | 108 | stone | 4.5 | hammer wood | |
| stick | 2 | 0.5 | 5.5 | 40 | 1 / 3 | 90 | - | - | - | |
| blaze rod | 5 | 0.4 | 1 | 111 | 2 / 7 | 108 | - | - | hammer wood | fierySelf 3/0.1 |
| end rod | 5 | 0.4 | 1 | 142 | 2 / 9 | 102 | - | - | hammer wood | enderReverb 4/0.3 |
| forged beam | 1 | 4.2 | 1 | 950 | 2 / 8 | 84 | - | - | hammer netherite | |
| leather | 3 | 2 | 4.5 | 198 | 1 / 4 | 90 | - | - | cut gold | |
| rabbit hide | 2.5 | 1.5 | 5 | 165 | 1 / 5 | 92 | - | - | cut gold | |
| turtle scute | 3.8 | 1.5 | 3 | 220 | 1 / 4 | 88 | - | - | cut gold | |
| shulker shell | 4.5 | 1.8 | 3.5 | 183 | 1 / 4 | 72 | - | - | cut stone | |
| string | 1 | 0.8 | 3 | 200 | 1 / 3 | 90 | - | - | cut wood | |
| weeping vine | 0.8 | 2.8 | 3 | 320 | 1 / 4 | 110 | - | - | cut gold | |
| phantom membrane | 1.2 | 1.4 | 3 | 1150 | 2 / 6 | 84 | - | - | cut wood | |
| dragon sinew | 1 | 1.5 | 4 | 1150 | 2 / 8 | 84 | - | - | cut stone | |

What the fields do (`se.mickelus.tetra.module.data.MaterialVariantData`): each schematic's `translation` names
attributes and effects per stat, and the material's `primary`, `secondary` and `tertiary` multiply them (a pickaxe
head turns primary into attack damage; what secondary and tertiary drive differs per module, so read the
schematic). `durability`, `magicCapacity`, `integrityGain` (for a part that adds integrity, handles and bindings) and
`integrityCost` (for a part that uses it, heads and blades) multiply the schematic's factors the same way;
`toolLevel` and `toolEfficiency` multiply its `tools` entries. `magicCapacity` is how much enchantment and honing magic
the part holds before it risks destabilising.

What Tetra pays for: hard and rare means high durability and a better tier but **less** magic capacity and integrity
gain (diamond 60 magic, 2 gain); soft and precious means the reverse (gold: 32 durability, 132 magic, `stabilizing`).
Effects are flavour with a cost or a small edge, never a stack: `fierySelf` (sets the wielder on fire now and then)
and `enderReverb` (angers endermen, can teleport the wielder) are **drawbacks** that Tetra puts on blaze and end rods;
`stabilizing` raises and `unstable` lowers the magic capacity of the major modules; `workable` (an improvement) makes
honing quicker; `arrested` (an improvement) stops a module settling, and goes on hard crystals (diamond, emerald,
obsidian).

## How Tetranomicon scales other mods' materials

Tetranomicon 1.6.1 (498 materials for other mods) follows the same shape, and its choices for comparable metals are
the second anchor:

| material | how it is got | ttir | dur | prim | eff | needs | effects |
|---|---|---|---|---|---|---|---|
| ms_tin | overworld ore | stone | 157 | 4.35 | 4.1 | hammer wood | workable |
| ms_bronze | copper + tin alloy | iron | 237 | 4.8 | 5.4 | hammer wood | workable |
| silentgear_bronze | copper + tin alloy | iron | 300 | 5.5 | 6 | hammer gold | |
| embers_lead | overworld ore | iron | 168 | 5 | 6 | hammer gold | heavy texture |
| embers_silver | overworld ore | iron | 202 | 5 | 7.6 | hammer gold | stabilizing 30 |
| ms_steel / ad_astra_steel | iron + coal | iron | 349 / 650 | 5.6 / 6 | 6.2 / 8 | hammer stone | |
| create_brass | copper + zinc, a machine | iron | 462 | 5.5 | 6.5 | hammer gold | |
| twilightforest_ironwood | Twilight Forest, crafted | iron | 512 | 5 | 6.5 | hammer gold | magic 150 |
| ms_cobalt | rarer ore | iron | 481 | 5.45 | 7 | hammer stone | |
| ms_mithril | rare ore | iron | 620 | 5 | 7.4 | hammer stone | stabilizing 20 |
| twilightforest_knightmetal | Twilight Forest, boss area | diamond | 512 | 6 | 8 | hammer stone | armorPenetration 20 |
| create_shadow_steel | late Create chain | diamond | 1365 | 6.2 | 8 | hammer iron | stabilizing 8 |
| ms_titanium | rare ore | iron | 1462 | 6.1 | 7.45 | hammer iron | |
| twilightforest_fiery_metal | Twilight Forest, boss drop | netherite | 1024 | 7 | 9 | hammer stone | fierySelf 3 |
| majruszdifficulty_enderium | End, late | netherite | 2137 | 8 | 10 | hammer iron | |
| silentgear_crimson_steel | Nether, late alloy | netherite | 2400 | 9 | 15 | hammer netherite | workable |

Its outliers (Ice and Fire's dragonsteel at 8000 uses and 24 damage, `deep_dark_regrowth_plasma` at 16384 uses and
Unbreaking 100) copy their own mod's extreme numbers. This table stays below them: its endgame materials reach about three times
netherite's durability and twice its hardness.

## Ranks: cheapest route to tier

Rank every material by the cheapest way to get one unit (one ingot, gem, hide, rod) of it:

| rank | cheapest route | Tetra equivalent | ttir | hammer | durability | primary | efficiency | magic |
|---|---|---|---|---|---|---|---|---|
| R1 | overworld, common; a furnace, a crafting table or a basic alloy of common ores with no loss | competes with iron | iron (stone for soft metals) | wood | 200-380 | 5-5.5 | 5-7 | 72-84 |
| R2 | overworld but uncommon ore, or a basic machine (smeltery, induction smelter, blast furnace), or an early-magic step (Thaumcraft crucible, Botania mana pool), or an emerald a unit | iron up to amethyst | iron | gold | 360-820 | 5.4-6 | 7-8 | 78-150 |
| R3 | the Nether or an early mod dimension, a rare overworld ore (diamond-like), or a mid machine/magic chain | competes with diamond | diamond (iron for weak ones) | stone | 850-1600 (manyullyn 1900) | 6-7 (7.6) | 7-10.5 | 72-126 |
| R4 | a mid-late chain (several machines and a second dimension, a boss-gated area), mid-late magic | rivals netherite, at diamond tier | diamond | stone | 1700-2500 | 7-8 | 9.5-11 | 96-180 |
| R5 | late game: late machine chain on top of R4 materials, late dimension | far past netherite | netherite | iron | 3000-4000 | 9-10 | 11.5-14 | 108-200 |
| R6 | endgame: final dimension, boss-gated, the mod's last material | two to three times netherite | netherite | diamond | 5000-6500 | 12-14 | 15-17 | 150-240 |

The curve is steep on purpose: common and mid materials (R1-R3) trade blows with the vanilla material of the same effort, a little
in front of it, and the ones that are hard to get (R4 and up) pay off clearly. The jump is largest at R5 and R6. The bands above are the
metals'; gems lack flexibility and integrity, stones sit near Tetra's stones until their dimension is boss-gated (dreadstone diamond tier,
Omothol stone netherite tier), and woods follow the same curve from oak (R1 64-150 uses) to Yggdrasil (900 uses, hardness 7, iron tier).

**Since 2026-12-23 the material's own mod comes first** (user: "balanced like how the original mod developers intended", "extreme stats can go
extreme"). A material with tools in its own mod takes their stats: uses and mining speed 1:1, hardness = 3 + damage bonus, magic = 6 x
enchantability, the mining level as its tier. That is Tetra's own scale: iron 250 / 6 / 2 -> 250 / 6 / 5. There is no upper cap; a tool that never
breaks in its mod gets 100,000 uses. Nuclear Tech gives whole attack values, so its hardness lies between its pickaxe's and its sword's.
From R4 up no material is weaker than its rank's bands above, however weak its own tools are (knightmetal 512 uses, fiery 1024). Materials
without tools of their own keep the bands, or for Nuclear Tech's late metals sit between their neighbours. Several mods with the same metal: a
value between theirs. The bands describe the rank, not a limit; "was / now" figures further down show the balance before this change.
`maxed_forge_hammer` is never used for a tier or a requirement.

**Tools that never wear out still progress** (feature `tetra_traits`, `WearlessTools`). Tetra lets a part settle after 270 uses plus half its
durability, three times that for a later level, so a 100,000-use part would have needed 50,270 uses. Durability now counts up to 2,500 there (at
most 1,520 uses for the first level with Tetra's default config); Tetra's own parts stay below that and are unchanged. Honing, and the uses
counted while mining and fighting, never depended on wear. With durability switched off (`minecraft:unbreakable`), a tool's uses on blocks count
too. Stonebound and Jagged grow with the uses Tetra itself counts towards the next honing, not with damage, so they work whatever switches
durability off; honing the tool, not repairing it, starts them again.

Electronium has no tools in Nuclear Tech: its 100,000 / 60 / 100 is our own placement, above dineutronium (which it is made of) and euphemium.

**What each number really does** (read from Tetra's module files, `data/tetra/modules`), so a better material is better everywhere:

| part | hardness (primary) | density (secondary) | flexibility (tertiary) |
|---|---|---|---|
| sword, pickaxe, knife heads | attack damage, 1 for 1 | machete and short blade: slower swing | - |
| axe, hammer, heavy blade heads | attack damage x0.5-0.8 | more damage (x0.25-1), hammer and heavy blade also slower | - |
| handles, hilts, bindings, fullers | nothing (long handle: reach) | **slower swing** (-0.1, single handle -0.2) | nothing (long handle: reach) |
| bow and crossbow staves | stronger but slower draw | - | stronger **and** faster draw |
| strings | nothing | **slower draw** | - |

So a better hide, scale, string, cloth or rod gets **lower** density, not higher. Their worth is density, durability, integrity and magic only.

Character adjusts **within** the band, never across it:

- **soft, precious** (gold, silver, electrum, platinum-group show-off metals): lower durability, higher magic, higher
  efficiency, `stabilizing`, `workable`, `shiny` texture.
- **hard, heavy** (lead, ardite, manyullyn, dense alloys): higher primary and secondary, lower efficiency, `heavy`
  texture.
- **crystal** (gems): no tertiary, integrity gain 2, `arrested` only where Tetra's own like it has it (diamond-like crystals; it stops settling, a drawback), `shiny,crude` textures.
- **magical** (thaumium, manasteel, elementium): magic 130-180 (R5-R6 up to 240), `stabilizing`; at most one magic trait.
- **energy tools** (a material whose own mod made unbreakable, flux-charged tools): `energized` only. No unbreaking,
  no ender or fire drawbacks, nothing stacked on it.

Effects: **at most two**, and only ones the material's own mod or its nature gives it. Levels: 1 for a
plain trait (Tetra adds the level of every part made of the material, so a three-part tool has three times it),
Tetra's own numbers for Tetra's own effects (stabilizing 10-20, up to 45 at R6, criticalStrike 10-20/1.5-2, armorPenetration 15-30,
fierySelf 2-3/0.1, enderReverb 4/0.3). Allowed keys: Tetra's (`stabilizing`, `unstable`, `intuit`, `criticalStrike`,
`crushing`, `armorPenetration`, `backstab`, `stun`, `fierySelf`, `enderReverb`, `janking`, `satiating`, `unbreaking`,
`severing`, `skewering`, `bleeding`, `sculkTaint` ...; improvements `workable`, `arrested`, `hollow`) and the layer's
(`frostbite`, `irradiated`, `smiting`, `vampiric`, `jagged`, `stonebound`, `regenerating`, `prosperous`, `energized`;
`TetraTraits`, `EnergizedTools`, `SourceSpecials`).

Requirement: one tier below the material's own `toolLevel`, as Tetra does (iron needs a gold hammer, diamond a stone
hammer, netherite an iron hammer); R1 metals need only a wooden hammer (copper). Hides, scales, fibres and fabrics need `cut`
(shears or a blade), bones and rods `hammer_dig`.

## Tuning a new material, step by step

1. **Find its item(s)**: the ore dictionary name or modern tag the material matches (`ingotX`, `gemX`), and every
   item that carries it in the pack.
2. **List every way to get it.** For each item: ore generation (dimension, biome, height, veins per chunk, the pick
   it needs), crafting and smelting, every machine recipe that outputs it (smeltery alloys, induction smelter,
   blast furnaces, transposers, pulverizer byproducts), magic recipes (crucible, infusion, mana pool, elven trade,
   altars, rituals), mob drops and their mobs' homes, trades, structure loot. Search **all** mods in the pack: a
   second mod's recipe often undercuts the material's own mod (Thermal's induction smelter makes steel from iron
   and coal once any mod registers `ingotSteel`; Artifice smelts it in a furnace).
3. **Price each route**: inputs per unit, the machines and power it needs first, the dimension and the progression
   gates (a boss, a portal key, a research, a better pick).
4. **Take the cheapest route** and give it a rank R1-R6 from the table above.
5. **Pick ttir, hammer and the bands** from the rank.
6. **Place it within the band** by its character (soft/precious, hard/heavy, crystal, magical, energy) and by the
   nearest Tetra or Tetranomicon material of the same kind.
7. **Effects**: zero to two, from the material's own mod (its Tinkers ability, its tool's special power) or its
   nature (silver smites, frost slows); Tetra-style levels; nothing for energy tools but `energized`.
8. **Textures**: metals `metal,default` (`heavy,metal,default` for heavy, `shiny,metal,default` for precious and
   magical); gems `shiny,crude`; stones `grainy,crude,default`; skins `skin,crude,default`; scales
   `scale,skin,crude,default`; fibres and fabrics `crude,default`; bones `bone,crude`; rods `crude,default` (`metal,default` for
   metal and crystal rods, as Tetra's blaze and end rods).
9. **Check it against its neighbours**: a material of a lower rank must not beat one of a higher rank on durability,
   primary or efficiency by more than its character explains.
10. **Write the row** in `tetra-material-stats.tsv` with the cheapest route in the last column, and add its findings
    below.

## Research: every material's routes

How every material listed in `tetra-material-stats.tsv` is made or obtained in the packs it was tuned for: the pack
of `mods/1.7.10` (Tinkers' Construct GTNH, Thermal Foundation/Expansion, Redstone Arsenal, Redstone Armory,
Botania GTNH, Thaumcraft 4, RotaryCraft, ReactorCraft, ChromatiCraft, Mariculture) and a larger pack (adds
AbyssalCraft, Alfheim, Artifice, CandyCraft, Eternal Frost, LOTR, Shadow World, Thaumic Bases, Tainted Magic, Twilight Forest and
others, and the 1.12.2 Tinkers add-ons TAIGA and PlusTiC). Read from the mods' own code (1.7.10 jars; Mana and Artifice and Magichem from their 1.20.1
recipe data). "Own stats" are the material's tool stats in its own mod, harvest / uses / speed / damage /
enchantability (for a Tinkers material: harvest / durability / speed x100 / attack / handle, its abilities). They
are recorded for context and were **not** used for the tier: the cheapest route was.

### Metals

| material | every route found (cheapest first) | gates | own stats | rank |
|---|---|---|---|---|
| bronze | Tinkers smeltery 3 copper + 1 tin -> 4 (`TinkerSmeltery` alloy 48+16 mB -> 64 mB); TE induction smelter 3 copper + 1 tin -> 4; TF shapeless 3 copper dust + 1 tin dust -> 4 bronze dust, smelted (dusts need a pulverizer) | overworld copper (y 40-75 and 48-96) and tin (y 20-55), a smeltery or an RF machine | Tinkers 2 / 550 / 8 / 2 / 1.3, reinforced I | R1 |
| steel | Artifice: smelt an iron ingot (on by default, `ArtificeRecipes.registerSteelRecipes`); TE induction smelter iron (ingot or dust) + 2 coal dust (8000 RF), enabled whenever any mod registers `ingotSteel` (Tinkers does); Tinkers melts chainmail armour (villager trades) into steel | none beyond a furnace (Artifice) or a TE machine | Tinkers 4 / 750 / 10 / 4 / 1.3, reinforced II | R1 (R2 without Artifice) |
| hsla | RotaryCraft blast furnace at 600 C: iron ingot + coal (charcoal, coke) consumed, gunpowder and sand by chance. The furnace is heated by adjacent lava (+600) or fire, no shaft power | lava | RotaryCraft's Tinkers HSLA 2 / 600 / 12 / 3 / 1.2. Not `ingotSteel` unless RotaryCraft's HSLADICT option is on (default off) | R2 |
| lead | TF lead ore (8 veins of 8 per chunk, y 10-35), furnace | iron pick | TF's Tinkers lead 1 / 250 / 9 / 2 / 1.1, Stonebound I | R1 |
| silver | TF silver ore (6 veins of 8, y 5-30), furnace | iron pick | TF's Tinkers silver 2 / 80 / 12 / 3 / 1.3 | R1-R2 |
| nickel | TF nickel ore (3 veins of 4, y 5-20), furnace; 10% byproduct of pulverizing iron ore | iron pick | TF's Tinkers nickel 2 / 750 / 11 / 2 / 1.35, reinforced I | R1 (LC Test Pack: ElectriCraft) |
| invar | 2 iron + 1 nickel -> 3 (TF dust crafting, TE induction smelter, Tinkers) | nickel | TF's Tinkers invar 2 / 450 / 7 / 2 / 1.4, reinforced I | R1 (LC Test Pack) |
| electrum | 1 gold + 1 silver -> 2 (TF dust crafting, induction smelter, Tinkers) | silver | TF's Tinkers electrum 1 / 90 / 17 / 2 / 1.4, reinforced I, stonebound I | R2 |
| platinum | TF platinum ore: 1 sparse vein of 3 per chunk, y 5-30 (rare as diamond); 10% byproduct of pulverizing nickel ore | iron pick | TF's Tinkers platinum 4 / 1050 / 14 / 5 / 1.5, reinforced II | R2 (LC Test Pack) |
| enderium | TF: 2 tin + 1 silver + 1 platinum dust + a bucket of resonant ender (1000 mB, 4 ender pearls in a magma crucible) -> 4 enderium dust; enderium is on TE's blast list, so the dust becomes an ingot only in an induction smelter with pyrotheum (blaze powder from the Nether) | Nether, platinum, three TE machines | none of its own (the old generator gave it Redstone Armory's gelid tool material by name) | R3 (LC Test Pack: smeltery) |
| gelid_enderium | Redstone Armory: transposer fills an enderium ingot with 1000 mB cryotheum (blizz powder) | everything enderium needs plus cryotheum | RA_GELID_ENDERIUM 15 / unbreakable / 20 / 10 / 15: flux tools that run on energy | R4 (LC Test Pack) |
| pig_iron | Tinkers smeltery: 144 mB iron + 640 mB emerald (one emerald) + 80 mB blood -> 1 ingot (`PHConstruct` default return 1) | an emerald an ingot | Tinkers 3 / 250 / 6 / 2 / 1.3, Tasty | R2 |
| alumite | Tinkers smeltery: 80 aluminium + 32 iron + 32 obsidian (mB) -> 48 mB: 5 aluminium + 2 iron + 2 obsidian ingots' worth -> 3. Aluminium ore overworld (Tinkers, density 3) or aluminium oreberries; molten obsidian from lava + water in the smeltery | smeltery | Tinkers 4 / 700 / 8 / 3 / 1.3, reinforced II | R2 |
| cobalt | Tinkers Nether ore (density 8), needs a harvest-level-4 pick (`TinkerWorld`: `oreSlag` meta 1 and 2 at level 4, i.e. an alumite or steel Tinkers pick); melts in the smeltery, or in a TE induction smelter with pyrotheum (blast list) | Nether, a level-4 Tinkers pick | Tinkers 4 / 800 / 14 / 3 / 1.75, reinforced II | R2 (LC Test Pack: NTM) |
| ardite | as cobalt | as cobalt | Tinkers 4 / 500 / 8 / 3 / 2.0, Stonebound II | R3 |
| manyullyn | Tinkers smeltery 16 cobalt + 16 ardite -> 16 mB: 2 Nether ingots per ingot | as cobalt | Tinkers 5 / 1200 / 9 / 4 / 2.5 | R3-R4 |
| titanium | Mariculture crucible furnace: molten rutile + molten magnesium -> titanium (melting point 1662 C). Rutile comes from ocean-floor limestone veins (1 per 500 limestone) | ocean, crucible furnace and its heat | Mariculture's Tinkers titanium 4 / 650 / 15 / 2 / 1.5, reinforced II | R1 (LC Test Pack: NTM) |
| thaumium | Thaumcraft crucible: iron ingot + 4 Praecantatio, research THAUMIUM (`ConfigRecipes`) | crucible, early research | TC thaumium tools 3 / 400 / 7 / 2 / 22; Tinkers thaumium 3 / 400 / 7 / 2 / 1.3, Thaumic | R2 |
| thauminite | Thaumic Bases crucible: 1 thaumium ingot + 1 of each primal + 8 Vitreus + 2 Fabrico -> 8 nuggets (9 nuggets make an ingot) | research TB.Thauminite, right after TB.THAUMIUM | Thaumic Bases 3 / 974 / 7 / 2.8 / 15 | R2 (top) |
| shadow (shadow metal) | Tainted Magic: Thaumcraft crucible, iron ingot + 3 Tenebrae + 7 Metallum + 2 Praecantatio | research SHADOWMETAL, child of the auto-unlocked TAINTEDMAGIC entry | Tainted Magic 3 / 2500 / 17 / 6 / 30 | R2 |
| void (void metal) | Thaumcraft crucible: void seed (seeds + 8 Tenebrae + 8 Vacuos + 2 Alienis) + 8 Metallum | research VOIDMETAL: THAUMIUM and the hidden ELDRITCHMINOR (warp) | Thaumcraft 4 / 150 / 8 / 3 / 10, tools repair themselves | R3 |
| manasteel | Botania mana pool: iron ingot + 3000 mana | a pool and a generating flower | 3 / 300 / 6.2 / 2 / 20; tools repair from mana and pay wear with mana | R2 |
| terrasteel | Botania terrestrial agglomeration plate: manasteel + mana pearl + mana diamond + 500,000 mana; Alfheim's mana infuser takes the same inputs and mana | runic altar (5 runes for the plate) | 4 / 2300 / 9 / 3 / 26, area mining, tree felling, mana beam | R4 |
| elven_elementium | Botania elven trade: 2 manasteel -> 1, through the Alfheim portal (its core needs terrasteel nuggets; 75k mana to open). Alfheim's dimension ore needs a nether star to reach Alfheim first, so it is not cheaper | terrasteel first | 3 / 720 / 6.2 / 2 / 20 plus tool abilities | R4 |
| elvorium | Alfheim mana infuser: elementium + pixie dust + dragonstone + 500k mana | the infuser multiblock | ALFHEIM_ELVORIUM 4 / 2400 / 9.5 / 3 / 30 | R5 |
| mauftrium | Alfheim mana infuser: gaia ingot + Muspelheim and Niflheim power ingots + 1M mana | Gaia Guardian, Flugel, Surtr and Thrym bosses | ALFHEIM_MAUFTRIUM 10 / 3000 / 3 / 8 / 40 | R6 |
| abyssalnite | AbyssalCraft abyssalnite ore in the **overworld** Darklands biomes (`BiomeGenDarklands*`, y 4-31, harvest 2), smelted 1:1; also in the Abyssal Wasteland | iron pick, a Darklands biome | ABYSSALNITE 4 / 1261 / 10 / 4 / 13 | R2 |
| liquified_coralium | the refined coralium ingot: liquified coralium ore smelted 1:1. The ore is Abyssal Wasteland only (8 tries per chunk, y 0-29, harvest 4); liquid coralium also turns neighbouring ores into it, only in the Wasteland | Gateway Key (two rituals, blaze rods), abyssalnite pick | CORALIUM 5 / 1800 / 12 / 5 / 14; the plague comes from an enchantment, not the material | R3 |
| dreadium | dreadshards from Dreadlands mobs and mineshaft chests, 1 shard -> 1 ingot in the Transmutator | Dreadlands: Asorah boss, an Abyssal stronghold item, 10k PE ritual | DREADIUM 6 / 2300 / 14 / 6 / 15 | R4 |
| ethaxium | Transmutator turns End stone into ethaxium, smelted to bricks, 8 bricks + a life crystal (crystallizer) -> 1 ingot; or 4 bricks + an oblivion catalyst | End, Abyssal Wasteland, Dreadlands crystallizer | ETHAXIUM 8 / 2800 / 16 / 8 / 20; its pick mines ethaxium 10x faster | R5 |
| mithril | LOTR mithril ore deep in the Misty Mountains (about 1 vein per 4 chunks, y 0-16), smelts only in a Dwarven Forge (+1 dwarf alignment, or a found forge); mithril ingots in dwarven-mine chests (weight 10). TF's mithril (mana infused) ore never generates and has no other recipe | Middle-earth (a cheap gold ring), Misty Mountains, a forge | LOTR_MITHRIL 4 / 2400 / 9 / 5 / 8 | R4 low (LC Test Pack: Iron's Spells) |

### Gems and stones

| material | every route found | gates | own stats | rank |
|---|---|---|---|---|
| coralium (gem) | AbyssalCraft coralium ore in overworld swamps (3 tries per chunk, veins of 2-3) and oceans below y 40, 1-3 gems per ore | iron pick | the gem has no tool material; coralium tools repair with the refined ingot | R1 |
| azurite | Shadow World ore in the Shadow dimension, drops the gem | a portal of lapis blocks lit with a gold and flint lighter | AZURITE 2 / 500 / 6 / 2.5 / 25 | R3 |
| umarite | Shadow World ore in the Shadow dimension (cave-wall generator, 50 tries per chunk) | as azurite | UMARITE 10 / 4000 / 6.5 / 2.5 / 14 | R3 |
| bloodstone | Shadow World dwarf trades (2 shadow coins) and dwarf-house loot only: its ore generator places azurite ore by mistake (`WorldGenerationHandler:45`) | Shadow dimension, trading | BLOOD 3 / 1500 / 13 / 2.5 / 16 | R3 |

### TAIGA and PlusTiC (1.12.2 Tinkers add-ons)

With Tinkers' Construct 1.12.2 and Mantle in `mods/1.12.2/api/`, the 1.12.2 add-ons register into the 1.7.10 Tinkers
(`Tinkers1122On1710`), so their materials reach Tetra as Tinkers materials. Read from TAIGA 1.12.2-1.3.4 and PlusTiC 8.0.6
(`TAIGA.registerTinkerMaterials`, `Alloys`, `world/WorldGen`, `TAIGAConfiguration` defaults; PlusTiC `ModuleBase`,
`ModuleBotania`). Two facts of this pack set every TAIGA rank:

- TAIGA ores have **no furnace recipe** (`SmeltingRegistry` is empty): a Tinkers smeltery melts them, so even the plainest
  TAIGA ingot is at least R2.
- Their harvest levels 4-7 (TAIGA's duranite / valyrium / vibranium pick tiers) become `needs_diamond_tool` here
  (`ToolTags1122` caps at diamond). TAIGA's own pick-tier progression does not exist in this pack: a diamond pick mines
  every TAIGA ore, so the dimension, the rarity and the alloy steps decide the rank.

The End is ranked above the Nether: reaching it needs a stronghold and eyes of ender (Nether blaze powder).

| material | cheapest route | where the inputs come from | own stats (Tinkers head: uses / speed / attack / level) | rank |
|---|---|---|---|---|
| eezo | eezo ore, smeltery | just above bedrock, y 0-10, 3 tries a chunk, overworld and other dimensions | 50 / 23 / 3.5 / 4 (crafting material) | R2 |
| terrax | smeltery 1 karmesine + 1 ovium + 1 jauxum -> 2 | the three ores replace overworld andesite, diorite and granite (8 tries each) | 444 / 4.77 / 2.9 / 4 | R2 (top) |
| basalt (stone) | basalt block melted and cast | beside overworld lava below y 64, 12 tries | 200 / 3 / 2.5 / 0 | R2 |
| tiberium | tiberium ore (drops crystals), smeltery | Nether, common: 15 tries, y 32-128 | 80 / 3.3 / 4 / 2 | R3 (low) |
| triberium | smeltery 5 tiberium + 1 basalt (or 2 dilithium) -> 1 | Nether + overworld | 223 / 6.2 / 8.35 / 2 | R3 |
| meteorite | meteorite rock, the shell of TAIGA meteors: 1 block crafts into 9 ingots | overworld and other dimensions, rare meteors | 1500 / 1.5 / 1.5 / 3 | R3 (low) |
| obsidiorite (stone) | smeltery 1 meteorite + 1 obsidian -> 1 (the End cubes' shell, 1 block -> 9, comes later) | meteor + obsidian | 1500 / 0.5 / 0.5 / 4 | R3 |
| prometheum | prometheum ore, smeltery | deep Nether, y 0-32, 18 tries of 2-4 | 844 / 4.75 / 6.6 / 5 | R3 |
| ignitz | smeltery 2 ardite + 2 terrax + 1 osram -> 2 | ardite and osram (beside Nether lava, 1 try a chunk) | 350 / 2 / 6.66 / 4 | R3 |
| seismum | smeltery 4 obsidian + 2 triberium + 1 eezo -> 4 | Nether + overworld | 780 / 3.66 / 6.05 / 4 | R3 |
| tritonite | smeltery 3 cobalt + 2 terrax -> 2 | Nether cobalt | 780 / 8 / 3.3 / 4 | R3 |
| valyrium | valyrium ore, smeltery | Nether, rare: 10 tries of 2-4 | 1111 / 5.37 / 4.8 / 6 | R3 |
| duranite | the core of TAIGA meteors, smeltery | overworld, about 1 meteor try a chunk | 1550 / 3.2 / 3.2 / 5; Analysing -> intuit | R3 |
| vibranium | vibranium ore, smeltery | overworld stone y 0-64 in hills, ice, mesa and desert biomes (8 tries), 1 try in 15 chunks anywhere | 1235 / 7.62 / 8.1 / 7 | R3 (top) |
| aurorium | aurorium ore, smeltery | End stone y 32-48, 10 tries of 2-4 | 750 / 3.6 / 3.78 / 4; Arcane | R4 (low) |
| palladium | palladium ore, smeltery | End stone y 48-64, 10 tries of 2-4 | 797 / 4.35 / 6.8 / 5 | R4 (low) |
| lumix | smeltery 1 palladium + 1 terrax -> 1 | End | 666 / 3.84 / 3.92 / 4 | R4 |
| astrium | smeltery 3 terrax + 2 aurorium -> 2 | End | 750 / 8.35 / 5.4 / 4 | R4 |
| fractum | smeltery 3 triberium + 3 obsidian + 1 abyssum -> 2 | abyssum: End, the islands' underside | 538 / 5.71 / 6.93 / 2 | R4 |
| uru | uru ore, the core of obsidiorite cubes, smeltery | End, 1 cube try a chunk | 877 / 2 / 7.2 / 6 | R4 |
| violium | smeltery 3 aurorium + 2 ardite -> 2 | End + Nether | 925 / 3.8 / 3.75 / 4; Arcane | R4 |
| niob | smeltery 3 palladium + 1 duranite + 1 osram -> 3 | End + overworld + Nether | 700 / 4.5 / 4.5 / 4; Reviving (no Tetra match) | R4 |
| proxii | smeltery 3 prometheum + 3 palladium + 1 eezo -> 3 | Nether + End | 625 / 6.8 / 4.21 / 5 | R4 |
| dyonite | smeltery 3 triberium (or 12 tiberium) + 1 fractum + 1 seismum + 1 osram -> 3 | fractum (End) | 900 / 6.45 / 5 / 5 | R4 (top) |
| imperomite | smeltery 3 duranite + 1 prometheum + 1 abyssum -> 2 | overworld + Nether + End | 1350 / 4.65 / 5.9 / 5 | R4 (top) |
| yrdeen | smeltery 3 uru + 3 valyrium + 1 osram (or eezo, or abyssum) -> 3 | End + Nether | 999 / 9.1 / 3 / 4; Naturebound -> regenerating | R4 (top) |
| nucleum | smeltery 3 proxii + 1 abyssum + 1 osram -> 3 (or from imperomite or niob) | an alloy of R4 alloys | 505 / 17.5 / 9.5 / 6; Decay, Mutate -> irradiated | R5 |
| solarium | smeltery 2 valyrium + 2 uru + 1 nucleum -> 2 | nucleum | 1100 / 24 / 7 / 7; Superheavy, Crushing | R5 (top) |
| nihilite | smeltery 1 vibranium + 1 solarium -> 1 | solarium | 400 / 2.8 / 4.5 / 6 | R6 |
| adamant | smeltery 1 vibranium + 1 solarium + 3 iox -> 3; iox: 2 eezo + 2 abyssum + 2 osram + 9 obsidiorite -> 1 | solarium, TAIGA's last metal | 1750 / 6 / 6 / 7 | R6 |
| mirion (PlusTiC) | smeltery, per ingot 1/4 ingot each of terrasteel, manasteel, elementium and cobalt + 250 mB glass | two R4 Botania metals + Nether cobalt | 1919 / 9 / 9 / 5; Mana, Mirabile | R5 (low) |
| iridium (PlusTiC) | bound to `ingotIridium`; **no jar in this pack registers that name** (Alfheim, Minechem and RotaryCraft only read it), so its source is unknown | - | 520 / 6 / 5.8 / 2; Dense, Alien | R5 (assumed, like IC2 iridium) |

TAIGA's own stats run far past Tetra's scale (solarium speed 24, eezo 23, harvest levels up to 7). They were recorded only;
for example vibranium, TAIGA's top ore, is R3 here because nothing gates its overworld ore beyond a diamond pick.

### Hides, scales, fibres, fabrics, bones and rods

The rank in brackets is the research's own scale for these (0 like leather, string, bone or a blaze rod; 1 the
Nether, a mod dimension or a simple machine; 2 mid; 3 late; 4 endgame).

| item | every route found | gates | rank |
|---|---|---|---|
| `natura:imp_leather` | Natura imps always drop 2-6; groups of 8-12, breedable | Nether | R2 (1) |
| `eternalfrost:pelt` | Eternal Frost mobs (Fury Boar and others); no recipe | Freezer dimension (portal: diamond + obsidian) | R2 (1) |
| `eternalfrost:stitched_fur` | rough wool + pelt + 2 string -> 2; rough wool is 4 pelts or a mammoth drop | Freezer dimension | R2 (1) |
| `abyssalcraft:skin` | 8 coralium-plagued flesh + Essence of the Abyssal Wasteland (essence only from 100 drain-staff hits on Wasteland mobs, after a 5000 PE ritual); the Dreadlands and Omothol variants cost more | Abyssal Wasteland | R3 (2) |
| `candycraftmod:cranfish_scale` | Cranfish drop 0-2; 6-8 in Kingslime dungeon chests | Candy dimension (sugar blocks + lava bucket) | R2 (1) |
| `artifice:plaited_string` | 3 string crafted diagonally -> 1 | none | R1 (0) |
| `chromaticraft:nature_fiber` | breaking Flowivy always drops one (overworld mountain biomes); the casting table only uses it | none | R1 (0) |
| `rarm:flux_string` | TE transposer: string + 200 mB destabilized redstone, 6000 RF. **Not obtainable as shipped**: Redstone Armory registers it only if `Loader.isModLoaded("Thermal Expansion")`, and Thermal Expansion's mod id is `ThermalExpansion` | (broken check) | R2 (1-2) if fixed |
| `mna:infused_silk` | Mana and Artifice manaweaving tier 1: wool + string + minor focus | MnA tier 1 | R2 (1) |
| `mna:infused_thread` | manaweaving tier 2: infused silk + vinteum dust | MnA tier 2 | R2 (1-2) |
| `mna:runic_silk` | manaweaving tier 3: infused silk + 2 metal ritual runes | MnA tier 3 | R3 (2) |
| `magichem:chromatic_silk` | MnA manaweaving tier 5: infused bolt (12 infused silk) + stardust + moonshine | MnA tier 5 and a Magichem tier-4 step | R5 (4) |
| `magichem:auroral_silk` | Magichem sublimation tier 5: all 12 dyed chromatic silks + admixtures | endgame | R6 (4+) |
| `tconstruct:necrotic_bone` | wither skeletons, 20/25/33/50% at Looting 0-III, player kills; Tinkers' Necrotic modifier is life steal | Nether fortress | R2 (1) |
| `eternalfrost:mammoth_tusk` | mammoths always drop one (80 HP, groups of 4-11) | Freezer dimension | R2 (1) |
| `thermalfoundation:blizz_rod`, `blitz_rod`, `basalz_rod` | blizzes (cold, snowy biomes), blitzes (plains, sandy), basalzes (mountain, wasteland): 0-1 per player kill, as blaze rods | overworld | R1 (0) |
| `eternalfrost:glace_rod` | an Ice Oven smelts a blaze rod into it. The Glace mob never spawns: no natural spawn, and its dungeon spawners name `eternalfrost.Glace` while it is registered as `Glace` | Nether + Freezer frozen cobble | R2 (1) |
| `redstonearsenal:obsidian_rod` | 2 obsidian dust (pulverizer: 1 obsidian -> 4, or basalz drops) + blaze powder | a TE machine or the Nether | R2 (1) |
| `hardcoreenderexpansion:obsidian_rod` | 2 obsidian fragments, from Ender Guardians (0-3) or Enchanted Island laboratory chests | HEE's End | R3 (2) |
| `redstonearsenal:flux_infused_obsidian_rod` | obsidian rod + 2 flux crystals (a diamond filled with destabilized redstone in a transposer) | TE magma crucible + transposer, 2 diamonds | R3 (2) |
| `rarm:gelid_rod` | flux-infused rod + 2 gelid gems (flux crystal + cryotheum). **Not obtainable as shipped**, same broken check as flux string | (broken check) | R4 (3) if fixed |
| `thaumcraft:reed_rod`, `blazing_rod`, `obsidian_rod`, `icy_rod`, `quartz_rod`, `bone_rod` | infusion: sugar cane, blaze rod, obsidian, ice, nether quartz or bone + 2 shards of its primal + about 24 essentia; the bone core adds 1 warp | research INFUSION (after the alchemy line) | R3 (2) |
| `thaumcraft:silverwood_rod` | infusion: silverwood log (a rare magical tree) + all 7 shards + about 63 essentia | INFUSION | R4 (3) |

**Fabrics** (woven cloth; Tetra's wool category, base wool 1 / 1 / 5 / 200):

| item | every route found | gates | rank |
|---|---|---|---|
| `abyssalcraft:cloth` (Washcloth) | wool + cobweb | none | R1 (0) |
| `tconstruct:silky_cloth` | 8 string around a gold nugget, or a lava crystal (TinkerTools recipe) | none | R1 (0-1) |
| `thaumcraft:enchanted_fabric` (TC4), `thaumcraft:fabric` (TC6) | arcane worktable: spider silk and wool with primal vis (research ENCHFABRIC) | early Thaumcraft | R2 (1) |
| `botania:manaweave_cloth` | string made manaweave thread in a mana pool, woven | a mana pool | R2 (1) |
| `mna:infused_silk`, `mna:runic_silk` | Mana and Artifice manaweaving tiers 1 and 3 | MnA tiers | R2 (1), R3 (2) |
| `abyssalcraft:dreadcloth` | dread fragments (Dreadlands mobs) + string + leather | Dreadlands (Asorah key) | R3 (2) |
| `taintedmagic:crimson_stained_cloth`, `shadow_imbued_cloth` | enchanted fabric + crimson blood / shadow metal | Thaumcraft mid | R3 (2) |
| `thaumicbases:bloody_enchanted_fabric`, `void_cloth` | enchanted fabric + blood / void | Thaumcraft mid | R3 (2), R3 top |
| `witchery:woven_cruor` | white wool blooded by a level 4 vampire's bone needle (125 blood), smelted | vampirism | R4 low |
| `magichem:chromatic_silk`, `auroral_silk` | MnA tier 5 / Magichem sublimation tier 5 | late | R5, R6 |
| `thaumictinkerer:ichorcloth` | enchanted fabric + ichor (Kami); its robes are unbreakable | Thaumcraft endgame | R6 |

Not materials: Spellbinding Cloth (Botania, Thaumic Tinkerer: a tool with durability), wand caps, robes, Betweenlands silk bundle (a tea bag).

### Categories

The category column is checked by hand and wins over the generator's name guess (Blood Stone is a gem: its item is a polished gem
dropped by its ore, like azurite and umarite; it was a stone only because of its name). Folders and the category shown follow Tetra:

- rods go in `rod/` with category `misc` ("Rod (Misc)"), as Tetra's stick, blaze rod and end rod;
- fabrics show as `fabric`, as Tetra's wool. Tetra's fabric folder is offered only by the wool belt (`tetra:fabric/wool/`), so ours go in
  `fabric/cloth/`, and `TetraFabricModules` writes every module of the installed Tetra that takes `tetra:fibre/` again with
  `tetra:fabric/cloth/` beside it (strings, bindings, straps, grip loops). Wool is left as Tetra has it.

### Part names

Tetra names a part after its material only where its default (`<material> hilt`, `<material> bowstring`) would read wrong or the
material is special: the hilts of its rods (blaze rod "Blazing hilt", end rod "End rod") and the bowstrings not made of string (hide
"Hide cord", leather "Leather cord", phantom membrane "Twined phantom membrane"); handles, grips, bindings, straps and spikes keep the
default. Ours follow the same rule (`legacyconnector/tetra-variant-names.tsv`, read by `TetraVariantNames`): rod hilts ("Frostbitten
hilt", "Ignis core hilt") and the bowstrings of fibres other than plain string, fabrics and skins ("Dread cord", "Imp-hide cord",
"Abyssal sinew"). The module `material` renames a material whose item id makes a poor name (Thaumcraft 6's enchanted fabric is
`fabric`, AbyssalCraft's washcloth is `cloth`).

Thaumcraft wand cores (`ConfigItems`): capacity 25 for a stick, 50 greatwood, 75 for every elemental core (reed,
blazing, obsidian, icy, quartz, bone), 100 silverwood. Each elemental core refills 1 vis of its own primal every 10
seconds while the wand is under a tenth of its capacity; silverwood and greatwood have no ability. So all six
elemental cores get the same stats here, and silverwood is the best.

### Woods, stones, more gems and hides (every content mod)

A sweep of every content mod in the pack (legacy 1.7.10 and 1.12.2, and the native 1.21.1 mods Tetranomicon does not cover) added:

- **Woods** (91, category `wood`, base Tetra's oak 3 / 1.7 / 6 / 59, axe to work). Tetra's oak takes the whole `minecraft:planks`
  tag, so every mod plank was "Oak" before. Overworld trees stay on the oak scale with each tree's character (willow soft, redwood and
  amaranth dense). Nether and dimension trees sit near Tetra's crimson (150). Magic woods carry more magic capacity: greatwood
  138, silverwood 168 with stabilizing, warpwood and tainted planks unstable. Natura's own wood tool materials rank its Nether woods:
  ghostwood is wood tier, darkwood stone, fusewood iron, and bloodwood harvest 3 with 350 uses (350 here, the best wood below Alfheim's and the Dreadlands').
  Betweenlands weedwood has 120 uses (BL's own: 80). Mods covered: Natura, Witchery, AbyssalCraft, Thaumcraft 4 and 6 (one material for
  both versions' planks), Tainted Magic, Forbidden Magic, Thaumic Bases, Ars Magica 2, Botania, Alfheim, Mariculture, CandyCraft,
  Shadow World, the Betweenlands, LOTR (35 trees) and Undergarden.
- **Stones** (19, Tetra's stone scale: stone 131, blackstone 500), from Botania, AbyssalCraft (darkstone up to Omothol stone),
  the Betweenlands, LOTR (Mordor, Gondor, Rohan rock), Undergarden, Shadow World, Artifice and CandyCraft.
- **Gems without a tool material of their own** (13 + Pastel's): Undergarden utherium (its own tools: 1279 uses, diamond tier) and
  regalium; LOTR ruby, sapphire, topaz and opal; amber (Thaumcraft 4 and 6 and LOTR, one material); Ars Magica 2 blue topaz and
  moonstone; Botania mana diamond and dragonstone; AbyssalCraft shadow gem; Betweenlands valonite (its tools: 2500 uses, harvest 3).
- **Metals** whose tool material is named apart from the ingot now generate from their rows: Thaumcraft void metal (`void`),
  Tainted Magic shadow metal (`shadow`), Botania elementium (`elven_elementium`), and Betweenlands octine (1050 uses, BL's own: 900; iron).
  TAIGA's and PlusTiC's materials come from the 1.12.2 Tinkers registry now (`MetalCatalog.fromTinkers1122`); before, only
  1.7.10 Tinkers was read, so the TAIGA rows above had no material. TAIGA's abyssum, dilithium, iox, jauxum, karmesine, osram and
  ovium are plain ores in TAIGA (no tool stats) and stay out.
- **Hides, scales, bones, fibres**: LOTR gemsbok hide, lion and warg fur, bones and horns; Betweenlands lurker skin, anadia scales,
  slimy bone and angler tooth; Undergarden brute tusk; Gany's Nether silverfish scale; Botania mana string; Witchery golden thread;
  Farmer's Delight straw (fibre, like Tetra's vine) and canvas (fabric).

How the list works (generic, `tetra-extra-materials.tsv`):

- the item column may hold several ids, `,` separated: one material for the same substance from several mods or versions; the first
  id present names it, and its stats row (keyed by the same list) is found by any of them;
- categories `metal`, `gem` and `stone` are listed too, for items not named `x_ingot`/`x_gem` (a crystal, a shard, LOTR's `item.ruby`).
  Keys drop the form words: `item.`/`tile.`, `_planks`, `_crystal`, `_shard`, `_gem`;
- a row is looked up by item id before the material name, so a listed key that equals a metal's name (Shadow World's shadow planks)
  never takes that metal's row;
- **cloaked items** (`compat/tetra/TetraCloaks`): a mod that reveals items with progress through the Databank library cloaks the
  item itself (Pastel: its gemstones read "Black Dye (Cloaked)" until an advancement such as `pastel:create_onyx_shard`). While
  Databank's client check (`ItemHiddenType.isVisibleClient`) says a generated material's item is cloaked, Tetra still lists the
  material, but every name of it (material, prefix, socket, named parts) is drawn as Minecraft's obfuscated text (a wrapper over the
  client language). A workbench preview built with it shows the current item's stats with every value obfuscated
  (`mixin/compat/TetraWorkbenchStatsCloakMixin`), and the magic capacity preview stays the current item's (`TetraMagicCapacityCloakMixin`).
  After the advancement, names and stats show normally. This is generic: any material whose item Databank cloaks, and nothing changes
  without Databank. Pastel's rows: topaz, citrine, onyx and moonstone shards, pure malachite, dragonbone.
  An item that already holds a cloaked material shows its workbench and holosphere stats obfuscated, and every tooltip line under
  its name (attributes, durability, Tetra's stat lines) obfuscated too;
- **own materials** (`MetalCatalog.OWN_MATERIALS`, read from `oredict-isolated-namespaces.txt`, the list OreDictBridge uses: Pastel): such a mod's items never share a material with other mods'.
  The ore dictionary pass leaves them out of shared names (a tag bridge cannot put Pastel's topaz under `gemTopaz`), and the registry and
  listed passes key them by namespace (`pastel_topaz`, `pastel_paltaeria`), so a progress-gated gem is never the same material as
  Middle-earth's topaz or Ars Magica's moonstone;
- **names**: generated names are sentence case like Tetra's own ("Crimson stained cloth", "Dark oak"). Two materials shown under one
  name (three mods' "Obsidian rod", Middle-earth's and Pastel's topaz) are told apart: every one but the first (an unqualified key first)
  gets its mod's name in front ("Redstone Arsenal obsidian rod", "Pastel topaz"). Gem sockets take the final name, renames included;

### LC Test Pack (2026-12-18, audited 2026-12-23)

The pack the layer is tested with (CurseForge "LC Test Pack", 172 mods and eight bundled jars, NeoForge 21.1.268). The first pass had
several routes from memory and missed HBM's Nuclear Tech Mod (NTM), which sits in a jar inside a jar. On 2026-12-23 every row was
read again from the mods' recipes, bytecode, loot tables and the pack's own configs, and each finding was checked a second time.

A row is one material for every pack, ranked for the pack it was last tuned for. **Titanium, tungsten and cobalt are cheap here only
because of NTM's overworld ores**; a pack without NTM would rank titanium and tungsten R3 (Mariculture's crucible furnace, the IE arc furnace).

Older rows whose rank moved:

| material | was | now | why |
|---|---|---|---|
| titanium | R3, 1450 / 6.5 | R1, 380 / 5.5 | NTM ore, 8 veins of 6 a chunk, plain furnace |
| cobalt | R3, 1250 / 6.4 | R2 top, 820 / 6 | NTM ore near bedrock, diamond-rare, no Nether |
| nickel, invar | R2 | R1 top | ElectriCraft nickel, 6 veins of 8 |
| platinum | R3, 1400 / 6.6 | R2 top, 800 / 5.6 | TE induction smelter: nickel ore + cinnabar gives a platinum ingot; four rare ores besides |
| enderium | R4, 2400 / 7.6 | R3 low, 1400 / 6.8 | Tinkers smeltery on lava: 4 ingots from 2 tin, 1 silver, 1 platinum and 4 pearls; no Nether |
| gelid enderium | R5, 3400 / 9.5 | R4 low, 2200 / 7.8 | it follows enderium |
| mithril | R4, 2500 / 7.8 | R4 low, 1900 / 7.6 | Iron's Spells ore, pulverized 1 -> 2; the netherite-level pick is the gate |
| dark steel | no effect | energized 1 | Ender IO's energy upgrade pays its tools' wear |

NTM's own tools do not extend the game's tiered tool class, so its metals get a material only through a row here. Its Space content (iridium,
palladium, its own nickel and zinc) is off in this pack.

The pack's rows, cheapest first (uses / hardness / efficiency):

| material | category | rank | numbers | effect | cheapest route |
|---|---|---|---|---|---|
| zinc | metal | R1 | 200 / 4.8 / 6.4 |  | Create zinc ore (8 tries of 12, y -63..70) or II zinc ore (2 veins of 10), furnace; a soft, brittle metal, below tin |
| tin | metal | R1 | 200 / 4 / 4.5 |  | TF tin ore (8 veins of 8, y 20-55) or ElectriCraft's (8 of 8), furnace; soft like lead but light; TF gave it tools |
| crude steel | metal | R1 (bottom) | 220 / 5 / 5 |  | Ender IO Endergy alloy smelter, 1 gravel + 1 clay ball + 1 cobblestone -> 1 (no iron in it); a metal made of rubble, so stone-like |
| aluminum | metal | R1 | 240 / 4.8 / 8 |  | ElectriCraft aluminum ore (10 veins of 8, y 60-128, stone pick) or IE bauxite (8 of 4, y 40-85), furnace; light metal: low density, fast |
| gunmetal | metal | R1 | 320 / 5.3 / 6 |  | Point Blank, 1 iron + 1 copper crafted into a mesh, furnace; or 1 copper + 1 aluminium on an NTM anvil |
| uranium | metal | R1 (top) | 340 / 5.3 / 5.6 | irradiated=1 | NTM uranium ore (7 veins of 5, up to y 32, iron pick), furnace; also IE, ReactorCraft and Artifice ore; NTM's ingot is radioactive -> irradiated; soft and dense |
| brass | metal | R1 (top) | 360 / 5.2 / 7.2 |  | 3 copper dust + 1 zinc dust -> 4 by hand (dusts from ore + IE hammer), furnace; or IE alloy kiln 3 + 1 -> 4; Create's mixer needs a heated basin, 1 + 1 -> 2 |
| constantan | metal | R1 (top) | 370 / 5.3 / 6.8 |  | 1 copper + 1 nickel -> 2: IE dust crafting + furnace or alloy kiln; both ores are common |
| tungsten | metal | R1 (top) | 380 / 5.5 / 6 |  | NTM tungsten ore, common (10 veins of 8, up to y 64, iron pick), plain furnace; only Immersive Intelligence's own ore needs the IE arc furnace; very dense and stiff |
| `weaversparadise:cotton_cloth` | fabric | R1 | 290 / 1 / - |  | Weavers Paradise, about 24 raw cotton on a spinning jenny and the clothcrafting station |
| `immersiveengineering:hemp_fabric` | fabric | R1 | 320 / 1.2 / - |  | Immersive Engineering, 8 hemp fibre + 1 stick; its "tough fabric" |
| `weaversparadise:silk_cloth` | fabric | R1 | 330 / 1 / - |  | Weavers Paradise, about 30 string on a spinning jenny and the clothcrafting station |
| `ebwizardry:magic_silk` | fabric | R1 (top) | 420 / 1.2 / - | stabilizing=10 | Electroblob's Wizardry, 4 string + 1 magic crystal; the cloth of its robes -> magic |
| `immersiveengineering:hemp_fiber` | fibre | R1 | 260 / 1.1 / - |  | Immersive Engineering hemp, seeds from grass, up to 3 fibres a ripe crop; a step over string |
| aquamarine | gem | R1 | 600 / 4.9 / 6.6 |  | Astral Sorcery aquamarine shale in sand (64 tries a chunk, y 48-66), about 2.7 gems a block with a stone shovel; a soft gem |
| `autumnity:snail_shell_piece` | scale | R1 | 250 / 3.9 / - |  | Autumnity, 1 when a baby snail grows up; like Tetra's turtle scute |
| `atmospheric:yucca_planks` | wood | R1 | 64 / 2.8 / 2.1 |  | Atmospheric yucca, overworld; light |
| `atmospheric:aspen_planks` | wood | R1 | 70 / 3 / 2.2 |  | Atmospheric aspen, overworld; on Tetra's oak scale |
| `atmospheric:laurel_planks` | wood | R1 | 74 / 3.2 / 2.2 |  | Atmospheric laurel, overworld; on Tetra's oak scale |
| `autumnity:maple_planks` | wood | R1 | 78 / 3.3 / 2.2 |  | Autumnity maple, overworld; on Tetra's oak scale |
| `atmospheric:kousa_planks` | wood | R1 | 78 / 3.3 / 2.2 |  | Atmospheric kousa, overworld; on Tetra's oak scale |
| `atmospheric:morado_planks` | wood | R1 | 88 / 3.5 / 2.3 |  | Atmospheric morado, overworld; on Tetra's oak scale |
| `atmospheric:grimwood_planks` | wood | R1 | 95 / 3.6 / 2.4 |  | Atmospheric grimwood, overworld; on Tetra's oak scale |
| `atmospheric:rosewood_planks` | wood | R1 | 105 / 3.8 / 2.6 |  | Atmospheric rosewood, overworld; hard and dense |
| `immersiveengineering:treated_wood` | wood | R1 (top) | 130 / 3.6 / 2.6 |  | 8 planks + a bucket of creosote (IE coke oven: 2 coal or 4 logs) -> 8; IE's own tool handles are made of it |
| energetic alloy | metal | R2 | 260 / 4.6 / 11 |  | Ender IO alloy smelter, 1 gold + 1 redstone + 1 glowstone dust -> 1 (witches drop glowstone, so no Nether needed); soft and precious like gold |
| energetic silver | metal | R2 | 280 / 4.6 / 11.5 |  | Ender IO Endergy alloy smelter, 1 silver + 1 redstone + 1 glowstone dust -> 1; the silver twin of energetic alloy |
| conductive iron | metal | R2 (low) | 400 / 5.4 / 7 |  | Ender IO alloy smelter, 1 iron + 1 redstone dust -> 1 (10,000 RF) |
| beryllium | metal | R2 (low) | 420 / 5.4 / 8 |  | NTM beryllium ore (6 veins of 4, up to y 32, iron pick), furnace; the lightest metal here, stiff |
| electrical steel | metal | R2 | 600 / 5.8 / 7.6 |  | Ender IO alloy smelter, steel + silicon, or iron + coal dust + silicon (silicon: SAG mill, 50% per sand) |
| pulsating iron | metal | R2 | 640 / 5.6 / 8 |  | Ender IO alloy smelter, 1 iron + 1 ender pearl -> 1 |
| signalum | metal | R2 | 640 / 5.8 / 8.6 |  | 3 copper + 1 silver + 10 redstone -> 4: Ender IO alloy smelter in one step, or TF dust crafting with a bucket of destabilized redstone (magma crucible) + plain furnace, or the smeltery |
| lumium | metal | R2 (top) | 700 / 5.6 / 9 |  | 3 tin + 1 silver + 4 glowstone dust -> 4: Ender IO alloy smelter in one step, or TF dust crafting with a bucket of energized glowstone + plain furnace, or the smeltery |
| vibrant alloy | metal | R2 (top) | 760 / 5.6 / 9 |  | Ender IO alloy smelter, energetic alloy + ender pearl |
| vivid alloy | metal | R2 (top) | 780 / 5.6 / 9.2 |  | Ender IO Endergy alloy smelter, energetic silver + ender pearl |
| cdalloy | metal | R2 (top) | 1000 / 6 / 8 |  | NTM crucible, 8 steel + 1 cadmium -> 9; cadmium from ReactorCraft ore (3 veins of 9), smelted |
| astral starmetal | metal | R2 (top) | 800 / 6 / 8.6 | stabilizing=20 | Astral Sorcery, an iron ore block under a focused starlight beam (a shrine's collector crystal + a Linking Tool) becomes starmetal ore; diamond pick, furnace 1:1; magic -> stabilizing |
| dura steel | metal | R2 (top) | 1100 / 6.2 / 9 |  | NTM crucible, 5 steel + 3 tungsten + 1 cobalt -> 9 (needs a steel anvil); NTM's high-speed steel |
| `lotr:orcsteel` | metal | R3 (low) | 400 / 5.5 / 6 |  | LOTR morgul iron ore (20 veins of 8 in Mordor and Angmar), smelted in an Orc Forge; its own 400 uses / 6 / 2.5 |
| ironwood | metal | R3 (low) | 512 / 5 / 6.5 |  | Twilight Forest, 1 liveroot + 1 iron ingot + 1 gold nugget -> 1 raw ironwood, smelted -> 2 ingots; only the portal as a gate; TF's own 512 uses, enchantability 25 |
| steeleaf | metal | R3 | 131 / 6 / 8 | prosperous=1 | Twilight Forest chests (large hollow hill 1-4, labyrinth, dark tower), no boss needed for the first; renewable with Twilight Delight's ironwood leaves (4%); light and springy; TF's steeleaf pickaxe has Fortune II, the sword Looting II -> prosperous |
| `lotr:uruksteel` | metal | R3 (low) | 550 / 6 / 6 |  | LOTR, iron ingot + coal in an Orc Forge; its own 550 uses / 6 / 3 / 5: hard and heavy |
| `lotr:bluedwarfsteel` | metal | R3 (low) | 650 / 6 / 7 |  | LOTR, iron ingot + blue rock in a Dwarven Forge; its own 650 uses / 7 / 3 / 12 |
| `lotr:galvorn` | metal | R3 (low) | 600 / 6 / 7 |  | LOTR, iron ingot + quendite crystal in a Dwarven Forge; its own 600 uses / 7 / 3 / 15 |
| soularium | metal | R3 (low) | 950 / 6.2 / 7.6 |  | Ender IO alloy smelter, 1 gold + 1 soul sand (Nether) -> 1 |
| `lotr:dwarfsteel` | metal | R3 (low) | 700 / 6 / 7 |  | LOTR, iron ingot + coal in a Dwarven Forge (Middle-earth); its own 700 uses / 7 / 3 |
| `lotr:elfsteel` | metal | R3 (low) | 700 / 6 / 8 |  | LOTR, iron ingot + coal in an Elven Forge; its own 700 uses / 8 / 3 / 15: light and quick |
| electrum flux | metal | R3 | 800 / 5 / 8 | energized=1 | Redstone Arsenal, electrum dust + 200 mB destabilized redstone (TE transposer), then the induction smelter with pyrotheum; the metal of its flux tools (160,000 RF each) -> energized; soft and precious |
| weaponsteel | metal | R3 | 1300 / 6.8 / 8.4 | criticalStrike=10/1.5 | NTM rotary furnace, 1 steel + 2 flux + 100 mB coker gas (a coker unit first); made for weapons -> criticalStrike |
| crystalline alloy | metal | R3 | 1400 / 6.6 / 9.6 |  | Ender IO Endergy alloy smelter, 1 gold + 1 pulsating powder -> 1; the powder is a ground pulsating crystal: 1 diamond + 8 pulsating iron nuggets |
| end steel | metal | R3 (low) | 2000 / 8 / 12 | energized=1 | Ender IO alloy smelter, dark steel + obsidian + end stone; no End trip: end stone is cast in Tinkers from obsidian + 1/5 molten ender pearl; Ender IO's own 2000 uses / 12 / 5 / 30; its energy upgrade pays the wear -> energized |
| duraluminium | metal | R3 (top) | 1400 / 6.4 / 10 |  | Immersive Intelligence, IE arc furnace, 6 aluminium + copper + zinc + iron + silicon -> 6; the silicon is the long part; light and springy |
| ferrouranium | metal | R3 (top) | 1500 / 7 / 7.6 | armorPenetration=15 | NTM crucible, 2 steel + 1 uranium-238 -> 3 (gas centrifuges or a SILEX); depleted uranium -> armorPenetration; the alloy itself is not radioactive |
| meteorite forged | metal | R3 (top) | 100000 / 9 / 10 |  | NTM, 2 hot meteorite ingots on a tier 3 (desh) anvil; the metal of its meteorite swords |
| nethersteel | metal | R3 (top) | 1600 / 7 / 9.2 |  | Create Big Cannons, superheated mixing (blaze cakes), 1 netherite scrap + 4 steel -> 8, or + 8 cast iron -> 8 |
| `aether:enchantedgravitite` | metal | R3 (top) | 1561 / 6 / 8 |  | the Aether, 1 gravitite ore (6 veins of 4, y 0-31, iron pick) + 3 ambrosium shards in the Altar; no boss, no second dimension; it floats -> low density; the Aether's own diamond tier |
| desh | metal | R3 | 100000 / 9 / 7.5 |  | NTM, rare earth ore shredded, then a chemical plant with light oil + mercury; or vault loot; the worker's alloy: its own tools never break but are slow -> top durability, low speed |
| tcalloy | metal | R3 (top) | 1600 / 6.8 / 9 |  | NTM, 8 steel + 1 technetium -> 9; technetium from reprocessed ZIRNOX reactor fuel |
| `atum:linen_cloth` | fabric | R3 (low) | 520 / 1.1 / - |  | Atum 2, 1 flax spun into 3 thread -> 1 cloth |
| `candycraftmod:honeycomb` | gem | R3 (low) | 400 / 5 / 7 |  | CandyCraft Sugar Factory, 1 honey block (9 shards of a very common ore) -> 1; its own tools 3 / 400 / 7 / 2 / 18 |
| `aether:zanitegemstone` | gem | R3 (low) | 250 / 5 / 6 | stonebound=1 | the Aether, zanite ore (15 veins of 8, y 0-63, stone pick); its own iron tier; its tools "grow stronger" (dig faster) as they wear -> stonebound |
| `candycraftmod:pez` | gem | R3 | 1034 / 6.4 / 7.6 |  | CandyCraft PEZ ore (2 veins of 8, y 5-16, diamond pick), smelted in its Sugar Furnace; its own tools 4 / 1034 / 7.6 / 3.4 / 3 |
| crystal flux | gem | R3 | 1650 / 6.2 / 8.6 | energized=1 | Redstone Arsenal, 1 diamond + 200 mB destabilized redstone in a TE transposer; a diamond that holds flux -> energized |
| gelid | gem | R3 (top) | 1850 / 6.6 / 9.2 | frostbite=1 | Redstone Armory, 1 flux crystal + 1000 mB cryotheum in a TE transposer; needs a Legacy Connector newer than 0.5.8-nightly.510; filled with cryotheum -> frostbite |
| `twilightforest:naga_scale` | scale | R3 (2) | 600 / 4.6 / - |  | Twilight Forest, the Naga (first boss, no gate) drops 6-11; Twilight Delight's cutting board gives more from its meat and trophy |
| `atum:wolf_pelt` | skin | R3 | 360 / 3.4 / - |  | Atum 2 desert wolves, 1-3 (alpha 2-6) |
| `mynethersdelight:hoglin_hide` | skin | R3 (low) | 360 / 3.5 / - |  | My Nether's Delight, 35% from a hoglin killed with a knife |
| `twilightforest:arctic_fur` | skin | R3 (top) (2) | 520 / 3.9 / - |  | Twilight Forest yetis and winter wolves, 0-2 each, in the snowy forest (behind the Lich) |
| `quark:ravager_hide` | skin | R3 | 750 / 4.2 / - |  | Quark, 1 per ravager (raids) |
| khnumite | stone | R3 by place, stone by nature | 160 / 4.1 / 3.6 |  | Atum 2, dug as an item from khnumite blocks (4 tries of 5, y 0-20) with a shovel, no smelting; its own 160 uses / 3.6 / 1.1, below stone's speed |
| `aether:icestone` | stone | R3 | 260 / 4.4 / 4.8 | frostbite=1 | the Aether, icestone (10 veins of 10, stone pick); it freezes water and lava beside it -> frostbite |
| `aether:holystone` | stone | R3 | 131 / 4 / 4 |  | the Aether's common rock; mined blocks are its second subtype (holystone1), crafting gives the first |
| `atum:palm_planks` | wood | R3 | 74 / 2.9 / 2.2 |  | Atum 2 palms; light and flexible |
| `atum:deadwood_planks` | wood | R3 | 88 / 3.4 / 2.3 |  | Atum 2 deadwood; dry and stiff |
| `twilightforest:canopy_planks` | wood | R3 | 90 / 3.3 / 2.4 |  | Twilight Forest canopy trees; on Tetra's oak scale |
| `twilightforest:twilight_oak_planks` | wood | R3 | 95 / 3.4 / 2.4 |  | Twilight Forest twilight oak, no gate but the portal; on Tetra's oak scale |
| `aether:skyrootplank` | wood | R3 | 110 / 3.6 / 2.5 |  | the Aether's skyroot trees; on Tetra's oak scale |
| `twilightforest:mangrove_planks` | wood | R3 | 125 / 4 / 2.7 |  | Twilight Forest mangrove, in the twilight swamp (behind the Lich) |
| `twilightforest:dark_planks` | wood | R3 | 150 / 4.3 / 3.2 |  | Twilight Forest darkwood, in the dark forest (behind the Lich) |
| `twilightforest:sort_planks` | wood | R3 (top) | 200 / 4.3 / 4.4 |  | Twilight Forest sorting tree, one of its rare magic trees |
| `twilightforest:time_planks` | wood | R3 (top) | 210 / 4.4 / 4.4 |  | Twilight Forest tree of time, one of its rare magic trees |
| `twilightforest:trans_planks` | wood | R3 (top) | 210 / 4.4 / 4.4 |  | Twilight Forest tree of transformation, one of its rare magic trees |
| `twilightforest:mine_planks` | wood | R3 (top) | 230 / 4.7 / 5 |  | Twilight Forest miner's tree, one of its rare magic trees; the hardest of the four |
| bismuth | metal | R4 | 100000 / 19 / 50 | vampiric=1 | NTM, 9 nuggets from reprocessed reactor waste (SILEX, PUREX); soft and precious; its own tools drain life -> vampiric |
| endium | metal | R4 (low) | 1800 / 7 / 12 |  | Gany's End endium ore in End stone (15 veins of 7, y 20-119), furnace; Hardcore Ender Expansion's endium ingot shares the material (End too); its own tools are fast (12) but brittle |
| bismuth bronze | metal | R4 (low) | 1800 / 7 / 9.6 |  | NTM crucible, 8 copper + 1 bismuth + flux -> 9; bismuth is the gate |
| arsenic bronze | metal | R4 (low) | 1800 / 7.2 / 9.6 |  | NTM crucible, 8 copper + 1 arsenic + flux -> 9; arsenic from oily scrap + high-performance solvent in the ore acidizer |
| tungsten carbide | metal | R4 (low) | 1800 / 7.8 / 11 |  | NTM pyrolysis oven, tungsten dust + 2000 mB syngas (the oven needs a bismoid circuit); the classic cutting-tool material: hard, fast, stiff |
| knightmetal | metal | R4 (low) | 2000 / 7.6 / 9.8 | armorPenetration=15 | Twilight Forest goblin knight stronghold (behind the Naga and the Lich): 9 armor shards from its goblins and helmet crabs, smelted -> 1; no Minoshroom and no Knight Phantoms needed; TF's knightmetal hits armored targets harder -> armorPenetration |
| melodic alloy | metal | R4 | 2000 / 7.3 / 10.2 |  | Ender IO Endergy alloy smelter, 1 end steel + 1 popped chorus fruit (the outer End) -> 1 |
| saturnite | metal | R4 | 2100 / 7.6 / 10 |  | NTM rotary furnace, 4 high-speed steel dust + 1 copper dust + 250 mB reformate gas -> 2 (late oil chain) |
| magnetized tungsten | metal | R4 (top) | 4500 / 12 / 16 |  | NTM blast furnace, 1 tungsten block + 1 schrabidium ingot -> 9 |
| `hbm:ingot_starmetal` | metal | R4 (top) | 3000 / 16 / 20 | stun=10/2 | NTM blast furnace, 1 saturnite + 1 meteorite ingot; or rare meteorite loot; NTM's own 3000 uses / speed 20 / enchantability 100, its tools stun -> stun. Not Astral Sorcery's starmetal |
| `ends_delight:dragon_tooth` | bone | R4 | 1900 / 7.4 / 9 |  | End's Delight, 3-6 per Ender Dragon; its own tier 1561 uses / 8 / 3.5 |
| volcanic | gem | R4 (low) | 100000 / 19 / 50 |  | NTM volcanic gem, from diamond ore touched by volcanic lava (a fissure bomb or a volcano missile); its own tools are netherite level |
| alexandrite | gem | R4 | 2000 / 7.2 / 9.8 | stabilizing=20 | NTM alexandrite ore, 1 vein of 3 in 100 chunks (y 10-14, iron pick); the prestige gem -> magic |
| rad | gem | R4 (top) | 2200 / 7.4 / 10 | irradiated=2 | NTM radioactive gem, diamond ore touched by rad lava (after one nuke), or an exposure chamber (1 diamond + 1 muon) |
| `quark:dragon_scale` | scale | R4 (top) (4) | 2200 / 5.6 / - |  | Quark, 1 per Ender Dragon from the second one on |
| `twilightforest:alpha_fur` | skin | R4 (3) | 1400 / 4.5 / - | frostbite=1 | Twilight Forest, 6 per Alpha Yeti (behind the Naga and the Lich); its armor chills attackers -> frostbite |
| `irons_spellbooks:dragonskin` | skin | R4 (3) | 1800 / 4.8 / - |  | Iron's Spells, 6-10 per Ender Dragon |
| schrabidate | metal | R5 (low) | 4000 / 20 / 25 | irradiated=1 | NTM chemical plant, iron dust + schrabidic acid (about 1/8 schrabidium each, and a first charged pellet from a fusion reactor); radioactive -> irradiated |
| fiery | metal | R5 (low) | 3050 / 9.1 / 12 |  | Twilight Forest, 1 iron ingot + 1 fiery blood (the Hydra, 7-10 a kill, behind the Naga, the Lich and the labyrinth's meef stroganoff) or 1 fiery tears (the Ur-Ghast's chest, 2-10); TF's own 1024 uses, harvest 4 |
| pyrium | metal | R5 | 3400 / 9.4 / 12.5 |  | Iron's Spells, exactly 1 per vault of the Nether citadel; each vault takes a Decrepit Key, which only the fire boss Tyros drops (1 per kill) |
| chainsteel | metal | R5 | 8000 / 22 / 14 |  | NTM, steel folded on a tier 3 (desh) anvil ten times over: 1024 steel + 1024 coal dust an ingot |
| stellar alloy | metal | R5 (top) | 5000 / 14 / 16 | energized=2 | Ender IO Endergy alloy smelter, 1 nether star (the Wither) + 1 melodic alloy + 4 clay balls -> 2; Ender IO's last alloy, its own tools 5000 uses / 16 / 11; its energy upgrade pays the wear -> energized |
| osmiridium | metal | R5 | 9000 / 20 / 30 |  | NTM, ore acidizer with 1000 mB schrabidic acid; or gold -> bismuth -> osmiridium with the Book of Lemegeton (2 schrabidium, 2 euphemium nuggets); the densest metal |
| schrabidium | metal | R5 | 10000 / 47 / 50 | irradiated=2 | NTM, uranium ore turned into schrabidium ore by a nuclear blast (1 in 250) or by touching rad lava (20%, after one nuke), diamond pick, furnace; or an exposure chamber; its own 10,000 uses / speed 50 / enchantability 200, its tools irradiate -> irradiated |
| combine steel | metal | R5 (top) | 8500 / 22 / 40 | vampiric=1 | NTM crucible, 2/3 magnetized tungsten + 1/3 Watz mud (a Watz reactor); its own 8500 uses / speed 40, its sword drains life -> vampiric |
| dineutronium | metal | R5 (top) | 100000 / 24 / 100 |  | NTM, iron raised step by step with the Book of Lemegeton (2 schrabidium ingots, 2 euphemium nuggets, enchanted books); or an exposure chamber; matter of neutron density |
| `pastel:pure_bloodstone` | gem | R5 | 10000 / 10.4 / 12.5 |  | Pastel pure bloodstone, grown in its late crystal machine; its own tools 10,000 uses / 11.5 / 7 / 1; hidden until its advancement, as every Pastel material |
| euphemium | metal | R6 | 40000 / 50 / 60 | stabilizing=40 | NTM, 9 schrabidium ingots an ingot in the SOL blaster (a solinium core a shot), or reprocessed HES-326 fuel |
| `thaumictinkerer:ichorium` | metal | R6 | 100000 / 13 / 15.5 | unbreaking=1 | Thaumic Tinkerer KAMI, 1 thaumium + 1 diamond + 3 ichor + 100 of each primal vis; 8 ichor = 1 nether star + a Nether and an End shard + 128 essentia, after nearly every Thaumcraft research; its own tools never break -> unbreaking |
| electronium | metal | R6 | 100000 / 60 / 100 |  | NTM's last metal, 2 dineutronium + 2 charged pellets with the Book of Boxcars (8 pages + a balefire egg; the first pellet needs a fusion reactor) |
| `chromaticraft:chromastone` | metal | R6 | 6500 / 14 / 27 | regenerating=1;prosperous=3 | all seven of ChromatiCraft's other alloys and an experience gem in liquid chroma |

Left without a row: redstone alloy, construction alloy, crystalline pink slime, Create Encased chorium, cast iron, silicon, CBC Neo Warfare
carbon steel (no recipe), NTM's isotopes, fuels and plastics, Pastel's bismuth crystal (route not priced), the Thaumcraft add-ons' wand
cores and Astral Sorcery's rock crystal (each crystal has its own properties, which a Tetra material cannot show). Iron's Spells ships its own
Tetra materials for the arcane ingot, hogskin, frozen bone, magic cloth and frosted helve; the generator leaves those items alone.

Not settled, and not tested in a running game: Alfheim's kudzu vines can drop other mods' ingots (schrabidium, bismuth, titanium ...), which could
make schrabidium R4; the Aether's, Atum's and NTM's item ids are read from their code; LOTR's alignment gates were not priced.

### Found in passing (not stats)

- Redstone Armory checks `Loader.isModLoaded("Thermal Expansion")` and `"Thermal Foundation"` (with spaces), so its
  flux string, gelid rod, gelid gem and the other recipes behind those checks are never registered. The gelid
  enderium ingot's own recipe is behind the same check.
- Eternal Frost's Glace dungeon spawners name an entity that does not exist.
- Shadow World's bloodstone ore generator places azurite ore.
- TF's mithril (mana infused) ore is not in its ore generation, so TF mithril is unobtainable in survival.
- Twilight Forest 1.12.2 registers `twilightforest:ironwood_ingot`, `knightmetal_ingot`, `fiery_ingot` and `steeleaf_ingot`, so
  Tetranomicon's own `twilightforest_*` materials (condition: mod `twilightforest` loaded) apply with Tetranomicon's numbers
  when Tetranomicon is installed (a material whose items another add-on already uses is left out); otherwise this table's
  `ironwood`, `steeleaf`, `knightmetal` and `fiery` rows apply.

Thaumic Horizons (GTNH build) names `gemExquisite` only through GregTech's ore-dictionary helper; with no GregTech in the
pack it adds no material. ElectriCraft and Solaris register only metals listed above (copper, tin, silver, nickel, mithril).

### Not generated by the current list

A friend's pack log from an older build (which picked extra materials by item name) also had TF, Forbidden Magic,
Witchery-style and Botania extras: `alpha_fur`, `arctic_fur`, `naga_scale`, `icy_fang`, `brew_of_vines`,
`fanciful_thread`, `golden_thread`, `magic_silk`, `tormented_twine`, `void_string`, `impregnated_leather`,
`nullified_leather`, `blood_rod`, `inert_blood_rod`, `infernal_rod`, `profane_rod`, `witchwood_rod`, `eldritch_rod`,
`infinity_rod`, `livingwood_rod`, `dormant_livingwood_rod`, `dreamwood_rod`, `silent_dreamwood_rod`, `rod`. They are not in
`tetra-extra-materials.tsv`, so they get no material and no row here. To add one: research it as above, add its
item to `tetra-extra-materials.tsv` and its row to `tetra-material-stats.tsv`. (Tetranomicon already has
`twilightforest_naga_scale`; it matches only the modern Twilight Forest item.)
