package fr.naylek.proscenium.hud;

import java.util.Locale;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import net.minecraft.Util;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** The variables of the library. All are read on the client: they work on servers without the mod. */
final class BuiltinVariables {
    private BuiltinVariables() {}

    static void declare() {
        text("name", c -> c.player().getGameProfile().getName(), "Player");
        number("health", c -> c.player().getHealth(), 14);
        number("max_health", c -> c.player().getMaxHealth(), 20);
        number("absorption", c -> c.player().getAbsorptionAmount(), 0);
        number("armor", c -> c.player().getArmorValue(), 12);
        number("food", c -> c.player().getFoodData().getFoodLevel(), 17);
        number("saturation", c -> c.player().getFoodData().getSaturationLevel(), 5);
        number("air", c -> Math.max(0, c.player().getAirSupply()), 300);
        number("max_air", c -> c.player().getMaxAirSupply(), 300);
        number("level", c -> c.player().experienceLevel, 7);
        number("xp", c -> c.player().experienceProgress, 0.45);
        text("gamemode", c -> c.minecraft().gameMode == null ? ""
                : c.minecraft().gameMode.getPlayerMode().getName(), "survival");
        number("ping", c -> {
            PlayerInfo info = c.minecraft().getConnection() == null ? null
                    : c.minecraft().getConnection().getPlayerInfo(c.player().getUUID());
            return info == null ? 0 : info.getLatency();
        }, 42);

        number("x", c -> c.player().getX(), 128);
        number("y", c -> c.player().getY(), 64);
        number("z", c -> c.player().getZ(), -256);
        text("facing", c -> c.player().getDirection().getName(), "north");
        text("dimension", c -> c.player().level().dimension().location().toString(), "minecraft:overworld");
        text("biome", c -> c.player().level().getBiome(c.player().blockPosition()).unwrapKey()
                .map(key -> key.location().toString()).orElse(""), "minecraft:plains");
        text("biome_name", c -> c.player().level().getBiome(c.player().blockPosition()).unwrapKey()
                .map(key -> I18n.get(Util.makeDescriptionId("biome", key.location())))
                .orElse(""), "Plains");
        number("light", c -> {
            BlockPos at = c.player().blockPosition();
            return c.player().level().getMaxLocalRawBrightness(at);
        }, 15);

        number("day", c -> c.player().level().getDayTime() / 24000L, 3);
        text("time", c -> clock(c.player().level().getDayTime()), "12:00");
        number("fps", c -> c.minecraft().getFps(), 60);

        text("held", c -> {
            ItemStack stack = c.player().getMainHandItem();
            return stack.isEmpty() ? "" : stack.getHoverName().getString();
        }, "Iron Sword");
        number("held_count", c -> c.player().getMainHandItem().getCount(), 1);
        number("held_durability", c -> remaining(c.player().getMainHandItem()), 210);
        number("held_max_durability", c -> c.player().getMainHandItem().getMaxDamage(), 250);
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                EquipmentSlot.FEET}) {
            number(slot.getName() + "_durability", c -> remaining(c.player().getItemBySlot(slot)), 180);
            number(slot.getName() + "_max_durability", c -> c.player().getItemBySlot(slot).getMaxDamage(), 240);
        }

        number("effect_count", c -> c.player().getActiveEffects().size(), 2);
        text("effects", c -> String.join(", ", c.player().getActiveEffects().stream().map(BuiltinVariables::effect).toList()),
                "Speed 1:30, Strength 0:45");
    }

    /** Game ticks to a clock: the day starts at 6 in the morning. */
    static String clock(long dayTime) {
        long minutes = Math.floorMod(dayTime + 6000L, 24000L) * 60L / 1000L;
        return String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60);
    }

    private static double remaining(ItemStack stack) {
        return stack.getMaxDamage() - stack.getDamageValue();
    }

    private static String effect(MobEffectInstance instance) {
        String name = I18n.get(instance.getDescriptionId());
        if (instance.isInfiniteDuration()) {
            return name;
        }
        int seconds = instance.getDuration() / 20;
        return name + String.format(Locale.ROOT, " %d:%02d", seconds / 60, seconds % 60);
    }

    private static void number(String name, ToDoubleFunction<HudContext> value, double sample) {
        HudVariables.add(name, value::applyAsDouble, sample);
    }

    private static void text(String name, Function<HudContext, String> value, String sample) {
        HudVariables.add(name, value::apply, sample);
    }
}
