package net.harshwinter.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.harshwinter.HarshWinter;
import net.harshwinter.disaster.Disasters;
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
            while (CLOTHING_KEY.consumeClick()) {
                if (mc.screen == null) PacketDistributor.sendToServer(new OpenClothingPayload());
            }
            disasterEffects(mc);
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

        /** Землетрясение трясёт камеру. */
        @SubscribeEvent
        public static void shake(ViewportEvent.ComputeCameraAngles event) {
            if (Disasters.clientType != Disasters.Type.EARTHQUAKE || Disasters.clientIntensity <= 0.01F) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            double t = mc.player.tickCount + event.getPartialTick();
            float k = Disasters.clientIntensity * 2.0F;
            event.setPitch(event.getPitch() + (float) (Math.sin(t * 2.9) + Math.sin(t * 5.3)) * 0.6F * k);
            event.setYaw(event.getYaw() + (float) Math.sin(t * 4.1) * 0.5F * k);
            event.setRoll(event.getRoll() + (float) Math.sin(t * 3.7) * 0.8F * k);
        }

        @SubscribeEvent
        public static void fog(ViewportEvent.ComputeFogColor event) {
            if (Disasters.clientType != Disasters.Type.HURRICANE || Disasters.clientIntensity <= 0.01F) return;
            float k = Disasters.clientIntensity * 0.6F;
            event.setRed(Mth.lerp(k, event.getRed(), 0.55F));
            event.setGreen(Mth.lerp(k, event.getGreen(), 0.5F));
            event.setBlue(Mth.lerp(k, event.getBlue(), 0.42F));
        }

        private GameBus() {}
    }

    private static void disasterEffects(Minecraft mc) {
        if (mc.level == null || mc.isPaused() || Disasters.clientIntensity <= 0.01F) return;
        Player p = mc.player;
        Level level = mc.level;
        if (Disasters.clientType == Disasters.Type.HURRICANE) {
            Vec3 wind = Disasters.windDirection(level);
            boolean outside = level.canSeeSky(p.blockPosition().above());
            if (outside && !p.isCreative() && !p.isSpectator() && !p.isPassenger()) {
                p.setDeltaMovement(p.getDeltaMovement().add(wind.scale(0.02 * Disasters.clientIntensity)));
            }
            for (int i = 0; i < 20 * Disasters.clientIntensity; i++) {
                double x = p.getX() + (level.random.nextDouble() - 0.5) * 30;
                double y = p.getY() + level.random.nextDouble() * 10 - 2;
                double z = p.getZ() + (level.random.nextDouble() - 0.5) * 30;
                level.addParticle(level.random.nextBoolean() ? ParticleTypes.CLOUD : ParticleTypes.WHITE_ASH,
                        x, y, z, wind.x * 1.2, 0.02, wind.z * 1.2);
            }
        } else if (Disasters.clientType == Disasters.Type.EARTHQUAKE && level.random.nextInt(3) == 0) {
            for (int i = 0; i < 6; i++) {
                level.addParticle(ParticleTypes.POOF, p.getX() + (level.random.nextDouble() - 0.5) * 16, p.getY() + 0.1,
                        p.getZ() + (level.random.nextDouble() - 0.5) * 16, 0, 0.02, 0);
            }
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
