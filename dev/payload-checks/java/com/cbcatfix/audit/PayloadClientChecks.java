package com.cbcatfix.audit;

@net.neoforged.fml.common.EventBusSubscriber(modid="cbcatfix",value=net.neoforged.api.distmarker.Dist.CLIENT)
public final class PayloadClientChecks {
 private static int ticks;
 private static volatile boolean snapshotSaved;
 @net.neoforged.bus.api.SubscribeEvent
 public static void tick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
  var client=net.minecraft.client.Minecraft.getInstance();
  if(client.screen instanceof net.minecraft.client.gui.screens.TitleScreen && client.getOverlay()==null && ++ticks>=30) {
   com.cbcatfix.CbcatFix.LOGGER.info("PAYLOAD_CLIENT_STARTUP_PASS");
   client.setScreen(new ModelScreen()); ticks=0;
  } else if(client.screen instanceof ModelScreen && client.getOverlay()==null) {
   if(++ticks==40) net.minecraft.client.Screenshot.grab(client.gameDirectory,"payload-models.png",client.getMainRenderTarget(),message->{
    snapshotSaved=true;com.cbcatfix.CbcatFix.LOGGER.info("PAYLOAD_MODEL_SNAPSHOT_SAVED");
   });
   if(ticks>50 && snapshotSaved)client.stop();
  }
 }
 private static final class ModelScreen extends net.minecraft.client.gui.screens.Screen {
  private ModelScreen(){super(net.minecraft.network.chat.Component.literal("Payload model checks"));}
  @Override public void render(net.minecraft.client.gui.GuiGraphics graphics,int mouseX,int mouseY,float partialTick) {
   graphics.fill(0,0,width,height,0xff20242c);
   graphics.pose().pushPose();
   float scale=Math.min(width/500f,height/540f);graphics.pose().scale(scale,scale,1);
   graphics.drawString(font,"PAYLOAD / BASE / DOUBLE FUEL / DOUBLE PAYLOAD / SOURCE",8,8,0xffffffff,false);
   String[] names={"small_smoke_rocket","medium_flak_rocket","big_cluster_rocket","big_flak_rocket","big_he_rocket","big_heat_rocket"};
   String[] labels={"Small Smoke","Medium FLAK","Large Cluster","Large FLAK","Large HE","Large HEAT"};
   String[] sources={"cbc_at:ha_smoke_item","cbcatfix:ha_flak_item","cbc_at:cluster","cbcatfix:flak_shell","createbigcannons:he_shell","cbcatfix:heat_shell"};
   String[] suffixes={"","_double_fuel","_double_payload"};
   for(int row=0;row<names.length;row++) {
    int y=40+row*70;graphics.drawString(font,labels[row],8,y+12,0xffeeeeee,false);
    for(int column=0;column<4;column++) {
     String id=column==3?sources[row]:"cbcatfix:"+names[row]+suffixes[column];
     var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(id));
     graphics.pose().pushPose();graphics.pose().translate(125+column*90,y,0);graphics.pose().scale(3,3,1);
     graphics.renderFakeItem(new net.minecraft.world.item.ItemStack(item),0,0);graphics.pose().popPose();
    }
   }
   graphics.pose().popPose();
  }
 }
}
