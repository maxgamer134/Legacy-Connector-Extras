/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): mixin/compat/TetraWorkbenchStatsCloakMixin.
 */
package org.kylebeep.legacyconnector.extras.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.kylebeep.legacyconnector.extras.tetra.cloaks.TetraCloaks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tetra workbench and holosphere stats, generated materials (feature {@code tetra_cloaks}, see {@link TetraCloaks}). A preview built with a
 * material whose item is still cloaked (Databank) shows the current item's stats instead of the preview's, every value obfuscated; an item that
 * already holds a cloaked material shows its stats obfuscated. Nothing changes for any other item, without Databank, or with the feature off.
 * Targets Tetra by name ({@code @Pseudo}).
 */
@Pseudo
@Mixin(targets = {"se.mickelus.tetra.blocks.workbench.gui.WorkbenchStatsGui",
        "se.mickelus.tetra.items.modular.impl.holo.gui.craft.HoloStatsGui"}, remap = false)
public abstract class TetraWorkbenchStatsCloakMixin {
    @Unique
    private static boolean legacyconnector_extras$inner;

    @Shadow
    public abstract void update(ItemStack current, ItemStack preview, String slot, String improvement, Player player);

    @Inject(method = "update", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector_extras$cloakPreview(ItemStack current, ItemStack preview, String slot, String improvement, Player player, CallbackInfo ci) {
        if (legacyconnector_extras$inner || preview == null || preview == current || !TetraCloaks.cloakedStack(preview)) return;
        ci.cancel();
        legacyconnector_extras$inner = true;
        try {
            update(current, current, slot, improvement, player);
        } finally {
            legacyconnector_extras$inner = false;
        }
        TetraCloaks.obfuscateStatValues(this);
    }

    @Inject(method = "update", at = @At("TAIL"), require = 0)
    private void legacyconnector_extras$cloakCurrent(ItemStack current, ItemStack preview, String slot, String improvement, Player player, CallbackInfo ci) {
        if (legacyconnector_extras$inner) return;
        if (TetraCloaks.cloakedStack(current) || (preview != current && TetraCloaks.cloakedStack(preview))) TetraCloaks.obfuscateStatValues(this);
    }
}
