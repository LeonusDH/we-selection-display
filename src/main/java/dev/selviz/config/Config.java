package dev.selviz.config;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import sawfowl.localeapi.api.LocalisedComment;

import java.util.ArrayList;
import java.util.List;

/**
 * Настройки плагина, файл config/we_selection_display/we_selection_display.conf.
 */
@ConfigSerializable
public class Config {

    @Setting("update-interval-ticks")
    @LocalisedComment(plugin = "we_selection_display", path = {"ConfigComments", "update-interval-ticks"})
    public int updateIntervalTicks = 4;

    @Setting("line-thickness")
    @LocalisedComment(plugin = "we_selection_display", path = {"ConfigComments", "line-thickness"})
    public double lineThickness = 0.05;

    @Setting("render-radius")
    @LocalisedComment(plugin = "we_selection_display", path = {"ConfigComments", "render-radius"})
    public double renderRadius = 96;

    @Setting("segment-length")
    @LocalisedComment(plugin = "we_selection_display", path = {"ConfigComments", "segment-length"})
    public double segmentLength = 16;

    @Setting("max-entities-per-player")
    @LocalisedComment(plugin = "we_selection_display", path = {"ConfigComments", "max-entities-per-player"})
    public int maxEntitiesPerPlayer = 512;

    @Setting("curve-segments")
    @LocalisedComment(plugin = "we_selection_display", path = {"ConfigComments", "curve-segments"})
    public int curveSegments = 48;

    @Setting("glow")
    @LocalisedComment(plugin = "we_selection_display", path = {"ConfigComments", "glow"})
    public boolean glow = true;

    @Setting("full-bright")
    @LocalisedComment(plugin = "we_selection_display", path = {"ConfigComments", "full-bright"})
    public boolean fullBright = true;

    @Setting("view-range")
    @LocalisedComment(plugin = "we_selection_display", path = {"ConfigComments", "view-range"})
    public double viewRange = 2.0;

    @Setting("enabled-by-default")
    @LocalisedComment(plugin = "we_selection_display", path = {"ConfigComments", "enabled-by-default"})
    public boolean enabledByDefault = true;

    @Setting("blocks")
    @LocalisedComment(plugin = "we_selection_display", path = {"ConfigComments", "blocks"})
    public Styles blocks = Styles.defaultBlocks();

    @Setting("glow-colors")
    @LocalisedComment(plugin = "we_selection_display", path = {"ConfigComments", "glow-colors"})
    public Styles glowColors = Styles.defaultGlowColors();

    /**
     * Приводит значения в допустимые пределы: кривой конфиг не должен ни ронять
     * сервер (нулевая длина куска — бесконечная нарезка), ни слать мусор клиенту.
     *
     * @return что пришлось исправить, для предупреждения в лог
     */
    public List<String> sanitize() {
        final List<String> fixed = new ArrayList<>();
        this.updateIntervalTicks = clamp("update-interval-ticks", this.updateIntervalTicks, 1, 200, fixed);
        this.lineThickness = clamp("line-thickness", this.lineThickness, 0.005, 1, fixed);
        this.renderRadius = clamp("render-radius", this.renderRadius, 8, 512, fixed);
        this.segmentLength = clamp("segment-length", this.segmentLength, 1, 256, fixed);
        this.maxEntitiesPerPlayer = clamp("max-entities-per-player", this.maxEntitiesPerPlayer, 1, 4096, fixed);
        this.curveSegments = clamp("curve-segments", this.curveSegments, 8, 256, fixed);
        this.viewRange = clamp("view-range", this.viewRange, 0.1, 16, fixed);
        if (this.blocks == null) {
            this.blocks = Styles.defaultBlocks();
            fixed.add("blocks");
        }
        if (this.glowColors == null) {
            this.glowColors = Styles.defaultGlowColors();
            fixed.add("glow-colors");
        }
        return fixed;
    }

    private static int clamp(final String name, final int value, final int min, final int max, final List<String> fixed) {
        final int result = Math.max(min, Math.min(max, value));
        if (result != value) {
            fixed.add(name);
        }
        return result;
    }

    private static double clamp(final String name, final double value, final double min, final double max, final List<String> fixed) {
        // NaN не проходит ни одно сравнение, поэтому проверяем его отдельно.
        final double result = Double.isNaN(value) ? min : Math.max(min, Math.min(max, value));
        if (Double.compare(result, value) != 0) {
            fixed.add(name);
        }
        return result;
    }
}
