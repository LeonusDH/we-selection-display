package dev.selviz.config.locale;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@ConfigSerializable
public class ConfigComments {

    public static ConfigComments createRu() {
        ConfigComments comments = new ConfigComments();
        comments.updateIntervalTicks = "Как часто (в тиках) проверять выделения игроков. 20 тиков = 1 секунда. От 1 до 200.";
        comments.lineThickness = "Толщина линий в блоках. От 0.005 до 1.";
        comments.renderRadius = "Рисовать только куски линий не дальше этого расстояния от игрока (в блоках).\nАвтоматически урезается до дальности прорисовки игрока. От 8 до 512.";
        comments.segmentLength = "Длинные рёбра режутся на куски такой длины, каждый кусок — отдельная сущность. От 1 до 256.";
        comments.maxEntitiesPerPlayer = "Верхний предел сущностей на одного игрока. Сверх него ближние куски важнее дальних. От 1 до 4096.";
        comments.curveSegments = "На сколько отрезков разбивать окружности цилиндра и эллипсоида. От 8 до 256.";
        comments.glow = "Подсветка (glowing): контур виден сквозь блоки, как в WorldEditCUI.";
        comments.fullBright = "Не затенять линии: всегда рисовать их с освещением 15.";
        comments.viewRange = "Множитель дальности прорисовки display-сущности (1.0 = 64 блока). От 0.1 до 16.";
        comments.enabledByDefault = "Показывать выделение игрокам, пока они сами не выключат его командой /selviz off.";
        comments.blocks = "Каким блоком рисовать каждый тип линий. Подойдёт любой блок, можно с состоянием, например minecraft:oak_log[axis=x].\nТолько для WorldEdit. RegionGuard самостоятельно предоставляет настройки для отрисовки.";
        comments.glowColors = "Цвет подсветки для каждого типа линий, RRGGBB. Без него подсветка у всех линий белая.\nТолько для WorldEdit. RegionGuard самостоятельно предоставляет настройки для отрисовки.";
        return comments;
    }

    public ConfigComments() {}

    @Setting("update-interval-ticks")
    private String updateIntervalTicks = "How often (in ticks) to check player selections. 20 ticks = 1 second. From 1 to 200.";

    @Setting("line-thickness")
    private String lineThickness = "The thickness of the lines in the blocks. From 0.005 to 1.";

    @Setting("render-radius")
    private String renderRadius = "Draw only segments of lines no farther than this distance from the player (in blocks).\nAutomatically clipped to the player’s draw distance. From 8 to 512.";

    @Setting("segment-length")
    private String segmentLength = "Long ribs are cut into pieces of that length; each piece is a separate entity. From 1 to 256.";

    @Setting("max-entities-per-player")
    private String maxEntitiesPerPlayer = "The upper limit of entities per player. Beyond it, nearby pieces are more important than distant ones. From 1 to 4096.";

    @Setting("curve-segments")
    private String curveSegments = "How many segments to divide the circles of the cylinder and ellipsoid into. From 8 to 256.";

    @Setting("glow")
    private String glow = "Glowing: the outline is visible through the blocks, as in WorldEditCUI.";

    @Setting("full-bright")
    private String fullBright = "Do not shade the lines: always draw them with lighting.";

    @Setting("view-range")
    private String viewRange = "The display entity draw distance multiplier (1.0 = 64 blocks). From 0.1 to 16.";

    @Setting("enabled-by-default")
    private String enabledByDefault = "Show the selection to players until they turn it off themselves using the /selviz off command.";

    @Setting("blocks")
    private String blocks = "Which block to use to draw each type of line. Any block will do, it can even have a state, for example, minecraft:oak_log[axis=x].\nOnly for WorldEdit. RegionGuard provides the rendering settings on its own.";

    @Setting("glow-colors")
    private String glowColors = "The backlight color for each line type, RRGGBB. Without it, the backlight for all lines is white.\nOnly for WorldEdit. RegionGuard provides the rendering settings on its own.";

}
