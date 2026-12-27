package com.goodcontent.seednurseries.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MerchantMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import net.minecraft.world.item.trading.MerchantOffers;

@Mixin(ServerPlayer.class)
public abstract class MerchantOfferPacketMixin {
    @ModifyArg(method = "sendMerchantOffers", index = 1, at = @At(value = "INVOKE", target =
            "Lnet/minecraft/network/protocol/game/ClientboundMerchantOffersPacket;<init>(ILnet/minecraft/world/item/trading/MerchantOffers;IIZZ)V"))
    private MerchantOffers seedNurseries$sendTradeView(int containerId, MerchantOffers offers, int level, int xp,
                                                        boolean showProgress, boolean canRestock) {
        if (((ServerPlayer)(Object)this).containerMenu instanceof MerchantMenu menu && menu.containerId == containerId)
            return menu.getOffers();
        return offers;
    }
}
