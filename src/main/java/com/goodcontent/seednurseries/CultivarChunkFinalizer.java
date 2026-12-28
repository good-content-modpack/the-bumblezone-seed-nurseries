package com.goodcontent.seednurseries;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.common.IPlantable;
import net.minecraftforge.event.level.ChunkDataEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class CultivarChunkFinalizer {
    private static final ResourceLocation BUMBLEZONE = new ResourceLocation("the_bumblezone", "the_bumblezone");
    private static final ResourceLocation POLLEN = new ResourceLocation("the_bumblezone", "pile_of_pollen");
    private static final ResourceLocation FIRETHORN = new ResourceLocation("goety", "firethorn");
    private static final long NURSERY_SELECTION_SALT = 0x43554C5449564152L; // "CULTIVAR"
    static final String FINALIZED_KEY = "seed_nurseries_finalized";
    private static final Map<ChunkAccess, Boolean> FINALIZED = Collections.synchronizedMap(new WeakHashMap<>());
    private CultivarChunkFinalizer() {}

    private static ChunkAccess owner(ChunkAccess chunk) {
        return chunk instanceof ImposterProtoChunk wrapper ? wrapper.getWrapped() : chunk;
    }

    @SubscribeEvent
    public static void onChunkDataLoad(ChunkDataEvent.Load event) {
        if (event.getData().contains(FINALIZED_KEY, Tag.TAG_BYTE) && event.getData().getBoolean(FINALIZED_KEY))
            FINALIZED.put(owner(event.getChunk()), true);
    }

    @SubscribeEvent
    public static void onChunkSave(ChunkDataEvent.Save event) {
        if (FINALIZED.containsKey(owner(event.getChunk()))) event.getData().putBoolean(FINALIZED_KEY, true);
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        // This is worldgen finalization, never a scan or backfill of an ordinary loaded chunk.
        if (!event.isNewChunk()) return;
        if (!level.dimension().location().equals(BUMBLEZONE)) return;
        // Old dimension-wide coordinate markers are left untouched. Existing on-disk chunks
        // remain out of scope under isNewChunk; newly generated replacements have fresh ownership.
        if (FINALIZED.putIfAbsent(chunk, true) != null) return;
        placeNurseries(chunk, level.getSeed(), level.dimension().location(), level.getMinBuildHeight(), level.getMaxBuildHeight());
        chunk.setUnsaved(true);
    }

    private static void placeNurseries(LevelChunk chunk, long worldSeed, ResourceLocation dimension, int minBuildHeight, int maxBuildHeight) {
        if (!ForgeRegistries.BLOCKS.containsKey(POLLEN)) return;
        Block pollen = ForgeRegistries.BLOCKS.getValue(POLLEN);
        if (pollen == null) return;
        var sections = chunk.getSections();
        boolean[] eligible = new boolean[sections.length];
        for (int i = 0; i < sections.length; i++) eligible[i] = sections[i].maybeHas(state -> state.is(pollen));
        List<CultivarDefinition> choices = CultivarCatalog.ALL.stream().filter(c -> c.originDimensions().contains(BUMBLEZONE.toString()) && CultivarCatalog.resolves(c)).toList();
        if (choices.isEmpty()) return;
        Block firethorn = ForgeRegistries.BLOCKS.getValue(FIRETHORN);
        int placed = 0, firethornPlaced = 0, minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ();
        for (int x = minX; x <= minX + 15 && placed < 24; x++) for (int z = minZ; z <= minZ + 15 && placed < 24; z++) for (int y = maxBuildHeight - 2; y >= minBuildHeight && placed < 24; y--) {
            if (!eligible[chunk.getSectionIndex(y)]) {
                y = y & ~15; // The loop decrement advances into the next lower section, even below zero.
                continue;
            }
            BlockPos pollenPos = new BlockPos(x, y, z), hostPos = pollenPos.above();
            if (!chunk.getBlockState(pollenPos).is(pollen) || !chunk.getBlockState(hostPos).isAir()) continue;
            CultivarDefinition chosen = choices.get(siteSelectionIndex(worldSeed, dimension, hostPos, choices.size()));
            chunk.setBlockState(hostPos, BumblezoneCultivars.LIVING_POLLEN_NURSERY.get().defaultBlockState(), false);
            if (chunk.getBlockEntity(hostPos) instanceof LivingPollenNurseryBlockEntity nursery) {
                // BlockEntity#setChanged asks the level for this chunk again. During ChunkEvent.Load
                // that re-enters ServerChunkCache's incomplete future and can stall the server thread.
                nursery.initializeSeedId(chosen.seedItem());
                chunk.setUnsaved(true);
            }
            placed++;
            if (FirethornEcologyPolicy.mayPlace(firethornPlaced, firethorn != null)
                    && FirethornEcologyPolicy.shouldPlaceAtSite(worldSeed, dimension, hostPos)) {
                firethornPlaced = placeFirethorn(chunk, hostPos, firethorn) ? firethornPlaced + 1 : firethornPlaced;
            }
        }
    }

    private static boolean placeFirethorn(LevelChunk chunk, BlockPos nurseryPos, Block firethorn) {
        if (!(firethorn instanceof IPlantable plant)) return false;
        int rotation = FirethornEcologyPolicy.cardinalStart(nurseryPos);
        for (int offset = 0; offset < 4; offset++) {
            Direction direction = Direction.from2DDataValue((rotation + offset) & 3);
            BlockPos pos = nurseryPos.relative(direction);
            if ((pos.getX() >> 4) != chunk.getPos().x || (pos.getZ() >> 4) != chunk.getPos().z) continue;
            if (!chunk.getBlockState(pos).isAir()) continue;
            // BushBlock survival asks for the block below. Read it from this unpublished
            // chunk; querying the level here recursively waits for this chunk to load.
            BlockPos soilPos = pos.below();
            if (!chunk.getBlockState(soilPos).canSustainPlant(chunk, soilPos, Direction.UP, plant)) continue;
            BlockState state = firethorn.defaultBlockState();
            chunk.setBlockState(pos, state, false);
            return true;
        }
        return false;
    }

    /** Stable per-site selection: generation order and unrelated world RNG use cannot alter it. */
    static int siteSelectionIndex(long worldSeed, ResourceLocation dimension, BlockPos site, int choices) {
        if (choices <= 0) throw new IllegalArgumentException("choices must be positive");
        long value = mix64(worldSeed ^ NURSERY_SELECTION_SALT);
        value = mix64(value ^ dimension.toString().hashCode());
        value = mix64(value ^ site.asLong());
        return (int) Math.floorMod(value, (long) choices);
    }

    private static long mix64(long value) {
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }
}
