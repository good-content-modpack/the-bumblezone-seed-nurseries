package com.goodcontent.seednurseries.mixin;

import com.goodcontent.seednurseries.CultivarHarvestBoundary;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Block.class)
public abstract class CultivarHarvestMixin {
    @Redirect(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V",
            at = @At(value = "INVOKE", target = "Ljava/util/List;forEach(Ljava/util/function/Consumer;)V"), require = 1)
    private static void simpleDrops(List<ItemStack> drops, Consumer<ItemStack> emit, BlockState state, Level world, BlockPos pos) {
        CultivarHarvestBoundary.emit(drops,emit,state,world,pos,null);
    }

    @Redirect(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;)V",
            at = @At(value = "INVOKE", target = "Ljava/util/List;forEach(Ljava/util/function/Consumer;)V"), require = 1)
    private static void entityDrops(List<ItemStack> drops, Consumer<ItemStack> emit, BlockState state,
                                    LevelAccessor world, BlockPos pos, BlockEntity block) {
        CultivarHarvestBoundary.emit(drops,emit,state,world,pos,null);
    }

    @Redirect(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;Z)V",
            at = @At(value = "INVOKE", target = "Ljava/util/List;forEach(Ljava/util/function/Consumer;)V"), remap = false, require = 1)
    private static void fullDrops(List<ItemStack> drops, Consumer<ItemStack> emit, BlockState state, Level world,
                                   BlockPos pos, BlockEntity block, Entity actor, ItemStack tool, boolean experience) {
        CultivarHarvestBoundary.emit(drops,emit,state,world,pos,actor);
    }

    @Redirect(method = "popResource(Lnet/minecraft/world/level/Level;Ljava/util/function/Supplier;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"), require = 1)
    private static boolean spawned(Level world, Entity entity) {
        return CultivarHarvestBoundary.addNativeDrop(world,entity);
    }
}
