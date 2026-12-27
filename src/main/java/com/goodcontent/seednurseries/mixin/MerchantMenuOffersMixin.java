package com.goodcontent.seednurseries.mixin;

import com.goodcontent.seednurseries.SeedTradeBlocker;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(MerchantMenu.class)
public abstract class MerchantMenuOffersMixin {
    @Redirect(method = "getOffers", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/item/trading/Merchant;getOffers()Lnet/minecraft/world/item/trading/MerchantOffers;"))
    private MerchantOffers seedNurseries$tradeView(Merchant trader) {
        return SeedTradeBlocker.tradingOffers(trader);
    }
}
