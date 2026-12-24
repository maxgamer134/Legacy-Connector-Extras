package org.kylebeep.legacyconnector.extras.mixin;

import net.minecraft.world.entity.Entity;
import org.kylebeep.legacyconnector.extras.pehkui.BoxScaleCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** The per-entity interaction box scale copy, see {@link BoxScaleCache} (feature {@code pehkui_speedup}; applied only with Pehkui, {@code MixinGate}). */
@Mixin(Entity.class)
public abstract class PehkuiEntityMixin implements BoxScaleCache {
    @Unique private volatile float legacyconnector_extras$boxWidthScale = Float.NaN;
    @Unique private volatile float legacyconnector_extras$boxHeightScale = Float.NaN;

    @Override
    public float legacyconnector_extras$boxScale(boolean height) {
        return height ? legacyconnector_extras$boxHeightScale : legacyconnector_extras$boxWidthScale;
    }

    @Override
    public void legacyconnector_extras$setBoxScale(boolean height, float scale) {
        if (height) legacyconnector_extras$boxHeightScale = scale;
        else legacyconnector_extras$boxWidthScale = scale;
    }
}
