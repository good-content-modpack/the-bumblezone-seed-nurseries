package com.goodcontent.seednurseries;

import java.util.List;
import java.util.function.BiPredicate;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/** Quantity accounting uses native recovered flower items, not halves or block-state maxima. */
public final class FlowerPolicy {
    private FlowerPolicy() {}

    public static boolean isFlowerItem(ItemStack stack) {
        var id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null) return false;
        return isFlowerId(id.toString(), CultivarCatalog::produces);
    }

    static boolean isFlowerId(String itemId, BiPredicate<CultivarDefinition, String> produces) {
        return CultivarCatalog.ALL.stream().anyMatch(c -> c.growthForm().equals("flower") && produces.test(c, itemId));
    }

    public static boolean isSeed(ItemStack stack) {
        var id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        var cultivar = id == null ? null : CultivarCatalog.bySeed(id.toString());
        return cultivar != null && cultivar.growthForm().equals("flower");
    }

    static int harvestSeeds(CultivarDefinition cultivar, List<ItemStack> loot, boolean inOrigin, RandomSource random) {
        if (!inOrigin) return 0;
        int units = 0;
        for (var stack : loot) {
            var id = ForgeRegistries.ITEMS.getKey(stack.getItem());
            if (id != null) units += recoveredUnits(cultivar, id.toString(), stack.getCount(), CultivarCatalog::produces);
        }
        return rollHarvestSeeds(units, random);
    }

    static int recoveredUnits(CultivarDefinition cultivar, String itemId, int quantity,
                              BiPredicate<CultivarDefinition, String> produces) {
        return produces.test(cultivar, itemId) ? quantity : 0;
    }

    static int rollHarvestSeeds(int units, RandomSource random) {
        int seeds = 0;
        for (int unit = 0; unit < units; unit++) {
            seeds += CultivarLootModifier.flowerSeedCount(true, random.nextFloat());
        }
        return seeds;
    }
}
