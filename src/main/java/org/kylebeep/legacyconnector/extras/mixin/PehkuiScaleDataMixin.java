/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): mixin/compat/PehkuiScaleDataCacheMixin.
 */
package org.kylebeep.legacyconnector.extras.mixin;

import net.minecraft.world.entity.Entity;
import org.kylebeep.legacyconnector.extras.pehkui.BoxScaleCache;
import org.kylebeep.legacyconnector.extras.pehkui.CachedScale;
import org.kylebeep.legacyconnector.extras.pehkui.PehkuiSpeedupFeature;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import virtuoel.pehkui.api.ScaleData;
import virtuoel.pehkui.api.ScaleType;
import virtuoel.pehkui.api.ScaleTypes;

/**
 * {@code ScaleData.getScale(1)} first works out whether its cached value may be used and only then reads it. Pehkui writes that value only while the
 * same conditions hold, so a value that is there is returned at once. Clearing it also clears the entity's {@link BoxScaleCache}
 * (feature {@code pehkui_speedup}).
 */
@Mixin(value = ScaleData.class, remap = false)
public abstract class PehkuiScaleDataMixin implements CachedScale {
    @Shadow private float cachedScale;
    @Shadow @Final private ScaleType scaleType;
    @Shadow @Final private Entity entity;

    @Inject(method = "getScale(F)F", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector_extras$cachedScale(float delta, CallbackInfoReturnable<Float> cir) {
        if (!PehkuiSpeedupFeature.on || delta != 1.0F) return;
        float cached = cachedScale;
        if (!Float.isNaN(cached)) cir.setReturnValue(cached);
    }

    @Inject(method = "invalidateCachedScales()V", at = @At("TAIL"), require = 0)
    private void legacyconnector_extras$clearBoxCopy(CallbackInfo ci) {
        if (!(entity instanceof BoxScaleCache box)) return;
        if (scaleType == ScaleTypes.INTERACTION_BOX_WIDTH) box.legacyconnector_extras$setBoxScale(false, Float.NaN);
        else if (scaleType == ScaleTypes.INTERACTION_BOX_HEIGHT) box.legacyconnector_extras$setBoxScale(true, Float.NaN);
    }

    @Override
    public boolean legacyconnector_extras$hasCachedScale() {
        return !Float.isNaN(cachedScale);
    }
}
