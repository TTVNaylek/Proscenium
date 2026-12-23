package fr.naylek.proscenium.screen;

import com.google.gson.JsonObject;
import fr.naylek.proscenium.hud.HudContext;

/**
 * What an action can read.
 *
 * @param arguments the action object of the file, with the variables of its texts already replaced
 * @param screen    the screen holding the button
 * @param values    the game and the player, as given to HUD elements
 */
public record ActionContext(JsonObject arguments, ScreenHandle screen, HudContext values) {}
