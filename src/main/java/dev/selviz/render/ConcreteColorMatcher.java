package dev.selviz.render;

import net.kyori.adventure.text.format.TextColor;

import org.spongepowered.api.block.BlockState;
import org.spongepowered.api.block.BlockTypes;

import java.util.Map;

public class ConcreteColorMatcher {

    // RGB эталонных цветов бетона
    private static final Map<BlockState, int[]> CONCRETE_RGB = Map.ofEntries(
        Map.entry(BlockTypes.WHITE_CONCRETE.get().defaultState(),       new int[]{224, 224, 224}),
        Map.entry(BlockTypes.ORANGE_CONCRETE.get().defaultState(),      new int[]{230, 126, 34}),
        Map.entry(BlockTypes.MAGENTA_CONCRETE.get().defaultState(),     new int[]{199, 78, 189}),
        Map.entry(BlockTypes.LIGHT_BLUE_CONCRETE.get().defaultState(),  new int[]{58, 110, 165}),
        Map.entry(BlockTypes.YELLOW_CONCRETE.get().defaultState(),      new int[]{229, 229, 51}),
        Map.entry(BlockTypes.LIME_CONCRETE.get().defaultState(),        new int[]{128, 199, 31}),
        Map.entry(BlockTypes.PINK_CONCRETE.get().defaultState(),        new int[]{217, 129, 153}),
        Map.entry(BlockTypes.GRAY_CONCRETE.get().defaultState(),        new int[]{76, 76, 76}),
        Map.entry(BlockTypes.LIGHT_GRAY_CONCRETE.get().defaultState(),  new int[]{172, 172, 164}),
        Map.entry(BlockTypes.CYAN_CONCRETE.get().defaultState(),        new int[]{22, 156, 156}),
        Map.entry(BlockTypes.PURPLE_CONCRETE.get().defaultState(),      new int[]{137, 50, 184}),
        Map.entry(BlockTypes.BLUE_CONCRETE.get().defaultState(),        new int[]{60, 68, 164}),
        Map.entry(BlockTypes.BROWN_CONCRETE.get().defaultState(),       new int[]{131, 84, 50}),
        Map.entry(BlockTypes.GREEN_CONCRETE.get().defaultState(),       new int[]{102, 125, 45}),
        Map.entry(BlockTypes.RED_CONCRETE.get().defaultState(),         new int[]{176, 46, 38}),
        Map.entry(BlockTypes.BLACK_CONCRETE.get().defaultState(),       new int[]{26, 28, 28})
    );

    /** Найти наиболее близкий бетон по HEX-цвету */
    public static BlockState findClosestConcrete(String hexColor) {
        TextColor color = TextColor.fromHexString(hexColor);
        if (color == null) throw new IllegalArgumentException("Неверный HEX: " + hexColor);

        double[] targetLab = rgbToLab(color.red(), color.green(), color.blue());

        BlockState closest = null;
        double minDist = Double.MAX_VALUE;

        for (Map.Entry<BlockState, int[]> entry : CONCRETE_RGB.entrySet()) {
            int[] rgb = entry.getValue();
            double[] lab = rgbToLab(rgb[0], rgb[1], rgb[2]);
            double dist = euclideanLab(targetLab, lab);
            if (dist < minDist) {
                minDist = dist;
                closest = entry.getKey();
            }
        }
        return closest;
    }

    // ---------- Преобразование цветов ----------

    private static double[] rgbToLab(int r, int g, int b) {
        // 1. sRGB → линейный RGB
        double rl = srgbToLinear(r / 255.0);
        double gl = srgbToLinear(g / 255.0);
        double bl = srgbToLinear(b / 255.0);

        // 2. линейный RGB → XYZ (D65)
        double x = rl * 0.4124564 + gl * 0.3575761 + bl * 0.1804375;
        double y = rl * 0.2126729 + gl * 0.7151522 + bl * 0.0721750;
        double z = rl * 0.0193339 + gl * 0.1191920 + bl * 0.9503041;

        // 3. XYZ → Lab (эталон белого D65)
        double xn = 0.95047, yn = 1.00000, zn = 1.08883;
        double fx = labF(x / xn);
        double fy = labF(y / yn);
        double fz = labF(z / zn);

        double L = 116 * fy - 16;
        double a = 500 * (fx - fy);
        double bb = 200 * (fy - fz);

        return new double[]{L, a, bb};
    }

    private static double srgbToLinear(double c) {
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static double labF(double t) {
        double delta = 6.0 / 29.0;
        return t > delta * delta * delta
                ? Math.cbrt(t)
                : t / (3 * delta * delta) + 4.0 / 29.0;
    }

    private static double euclideanLab(double[] lab1, double[] lab2) {
        double dL = lab1[0] - lab2[0];
        double da = lab1[1] - lab2[1];
        double db = lab1[2] - lab2[2];
        return Math.sqrt(dL * dL + da * da + db * db);
    }
}