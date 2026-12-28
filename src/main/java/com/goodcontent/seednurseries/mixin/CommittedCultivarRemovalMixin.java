package com.goodcontent.seednurseries.mixin;

import com.goodcontent.seednurseries.CultivarPlantings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Level.class)
public abstract class CommittedCultivarRemovalMixin {
    @Inject(method = "markAndNotifyBlock", remap = false,
            at = @At(value = "HEAD"), require = 1)
    private void cultivar$mark(BlockPos pos, LevelChunk chunk, BlockState before, BlockState after,
                               int flags, int recursion, CallbackInfo ci) {
        // Match markAndNotifyBlock's installed-state guard before neighbor callbacks change it.
        if ((Object)this instanceof ServerLevel server && chunk != null && chunk.getBlockState(pos) == after)
            CultivarPlantings.committedStateChange(server,pos,before,after);
    }
}
