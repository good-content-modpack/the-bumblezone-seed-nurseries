package com.goodcontent.seednurseries;

import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraftforge.registries.ForgeRegistries;

/** Server trading view only. Never edit the merchant's persisted list or clone offer uses. */
public final class SeedTradeBlocker {
    private SeedTradeBlocker() {}

    public static MerchantOffers tradingOffers(Merchant merchant) {
        MerchantOffers original = merchant.getOffers();
        if (!(merchant instanceof AbstractVillager villager) || villager.level().isClientSide()) return original;
        String dimension = villager.level().dimension().location().toString();
        MerchantOffers filtered = null;
        for (int i = 0; i < original.size(); i++) {
            var offer = original.get(i);
            var resultId = ForgeRegistries.ITEMS.getKey(offer.getResult().getItem());
            var cultivar = resultId == null ? null : CultivarCatalog.bySeed(resultId.toString());
            if (cultivar != null && !cultivar.originDimensions().contains(dimension)) {
                if (filtered == null) {
                    filtered = new MerchantOffers();
                    filtered.addAll(original.subList(0, i));
                }
            } else if (filtered != null) filtered.add(offer);
        }
        return filtered == null ? original : filtered;
    }
}
