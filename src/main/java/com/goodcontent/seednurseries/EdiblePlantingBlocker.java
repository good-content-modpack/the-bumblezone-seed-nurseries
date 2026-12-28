package com.goodcontent.seednurseries;

import net.minecraft.world.item.BlockItem;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

public final class EdiblePlantingBlocker {
    private EdiblePlantingBlocker() {}
    @SubscribeEvent
    public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        var item = event.getItemStack().getItem();
        if (!(item instanceof BlockItem blockItem)) return;
        var heldId = ForgeRegistries.ITEMS.getKey(item);
        var plantId = ForgeRegistries.BLOCKS.getKey(blockItem.getBlock());
        if (heldId == null || plantId == null) return;
        // Check identity regardless of the default facing. In particular, cocoa can
        // place against a side its default BlockState doesn't survive against.
        if (deniesPlacement(CultivarCatalog.byPlant(plantId.toString()), heldId.toString())) event.setUseItem(Event.Result.DENY);
    }

    static boolean deniesPlacement(CultivarDefinition cultivar, String itemId) {
        // Only the item's place action is denied; the target can still handle use (e.g. composting).
        return cultivar != null && !cultivar.growthForm().equals("flower")
                && !CultivarCatalog.isSeed(cultivar, itemId) && CultivarCatalog.produces(cultivar, itemId);
    }
}
