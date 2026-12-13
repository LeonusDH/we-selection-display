package dev.selviz.render;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import dev.selviz.geometry.LineRegionGuard;
import sawfowl.regionguard.api.data.Region;

public class RegionGuardLines {

    private final List<LineRegionGuard> lines;
    private final boolean isDrag;
    private final boolean isTemp;
    private final UUID region;
    public RegionGuardLines(List<LineRegionGuard> lines, boolean isDrag, boolean isTemp, Optional<Region> region) {
        this.lines = lines;
        this.isDrag = isDrag;
        this.isTemp = isTemp;
        this.region = region.isPresent() ? region.get().getUniqueId() : null;
    }

    public List<LineRegionGuard> getLines() {
        return lines;
    }

    public boolean isDrag() {
        return isDrag;
    }

    public boolean isTemp() {
        return isTemp;
    }

    public UUID getRegion() {
        return region;
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }

    public Stream<LineRegionGuard> stream() {
        return lines.stream();
    }

    public boolean contains(LineRegionGuard line) {
        return lines.contains(line);
    }

    public int size() {
        return lines.size();
    }

    public boolean isComparable(RegionGuardLines other) {
        return (isDrag && other.isDrag) || (isTemp && other.isTemp) || (region != null && other.region != null && region.equals(other.region));
    }

}
