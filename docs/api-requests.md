# Requests for the Legacy Connector addon API

Extras only uses the public API (`org.kylebeep.legacyconnector.api`). These additions would let more of
maxgamer134's `content-changes` features move here. They are proposals for the maintainer; nothing in the main repository was changed. All are additions
(API 0.4), so they keep the stability promise. Per CLAUDE.md's Addon API rules: signatures contain no shim types (legacy objects are `Object`),
the implementation lives in `api/internal`, and hook calls live in `LegacyLifecycle` (`AddonHost.enter`) or `LegacyConnector.registerCapabilities`.

## R1. Read-only ore dictionary: `LegacyOreDictionary`

Needed by: Tetra materials from old mods' metals, Tinkers materials, shared machine recipes (they all start from "which items are `ingotX`, `gemX`, `oreX`, `dustX`").

```java
public final class LegacyOreDictionary {
    /** All ore names registered by hosted legacy mods of the version (1.7.10 family, 1.12.2). */
    public static List<String> names(LegacyVersion version);
    /** The modern items (each metadata variant its own item) registered under an ore name; wildcard damage resolves to damage 0. */
    public static List<ItemStack> stacks(String oreName, LegacyVersion version);
    /** The ore names of a modern stack that stands for a legacy item (empty for vanilla and modern items). */
    public static List<String> namesOf(ItemStack stack);
    /** The texture path ({@code domain:name}) a legacy item names for the stack, for tinting: Optional.empty if none. */
    public static Optional<ResourceLocation> iconOf(ItemStack stack);
}
```

Implementation in `api/internal` over `OreDictBridge`/the version's `OreDictionary` (`mcc$toModern`). Hook calls: none (read only); valid from REGISTERED on.

## R2. Legacy tool material and tier data: `LegacyToolMaterials`

Needed by: stats of Tetra/Tinkers materials from 1.7.10 `Item.ToolMaterial`s and Tinkers' registry.

```java
public final class LegacyToolMaterials {
    public record Material(String name, int harvestLevel, int uses, float efficiency, float damage, int enchantability, ItemStack repairItem) {}
    /** Tool materials of hosted legacy mods (1.7.10 family: Item.ToolMaterial incl. EnumHelper additions; 1.12.2: ToolMaterial). */
    public static List<Material> of(LegacyVersion version);
}
```

Tinkers' own materials need no request: `TConstructRegistry.toolMaterials` is reachable with `LegacyApi.classOf` and `LegacyAccess`.

## R3. Legacy inter-mod messages: `LegacyAddon.onLegacyImc`

Needed by: Tinkers materials (IMC `addMaterial`, `addPartBuilderMaterial`, `addSmelteryMelting`), machine adapters that feed Thermal Expansion's IMC.

```java
/** In LegacyAddon (default method, empty): called after the legacy mods' init and before their IMC processing; send messages with: */
default void onLegacyInterMod(LegacyImc imc) {}

public interface LegacyImc {
    /** Same as FMLInterModComms.sendMessage(modId, key, ...) of the version: NBT is given as a modern CompoundTag, stacks as ItemStack. */
    void send(String targetLegacyModId, String key, String stringValue);
    void send(String targetLegacyModId, String key, CompoundTag nbt);
    void send(String targetLegacyModId, String key, ItemStack stack);
}
```

New phase boundary between DISCOVERED and REGISTERED; hook call `AddonHost.enter(IMC)` in `LegacyLifecycle` right before the platform's IMC dispatch. Alternative without a new phase: allow `LegacyApi.runWhen` on a `LegacyPhase.IMC`.

## R4. Version twins as data

Needed by: hiding the older of two items from recipe viewers. (The Ender IO and Tinkers smeltery merges use `version_twins`.)

```java
public final class LegacyTwins {
    /** The item of another hosted legacy version that is the same thing (same mod in two versions), if the core paired them. */
    public static Optional<ItemStack> twinOf(ItemStack stack);
    /** Offers an extra pairing from an add-on (same shape as version-twins.tsv rows). */
    public static void pair(ResourceLocation older, ResourceLocation newer);
}
```

Hook call at REGISTERED (pairings are applied in `LegacyLifecycle` where the core now calls its own twin detection). Block placement redirection (the fork's `as1710`) stays core-only.

## R5. Contribute to the generated data pack and shared recipe inputs

Needed by: "same things across mods" (legacy recipes that accept any mod's sapling or plank) and recipes of machines the hub generates.

```java
public interface LegacyRecipeInputs {
    /** Declares that two or more items stand for one another in translated legacy recipes (the core widens the recipe's ingredient to the shared tag {@code <namespace>:same/<name>}). */
    void sameThing(String name, List<ResourceLocation> items);
}
// LegacyAddon: default void registerRecipeInputs(LegacyRecipeInputs inputs) {}
```

Called at REGISTERED, before the core writes the recipes of the generated data pack. (Data-pack-only parts need no API: Extras ships its own with `AddPackFindersEvent`.)

## R6. Loader hook for port fixes (only if the maintainer wants them in an add-on)

Port fixes and the Thaumcraft merge are bytecode edits during jar translation. A loader-level extension point would be needed, for example a service interface
`org.kylebeep.legacyconnector.loader.api.JarPatch { boolean applies(JarInfo); byte[] patchClass(String name, byte[] bytes); }` found with `ServiceLoader` from
mod jars in the FML service layer (an add-on is a game-layer mod and starts too late). This is a bigger design and security decision; it is listed so the
maintainer can say no. Everything that needs it stays in the main mod or upstream until then.

**In the main mod since its pull request 556 (merged 2026-12-14, nightly 461):** loader API 1.0, the interface
`org.kylebeep.legacyconnector.api.loader.LegacyClassPatcher` in the API jar (`configure(gameDirectory)`, `targets(minecraftVersion)`,
`patch(ClassNode, minecraftVersion)`), found in jars directly in `mods/` and loaded in a class loader of their own under the loader's. Patches run on
the remapped classes before the layer's own rewrites; a patch that throws is rolled back; classes of the patcher's jar count as present when
linking; the patcher jar is part of each patched jar's cache key; switches `addons.classPatches` and `addons.classPatches.<id>`. Together with
API 0.5's `LegacyApi.minecraftClass` (the hosted legacy Minecraft/Forge classes, for `LegacyAccess`), `LegacyEntities`, `LegacyEffects`,
`LegacyWorlds.bottomY/topY/particle/shownPosition` and `LegacyItems.breakingTool/attackSpeed`, which the port fixes' hooks and the Thaumcraft merge use
instead of the shim's classes and core internals.

## R7. Found while moving the port fixes onto the public API (done, API 0.5)

- **A legacy AI task from a modern goal**: `LegacyEntities.aiTask(Object legacyLiving, int mutexBits, Function<PathfinderMob, Goal> goal)`, a 1.7.10-family or
  1.12.2 `EntityAIBase` that runs the goal (what the layer's own tasks do). Natura's barley-only tempt fix uses it.
- **A legacy world's modern level**: `LegacyWorlds.fromLegacy(Object legacyWorld)`, the inverse of `toLegacy`, for server and client levels and for the
  full level behind a world-generation region. The hooks use it wherever they need a level; where the layer's own code used the live level only (block
  updates, particles, entities), they also check that the world is the level's own view (`toLegacy` of that level), so nothing reaches the level from a
  generation thread.

Both are in the main mod since its pull request 556 (API 0.5, nightly 461).
