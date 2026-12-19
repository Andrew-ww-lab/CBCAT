package com.cbcatfix.rocket;

import com.google.gson.Gson;
import com.radiologistics.create.block.MainComputerBlockEntity;
import com.radiologistics.create.radio.RadioNetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Loaded only with Radiologistics installed. All access is on the Minecraft server thread. */
final class RadioLink {
    private static final String LIST = "art_rockets";
    private static final Gson JSON = new Gson();
    static final int MAX_ROWS = 32;
    private static final Map<MainComputerBlockEntity, TreeMap<Integer, Report>> REPORTS = new HashMap<>();

    private static final Map<MainComputerBlockEntity, List<Report>> CURRENT = new HashMap<>();

    static List<Report> snapshot(MainComputerBlockEntity computer) {
        return CURRENT.getOrDefault(computer, List.of());
    }

    static void clear() {
        CURRENT.clear();
        REPORTS.clear();
    }

    private record Reception(MainComputerBlockEntity computer, int status, double value) {}

    static int preview(Level level, BlockPos pos, int channel, GlobalPos binding) {
        return receive(level, pos, channel, binding).status();
    }

    private static Reception receive(Level level, BlockPos pos, int id, GlobalPos binding) {
        String channel = Integer.toString(id);
        MainComputerBlockEntity computer = null;
        if (binding != null) {
            BlockPos origin = binding.pos();
            if (!level.dimension().equals(binding.dimension()) || !level.hasChunkAt(origin)
                    || !(level.getBlockEntity(origin) instanceof MainComputerBlockEntity main)) {
                return new Reception(null, ModuleRadio.OFFLINE, 0);
            }
            int height = main.getComputerAntennaHeight();
            // Same range as a Radiologistics listener with no antenna segments of its own.
            double range = Math.min(3000, 100 + 150.0 * height);
            if (height <= 0 || origin.distSqr(pos) > range * range) {
                return new Reception(null, ModuleRadio.OFFLINE, 0);
            }
            if (RadioNetworkManager.isChannelJammedAt(level, origin, channel)) {
                return new Reception(null, ModuleRadio.JAMMED, 0);
            }
            computer = main;
        }
        if (RadioNetworkManager.isChannelJammedAt(level, pos, channel)) {
            return new Reception(null, ModuleRadio.JAMMED, 0);
        }
        // getSignal alone is channel-wide. Only accept the bound block's latest transmission.
        if (binding != null && RadioNetworkManager.getSignalDistance(level, binding.pos(), channel) != 0) {
            return new Reception(computer, ModuleRadio.SILENT, 0);
        }
        String signal = RadioNetworkManager.getSignal(level, pos, channel);
        if (signal == null || signal.isBlank()) return new Reception(computer, ModuleRadio.SILENT, 0);
        String message = signal.strip();
        for (var command : ModuleRadio.Command.values()) {
            if (command.message.equalsIgnoreCase(message)) {
                return new Reception(computer, ModuleRadio.FIRST_COMMAND + command.ordinal(), 0);
            }
        }
        try {
            double value = Double.parseDouble(message);
            if (Double.isFinite(value)) return new Reception(computer, ModuleRadio.NUMBER, value);
        } catch (NumberFormatException ignored) {
            // Other mods may use arbitrary text on the same channel.
        }
        return new Reception(computer, ModuleRadio.OTHER, 0);
    }

    static ModuleRadio.Command tick(AbstractCannonProjectile entity, RocketFlightState state, int channel) {
        var module = state.controlModule;
        GlobalPos binding = module.get(RocketComponents.COMPUTER_BINDING.get());
        String code = module.getOrDefault(RocketComponents.PROGRAM.get(), "");
        var graph = module.get(RocketComponents.GRAPH.get());
        // Only legacy direct receivers listen to an unpaired channel.
        var reception = binding == null && (graph != null || !code.isEmpty())
            ? new Reception(null, ModuleRadio.OFFLINE, 0)
            : receive(entity.level(), entity.blockPosition(), channel, binding);
        var input = ModuleRadio.command(reception.status());
        if (graph == null && code.isEmpty() && binding == null) return input;

        var frame = new ModuleProgram.Frame(state.programAge++, entity.getX(), entity.getY(), entity.getZ(),
            entity.getXRot(), entity.getYRot(), entity.getDeltaMovement().length(),
            reception.computer() != null, input == null ? 0 : input.ordinal() + 1, reception.value());
        double out = 0;
        if (graph != null || !code.isEmpty()) {
            ModuleProgram.Result result;
            if (graph != null) {
                if (state.graph == null) state.graph = new ModuleGraph(graph.copyTag());
                result = state.graph.run(frame, state.programMemory, entity.getId(), channel);
            } else {
                if (state.program == null) state.program = new ModuleProgram(code);
                result = state.program.run(frame, state.programMemory);
            }
            state.programMemory = result.memory();
            input = ModuleRadio.command(ModuleRadio.FIRST_COMMAND + result.command() - 1);
            out = result.out();
        }
        if (reception.computer() != null) {
            report(reception.computer(), entity.getId(), frame, channel, out);
        }
        return input;
    }

    record Report(int id, ModuleProgram.Frame frame, int channel, double out) {}

    private static boolean reportingEnabled(MainComputerBlockEntity computer) {
        return "list".equals(computer.getGraph().getVariableTypes().get(LIST)) && computer.isModuleConnected("memory");
    }

    private static void report(MainComputerBlockEntity computer, int id, ModuleProgram.Frame frame, int channel, double out) {
        var rows = REPORTS.computeIfAbsent(computer, key -> new TreeMap<>());
        rows.put(id, new Report(id, frame, channel, out));
        if (rows.size() > MAX_ROWS) rows.pollLastEntry();
    }

    /** Publish once after entity ticks so later senders cannot overwrite earlier rows. */
    static void publish(ServerTickEvent.Post event) {
        CURRENT.clear();
        for (var computer : RadioNetworkManager.activeComputers) {
            if (!(computer.getLevel() instanceof ServerLevel level) || level.getServer() != event.getServer()
                    || computer.isRemoved()) continue;
            var rows = REPORTS.get(computer);
            if (reportingEnabled(computer)) {
                computer.getGraph().getVariables().put(LIST, rows == null ? "{\"count\":0}" : encode(rows));
            }
            if (rows != null) CURRENT.put(computer, List.copyOf(rows.values()));
        }
        REPORTS.clear();
    }

    private static String encode(Map<Integer, Report> rows) {
        Map<String, Number> data = new HashMap<>();
        int index = 0;
        for (var entry : rows.entrySet()) {
            if (index == MAX_ROWS) break;
            var row = entry.getValue();
            var frame = row.frame();
            String prefix = index++ + "_";
            data.put(prefix + "id", entry.getKey());
            data.put(prefix + "channel", row.channel());
            data.put(prefix + "age", frame.age());
            data.put(prefix + "x", frame.x());
            data.put(prefix + "y", frame.y());
            data.put(prefix + "z", frame.z());
            data.put(prefix + "pitch", frame.pitch());
            data.put(prefix + "yaw", frame.yaw());
            data.put(prefix + "speed", frame.speed());
            data.put(prefix + "out", row.out());
        }
        data.put("count", index);
        return JSON.toJson(data);
    }

    private RadioLink() {}
}
