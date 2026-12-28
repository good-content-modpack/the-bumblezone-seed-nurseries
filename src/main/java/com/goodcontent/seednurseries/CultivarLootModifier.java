package com.goodcontent.seednurseries;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;

public final class CultivarLootModifier extends LootModifier {
    public static final Codec<CultivarLootModifier> CODEC = RecordCodecBuilder.create(instance -> codecStart(instance).apply(instance, CultivarLootModifier::new));
    private static final java.util.Set<String> AGE_RULES = java.util.Set.of("max-age", "age=2", "age=3", "age=7");

    public CultivarLootModifier(LootItemCondition[] conditions) { super(conditions); }

    @Override protected @NotNull ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        BlockState state = context.getParamOrNull(LootContextParams.BLOCK_STATE);
        boolean upperHalf = state != null && state.hasProperty(DoublePlantBlock.HALF)
                && state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER;
        ResourceLocation dimension = context.getLevel().dimension().location();
        // Sniffer digging creates new flower planting resources, unlike moving an existing
        // flower or finding one in worldgen. Filter only those outputs, preserving mixed loot.
        if (!dimension.toString().equals("the_bumblezone:the_bumblezone")
                && context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof net.minecraft.world.entity.animal.sniffer.Sniffer) {
            loot.removeIf(stack -> FlowerPolicy.isFlowerItem(stack) || FlowerPolicy.isSeed(stack)
                || stack.is(net.minecraft.world.item.Items.TORCHFLOWER_SEEDS) || stack.is(net.minecraft.world.item.Items.PITCHER_POD));
        }
        ResourceLocation plantId = state == null ? null : ForgeRegistries.BLOCKS.getKey(state.getBlock());
        // Wild plants are food-only even under shears, Silk Touch or alternate loot producers.
        // Run this before cultivar/upper-half handling: wild rice uses native paired-half loot.
        if (plantId != null && WildCropForage.isWild(plantId.toString())) {
            loot.removeIf(stack -> {
                var itemId = ForgeRegistries.ITEMS.getKey(stack.getItem());
                return itemId == null || !WildCropForage.allowsDrop(plantId.toString(), itemId.toString());
            });
            return loot;
        }
        CultivarDefinition cultivar = plantId == null ? null : CultivarCatalog.byPlant(plantId.toString());
        if (cultivar == null) {
            loot.removeIf(stack -> {
                ResourceLocation itemId = ForgeRegistries.ITEMS.getKey(stack.getItem());
                CultivarDefinition seed = itemId == null ? null : CultivarCatalog.bySeed(itemId.toString());
                return seed != null && !seed.originDimensions().contains(dimension.toString());
            });
            return loot;
        }
        var seed = ForgeRegistries.ITEMS.getValue(new ResourceLocation(cultivar.seedItem()));
        // Strip canonical and alias propagules on every segment before deciding which can roll.
        loot.removeIf(stack -> {
            ResourceLocation itemId = ForgeRegistries.ITEMS.getKey(stack.getItem());
            return seed != null && stack.is(seed) || itemId != null && CultivarCatalog.isSeed(cultivar, itemId.toString());
        });
        if (seed == null || upperHalf && !cultivar.growthForm().equals("flower")) return loot;
        // Authored multipart aliases (KC rice has THREE integer locations, not HALF):
        // only the primary block may roll or reimburse; others suppress ALL propagules.
        if (com.goodcontent.seednurseries.api.CultivarAcquisition
                .aliasHarvestPosition(state, BlockPos.ZERO).filter(part -> !part.primary()).isPresent()) return loot;
        // Upper halves still undergo seed suppression, but never get a second propagation roll.
        if (cultivar.growthForm().equals("flower")) {
            loot.removeIf(stack -> FlowerPolicy.isSeed(stack));
            if (upperHalf) return loot;
        }
        BlockPos origin = context.getParamOrNull(LootContextParams.ORIGIN) == null ? null
                : BlockPos.containing(context.getParamOrNull(LootContextParams.ORIGIN));
        boolean mature = isMature(context.getLevel(),origin,state,cultivar.maturityRule());
        // A supported column has one propagating head, never one roll per segment.
        if (cultivar.maturityRule().equals("top-segment") && !mature) return loot;
        boolean inOrigin = cultivar.originDimensions().contains(dimension.toString());
        boolean persistentHarvest = cultivar.growthForm().equals("persistent-harvest");
        var actor = context.getParamOrNull(LootContextParams.THIS_ENTITY);
        BlockPos anchor = origin == null ? null : CultivarPlantings.dropAnchor(context.getLevel(),origin,state,actor);
        boolean sourcedPlanting = !inOrigin && anchor != null
                && CultivarPlantings.lookupDrop(context.getLevel(),origin,state,actor,anchor,cultivar) != null;
        int count = cultivar.growthForm().equals("flower")
                ? FlowerPolicy.harvestSeeds(cultivar, loot, inOrigin, context.getRandom())
                : !mature
                ? seedCount(false, inOrigin, persistentHarvest, sourcedPlanting, 0)
                : inOrigin
                        ? seedCount(true, true, persistentHarvest, false, context.getRandom().nextInt(3))
                        : seedCount(true, false, persistentHarvest, sourcedPlanting, 0);
        if (count > 0) {
            var stack = new ItemStack(seed, count);
            if (inOrigin || sourcedPlanting) CultivarPlantings.source(stack, "the_bumblezone:the_bumblezone");
            loot.add(stack);
        }
        return loot;
    }

    /** Explicit NEW output only: no sourced-planting refund and no extra probability draw.
     * Existing crop loot still uses the unchanged exact seedCount quota/roll below.
     */
    public static boolean allowsNewSeedProduction(CultivarDefinition cultivar, String dimension) {
        java.util.Objects.requireNonNull(cultivar); java.util.Objects.requireNonNull(dimension);
        return seedCount(true, cultivar.originDimensions().contains(dimension),
                cultivar.growthForm().equals("persistent-harvest"), false, 0) > 0;
    }

    /** Relocation is free; multiplication (including instant place/break farming) is Bumblezone-only. */
    static int flowerSeedCount(boolean inOrigin, float roll) {
        return inOrigin ? (roll < 0.5F ? 2 : 1) : 0;
    }

    static int seedCount(boolean mature, boolean inOrigin, boolean persistentHarvest, boolean sourcedPlanting, int originBonus) {
        if (!inOrigin && persistentHarvest) return 0;
        if (!mature) return inOrigin ? 1 : 0;
        if (inOrigin) return 2 + originBonus;
        return sourcedPlanting ? 1 : 0;
    }

    static boolean isMature(ServerLevel level, BlockPos pos, BlockState state, String rule) {
        if (!rule.equals("top-segment")) return isMature(state,rule);
        if (pos == null) return false;
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return false;
        ResourceLocation broken = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        ResourceLocation above = ForgeRegistries.BLOCKS.getKey(chunk.getBlockState(pos.above()).getBlock());
        return broken != null && CultivarColumns.isTop(broken.toString(),above == null ? null : above.toString());
    }

    static BlockPos plantingAnchor(ServerLevel level, BlockPos pos, BlockState state) {
        var block = state.getBlock();
        var body = block == net.minecraft.world.level.block.Blocks.KELP ? net.minecraft.world.level.block.Blocks.KELP_PLANT
                : block == net.minecraft.world.level.block.Blocks.BAMBOO || block == net.minecraft.world.level.block.Blocks.CACTUS
                    || block == net.minecraft.world.level.block.Blocks.SUGAR_CANE ? block : null;
        if (body != null) {
            var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            return chunk == null ? null : CultivarColumns.root(pos,level.getMinBuildHeight(),
                    neighbor -> chunk.getBlockState(neighbor).is(body));
        }
        return com.goodcontent.seednurseries.api.CultivarAcquisition.aliasHarvestPosition(state,pos)
                .map(com.goodcontent.seednurseries.api.CultivarAcquisition.HarvestPosition::anchor)
                .orElse(state.hasProperty(DoublePlantBlock.HALF) && state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER
                        ? pos.below() : pos);
    }

    static boolean isMature(BlockState state, String rule) {
        if (rule.equals("always-mature")) return true;
        ResourceLocation blockId = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        String blockName = blockId == null ? "" : blockId.toString();
        if (rule.equals("top-segment")) return isKelpHead(blockName);
        if (rule.equals("upper-bush")) {
            // In the pinned provider, tea ages are leaf varieties. The loot-bearing lower
            // half of a tall bush is mature even at age 0; the small bush is not.
            return matureTea(blockName, state.hasProperty(DoublePlantBlock.HALF)
                    ? state.getValue(DoublePlantBlock.HALF) : null);
        }
        if (rule.equals("fruit-block")) {
            // Attached melon and pumpkin stems have already produced fruit.  An ordinary stem
            // only earns the mature propagation range at its own maximum age.
            if (isAttachedGourdStem(blockName)) return true;
            if (isOrdinaryGourdStem(blockName)) return maximumAge(state);
            return true;
        }
        if (!AGE_RULES.contains(rule)) return false;
        return maximumAgeOrRuleFallback(state);
    }

    static boolean matureTea(String blockId, DoubleBlockHalf half) {
        return blockId.equals("farmersrespite:tea_bush") && half == DoubleBlockHalf.LOWER;
    }

    private static boolean maximumAgeOrRuleFallback(BlockState state) {
        for (var property : state.getProperties()) {
            if (property instanceof IntegerProperty integer && property.getName().equals("age")) {
                return isAtMaximumAge(state.getValue(integer), integer.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(0));
            }
            if (property instanceof BooleanProperty booleanProperty && property.getName().equals("berries")) {
                return state.getValue(booleanProperty);
            }
        }
        return true; // Existing max-age providers without standard age/berries expose a mature harvest block.
    }

    private static boolean maximumAge(BlockState state) {
        for (var property : state.getProperties()) {
            if (property instanceof IntegerProperty integer && property.getName().equals("age")) {
                return isAtMaximumAge(state.getValue(integer), integer.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(0));
            }
        }
        return false;
    }

    static boolean isKelpHead(String blockId) { return blockId.equals("minecraft:kelp"); }
    static boolean isAttachedGourdStem(String blockId) {
        return blockId.equals("minecraft:attached_melon_stem") || blockId.equals("minecraft:attached_pumpkin_stem");
    }
    static boolean isOrdinaryGourdStem(String blockId) {
        return blockId.equals("minecraft:melon_stem") || blockId.equals("minecraft:pumpkin_stem");
    }
    static boolean isAtMaximumAge(int age, int maximumAge) { return age >= maximumAge; }

    @Override public Codec<? extends IGlobalLootModifier> codec() { return CODEC; }
}
