/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): mixin/compat/TetraMagicCapacityCloakMixin.
 */
package org.kylebeep.legacyconnector.extras.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.item.ItemStack;
import org.kylebeep.legacyconnector.extras.tetra.cloaks.TetraCloaks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Tetra workbench, generated materials (feature {@code tetra_cloaks}, see {@link TetraCloaks}). The schematic's magic capacity preview of a material
 * whose item is still cloaked shows the current item's capacity, as the stat bars do ({@link TetraWorkbenchStatsCloakMixin}). Targets Tetra by
 * name ({@code @Pseudo}): without Tetra, or with the feature off, it does nothing.
 */
@Pseudo
@Mixin(targets = "se.mickelus.tetra.blocks.workbench.gui.GuiSchematicDetail", remap = false)
public abstract class TetraMagicCapacityCloakMixin {
    @ModifyVariable(method = "updateMagicCapacity", at = @At("HEAD"), argsOnly = true, ordinal = 1, require = 0)
    private ItemStack legacyconnector_extras$cloakPreview(ItemStack preview, @Local(ordinal = 0, argsOnly = true) ItemStack current) {
        return preview != current && TetraCloaks.cloakedStack(preview) ? current : preview;
    }
}
