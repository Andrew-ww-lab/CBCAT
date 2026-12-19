package com.cbcatfix.rocket;

import com.radiologistics.create.node.AlgoNode;
import com.radiologistics.create.node.EvaluationContext;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

/** Stateless sources and sinks for the native Radiologistics editor. No node sends a packet on evaluation. */
public final class RocketNode extends AlgoNode {
    public enum Kind {
        ROCKET("art_rocket", "R", List.of(), List.of("id", "age", "x", "y", "z", "pitch", "yaw", "speed", "memory")),
        RADIO("art_radio", "RX", List.of(), List.of("connected", "channel", "command", "value")),
        DIRECTIONS("art_directions", "+", List.of(), List.of("none", "up", "down", "right", "left")),
        OUTPUT("art_output", ">>", List.of("command", "memory", "out"), List.of()),
        TRANSMIT("art_transmit", "TX", List.of("channel", "up", "down", "right", "left", "value"), List.of("channel", "message", "event")),
        TELEMETRY("art_telemetry", "RX", List.of("index", "channel"),
            List.of("count", "valid", "id", "channel", "age", "x", "y", "z", "pitch", "yaw", "speed", "out"));

        public final String type;
        public final String icon;
        final List<String> inputs;
        final List<String> outputs;

        Kind(String type, String icon, List<String> inputs, List<String> outputs) {
            this.type = type;
            this.icon = icon;
            this.inputs = inputs;
            this.outputs = outputs;
        }

        public boolean onboard() {
            return this != TRANSMIT && this != TELEMETRY;
        }

        @Nullable
        public static Kind find(String type) {
            if (type == null || !type.startsWith("art_")) return null;
            for (var kind : values()) if (kind.type.equals(type)) return kind;
            return null;
        }
    }

    private final Kind kind;
    private List<RadioLink.Report> preview = List.of();

    public RocketNode(Kind kind, String id, double x, double y) {
        super(id, x, y);
        this.kind = kind;
    }

    @Override public String getType() { return kind.type; }
    @Override public List<String> getInputPorts() { return kind.inputs; }
    @Override public List<String> getOutputPorts() { return kind.outputs; }
    @Override public CompoundTag saveProperties() { return new CompoundTag(); }
    @Override public void loadProperties(CompoundTag properties) {}

    public String portType(String port, boolean output) {
        if ("event".equals(port) || "connected".equals(port) || "valid".equals(port)) return "bool";
        if ("message".equals(port)) return "text";
        if (!output && kind == Kind.TRANSMIT && Kind.DIRECTIONS.outputs.contains(port)) return "bool";
        if (!output && "command".equals(port)) return "any";
        return "number";
    }

    @Override public Object evaluate(String port, Map<String, Object> inputs, EvaluationContext context) {
        if (kind == Kind.DIRECTIONS) return Kind.DIRECTIONS.outputs.indexOf(port);
        if (kind == Kind.TRANSMIT) return transmit(port, inputs);
        if (kind == Kind.TELEMETRY) {
            var rows = context.getLevel() != null && context.getLevel().isClientSide()
                ? preview : RadioLink.snapshot(context.getComputer());
            return telemetry(port, inputs, rows);
        }
        if (!(context instanceof ModuleGraph.Context tick)) return "connected".equals(port) ? false : 0;
        var frame = tick.frame;
        return switch (port) {
            case "connected" -> frame.connected();
            case "command" -> frame.input();
            case "value" -> frame.value();
            case "channel" -> tick.channel;
            case "memory" -> tick.memory;
            case "id" -> tick.entityId;
            default -> sample(frame, port);
        };
    }

    // Supply an integer channel even for a Radiologistics Number value such as 17.0.
    // Antenna Output sanitizes channel text by stripping non-digits.
    private static Object transmit(String port, Map<String, Object> inputs) {
        if (port.equals("event")) return true;
        if (port.equals("channel")) return Math.clamp((int) number(inputs.get("channel")), 0, 255);
        for (var direction : ModuleRadio.Command.values()) {
            if (number(inputs.get(direction.message)) != 0) return direction.message;
        }
        Object value = inputs.get("value");
        return value == null || value.toString().isBlank() ? "none" : Double.toString(number(value));
    }

    void preview(List<RadioLink.Report> snapshot) {
        preview = snapshot;
    }

    private static Object telemetry(String port, Map<String, Object> inputs, List<RadioLink.Report> reports) {
        Object selector = inputs.get("channel");
        boolean all = selector == null || selector.toString().isBlank();
        int channel = (int) number(selector);
        int index = (int) number(inputs.get("index"));
        int count = 0;
        RadioLink.Report selected = null;
        for (var row : reports) {
            if (!all && row.channel() != channel) continue;
            if (index == count++) selected = row;
        }
        if ("count".equals(port)) return count;
        if ("valid".equals(port)) return selected != null;
        if (selected == null) return 0;
        return switch (port) {
            case "id" -> selected.id();
            case "channel" -> selected.channel();
            case "out" -> selected.out();
            default -> sample(selected.frame(), port);
        };
    }

    private static Number sample(ModuleProgram.Frame frame, String port) {
        return switch (port) {
            case "age" -> frame.age();
            case "x" -> frame.x();
            case "y" -> frame.y();
            case "z" -> frame.z();
            case "pitch" -> frame.pitch();
            case "yaw" -> frame.yaw();
            case "speed" -> frame.speed();
            default -> 0;
        };
    }

    static double number(Object value) {
        if (value instanceof Boolean flag) return flag ? 1 : 0;
        if (value == null) return 0;
        try {
            double d = value instanceof Number n ? n.doubleValue() : Double.parseDouble(value.toString().trim());
            return Double.isFinite(d) ? d : 0;
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }
}
