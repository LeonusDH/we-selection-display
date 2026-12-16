package dev.selviz;

import com.google.inject.Inject;
import com.sk89q.worldedit.LocalSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.regions.RegionSelector;
import com.sk89q.worldedit.world.World;

import dev.selviz.config.Config;
import dev.selviz.config.Styles;
import dev.selviz.config.locale.LocaleConfig;
import dev.selviz.geometry.Line;
import dev.selviz.geometry.LineStyleRG;
import dev.selviz.geometry.LineStyleWE;
import dev.selviz.geometry.SelectionShapes;
import dev.selviz.render.ClientDisplays;
import dev.selviz.render.ConcreteColorMatcher;
import dev.selviz.render.LineLook;
import dev.selviz.render.RegionGuardLines;
import dev.selviz.render.SelectionRenderer;

import net.kyori.adventure.text.Component;

import sawfowl.localeapi.api.ConfigTypes;
import sawfowl.localeapi.api.LocalesList;
import sawfowl.localeapi.api.config.ReferencedConfig;
import sawfowl.localeapi.api.services.ConfigurationService;
import sawfowl.localeapi.api.services.LocaleService;
import sawfowl.regionguard.api.RegionAPI;
import sawfowl.regionguard.api.data.config.CuiConfig.Colors;

import org.apache.logging.log4j.Logger;

import org.spongepowered.api.Server;
import org.spongepowered.api.Sponge;
import org.spongepowered.api.block.BlockState;
import org.spongepowered.api.block.BlockTypes;
import org.spongepowered.api.command.Command;
import org.spongepowered.api.command.CommandResult;
import org.spongepowered.api.command.parameter.CommandContext;
import org.spongepowered.api.config.ConfigDir;
import org.spongepowered.api.entity.living.player.server.ServerPlayer;
import org.spongepowered.api.event.Listener;
import org.spongepowered.api.event.entity.ChangeEntityWorldEvent;
import org.spongepowered.api.event.entity.living.player.RespawnPlayerEvent;
import org.spongepowered.api.event.lifecycle.ConstructPluginEvent;
import org.spongepowered.api.event.lifecycle.RegisterCommandEvent;
import org.spongepowered.api.event.lifecycle.StartedEngineEvent;
import org.spongepowered.api.event.lifecycle.StoppingEngineEvent;
import org.spongepowered.api.event.network.ServerSideConnectionEvent;
import org.spongepowered.api.scheduler.ScheduledTask;
import org.spongepowered.api.scheduler.Task;
import org.spongepowered.api.util.Ticks;
import org.spongepowered.api.util.locale.LocaleSource;
import org.spongepowered.api.util.locale.Locales;
import org.spongepowered.plugin.PluginContainer;
import org.spongepowered.plugin.builtin.jvm.Plugin;

import java.lang.invoke.MethodHandles;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Plugin("we_selection_display")
public final class SelectionDisplayPlugin {

    private static SelectionDisplayPlugin INSTANCE;

    public static SelectionDisplayPlugin getInstance() {
        return INSTANCE;
    }

    private final PluginContainer container;
    private final Logger logger;
    private final Map<UUID, List<RegionGuardLines>> regionGuardLines = new HashMap<>();

    private LocalesList<LocaleConfig> locales;
    private ReferencedConfig<Config> config;

    private SelectionRenderer renderer;

    private ScheduledTask task;

    /** Явный выбор игрока командой /selviz. Кого здесь нет — тем действует enabled-by-default. */
    private final Map<UUID, Boolean> choices = new HashMap<>();
    /** Игроки, для которых уже записана ошибка отрисовки: не спамим лог каждые несколько тиков. */
    private final Set<UUID> failing = new HashSet<>();
    private List<?> empty = List.of();

    @Inject
    SelectionDisplayPlugin(final PluginContainer container, final Logger logger, @ConfigDir(sharedRoot = false) Path configDirectory) {
        INSTANCE = this;
        this.container = container;
        this.logger = logger;
        locales = LocaleService.getInstance().createLocales(container, LocaleConfig.class);
        if(!locales.contains(Locales.DEFAULT)) locales.createReferencedTranslation(ConfigTypes.HOCON, Locales.DEFAULT, LocaleConfig.class);
        if(!locales.contains(Locales.RU_RU)) locales.createReferencedTranslation(ConfigTypes.HOCON, Locales.RU_RU, LocaleConfig.createRu());
        config = ConfigurationService.getInstance().createReferencedConfig(container, Config.class).setPath(configDirectory).setName("Config").setType(ConfigTypes.HOCON).build();
    }

    // ------------------------------------------------------------------ жизненный цикл

    @Listener
    public void onConstruct(final ConstructPluginEvent event) {
        if(Sponge.pluginManager().plugin("regionguard").isPresent()) Sponge.eventManager().registerListeners(container, new RegionGuardListener(this), MethodHandles.lookup());
    }

    @Listener
    public void onServerStarted(final StartedEngineEvent<Server> event) {
        // Блоки разбираем здесь: на этапе конструирования реестры ещё не готовы.
        this.renderer = Sponge.pluginManager().plugin("regionguard").isPresent() ? new SelectionRenderer(getSettings(), this.parseLooks(), this.parseLooksRG()) : new SelectionRenderer(getSettings(), this.parseLooks());
        if (!ClientDisplays.glowColorSupported()) {
            this.logger.warn("Glow color override is not available on this Minecraft version, glow outlines will be white");
        }
        this.restartTask();
    }

    @Listener
    public void onServerStopping(final StoppingEngineEvent<Server> event) {
        if (this.task != null) {
            this.task.cancel();
            this.task = null;
        }
        if (this.renderer != null) {
            this.renderer.hideAll();
        }
    }

    // При выходе и смене мира клиент сам выбрасывает все сущности —
    // просто забываем, что отправляли, и при следующем обновлении шлём заново.

    @Listener
    public void onLeave(final ServerSideConnectionEvent.Leave event) {
        this.forget(event.player().uniqueId());
        this.failing.remove(event.player().uniqueId());
    }

    @Listener
    public void onChangeWorld(final ChangeEntityWorldEvent.Post event) {
        if (event.entity() instanceof ServerPlayer player) {
            this.forget(player.uniqueId());
        }
    }

    @Listener
    public void onRespawn(final RespawnPlayerEvent.Post event) {
        // При респауне в том же мире клиент сохраняет свои сущности. Если забыть их здесь,
        // следующее обновление нарисует копии, а старые линии останутся висеть навсегда.
        if (!event.originalWorld().key().equals(event.destinationWorld().key())) {
            this.forget(event.entity().uniqueId());
        }
    }

    public void updateRegionGuardLines(ServerPlayer player, RegionGuardLines lines) {
        if(!regionGuardLines.containsKey(player.uniqueId())) regionGuardLines.put(player.uniqueId(), new ArrayList<>());
        if(regionGuardLines.get(player.uniqueId()).stream().anyMatch(l -> l.isComparable(lines) && l.getLines().equals(lines.getLines()) && l.isDrag() == lines.isDrag() && l.isTemp() == lines.isTemp() && java.util.Objects.equals(l.getRegion(), lines.getRegion()))) return;
        regionGuardLines.get(player.uniqueId()).removeIf(l -> hide(player, l, lines, l.isComparable(lines)));
        regionGuardLines.get(player.uniqueId()).add(lines);
    }

    public void clearRegionGuardLines(ServerPlayer player) {
        clearRegionGuardLines(player.uniqueId());
    }

    public void clearRegionGuardLines(UUID player) {
        if(regionGuardLines.containsKey(player)) regionGuardLines.remove(player);
    }

    public Config getSettings() {
        return config.get();
    }

    public SelectionRenderer getRenderer() {
        return renderer;
    }

    public void forget(final UUID player) {
        if (this.renderer != null) {
            this.renderer.forget(player);
        }
    }

    private boolean hide(ServerPlayer player, RegionGuardLines inMap, RegionGuardLines newList, boolean comparable) {
        if(comparable) this.renderer.hide(player, inMap);
        return comparable;
    }

    public LocalesList<LocaleConfig> getLocales() {
        return locales;
    }

    // ------------------------------------------------------------------ основной цикл

    private void restartTask() {
        if (this.task != null) {
            this.task.cancel();
        }
        this.task = Sponge.asyncScheduler().submit(Task.builder()
            .plugin(this.container)
            .interval(Ticks.of(getSettings().updateIntervalTicks))
            .execute(this::tick)
            .build());
    }

    private void tick() {
        for (final ServerPlayer player : Sponge.server().onlinePlayers()) {
            try {
                this.update(player);
                this.failing.remove(player.uniqueId());
            } catch (final Exception e) {
                // Одна ошибка не должна ронять задачу для всех.
                if (this.failing.add(player.uniqueId())) {
                    this.logger.warn("Failed to draw selection for {}", player.name(), e);
                }
                try {
                    this.renderer.hide(player);
                } catch (final Exception ignored) {
                    this.renderer.forget(player.uniqueId());
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void update(final ServerPlayer player) {
        update(player, this.isEnabledFor(player.uniqueId()) ? this.selectionLines(player) : (List<Line>) empty, regionGuardLines.containsKey(player.uniqueId()) ? regionGuardLines.get(player.uniqueId()) : (List<RegionGuardLines>) empty);
    }

    private void update(ServerPlayer player, List<Line> weLines, List<RegionGuardLines> rgLines) {
        if(weLines.isEmpty()) {
            if(rgLines.isEmpty()) {
                this.renderer.hide(player);
                return;
            } else {
                this.renderer.showRegionGuard(player, rgLines.stream().flatMap(RegionGuardLines::stream).toList());
            }
        } else {
            this.renderer.show(player, weLines);
            if(!rgLines.isEmpty()) {
                this.renderer.showRegionGuard(player, rgLines.stream().flatMap(RegionGuardLines::stream).toList());
            }
        }
    }

    /**
     * Рёбра выделения игрока в его текущем мире. Пустой список — рисовать нечего.
     *
     * <p>Достаточно worldedit-core: сессия ищется по UUID игрока, без SpongeAdapter.</p>
     */
    private List<Line> selectionLines(final ServerPlayer player) {
        final LocalSession session = WorldEdit.getInstance().getSessionManager()
            .getIfPresent(new SessionLookup(player.uniqueId(), player.name()));
        if (session == null) {
            return List.of();
        }
        final World selectionWorld = session.getSelectionWorld();
        // В WorldEdit для Sponge имя мира — его ключ, например "minecraft:overworld".
        if (selectionWorld == null || !selectionWorld.getName().equals(player.world().key().asString())) {
            return List.of();
        }
        // Передаём тот же мир, что у селектора: иначе getRegionSelector() сбросит выделение.
        final RegionSelector selector = session.getRegionSelector(selectionWorld);
        return SelectionShapes.of(selector, getSettings().curveSegments);
    }

    private boolean isEnabledFor(final UUID player) {
        return this.choices.getOrDefault(player, getSettings().enabledByDefault);
    }

    private Map<LineStyleWE, LineLook> parseLooks() {
        final Styles defaultBlocks = Styles.defaultBlocks();
        final Styles defaultGlow = Styles.defaultGlowColors();
        final Map<LineStyleWE, LineLook> result = new EnumMap<>(LineStyleWE.class);
        for (final LineStyleWE style : LineStyleWE.values()) {
            result.put(style, new LineLook(
                this.parseBlock(style, getSettings().blocks.get(style), defaultBlocks.get(style)),
                this.parseColor(style, getSettings().glowColors.get(style), defaultGlow.get(style))));
        }
        return result;
    }

    private Map<LineStyleRG, LineLook> parseLooksRG() {
        final Styles defaultGlow = Styles.defaultGlowColors();
        Colors admin = RegionAPI.getInstance().getWorldEditCUIAPI().getCuiConfig().getAdminColors();
        final Map<LineStyleRG, LineLook> result = new EnumMap<>(LineStyleRG.class);
        
        result.put(LineStyleRG.ADMIN_FIRST, new LineLook(
            ConcreteColorMatcher.findClosestConcrete(admin.getFirstPosition()),
            this.parseColor(LineStyleRG.ADMIN_FIRST, admin.getFirstPosition(), defaultGlow.get(LineStyleWE.PRIMARY)))
        );
        result.put(LineStyleRG.ADMIN_SECOND, new LineLook(
            ConcreteColorMatcher.findClosestConcrete(admin.getSecondPosition()),
            this.parseColor(LineStyleRG.ADMIN_SECOND, admin.getSecondPosition(), defaultGlow.get(LineStyleWE.SECONDARY)))
        );
        result.put(LineStyleRG.ADMIN_GRID, new LineLook(
            ConcreteColorMatcher.findClosestConcrete(admin.getGrid()),
            this.parseColor(LineStyleRG.ADMIN_GRID, admin.getGrid(), defaultGlow.get(LineStyleWE.CUBOID)))
        );
        result.put(LineStyleRG.ADMIN_EDGE, new LineLook(
            ConcreteColorMatcher.findClosestConcrete(admin.getEdge()),
            this.parseColor(LineStyleRG.ADMIN_EDGE, admin.getEdge(), defaultGlow.get(LineStyleWE.CUBOID)))
        );

        Colors claim = RegionAPI.getInstance().getWorldEditCUIAPI().getCuiConfig().getClaimColors();
        result.put(LineStyleRG.CLAIM_FIRST, new LineLook(
            ConcreteColorMatcher.findClosestConcrete(claim.getFirstPosition()),
            this.parseColor(LineStyleRG.CLAIM_FIRST, claim.getFirstPosition(), defaultGlow.get(LineStyleWE.PRIMARY)))
        );
        result.put(LineStyleRG.CLAIM_SECOND, new LineLook(
            ConcreteColorMatcher.findClosestConcrete(claim.getSecondPosition()),
            this.parseColor(LineStyleRG.CLAIM_SECOND, claim.getSecondPosition(), defaultGlow.get(LineStyleWE.SECONDARY)))
        );
        result.put(LineStyleRG.CLAIM_GRID, new LineLook(
            ConcreteColorMatcher.findClosestConcrete(claim.getGrid()),
            this.parseColor(LineStyleRG.CLAIM_GRID, claim.getGrid(), defaultGlow.get(LineStyleWE.CUBOID)))
        );
        result.put(LineStyleRG.CLAIM_EDGE, new LineLook(
            ConcreteColorMatcher.findClosestConcrete(claim.getEdge()),
            this.parseColor(LineStyleRG.CLAIM_EDGE, claim.getEdge(), defaultGlow.get(LineStyleWE.CUBOID)))
        );

        Colors arena = RegionAPI.getInstance().getWorldEditCUIAPI().getCuiConfig().getArenaColors();
        result.put(LineStyleRG.ARENA_FIRST, new LineLook(
            ConcreteColorMatcher.findClosestConcrete(arena.getFirstPosition()),
            this.parseColor(LineStyleRG.ARENA_FIRST, arena.getFirstPosition(), defaultGlow.get(LineStyleWE.PRIMARY)))
        );
        result.put(LineStyleRG.ARENA_SECOND, new LineLook(
            ConcreteColorMatcher.findClosestConcrete(arena.getSecondPosition()),
            this.parseColor(LineStyleRG.ARENA_SECOND, arena.getSecondPosition(), defaultGlow.get(LineStyleWE.SECONDARY)))
        );
        result.put(LineStyleRG.ARENA_GRID, new LineLook(
            ConcreteColorMatcher.findClosestConcrete(arena.getGrid()),
            this.parseColor(LineStyleRG.ARENA_GRID, arena.getGrid(), defaultGlow.get(LineStyleWE.CUBOID)))
        );
        result.put(LineStyleRG.ARENA_EDGE, new LineLook(
            ConcreteColorMatcher.findClosestConcrete(arena.getEdge()),
            this.parseColor(LineStyleRG.ARENA_EDGE, arena.getEdge(), defaultGlow.get(LineStyleWE.CUBOID)))
        );

        Colors subdivision = RegionAPI.getInstance().getWorldEditCUIAPI().getCuiConfig().getSubdivisionColors();
        result.put(LineStyleRG.SUBDIVISION_FIRST, new LineLook(
            ConcreteColorMatcher.findClosestConcrete(subdivision.getFirstPosition()),
            this.parseColor(LineStyleRG.SUBDIVISION_FIRST, subdivision.getFirstPosition(), defaultGlow.get(LineStyleWE.PRIMARY)))
        );
        result.put(LineStyleRG.SUBDIVISION_SECOND, new LineLook(
            ConcreteColorMatcher.findClosestConcrete(subdivision.getSecondPosition()),
            this.parseColor(LineStyleRG.SUBDIVISION_SECOND, subdivision.getSecondPosition(), defaultGlow.get(LineStyleWE.SECONDARY)))
        );
        result.put(LineStyleRG.SUBDIVISION_GRID, new LineLook(
            ConcreteColorMatcher.findClosestConcrete(subdivision.getGrid()),
            this.parseColor(LineStyleRG.SUBDIVISION_GRID, subdivision.getGrid(), defaultGlow.get(LineStyleWE.CUBOID)))
        );
        result.put(LineStyleRG.SUBDIVISION_EDGE, new LineLook(
            ConcreteColorMatcher.findClosestConcrete(subdivision.getEdge()),
            this.parseColor(LineStyleRG.SUBDIVISION_EDGE, subdivision.getEdge(), defaultGlow.get(LineStyleWE.CUBOID)))
        );

        Colors drag = RegionAPI.getInstance().getWorldEditCUIAPI().getCuiConfig().getDragColors();
        result.put(LineStyleRG.DRAG_FIRST, new LineLook(
            ConcreteColorMatcher.findClosestConcrete(drag.getFirstPosition()),
            this.parseColor(LineStyleRG.DRAG_FIRST, drag.getFirstPosition(), defaultGlow.get(LineStyleWE.PRIMARY)))
        );
        result.put(LineStyleRG.DRAG_SECOND, new LineLook(
            ConcreteColorMatcher.findClosestConcrete(drag.getSecondPosition()),
            this.parseColor(LineStyleRG.DRAG_SECOND, drag.getSecondPosition(), defaultGlow.get(LineStyleWE.SECONDARY)))
        );
        result.put(LineStyleRG.DRAG_GRID, new LineLook(
            ConcreteColorMatcher.findClosestConcrete(drag.getGrid()),
            this.parseColor(LineStyleRG.DRAG_GRID, drag.getGrid(), defaultGlow.get(LineStyleWE.CUBOID)))
        );
        result.put(LineStyleRG.DRAG_EDGE, new LineLook(
            ConcreteColorMatcher.findClosestConcrete(admin.getEdge()),
            this.parseColor(LineStyleRG.DRAG_EDGE, drag.getEdge(), defaultGlow.get(LineStyleWE.CUBOID)))
        );

        Colors temp = RegionAPI.getInstance().getWorldEditCUIAPI().getCuiConfig().getTempColors();
        result.put(LineStyleRG.TEMP_FIRST, new LineLook(
            ConcreteColorMatcher.findClosestConcrete(temp.getFirstPosition()),
            this.parseColor(LineStyleRG.TEMP_FIRST, temp.getFirstPosition(), defaultGlow.get(LineStyleWE.PRIMARY)))
        );
        result.put(LineStyleRG.TEMP_SECOND, new LineLook(
            ConcreteColorMatcher.findClosestConcrete(temp.getSecondPosition()),
            this.parseColor(LineStyleRG.TEMP_SECOND, temp.getSecondPosition(), defaultGlow.get(LineStyleWE.SECONDARY)))
        );
        result.put(LineStyleRG.TEMP_GRID, new LineLook(
            ConcreteColorMatcher.findClosestConcrete(temp.getGrid()),
            this.parseColor(LineStyleRG.TEMP_GRID, temp.getGrid(), defaultGlow.get(LineStyleWE.CUBOID)))
        );
        result.put(LineStyleRG.TEMP_EDGE, new LineLook(
            ConcreteColorMatcher.findClosestConcrete(temp.getEdge()),
            this.parseColor(LineStyleRG.TEMP_EDGE, temp.getEdge(), defaultGlow.get(LineStyleWE.CUBOID)))
        );
        return result;
    }

    private BlockState parseBlock(final LineStyleWE style, final String id, final String fallback) {
        if (id != null) {
            try {
                return BlockState.fromString(id);
            } catch (final RuntimeException e) {
                this.logger.warn("Unknown block '{}' for {} lines, using {}", id, style, fallback);
            }
        }
        try {
            return BlockState.fromString(fallback);
        } catch (final RuntimeException e) {
            return BlockTypes.WHITE_CONCRETE.get().defaultState();
        }
    }

    private int parseColor(final LineStyleWE style, final String hex, final String fallback) {
        final String value = hex == null ? fallback : hex.trim();
        try {
            final String digits = value.startsWith("#") ? value.substring(1) : value;
            if (digits.length() == 6) {
                return Integer.parseInt(digits, 16);
            }
        } catch (final NumberFormatException ignored) {
            // ниже
        }
        this.logger.warn("Invalid glow color '{}' for {} lines, using {}", value, style, fallback);
        return Integer.parseInt(fallback, 16);
    }

    private int parseColor(final LineStyleRG style, final String hex, final String fallback) {
        final String value = hex == null ? fallback : hex.trim();
        try {
            final String digits = value.startsWith("#") ? value.substring(1) : value;
            if (digits.length() == 6) {
                return Integer.parseInt(digits, 16);
            }
        } catch (final NumberFormatException ignored) {
            // ниже
        }
        this.logger.warn("Invalid glow color '{}' for {} lines, using {}", value, style, fallback);
        return Integer.parseInt(fallback, 16);
    }

    // ------------------------------------------------------------------ команды

    @Listener
    public void onRegisterCommands(final RegisterCommandEvent<Command.Parameterized> event) {
        final Command.Parameterized on = Command.builder()
            .shortDescription(Component.text("Show WorldEdit selection"))
            .executor(ctx -> this.setFor(ctx, true))
            .build();
        final Command.Parameterized off = Command.builder()
            .shortDescription(Component.text("Hide WorldEdit selection"))
            .executor(ctx -> this.setFor(ctx, false))
            .build();
        final Command.Parameterized reload = Command.builder()
            .shortDescription(Component.text("Reread the config"))
            .permission("we-selection-display.reload")
            .executor(ctx -> {
                config.load();
                if (this.renderer != null) {
                    this.renderer.apply(this.getSettings(), this.parseLooks());
                    this.restartTask();
                }
                ctx.cause().audience().sendMessage(getLocales().getAsReferenced(ctx.cause().audience() instanceof LocaleSource source ? source.locale() : Locale.getDefault()).getCommandMessages().getReload());
                return CommandResult.success();
            })
            .build();

        event.register(this.container, Command.builder()
            .shortDescription(Component.text("Enable/disable the WorldEdit highlight display"))
            .executor(ctx -> this.setFor(ctx, null))
            .addChild(on, "on")
            .addChild(off, "off")
            .addChild(reload, "reload")
            .build(), "selviz", "wesel");
    }

    /** @param enabled {@code null} — переключить */
    private CommandResult setFor(final CommandContext ctx, final Boolean enabled) {
        if (!(ctx.cause().root() instanceof ServerPlayer player)) {
            return CommandResult.error(getLocales().getAsReferenced(ctx.cause().audience() instanceof LocaleSource source ? source.locale() : Locale.getDefault()).getCommandMessages().getOnlyPlayer());
        }
        final boolean value = enabled != null ? enabled : !this.isEnabledFor(player.uniqueId());
        this.choices.put(player.uniqueId(), value);
        if (!value && this.renderer != null) {
            this.renderer.hide(player);
        }
        player.sendMessage(getLocales().getAsReferenced(player).getCommandMessages().getStatus(value));
        return CommandResult.success();
    }
}
