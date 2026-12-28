package com.goodcontent.seednurseries.nativefixture.mixin;

import com.goodcontent.seednurseries.nativefixture.CanonicalDataFixture;
import com.goodcontent.seednurseries.nativefixture.ArsDispatchProof;
import com.goodcontent.seednurseries.nativefixture.NativeApplyScope;
import com.google.common.collect.ImmutableMap;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;
import java.util.List;
import java.util.Iterator;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.common.loot.LootModifierManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.Map;

/** Required nonshipping data proof. Original apply executes once; only its successful RETURN is observed. */
@Mixin(value = LootModifierManager.class, remap = false)
public abstract class NativeLootLoadProofMixin {
    @Shadow(remap = false)
    protected abstract void apply(Map<ResourceLocation, JsonElement> json, ResourceManager resources, ProfilerFiller profiler);

    // Forge's generic reload listener calls the synthetic erased bridge. Wrap its one
    // invocation of the typed overload to close both witness scopes even when it throws.
    @Redirect(method = "apply(Ljava/lang/Object;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraftforge/common/loot/LootModifierManager;apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V", remap = false),
        require = 1, expect = 1, remap = false)
    private void bcObserveNativeApply(LootModifierManager manager, Map<ResourceLocation, JsonElement> json,
            ResourceManager resources, ProfilerFiller profiler) {
        if (manager != (Object) this) throw new IllegalStateException("Native loot apply receiver drift");
        NativeApplyScope.run(ArsDispatchProof::begin, () -> apply(json, resources, profiler),
                () -> CanonicalDataFixture.atNativeApplyReturn(manager, resources),
                CanonicalDataFixture::nativeApplyFailed, ArsDispatchProof::end);
    }
    @Inject(method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V",
        at = @At(value = "INVOKE", target = "Lcom/mojang/serialization/Codec;parse(Lcom/mojang/serialization/DynamicOps;Ljava/lang/Object;)Lcom/mojang/serialization/DataResult;", shift = At.Shift.BEFORE),
        locals = LocalCapture.CAPTURE_FAILHARD, require = 1, expect = 1, remap = false)
    void bcBefore(Map<ResourceLocation, JsonElement> json, ResourceManager resources, ProfilerFiller profiler, CallbackInfo callback,
            ImmutableMap.Builder<ResourceLocation, IGlobalLootModifier> builder, List<ResourceLocation> ids,
            ResourceLocation indexId, Iterator<ResourceLocation> iterator, ResourceLocation row, JsonElement definition) {
        ArsDispatchProof.before(resources, row, definition);
    }
    @Inject(method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V",
        at = @At(value = "INVOKE", target = "Lcom/mojang/serialization/Codec;parse(Lcom/mojang/serialization/DynamicOps;Ljava/lang/Object;)Lcom/mojang/serialization/DataResult;", shift = At.Shift.AFTER),
        locals = LocalCapture.CAPTURE_FAILHARD, require = 1, expect = 1, remap = false)
    void bcAfter(Map<ResourceLocation, JsonElement> json, ResourceManager resources, ProfilerFiller profiler, CallbackInfo callback,
            ImmutableMap.Builder<ResourceLocation, IGlobalLootModifier> builder, List<ResourceLocation> ids,
            ResourceLocation indexId, Iterator<ResourceLocation> iterator, ResourceLocation row, JsonElement definition) {
        ArsDispatchProof.after(row);
    }
}
