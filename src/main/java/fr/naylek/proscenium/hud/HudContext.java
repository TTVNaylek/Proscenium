package fr.naylek.proscenium.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/**
 * What an element can draw from.
 *
 * @param minecraft   the game
 * @param player      the local player
 * @param partialTick fraction of the current tick
 * @param sample      true in the editor: draw representative data, even where the element would normally be empty
 */
public record HudContext(Minecraft minecraft, Player player, float partialTick, boolean sample) {}
