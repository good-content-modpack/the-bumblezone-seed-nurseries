package com.goodcontent.seednurseries;

import net.minecraft.core.BlockPos;
import java.util.function.Predicate;

/** Column harvest policy independent of registration and world ownership. */
final class CultivarColumns {
    private CultivarColumns() {}

    static boolean kelpWater(boolean water, boolean source) { return water && source; }

    static boolean isTop(String broken, String above) {
        return switch (broken) {
            case "minecraft:kelp" -> true;
            case "minecraft:sugar_cane", "minecraft:cactus", "minecraft:bamboo" -> above != null && !broken.equals(above);
            default -> false;
        };
    }

    static BlockPos root(BlockPos part, int minY, Predicate<BlockPos> isBody) {
        BlockPos base = part.immutable();
        while (base.getY() > minY && isBody.test(base.below())) base = base.below();
        return base;
    }
}
