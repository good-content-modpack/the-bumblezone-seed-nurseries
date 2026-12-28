package com.goodcontent.seednurseries;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.*;

/** Persistent provenance belongs to the planted operation, independently of nearby players. */
public final class CultivarPlantings extends SavedData {
 static final String ORIGIN="BumblezoneCultivarOrigin";
 record Planting(UUID owner,String cultivar,UUID operation){}
 private final Map<Long,Planting> plantings=new HashMap<>();
 private static final ThreadLocal<RemovedPlant> REMOVED = new ThreadLocal<>();
 public static final class RemovedPlant {
  final BlockPos site, anchor;
  final BlockState state;
  final Planting planting;
  ServerPlayer actor;
  boolean credited;
  private RemovedPlant(BlockPos site,BlockState state,BlockPos anchor,Planting planting) {
   this.site=site.immutable();this.state=state;this.anchor=anchor.immutable();this.planting=planting;
  }
 }

 public static RemovedPlant beforePlayerRemoval(ServerLevel level,BlockPos site,BlockState state) {
  if(level.dimension()!=Level.OVERWORLD)return null;
  var cultivar=CultivarCatalog.byPlant(state.getBlock());
  if(cultivar==null || !CultivarLootModifier.isMature(level,site,state,cultivar.maturityRule()))return null;
  var anchor=CultivarLootModifier.plantingAnchor(level,site,state);
  var planting=anchor==null?null:lookup(level,anchor,cultivar);
  return planting==null?null:new RemovedPlant(site,state,anchor,planting);
 }

 public static void withRemoved(RemovedPlant removed,ServerPlayer actor,BlockPos site,BlockState state,Runnable nativeDrops) {
  RemovedPlant outer=REMOVED.get();
  if(removed!=null && removed.site.equals(site) && removed.state==state){removed.actor=actor;REMOVED.set(removed);}
  else REMOVED.remove();
  try{nativeDrops.run();}finally{if(outer==null)REMOVED.remove();else REMOVED.set(outer);}
 }

 private static RemovedPlant matchingRemoval(ServerLevel level,BlockPos site,BlockState state,net.minecraft.world.entity.Entity actor) {
  var removed=REMOVED.get();
  return removed!=null && !removed.credited && actor==removed.actor && removed.actor.serverLevel()==level
      && removed.site.equals(site) && removed.state==state?removed:null;
 }

 static BlockPos dropAnchor(ServerLevel level,BlockPos site,BlockState state,net.minecraft.world.entity.Entity actor) {
  var removed=matchingRemoval(level,site,state,actor);
  return removed==null?CultivarLootModifier.plantingAnchor(level,site,state):removed.anchor;
 }

 static Planting lookupDrop(ServerLevel level,BlockPos site,BlockState state,net.minecraft.world.entity.Entity actor,BlockPos anchor,CultivarDefinition cultivar) {
  var removed=matchingRemoval(level,site,state,actor);
  return removed==null?lookup(level,anchor,cultivar):removed.planting;
 }

 public static void committedStateChange(ServerLevel level,BlockPos pos,BlockState before,BlockState after) {
  if(level.dimension()!=Level.OVERWORLD || before.getBlock()==after.getBlock() || level.restoringBlockSnapshots)return;
  var data=get(level);
  var planting=data.plantings.get(pos.asLong());
  if(planting==null)return;
  var prior=CultivarCatalog.byPlant(before.getBlock());
  var next=CultivarCatalog.byPlant(after.getBlock());
  // Preserve native transitions within a live crop, not a legacy stale row at an empty cell.
  boolean continuous=prior!=null&&next!=null&&planting.cultivar().equals(prior.id())&&planting.cultivar().equals(next.id());
  if(!continuous&&data.plantings.remove(pos.asLong(),planting))data.setDirty();
 }
 public static CultivarPlantings get(ServerLevel level){return level.getDataStorage().computeIfAbsent(CultivarPlantings::load,CultivarPlantings::new,"bumblezone_cultivar_plantings");}
 public static CultivarPlantings load(CompoundTag root){var data=new CultivarPlantings();for(var value:root.getList("plants",Tag.TAG_COMPOUND)){var row=(CompoundTag)value;if(row.hasUUID("owner")&&row.hasUUID("operation"))data.plantings.put(row.getLong("pos"),new Planting(row.getUUID("owner"),row.getString("cultivar"),row.getUUID("operation")));}return data;}
 @Override public CompoundTag save(CompoundTag root){var rows=new ListTag();plantings.forEach((pos,plant)->{var row=new CompoundTag();row.putLong("pos",pos);row.putUUID("owner",plant.owner());row.putString("cultivar",plant.cultivar());row.putUUID("operation",plant.operation());rows.add(row);});root.put("plants",rows);return root;}
 public static void source(ItemStack seed,String dimension){if(dimension.equals("the_bumblezone:the_bumblezone"))seed.getOrCreateTag().putString(ORIGIN,dimension);}
 public static void planted(ServerPlayer player,BlockPos pos,BlockState state,ItemStack seed){
  // Multipart placement snapshots must not replace/credit provenance once per segment.
  if(state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
    && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF)==DoubleBlockHalf.UPPER
    || com.goodcontent.seednurseries.api.CultivarAcquisition.aliasHarvestPosition(state,pos).filter(part->!part.primary()).isPresent())return;
  var existing=get(player.serverLevel());if(existing.plantings.remove(pos.asLong())!=null)existing.setDirty();
  if(player.isCreative()||player.isSpectator()||player.level().dimension()!=Level.OVERWORLD)return;
  var cultivar=CultivarCatalog.byPlant(state.getBlock());
  if(cultivar==null||seed.getTag()==null||!seed.getTag().getString(ORIGIN).equals("the_bumblezone:the_bumblezone")
    ||!CultivarCatalog.isSeed(cultivar,ForgeRegistries.ITEMS.getKey(seed.getItem()).toString()))return;
  var data=get(player.serverLevel());var planting=new Planting(player.getUUID(),cultivar.id(),UUID.randomUUID());data.plantings.put(pos.asLong(),planting);data.setDirty();
  var log=com.goodcontent.seednurseries.diagnostics.RuntimeDiagnostics.LOG;
  if(log.enabled("planting"))com.goodcontent.seednurseries.diagnostics.FeatureObservation.planting(log,
   ()->com.goodcontent.seednurseries.diagnostics.RuntimeDiagnostics.context(player.level()),planting.operation(),planting.cultivar());
 }
 static Planting lookup(ServerLevel level,BlockPos pos,BlockState state){
  return lookup(level,pos,CultivarCatalog.byPlant(state.getBlock()));
 }
 static Planting lookup(ServerLevel level,BlockPos pos,CultivarDefinition cultivar){
  if(cultivar==null)return null;
  var planting=get(level).plantings.get(pos.asLong());
  // Loot contexts may describe hypothetical states. Only committed paths own mutation.
  return planting!=null && cultivar.id().equals(planting.cultivar()) ? planting : null;
 }
 static void harvested(ServerLevel level,BlockPos pos,Planting expected){
  var data=get(level);boolean removed=data.plantings.remove(pos.asLong(),expected);
  if(removed)data.setDirty();
  var receipt=REMOVED.get();
  if(receipt!=null && receipt.actor.serverLevel()==level && receipt.anchor.equals(pos) && receipt.planting==expected && !receipt.credited){
   receipt.credited=true;removed=true;
  }
  if(removed)net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new com.goodcontent.seednurseries.api.event.CultivarHarvestEvent(level,expected.owner(),pos,expected.cultivar(),expected.operation()));
  var log=com.goodcontent.seednurseries.diagnostics.RuntimeDiagnostics.LOG;
  if(log.enabled("harvest"))com.goodcontent.seednurseries.diagnostics.FeatureObservation.harvest(log,
   ()->com.goodcontent.seednurseries.diagnostics.RuntimeDiagnostics.context(level),removed,expected.operation(),expected.cultivar());
 }
}
