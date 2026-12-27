package com.goodcontent.seednurseries;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import org.junit.jupiter.api.Test;

class RootminSpeedRepairTest {
    @Test void savedModifierWithoutProfileMarkerIsNotReplacedOrStacked() {
        var attribute = new RangedAttribute("test.speed", 1, 0, 10);
        var fresh = new AttributeInstance(attribute, ignored -> {});
        assertTrue(RootminEcologyHandler.installSpeed(fresh, .08));
        var restored = new AttributeInstance(attribute, ignored -> {});
        // Load the copied modifier through vanilla's attribute reader without bootstrapping the registry.
        var modifiers = new ListTag(); modifiers.add(fresh.getModifiers().iterator().next().save());
        var copied = new CompoundTag(); copied.putDouble("Base", 1); copied.put("Modifiers", modifiers);
        restored.load(copied);
        var old = restored.getModifiers().iterator().next();
        assertFalse(RootminEcologyHandler.installSpeed(restored, -.08));
        assertEquals(1, restored.getModifiers().size());
        assertSame(old, restored.getModifier(old.getId()));
        assertEquals(.08, old.getAmount());
    }
}
