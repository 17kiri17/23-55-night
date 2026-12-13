package net.harshwinter.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.harshwinter.Config;
import net.harshwinter.blizzard.BlizzardManager;
import net.harshwinter.registry.ModItems;
import net.harshwinter.temperature.ClientTemperature;
import net.harshwinter.temperature.Seasons;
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
import net.minecraft.world.item.Item;

/** Термометр справа от хотбара, строка про дом/теплицу, сезон (с календарём в руке) и иней на экране. */
public final class ThermometerHud {
    private static final ResourceLocation FROST =
            ResourceLocation.withDefaultNamespace("textures/misc/powder_snow_outline.png");

    private static float shownBody = TemperatureLogic.NORMAL_BODY_TEMP;

    /** Плавное движение столбика, вызывается каждый клиентский тик. */
    public static void tick() {
        shownBody = Mth.lerp(0.25F, shownBody, ClientTemperature.body);
    }

    public static float shownBody() {
        return shownBody;
    }

    // ---------------------------------------------------------------- иней

    public static void renderFrost(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || player.isCreative() || player.isSpectator() || !ClientTemperature.received) return;

        float alpha = Mth.clamp((TemperatureLogic.CHILLED - shownBody) / (TemperatureLogic.CHILLED - 29.0F), 0.0F, 1.0F);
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

    private static boolean holding(Player p, Item item) {
        return p.getMainHandItem().is(item) || p.getOffhandItem().is(item);
    }

    public static void renderThermometer(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.options.hideGui || !Config.SHOW_HUD.get()) return;
        if (player.isSpectator()) return;
        boolean creative = player.isCreative();

        int w = g.guiWidth(), h = g.guiHeight();
        int x = w / 2 + 91 + 6;
        if (player.getMainArm() == HumanoidArm.LEFT && !player.getOffhandItem().isEmpty()) x += 29;
        int bottom = h - 3;
        Font font = mc.font;

        if (!creative) {
            // --- колба
            int tubeX = x + 2, tubeTop = bottom - 22, tubeBottom = bottom - 6;
            int border = 0xFF1E1E28;
            g.fill(tubeX - 1, tubeTop - 1, tubeX + 5, tubeBottom + 1, border);
            g.fill(tubeX, tubeTop, tubeX + 4, tubeBottom, 0xFF3A4050);
            g.fill(x - 1, bottom - 8, x + 9, bottom + 1, border);
            g.fill(x, bottom - 7, x + 8, bottom, color(shownBody));
            float fill = Mth.clamp((shownBody - 28.0F) / (40.0F - 28.0F), 0.0F, 1.0F);
            int fillTop = tubeBottom - Math.round((tubeBottom - tubeTop) * fill);
            g.fill(tubeX, fillTop, tubeX + 4, tubeBottom, color(shownBody));
            g.fill(tubeX + 1, tubeTop + 1, tubeX + 2, tubeBottom - 1, 0x40FFFFFF);
            for (int i = 0; i <= 4; i++) {
                int yy = tubeTop + i * (tubeBottom - tubeTop) / 4;
                g.fill(tubeX + 5, yy, tubeX + 7, yy + 1, border);
            }
            // --- подписи
            int tx = x + 12;
            g.drawString(font, String.format("%.1f°", shownBody), tx, bottom - 19, color(shownBody), true);
            String feels = String.format("%+d°C", Math.round(ClientTemperature.feelsLike));
            int feelsColor = ClientTemperature.feelsLike < 0 ? 0xFF9FD8FF
                    : ClientTemperature.feelsLike < 12 ? 0xFFD8E8F0 : 0xFFFFD27A;
            g.drawString(font, feels, tx, bottom - 9, feelsColor, true);
        }

        // --- строки над термометром (снизу вверх)
        int lineY = bottom - 33;
        if (ClientTemperature.roomIssue == 1) {
            g.drawString(font, Component.translatable("hud.harshwinter.smoke"), x, lineY, 0xFFFF6A5A, true);
            lineY -= 10;
        } else if (ClientTemperature.roomIssue == 2) {
            g.drawString(font, Component.translatable("hud.harshwinter.door_open"), x, lineY, 0xFFFFD05A, true);
            lineY -= 10;
        }
        if (ClientTemperature.frostbite >= 1.0F && !creative) {
            g.drawString(font, Component.translatable("hud.harshwinter.frostbite", (int) ClientTemperature.frostbite),
                    x, lineY, 0xFF9FB8FF, true);
            lineY -= 10;
        }
        if (ClientTemperature.inRoom) {
            Component material = Component.translatable("material.harshwinter." + ClientTemperature.material.key);
            String heat = String.format("%+.0f°", ClientTemperature.roomHeat);
            Component line = Component.translatable(ClientTemperature.greenhouse
                            ? "hud.harshwinter.greenhouse" : "hud.harshwinter.room", material, heat);
            float diff = ClientTemperature.roomTarget - ClientTemperature.roomHeat;
            if (Math.abs(diff) >= 1.0F) {
                line = line.copy().append(Component.translatable(diff > 0 ? "hud.harshwinter.warming" : "hud.harshwinter.cooling",
                        String.format("%+.0f°", ClientTemperature.roomTarget)));
            }
            int c = ClientTemperature.roomHeat >= 15 ? 0xFFFFB060 : ClientTemperature.roomHeat >= 5 ? 0xFFE6C98F : 0xFFA8C8E0;
            g.drawString(font, line, x, lineY, c, true);
            lineY -= 10;
        } else if (ClientTemperature.shelter > 0.05F) {
            Component line = Component.translatable("hud.harshwinter.shelter",
                    Component.translatable("material.harshwinter." + ClientTemperature.material.key),
                    Math.round(ClientTemperature.shelter * 100));
            g.drawString(font, line, x, lineY, 0xFFE6C98F, true);
            lineY -= 10;
        }
        if (ClientTemperature.received && net.harshwinter.temperature.Wind.clientStrength > 0.1F) {
            float ws = net.harshwinter.temperature.Wind.clientStrength;
            int oct = net.harshwinter.temperature.Wind.fromOctant(net.harshwinter.temperature.Wind.clientAngle);
            Component line = Component.translatable("hud.harshwinter.wind",
                    Component.translatable("wind.harshwinter.dir." + oct),
                    Math.round(ws * net.harshwinter.temperature.Wind.MAX_SPEED));
            g.drawString(font, line, x, lineY, ws > 0.7F ? 0xFFFF9A7A : 0xFFC8D8E8, true);
            lineY -= 10;
        }
        if (BlizzardManager.clientIntensity > 0.05F) {
            Component line = Component.translatable(BlizzardManager.clientSeverity.translationKey());
            g.drawString(font, line, x, lineY, 0xFFB8E0FF, true);
            lineY -= 10;
        }
        if (holding(player, ModItems.CALENDAR.get()) && ClientTemperature.seasons && mc.level != null) {
            Seasons.Date d = Seasons.date(mc.level.getDayTime(), ClientTemperature.daysPerSeason);
            Component line = Component.translatable("hud.harshwinter.season",
                    Component.translatable(d.season().translationKey()), d.dayInSeason() + 1, d.daysPerSeason());
            Integer col = d.season().color.getColor();
            g.drawString(font, line, x, lineY, col == null ? 0xFFFFFFFF : 0xFF000000 | col, true);
        }
    }

    // ---------------------------------------------------------------- жажда

    private static final ResourceLocation THIRST = net.harshwinter.HarshWinter.id("textures/gui/thirst.png");

    /** 10 капель над полоской сытости: полная, половина, пустая. */
    public static void renderThirst(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.options.hideGui || player.isCreative() || player.isSpectator()) return;
        if (!(mc.gameMode != null && mc.gameMode.canHurtPlayer())) return;
        int w = g.guiWidth(), h = g.guiHeight();
        int right = w / 2 + 91;
        int y = h - 49;
        if (player.isEyeInFluid(net.minecraft.tags.FluidTags.WATER) || player.getAirSupply() < player.getMaxAirSupply()) y -= 10;
        float thirst = ClientTemperature.thirst;
        boolean sick = player.hasEffect(net.harshwinter.registry.ModEffects.DYSENTERY);
        RenderSystem.enableBlend();
        for (int i = 0; i < 10; i++) {
            int x = right - i * 8 - 9;
            int yy = y;
            if (thirst < 4.0F && (player.tickCount + i * 3) % 20 < 3) yy += 1; // подрагивают при сильной жажде
            g.blit(THIRST, x, yy, 18.0F, sick ? 9.0F : 0.0F, 9, 9, 27, 18);           // пустая
            float v = thirst - i * 2;
            if (v >= 2.0F) g.blit(THIRST, x, yy, 0.0F, sick ? 9.0F : 0.0F, 9, 9, 27, 18);
            else if (v >= 1.0F) g.blit(THIRST, x, yy, 9.0F, sick ? 9.0F : 0.0F, 9, 9, 27, 18);
        }
        RenderSystem.disableBlend();
    }

    /** Цвет от синего (замерзание) к нормальному зелёному. */
    private static int color(float body) {
        if (body > TemperatureLogic.HEATSTROKE) return 0xFFFF4A3A;
        if (body > TemperatureLogic.HOT) return 0xFFFFA040;
        if (body >= 36.0F) return 0xFF6BE36B;
        if (body >= TemperatureLogic.CHILLED) return 0xFFB8E86B;
        if (body >= TemperatureLogic.COLD) return 0xFF8FD8FF;
        if (body >= TemperatureLogic.FREEZING) return 0xFF4FA8FF;
        return 0xFF3F5FFF;
    }

    private ThermometerHud() {}
}
