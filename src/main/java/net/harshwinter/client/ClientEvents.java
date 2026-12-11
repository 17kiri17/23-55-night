package net.harshwinter.client;

import net.harshwinter.HarshWinter;
import net.harshwinter.blizzard.BlizzardManager;
import net.harshwinter.blizzard.Severity;
import net.harshwinter.temperature.ArmorWarmth;
import net.harshwinter.temperature.ClientTemperature;
import net.harshwinter.temperature.TemperatureLogic;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.List;

@EventBusSubscriber(modid = HarshWinter.MODID, value = Dist.CLIENT)
public final class ClientEvents {

    /** Насколько игрок «на улице» во время бури (плавно), 0..1. */
    private static float exposure = 0.0F;

    private static float blizzardHere() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != Level.OVERWORLD) return 0.0F;
        return BlizzardManager.clientIntensity * exposure;
    }

    /** Направление ветра (медленно меняется со временем). */
    private static Vec3 wind(Level level, float strength) {
        double angle = (level.getGameTime() / 2400.0) * Math.PI * 2;
        return new Vec3(Math.cos(angle) * strength, 0, Math.sin(angle) * strength);
    }

    // ---------------------------------------------------------------- снег и ветер

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        Player player = mc.player;
        if (level == null || player == null || mc.isPaused()) return;
        ThermometerHud.tick();

        float intensity = level.dimension() == Level.OVERWORLD ? BlizzardManager.clientIntensity : 0.0F;
        boolean outside = level.canSeeSky(player.blockPosition().above());
        float target = outside ? 1.0F : Mth.clamp(0.45F - ClientTemperature.shelter, 0.0F, 0.45F);
        exposure = Mth.lerp(0.05F, exposure, target);

        if (intensity <= 0.01F) return;
        if (level.getBiome(player.blockPosition()).value().getBaseTemperature() >= 1.0F) return;

        Severity severity = BlizzardManager.clientSeverity;
        float windBase = switch (severity) {
            case WEAK -> 0.35F;
            case STRONG -> 0.7F;
            case EXTREME -> 1.2F;
        };
        float windStrength = windBase * intensity;
        Vec3 w = wind(level, windStrength);

        // Ледяной шторм сносит игрока ветром
        if (severity == Severity.EXTREME && outside && !player.isCreative() && !player.isSpectator()
                && !player.isPassenger()) {
            player.setDeltaMovement(player.getDeltaMovement().add(w.x * 0.012, 0, w.z * 0.012));
        }

        RandomSource r = level.random;
        Vec3 eye = player.getEyePosition();
        int count = Math.round((severity == Severity.WEAK ? 25 : severity == Severity.STRONG ? 50 : 90) * intensity);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < count; i++) {
            double x = eye.x + (r.nextDouble() - 0.5) * 24;
            double y = eye.y + (r.nextDouble() - 0.3) * 12;
            double z = eye.z + (r.nextDouble() - 0.5) * 24;
            p.set(x, y, z);
            if (!level.canSeeSky(p)) continue;
            level.addParticle(r.nextInt(3) == 0 ? ParticleTypes.WHITE_ASH : ParticleTypes.SNOWFLAKE,
                    x, y, z, w.x + (r.nextDouble() - 0.5) * 0.1, -0.15 - r.nextDouble() * 0.1,
                    w.z + (r.nextDouble() - 0.5) * 0.1);
        }
    }

    // ---------------------------------------------------------------- туман

    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        if (event.getType() != FogType.NONE) return;
        float b = blizzardHere();
        if (b <= 0.01F) return;
        float far = Mth.lerp(b, event.getFarPlaneDistance(), BlizzardManager.clientSeverity.fogDistance);
        if (far < event.getFarPlaneDistance()) {
            event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), far * 0.05F));
            event.setFarPlaneDistance(far);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        float b = blizzardHere();
        if (b <= 0.01F) return;
        float k = b * 0.85F;
        event.setRed(Mth.lerp(k, event.getRed(), 0.82F));
        event.setGreen(Mth.lerp(k, event.getGreen(), 0.86F));
        event.setBlue(Mth.lerp(k, event.getBlue(), 0.92F));
    }

    // ---------------------------------------------------------------- дрожь

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isCreative() || mc.player.isSpectator()) return;
        float body = ThermometerHud.shownBody();
        if (body >= 33.5F) return;
        float k = Mth.clamp((33.5F - body) / 3.0F, 0.0F, 1.0F);
        double t = mc.player.tickCount + event.getPartialTick();
        event.setRoll(event.getRoll() + (float) Math.sin(t * 2.7) * 0.8F * k);
        event.setYaw(event.getYaw() + (float) Math.sin(t * 3.3) * 0.4F * k);
    }

    // ---------------------------------------------------------------- подсказки

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        // --- свежесть еды
        Long expiry = stack.get(net.harshwinter.registry.ModDataComponents.EXPIRY.get());
        long life = net.harshwinter.survival.Spoilage.shelfLife(stack);
        Minecraft mc = Minecraft.getInstance();
        if (life > 0) {
            if (expiry == null || mc.level == null) {
                event.getToolTip().add(Component.translatable("tooltip.harshwinter.perishable", life / 24000)
                        .withStyle(ChatFormatting.DARK_GREEN));
            } else {
                long left = expiry - mc.level.getGameTime();
                float frac = (float) left / life;
                String key = frac > 0.6F ? "tooltip.harshwinter.fresh" : frac > 0.25F ? "tooltip.harshwinter.aging"
                        : "tooltip.harshwinter.spoiling";
                ChatFormatting col = frac > 0.6F ? ChatFormatting.GREEN : frac > 0.25F ? ChatFormatting.YELLOW : ChatFormatting.RED;
                Component time = left >= 24000
                        ? Component.translatable("unit.harshwinter.days", left / 24000)
                        : Component.translatable("unit.harshwinter.hours", Math.max(1, left / 1000));
                event.getToolTip().add(Component.translatable(key, time).withStyle(col));
            }
        }
        if (Boolean.TRUE.equals(stack.get(net.harshwinter.registry.ModDataComponents.SNOWSHOES.get()))) {
            event.getToolTip().add(Component.translatable("tooltip.harshwinter.snowshoes").withStyle(ChatFormatting.AQUA));
        }
        float base = ArmorWarmth.base(stack);
        float lining = ArmorWarmth.liningBonus(stack);
        if (base + lining <= 0.0F) return;
        List<Component> tip = event.getToolTip();
        int idx = Math.min(1, tip.size());
        tip.add(idx, Component.translatable("tooltip.harshwinter.warmth", fmt(base + lining)).withStyle(ChatFormatting.GOLD));
        if (stack.getItem() instanceof ArmorItem armor) {
            int l = ArmorWarmth.lining(stack);
            if (l > 0) {
                tip.add(idx + 1, Component.translatable("tooltip.harshwinter.lining_" + (l == ArmorWarmth.LINING_FUR ? "fur" : "wool"),
                        fmt(lining)).withStyle(ChatFormatting.YELLOW));
            } else {
                tip.add(idx + 1, Component.translatable("tooltip.harshwinter.lining_hint",
                        ArmorWarmth.liningCost(armor.getType())).withStyle(ChatFormatting.DARK_GRAY));
            }
        }
    }

    private static String fmt(float v) {
        return v == Math.floor(v) ? String.valueOf((int) v) : String.valueOf(v);
    }

    // ---------------------------------------------------------------- выход из мира

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientTemperature.reset();
        BlizzardManager.clientIntensity = 0.0F;
        exposure = 0.0F;
    }

    private ClientEvents() {}
}
