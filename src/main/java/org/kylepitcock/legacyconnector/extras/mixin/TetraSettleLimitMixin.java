package org.kylepitcock.legacyconnector.extras.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.kylepitcock.legacyconnector.extras.tetra.traits.WearlessTools;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Parts of never-breaking materials settle in a reachable number of uses ({@link WearlessTools}; feature {@code tetra_traits}). Targets Tetra
 * by name ({@code @Pseudo}): without Tetra, or with the feature off, it does nothing. The workbench's settling bar reads the same limit.
 */
@Pseudo
@Mixin(targets = "se.mickelus.tetra.module.ItemModuleMajor", remap = false)
public abstract class TetraSettleLimitMixin {
    @ModifyExpressionValue(method = "getSettleLimit", require = 0, at = @At(value = "INVOKE",
            target = "Lse/mickelus/tetra/module/ItemModuleMajor;getDurability(Lnet/minecraft/world/item/ItemStack;)I"))
    private int legacyconnector_extras$capSettleDurability(int durability) {
        return WearlessTools.settleDurability(durability);
    }
}
