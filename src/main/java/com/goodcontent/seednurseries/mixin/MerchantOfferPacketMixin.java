package com.goodcontent.seednurseries.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MerchantMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(ServerPlayer.class)
public abstract class MerchantOfferPacketMixin {
    @ModifyArgs(method = "sendMerchantOffers", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/network/protocol/game/ClientboundMerchantOffersPacket;<init>(ILnet/minecraft/world/item/trading/MerchantOffers;IIZZ)V"))
    private void seedNurseries$sendTradeView(Args args) {
        if (((ServerPlayer)(Object)this).containerMenu instanceof MerchantMenu menu && menu.containerId == args.<Integer>get(0))
            args.set(1, menu.getOffers());
    }
}
