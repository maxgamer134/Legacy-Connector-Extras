/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): mixin/compat/PehkuiInteractionBoxScaleMixin.
 */
package org.kylebeep.legacyconnector.extras.mixin;

import net.minecraft.world.entity.Entity;
import org.kylebeep.legacyconnector.extras.pehkui.BoxScaleCache;
import org.kylebeep.legacyconnector.extras.pehkui.CachedScale;
import org.kylebeep.legacyconnector.extras.pehkui.PehkuiSpeedupFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import virtuoel.pehkui.api.ScaleData;
import virtuoel.pehkui.api.ScaleType;
import virtuoel.pehkui.api.ScaleTypes;
import virtuoel.pehkui.util.ScaleUtils;

/**
 * Pehkui reads the interaction box scales of every entity an entity search scans. The full-tick value comes from the entity's own copy
 * ({@link BoxScaleCache}), stored only while the scale data's cached value is valid and cleared with it (feature {@code pehkui_speedup}).
 */
@Mixin(value = ScaleUtils.class, remap = false)
public abstract class PehkuiInteractionBoxMixin {
    @Inject(method = "getInteractionBoxWidthScale(Lnet/minecraft/world/entity/Entity;F)F", at = @At("HEAD"), cancellable = true, require = 0)
    private static void legacyconnector_extras$cachedWidth(Entity entity, float delta, CallbackInfoReturnable<Float> cir) {
        if (PehkuiSpeedupFeature.on && delta == 1.0F && entity instanceof BoxScaleCache box) {
            cir.setReturnValue(legacyconnector_extras$cached(entity, box, ScaleTypes.INTERACTION_BOX_WIDTH, false));
        }
    }

    @Inject(method = "getInteractionBoxHeightScale(Lnet/minecraft/world/entity/Entity;F)F", at = @At("HEAD"), cancellable = true, require = 0)
    private static void legacyconnector_extras$cachedHeight(Entity entity, float delta, CallbackInfoReturnable<Float> cir) {
        if (PehkuiSpeedupFeature.on && delta == 1.0F && entity instanceof BoxScaleCache box) {
            cir.setReturnValue(legacyconnector_extras$cached(entity, box, ScaleTypes.INTERACTION_BOX_HEIGHT, true));
        }
    }

    @Unique
    private static float legacyconnector_extras$cached(Entity entity, BoxScaleCache box, ScaleType type, boolean height) {
        float cached = box.legacyconnector_extras$boxScale(height);
        if (!Float.isNaN(cached)) return cached;
        ScaleData data = type.getScaleData(entity);
        float scale = data.getScale(1.0F);
        if (data instanceof CachedScale c && c.legacyconnector_extras$hasCachedScale()) box.legacyconnector_extras$setBoxScale(height, scale);
        return scale;
    }
}
