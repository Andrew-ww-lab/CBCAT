package com.cbcatfix.rocket.tests;

import com.cbcatfix.munitions.CbcatFixMunitions;
import com.cbcatfix.rocket.ModuleScript;
import com.cbcatfix.rocket.RadioMenu;
import com.cbcatfix.rocket.RocketComponents;
import com.cbcatfix.rocket.RocketFlightState;
import com.cbcatfix.rocket.RocketPayloadAccess;
import com.cbcatfix.rocket.RocketSteering;
import com.dsvv.cbcat.registry.EntityRegister;
import com.mojang.authlib.GameProfile;
import com.radiologistics.create.block.MainComputerBlockEntity;
import com.radiologistics.create.node.EvaluationContext;
import com.radiologistics.create.node.nodes.GetListNode;
import com.radiologistics.create.radio.RadioNetworkManager;
import com.radiologistics.create.registry.ModBlocks;
import io.netty.buffer.Unpooled;
import java.util.Map;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;

@GameTestHolder("cbcatfix")
@PrefixGameTestTemplate(false)
public class ModuleRadioTests {
    private static final String PROGRAM = "memory = memory + 1; if (connected == 1) { out = memory + value; } else { out = 0; } command = input;";

    @GameTest(template = "rocket_empty")
    public static void validateModuleScript(GameTestHelper helper) {
        helper.assertTrue(ModuleScript.errorLine(PROGRAM) == 0, "Valid program rejected");
        helper.assertTrue(ModuleScript.errorLine("command = none;\nx = 1;") == 2, "Read-only input accepted");
        helper.assertTrue(ModuleScript.errorLine("out = (1 + );") > 0, "Bad expression accepted");
        helper.assertTrue(ModuleScript.errorLine("while (1) {}") > 0, "Loop accepted");
        helper.assertTrue(ModuleScript.errorLine(" ".repeat(1025)) > 0, "Oversized script accepted");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void programRoundTrip(GameTestHelper helper) {
        var entity = create(helper, new BlockPos(1, 1, 1));
        var state = ((RocketPayloadAccess) entity).cbcatfix$flightState();
        RocketSteering.tick(entity);
        var tag = new CompoundTag();
        state.saveEquipment(tag, helper.getLevel().registryAccess());
        double expected = ModList.get().isLoaded("radiologistics") ? 1 : 0;
        helper.assertTrue(tag.getDouble("CbcatFixProgramMemory") == expected, "Wrong program state for mod profile");
        var restored = new RocketFlightState();
        restored.loadEquipment(tag, helper.getLevel().registryAccess());
        helper.assertTrue(PROGRAM.equals(restored.controlModule.get(RocketComponents.PROGRAM.get())), "Lost script");
        var saved = new CompoundTag();
        restored.saveEquipment(saved, helper.getLevel().registryAccess());
        helper.assertTrue(saved.getDouble("CbcatFixProgramMemory") == expected, "Lost local memory");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void moduleMenuSave(GameTestHelper helper) {
        var player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "art-test")) {
            @Override public OptionalInt openMenu(MenuProvider provider, Consumer<RegistryFriendlyByteBuf> writer) {
                containerMenu = provider.createMenu(3, getInventory(), this);
                var data = new RegistryFriendlyByteBuf(Unpooled.buffer(), registryAccess());
                try {
                    writer.accept(data);
                    var client = RadioMenu.TYPE.get().create(3, getInventory(), data);
                    helper.assertTrue(client.program().equals(((RadioMenu) containerMenu).program()), "Editor snapshot mismatch");
                } finally {
                    data.release();
                }
                return OptionalInt.of(3);
            }
        };
        var held = new ItemStack(CbcatFixMunitions.ROCKET_CONTROL_MODULE.get(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        held.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        if (!ModList.get().isLoaded("radiologistics")) {
            helper.assertTrue(!(player.containerMenu instanceof RadioMenu), "Editor without Radiologistics");
        } else {
            var menu = (RadioMenu) player.containerMenu;
            var invalid = new CompoundTag();
            invalid.putString("unknown", "invalid");
            new RadioMenu.SaveNodes(menu.containerId, 17, invalid, false).handle(player);
            new RadioMenu.SaveNodes(menu.containerId, -1, new CompoundTag(), false).handle(player);
            new RadioMenu.SaveNodes(menu.containerId + 1, 17, new CompoundTag(), false).handle(player);
            helper.assertTrue(player.containerMenu == menu && held.getCount() == 2 && !held.has(RocketComponents.GRAPH.get()),
                "Invalid graph save changed the module");
            new RadioMenu.Save(menu.containerId, 256, PROGRAM, false).handle(player);
            new RadioMenu.Save(menu.containerId, 255, "invalid", false).handle(player);
            new RadioMenu.Save(menu.containerId + 1, 255, PROGRAM, false).handle(player);
            helper.assertTrue(held.getCount() == 2 && !held.has(RocketComponents.PROGRAM.get()), "Invalid update");
            new RadioMenu.Save(menu.containerId, 255, PROGRAM, false).handle(player);
            helper.assertTrue(held.getCount() == 1 && !held.has(RocketComponents.PROGRAM.get()), "Changed whole stack");
            helper.assertTrue(player.getInventory().items.stream().anyMatch(item ->
                PROGRAM.equals(item.get(RocketComponents.PROGRAM.get()))
                    && item.getOrDefault(RocketComponents.RADIO_CHANNEL.get(), -1) == 255), "Program not saved");
        }
        helper.succeed();
    }

    private static AbstractCannonProjectile create(GameTestHelper helper, BlockPos computer) {
        var level = helper.getLevel();
        var entity = EntityRegister.HE_ROCKET.create(level);
        entity.setPos(helper.absolutePos(new BlockPos(5, 2, 3)).getCenter());
        var payload = (RocketPayloadAccess) entity;
        payload.cbcatfix$setPoweredFlightTicks(20);
        var module = new ItemStack(CbcatFixMunitions.ROCKET_CONTROL_MODULE.get());
        module.set(RocketComponents.RADIO_CHANNEL.get(), 172);
        module.set(RocketComponents.COMPUTER_BINDING.get(), GlobalPos.of(level.dimension(), computer));
        module.set(RocketComponents.PROGRAM.get(), PROGRAM);
        payload.cbcatfix$flightState().controlModule = module;
        return entity;
    }

    @GameTest(template = "rocket_empty")
    public static void twoModuleReports(GameTestHelper helper) {
        if (ModList.get().isLoaded("radiologistics")) WithRadio.check(helper);
        else helper.succeed();
    }

    private static class WithRadio {
        static void check(GameTestHelper helper) {
            var level = helper.getLevel();
            var pos = new BlockPos(2, 1, 2);
            helper.setBlock(pos, ModBlocks.MAIN_COMPUTER.get());
            helper.setBlock(pos.east(), ModBlocks.ANTENNA.get());
            helper.setBlock(pos.west(), ModBlocks.MEMORY_MODULE.get());
            var main = (MainComputerBlockEntity) helper.getBlockEntity(pos);
            var origin = helper.absolutePos(pos);
            main.linkModule("antenna", helper.absolutePos(pos.east()));
            main.linkModule("memory", helper.absolutePos(pos.west()));
            main.getGraph().getVariableTypes().put("art_rockets", "list");
            main.getGraph().getVariables().put("art_rockets", "{}");
            var first = create(helper, origin);
            var second = create(helper, origin);
            var far = create(helper, origin);
            far.setPos(origin.above(3500).getCenter());
            var reader = new GetListNode("reader", 0, 0);
            reader.setVariableName("art_rockets");
            var context = new EvaluationContext(level, origin, main, main.getGraph());
            helper.runAfterDelay(2, () -> RocketSteering.tick(first));
            helper.runAfterDelay(3, () -> {
                RadioNetworkManager.broadcast(level.getServer(), "172", "10", level.dimension(), origin, 1);
                RocketSteering.tick(first);
                RocketSteering.tick(second);
                RocketSteering.tick(far);
            });
            helper.runAfterDelay(4, () -> {
                expect(helper, reader, context, "count", 2);
                expect(helper, reader, context, "0_out", 12);
                expect(helper, reader, context, "1_out", 11);
                RadioNetworkManager.broadcast(level.getServer(), "172", "50", level.dimension(), origin.east(), 1);
                RocketSteering.tick(second);
            });
            helper.runAfterDelay(5, () -> {
                expect(helper, reader, context, "count", 1);
                expect(helper, reader, context, "0_out", 2);
            });
            helper.runAfterDelay(6, () -> {
                expect(helper, reader, context, "count", 0);
                helper.succeed();
            });
        }

        private static void expect(GameTestHelper helper, GetListNode reader, EvaluationContext context, String key, int expected) {
            Object result = reader.evaluate("value", Map.of("key", key), context);
            helper.assertTrue(result instanceof Number n && n.doubleValue() == expected, key + " expected " + expected + ", got " + result);
        }
    }
}
