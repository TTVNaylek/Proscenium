package fr.naylek.proscenium.speech;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

/** The end of the client command {@code /proscenium bubble <id> [text]}. Used by the library itself. */
public final class BubbleCommand {
    private static final DynamicCommandExceptionType UNKNOWN =
            new DynamicCommandExceptionType(id -> Component.translatable("proscenium.bubble.unknown", id));
    private static final SimpleCommandExceptionType NOBODY =
            new SimpleCommandExceptionType(Component.translatable("proscenium.bubble.nobody"));

    private BubbleCommand() {}

    /**
     * The branch, to be added to {@code /proscenium}.
     *
     * @param <S> what the loader gives as the source of a client command
     * @return the branch
     */
    public static <S extends SharedSuggestionProvider> LiteralArgumentBuilder<S> create() {
        RequiredArgumentBuilder<S, ResourceLocation> id = RequiredArgumentBuilder.argument("id", ResourceLocationArgument.id());
        id.suggests((context, builder) -> SharedSuggestionProvider.suggestResource(SpeechBubbles.ids(), builder))
                .executes(context -> say(context, Component.translatable("proscenium.bubble.sample")))
                .then(RequiredArgumentBuilder.<S, String>argument("text", StringArgumentType.greedyString())
                        .executes(context -> say(context, Component.literal(StringArgumentType.getString(context, "text")))));
        return LiteralArgumentBuilder.<S>literal("bubble").then(id);
    }

    private static int say(CommandContext<?> context, Component text) throws CommandSyntaxException {
        ResourceLocation bubble = context.getArgument("id", ResourceLocation.class);
        if (!SpeechBubbles.ids().contains(bubble)) {
            throw UNKNOWN.create(bubble.toString());
        }
        Entity speaker = Minecraft.getInstance().crosshairPickEntity;
        if (speaker == null) {
            throw NOBODY.create();
        }
        SpeechBubbles.say(bubble, speaker, speaker.getDisplayName(), text);
        return 1;
    }
}
