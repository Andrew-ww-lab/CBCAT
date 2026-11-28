package com.cbcatfix.audit;

import com.cbcatfix.munitions.*;
import com.cbcatfix.rocket.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.component.ItemContainerContents;
import rbasamoyai.createbigcannons.index.CBCDataComponents;

@EventBusSubscriber(modid="cbcatfix")
public final class PayloadChecks {
 private static net.minecraft.world.item.crafting.CraftingInput mechanicalInput(int width,int height,java.util.List<ItemStack> items) throws Exception {
  var constructor=com.simibubi.create.content.kinetics.crafter.MechanicalCraftingInput.class.getDeclaredConstructor(int.class,int.class,java.util.List.class);
  constructor.setAccessible(true);return constructor.newInstance(width,height,items);
 }
 private static int checks;
 private static net.minecraft.server.MinecraftServer active;
 private static int ticks;
 private static net.minecraft.core.BlockPos wool;
 private static net.minecraft.world.entity.animal.IronGolem golem;
 @SubscribeEvent public static void tick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
  if (active==null) return;
  ticks++;
  if(ticks<70) return;
  try {
   com.cbcatfix.CbcatFix.LOGGER.info("PAYLOAD_CHECKS_PASS {}",checks);
  } catch(Throwable failure) { com.cbcatfix.CbcatFix.LOGGER.error("PAYLOAD_CHECKS_FAIL",failure); }
  finally { active.halt(false);active=null; }
 }
 private static void require(boolean ok, String name) {
  if (!ok) throw new AssertionError(name);
  checks++;
 }
 private static void clusterRecipes(net.minecraft.server.level.ServerLevel level) throws Exception {
  var manager = level.getRecipeManager();
  String prefix = "cbcatfix:mechanical_crafting/cluster_";
  require(manager.byKey(ResourceLocation.parse(prefix + "heat")).isEmpty(), "legacy cluster recipe disabled");
  for (String variant : java.util.List.of("he", "hef", "flak", "smoke")) {
   var recipe = (net.minecraft.world.item.crafting.ShapedRecipe) manager.byKey(ResourceLocation.parse(prefix + variant)).orElseThrow().value();
   var inputs = new java.util.ArrayList<ItemStack>();
   var fuzes = new java.util.ArrayList<ItemStack>();
   for (var ingredient : recipe.getIngredients()) {
    var stack = ingredient.isEmpty() ? ItemStack.EMPTY : ingredient.getItems()[0].copyWithCount(1);
    if (stack.getItem() instanceof com.dsvv.cbcat.cannon.heavy_autocannon.munitions.AbstractFuzedHeavyAutocannonProjectileItem) {
     var fuze = rbasamoyai.createbigcannons.index.CBCItems.TIMED_FUZE.asStack();
     fuze.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("slot " + inputs.size()));
     fuzes.add(fuze);
     stack.set(CBCDataComponents.FUZE, ItemContainerContents.fromItems(java.util.List.of(fuze)));
    }
    inputs.add(stack);
   }
   var grid = mechanicalInput(recipe.getWidth(), recipe.getHeight(), inputs);
   require(fuzes.size() == 8 && recipe.matches(grid, level), "cluster ingredients " + variant);
   var result = recipe.assemble(grid, level.registryAccess());
   require(ClusterPayload.isAssembly(result) && result.getCount() == 1, "cluster output " + variant);
   require(ItemContainerContents.fromItems(fuzes).equals(result.get(com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_FUZES)), "individual fuze settings " + variant);
   inputs.stream().filter(stack -> stack.has(CBCDataComponents.FUZE)).findFirst().orElseThrow().remove(CBCDataComponents.FUZE);
   require(!recipe.matches(mechanicalInput(recipe.getWidth(),recipe.getHeight(),inputs), level), "reject missing fuze " + variant);
  }
 }
 @SubscribeEvent public static void started(ServerStartedEvent event) {
  var server=event.getServer();
  try {
   var level=server.overworld();
   clusterRecipes(level);
   RecipeSnapshot.write(level);
   checks+=ShellLoadingChecks.run(level);
   net.minecraft.world.item.CreativeModeTabs.tryRebuildTabContents(level.enabledFeatures(),true,level.registryAccess());
   checks++;
   require(new ItemStack(com.dsvv.cbcat.registry.ItemRegister.AP_ROCKET_ITEM.get()).isEmpty(), "old small AP is empty");
   require(new ItemStack(com.dsvv.cbcat.registry.ItemRegister.MEDIUM_AP_ROCKET_ITEM.get()).isEmpty(), "old medium AP is empty");
   require(new ItemStack(CbcatFixMunitions.BIG_AP_ROCKET_ITEM.get()).isEmpty(), "old large AP is empty");
   var legacy = com.dsvv.cbcat.registry.EntityRegister.AP_ROCKET.get().create(level);
   require(!level.addFreshEntity(legacy), "old AP projectile rejected");
   var serializedAp=new net.minecraft.nbt.CompoundTag();serializedAp.putString("id","cbc_at:medium_ap_rocket_item");serializedAp.putInt("count",1);
   require(ItemStack.parseOptional(level.registryAccess(),serializedAp).isEmpty(),"saved AP stack disappears");
   var placedPos=level.getSharedSpawnPos().atY(285);
   var placedState=CbcatFixMunitions.ROCKET_BLOCK.get().defaultBlockState();
   level.setBlock(placedPos,placedState,3);
   var legacyPlaced=(RocketBlockEntity)level.getBlockEntity(placedPos);
   var legacyPlacedTag=new net.minecraft.nbt.CompoundTag();var legacyList=new net.minecraft.nbt.ListTag();
   legacyList.add(serializedAp.copy());legacyPlacedTag.put("Rockets",legacyList);
   legacyPlaced.loadAdditional(legacyPlacedTag,level.registryAccess());legacyPlaced.tick();
   require(level.getBlockState(placedPos).isAir(),"saved placed AP rocket disappears");
   require(!new ItemStack(rbasamoyai.createbigcannons.index.CBCItems.AP_AUTOCANNON_ROUND.get()).isEmpty(), "autocannon AP retained");
   for (String path:java.util.List.of("small_smoke_rocket","medium_flak_rocket","big_cluster_rocket","big_flak_rocket")) {
    for (String suffix:java.util.List.of("","_double_fuel","_double_payload")) {
     var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse("cbcatfix:"+path+suffix));
     ItemStack stack=new ItemStack(item);
     require(!stack.isEmpty(),path+suffix+" registered");
     var projectile=RocketProjectileFactory.create(stack,level);
     require(projectile!=null,path+suffix+" projectile");
     var tag=new net.minecraft.nbt.CompoundTag();projectile.saveWithoutId(tag);
     projectile.load(tag);
     require(projectile instanceof RocketPayloadAccess,path+suffix+" payload mixin");
     var state=placedState.setValue(RocketBlock.TIER,RocketBalance.tierForRocketItem(item).ordinal());
     var placed=new RocketBlockEntity(placedPos,state);
     placed.setLevel(level);
     require(placed.addRocket(stack),path+suffix+" placed storage admission");
     var stored=new net.minecraft.nbt.CompoundTag();placed.saveAdditional(stored,level.registryAccess());
     var restored=new RocketBlockEntity(placedPos,state);restored.setLevel(level);restored.loadAdditional(stored,level.registryAccess());
     require(ItemStack.isSameItemSameComponents(stack,restored.getPrimaryRocket()),path+suffix+" placed storage serialization");
    }
   }
   for (String path:java.util.List.of("small_smoke_rocket","medium_flak_rocket","big_cluster_rocket","big_flak_rocket"))
    for (String variant:java.util.List.of("lightweight","long_range","double_payload"))
     require(server.getRecipeManager().byKey(ResourceLocation.parse("cbcatfix:mechanical_crafting/rockets/"+path+"_"+variant)).isPresent(),path+variant+" recipe");
   for(String path:java.util.List.of("small_smoke_rocket","medium_flak_rocket","big_cluster_rocket","big_flak_rocket")) {
    for(String variant:java.util.List.of("lightweight","long_range","double_payload")) {
     var assembly=(net.minecraft.world.item.crafting.ShapedRecipe)server.getRecipeManager().byKey(ResourceLocation.parse("cbcatfix:mechanical_crafting/rockets/"+path+"_"+variant)).orElseThrow().value();
     var inputs=new java.util.ArrayList<ItemStack>();
     for(var ingredient:assembly.getIngredients()) {
      var candidates=ingredient.getItems();var input=candidates.length==0 ? ItemStack.EMPTY : candidates[0].copy();
      if(ClusterPayload.isAssembly(input)) {
       input.set(com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_PROJECTILE,"tooltip.cbc_at.ha_he");
       input.set(com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_FUZES,ItemContainerContents.fromItems(java.util.Collections.nCopies(8,new ItemStack(rbasamoyai.createbigcannons.index.CBCItems.IMPACT_FUZE.get()))));
      }
      inputs.add(input);
     }
     var crafting=mechanicalInput(assembly.getWidth(),assembly.getHeight(),inputs);
     require(assembly.matches(crafting,level),path+variant+" matches");
     var result=assembly.assemble(crafting,level.registryAccess());
     require(!result.isEmpty(),path+variant+" assembles");
     require(result.get(CBCDataComponents.PROJECTILE).copyOne().getCount()==(variant.equals("double_payload")?2:1),path+variant+" count");
     if(path.equals("big_cluster_rocket") && variant.equals("double_payload")) {
      var changed=new java.util.ArrayList<ItemStack>();boolean altered=false;
      for(var input:inputs) {var copy=input.copy();if(!altered && ClusterPayload.isAssembly(copy)) {copy.set(com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_PROJECTILE,"tooltip.cbc_at.ha_smoke");altered=true;}changed.add(copy);}
      require(!assembly.matches(mechanicalInput(assembly.getWidth(),assembly.getHeight(),changed),level),"mixed cluster rejected");
      for(var input:changed) if(ClusterPayload.isAssembly(input)) {
       input.set(com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_PROJECTILE,"tooltip.cbc_at.ha_he");
       break;
      }
      for(var input:changed) if(ClusterPayload.isAssembly(input)) {
       input.set(com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_FUZES,ItemContainerContents.fromItems(java.util.Collections.nCopies(8,new ItemStack(rbasamoyai.createbigcannons.index.CBCItems.TIMED_FUZE.get()))));
       break;
      }
      var differentFuzes=mechanicalInput(assembly.getWidth(),assembly.getHeight(),changed);
      require(assembly.matches(differentFuzes,level),"same cluster type with different secondary fuzes accepted");
      var combined=assembly.assemble(differentFuzes,level.registryAccess()).get(CBCDataComponents.PROJECTILE).copyOne()
       .get(com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_FUZES).stream().toList();
      require(combined.size()==16 && combined.stream().filter(f->f.is(rbasamoyai.createbigcannons.index.CBCItems.TIMED_FUZE.get())).count()==8,"both cluster fuze sets retained");
     }
    }
   }
   var origin = net.minecraft.world.phys.Vec3.atCenterOf(level.getSharedSpawnPos()).add(0, 120, 0);
   origin = new net.minecraft.world.phys.Vec3(origin.x, 280, origin.z);
   for (String type:java.util.List.of("tooltip.cbc_at.ha_smoke","tooltip.cbc_at.ha_he","tooltip.cbc_at.ha_hef",ClusterPayload.FLAK,"tooltip.cbc_at.ha_heat")) {
    for(int count: new int[]{1,2}) {
     var stack=RocketStackFactory.create(CbcatFixMunitions.BIG_CLUSTER_ROCKET_ITEM.get(),com.dsvv.cbcat.registry.BlockRegister.CLUSTER_BLOCK.asItem(),count,100);
     var payload=stack.get(CBCDataComponents.PROJECTILE).copyOne();
     payload.set(com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_PROJECTILE,type);
     payload.set(com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_FUZES,ItemContainerContents.fromItems(java.util.Collections.nCopies(8,new ItemStack(rbasamoyai.createbigcannons.index.CBCItems.IMPACT_FUZE.get()))));
     stack.set(CBCDataComponents.PROJECTILE,ItemContainerContents.fromItems(java.util.List.of(payload)));
     var rocket=RocketProjectileFactory.create(stack,level);rocket.setPos(origin);rocket.setDeltaMovement(20,0,0);
     var saved=new net.minecraft.nbt.CompoundTag();rocket.saveWithoutId(saved);rocket.load(saved);
     var bounds=new net.minecraft.world.phys.AABB(origin,origin).inflate(2);
     int beforeParts=level.getEntitiesOfClass(com.dsvv.cbcat.cannon.heavy_autocannon.munitions.AbstractHeavyAutocannonProjectile.class,bounds).size();
     ((com.cbcatfix.mixin.RocketDetonationInvoker)rocket).cbcatfix$detonate(origin);
     var parts=level.getEntitiesOfClass(com.dsvv.cbcat.cannon.heavy_autocannon.munitions.AbstractHeavyAutocannonProjectile.class,bounds);
     require(parts.size()-beforeParts==count*8,type+" cluster count "+count);
     for(var part:parts) {
      var flight=new net.minecraft.nbt.CompoundTag();part.saveWithoutId(flight);
      require(flight.getInt("Age")==600,"cluster rocket lifetime 600 ticks");
      require(part.getDeltaMovement().length()<=4.0001,"cluster release speed cap");
      require(part.getDeltaMovement().normalize().dot(new net.minecraft.world.phys.Vec3(1,0,0))>=Math.cos(Math.toRadians(8)),"cluster release cone");
     }
     if(count==1 && type.equals("tooltip.cbc_at.ha_he")) {
      var survivor=parts.getFirst();
      for(int tick=0;tick<61;tick++) {
       survivor.setPos(origin);survivor.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);survivor.tick();
      }
      require(!survivor.isRemoved(),"cluster submunition survives beyond old 50-tick expiry");
     }
     for(var part:parts) part.discard();
    }
   }
   checks += FlakAirburstChecks.run(level, origin);
   active=server;

  } catch (Throwable failure) {
   com.cbcatfix.CbcatFix.LOGGER.error("PAYLOAD_CHECKS_FAIL",failure);
  } finally { if(active==null) server.halt(false); }
 }
}
