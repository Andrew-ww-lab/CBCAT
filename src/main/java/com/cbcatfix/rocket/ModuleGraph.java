package com.cbcatfix.rocket;

import com.radiologistics.create.node.AlgoNode;
import com.radiologistics.create.node.EvaluationContext;
import com.radiologistics.create.node.NodeGraph;
import com.radiologistics.create.node.nodes.NumberNode;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;

/** A validated, per-entity Radiologistics graph. It has no level or computer with which to operate hardware. */
public final class ModuleGraph {
    private static final Set<String> LOCAL = Set.of(
        "number", "bool", "text", "comment", "equal", "not_equal", "not", "greater_than", "less_than", "and", "or", "if",
        "add", "subtract", "multiply", "divide", "abs", "invert", "floor", "square", "sqrt", "sin", "cos", "tan", "ctg",
        "atan2", "random", "degree_vector", "pos_to_rot", "rot_to_pos", "distance", "number_viewer", "text_viewer", "bool_viewer");
    private final NodeGraph graph = new NodeGraph();
    private final String error;
    private String output;

    public ModuleGraph(CompoundTag data) {
        error = load(data);
    }

    public String error() { return error; }

    public CompoundTag snapshot() { return graph.toNBT(); }

    public static boolean allowed(String type) {
        var kind = RocketNode.Kind.find(type);
        return kind == null ? LOCAL.contains(type) : kind.onboard();
    }

    private String load(CompoundTag data) {
        if (data.sizeInBytes() > 98304) return "limit";
        if (!(data.get("nodes") instanceof ListTag nodes) || !(data.get("links") instanceof ListTag links)) return "invalid";
        if (nodes.size() > 64 || links.size() > 128) return "limit";
        if ((!nodes.isEmpty() && nodes.getElementType() != Tag.TAG_COMPOUND)
                || (!links.isEmpty() && links.getElementType() != Tag.TAG_COMPOUND)) return "invalid";
        if (!data.getList("variables", Tag.TAG_COMPOUND).isEmpty()) return "unsupported";
        var ids = new HashSet<String>();
        for (int i = 0; i < nodes.size(); i++) {
            var tag = nodes.getCompound(i);
            String id = tag.getString("id");
            String type = tag.getString("type");
            if (!allowed(type)) return "unsupported";
            if (id.isBlank() || id.length() > 128 || !ids.add(id)
                || !Double.isFinite(tag.getDouble("x")) || !Double.isFinite(tag.getDouble("y"))
                || !Double.isFinite(tag.getCompound("properties").getDouble("value"))) return "invalid";
            if (type.equals(RocketNode.Kind.OUTPUT.type)) {
                if (output != null) return "output";
                output = id;
            }
        }
        if (output == null) return "output";
        // Never instantiate an arbitrary node from a packet or edited item.
        graph.loadNBT(data);
        if (graph.getNodes().size() != nodes.size()) return "unsupported";
        for (var node : graph.getNodes().values()) {
            if (!node.getInputPorts().containsAll(node.getDefaultPortValues().keySet())) return "invalid";
        }
        var inputs = new HashSet<List<String>>();
        for (var link : graph.getLinks()) {
            var from = graph.getNodes().get(link.fromNode());
            var to = graph.getNodes().get(link.toNode());
            if (from == null || to == null || !from.getOutputPorts().contains(link.fromPort())
                    || !to.getInputPorts().contains(link.toPort()) || !inputs.add(List.of(link.toNode(), link.toPort()))) {
                return "invalid";
            }
        }
        var done = new HashSet<String>();
        var path = new HashSet<String>();
        for (String id : ids) if (!acyclic(id, done, path)) return "cycle";
        return "";
    }

    private boolean acyclic(String id, Set<String> done, Set<String> path) {
        if (done.contains(id)) return true;
        if (!path.add(id)) return false;
        for (var link : graph.getLinks()) {
            if (link.toNode().equals(id) && !acyclic(link.fromNode(), done, path)) return false;
        }
        path.remove(id);
        done.add(id);
        return true;
    }

    public enum Example { AUTO, RADIO, HYBRID }

    public static CompoundTag example(Example example) {
        var graph = new NodeGraph();
        if (example == Example.RADIO) {
            graph.addNode(new RocketNode(RocketNode.Kind.RADIO, "radio", 2390, 1540));
            graph.addNode(new RocketNode(RocketNode.Kind.OUTPUT, "output", 2600, 1568));
            graph.addLink("radio", "command", "output", "command");
            graph.addLink("radio", "value", "output", "out");
        } else {
            graph.addNode(new RocketNode(RocketNode.Kind.ROCKET, "rocket", 2240, 1430));
            var duration = new NumberNode("duration", 2240, 1630);
            duration.setValue(20);
            graph.addNode(duration);
            graph.addNode(new RocketNode(RocketNode.Kind.DIRECTIONS, "directions", 2410, 1610));
            graph.addNode(AlgoNode.createNode("less_than", "compare", 2410, 1490));
            graph.addNode(AlgoNode.createNode("if", "choose", 2580, 1550));
            boolean hybrid = example == Example.HYBRID;
            graph.addNode(new RocketNode(RocketNode.Kind.OUTPUT, "output", hybrid ? 2920 : 2750, 1550));
            graph.addLink("rocket", "age", "compare", "a");
            graph.addLink("duration", "value", "compare", "b");
            graph.addLink("compare", "result", "choose", "condition");
            graph.addLink("directions", "up", "choose", "true_val");
            graph.addLink("directions", "down", "choose", "false_val");
            if (hybrid) {
                graph.addNode(new RocketNode(RocketNode.Kind.RADIO, "radio", 2410, 1350));
                var active = AlgoNode.createNode("greater_than", "active", 2580, 1350);
                active.getDefaultPortValues().put("b", "0");
                graph.addNode(active);
                graph.addNode(AlgoNode.createNode("if", "override", 2750, 1450));
                graph.addLink("radio", "command", "active", "a");
                graph.addLink("active", "result", "override", "condition");
                graph.addLink("radio", "command", "override", "true_val");
                graph.addLink("choose", "result", "override", "false_val");
            }
            graph.addLink(hybrid ? "override" : "choose", "result", "output", "command");
        }
        return graph.toNBT();
    }

    static final class Context extends EvaluationContext {
        final ModuleProgram.Frame frame;
        final double memory;
        final int entityId;
        final int channel;

        Context(NodeGraph graph, ModuleProgram.Frame frame, double memory, int entityId, int channel) {
            super(null, BlockPos.ZERO, null, graph);
            this.frame = frame;
            this.memory = memory;
            this.entityId = entityId;
            this.channel = channel;
        }
    }

    ModuleProgram.Result run(ModuleProgram.Frame frame, double memory, int entityId, int channel) {
        if (!error.isEmpty()) return new ModuleProgram.Result(0, memory, 0);
        var tick = new Context(graph, frame, memory, entityId, channel);
        // evaluate() starts a new native cache. Read all three outputs before committing memory.
        graph.evaluate(tick);
        Object command = graph.evaluateInput(output, "command", tick);
        Object next = graph.evaluateInput(output, "memory", tick);
        Object out = graph.evaluateInput(output, "out", tick);
        double code = RocketNode.number(command);
        if (command instanceof String text) {
            for (var direction : ModuleRadio.Command.values()) {
                if (direction.message.equalsIgnoreCase(text.trim())) code = direction.ordinal() + 1;
            }
        }
        int choice = code == Math.rint(code) && code >= 1 && code <= 4 ? (int) code : 0;
        double retained = next == null || next.toString().isBlank() ? memory : RocketNode.number(next);
        return new ModuleProgram.Result(choice, retained, RocketNode.number(out));
    }
}
