package com.goodcontent.seednurseries.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.PinkPetalsBlock;
import net.minecraft.world.level.block.TallFlowerBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Guard native direct calls too, including magic/automation which bypasses Forge bonemeal events. */
@Mixin({TallFlowerBlock.class, PinkPetalsBlock.class})
public abstract class NativeFlowerBonemealMixin {
    @Inject(method = "isValidBonemealTarget", at = @At("HEAD"), cancellable = true, require = 1)
    private void bc$validOnlyAtOrigin(LevelReader reader, BlockPos pos, BlockState state, boolean client,
                                      CallbackInfoReturnable<Boolean> result) {
        Level level = reader instanceof Level actual ? actual : reader instanceof ServerLevelAccessor access ? access.getLevel() : null;
        if (level == null || !bc$isOrigin(level)) result.setReturnValue(false);
    }

    @org.spongepowered.asm.mixin.Unique
    private static boolean bc$isOrigin(Level level) {
        return level.dimension().location().equals(new ResourceLocation("the_bumblezone", "the_bumblezone"));
    }

    @Inject(method = "performBonemeal", at = @At("HEAD"), cancellable = true, require = 1)
    private void bc$onlyMultiplyAtOrigin(ServerLevel level, RandomSource random, BlockPos pos,
                                         BlockState state, CallbackInfo ci) {
        if (!bc$isOrigin(level)) ci.cancel();
    }
}
