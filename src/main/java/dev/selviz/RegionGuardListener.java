package dev.selviz;

import org.spongepowered.api.event.Listener;

import dev.selviz.geometry.SelectionShapes;
import dev.selviz.render.RegionGuardLines;
import sawfowl.regionguard.api.events.WorldEditCUIEvent;

public class RegionGuardListener {

    //private static final RegionAPI API = RegionAPI.getInstance();
    private final SelectionDisplayPlugin plugin;
    public RegionGuardListener(SelectionDisplayPlugin plugin) {
        this.plugin = plugin;
    }

    @Listener
    public void onClear(WorldEditCUIEvent.Clear event) {
        plugin.clearRegionGuardLines(event.getPlayer());
    }

    @Listener
    public void onCuboid(WorldEditCUIEvent.SelectCuboid event) {
        plugin.updateRegionGuardLines(
            event.getPlayer(),
            new RegionGuardLines(
                SelectionShapes.of(
                    event.getCuboid(),
                    event.isTempRegion(),
                    event.isDrag(),
                    event.getRegion()),
                event.isDrag(),
                event.isTempRegion(),
                event.getRegion()
            )
        );
    }

}
