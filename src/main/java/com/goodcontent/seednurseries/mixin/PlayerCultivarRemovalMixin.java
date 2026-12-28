package com.goodcontent.seednurseries.mixin;

import com.goodcontent.seednurseries.CultivarPlantings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ServerPlayerGameMode.class)
public abstract class PlayerCultivarRemovalMixin {
    @Unique private CultivarPlantings.RemovedPlant cultivar$pending;

    @Redirect(method = "removeBlock", remap = false, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;onDestroyedByPlayer(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;ZLnet/minecraft/world/level/material/FluidState;)Z"), require = 1)
    private boolean cultivar$snapshot(BlockState state,Level world,BlockPos pos,Player player,boolean canHarvest,FluidState fluid) {
        cultivar$pending = null;
        var receipt = canHarvest && world instanceof ServerLevel level ? CultivarPlantings.beforePlayerRemoval(level,pos,state) : null;
        boolean removed = state.onDestroyedByPlayer(world,pos,player,canHarvest,fluid);
        cultivar$pending = removed ? receipt : null;
        return removed;
    }

    @Redirect(method = "destroyBlock", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/Block;playerDestroy(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/item/ItemStack;)V"), require = 1)
    private void cultivar$drop(Block block,Level world,Player player,BlockPos pos,BlockState state,BlockEntity be,ItemStack tool) {
        var receipt = cultivar$pending;
        cultivar$pending = null;
        if (player instanceof ServerPlayer server) {
            CultivarPlantings.withRemoved(receipt,server,pos,state,() -> block.playerDestroy(world,player,pos,state,be,tool));
        } else block.playerDestroy(world,player,pos,state,be,tool);
    }
}
