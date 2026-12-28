package com.goodcontent.seednurseries;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Legacy dimension-local markers. New finalization follows the actual chunk. */
final class CultivarFinalizationData extends SavedData {
    private static final String NAME = "seed_nurseries_finalized";
    private final LongOpenHashSet chunks = new LongOpenHashSet();

    static CultivarFinalizationData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(CultivarFinalizationData::load, CultivarFinalizationData::new, NAME);
    }

    static CultivarFinalizationData load(CompoundTag tag) {
        CultivarFinalizationData data = new CultivarFinalizationData();
        for (long chunk : tag.getLongArray("Chunks")) data.chunks.add(chunk);
        return data;
    }

    boolean contains(long chunk) {
        return chunks.contains(chunk);
    }

    void add(long chunk) {
        if (chunks.add(chunk)) setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putLongArray("Chunks", chunks.toLongArray());
        return tag;
    }
}
