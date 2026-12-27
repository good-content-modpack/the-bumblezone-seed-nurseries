package com.goodcontent.seednurseries;
import com.goodcontent.seednurseries.api.event.CultivarHarvestEvent;
import net.minecraft.gametest.framework.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.level.BlockEvent;
import java.util.UUID;
@GameTestHolder(BumblezoneCultivars.MOD_ID) @PrefixGameTestTemplate(false)
public final class CultivarHarvestGameTests {
 public static final class Probe {final UUID owner;int count;Probe(UUID owner){this.owner=owner;}@SubscribeEvent public void harvest(CultivarHarvestEvent event){if(event.owner.equals(owner))count++;}}
 @GameTest(template="empty",timeoutTicks=20) public static void flowersPlantTallAndPropagateWithoutInstantLoops(GameTestHelper helper){
  var level=helper.getLevel();var player=FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(UUID.randomUUID(),"flower-seeds"));
  var pos=helper.absolutePos(new BlockPos(2,1,2));level.setBlock(pos.below(),Blocks.DIRT.defaultBlockState(),3);
  var seed=new ItemStack(BumblezoneCultivars.DEDICATED_SEEDS.get("minecraft_sunflower_seeds").get(),2);
  CultivarPlantings.source(seed,"the_bumblezone:the_bumblezone");player.setItemInHand(InteractionHand.MAIN_HAND,seed);
  var hit=new BlockHitResult(Vec3.atCenterOf(pos.below()),Direction.UP,pos.below(),false);
  helper.assertTrue(seed.useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,hit)).consumesAction(),"Sunflower seed did not plant through Forge");
  helper.assertTrue(level.getBlockState(pos).is(Blocks.SUNFLOWER),"Sunflower lower half was not planted");
  helper.assertTrue(level.getBlockState(pos.above()).getValue(DoublePlantBlock.HALF)==DoubleBlockHalf.UPPER,"Sunflower upper half was not planted");
  helper.assertTrue(CultivarPlantings.lookup(level,pos,level.getBlockState(pos))!=null,"Sourced flower planting lost provenance");
  helper.assertTrue(CultivarPlantings.lookup(level,pos.above(),level.getBlockState(pos.above()))==null,"Multipart plant has no second provenance record");
  checkWaterPlacementVeto(helper, pos.offset(4,0,0));
  helper.assertTrue(CultivarLootModifier.flowerSeedCount(false,0.0F)==0&&CultivarLootModifier.flowerSeedCount(false,0.99F)==0,"Off-origin flowers must never yield seeds during relocation");
  helper.assertTrue(CultivarLootModifier.flowerSeedCount(true,0.0F)==2&&CultivarLootModifier.flowerSeedCount(true,0.9F)==1,"Bumblezone flowers must propagate generously");
  helper.succeed();
 }
 @GameTest(template="empty",timeoutTicks=20) public static void maturityUsesActualKelpAndGourdStates(GameTestHelper helper){
  helper.assertTrue(CultivarLootModifier.isMature(Blocks.KELP.defaultBlockState(),"top-segment"),"Kelp head was not eligible for its one propagation decision");
  helper.assertTrue(!CultivarLootModifier.isMature(Blocks.KELP_PLANT.defaultBlockState(),"top-segment"),"Kelp body segment made an extra propagation decision");
  helper.assertTrue(!CultivarLootModifier.isMature(Blocks.MELON_STEM.defaultBlockState(),"fruit-block"),"Young ordinary stem was mature");
  helper.assertTrue(CultivarLootModifier.isMature(Blocks.MELON_STEM.defaultBlockState().setValue(StemBlock.AGE,StemBlock.MAX_AGE),"fruit-block"),"Maximum-age ordinary stem was not mature");
  helper.assertTrue(CultivarLootModifier.isMature(Blocks.ATTACHED_MELON_STEM.defaultBlockState(),"fruit-block"),"Attached stem was not explicitly mature");
  checkTradingKeepsSavedOffers(helper);
  helper.succeed();
 }
 @GameTest(template="empty",timeoutTicks=100) public static void harvestRequiresSourcedPlantingAndRealProduce(GameTestHelper helper){
  var level=helper.getLevel();var player=FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(UUID.randomUUID(),"cultivar-harvest"));var pos=helper.absolutePos(new BlockPos(2,1,2));
  var young=Blocks.WHEAT.defaultBlockState();var mature=young.setValue(CropBlock.AGE,7);
  checkPlacementVetoAndActualHand(helper, pos.offset(4,0,0));
  level.setBlock(pos.below(),Blocks.FARMLAND.defaultBlockState(),3);level.setBlock(pos,young,3);
  var seed=new ItemStack(Items.WHEAT_SEEDS);CultivarPlantings.source(seed,"the_bumblezone:the_bumblezone");CultivarPlantings.planted(player,pos,young,seed);
  var saved=CultivarPlantings.get(level).save(new net.minecraft.nbt.CompoundTag());helper.assertTrue(CultivarPlantings.load(saved).save(new net.minecraft.nbt.CompoundTag()).equals(saved),"Plant author/provenance failed persistence roundtrip");
  var probe=new Probe(player.getUUID());MinecraftForge.EVENT_BUS.register(probe);
  boolean drops=level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS);
  try {
   level.setBlock(pos,mature,3);
   var planting=CultivarPlantings.lookup(level,pos,mature);
   Block.getDrops(Blocks.CARROTS.defaultBlockState().setValue(CropBlock.AGE,7),level,pos,null);
   helper.assertTrue(CultivarPlantings.lookup(level,pos,Blocks.CARROTS.defaultBlockState())==null
      && planting.equals(CultivarPlantings.lookup(level,pos,mature)),"Mismatched hypothetical loot does not delete real crop provenance");
   var sourcedDrops=Block.getDrops(mature,level,pos,null);
   var daughter=sourcedDrops.stream().filter(stack->stack.is(Items.WHEAT_SEEDS)).findFirst().orElse(ItemStack.EMPTY);
   helper.assertTrue(daughter.getCount()==1&&daughter.getTag()!=null&&daughter.getTag().getString(CultivarPlantings.ORIGIN).equals("the_bumblezone:the_bumblezone"),"Mature sourced crop must return exactly one lineage-marked seed");
   helper.assertTrue(probe.count==0,"Loot simulation counted as harvest");
   level.getGameRules().getRule(GameRules.RULE_DOBLOCKDROPS).set(false,level.getServer());
   Block.dropResources(mature,level,pos);helper.assertTrue(probe.count==0,"Disabled drops counted as harvest");
   level.getGameRules().getRule(GameRules.RULE_DOBLOCKDROPS).set(true,level.getServer());
   Block.dropResources(mature,level,pos);helper.assertTrue(probe.count==1,"Actual sourced crop harvest failed to emit");
   Block.dropResources(mature,level,pos);helper.assertTrue(probe.count==1,"Repeated drops reused planting provenance");
   CultivarPlantings.planted(player,pos,young,daughter);
   helper.assertTrue(CultivarPlantings.lookup(level,pos,young)!=null,"Returned seed did not preserve planting lineage");
   var secondGeneration=Block.getDrops(mature,level,pos,null).stream().filter(stack->stack.is(Items.WHEAT_SEEDS)).findFirst().orElse(ItemStack.EMPTY);
   helper.assertTrue(secondGeneration.getCount()==1&&secondGeneration.getTag()!=null&&secondGeneration.getTag().contains(CultivarPlantings.ORIGIN),"Second generation did not return one marked seed");
   CultivarPlantings.planted(player,pos,young,new ItemStack(Items.WHEAT_SEEDS));
   helper.assertTrue(Block.getDrops(mature,level,pos,null).stream().noneMatch(stack->stack.is(Items.WHEAT_SEEDS)),"Unsourced crop produced a seed");
   Block.dropResources(mature,level,pos);helper.assertTrue(probe.count==1,"Unsourced seed claimed import history");
  } finally {level.getGameRules().getRule(GameRules.RULE_DOBLOCKDROPS).set(drops,level.getServer());MinecraftForge.EVENT_BUS.unregister(probe);}
  helper.succeed();
 }

 public static final class Veto {
  private final UUID player;
  private int events;
  Veto(UUID player){this.player=player;}
  @SubscribeEvent(priority=EventPriority.LOWEST)
  public void cancel(BlockEvent.EntityPlaceEvent event){
   if(event.getEntity()!=null && player.equals(event.getEntity().getUUID())){events++;event.setCanceled(true);}
  }
 }

 private static void checkPlacementVetoAndActualHand(GameTestHelper helper,BlockPos pos){
  var level=helper.getLevel();
  var owner=FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(UUID.randomUUID(),"planted-owner"));
  var other=FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(UUID.randomUUID(),"vetoed-grower"));
  level.setBlockAndUpdate(pos.below(),Blocks.FARMLAND.defaultBlockState());
  var hit=new BlockHitResult(Vec3.atCenterOf(pos.below()),Direction.UP,pos.below(),false);
  var plain=new ItemStack(Items.WHEAT_SEEDS);
  var sourced=new ItemStack(Items.WHEAT_SEEDS); CultivarPlantings.source(sourced,"the_bumblezone:the_bumblezone");
  owner.setItemInHand(InteractionHand.MAIN_HAND,plain);
  owner.setItemInHand(InteractionHand.OFF_HAND,sourced);
  helper.assertTrue(plain.useOn(new UseOnContext(owner,InteractionHand.MAIN_HAND,hit)).consumesAction()
      && CultivarPlantings.lookup(level,pos,level.getBlockState(pos))==null,"Tagged offhand must not credit a normal main-hand placement");
  level.setBlockAndUpdate(pos,Blocks.AIR.defaultBlockState());
  var unrelated=new ItemStack(Items.MELON_SEEDS); CultivarPlantings.source(unrelated,"the_bumblezone:the_bumblezone");
  owner.setItemInHand(InteractionHand.MAIN_HAND,unrelated);
  helper.assertTrue(sourced.useOn(new UseOnContext(owner,InteractionHand.OFF_HAND,hit)).consumesAction() && sourced.isEmpty(),
      "Forge consumed the last sourced offhand seed");
  var plant=CultivarPlantings.lookup(level,pos,level.getBlockState(pos));
  helper.assertTrue(plant!=null && plant.owner().equals(owner.getUUID()),"Actual pre-use offhand seed supplies provenance");

  var petals=pos.offset(0,0,2);
  level.setBlockAndUpdate(petals.below(),Blocks.DIRT.defaultBlockState());
  var floor=new BlockHitResult(Vec3.atCenterOf(petals.below()),Direction.UP,petals.below(),false);
  var petalSeed=new ItemStack(BumblezoneCultivars.DEDICATED_SEEDS.get("minecraft_pink_petals_seeds").get());
  CultivarPlantings.source(petalSeed,"the_bumblezone:the_bumblezone");
  owner.setItemInHand(InteractionHand.MAIN_HAND,petalSeed.copy());
  helper.assertTrue(owner.getMainHandItem().useOn(new UseOnContext(owner,InteractionHand.MAIN_HAND,floor)).consumesAction(),"Native first petal seed");
  var original=level.getBlockState(petals);
  var prior=CultivarPlantings.lookup(level,petals,original);
  helper.assertTrue(prior!=null && prior.owner().equals(owner.getUUID()),"Existing petals have a paid owner and operation");
  var blockHit=new BlockHitResult(Vec3.atCenterOf(petals),Direction.UP,petals,false);
  other.setItemInHand(InteractionHand.MAIN_HAND,petalSeed.copy());
  var veto=new Veto(other.getUUID()); MinecraftForge.EVENT_BUS.register(veto);
  try {
   var result=other.getMainHandItem().useOn(new UseOnContext(other,InteractionHand.MAIN_HAND,blockHit));
   var persisted=CultivarPlantings.get(level).save(new CompoundTag());
   helper.assertTrue(result==InteractionResult.FAIL && veto.events==1 && level.getBlockState(petals)==original
       && other.getMainHandItem().getCount()==1 && prior.equals(CultivarPlantings.lookup(level,petals,original))
       && CultivarPlantings.load(persisted).save(new CompoundTag()).equals(persisted),
       "Cancelled same-block addition retains seed, state, original owner and operation through serialization");
  } finally {MinecraftForge.EVENT_BUS.unregister(veto);}
 }

 private static void checkTradingKeepsSavedOffers(GameTestHelper helper){
  var level=helper.getLevel();
  var player=FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(UUID.randomUUID(),"seed-trader"));
  var villager=java.util.Objects.requireNonNull(EntityType.WANDERING_TRADER.create(level));
  var offers=villager.getOffers(); offers.clear();
  var seedOffer=new MerchantOffer(new ItemStack(Items.EMERALD),ItemStack.EMPTY,new ItemStack(Items.WHEAT_SEEDS),2,6,1,0F);
  var other=new MerchantOffer(new ItemStack(Items.DIAMOND),new ItemStack(Items.BREAD),6,1,0F);
  offers.add(seedOffer); offers.add(other);
  villager.setTradingPlayer(player);
  var menu=new MerchantMenu(1,player.getInventory(),villager);
  helper.assertTrue(menu.getOffers().size()==1 && menu.getOffers().get(0)==other,
      "Outside origin, client-visible indices map to the original allowed offer objects");
  menu.setSelectionHint(0);
  menu.getSlot(0).set(new ItemStack(Items.EMERALD));
  helper.assertTrue(!menu.getSlot(2).hasItem(),"Server result cannot fulfill a hidden seed offer even with correct payment");
  menu.getSlot(0).set(new ItemStack(Items.DIAMOND));
  helper.assertTrue(menu.getSlot(2).getItem().is(Items.BREAD),"Server matches the first visible offer at index zero");
  var snapshot=villager.saveWithoutId(new CompoundTag());
  var dimension=ResourceKey.create(Registries.DIMENSION,new ResourceLocation("the_bumblezone:the_bumblezone"));
  var origin=java.util.Objects.requireNonNull(level.getServer().getLevel(dimension));
  var returned=java.util.Objects.requireNonNull(EntityType.WANDERING_TRADER.create(origin));
  returned.load(snapshot);
  var restored=SeedTradeBlocker.tradingOffers(returned);
  helper.assertTrue(offers.size()==2 && offers.get(0)==seedOffer && restored.size()==2
      && restored.get(0).getResult().is(Items.WHEAT_SEEDS) && restored.get(0).getUses()==2,
      "Opening the restricted view did not erase either saved offer or seed trade usage");
 }

 private static void checkWaterPlacementVeto(GameTestHelper helper,BlockPos water){
  var level=helper.getLevel();
  level.setBlockAndUpdate(water.below(),Blocks.STONE.defaultBlockState());
  level.setBlockAndUpdate(water,Blocks.WATER.defaultBlockState());
  var player=FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(UUID.randomUUID(),"water-seed"));
  player.setPos(water.getX()+.5,water.getY()+1.2,water.getZ()+.5);
  player.setXRot(90);
  var seed=new ItemStack(BumblezoneCultivars.DEDICATED_SEEDS.get("quark_water_pink_petals_seeds").get());
  CultivarPlantings.source(seed,"the_bumblezone:the_bumblezone");
  player.setItemInHand(InteractionHand.MAIN_HAND,seed);
  var bottom=new BlockHitResult(Vec3.atCenterOf(water.below()),Direction.UP,water.below(),false);
  helper.assertTrue(seed.useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,bottom))==InteractionResult.PASS,
      "A shallow submerged bottom must pass to the native-style surface raycast");
  var veto=new Veto(player.getUUID()); MinecraftForge.EVENT_BUS.register(veto);
  try {
   var result=seed.getItem().use(level,player,InteractionHand.MAIN_HAND).getResult();
   helper.assertTrue(result==InteractionResult.FAIL && veto.events==1 && level.getBlockState(water).is(Blocks.WATER)
       && level.getBlockState(water.above()).isAir() && seed.getCount()==1,"Forge veto restores the shallow pool and held water seed");
  } finally {MinecraftForge.EVENT_BUS.unregister(veto);}
  helper.assertTrue(seed.getItem().use(level,player,InteractionHand.MAIN_HAND).getResult().consumesAction(),"Same pool is usable after veto is removed");
  var planted=level.getBlockState(water.above());
  helper.assertTrue(seed.isEmpty() && CultivarPlantings.lookup(level,water.above(),planted)!=null,
      "Accepted surface placement commits the actual source once");
 }
}
