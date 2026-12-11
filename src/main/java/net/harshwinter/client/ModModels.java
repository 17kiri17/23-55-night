package net.harshwinter.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.harshwinter.HarshWinter;
import net.harshwinter.entity.Boar;
import net.harshwinter.entity.Deer;
import net.harshwinter.entity.Sled;
import net.harshwinter.registry.ModEntities;
import net.minecraft.client.model.QuadrupedModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Модели и рендер оленя, кабана и саней. */
@EventBusSubscriber(modid = HarshWinter.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ModModels {
    public static final ModelLayerLocation DEER = new ModelLayerLocation(HarshWinter.id("deer"), "main");
    public static final ModelLayerLocation BOAR = new ModelLayerLocation(HarshWinter.id("boar"), "main");
    public static final ModelLayerLocation SLED = new ModelLayerLocation(HarshWinter.id("sled"), "main");

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(DEER, ModModels::deerLayer);
        event.registerLayerDefinition(BOAR, ModModels::boarLayer);
        event.registerLayerDefinition(SLED, ModModels::sledLayer);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.DEER.get(), DeerRenderer::new);
        event.registerEntityRenderer(ModEntities.BOAR.get(), BoarRenderer::new);
        event.registerEntityRenderer(ModEntities.SLED.get(), SledRenderer::new);
        event.registerEntityRenderer(ModEntities.BEAR.get(), BearRenderer::new);
    }

    // ---------------------------------------------------------------- олень

    public static LayerDefinition deerLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-2.5F, -9.0F, -4.0F, 5, 5, 6)      // голова
                        .texOffs(22, 0).addBox(-1.5F, -7.5F, -7.0F, 3, 3, 3)     // морда
                        .texOffs(0, 11).addBox(-1.5F, -4.0F, -2.0F, 3, 8, 3)     // шея
                        .texOffs(34, 0).addBox(-3.5F, -14.0F, -1.0F, 1, 5, 1)    // рога
                        .texOffs(34, 0).addBox(2.5F, -14.0F, -1.0F, 1, 5, 1)
                        .texOffs(38, 0).addBox(-5.5F, -13.0F, -1.0F, 2, 1, 1)
                        .texOffs(38, 0).addBox(3.5F, -13.0F, -1.0F, 2, 1, 1)
                        .texOffs(44, 0).addBox(-3.0F, -10.0F, 0.0F, 1, 2, 1)     // уши
                        .texOffs(44, 0).addBox(2.0F, -10.0F, 0.0F, 1, 2, 1),
                PartPose.offset(0.0F, 7.0F, -6.0F));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(18, 10).addBox(-4.0F, -8.0F, -3.5F, 8, 15, 7)
                        .texOffs(48, 10).addBox(-1.0F, 6.0F, -4.5F, 2, 2, 1),    // хвост
                PartPose.offsetAndRotation(0.0F, 9.5F, 1.0F, Mth.HALF_PI, 0.0F, 0.0F));
        CubeListBuilder leg = CubeListBuilder.create().texOffs(0, 22).addBox(-1.0F, 0.0F, -1.0F, 2, 11, 2);
        root.addOrReplaceChild("right_hind_leg", leg, PartPose.offset(-2.5F, 13.0F, 6.5F));
        root.addOrReplaceChild("left_hind_leg", leg, PartPose.offset(2.5F, 13.0F, 6.5F));
        root.addOrReplaceChild("right_front_leg", leg, PartPose.offset(-2.5F, 13.0F, -4.5F));
        root.addOrReplaceChild("left_front_leg", leg, PartPose.offset(2.5F, 13.0F, -4.5F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    public static class DeerModel extends QuadrupedModel<Deer> {
        public DeerModel(ModelPart root) {
            super(root, true, 10.0F, 4.0F, 2.0F, 2.0F, 24);
        }
    }

    public static class DeerRenderer extends MobRenderer<Deer, DeerModel> {
        private static final ResourceLocation TEX = HarshWinter.id("textures/entity/deer.png");

        public DeerRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new DeerModel(ctx.bakeLayer(DEER)), 0.6F);
        }

        @Override
        public ResourceLocation getTextureLocation(Deer entity) {
            return TEX;
        }
    }

    // ---------------------------------------------------------------- кабан

    public static LayerDefinition boarLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-3.5F, -3.0F, -6.0F, 7, 6, 6)      // голова
                        .texOffs(26, 0).addBox(-2.0F, 0.0F, -9.0F, 4, 3, 3)      // пятачок
                        .texOffs(40, 0).addBox(-3.0F, 0.0F, -8.5F, 1, 3, 1)      // клыки
                        .texOffs(40, 0).addBox(2.0F, 0.0F, -8.5F, 1, 3, 1)
                        .texOffs(44, 0).addBox(-3.5F, -5.0F, -3.0F, 2, 2, 1)     // уши
                        .texOffs(44, 0).addBox(1.5F, -5.0F, -3.0F, 2, 2, 1),
                PartPose.offset(0.0F, 13.0F, -7.0F));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 14).addBox(-4.5F, -8.0F, -5.0F, 9, 15, 9)
                        .texOffs(36, 14).addBox(-1.0F, -10.0F, -6.0F, 2, 12, 2), // щетина на холке
                PartPose.offsetAndRotation(0.0F, 13.0F, 1.0F, Mth.HALF_PI, 0.0F, 0.0F));
        CubeListBuilder leg = CubeListBuilder.create().texOffs(0, 40).addBox(-1.5F, 0.0F, -1.5F, 3, 6, 3);
        root.addOrReplaceChild("right_hind_leg", leg, PartPose.offset(-2.5F, 18.0F, 6.0F));
        root.addOrReplaceChild("left_hind_leg", leg, PartPose.offset(2.5F, 18.0F, 6.0F));
        root.addOrReplaceChild("right_front_leg", leg, PartPose.offset(-2.5F, 18.0F, -4.0F));
        root.addOrReplaceChild("left_front_leg", leg, PartPose.offset(2.5F, 18.0F, -4.0F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    public static class BoarModel extends QuadrupedModel<Boar> {
        public BoarModel(ModelPart root) {
            super(root, false, 4.0F, 4.0F, 2.0F, 2.0F, 24);
        }
    }

    public static class BoarRenderer extends MobRenderer<Boar, BoarModel> {
        private static final ResourceLocation TEX = HarshWinter.id("textures/entity/boar.png");

        public BoarRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new BoarModel(ctx.bakeLayer(BOAR)), 0.7F);
        }

        @Override
        public ResourceLocation getTextureLocation(Boar entity) {
            return TEX;
        }
    }

    // ---------------------------------------------------------------- сани

    public static LayerDefinition sledLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("sled", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-8.0F, -4.0F, -13.0F, 16, 2, 26)    // настил
                        .texOffs(0, 28).addBox(-8.0F, -2.0F, -15.0F, 2, 2, 30)    // левый полоз
                        .texOffs(0, 28).addBox(6.0F, -2.0F, -15.0F, 2, 2, 30)     // правый полоз
                        .texOffs(0, 60).addBox(-8.0F, -4.0F, -17.0F, 16, 2, 2)    // загиб спереди
                        .texOffs(36, 28).addBox(-7.0F, -12.0F, 11.0F, 14, 8, 2),  // спинка
                PartPose.ZERO);
        root.addOrReplaceChild("chest1", CubeListBuilder.create()
                .texOffs(68, 0).addBox(-7.0F, -12.0F, 2.0F, 14, 8, 8), PartPose.ZERO);
        root.addOrReplaceChild("chest2", CubeListBuilder.create()
                .texOffs(68, 0).addBox(-7.0F, -12.0F, -8.0F, 14, 8, 8), PartPose.ZERO);
        root.addOrReplaceChild("seat", CubeListBuilder.create()
                .texOffs(68, 20).addBox(-7.0F, -5.0F, -12.0F, 14, 1, 12), PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 64);
    }

    public static class SledRenderer extends EntityRenderer<Sled> {
        private static final ResourceLocation TEX = HarshWinter.id("textures/entity/sled.png");
        private final ModelPart model;

        public SledRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.model = ctx.bakeLayer(SLED);
            this.shadowRadius = 0.6F;
        }

        @Override
        public void render(Sled sled, float yaw, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light) {
            pose.pushPose();
            pose.translate(0.0F, 0.0F, 0.0F);
            pose.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            float hurt = sled.getHurtTime() - partialTicks;
            if (hurt > 0.0F) {
                pose.mulPose(Axis.XP.rotationDegrees(Mth.sin(hurt) * hurt * sled.getDamage() / 10.0F * sled.getHurtDir()));
            }
            pose.scale(-1.0F, -1.0F, 1.0F);
            var vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEX));
            model.getChild("sled").render(pose, vc, light, OverlayTexture.NO_OVERLAY);
            if (sled.chests() >= 1) model.getChild("chest1").render(pose, vc, light, OverlayTexture.NO_OVERLAY);
            if (sled.chests() >= 2) model.getChild("chest2").render(pose, vc, light, OverlayTexture.NO_OVERLAY);
            if (sled.hasFurSeat()) model.getChild("seat").render(pose, vc, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
            super.render(sled, yaw, partialTicks, pose, buffers, light);
        }

        @Override
        public ResourceLocation getTextureLocation(Sled sled) {
            return TEX;
        }
    }

    // ---------------------------------------------------------------- медведь (модель белого медведя, своя текстура)

    public static class BearRenderer extends MobRenderer<net.harshwinter.entity.Bear,
            net.minecraft.client.model.PolarBearModel<net.harshwinter.entity.Bear>> {
        private static final ResourceLocation TEX = HarshWinter.id("textures/entity/bear.png");

        public BearRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new net.minecraft.client.model.PolarBearModel<>(
                    ctx.bakeLayer(net.minecraft.client.model.geom.ModelLayers.POLAR_BEAR)), 0.9F);
        }

        @Override
        public ResourceLocation getTextureLocation(net.harshwinter.entity.Bear entity) {
            return TEX;
        }

        @Override
        protected void scale(net.harshwinter.entity.Bear bear, PoseStack pose, float partialTicks) {
            pose.scale(1.15F, 1.15F, 1.15F);
            super.scale(bear, pose, partialTicks);
        }
    }

    private ModModels() {}
}
