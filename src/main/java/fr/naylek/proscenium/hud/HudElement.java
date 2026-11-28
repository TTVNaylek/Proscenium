package fr.naylek.proscenium.hud;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * A movable part of a mod's HUD.
 *
 * @param id       identifier; its namespace is the mod the element belongs to
 * @param name     name shown in the editor
 * @param defaults placement when neither the player nor a resource pack says otherwise
 * @param enlarge  whether the element also grows on screens that are large for the interface scale, see {@link HudScale#base}
 * @param shown    whether there is something to show right now; the editor shows every element
 * @param models   ways of drawing the element, at least one, including the default one
 */
public record HudElement(ResourceLocation id, Component name, Placement defaults, boolean enlarge,
        Predicate<HudContext> shown, List<HudModel> models) {
    /**
     * Checks the models.
     *
     * @throws IllegalArgumentException if there is no model or the default one is missing
     */
    public HudElement {
        models = List.copyOf(models);
        String wanted = defaults.model();
        if (models.stream().noneMatch(m -> m.id().equals(wanted))) {
            throw new IllegalArgumentException(id + " has no model named " + wanted);
        }
    }
}
