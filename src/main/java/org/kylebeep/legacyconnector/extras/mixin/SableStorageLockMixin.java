/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): mixin/compat/SableRegionCacheLockMixin.
 */
package org.kylebeep.legacyconnector.extras.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.ryanhcode.sable.sublevel.storage.holding.GlobalSavedSubLevelPointer;
import dev.ryanhcode.sable.sublevel.storage.holding.SavedSubLevelPointer;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunk;
import dev.ryanhcode.sable.sublevel.storage.region.SubLevelRegionFile;
import dev.ryanhcode.sable.sublevel.storage.region.SubLevelStorageFile;
import dev.ryanhcode.sable.sublevel.storage.serialization.SubLevelData;
import net.minecraft.world.level.ChunkPos;
import org.kylebeep.legacyconnector.extras.sable.SableSaveLockFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/**
 * Sable's {@code SubLevelStorage} keeps its open region files in linked maps that every lookup reorders, without a lock. With an add-on that saves ships
 * on its own I/O thread, that thread and the server thread (loads, flushes, prunes) changed them at the same time; their links broke and
 * {@code pruneCache} looped for ever in the next save ("A single server tick has taken 40001 ms", after assembling a ship).
 *
 * <p>Every entry point now holds the storage object's own lock, so one thread at a time is inside. The saves still run off the server thread, which waits
 * at most for the save in progress. The lock is reentrant (the public methods call the private lookups) and is always taken first, before any lock the
 * add-on takes on the maps. Without such an add-on everything runs on the server thread and the lock is free (feature {@code sable_save_lock}).
 */
@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.sublevel.storage.serialization.SubLevelStorage", remap = false)
public abstract class SableStorageLockMixin {
    @WrapMethod(method = {"pruneCache()V", "flush()V", "close()V"}, require = 0)
    private void legacyconnector_extras$lockStorage(Operation<Void> original) {
        if (!SableSaveLockFeature.on) {
            original.call();
            return;
        }
        synchronized (this) {
            original.call();
        }
    }

    @WrapMethod(method = "getRegionFile(Lnet/minecraft/world/level/ChunkPos;)Ldev/ryanhcode/sable/sublevel/storage/region/SubLevelRegionFile;", require = 0)
    private SubLevelRegionFile legacyconnector_extras$lockRegionFile(ChunkPos pos, Operation<SubLevelRegionFile> original) {
        if (!SableSaveLockFeature.on) return original.call(pos);
        synchronized (this) {
            return original.call(pos);
        }
    }

    @WrapMethod(method = "getRegionStorageFile(Lnet/minecraft/world/level/ChunkPos;I)Ldev/ryanhcode/sable/sublevel/storage/region/SubLevelStorageFile;", require = 0)
    private SubLevelStorageFile legacyconnector_extras$lockStorageFile(ChunkPos pos, int index, Operation<SubLevelStorageFile> original) {
        if (!SableSaveLockFeature.on) return original.call(pos, index);
        synchronized (this) {
            return original.call(pos, index);
        }
    }

    @WrapMethod(method = "attemptLoadHoldingChunk(Lnet/minecraft/world/level/ChunkPos;)Ldev/ryanhcode/sable/sublevel/storage/holding/SubLevelHoldingChunk;", require = 0)
    private SubLevelHoldingChunk legacyconnector_extras$lockLoadHolding(ChunkPos pos, Operation<SubLevelHoldingChunk> original) {
        if (!SableSaveLockFeature.on) return original.call(pos);
        synchronized (this) {
            return original.call(pos);
        }
    }

    @WrapMethod(method = "attemptSaveHoldingChunk(Lnet/minecraft/world/level/ChunkPos;Ldev/ryanhcode/sable/sublevel/storage/holding/SubLevelHoldingChunk;)V", require = 0)
    private void legacyconnector_extras$lockSaveHolding(ChunkPos pos, SubLevelHoldingChunk chunk, Operation<Void> original) {
        if (!SableSaveLockFeature.on) {
            original.call(pos, chunk);
            return;
        }
        synchronized (this) {
            original.call(pos, chunk);
        }
    }

    @WrapMethod(method = "attemptRemoveHoldingChunk(Lnet/minecraft/world/level/ChunkPos;)V", require = 0)
    private void legacyconnector_extras$lockRemoveHolding(ChunkPos pos, Operation<Void> original) {
        if (!SableSaveLockFeature.on) {
            original.call(pos);
            return;
        }
        synchronized (this) {
            original.call(pos);
        }
    }

    @WrapMethod(method = "attemptLoadSubLevel(Lnet/minecraft/world/level/ChunkPos;Ldev/ryanhcode/sable/sublevel/storage/holding/SavedSubLevelPointer;)Ldev/ryanhcode/sable/sublevel/storage/serialization/SubLevelData;", require = 0)
    private SubLevelData legacyconnector_extras$lockLoadSubLevel(ChunkPos pos, SavedSubLevelPointer pointer, Operation<SubLevelData> original) {
        if (!SableSaveLockFeature.on) return original.call(pos, pointer);
        synchronized (this) {
            return original.call(pos, pointer);
        }
    }

    @WrapMethod(method = "attemptSaveSubLevel(Lnet/minecraft/world/level/ChunkPos;Ldev/ryanhcode/sable/sublevel/storage/serialization/SubLevelData;)Ldev/ryanhcode/sable/sublevel/storage/holding/GlobalSavedSubLevelPointer;", require = 0)
    private GlobalSavedSubLevelPointer legacyconnector_extras$lockSaveSubLevelAt(ChunkPos pos, SubLevelData data, Operation<GlobalSavedSubLevelPointer> original) {
        if (!SableSaveLockFeature.on) return original.call(pos, data);
        synchronized (this) {
            return original.call(pos, data);
        }
    }

    @WrapMethod(method = "attemptSaveSubLevel(Ldev/ryanhcode/sable/sublevel/storage/holding/GlobalSavedSubLevelPointer;Ldev/ryanhcode/sable/sublevel/storage/serialization/SubLevelData;)V", require = 0)
    private void legacyconnector_extras$lockSaveSubLevel(GlobalSavedSubLevelPointer pointer, SubLevelData data, Operation<Void> original) {
        if (!SableSaveLockFeature.on) {
            original.call(pointer, data);
            return;
        }
        synchronized (this) {
            original.call(pointer, data);
        }
    }
}
