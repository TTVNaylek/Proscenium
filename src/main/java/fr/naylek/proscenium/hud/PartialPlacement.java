package fr.naylek.proscenium.hud;

import java.util.Objects;

/**
 * Some of the fields of a {@link Placement}, as read from a layout file: a missing field keeps the value of the layer below.
 *
 * @param anchor  anchor, or null
 * @param x       horizontal offset, or null
 * @param y       vertical offset, or null
 * @param scale   size, or null
 * @param model   model identifier, or null
 * @param visible visibility, or null
 */
public record PartialPlacement(Anchor anchor, Integer x, Integer y, Float scale, String model, Boolean visible) {
    /**
     * Applies these fields on top of a full placement.
     *
     * @param base placement of the layer below
     * @return the combined placement
     */
    public Placement over(Placement base) {
        return new Placement(Objects.requireNonNullElse(anchor, base.anchor()), Objects.requireNonNullElse(x, base.x()),
                Objects.requireNonNullElse(y, base.y()), Objects.requireNonNullElse(scale, base.scale()),
                Objects.requireNonNullElse(model, base.model()), Objects.requireNonNullElse(visible, base.visible()));
    }

    /**
     * Fields in which a placement differs from another.
     *
     * @param value placement to keep
     * @param base  placement of the layer below
     * @return the differing fields of {@code value}
     */
    public static PartialPlacement diff(Placement value, Placement base) {
        return new PartialPlacement(changed(value.anchor(), base.anchor()), changed(value.x(), base.x()),
                changed(value.y(), base.y()), changed(value.scale(), base.scale()), changed(value.model(), base.model()),
                changed(value.visible(), base.visible()));
    }

    /**
     * Whether no field is set.
     *
     * @return true when applying it changes nothing
     */
    public boolean isEmpty() {
        return anchor == null && x == null && y == null && scale == null && model == null && visible == null;
    }

    private static <T> T changed(T value, T base) {
        return value.equals(base) ? null : value;
    }
}
