package com.goodcontent.seednurseries;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

/** Only successful spawns of a specific native loot-consumer input can credit harvest. */
public final class CultivarHarvestBoundary {
    private record Harvest(BlockPos anchor, CultivarDefinition cultivar, CultivarPlantings.Planting planting) {}
    private static final class WildDrop {
        final ServerPlayer player;
        final String produce;
        boolean emitted;
        WildDrop(ServerPlayer player, String produce) { this.player = player; this.produce = produce; }
    }
    private record Emission(ServerLevel level, BlockPos position, ItemStack stack, Harvest harvest, WildDrop wild) {}
    private static final ThreadLocal<Emission> ACTIVE = new ThreadLocal<>();

    private CultivarHarvestBoundary() {}

    public static void emit(List<ItemStack> drops, Consumer<ItemStack> nativeDrop, BlockState state,
                            LevelAccessor world, BlockPos position, Entity actor) {
        if (!(world instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            drops.forEach(nativeDrop);
            return;
        }
        var id = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        String wildProduce = id == null ? null : WildCropForage.PRODUCE.get(id.toString());
        WildDrop wild = wildProduce != null && actor instanceof ServerPlayer player
                && !(actor instanceof net.minecraftforge.common.util.FakePlayer) ? new WildDrop(player, wildProduce) : null;
        var cultivar = id == null ? null : CultivarCatalog.byPlant(id.toString());
        var anchor = cultivar == null ? null : CultivarPlantings.dropAnchor(level,position,state,actor);
        var planting = anchor == null || !CultivarLootModifier.isMature(level,position,state,cultivar.maturityRule())
                ? null : CultivarPlantings.lookupDrop(level,position,state,actor,anchor,cultivar);
        Harvest harvest = planting == null ? null : new Harvest(anchor.immutable(),cultivar,planting);
        if (harvest == null && wild == null) {
            // A nested unrelated drop must not inherit an enclosing harvest frame.
            Emission outer = ACTIVE.get();
            if (outer != null) ACTIVE.remove();
            try { drops.forEach(nativeDrop); }
            finally { if (outer != null) ACTIVE.set(outer); }
            return;
        }
        Emission outer = ACTIVE.get();
        try {
            for (ItemStack stack : drops) {
                var own = new Emission(level,position.immutable(),stack,harvest,wild);
                ACTIVE.set(own);
                nativeDrop.accept(stack);
            }
        } finally {
            // Preserve an outer drop frame during re-entrant processing, including exceptions.
            if (outer == null) ACTIVE.remove(); else ACTIVE.set(outer);
        }
    }

    public static boolean addNativeDrop(Level world, Entity entity) {
        Emission emission = ACTIVE.get();
        if (emission == null || world != emission.level() || !(entity instanceof ItemEntity item)
                || item.getItem() != emission.stack()) return world.addFreshEntity(entity);

        // Bind at the actual add call and clear exposure while synchronous listeners run.
        ACTIVE.remove();
        if (!world.addFreshEntity(entity)) return false;
        var itemId = ForgeRegistries.ITEMS.getKey(item.getItem().getItem());
        if (itemId == null) return true;
        if (emission.wild() != null && !emission.wild().emitted && emission.wild().produce.equals(itemId.toString())) {
            emission.wild().emitted = true;
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new com.goodcontent.seednurseries.api.event.WildVegetableDropEvent(
                    emission.wild().player,emission.position()));
        }
        var harvest = emission.harvest();
        if (harvest != null && CultivarCatalog.produces(harvest.cultivar(),itemId.toString()))
            CultivarPlantings.harvested(emission.level(),harvest.anchor(),harvest.planting());
        return true;
    }
}
