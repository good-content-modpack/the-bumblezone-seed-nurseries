package com.goodcontent.seednurseries.mixin;

import com.goodcontent.seednurseries.NativeCultivarAliases;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Group;
import org.spongepowered.asm.mixin.injection.Redirect;

/** KC StrawBlocks.fallOn second popResource is EXACTLY the four native rice seeds;
 * first popResource still emits its five unchanged panicles. */
@Pseudo
@Mixin(targets = "com.github.ysbbbbbb.kaleidoscopecookery.block.misc.StrawBlocks", remap = false)
public abstract class KaleidoscopeStrawOutputMixin {
    @Group(name = "bcc$nativeRiceSeeds", min = 1, max = 1)
    @Redirect(method = "m_142072_(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/Entity;F)V",
            at = @At(value = "INVOKE", target = "Lcom/github/ysbbbbbb/kaleidoscopecookery/block/misc/StrawBlocks;m_49840_(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/ItemStack;)V", ordinal = 1, remap = false), require = 0)
    private void bcc$rawRiceSeeds(Level level, BlockPos pos, ItemStack nativeOutput) {
        Block.popResource(level, pos, NativeCultivarAliases.newOutput(level, nativeOutput));
    }

    @Group(name = "bcc$nativeRiceSeeds", min = 1, max = 1)
    @Redirect(method = "fallOn(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/Entity;F)V",
            at = @At(value = "INVOKE", target = "Lcom/github/ysbbbbbb/kaleidoscopecookery/block/misc/StrawBlocks;popResource(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/ItemStack;)V", ordinal = 1, remap = false), require = 0)
    private void bcc$mappedRiceSeeds(Level level, BlockPos pos, ItemStack nativeOutput) {
        Block.popResource(level, pos, NativeCultivarAliases.newOutput(level, nativeOutput));
    }
}
