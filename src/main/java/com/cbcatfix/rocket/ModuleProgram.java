package com.cbcatfix.rocket;

import com.radiologistics.create.node.nodes.JavaLikeScriptInterpreter;
import java.util.HashMap;
import java.util.Map;

/** One instance per game entity. Only numbers go into the Radiologistics interpreter. */
final class ModuleProgram {
    private final JavaLikeScriptInterpreter.Stmt script;
    private final Map<String, Object> variables = new HashMap<>();

    ModuleProgram(String source) {
        script = JavaLikeScriptInterpreter.parse(ModuleScript.errorLine(source) == 0 ? source : "");
        variables.put("none", 0.0);
        for (var direction : ModuleRadio.Command.values()) {
            variables.put(direction.message, (double) direction.ordinal() + 1);
        }
    }

    record Frame(int age, double x, double y, double z, double pitch, double yaw, double speed,
                 boolean connected, int input, double value) {}

    record Result(int command, double memory, double out) {}

    Result run(Frame frame, double memory) {
        variables.put("age", (double) frame.age());
        variables.put("x", frame.x());
        variables.put("y", frame.y());
        variables.put("z", frame.z());
        variables.put("pitch", frame.pitch());
        variables.put("yaw", frame.yaw());
        variables.put("speed", frame.speed());
        variables.put("connected", frame.connected() ? 1.0 : 0.0);
        variables.put("input", (double) frame.input());
        variables.put("value", frame.value());
        variables.put("memory", memory);
        variables.put("command", 0.0);
        variables.put("out", 0.0);
        script.execute(variables);
        double command = number("command");
        int choice = command == Math.rint(command) && command >= 1 && command <= 4 ? (int) command : 0;
        return new Result(choice, number("memory"), number("out"));
    }

    private double number(String key) {
        Object result = variables.get(key);
        if (result instanceof Boolean flag) return flag ? 1 : 0;
        return result instanceof Number n && Double.isFinite(n.doubleValue()) ? n.doubleValue() : 0;
    }
}
