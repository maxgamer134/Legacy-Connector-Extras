package org.kylepitcock.legacyconnector.extras.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.item.ItemStack;
import org.kylepitcock.legacyconnector.extras.tetra.traits.WearlessTools;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Tetra counts a tool's use on a block (prying, hammering) only when the stack can be damaged; a modular tool with its durability switched off
 * counts too ({@link WearlessTools}; feature {@code tetra_traits}). The damage call that comes with it ignores such a stack. Targets Tetra by
 * name ({@code @Pseudo}).
 */
@Pseudo
@Mixin(targets = "se.mickelus.tetra.blocks.salvage.BlockInteraction", remap = false)
public abstract class TetraWearlessInteractionMixin {
    @WrapOperation(method = "attemptInteraction", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;isDamageableItem()Z"))
    private static boolean legacyconnector_extras$countWearless(ItemStack stack, Operation<Boolean> original) {
        return WearlessTools.countsUse(stack, original.call(stack));
    }
}
