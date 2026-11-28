package com.cbcatfix.audit;

import com.cbcatfix.munitions.*;
import com.cbcatfix.rocket.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.component.ItemContainerContents;
import rbasamoyai.createbigcannons.index.CBCDataComponents;
import rbasamoyai.createbigcannons.index.CBCItems;

@net.neoforged.fml.common.EventBusSubscriber(modid="cbcatfix")
public final class AirburstLifecycleChecks {
 static boolean active, cancel, nativeFlak; static int explosions, checks; static Vec3 center;
 @net.neoforged.bus.api.SubscribeEvent public static void explosion(net.neoforged.neoforge.event.level.ExplosionEvent.Start event) {
  if(active && (nativeFlak ? event.getExplosion().getClass() == rbasamoyai.createbigcannons.munitions.autocannon.flak.FlakExplosion.class : event.getExplosion() instanceof com.cbcatfix.munitions.AirburstExplosion)) {
   explosions++;center=event.getExplosion().center();
   if(cancel) event.setCanceled(true);
   System.out.println("AIRBURST_INITIAL_EVENT block="+event.getExplosion().radius()+" entity="+((rbasamoyai.createbigcannons.remix.CustomExplosion)event.getExplosion()).getEntityRadius());
  }
 }
 static void require(boolean value,String label){if(!value)throw new AssertionError(label);checks++;}
 static int run(ServerLevel level,Vec3 origin)throws Exception {
  for(String id:java.util.List.of("cbc_at:flak_rocket_item","cbcatfix:medium_flak_rocket","cbcatfix:medium_flak_rocket_double_fuel","cbcatfix:medium_flak_rocket_double_payload","cbcatfix:big_flak_rocket")) {
   var stack=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
   require(!stack.isEmpty(),"airburst item exists "+id);
   var fuze=new ItemStack(CBCItems.TIMED_FUZE.get());fuze.set(CBCDataComponents.FUZE_TIMER,1);
   stack.set(CBCDataComponents.FUZE,ItemContainerContents.fromItems(java.util.List.of(fuze)));
   if(id.contains("medium_flak")) {
    var pos=net.minecraft.core.BlockPos.containing(origin.add(0,-5,0));var previous=level.getBlockState(pos);
    try {
     var state=com.dsvv.cbcat.registry.BlockRegister.WROUGHT_IRON_MEDIUM_ROCKET_RAIL_BREECH.get().defaultBlockState();
     level.setBlockAndUpdate(pos,state);var breech=level.getBlockEntity(pos);
     var storage=(MountedRocketStorage)breech;storage.cbcatfix$setRocketInSlot(0,stack);
     var saved=breech.saveWithFullMetadata(level.registryAccess());
     var loaded=net.minecraft.world.level.block.entity.BlockEntity.loadStatic(pos,state,saved,level.registryAccess());loaded.setLevel(level);
     stack=((MountedRocketStorage)loaded).cbcatfix$rocketInSlot(0).copy();
     require(stack.get(CBCDataComponents.FUZE).copyOne().is(CBCItems.TIMED_FUZE.get()),"launcher storage retains fuze "+id);
    } finally {level.setBlockAndUpdate(pos,previous);}
   }
   var rocket=RocketProjectileFactory.create(stack,level);require(rocket!=null,"rocket factory "+id);
   rocket.setPos(origin);rocket.setDeltaMovement(.01,0,0);
   var savedRocket=new net.minecraft.nbt.CompoundTag();rocket.saveWithoutId(savedRocket);rocket.load(savedRocket);
   if(id.contains("medium_flak")) require(rocket instanceof MediumFlakRocketProjectile,"medium variant uses FLAK entity");
   var target=net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
   target.setPos(origin.add(0,-.2,.85));target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(0);
   level.addFreshEntity(target);
   nativeFlak=id.equals("cbc_at:flak_rocket_item");
   float before=target.getHealth();explosions=0;active=true;
   try {
    rocket.tick();
    float damage=before-target.getHealth();
    System.out.println("AIRBURST_LIFECYCLE "+id+" explosions="+explosions+" radialDamage="+damage+" center="+center);
    require(explosions==1,"timed fuze emits exactly one opening explosion "+id);
    if (!nativeFlak) require(damage>0,"opening explosion damages independently of unticked fragments "+id);
    ((com.cbcatfix.mixin.RocketDetonationInvoker)rocket).cbcatfix$detonate(rocket.position());
    require(explosions==1,"repeat detonation is suppressed "+id);
   } finally {active=false;nativeFlak=false;rocket.discard();target.discard();
    level.getEntitiesOfClass(FlakFragmentBurst.class,new AABB(origin,origin).inflate(8)).forEach(net.minecraft.world.entity.Entity::discard);
   }
  }
  for(String proximityId:java.util.List.of("cbc_at:flak_rocket_item","cbcatfix:medium_flak_rocket","cbcatfix:medium_flak_rocket_double_fuel","cbcatfix:medium_flak_rocket_double_payload","cbcatfix:big_flak_rocket")) {
  var rocket=RocketProjectileFactory.create(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(proximityId))),level);
  var fuze=new ItemStack(CBCItems.PROXIMITY_FUZE.get());fuze.set(CBCDataComponents.ARMED,true);fuze.set(CBCDataComponents.DETONATION_DISTANCE,1);if(rocket instanceof com.dsvv.cbcat.cannon.rocketpod.munitions.AbstractFuzedRocket<?> small)small.setFuze(fuze);
  else ((com.dsvv.cbcat.cannon.medium_rocketpod.munitions.AbstractMediumFuzedRocket<?>)rocket).setFuze(fuze);
  rocket.setPos(origin);rocket.setDeltaMovement(5,0,0);rocket.setOrientation(new Vec3(1,0,0));
  var block=net.minecraft.core.BlockPos.containing(origin.add(4,0,0));var previous=level.getBlockState(block);level.setBlockAndUpdate(block,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
  var ctx=new rbasamoyai.createbigcannons.munitions.ProjectileContext(rocket,rbasamoyai.createbigcannons.config.CBCConfigs.server().munitions.damageRestriction.get());
  var fuzeClass=rocket instanceof com.dsvv.cbcat.cannon.rocketpod.munitions.AbstractFuzedRocket<?> ? com.dsvv.cbcat.cannon.rocketpod.munitions.AbstractFuzedRocket.class : com.dsvv.cbcat.cannon.medium_rocketpod.munitions.AbstractMediumFuzedRocket.class;
  var clip=fuzeClass.getDeclaredMethod("onClip",rbasamoyai.createbigcannons.munitions.ProjectileContext.class,Vec3.class,Vec3.class);clip.setAccessible(true);
  nativeFlak=proximityId.equals("cbc_at:flak_rocket_item");
  active=true;explosions=0;
  try {
   boolean triggered=(boolean)clip.invoke(rocket,ctx,origin,origin.add(5,0,0));
   System.out.println("AIRBURST_PROX "+proximityId+" actual="+center+" expected="+ctx.getDetonationPositionForClip());
   require(triggered && explosions==1,"medium proximity fires once");
   require(center.distanceTo(ctx.getDetonationPositionForClip())<1e-6,"medium uses actual proximity detonation position");
  } finally {active=false;nativeFlak=false;rocket.discard();level.setBlockAndUpdate(block,previous);level.getEntitiesOfClass(FlakFragmentBurst.class,new AABB(origin,origin).inflate(8)).forEach(net.minecraft.world.entity.Entity::discard);}
  }
  for(boolean large : new boolean[]{false,true}) {
   rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile shell=large ? CbcatFixMunitions.FLAK_SHELL_PROJECTILE.get().create(level) : CbcatFixMunitions.HEAVY_FLAK_PROJECTILE.get().create(level);
   shell.setPos(origin);shell.setDeltaMovement(1,0,0);
   var detonate=shell.getClass().getDeclaredMethod("detonate",net.minecraft.core.Position.class);detonate.setAccessible(true);
   active=true;explosions=0;
   try {detonate.invoke(shell,origin);detonate.invoke(shell,origin);
    System.out.println("AIRBURST_CANNON_INITIAL large="+large+" explosions="+explosions);
    require(explosions==1,"cannon FLAK opens exactly once");
   } finally {active=false;shell.discard();level.getEntitiesOfClass(FlakFragmentBurst.class,new AABB(origin,origin).inflate(8)).forEach(net.minecraft.world.entity.Entity::discard);}
  }
  active=true;cancel=true;explosions=0;
  var cancelled=CbcatFixMunitions.HEAVY_FLAK_PROJECTILE.get().create(level);cancelled.setPos(origin);
  try {FlakEffect.detonateHeavyAutocannon(cancelled,origin,1);
   require(explosions==1 && level.getEntitiesOfClass(FlakFragmentBurst.class,new AABB(origin,origin).inflate(8)).isEmpty(),"cancelled explosion cannot release fragments");
  } finally {active=false;cancel=false;cancelled.discard();}
  // Isolate primary destruction from fragments: these explosions spawn no burst entities.
  var blastPos=net.minecraft.core.BlockPos.containing(origin.add(0,8,0));
  var oldBlastState=level.getBlockState(blastPos);
  try {
   for(float power:new float[]{1f,1.5f,2f}) {
    for(var material:java.util.List.of(net.minecraft.world.level.block.Blocks.GLASS,net.minecraft.world.level.block.Blocks.IRON_BLOCK)) {
     level.setBlockAndUpdate(blastPos,material.defaultBlockState());
     var explosion=new AirburstExplosion(level,null,null,blastPos.getX()+.5,blastPos.getY()+.5,blastPos.getZ()+.5,power,1,net.minecraft.world.level.Explosion.BlockInteraction.DESTROY);
     rbasamoyai.createbigcannons.CreateBigCannons.handleCustomExplosion(level,explosion);
     require(explosion.wasExecuted(),"primary explosion executed");
     require(level.getBlockState(blastPos).isAir()==(material==net.minecraft.world.level.block.Blocks.GLASS),"primary destroys glass but respects iron armor at power "+power);
     System.out.println("AIRBURST_PRIMARY_BLOCK power="+power+" block="+material+" destroyed="+level.getBlockState(blastPos).isAir());
    }
   }
   int stoneDestroyed=0;
   for(int i=0;i<16;i++) {
    level.setBlockAndUpdate(blastPos,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
    var explosion=new AirburstExplosion(level,null,null,blastPos.getX()+.5,blastPos.getY()+.5,blastPos.getZ()+.5,2,2,net.minecraft.world.level.Explosion.BlockInteraction.DESTROY);
    rbasamoyai.createbigcannons.CreateBigCannons.handleCustomExplosion(level,explosion);
    if(level.getBlockState(blastPos).isAir())stoneDestroyed++;
   }
   require(stoneDestroyed>0,"large primary can destroy stone at the center");
   System.out.println("AIRBURST_PRIMARY_STONE destroyed="+stoneDestroyed+"/16");
  } finally {level.setBlockAndUpdate(blastPos,oldBlastState);}
  return checks;
 }
}
