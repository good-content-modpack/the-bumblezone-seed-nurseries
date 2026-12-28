package com.goodcontent.seednurseries;

import com.goodcontent.seednurseries.internal.RootminEcologyAccess;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

/** Applies one reproducible ecology profile to each newly spawned Bumblezone Rootmin. */
public final class RootminEcologyHandler {
    private static final ResourceLocation BUMBLEZONE = new ResourceLocation("the_bumblezone", "the_bumblezone");
    private static final ResourceLocation ROOTMIN = new ResourceLocation("the_bumblezone", "rootmin");
    private static final String PROFILE_KEY = "seed_nurseries_rootmin_profile";
    private static final UUID SPEED_MODIFIER_ID = UUID.fromString("8f882638-4123-4cc4-a5f3-338ef871c81b");

    private static final Map<Entity, ResourceKey<Level>> FRESH = Collections.synchronizedMap(new WeakHashMap<>());
    private RootminEcologyHandler() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFinalizeSpawn(MobSpawnEvent.FinalizeSpawn event) {
        var level = event.getLevel().getLevel();
        if (BUMBLEZONE.equals(level.dimension().location())
                && ROOTMIN.equals(ForgeRegistries.ENTITY_TYPES.getKey(event.getEntity().getType())))
            FRESH.put(event.getEntity(), level.dimension());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        var spawnLevel = FRESH.remove(event.getEntity());
        if (!(event.getLevel() instanceof ServerLevel level) || spawnLevel != level.dimension() || event.loadedFromDisk() || event.isCanceled()) return;
        if (!BUMBLEZONE.equals(level.dimension().location())) return;

        Entity entity = event.getEntity();
        if (!ROOTMIN.equals(ForgeRegistries.ENTITY_TYPES.getKey(entity.getType()))) return;
        if (!(entity instanceof LivingEntity rootmin)) return;
        var persistent = entity.getPersistentData();
        if (persistent.contains(PROFILE_KEY)) return;

        BlockPos spawnPos = BlockPos.containing(entity.getX(), entity.getY(), entity.getZ());
        int variant = RootminEcologyPolicy.variant(level.getSeed(), level.dimension().location(), spawnPos);
        AttributeInstance speed = rootmin.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null || !installSpeed(speed, RootminEcologyPolicy.movementSpeedModifier(variant))) return;
        Block flower = ForgeRegistries.BLOCKS.getValue(RootminEcologyPolicy.flower(variant));
        if (flower != null) ((RootminEcologyAccess) rootmin).bc$setFlowerBlock(flower.defaultBlockState());
        persistent.putInt(PROFILE_KEY, variant);
    }

    static boolean installSpeed(AttributeInstance speed, double amount) {
        // Copied or partial entity data can contain the modifier without its ForgeData marker.
        // Preserve that entity's existing speed and flower instead of reassigning the profile.
        if (speed.getModifier(SPEED_MODIFIER_ID) != null) return false;
        speed.addPermanentModifier(new AttributeModifier(SPEED_MODIFIER_ID,
                "Bumblezone Rootmin ecology profile", amount, AttributeModifier.Operation.MULTIPLY_BASE));
        return true;
    }
}
