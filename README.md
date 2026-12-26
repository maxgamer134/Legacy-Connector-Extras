# Legacy Connector Extras

Optional extras for [Legacy Connector](https://github.com/KyleBeep/Legacy-Connector), the mod that runs old Forge mods on NeoForge 1.21.1.
Extras holds things that are a bit too much for the main mod and better as an optional download: you install it only if you want them.

**Extras is optional.** Legacy Connector works fully without it. With Extras installed, every feature has its own switch and is off unless the mods
it is for are in your pack; with the master switch off the game is exactly as without Extras.

## Requirements

- Minecraft 1.21.1 with NeoForge 21.1 or newer
- [Legacy Connector](https://github.com/KyleBeep/Legacy-Connector) nightly 712 (`0.6.2-nightly.712`) or newer, the first build with the package names `org.kylebeep.legacyconnector`; the next stable release after 0.6.2 qualifies too (required; Extras loads after it)

## Install

Put the Extras jar into the `mods` folder next to the Legacy Connector jar and start the game. Remove it again at any time; nothing in your worlds
depends on it unless a feature below says so.

## Features

Tetra materials for modern-style metals and gems and for a reviewed list of other materials are available so far; the rest is planned (see below). Every feature has its own switch
and is checked against this table by a unit test.

<!-- features:start -->
| Config key | What it changes | Needs mods | Default |
| --- | --- | --- | --- |
| `tetra_materials` | Adds Tetra materials (with hand-tuned stats, tint and names) for other mods' metals and gems: items named `x_ingot` / `x_gem`, legacy ore dictionary ingots and gems (`ingotTin`, `gemRuby`) with their legacy tool materials' stats, and Tinkers' Construct 1.7.10 materials. Metals Tetra already has are left alone. Needs a game restart. | Tetra | on |
| `tetra_extra_materials` | Adds Tetra materials for a hand-reviewed list of about 190 other mods' hides, scales, fibres, cloth (usable where Tetra takes string), bones, rods, woods, gems and stones, with Tetra-style part names ("Frostbitten hilt"). Items not in the game are skipped. Needs a game restart. | Tetra | on |
| `tetra_traits` | Gives the generated Tetra materials Extras' own effects where their stats or names call for them: Frostbite, Irradiated, Smiting, Vampiric, Jagged, Stonebound, Regenerating, Prosperous, and Energized (the tool holds Forge Energy and spends it instead of durability). Tools that never wear out (100,000-use materials, or durability switched off) still settle, hone and get their traits. Off: the materials keep only Tetra's own effects. Needs a game restart. | Tetra | on |
| `tetra_cloaks` | While a progress mod using Databank still hides an item, the Tetra material made from it is hidden too: its name, workbench stats and tooltips read as obfuscated text until the item is revealed. Client only. Needs a game restart. | Tetra, Databank | on |
| `tetra_legacy_model_type` | Lets Tetra read the older part model type `static` that some Tetra add-ons' data still uses (their parts failed to load otherwise). Needs a game restart. | Tetra | on |
| `tinkers_metals` | Adds Tinkers' Construct 1.7.10 tool materials for other mods' tool-worthy metals and gems (legacy ore dictionary and modern `x_ingot` items), through Tinkers' own IMC messages: parts from the ingot, casting and smeltery melting where a molten fluid of the metal exists. Off by default (Tinkers keeps only its own materials). Needs a game restart. | Tinkers' Construct 1.7.10 | off |
| `betweenlands_tools` | The Betweenlands weakens foreign tools (0.3x mining speed in its dimension; 0.3x damage, cut to 40 first, and knockback against its mobs), but knew only ordinary swords, tools and bows. Now Tetra, Tinkers' Construct 1.7.10 and other mods' special tools are weakened too, hoes and shears aside. Mirebound lifts it: on Tetra tools with an octine or valonite part or a valonite socket (needs `tetra_traits`), on Tinkers tools as a modifier (valonite shard + octine ingot, one slot). Tetra tools made only of Betweenlands materials are free as well. The Betweenlands' own config lists still win. Needs a game restart. | The Betweenlands (Tetra, Tinkers' Construct optional) | on |
| `machine_recipes` | Legacy crushers (Thermal Expansion's Pulverizer, RotaryCraft's Grinder) learn what the others crush, and alloy smelters (Thermal Expansion's Induction Smelter) the others' alloys, with their own mod's items as outputs; Thermal Expansion's ore rules also cover ores registered after it. Ore processing stays each mod's own. Needs a game restart. | Thermal Expansion or RotaryCraft (1.7.10) | on |
| `create_machine_recipes` | Create's crushing wheels and heated mixer learn the legacy machines' crushing and alloy recipes (and the ore dictionary's ore/ingot to dust rules), where Create has no recipe for that input or output. Needs a game restart. | Create | on |
| `version_twins` | One mod installed in two legacy versions (a 1.7.10 jar and a 1.12.2 jar): items both versions have (paired by English name, only when enough match) are one thing. Translated legacy recipes make the newer version's item and take either, its tooltip names both versions, and each version's code reads the other's plain blocks as its own (a multiblock of both versions' bricks). Both items stay registered; the older one is not hidden from recipe viewers. Needs Legacy Connector API 0.5 and a game restart. | the same mod in two legacy versions | on |
| `port_fixes` | Fixes to individual 1.7.10 mods found while they were rewritten for NeoForge 1.21.1 by hand: crashes on missing data, item dupes, wrong saved NBT keys, inverted checks, shared static state, effects asked for by server code (AbyssalCraft, Alfheim, ASJCore, Artifice, BetterStorage, ChromatiCraft, CoFH Core, DragonAPI, Gany's Surface, GeoChests, Hardcore Ender Expansion, LOTR, Mariculture, Minechem, Natura, Open Modular Turrets, qCraft, ReactorCraft, Redstone Arsenal, Redstone Armory, Rival Rebels, RotaryCraft, Shadow World, Simply Jetpacks, Thaumcraft NEI Plugin, Thermal Dynamics, Thermal Foundation). Each is a small edit of one method, made while Legacy Connector translates the mod's jar (loader API 1.0), and applied only when the method looks exactly as expected. Options in `[options.port_fixes]`: `lotr_modern_combat` (LOTR weapons on 1.21's cooldown, default true), `reika_waila_tank_lines` (default false). Not tested in a game client since the move. Needs a game restart. | the fixed mods (1.7.10) | on |
| `thaumcraft_merge` | Thaumcraft 4 (1.7.10) and Thaumcraft 6 (1.12.2) installed together are one Thaumcraft: Thaumcraft 6's Arcane Workbench also makes Thaumcraft 4's arcane recipes (paid with a Thaumcraft 4 wand), its crucible and infusion matrix also make Thaumcraft 4's crucible and infusion recipes, Thaumcraft 4's warp is Thaumcraft 6's warp, Thaumcraft 4's flux gas and goo become Thaumcraft 6's aura flux and flux goo (the Flux Scrubber cleans the aura), research counts in both Thaumonomicons, and Thaumcraft 4's NEI recipe pages show every recipe in JEI. Results become the newer version's item through `version_twins`. Not tested in a game client since the move. Needs a game restart. | Thaumcraft 4 and Thaumcraft 6 | on |
<!-- features:end -->

**Status:** early. Every feature compiles and its unit tests pass, but none has been tested in a game yet.

Not available yet, and why: [docs/feasibility.md](docs/feasibility.md) says which features can live here, and [docs/api-requests.md](docs/api-requests.md) lists what Legacy Connector's addon API still has to offer.

- Tetra materials and Tinkers' Construct 1.7.10 materials for metals that old mods only list in the legacy ore dictionary
- Shared machine recipes (alloying and crushing across Thermal Expansion, RotaryCraft, Ender IO, Tinkers' smeltery and Create)
- Thaumcraft 4 and 6 shared content, one mod in two versions (needs loader-level access, see [docs/feasibility.md](docs/feasibility.md))

The tuning of the Tetra materials is explained in [docs/Tetra-Material-Tuning.md](docs/Tetra-Material-Tuning.md).

## Turning features on and off

The config file is `config/legacyconnector_extras-common.toml` (created on first start). It has a master switch, `enabled` (`false`: Extras does
nothing), and one switch per feature under `[features]`. In game you can also use Mods > Legacy Connector Extras > Config.
Changes apply on the next game start: features register their content while the game loads, so the config comment of each says if a restart is needed.

## Compatibility

Extras uses only the public Legacy Connector addon API (`org.kylebeep.legacyconnector.api`), so it follows Legacy Connector's API promise:
it does not touch the internals of the main mod. Features whose target mods are missing do nothing.

## Reporting problems

Open an issue at <https://github.com/KyleBeep/Legacy-Connector-Extras/issues> with your `latest.log` and the list of mods. Say whether it
also happens with Extras' master switch off (then it is a Legacy Connector issue).

## Building from source

Needs JDK 21 and the Legacy Connector addon API jar:

1. In a Legacy Connector checkout run `./gradlew apiJar`; it writes `build/dist/legacyconnector-api-<version>.jar`.
2. In this repository run `./gradlew build -PlegacyApiJar=/path/to/legacyconnector-api-<version>.jar` (or copy the jar into `libs/`, which is gitignored).

The API jar is only compiled against, never bundled. `./gradlew test` runs the checks that keep the feature registry, the config keys and this README in step.

## Credits and license

The Tetra features, their tables and the tuning guide are carried over from work by [maxgamer134](https://github.com/maxgamer134) (MIT), credited in the file headers.
Legacy Connector by KyleBeep. Extras is MIT licensed, see `LICENSE`.
