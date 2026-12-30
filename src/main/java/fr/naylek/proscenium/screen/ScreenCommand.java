package fr.naylek.proscenium.screen;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import fr.naylek.proscenium.moment.CardCommand;
import fr.naylek.proscenium.speech.BubbleCommand;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * The client command {@code /proscenium}: {@code screen open <id>}, {@code card <id> [title]} and {@code bubble <id> [text]}. Used by
 * the library itself.
 */
public final class ScreenCommand {
    private static final DynamicCommandExceptionType UNKNOWN =
            new DynamicCommandExceptionType(id -> Component.translatable("proscenium.screen.unknown", id));

    private ScreenCommand() {}

    /**
     * The command, for the dispatcher of the loader.
     *
     * @param <S> what the loader gives as the source of a client command
     * @return the root of the command
     */
    public static <S extends SharedSuggestionProvider> LiteralArgumentBuilder<S> create() {
        RequiredArgumentBuilder<S, ResourceLocation> id = RequiredArgumentBuilder.argument("id", ResourceLocationArgument.id());
        id.suggests((context, builder) -> SharedSuggestionProvider.suggestResource(ScreenFiles.ids(), builder)).executes(context -> {
            ResourceLocation screen = context.getArgument("id", ResourceLocation.class);
            if (ScreenFiles.get(screen) == null) {
                throw UNKNOWN.create(screen.toString());
            }
            // the chat closes itself after the command: the screen has to wait for that
            Minecraft.getInstance().tell(() -> CustomScreen.show(screen));
            return 1;
        });
        return LiteralArgumentBuilder.<S>literal("proscenium").then(LiteralArgumentBuilder.<S>literal("screen")
                .then(LiteralArgumentBuilder.<S>literal("open").then(id))).then(CardCommand.create())
                .then(BubbleCommand.create());
    }
}
