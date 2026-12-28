package com.goodcontent.seednurseries;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

/** Detached native chunks model the unpublished ChunkEvent.Load boundary without world backfill. */
@GameTestHolder("seed_nurseries_nursery")
@PrefixGameTestTemplate(false)
public final class NurseryFinalizationGameTests {
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void onlyNewBumblezoneChunksFinalizeOnceWithBoundedPlantingRewards(GameTestHelper helper) {
        var dimension = new ResourceLocation("the_bumblezone", "the_bumblezone");
        var level = helper.getLevel().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, dimension));
        helper.assertTrue(level != null, "Pinned native Bumblezone dimension must be loaded");
        var chunk = new LevelChunk(level, new ChunkPos(100_000, 100_000));
        var pollen = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("the_bumblezone", "pile_of_pollen"));
        helper.assertTrue(pollen != null && pollen != Blocks.AIR, "Pinned pollen block must resolve");
        int y = level.getMinBuildHeight() + 20;
        var sites = new java.util.ArrayList<BlockPos>();
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            var pos = new BlockPos(chunk.getPos().getMinBlockX() + x, y, chunk.getPos().getMinBlockZ() + z);
            // Seed an unpublished section as worldgen does, without pollen placement callbacks into the level.
            chunk.getSection(chunk.getSectionIndex(y)).setBlockState(x, y & 15, z, pollen.defaultBlockState());
            sites.add(pos.above());
        }
        CultivarChunkFinalizer.onChunkLoad(new ChunkEvent.Load(chunk, false));
        helper.assertTrue(sites.stream().allMatch(pos -> chunk.getBlockState(pos).isAir()),
                "Previously generated chunks must never be backfilled");
        CultivarChunkFinalizer.onChunkLoad(new ChunkEvent.Load(chunk, true));
        var nurseries = sites.stream().filter(pos -> chunk.getBlockState(pos).is(BumblezoneCultivars.LIVING_POLLEN_NURSERY.get())).toList();
        helper.assertTrue(nurseries.size() == 24, "Abundant native sites must stop at the 24-nursery bound");
        for (var pos : nurseries) {
            var blockEntity = (LivingPollenNurseryBlockEntity) chunk.getBlockEntity(pos);
            helper.assertTrue(blockEntity != null, "Each placement must initialize its native block entity");
            var drops = Block.getDrops(chunk.getBlockState(pos), level, pos, blockEntity);
            helper.assertTrue(drops.size() == 1 && drops.get(0).getCount() == 4,
                    "Each nursery must return exactly four planting items");
            helper.assertTrue(ForgeRegistries.ITEMS.getKey(drops.get(0).getItem()).toString().equals(blockEntity.seedId()),
                    "Reward must match the initialized cultivar, not the fallback seed");
            helper.assertTrue(drops.get(0).getTag() != null
                            && dimension.toString().equals(drops.get(0).getTag().getString(CultivarPlantings.ORIGIN)),
                    "Planting rewards must carry Bumblezone origin");
        }
        var first = nurseries.get(0);
        var blockEntity = (LivingPollenNurseryBlockEntity) chunk.getBlockEntity(first);
        var original = blockEntity.saveWithoutMetadata();
        for (net.minecraft.nbt.Tag bad : java.util.List.of(net.minecraft.nbt.IntTag.valueOf(1),
                net.minecraft.nbt.StringTag.valueOf("bad seed"), net.minecraft.nbt.StringTag.valueOf("missing_provider:rare_seed"))) {
            var altered = original.copy(); altered.put("Seed", bad);
            blockEntity.load(altered);
            var preview = new LivingPollenNurseryBlockEntity(first, chunk.getBlockState(first));
            preview.handleUpdateTag(blockEntity.getUpdateTag());
            helper.assertTrue(preview.seedStack(1).isEmpty() && Block.getDrops(chunk.getBlockState(first), level, first, blockEntity).isEmpty()
                    && preview.saveWithoutMetadata().get("Seed").equals(bad), "Unreadable or missing seed skips render/drop but retains raw data");
        }
        blockEntity.load(original);
        helper.assertTrue(blockEntity.seedStack(4).getCount() == 4, "Reloading a valid saved seed restores normal rewards");
        var saved = new net.minecraft.nbt.CompoundTag();
        CultivarChunkFinalizer.onChunkSave(new net.minecraftforge.event.level.ChunkDataEvent.Save(chunk, level, saved));
        helper.assertTrue(saved.getBoolean(CultivarChunkFinalizer.FINALIZED_KEY), "Finalization must persist on the actual chunk");
        var reloaded = replacementWithPollen(level, chunk, pollen, y);
        CultivarChunkFinalizer.onChunkDataLoad(new net.minecraftforge.event.level.ChunkDataEvent.Load(
                new net.minecraft.world.level.chunk.ImposterProtoChunk(reloaded, false), saved,
                net.minecraft.world.level.chunk.ChunkStatus.ChunkType.LEVELCHUNK));
        CultivarChunkFinalizer.onChunkLoad(new ChunkEvent.Load(reloaded, true));
        helper.assertTrue(sites.stream().allMatch(pos -> reloaded.getBlockState(pos).isAir()),
                "A restored marker on the exact chunk must block duplicate finalization");
        var regenerated = replacementWithPollen(level, chunk, pollen, y);
        CultivarChunkFinalizer.onChunkLoad(new ChunkEvent.Load(regenerated, true));
        helper.assertTrue(sites.stream().filter(pos -> regenerated.getBlockState(pos).is(BumblezoneCultivars.LIVING_POLLEN_NURSERY.get()))
                .toList().equals(nurseries), "A replacement without the marker must generate the same first 24 nurseries");
        CultivarChunkFinalizer.onChunkLoad(new ChunkEvent.Load(chunk, true));
        helper.assertTrue(sites.stream().filter(pos -> chunk.getBlockState(pos).is(BumblezoneCultivars.LIVING_POLLEN_NURSERY.get())).toList().equals(nurseries),
                "Even a repeated new-chunk event must not add nurseries to the remaining 232 eligible sites");
        var overworldChunk = new LevelChunk(helper.getLevel(), new ChunkPos(100_001, 100_001));
        CultivarChunkFinalizer.onChunkLoad(new ChunkEvent.Load(overworldChunk, true));
        var overworldSave = new net.minecraft.nbt.CompoundTag();
        CultivarChunkFinalizer.onChunkSave(new net.minecraftforge.event.level.ChunkDataEvent.Save(overworldChunk, helper.getLevel(), overworldSave));
        helper.assertTrue(!overworldSave.contains(CultivarChunkFinalizer.FINALIZED_KEY), "Other dimensions must not be finalized");
        helper.succeed();
    }

    private static LevelChunk replacementWithPollen(net.minecraft.server.level.ServerLevel level, LevelChunk original, Block pollen, int y) {
        var replacement = new LevelChunk(level, original.getPos());
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++)
            replacement.getSection(replacement.getSectionIndex(y)).setBlockState(x, y & 15, z, pollen.defaultBlockState());
        return replacement;
    }
}
