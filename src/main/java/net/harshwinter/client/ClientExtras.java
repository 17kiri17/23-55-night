package net.harshwinter.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.harshwinter.HarshWinter;
import net.harshwinter.network.DrinkPayload;
import net.harshwinter.network.OpenClothingPayload;
import net.harshwinter.registry.ModDataComponents;
import net.harshwinter.registry.ModEntities;
import net.harshwinter.registry.ModItems;
import net.harshwinter.registry.ModMenus;
import net.harshwinter.survival.Clothing;
import net.harshwinter.survival.ClothingMenu;
import net.harshwinter.weapon.ThrownSpear;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Клиент: окно одежды, питьё из воды, эффекты бедствий, рендер копий и снарядов. */
public final class ClientExtras {
    public static final KeyMapping CLOTHING_KEY = new KeyMapping("key.harshwinter.clothing",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.harshwinter");

    // ================================================================ шина мода

    @EventBusSubscriber(modid = HarshWinter.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent event) {
            event.register(CLOTHING_KEY);
        }

        @SubscribeEvent
        public static void screens(RegisterMenuScreensEvent event) {
            event.register(ModMenus.CLOTHING.get(), ClothingScreen::new);
        }

        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(ModEntities.SPEAR.get(), SpearRenderer::new);
            event.registerEntityRenderer(ModEntities.PEBBLE.get(), ThrownItemRenderer::new);
            event.registerEntityRenderer(ModEntities.BOLA.get(), ThrownItemRenderer::new);
        }

        /** Одежда окрашивается в цвет материала. */
        @SubscribeEvent
        public static void colors(RegisterColorHandlersEvent.Item event) {
            event.register((stack, tint) -> tint == 0
                            ? FastColor.ARGB32.opaque(Clothing.material(stack).color) : -1,
                    ModItems.FUR_HAT.get(), ModItems.FUR_SCARF.get(), ModItems.FUR_JACKET.get(),
                    ModItems.FUR_TROUSERS.get(), ModItems.FELT_BOOTS.get());
        }

        private ModBus() {}
    }

    // ================================================================ игровая шина

    @EventBusSubscriber(modid = HarshWinter.MODID, value = Dist.CLIENT)
    public static final class GameBus {
        @SubscribeEvent
        public static void tick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            windEffects(mc);
            while (CLOTHING_KEY.consumeClick()) {
                if (mc.screen == null) PacketDistributor.sendToServer(new OpenClothingPayload());
            }
        }

        /** ПКМ пустой рукой в воздух: если смотришь на воду — попить. */
        @SubscribeEvent
        public static void rightClickEmpty(PlayerInteractEvent.RightClickEmpty event) {
            if (!event.getItemStack().isEmpty()) return;
            Player p = event.getEntity();
            HitResult hit = p.pick(p.blockInteractionRange(), 0.0F, true);
            if (hit instanceof BlockHitResult bh && p.level().getFluidState(bh.getBlockPos()).is(FluidTags.WATER)) {
                PacketDistributor.sendToServer(new DrinkPayload());
                p.swing(event.getHand());
            }
        }

        private GameBus() {}
    }

    /** Ветер: позёмка по ветру, а сильный ветер на открытом месте толкает игрока. */
    private static void windEffects(Minecraft mc) {
        float ws = net.harshwinter.temperature.Wind.clientStrength;
        if (mc.level == null || mc.isPaused() || ws < 0.35F) return;
        Player p = mc.player;
        Level level = mc.level;
        Vec3 b = net.harshwinter.temperature.Wind.blow(net.harshwinter.temperature.Wind.clientAngle);
        boolean outside = level.canSeeSky(p.blockPosition().above());
        if (!outside) return;
        if (ws > 0.6F && !p.isCreative() && !p.isSpectator() && !p.isPassenger() && p.onGround()) {
            p.setDeltaMovement(p.getDeltaMovement().add(b.scale(0.006 * (ws - 0.5))));
        }
        boolean cold = level.getBiome(p.blockPosition()).value().coldEnoughToSnow(p.blockPosition());
        int n = (int) (ws * 6);
        for (int i = 0; i < n; i++) {
            double x = p.getX() + (level.random.nextDouble() - 0.5) * 20;
            double y = p.getY() + level.random.nextDouble() * 3 - 0.5;
            double z = p.getZ() + (level.random.nextDouble() - 0.5) * 20;
            level.addParticle(cold ? ParticleTypes.SNOWFLAKE : ParticleTypes.WHITE_ASH,
                    x, y, z, b.x * ws * 0.8, 0.0, b.z * ws * 0.8);
        }
    }

    // ================================================================ окно одежды

    public static class ClothingScreen extends AbstractContainerScreen<ClothingMenu> {
        private static final ResourceLocation BG = ResourceLocation.withDefaultNamespace("textures/gui/container/hopper.png");
        private static final String[] HINTS = {"hat", "scarf", "jacket", "pants", "boots"};

        public ClothingScreen(ClothingMenu menu, Inventory inv, Component title) {
            super(menu, inv, title);
            imageHeight = 133;
            inventoryLabelY = imageHeight - 94;
        }

        @Override
        protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
            g.blit(BG, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float partial) {
            super.render(g, mx, my, partial);
            // подсказка, какой слот для чего
            for (int i = 0; i < 5; i++) {
                int x = leftPos + 44 + i * 18, y = topPos + 20;
                if (mx >= x && mx < x + 16 && my >= y && my < y + 16 && !menu.getSlot(i).hasItem()) {
                    g.renderTooltip(font, Component.translatable("slot.harshwinter." + HINTS[i]), mx, my);
                }
            }
            float warm = 0;
            for (int i = 0; i < 5; i++) warm += Clothing.warmth(menu.getSlot(i).getItem());
            g.drawString(font, Component.translatable("tooltip.harshwinter.warmth", Math.round(warm * 10) / 10.0F),
                    leftPos + 110, topPos + 6, 0xFFB06010, false);
            renderTooltip(g, mx, my);
        }
    }

    // ================================================================ брошенное копьё

    public static class SpearRenderer extends EntityRenderer<ThrownSpear> {
        private final ItemRenderer items;

        public SpearRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.items = ctx.getItemRenderer();
        }

        @Override
        public void render(ThrownSpear spear, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partial, spear.yRotO, spear.getYRot()) - 90.0F));
            pose.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partial, spear.xRotO, spear.getXRot()) - 45.0F));
            pose.scale(1.6F, 1.6F, 1.6F);
            items.renderStatic(spear.item(), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers,
                    spear.level(), spear.getId());
            pose.popPose();
            super.render(spear, yaw, partial, pose, buffers, light);
        }

        @Override
        public ResourceLocation getTextureLocation(ThrownSpear entity) {
            return TextureAtlas.LOCATION_BLOCKS;
        }
    }

    private ClientExtras() {}
}
