package com.goodcontent.seednurseries;

import java.util.Arrays;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CultivarAdmissionPolicyTest {
    @Test void duplicateLegacyMarkersRetainAllDistinctCoordinates() {
        var tag = new CompoundTag();
        tag.putLongArray("Chunks",new long[]{0, -1, 0, 30, -1});
        var restored = CultivarFinalizationData.load(tag);
        assertFalse(restored.isDirty());
        assertArrayEquals(new long[]{-1, 0, 30},Arrays.stream(restored.save(new CompoundTag()).getLongArray("Chunks")).sorted().toArray());
    }

    @Test void aNonCultivarLookupDoesNotAccessLevelOrStorage() {
        assertNull(CultivarPlantings.lookup(null, net.minecraft.core.BlockPos.ZERO, (CultivarDefinition) null));
    }

    @Test void optionalAliasesRequireBothProvidersAndExactRiceDomain() {
        assertFalse(NativeCultivarAliases.providersPresent(true,false));
        assertFalse(NativeCultivarAliases.providersPresent(false,true));
        assertFalse(NativeCultivarAliases.providersPresent(false,false));
        assertTrue(NativeCultivarAliases.providersPresent(true,true));
        assertTrue(NativeCultivarAliases.validRiceLocations(List.of(2,0,1)));
        assertFalse(NativeCultivarAliases.validRiceLocations(List.of(0,1)));
        assertFalse(NativeCultivarAliases.validRiceLocations(List.of(1,2,3)));
        assertFalse(NativeCultivarAliases.validRiceLocations(List.of(0,1,2,3)));
    }

    @Test void kelpAdmissionRequiresSourceWater() {
        assertFalse(CultivarColumns.kelpWater(false,false));
        assertFalse(CultivarColumns.kelpWater(false,true));
        assertFalse(CultivarColumns.kelpWater(true,false));
        assertTrue(CultivarColumns.kelpWater(true,true));
    }

    @Test void aColumnHasOneMatureTopAndKelpHeadFindsItsLoadedRoot() {
        for (String block : List.of("minecraft:sugar_cane","minecraft:cactus","minecraft:bamboo")) {
            assertTrue(CultivarColumns.isTop(block,"minecraft:air"));
            assertFalse(CultivarColumns.isTop(block,block));
            assertFalse(CultivarColumns.isTop(block,null));
        }
        assertFalse(CultivarColumns.isTop("minecraft:bamboo_sapling","minecraft:air"));
        assertFalse(CultivarColumns.isTop("minecraft:kelp_plant","minecraft:air"));
        assertTrue(CultivarColumns.isTop("minecraft:kelp","minecraft:water"));
        var head = new net.minecraft.core.BlockPos(15,5,15);
        assertEquals(head.below(3),CultivarColumns.root(head,-64,p -> p.getY() >= 2));
        assertEquals(head,CultivarColumns.root(head,-64,p -> false));
    }
}
