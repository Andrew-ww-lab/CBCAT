package com.cbcatfix.rocket;

import com.radiologistics.create.radio.RadioNetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

final class ModuleRadio {
    static final int SILENT = 0, JAMMED = 1, OTHER = 2, FIRST_COMMAND = 3;

    static int receive(Level level, BlockPos pos, int channel) {
        if (!ModList.get().isLoaded("radiologistics")) return SILENT;
        return Receiver.read(level, pos, Integer.toString(channel));
    }

    enum Command {
        UP, DOWN, RIGHT, LEFT;

        private static final Command[] COMMANDS = values();
        final String message = name().toLowerCase(java.util.Locale.ROOT);

        // Use Minecraft's view-relative directions. CBCAT stores both rotation angles
        // with the opposite sign to Vec3.directionFromRotation.
        Vec3 direction(float bodyPitch, float bodyYaw) {
            return switch (this) {
                case UP -> Vec3.directionFromRotation(-bodyPitch - 90, -bodyYaw);
                case DOWN -> Vec3.directionFromRotation(-bodyPitch + 90, -bodyYaw);
                case RIGHT -> Vec3.directionFromRotation(0, -bodyYaw + 90);
                case LEFT -> Vec3.directionFromRotation(0, -bodyYaw - 90);
            };
        }
    }

    static Command command(int status) {
        int index = status - FIRST_COMMAND;
        return index >= 0 && index < Command.COMMANDS.length ? Command.COMMANDS[index] : null;
    }

    private static final class Receiver {
        static int read(Level level, BlockPos pos, String channel) {
            String signal = RadioNetworkManager.getSignal(level, pos, channel);
            if (signal == null || signal.isBlank()) {
                return RadioNetworkManager.isChannelJammedAt(level, pos, channel) ? JAMMED : SILENT;
            }
            String message = signal.strip();
            for (Command command : Command.COMMANDS) {
                if (command.message.equalsIgnoreCase(message)) return FIRST_COMMAND + command.ordinal();
            }
            return OTHER;
        }
    }

    private ModuleRadio() {}
}
