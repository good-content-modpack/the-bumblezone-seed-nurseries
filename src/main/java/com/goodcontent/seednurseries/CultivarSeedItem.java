package com.goodcontent.seednurseries;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.List;

public final class CultivarSeedItem extends Item {
    private final ResourceLocation plant;
    private final boolean flower;
    private static final class SurfaceContext extends UseOnContext {
        SurfaceContext(Player player, InteractionHand hand, BlockHitResult hit) { super(player, hand, hit); }
    }
    public CultivarSeedItem(String plant) { this(plant, false); }
    public CultivarSeedItem(String plant, boolean flower) {
        super(new Properties()); this.plant = new ResourceLocation(plant); this.flower = flower;
    }

    @Override public Component getName(net.minecraft.world.item.ItemStack stack) {
        if (!flower) return super.getName(stack);
        Block block = ForgeRegistries.BLOCKS.getValue(plant);
        return Component.translatable("item.seed_nurseries.flower_seeds",
            block == null ? Component.literal(plant.toString()) : block.getName());
    }

    @Override public void appendHoverText(net.minecraft.world.item.ItemStack stack, Level level,
                                          List<Component> tooltip, TooltipFlag flag) {
        String key = FirethornCuePolicy.tooltipKey(plant.toString());
        if (key != null) tooltip.add(Component.translatable(key));
        super.appendHoverText(stack, level, tooltip, flag);
    }

    @Override public net.minecraft.world.InteractionResultHolder<net.minecraft.world.item.ItemStack> use(
            Level level, net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
        if (!usesWaterSurface()) {
            return super.use(level, player, hand);
        }
        var hit = getPlayerPOVHitResult(level, player, net.minecraft.world.level.ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK
                || !level.mayInteract(player, hit.getBlockPos())
                || !player.mayUseItemAt(hit.getBlockPos().above(), hit.getDirection(), player.getItemInHand(hand))) {
            return net.minecraft.world.InteractionResultHolder.pass(player.getItemInHand(hand));
        }
        // Like the native water item, raycast from use rather than placing on a submerged block hit.
        // Go through ItemStack.useOn so Forge owns cancellation/rollback and the original hand.
        var result = player.getItemInHand(hand).useOn(new SurfaceContext(player, hand, hit.withPosition(hit.getBlockPos().above())));
        return new net.minecraft.world.InteractionResultHolder<>(result, player.getItemInHand(hand));
    }

    private boolean usesWaterSurface() {
        var cultivar = CultivarCatalog.byPlant(plant.toString());
        return flower && cultivar != null && cultivar.placementAdapter().startsWith("water-");
    }

    private InteractionResult plantFlower(UseOnContext context, Block block) {
        var nativeItem = block.asItem();
        var cultivar = CultivarCatalog.byPlant(plant.toString());
        // Quark's water petals have no BlockItem of their own; their native recovered unit
        // is the ordinary pink petal. Use that unit for the surrogate, not an AIR stack.
        if (nativeItem == net.minecraft.world.item.Items.AIR && cultivar != null && !cultivar.produce().isEmpty()) {
            nativeItem = ForgeRegistries.ITEMS.getValue(new ResourceLocation(cultivar.produce().get(0)));
        }
        if (nativeItem == null || nativeItem == net.minecraft.world.item.Items.AIR) return InteractionResult.FAIL;
        // A surrogate native flower stack supplies native replacement/quantity checks. It is the
        // surrogate, never a full cluster or the player's flower stock, that native placement consumes.
        var placement = new net.minecraft.world.item.context.BlockPlaceContext(context.getLevel(), context.getPlayer(),
            context.getHand(), new net.minecraft.world.item.ItemStack(nativeItem),
            new net.minecraft.world.phys.BlockHitResult(context.getClickLocation(), context.getClickedFace(),
                context.getClickedPos(), context.isInside()));
        boolean flowerbed = cultivar != null && cultivar.placementAdapter().equals("water-flowerbed");
        var result = !flowerbed && nativeItem instanceof net.minecraft.world.item.BlockItem item && item.getBlock() == block
                ? item.place(placement) : placeSurrogate(placement, block, flowerbed);
        if (result.consumesAction() && !context.getLevel().isClientSide()) {
            if (context.getPlayer() == null || !context.getPlayer().getAbilities().instabuild) context.getItemInHand().shrink(1);
        }
        return result;
    }

    // Unregistered BlockItems cannot be constructed after Forge freezes the item registry.
    // Stay inside the original seed's ItemStack.useOn transaction for Forge veto and rollback.
    private static InteractionResult placeSurrogate(net.minecraft.world.item.context.BlockPlaceContext placement,
                                                     Block block, boolean flowerbed) {
        var level = placement.getLevel();
        var pos = placement.getClickedPos();
        var player = placement.getPlayer();
        if (!block.isEnabled(level.enabledFeatures()) || !placement.canPlace()) return InteractionResult.FAIL;
        var state = block.getStateForPlacement(placement);
        if (state == null) return InteractionResult.FAIL;
        if (flowerbed) {
            for (var property : state.getProperties()) {
                if (property instanceof net.minecraft.world.level.block.state.properties.IntegerProperty amount
                        && amount.getName().equals("water_flower_amount")) state = state.setValue(amount, 1);
            }
        }
        var collision = player == null ? net.minecraft.world.phys.shapes.CollisionContext.empty()
                : net.minecraft.world.phys.shapes.CollisionContext.of(player);
        if (!state.canSurvive(level, pos) || !level.isUnobstructed(state, pos, collision)
                || !level.setBlock(pos, state, Block.UPDATE_ALL_IMMEDIATE)) return InteractionResult.FAIL;
        var placed = level.getBlockState(pos);
        if (placed.is(block)) {
            block.setPlacedBy(level, pos, placed, player, placement.getItemInHand());
            if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer)
                net.minecraft.advancements.CriteriaTriggers.PLACED_BLOCK.trigger(serverPlayer, pos, placement.getItemInHand());
        }
        var sound = placed.getSoundType(level, pos, player);
        level.playSound(player, pos, sound.getPlaceSound(), net.minecraft.sounds.SoundSource.BLOCKS,
                (sound.getVolume() + 1F) / 2F, sound.getPitch() * 0.8F);
        level.gameEvent(net.minecraft.world.level.gameevent.GameEvent.BLOCK_PLACE, pos,
                net.minecraft.world.level.gameevent.GameEvent.Context.of(player, placed));
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        if (!(context instanceof SurfaceContext) && usesWaterSurface()) return InteractionResult.PASS;
        Block block = ForgeRegistries.BLOCKS.getValue(plant);
        if (block == null) return InteractionResult.FAIL;
        if (flower) return plantFlower(context, block);
        var pos = context.getClickedPos().relative(context.getClickedFace());
        if (plant.equals(new ResourceLocation("minecraft", "kelp"))) {
            var fluid = context.getLevel().getFluidState(pos);
            if (!CultivarColumns.kelpWater(fluid.is(net.minecraft.tags.FluidTags.WATER), fluid.isSource())) return InteractionResult.FAIL;
        }
        BlockState state = block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                BlockState candidate = state.setValue(BlockStateProperties.HORIZONTAL_FACING, direction);
                if (candidate.canSurvive(context.getLevel(), pos)) {
                    state = candidate;
                    break;
                }
            }
        }
        boolean tall = state.hasProperty(DoublePlantBlock.HALF);
        if (!context.getLevel().getBlockState(pos).canBeReplaced()
                || (tall && !context.getLevel().getBlockState(pos.above()).canBeReplaced())
                || !state.canSurvive(context.getLevel(), pos)) return InteractionResult.FAIL;
        if (!context.getLevel().isClientSide()) {
            if (tall) DoublePlantBlock.placeAt(context.getLevel(), state, pos, 3);
            else if(!context.getLevel().setBlock(pos, state, 3))return InteractionResult.FAIL;
            if (context.getPlayer() == null || !context.getPlayer().getAbilities().instabuild) context.getItemInHand().shrink(1);
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
    }
}
