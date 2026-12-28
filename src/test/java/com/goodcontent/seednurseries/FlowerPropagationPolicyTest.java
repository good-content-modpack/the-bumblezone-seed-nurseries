package com.goodcontent.seednurseries;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FlowerPropagationPolicyTest {
    @Test void noOffOriginRollCanProduceASeed() {
        for (int roll = 0; roll <= 1000; roll++) {
            assertEquals(0, CultivarLootModifier.flowerSeedCount(false, roll / 1000.0F));
        }
    }

    @Test void originKeepsOneOrTwoSeedsAndTheExactBoundary() {
        assertEquals(2, CultivarLootModifier.flowerSeedCount(true, 0));
        assertEquals(2, CultivarLootModifier.flowerSeedCount(true, Math.nextDown(0.5F)));
        assertEquals(1, CultivarLootModifier.flowerSeedCount(true, 0.5F));
        assertEquals(1, CultivarLootModifier.flowerSeedCount(true, Math.nextDown(1.0F)));
    }

    @Test void alternateProduceCountsAllRecoveredFlowerUnitsButFoodDoesNotBecomeAFlower() {
        var flower = CultivarCatalog.byPlant("minecraft:dandelion");
        var food = CultivarCatalog.byPlant("minecraft:carrots");
        String alternative = "fixture:dandelion_blossom";
        String foodAlternative = "fixture:carrot";
        java.util.function.BiPredicate<CultivarDefinition, String> produces = (c, item) ->
                c.produce().contains(item) || (c.equals(flower) && alternative.equals(item))
                        || (c.equals(food) && foodAlternative.equals(item));
        assertTrue(FlowerPolicy.isFlowerId(alternative, produces));
        assertTrue(FlowerPolicy.isFlowerId("minecraft:dandelion", produces));
        assertFalse(FlowerPolicy.isFlowerId(foodAlternative, produces));
        int units = FlowerPolicy.recoveredUnits(flower, alternative, 3, produces);
        assertEquals(3, units);
        assertEquals(0, FlowerPolicy.recoveredUnits(flower, foodAlternative, 3, produces));
        int seeds = FlowerPolicy.rollHarvestSeeds(units, net.minecraft.util.RandomSource.create(42));
        assertTrue(seeds >= 3 && seeds <= 6);
    }

    @Test void decorativeCoverageDoesNotReclassifyFoodCrops() {
        for (String plant : new String[]{"minecraft:dandelion", "minecraft:sunflower", "minecraft:pink_petals",
                "projectvibrantjourneys:pink_lotus", "upgrade_aquatic:flowering_rush",
                "hexerei:flowering_lily_pad", "the_deep_void:pus_flower"}) {
            assertEquals("flower", CultivarCatalog.byPlant(plant).growthForm(), plant);
        }
        assertEquals("annual", CultivarCatalog.byPlant("minecraft:carrots").growthForm());
        assertEquals("minecraft:pink_petals", CultivarCatalog.byPlant("quark:water_pink_petals").produce().get(0));
    }
}
