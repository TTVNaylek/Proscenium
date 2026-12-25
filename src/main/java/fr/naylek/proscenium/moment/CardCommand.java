package fr.naylek.proscenium.moment;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** The end of the client command {@code /proscenium card <id> [title]}. Used by the library itself. */
public final class CardCommand {
    private static final DynamicCommandExceptionType UNKNOWN =
            new DynamicCommandExceptionType(id -> Component.translatable("proscenium.card.unknown", id));

    private CardCommand() {}

    /**
     * The branch, to be added to {@code /proscenium}.
     *
     * @param <S> what the loader gives as the source of a client command
     * @return the branch
     */
    public static <S extends SharedSuggestionProvider> LiteralArgumentBuilder<S> create() {
        RequiredArgumentBuilder<S, ResourceLocation> id = RequiredArgumentBuilder.argument("id", ResourceLocationArgument.id());
        id.suggests((context, builder) -> SharedSuggestionProvider.suggestResource(TitleCards.ids(), builder))
                .executes(context -> show(context, null))
                .then(RequiredArgumentBuilder.<S, String>argument("title", StringArgumentType.greedyString())
                        .executes(context -> show(context, StringArgumentType.getString(context, "title"))));
        return LiteralArgumentBuilder.<S>literal("card").then(id);
    }

    private static int show(CommandContext<?> context, String title) throws CommandSyntaxException {
        ResourceLocation card = context.getArgument("id", ResourceLocation.class);
        if (!TitleCards.preview(card, title)) {
            throw UNKNOWN.create(card.toString());
        }
        return 1;
    }
}
