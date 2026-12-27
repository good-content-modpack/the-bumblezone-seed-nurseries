package com.goodcontent.seednurseries.mixin;

import com.goodcontent.seednurseries.CultivarPlantings;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.util.BlockSnapshot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin(value = ForgeHooks.class, remap = false)
public abstract class CommittedCultivarPlacementMixin {
    // Forge awards the used-item stat only after the place event accepts and its snapshots are committed.
    // The copy is the original stack from this UseOnContext, even when the final seed was consumed.
    @Inject(method = "onPlaceItemIntoWorld", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;awardStat(Lnet/minecraft/stats/Stat;)V"),
            @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;m_36246_(Lnet/minecraft/stats/Stat;)V")
    }, remap = false, locals = LocalCapture.CAPTURE_FAILHARD, require = 1, allow = 1)
    private static void seedNurseries$afterPlacement(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir,
            ItemStack held, Level level, Player player, Item item, int count, CompoundTag originalTag,
            ItemStack original, InteractionResult result, int newCount, CompoundTag newTag, List<BlockSnapshot> changes,
            Direction side, boolean vetoed) {
        if (!(player instanceof ServerPlayer server) || vetoed || !result.consumesAction()) return;
        var recorded = new HashSet<BlockPos>();
        for (BlockSnapshot change : changes) {
            BlockPos pos = change.getPos();
            if (recorded.add(pos)) CultivarPlantings.planted(server, pos, level.getBlockState(pos), original);
        }
    }
}
