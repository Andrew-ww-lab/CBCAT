package com.cbcatfix.audit;

import com.cbcatfix.rocket.RadarTraverseContext;
import java.lang.reflect.Method;

/** Loaded only in the optional runtime; validates the installed Radars algorithm after weaving. */
final class OptionalTraverseChecks {
    static int run() throws Exception {
        Class.forName("com.happysg.radar.block.controller.pitch.CannonMountPitch");
        Class.forName("com.happysg.radar.block.controller.yaw.CannonMountYaw");
        Class.forName("com.happysg.radar.block.behavior.networks.WeaponFiringControl");
        Class<?> motion;
        try {
            motion = Class.forName("com.happysg.radar.compat.cbc.DirectCbcMountMotion");
        } catch (ClassNotFoundException missingLegacyApi) {
            System.out.println("CBCAT RADARS TRAVERSE: controller classes loaded; legacy motion API absent");
            return 3;
        }
        Method speed = motion.getMethod("maxSpeedForRpm", double.class);
        close(number(speed, null, 120d), 5, "ordinary cap");
        try {
            RadarTraverseContext.MULTIPLIER.set(1.5);
            close(number(speed, null, 120), 7.5, "Traverse cap");
            close(number(speed, null, 12), 1, "low RPM remains native");
            close(number(speed, null, 0), 0, "no drive");
            var state = Class.forName(motion.getName() + "$State").getConstructor().newInstance();
            Method step = state.getClass().getMethod("nextStep", double.class, double.class);
            for (int i = 1; i <= 20; i++) close(number(step, state, 180, 120), Math.min(i * .5, 7.5), "native acceleration and capped speed");
            close(number(step, state, .1, 120), .1, "no target overshoot");
            close(number(step, state, 180, 0), 0, "drive loss stops");
        } finally { RadarTraverseContext.MULTIPLIER.set(1.0); }
        close(number(speed, null, 120), 5, "scope restored");
        System.out.println("CBCAT RADARS TRAVERSE: 27 assertions passed; both controller mixins loaded");
        return 27;
    }
    private static double number(Method method, Object receiver, double first, double... second) throws ReflectiveOperationException {
        return (double) (second.length == 0 ? method.invoke(receiver, first) : method.invoke(receiver, first, second[0]));
    }

    private static void close(double actual, double expected, String label) {
        if (Math.abs(actual - expected) > 1e-8) throw new AssertionError(label + ": " + actual);
    }
}
