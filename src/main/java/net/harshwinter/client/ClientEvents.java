package net.harshwinter.client;

import net.harshwinter.HarshWinter;
import net.harshwinter.blizzard.BlizzardManager;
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

@EventBusSubscriber(modid = HarshWinter.MODID, value = Dist.CLIENT)
public final class ClientEvents {

    /** Насколько игрок «на улице» во время бури (плавно), 0..1. */
    private static float exposure = 0.0F;

    private static float blizzardHere() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != Level.OVERWORLD) return 0.0F;
        return BlizzardManager.clientIntensity * exposure;
    }

    // ---------------------------------------------------------------- снег бури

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

        RandomSource r = level.random;
        Vec3 eye = player.getEyePosition();
        // ветер дует в одну сторону, медленно меняя направление
        double windAngle = (level.getGameTime() / 2400.0) * Math.PI * 2;
        double wx = Math.cos(windAngle) * 0.6 * intensity;
        double wz = Math.sin(windAngle) * 0.6 * intensity;

        int count = Math.round(45 * intensity);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < count; i++) {
            double x = eye.x + (r.nextDouble() - 0.5) * 24;
            double y = eye.y + (r.nextDouble() - 0.3) * 12;
            double z = eye.z + (r.nextDouble() - 0.5) * 24;
            p.set(x, y, z);
            if (!level.canSeeSky(p)) continue;
            level.addParticle(r.nextInt(3) == 0 ? ParticleTypes.WHITE_ASH : ParticleTypes.SNOWFLAKE,
                    x, y, z, wx + (r.nextDouble() - 0.5) * 0.1, -0.15 - r.nextDouble() * 0.1,
                    wz + (r.nextDouble() - 0.5) * 0.1);
        }
    }

    // ---------------------------------------------------------------- туман

    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        if (event.getType() != FogType.NONE) return;
        float b = blizzardHere();
        if (b <= 0.01F) return;
        float far = Mth.lerp(b, event.getFarPlaneDistance(), 22.0F);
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
        if (body >= TemperatureLogic.COLD) return;
        float k = Mth.clamp((TemperatureLogic.COLD - body) / 3.0F, 0.0F, 1.0F);
        double t = mc.player.tickCount + event.getPartialTick();
        event.setRoll(event.getRoll() + (float) Math.sin(t * 2.7) * 0.8F * k);
        event.setYaw(event.getYaw() + (float) Math.sin(t * 3.3) * 0.4F * k);
    }

    // ---------------------------------------------------------------- подсказки

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        float warmth = ArmorWarmth.of(event.getItemStack());
        if (warmth > 0.0F) {
            String v = warmth == Math.floor(warmth) ? String.valueOf((int) warmth) : String.valueOf(warmth);
            int idx = Math.min(1, event.getToolTip().size());
            event.getToolTip().add(idx, Component.translatable("tooltip.harshwinter.warmth", v)
                    .withStyle(ChatFormatting.GOLD));
        }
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
