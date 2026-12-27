package com.goodcontent.seednurseries;

import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

/** Keep the original choice on disk, but never try to render or award an unreadable seed. */
final class NurserySeedData {
    private final Tag raw;
    private final ResourceLocation id;

    private NurserySeedData(Tag raw, ResourceLocation id) {
        this.raw = raw;
        this.id = id;
    }

    static NurserySeedData read(Tag saved) {
        Tag raw = saved == null ? StringTag.valueOf("minecraft:wheat_seeds") : saved.copy();
        ResourceLocation parsed = raw instanceof StringTag text && !text.getAsString().isBlank()
                ? ResourceLocation.tryParse(text.getAsString()) : null;
        return new NurserySeedData(raw, parsed != null && !parsed.getPath().isEmpty() ? parsed : null);
    }

    Tag save() { return raw.copy(); }
    ResourceLocation id() { return id; }

    ItemStack stack(int count) {
        if (id == null || !ForgeRegistries.ITEMS.containsKey(id)) return ItemStack.EMPTY;
        var item = ForgeRegistries.ITEMS.getValue(id);
        return item == null || item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, count);
    }
}
