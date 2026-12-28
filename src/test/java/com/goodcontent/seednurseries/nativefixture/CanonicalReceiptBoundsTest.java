package com.goodcontent.seednurseries.nativefixture;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CanonicalReceiptBoundsTest {
    @Test void boundedProviderReaderStopsAfterOneBytePastTheCeiling() throws Exception {
        int limit = 64 * 1024;
        assertEquals(limit, CanonicalCompatProviderProof.readReceipt(new ByteArrayInputStream(new byte[limit])).length);
        var oversize = new ByteArrayInputStream(new byte[2 * limit]);
        assertThrows(IllegalStateException.class, () -> CanonicalCompatProviderProof.readReceipt(oversize));
        assertEquals(limit - 1, oversize.available());
    }

    @Test void thrownNativeApplyCannotLeaveAFrameForTheNextDecode() {
        var scope = new ThreadLocal<Boolean>();
        var applied = new java.util.concurrent.atomic.AtomicInteger();
        var returned = new java.util.concurrent.atomic.AtomicInteger();
        var failed = new java.util.concurrent.atomic.AtomicInteger();
        Runnable begin = () -> { assertNull(scope.get()); scope.set(true); };
        var malformed = new IllegalArgumentException("fixture parse failed");
        assertSame(malformed, assertThrows(IllegalArgumentException.class, () -> NativeApplyScope.run(begin,
                () -> { applied.incrementAndGet(); throw malformed; }, returned::incrementAndGet,
                failure -> { assertSame(malformed, failure); failed.incrementAndGet(); }, scope::remove)));
        assertNull(scope.get());
        NativeApplyScope.run(begin, applied::incrementAndGet, returned::incrementAndGet,
                failure -> fail("successful apply marked failed"), scope::remove);
        assertNull(scope.get());
        assertEquals(2, applied.get());
        assertEquals(1, returned.get());
        assertEquals(1, failed.get());
    }

    @Test void multiStageProofFitsTheSameFinalBudgetWhenCompact() {
        var proof = new JsonObject();
        var stages = new JsonArray();
        for (int i = 0; i < 80000; i++) {
            var stage = new JsonObject(); stage.addProperty("digest", "synthetic"); stages.add(stage);
        }
        proof.add("stages", stages);
        var encoded = CanonicalDataFixture.encodeProof(proof);
        assertEquals(proof, JsonParser.parseString(new String(encoded, StandardCharsets.UTF_8)));
        proof.addProperty("overflow", "x".repeat(2 * 1024 * 1024));
        assertThrows(IllegalStateException.class, () -> CanonicalDataFixture.encodeProof(proof));
    }
}
