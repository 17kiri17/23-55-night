package net.harshwinter.survival;

import net.harshwinter.HarshWinter;
import net.harshwinter.registry.ModDataComponents;
import net.harshwinter.temperature.Seasons;
import net.harshwinter.temperature.TemperatureLogic;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;

/** Глубокий снег замедляет (кроме снегоступов) и тонкий лёд, который может провалиться. */
public final class Hazards {
    private static final ResourceLocation DEEP_SNOW = HarshWinter.id("deep_snow");
    /** Треснувший лёд: позиция → время, когда он «заживёт». */
    private static final Map<Long, Long> cracked = new HashMap<>();

    /** Каждые 5 тиков. */
    public static void tick(ServerPlayer p) {
        deepSnow(p);
        if (p.tickCount % 10 == 0) thinIce(p);
    }

    private static void deepSnow(ServerPlayer p) {
        AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        double slow = 0.0;
        if (!p.isCreative() && !p.isSpectator() && !p.isPassenger()) {
            BlockState at = p.level().getBlockState(p.blockPosition());
            int layers = at.is(Blocks.SNOW) ? at.getValue(SnowLayerBlock.LAYERS) : 0;
            if (layers >= 3) {
                boolean shoes = Boolean.TRUE.equals(p.getItemBySlot(EquipmentSlot.FEET).get(ModDataComponents.SNOWSHOES.get()));
                slow = shoes ? 0.0 : Math.min(0.45, (layers - 2) * 0.08);
            }
            // весенняя грязь
            if (at.is(Blocks.MUD) || p.level().getBlockState(p.blockPosition().below()).is(Blocks.MUD)) {
                slow = Math.max(slow, 0.15);
            }
        }
        AttributeModifier cur = speed.getModifier(DEEP_SNOW);
        if (slow <= 0.0) {
            if (cur != null) speed.removeModifier(DEEP_SNOW);
        } else if (cur == null || cur.amount() != -slow) {
            speed.removeModifier(DEEP_SNOW);
            speed.addTransientModifier(new AttributeModifier(DEEP_SNOW, -slow, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private static void thinIce(ServerPlayer p) {
        if (p.isCreative() || p.isSpectator() || !p.onGround() || p.isPassenger()) return;
        ServerLevel level = p.serverLevel();
        BlockPos ice = p.getOnPos();
        if (!level.getBlockState(ice).is(Blocks.ICE)) return;
        if (!level.getBlockState(ice.below()).is(Blocks.WATER)) return;

        float t = TemperatureLogic.baseTemperature(level, ice);
        float risk = switch (Seasons.season(level)) {
            case SUMMER -> 0.5F;
            case SPRING -> 0.25F;
            case AUTUMN -> 0.12F;
            case WINTER -> t < -10.0F ? 0.0F : 0.04F;
        };
        if (t > 5.0F) risk = Math.max(risk, 0.3F);
        if (p.isSprinting()) risk *= 2.0F;
        if (p.isShiftKeyDown()) risk *= 0.3F;
        if (risk <= 0 || p.getRandom().nextFloat() > risk) return;

        long key = ice.asLong();
        long now = level.getGameTime();
        Long until = cracked.get(key);
        if (until != null && until > now) {
            // второй раз — провалился
            cracked.remove(key);
            level.setBlock(ice, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
            level.playSound(null, ice, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 1.2F, 0.6F);
            p.displayClientMessage(Component.translatable("message.harshwinter.ice_broke").withStyle(ChatFormatting.RED), true);
        } else {
            cracked.put(key, now + 20 * 30);
            level.playSound(null, ice, SoundEvents.GLASS_HIT, SoundSource.BLOCKS, 1.5F, 0.5F);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()),
                    p.getX(), ice.getY() + 1.0, p.getZ(), 15, 0.4, 0.05, 0.4, 0.05);
            p.displayClientMessage(Component.translatable("message.harshwinter.ice_cracks").withStyle(ChatFormatting.YELLOW), true);
        }
        if (cracked.size() > 512) cracked.entrySet().removeIf(e -> e.getValue() < now);
    }

    private Hazards() {}
}
