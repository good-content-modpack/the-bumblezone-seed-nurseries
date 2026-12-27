package com.goodcontent.seednurseries;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

class NurserySeedDataTest {
    @Test void malformedTagsDoNotDecodeAsUsableOrOverwriteTheStoredChoice() {
        for (Tag raw : List.of(StringTag.valueOf("bad seed"), StringTag.valueOf(""), StringTag.valueOf(" "),
                StringTag.valueOf("provider:"), IntTag.valueOf(4))) {
            NurserySeedData data = NurserySeedData.read(raw);
            assertNull(data.id());
            assertEquals(raw, data.save());
        }
    }

    @Test void legalMissingProviderCanRecoverAndLegacyMissingTagStillDefaults() {
        var saved = StringTag.valueOf("missing_provider:rare_seed");
        var loaded = NurserySeedData.read(saved);
        assertEquals("missing_provider:rare_seed", loaded.id().toString());
        assertEquals(saved, loaded.save());
        assertEquals("minecraft:wheat_seeds", NurserySeedData.read(null).id().toString());
    }
}
