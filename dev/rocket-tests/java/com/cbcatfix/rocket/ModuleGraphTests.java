package com.cbcatfix.rocket;

import com.cbcatfix.munitions.CbcatFixMunitions;
import com.dsvv.cbcat.registry.EntityRegister;
import com.radiologistics.create.block.MainComputerBlockEntity;
import com.radiologistics.create.node.AlgoNode;
import com.radiologistics.create.node.EvaluationContext;
import com.radiologistics.create.node.NodeGraph;
import com.radiologistics.create.registry.ModBlocks;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cbcatfix")
@PrefixGameTestTemplate(false)
public class ModuleGraphTests {
    @GameTest(template = "rocket_empty")
    public static void moduleNodePersistence(GameTestHelper h) {
        var level = h.getLevel();
        var module = new ItemStack(CbcatFixMunitions.ROCKET_CONTROL_MODULE.get());
        var saved = new CompoundTag();
        saved.putString("id", "out");
        saved.putString("type", "art_output");
        var nodes = new net.minecraft.nbt.ListTag();
        nodes.add(saved);
        var tag = new CompoundTag();
        tag.put("nodes", nodes);
        tag.put("links", new net.minecraft.nbt.ListTag());
        module.set(RocketComponents.GRAPH.get(), CustomData.of(tag));
        module.set(RocketComponents.RADIO_CHANNEL.get(), 17);
        var state = new RocketFlightState();
        state.controlModule = module;
        state.programAge = 7;
        state.programMemory = 8;
        var nbt = new CompoundTag();
        state.saveEquipment(nbt, level.registryAccess());
        var entity = EntityRegister.HE_ROCKET.create(level);
        var payload = (RocketPayloadAccess) entity;
        payload.cbcatfix$setPoweredFlightTicks(20);
        var restored = payload.cbcatfix$flightState();
        restored.loadEquipment(nbt, level.registryAccess());
        RocketSteering.tick(entity);
        h.assertTrue(restored.programAge == (ModuleRadio.available() ? 8 : 7), "Graph ran in wrong profile");
        h.assertTrue(restored.programMemory == 8 && restored.controlModule.get(RocketComponents.GRAPH.get()).copyTag().equals(tag),
            "Lost graph or memory in transit");
        h.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void moduleNodeTemplates(GameTestHelper helper) {
        if (ModuleRadio.available()) WithRadio.templates(helper);
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void moduleNodeValidation(GameTestHelper helper) {
        if (ModuleRadio.available()) WithRadio.validate(helper);
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void moduleNodeRadio(GameTestHelper helper) {
        if (ModuleRadio.available()) WithRadio.radio(helper);
        else helper.succeed();
    }

    private static final class WithRadio {
        static ModuleProgram.Frame frame(int age, boolean connected) {
            return new ModuleProgram.Frame(age, 10, 20, 30, -12, 45, 2.5, connected, connected ? 4 : 0, connected ? 7.5 : 0);
        }

        static void templates(GameTestHelper h) {
            var auto = new ModuleGraph(ModuleGraph.example(ModuleGraph.Example.AUTO));
            h.assertTrue(auto.error().isEmpty(), "Invalid template " + auto.error());
            h.assertTrue(auto.run(frame(0, false), 0, 101, 17).command() == 1, "Wrong first command");
            h.assertTrue(auto.run(frame(19, true), 0, 101, 17).command() == 1, "Early switch");
            h.assertTrue(auto.run(frame(20, false), 0, 101, 17).command() == 2, "Stale evaluation");
            var first = EntityRegister.HE_ROCKET.create(h.getLevel());
            var second = EntityRegister.MEDIUM_HE_ROCKET.create(h.getLevel());
            for (var rocket : List.of(first, second)) {
                var payload = (RocketPayloadAccess) rocket;
                payload.cbcatfix$setPoweredFlightTicks(100);
                var module = new ItemStack(CbcatFixMunitions.ROCKET_CONTROL_MODULE.get());
                module.set(RocketComponents.GRAPH.get(), CustomData.of(auto.snapshot()));
                module.set(RocketComponents.RADIO_CHANNEL.get(), 17);
                payload.cbcatfix$flightState().controlModule = module;
                RocketFlightEffects.setForward(rocket, new net.minecraft.world.phys.Vec3(0, 0, 1));
            }
            ((RocketPayloadAccess) first).cbcatfix$flightState().programAge = 20;
            RocketSteering.tick(first);
            RocketSteering.tick(second);
            h.assertTrue(RocketFlightEffects.forward(first).y < 0 && RocketFlightEffects.forward(second).y > 0,
                "Age did not control independent steering");
            var radio = new ModuleGraph(new ModuleGraph(ModuleGraph.example(ModuleGraph.Example.RADIO)).snapshot());
            var hybrid = new ModuleGraph(ModuleGraph.example(ModuleGraph.Example.HYBRID));
            h.assertTrue(hybrid.run(frame(18, false), 0, 103, 17).command() == 1, "Hybrid local control");
            h.assertTrue(hybrid.run(frame(19, true), 0, 103, 17).command() == 4, "Hybrid radio override");
            h.assertTrue(hybrid.run(frame(20, false), 0, 103, 17).command() == 2, "Hybrid clock reset");
            var result = radio.run(frame(0, true), 3, 102, 17);
            h.assertTrue(result.command() == 4 && result.memory() == 3 && result.out() == 7.5, "Radio round trip " + result);
            h.assertTrue(radio.run(frame(1, false), 3, 102, 17).command() == 0, "Stale command");
        }

        static void validate(GameTestHelper h) {
            var g = new NodeGraph();
            h.assertTrue("output".equals(new ModuleGraph(g.toNBT()).error()), "Missing output");
            g.addNode(AlgoNode.createNode("art_output", "sink", 0, 0));
            g.addNode(AlgoNode.createNode("add", "sum", 10, 10));
            var valid = g.toNBT();
            g.addLink("sum", "result", "sink", "out");
            var duplicate = g.toNBT();
            var links = duplicate.getList("links", 10);
            links.add(links.getCompound(0).copy());
            h.assertTrue("invalid".equals(new ModuleGraph(duplicate).error()), "Duplicate input");
            g.loadNBT(valid);
            g.addLink("sum", "result", "sum", "a");
            h.assertTrue("cycle".equals(new ModuleGraph(g.toNBT()).error()), "Accepted cycle");
            g.loadNBT(valid);
            g.addLink("sum", "unknown", "sink", "out");
            h.assertTrue("invalid".equals(new ModuleGraph(g.toNBT()).error()), "Unknown port");
            g.loadNBT(valid);
            g.addNode(AlgoNode.createNode("antenna_output", "world", 1, 1));
            h.assertTrue("unsupported".equals(new ModuleGraph(g.toNBT()).error()), "Hardware on module");
            g.loadNBT(valid);
            g.addNode(AlgoNode.createNode("art_output", "second", 1, 1));
            h.assertTrue("output".equals(new ModuleGraph(g.toNBT()).error()), "Multiple outputs");
            for (int i = 0; i < 64; i++) g.addNode(AlgoNode.createNode("number", "v" + i, 0, 0));
            h.assertTrue("limit".equals(new ModuleGraph(g.toNBT()).error()), "Too many nodes");
        }

        private static CustomData counter() {
            var g = new NodeGraph();
            g.addNode(AlgoNode.createNode("art_rocket", "r", 0, 0));
            g.addNode(AlgoNode.createNode("art_radio", "rx", 0, 0));
            var sum = AlgoNode.createNode("add", "sum", 0, 0);
            sum.getDefaultPortValues().put("b", "1");
            g.addNode(sum);
            g.addNode(AlgoNode.createNode("art_output", "o", 0, 0));
            g.addLink("r", "memory", "sum", "a");
            g.addLink("sum", "result", "o", "memory");
            g.addLink("sum", "result", "o", "out");
            g.addLink("rx", "command", "o", "command");
            return CustomData.of(g.toNBT());
        }

        static void radio(GameTestHelper h) {
            var level = h.getLevel();
            var pos = new BlockPos(2, 1, 2);
            var origin = h.absolutePos(pos);
            h.setBlock(pos, ModBlocks.MAIN_COMPUTER.get());
            h.setBlock(pos.east(), ModBlocks.ANTENNA.get());
            var main = (MainComputerBlockEntity) h.getBlockEntity(pos);
            main.linkModule("antenna", h.absolutePos(pos.east()));
            var graph = main.getGraph();
            var tx = AlgoNode.createNode("art_transmit", "send", 0, 0);
            tx.getDefaultPortValues().put("channel", "17.0");
            tx.getDefaultPortValues().put("up", "true");
            graph.addNode(tx);
            graph.addNode(AlgoNode.createNode("antenna_output", "antenna", 0, 0));
            for (String port : List.of("channel", "message", "event")) graph.addLink("send", port, "antenna", port);
            var rx = AlgoNode.createNode("art_telemetry", "receive", 0, 0);
            graph.addNode(rx);
            var ctx = new EvaluationContext(level, origin, main, graph);
            var module = new ItemStack(CbcatFixMunitions.ROCKET_CONTROL_MODULE.get());
            module.set(RocketComponents.GRAPH.get(), counter());
            module.set(RocketComponents.COMPUTER_BINDING.get(), GlobalPos.of(level.dimension(), origin));
            module.set(RocketComponents.RADIO_CHANNEL.get(), 17);
            var a = EntityRegister.HE_ROCKET.create(level);
            var b = EntityRegister.HE_ROCKET.create(level);
            a.setPos(origin.above(3).getCenter());
            b.setPos(origin.above(5).getCenter());
            var first = ((RocketPayloadAccess) a).cbcatfix$flightState();
            var second = ((RocketPayloadAccess) b).cbcatfix$flightState();
            first.controlModule = module.copy();
            second.controlModule = module.copy();
            h.runAfterDelay(2, () -> RadioLink.tick(a, first, 17));
            h.runAfterDelay(3, () -> {
                main.evaluateGraph();
                h.assertTrue(RadioLink.tick(a, first, 17) == ModuleRadio.Command.UP, "Computer to first module");
                h.assertTrue(RadioLink.tick(b, second, 17) == ModuleRadio.Command.UP, "Computer to second module");
                h.assertTrue(first.programMemory == 2 && second.programMemory == 1, "Shared memory");
            });
            h.runAfterDelay(4, () -> {
                h.assertTrue(rx.evaluate("count", Map.of(), ctx).equals(2), "Lost telemetry");
                var packet = new RadioTelemetry.Snapshot(origin, RadioLink.snapshot(main));
                var buffer = new FriendlyByteBuf(Unpooled.buffer());
                try {
                    RadioTelemetry.Snapshot.CODEC.encode(buffer, packet);
                    var received = RadioTelemetry.Snapshot.CODEC.decode(buffer);
                    h.assertTrue(received.pos().equals(origin) && received.rows().size() == 2, "Computer preview");
                    var row = received.rows().get(0);
                    h.assertTrue(row.channel() == 17 && row.frame().age() == 1 && row.out() == 2 && row.id() == a.getId(),
                        "Corrupted preview");
                } finally {
                    buffer.release();
                }
                h.assertTrue(rx.evaluate("count", Map.of("channel", 18), ctx).equals(0), "Channel filter");
                h.assertTrue(rx.evaluate("out", Map.of("channel", 17), ctx).equals(2.0), "First memory");
                h.assertTrue(rx.evaluate("id", Map.of("index", 1), ctx).equals(b.getId()), "Second id");
                h.assertTrue(rx.evaluate("out", Map.of("index", 1), ctx).equals(1.0), "Second memory");
                h.assertTrue(rx.evaluate("valid", Map.of("index", 2), ctx).equals(false), "Invalid index");
                var data = new CompoundTag();
                first.saveEquipment(data, level.registryAccess());
                var restored = new RocketFlightState();
                restored.loadEquipment(data, level.registryAccess());
                tx.getDefaultPortValues().put("up", "false");
                tx.getDefaultPortValues().put("value", "7.5");
                main.evaluateGraph();
                var echo = new RocketFlightState();
                echo.controlModule = module.copy();
                echo.controlModule.set(RocketComponents.GRAPH.get(), CustomData.of(ModuleGraph.example(ModuleGraph.Example.RADIO)));
                h.assertTrue(RadioLink.tick(b, echo, 17) == null, "Unexpected direction for numeric packet");
                a.setPos(origin.above(3500).getCenter());
                h.assertTrue(RadioLink.tick(a, restored, 17) == null, "Out-of-range command");
                h.assertTrue(restored.programMemory == 3 && restored.programAge == 3, "Lost local state offline");
            });
            h.runAfterDelay(5, () -> {
                h.assertTrue(rx.evaluate("count", Map.of(), ctx).equals(1), "Out-of-range telemetry");
                h.assertTrue(rx.evaluate("out", Map.of(), ctx).equals(7.5), "Computer numeric round trip");
            });
            h.runAfterDelay(6, () -> {
                h.assertTrue(rx.evaluate("count", Map.of(), ctx).equals(0), "Stale telemetry");
                h.succeed();
            });
        }
    }
}
