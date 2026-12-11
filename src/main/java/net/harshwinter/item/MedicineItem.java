package net.harshwinter.item;

import net.harshwinter.registry.ModAttachments;
import net.harshwinter.registry.ModEffects;
import net.harshwinter.survival.Health;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

/** Медикаменты: мазь от обморожения, бинт, угольные таблетки. */
public class MedicineItem extends Item {
    public enum Kind { SALVE, BANDAGE, PILLS }

    private final Kind kind;

    public MedicineItem(Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return kind == Kind.PILLS ? UseAnim.EAT : UseAnim.BOW;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return kind == Kind.PILLS ? 24 : 40;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide && entity instanceof ServerPlayer player) {
            switch (kind) {
                case SALVE -> {
                    float f = player.getData(ModAttachments.FROSTBITE);
                    player.setData(ModAttachments.FROSTBITE, Math.max(0.0F, f - 2.0F));
                    Health.updateFrostbiteHealth(player);
                    player.displayClientMessage(Component.translatable("message.harshwinter.salve")
                            .withStyle(ChatFormatting.GREEN), true);
                }
                case BANDAGE -> {
                    player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
                    player.removeEffect(MobEffects.POISON);
                }
                case PILLS -> {
                    player.removeEffect(ModEffects.DYSENTERY);
                    player.removeEffect(MobEffects.POISON);
                    player.removeEffect(MobEffects.HUNGER);
                    player.removeEffect(MobEffects.CONFUSION);
                    player.displayClientMessage(Component.translatable("message.harshwinter.pills")
                            .withStyle(ChatFormatting.GREEN), true);
                }
            }
            level.playSound(null, player.blockPosition(),
                    kind == Kind.PILLS ? SoundEvents.GENERIC_EAT : SoundEvents.ARMOR_EQUIP_LEATHER.value(),
                    SoundSource.PLAYERS, 0.8F, 1.0F);
            if (!player.hasInfiniteMaterials()) stack.shrink(1);
        }
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.harshwinter.medicine." + kind.name().toLowerCase(java.util.Locale.ROOT))
                .withStyle(ChatFormatting.GRAY));
    }
}
