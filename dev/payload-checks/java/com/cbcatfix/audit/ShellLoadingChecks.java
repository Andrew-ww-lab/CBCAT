package com.cbcatfix.audit;
import com.cbcatfix.munitions.loading.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.core.*;
import rbasamoyai.createbigcannons.index.*;
import rbasamoyai.createbigcannons.munitions.big_cannon.*;
public final class ShellLoadingChecks {
 public static int run(net.minecraft.server.level.ServerLevel level) throws Exception {
  int checks=0;
  for (var ordinary : com.cbcatfix.munitions.ClusterPayload.catalogShells()) {
   if (!ShellLoading.mode(ordinary).isEmpty()) continue;
   var block = (ProjectileBlock<?>) ((BlockItem) ordinary.getItem()).getBlock();
   var info = block.getHandloadingInfo(ordinary, BlockPos.ZERO, Direction.NORTH, level.registryAccess());
   var fresh = block.getProjectile(level, java.util.List.of(info));
   var origin = net.minecraft.world.phys.Vec3.atCenterOf(level.getSharedSpawnPos()).add(0, 64, 0);
   fresh.setPos(origin);
   var bounds = new net.minecraft.world.phys.AABB(origin, origin).inflate(2);
   var kind = com.cbcatfix.munitions.ClusterPayload.part(
       ordinary.get(com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_PROJECTILE));
   var partType = kind.getEntityType(kind.getDefaultInstance());
   var before = level.getEntities(fresh, bounds, e -> e.getType() == partType).stream()
       .map(net.minecraft.world.entity.Entity::getUUID).collect(java.util.stream.Collectors.toSet());
   var callback = fresh.getClass().getDeclaredMethod("detonate", net.minecraft.core.Position.class);
   callback.setAccessible(true);
   callback.invoke(fresh, origin);
   var initial = level.getEntities(fresh, bounds, e -> e.getType() == partType && !before.contains(e.getUUID()));
   if (initial.size() != 8) throw new AssertionError("first cluster callback: " + initial.size());
   callback.invoke(fresh, origin);
   var restored = block.getProjectile(level, java.util.List.of(info));
   restored.load(fresh.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
   callback.invoke(restored, origin);
   var after = level.getEntities(fresh, bounds, e -> e.getType() == partType && !before.contains(e.getUUID()));
   if (after.size() != 8) throw new AssertionError("duplicate cluster entities: " + after.size());
   after.forEach(net.minecraft.world.entity.Entity::discard);
   fresh.discard();
   restored.discard();
   checks += 2;
   var extracted = block.getExtractedItem(info, level.registryAccess());
   for (var component : java.util.List.of(com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_PROJECTILE,
       com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_FUZES)) {
    if (!java.util.Objects.equals(ordinary.get(component), extracted.get(component)))
     throw new AssertionError("ordinary cluster extraction lost " + component);
    checks++;
   }
   var reloaded = block.getHandloadingInfo(extracted, BlockPos.ZERO, Direction.NORTH, level.registryAccess());
   var entity = block.getProjectile(level, java.util.List.of(reloaded));
   var saved = entity.saveWithoutId(new net.minecraft.nbt.CompoundTag());
   if (!saved.getString("Projectile").equals(ordinary.get(com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_PROJECTILE))
       || saved.getList("SecondaryFuzes", 10).size() != 8) throw new AssertionError("ordinary cluster reload");
   entity.discard();
   checks++;
  }
  for(var original:ShellLoading.catalog()) {
   var shell=original.copy();String mode=ShellLoading.mode(shell);
   net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,shell,tag->tag.remove(ShellLoading.KEY));
   shell.set(CBCDataComponents.FUZE,net.minecraft.world.item.component.ItemContainerContents.fromItems(java.util.List.of(CBCItems.IMPACT_FUZE.asStack())));
   shell.set(CBCDataComponents.TRACER,net.minecraft.world.item.component.ItemContainerContents.fromItems(java.util.List.of(CBCItems.TRACER_TIP.asStack())));
   if (shell.is(CBCBlocks.FLUID_SHELL.asItem())) {
    var tank=new net.neoforged.neoforge.fluids.capability.templates.FluidTank(1000);
    tank.setFluid(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER,250));
    shell.set(CBCDataComponents.FLUID_CONTENT,net.minecraft.world.item.component.CustomData.of(tank.writeToNBT(level.registryAccess(),new net.minecraft.nbt.CompoundTag())));
   }
   var items=new java.util.ArrayList<ItemStack>();items.add(shell);
   for(int i=0;i<(mode.equals("charged")?1:3);i++)items.add(mode.equals("charged")?CBCBlocks.POWDER_CHARGE.asStack():CBCItems.NITROPOWDER.asStack());
   int width = Math.min(3, items.size());
   while (items.size() % width != 0) items.add(ItemStack.EMPTY);
   var input=CraftingInput.of(width,items.size()/width,items);
   var matches=level.getRecipeManager().getRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,input,level);
   if(matches.size()!=1)throw new AssertionError("ambiguous or missing loading recipe "+shell+" "+matches);
   var recipe=matches.getFirst().value();
   var result=recipe.assemble(input,level.registryAccess());
   if(result.getItem()!=shell.getItem()||!ShellLoading.mode(result).equals(mode))throw new AssertionError("loading identity");
   var legacyItem=ShellLoading.backend(result).asItem();
   if (legacyItem != Items.AIR) {
    var legacyStack = new ItemStack(legacyItem, 3);
    legacyStack.applyComponents(shell.getComponentsPatch());
    var migrated = ShellLoading.normalize(legacyStack);
    if(migrated.getCount()!=3 || !ItemStack.isSameItemSameComponents(result,migrated))
      throw new AssertionError("lost legacy contents "+legacyStack);
    checks++;
   }
   items.set(0,result);
   if(recipe.matches(CraftingInput.of(width,items.size()/width,items),level))throw new AssertionError("reloaded an already loaded shell");
   checks++;
   var block=(ProjectileBlock<?>)((BlockItem)result.getItem()).getBlock();
   var info=block.getHandloadingInfo(result,BlockPos.ZERO,Direction.EAST,level.registryAccess());
   if(!(info.state().getBlock() instanceof com.dsvv.cbcat.cartridge.IProjectileCartridgeBlock))throw new AssertionError("adapter absent");
   var extracted=((ProjectileBlock<?>)info.state().getBlock()).getExtractedItem(info,level.registryAccess());
   if(!ItemStack.isSameItemSameComponents(result,extracted))throw new AssertionError("loading roundtrip "+result+" -> "+extracted);
   var projectile=((ProjectileBlock<?>)info.state().getBlock()).getProjectile(level,java.util.List.of(info));
   if(projectile==null||projectile.getType()!=block.getAssociatedEntityType())throw new AssertionError("wrong loaded projectile");
   if (shell.has(com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_PROJECTILE)) {
    var savedProjectile=projectile.saveWithoutId(new net.minecraft.nbt.CompoundTag());
    if(!savedProjectile.getString("Projectile").equals(shell.get(com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_PROJECTILE)) ||
       savedProjectile.getList("SecondaryFuzes",10).size()!=8)throw new AssertionError("fired cluster payload "+savedProjectile);
    checks++;
   }
   if (shell.is(CBCBlocks.FLUID_SHELL.asItem())) {
    var data=projectile.saveWithoutId(new net.minecraft.nbt.CompoundTag());
    var fluid=rbasamoyai.createbigcannons.munitions.big_cannon.fluid_shell.EndFluidStack.readTag(data.getCompound("Fluid"),level.registryAccess());
    if(fluid.amount()!=250 || fluid.fluid()!=net.minecraft.world.level.material.Fluids.WATER)throw new AssertionError("fired fluid shell lost its fill "+data);
    checks++;
   }
   projectile.discard();checks+=5;
   fire(level,result);
   checks++;

   var position=new BlockPos(0,300,0);var support=position.below();
   var old=level.getBlockState(position);var oldSupport=level.getBlockState(support);
   try {
    level.setBlockAndUpdate(support,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
    var placed=result.copy();
    var player=net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
    var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(support),Direction.UP,support,false);
    var context=new net.minecraft.world.item.context.BlockPlaceContext(level,player,net.minecraft.world.InteractionHand.MAIN_HAND,placed,hit);
    var outcome=((BlockItem)placed.getItem()).place(context);
    if(!outcome.consumesAction()||level.getBlockState(position).getBlock()!=ShellLoading.backend(result))throw new AssertionError("world placement "+result);
    var be=level.getBlockEntity(position);if(be==null)throw new AssertionError("placed BE missing");
    var saved=be.saveWithFullMetadata(level.registryAccess());
    var restored=net.minecraft.world.level.block.entity.BlockEntity.loadStatic(position,level.getBlockState(position),saved,level.registryAccess());
    if(restored==null)throw new AssertionError("placed reload");level.setBlockEntity(restored);
    var picked=level.getBlockState(position).getBlock().getCloneItemStack(level,position,level.getBlockState(position));
    if(picked.getItem()!=result.getItem()||!ShellLoading.mode(picked).equals(mode)||!picked.getOrDefault(CBCDataComponents.FUZE,net.minecraft.world.item.component.ItemContainerContents.EMPTY).equals(result.get(CBCDataComponents.FUZE)))throw new AssertionError("placed pick state "+result+" -> "+picked);
    var drops=net.minecraft.world.level.block.Block.getDrops(level.getBlockState(position),level,position,restored);
    if(drops.size()!=1||drops.getFirst().getItem()!=result.getItem()||!ShellLoading.mode(drops.getFirst()).equals(mode))throw new AssertionError("loaded drop");
    for(var component:java.util.List.of(CBCDataComponents.TRACER,CBCDataComponents.FLUID_CONTENT,
       com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_PROJECTILE, com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_FUZES)) {
     if(!java.util.Objects.equals(picked.get(component),result.get(component)) || !java.util.Objects.equals(drops.getFirst().get(component),result.get(component)))throw new AssertionError("world payload lost "+result+" "+mode+" "+component);
    }
    checks+=4;
   } finally {level.setBlockAndUpdate(position,old);level.setBlockAndUpdate(support,oldSupport);}

  }
  System.out.println("SHELL_LOADING_CHECKS_PASS "+checks);return checks;
 }
 private static void fire(net.minecraft.server.level.ServerLevel level,ItemStack stack)throws Exception {
  var cannon=new rbasamoyai.createbigcannons.cannon_control.contraption.MountedBigCannonContraption();
  var field=cannon.getClass().getDeclaredField("cannonMaterial");field.setAccessible(true);field.set(cannon,CBCBigCannonMaterials.STEEL);
  for(int i=0;i<4;i++) {
   var pos=BlockPos.ZERO.north(i);var state=CBCBlocks.STEEL_CANNON_CHAMBER.get().defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING,Direction.NORTH);
   var be=((net.minecraft.world.level.block.EntityBlock)state.getBlock()).newBlockEntity(pos,state);be.setLevel(level);
   cannon.presentBlockEntities.put(pos,be);cannon.getBlocks().put(pos,new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo(pos,state,null));
   if(i==0)((rbasamoyai.createbigcannons.cannons.big_cannons.IBigCannonBlockEntity)be).cannonBehavior().tryLoadingBlock(((ProjectileBlock<?>)((BlockItem)stack.getItem()).getBlock()).getHandloadingInfo(stack,pos,Direction.NORTH,level.registryAccess()));
  }
  cannon.bounds=new net.minecraft.world.phys.AABB(0,0,-3,1,1,1);
  var entity=rbasamoyai.createbigcannons.cannon_control.contraption.PitchOrientedContraptionEntity.create(level,cannon,Direction.NORTH,true);entity.setPos(0,310,0);
  cannon.entity=entity;
  boolean before=rbasamoyai.createbigcannons.config.CBCConfigs.server().failure.disableAllFailure.get();
  try {
   rbasamoyai.createbigcannons.config.CBCConfigs.server().failure.disableAllFailure.set(true);
   cannon.fireShot(level,entity);
   var projectiles=level.getEntitiesOfClass(AbstractBigCannonProjectile.class,new net.minecraft.world.phys.AABB(-15,300,-15,15,320,15));
   if(!cannon.hasFired||projectiles.isEmpty())throw new AssertionError("actual cannon did not fire "+stack+" "+ShellLoading.mode(stack));
   var expected=((ProjectileBlock<?>)((BlockItem)stack.getItem()).getBlock()).getAssociatedEntityType();
   if(projectiles.stream().noneMatch(p->!p.isRemoved() && p.getType()==expected && p.getDeltaMovement().length()>0))throw new AssertionError("no moving projectile of type "+expected);
   projectiles.forEach(net.minecraft.world.entity.Entity::discard);
   System.out.println("SHELL_LOADING_FIRED "+stack+" "+ShellLoading.mode(stack));
  } finally {rbasamoyai.createbigcannons.config.CBCConfigs.server().failure.disableAllFailure.set(before);entity.discard();}
 }

}
