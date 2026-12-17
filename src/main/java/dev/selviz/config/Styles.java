package dev.selviz.config;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import dev.selviz.geometry.LineStyleWE;

@ConfigSerializable
public class Styles {
    @Setting("Primary")
    public String primary;
    @Setting("Secondary")
    public String secondary;
    @Setting("Cuboid")
    public String cuboid;
    @Setting("Polygon")
    public String polygon;
    @Setting("Cylinder")
    public String cylinder;
    @Setting("Ellipsoid")
    public String ellipsoid;
    @Setting("Convex")
    public String convex;
    @Setting("Other")
    public String other;

    public static Styles defaultBlocks() {
        return Styles.of("minecraft:red_concrete", "minecraft:blue_concrete", "minecraft:lime_concrete",
            "minecraft:yellow_concrete", "minecraft:orange_concrete", "minecraft:magenta_concrete",
            "minecraft:cyan_concrete", "minecraft:white_concrete");
    }

    /** Цвета красителей Minecraft — совпадают с бетоном выше. */
    public static Styles defaultGlowColors() {
        return Styles.of("B02E26", "3C44AA", "80C71F", "FED83D", "F9801D", "C74EBD", "169C9C", "F9FFFE");
    }

    private static Styles of(final String primary, final String secondary, final String cuboid, final String polygon,
                             final String cylinder, final String ellipsoid, final String convex, final String other) {
        final Styles s = new Styles();
        s.primary = primary;
        s.secondary = secondary;
        s.cuboid = cuboid;
        s.polygon = polygon;
        s.cylinder = cylinder;
        s.ellipsoid = ellipsoid;
        s.convex = convex;
        s.other = other;
        return s;
    }

    /** @return значение для типа или {@code null}, если в конфиге его нет */
    public String get(final LineStyleWE style) {
        return switch (style) {
            case PRIMARY -> this.primary;
            case SECONDARY -> this.secondary;
            case CUBOID -> this.cuboid;
            case POLYGON -> this.polygon;
            case CYLINDER -> this.cylinder;
            case ELLIPSOID -> this.ellipsoid;
            case CONVEX -> this.convex;
            case OTHER -> this.other;
        };
    }
}
