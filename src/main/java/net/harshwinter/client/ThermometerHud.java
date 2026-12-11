package net.harshwinter.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.harshwinter.Config;
import net.harshwinter.temperature.ClientTemperature;
import net.harshwinter.temperature.TemperatureLogic;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

/** Термометр справа от хотбара + иней по краям экрана при переохлаждении. */
public final class ThermometerHud {
    private static final ResourceLocation FROST =
            ResourceLocation.withDefaultNamespace("textures/misc/powder_snow_outline.png");

    private static float shownBody = TemperatureLogic.NORMAL_BODY_TEMP;

    // ---------------------------------------------------------------- иней

    public static void renderFrost(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || player.isCreative() || player.isSpectator() || !ClientTemperature.received) return;

        float alpha = Mth.clamp((TemperatureLogic.CHILLED - shownBody) / (TemperatureLogic.CHILLED - 31.0F), 0.0F, 1.0F);
        if (alpha <= 0.01F) return;

        int w = g.guiWidth(), h = g.guiHeight();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        g.setColor(1.0F, 1.0F, 1.0F, alpha * 0.9F);
        g.blit(FROST, 0, 0, -90, 0.0F, 0.0F, w, h, w, h);
        g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    // ---------------------------------------------------------------- термометр

    public static void renderThermometer(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.options.hideGui || !Config.SHOW_HUD.get()) return;
        if (player.isCreative() || player.isSpectator()) return;

        int w = g.guiWidth(), h = g.guiHeight();
        int x = w / 2 + 91 + 6;
        // если слот второй руки справа — сдвигаемся дальше
        if (player.getMainArm() == HumanoidArm.LEFT && !player.getOffhandItem().isEmpty()) x += 29;
        int bottom = h - 3;

        // --- колба
        int tubeX = x + 2, tubeTop = bottom - 22, tubeBottom = bottom - 6;
        int border = 0xFF1E1E28;
        int glass = 0xFF3A4050;
        g.fill(tubeX - 1, tubeTop - 1, tubeX + 5, tubeBottom + 1, border);
        g.fill(tubeX, tubeTop, tubeX + 4, tubeBottom, glass);
        // шарик внизу
        g.fill(x - 1, bottom - 8, x + 9, bottom + 1, border);
        g.fill(x, bottom - 7, x + 8, bottom, color(shownBody));

        float fill = Mth.clamp((shownBody - 30.0F) / (TemperatureLogic.NORMAL_BODY_TEMP - 30.0F), 0.0F, 1.0F);
        int fillTop = tubeBottom - Math.round((tubeBottom - tubeTop) * fill);
        g.fill(tubeX, fillTop, tubeX + 4, tubeBottom, color(shownBody));
        // блик
        g.fill(tubeX + 1, tubeTop + 1, tubeX + 2, tubeBottom - 1, 0x40FFFFFF);
        // деления
        for (int i = 0; i <= 4; i++) {
            int yy = tubeTop + i * (tubeBottom - tubeTop) / 4;
            g.fill(tubeX + 5, yy, tubeX + 7, yy + 1, border);
        }

        // --- подписи
        Font font = mc.font;
        int tx = x + 12;
        String body = String.format("%.1f°", shownBody);
        g.drawString(font, body, tx, bottom - 19, color(shownBody), true);

        String feels = String.format("%+d°C", Math.round(ClientTemperature.feelsLike));
        int feelsColor = ClientTemperature.feelsLike < 0 ? 0xFF9FD8FF
                : ClientTemperature.feelsLike < 12 ? 0xFFD8E8F0 : 0xFFFFD27A;
        g.drawString(font, feels, tx, bottom - 9, feelsColor, true);

        // --- укрытие (над термометром)
        if (ClientTemperature.shelter > 0.05F) {
            Component shelter = Component.translatable("hud.harshwinter.shelter",
                    Component.translatable("material.harshwinter." + ClientTemperature.material.key),
                    Math.round(ClientTemperature.shelter * 100));
            g.drawString(font, shelter, x, bottom - 33, 0xFFE6C98F, true);
        }
    }

    /** Цвет от синего (замерзание) через голубой к нормальному зелёно-жёлтому. */
    private static int color(float body) {
        if (body >= 36.0F) return 0xFF6BE36B;
        if (body >= TemperatureLogic.CHILLED) return 0xFFB8E86B;
        if (body >= TemperatureLogic.COLD) return 0xFF8FD8FF;
        if (body >= TemperatureLogic.FREEZING) return 0xFF4FA8FF;
        return 0xFF3F5FFF;
    }

    /** Плавное движение столбика, вызывается каждый клиентский тик. */
    public static void tick() {
        shownBody = Mth.lerp(0.25F, shownBody, ClientTemperature.body);
    }

    public static float shownBody() {
        return shownBody;
    }

    private ThermometerHud() {}
}
