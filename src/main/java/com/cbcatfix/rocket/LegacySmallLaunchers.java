package com.cbcatfix.rocket;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;

import java.util.regex.Pattern;

/** Keep registry entries for saves, while removing the superseded production choices. */
public final class LegacySmallLaunchers {
    private static final Pattern OLD_POD = Pattern.compile(
        "(?:unbored_)?(?:bronze|cast_iron)_rocket_pod_(?:rail|breech)");

    private LegacySmallLaunchers() {}

    public static boolean isLegacy(ItemStack stack) {
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return isFrozenRail(id) || id.getNamespace().equals("cbc_at")
            && OLD_POD.matcher(id.getPath()).matches();
    }

    public static boolean isFrozenRail(ItemStack stack) {
        return isFrozenRail(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    private static boolean isFrozenRail(ResourceLocation id) {
        return switch (id.getNamespace()) {
            case "cbc_at" -> id.getPath().equals("wrought_iron_medium_rocket_rail")
                || id.getPath().equals("wrought_iron_medium_rocket_rail_breech");
            case "cbcatfix" -> id.getPath().equals("big_rocket_rail") || id.getPath().equals("big_rocket_rail_breech");
            default -> false;
        };
    }
}
