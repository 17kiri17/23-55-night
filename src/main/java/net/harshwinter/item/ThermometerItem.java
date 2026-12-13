package net.harshwinter.item;

import net.harshwinter.block.HeaterBlock;
import net.harshwinter.temperature.Room;
import net.harshwinter.temperature.TemperatureLogic;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Термометр: ПКМ — подробно про температуру и помещение: объём комнаты,
 * мощность отопления и сколько нужно, чтобы стало тепло.
 */
public class ThermometerItem extends Item {
    /** Сколько градусов отопления считаем «уютно». */
    private static final float COZY_HEAT = 20.0F;

    public ThermometerItem(Properties properties) {
        super(properties);
    }

    private static String f(float v) {
        return String.format("%+.1f", v);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            TemperatureLogic.Snapshot s = TemperatureLogic.compute(sp);
            sp.sendSystemMessage(Component.translatable("thermometer.harshwinter.header").withStyle(ChatFormatting.GOLD));
            sp.sendSystemMessage(Component.translatable("thermometer.harshwinter.air", f(s.ambient()), f(s.feelsLike())));
            sp.sendSystemMessage(Component.translatable("thermometer.harshwinter.body",
                    String.format("%.1f", s.body()), f(s.armor()), f(s.heat()), f(s.drinks() + s.bottle()))
                    .withStyle(ChatFormatting.GRAY));
            Room.Result room = s.room();
            if (room.enclosed()) {
                Component material = Component.translatable("material.harshwinter." + room.material().key);
                sp.sendSystemMessage(Component.translatable(room.isGreenhouse()
                                ? "thermometer.harshwinter.greenhouse" : "thermometer.harshwinter.room",
                        room.volume(), material, Math.round(room.insulation() * 100)).withStyle(ChatFormatting.YELLOW));
                int need = Math.round(room.powerNeededFor(COZY_HEAT));
                sp.sendSystemMessage(Component.translatable("thermometer.harshwinter.heating",
                        f(room.heating()), Math.round(room.power()), need)
                        .withStyle(room.power() >= need ? ChatFormatting.GREEN : ChatFormatting.RED));
                sp.sendSystemMessage(Component.translatable("thermometer.harshwinter.mass",
                        f(s.roomHeat()), Math.round(room.warmUp()), Math.round(room.coolDown()))
                        .withStyle(ChatFormatting.GRAY));
                if (room.drafts() > 0) {
                    sp.sendSystemMessage(Component.translatable("thermometer.harshwinter.drafts", room.drafts(),
                            Math.round((1.0F - room.draftLoss()) * 100)).withStyle(ChatFormatting.AQUA));
                }
                if (room.warmFloor()) {
                    sp.sendSystemMessage(Component.translatable("thermometer.harshwinter.warm_floor").withStyle(ChatFormatting.GOLD));
                }
                if (room.power() < need) {
                    sp.sendSystemMessage(Component.translatable("thermometer.harshwinter.hint",
                            40, Math.round(HeaterBlock.HEATER_POWER), Math.round(HeaterBlock.GREAT_STOVE_POWER))
                            .withStyle(ChatFormatting.GRAY));
                }
            } else {
                sp.sendSystemMessage(Component.translatable("thermometer.harshwinter.outside",
                        Math.round(s.shelter().quality() * 100)).withStyle(ChatFormatting.AQUA));
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
