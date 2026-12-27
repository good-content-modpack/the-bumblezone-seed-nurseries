package com.goodcontent.seednurseries;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class LivingPollenNurseryBlockEntity extends BlockEntity {
    private NurserySeedData seed = NurserySeedData.read(null);
    public LivingPollenNurseryBlockEntity(BlockPos pos, BlockState state) { super(BumblezoneCultivars.NURSERY_BE.get(), pos, state); }
    public String seedId() { return seed.id() == null ? "" : seed.id().toString(); }
    ItemStack seedStack(int count) { return seed.stack(count); }
    /** Initializes worldgen data while the containing chunk is still completing its load event. */
    void initializeSeedId(String value) { seed = NurserySeedData.read(StringTag.valueOf(value)); }
    @Override protected void saveAdditional(CompoundTag tag) { super.saveAdditional(tag); tag.put("Seed", seed.save()); }
    @Override public void load(CompoundTag tag) { super.load(tag); seed = NurserySeedData.read(tag.get("Seed")); }
    @Override public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet) { if (packet.getTag() != null) load(packet.getTag()); }
}
