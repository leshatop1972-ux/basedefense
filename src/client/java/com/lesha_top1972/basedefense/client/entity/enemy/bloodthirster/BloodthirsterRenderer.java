package com.lesha_top1972.basedefense.client.entity.enemy.bloodthirster;

import com.lesha_top1972.basedefense.client.entity.bedrock.AssetGroups;
import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.client.entity.bedrock.WeaponFeature;
import com.lesha_top1972.basedefense.entity.enemy.bloodthirster.BloodthirsterEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.RotationAxis;

/** Отрисовка «Кровожада»: текстура и светящаяся маска по фазе (2‑я — *_p2). */
public class BloodthirsterRenderer extends MobEntityRenderer<BloodthirsterEntity, BloodthirsterModel> {

    public static final EntityModelLayer LAYER =
            new EntityModelLayer(new Identifier(Basedefense.MOD_ID, "bloodthirster"), "main");

    private static final Identifier TEX1 = tex("bloodthirster");
    private static final Identifier TEX2 = tex("bloodthirster_p2");
    private static final Identifier GLOW1 = tex("bloodthirster_glowmask");
    private static final Identifier GLOW2 = tex("bloodthirster_p2_glowmask");
    public static final EntityModelLayer SWORD =
            new EntityModelLayer(new Identifier(Basedefense.MOD_ID, "bloodthirster_sword"), "main");
    private static final Identifier SWORD_TEX = tex("bloodthirster_sword");
    private static final Identifier SWORD_GLOW = tex("bloodthirster_sword_glowmask");

    private static Identifier tex(String name) {
        return new Identifier(Basedefense.MOD_ID, AssetGroups.texture(name + ".png"));
    }

    public BloodthirsterRenderer(EntityRendererFactory.Context context) {
        super(context, new BloodthirsterModel(context.getPart(LAYER)), 1.4f);
        this.addFeature(new PhaseGlow(this));
        this.addFeature(new CrimsonRibbon(this));
        // мечи — отдельные модели в правой (0) и левой (1) руке
        this.addFeature(new WeaponFeature<>(this, context.getPart(SWORD), SWORD_TEX, SWORD_GLOW, 0));
        this.addFeature(new WeaponFeature<>(this, context.getPart(SWORD), SWORD_TEX, SWORD_GLOW, 1));
    }

    @Override
    protected void setupTransforms(BloodthirsterEntity entity, MatrixStack matrices, float age, float yaw, float delta) {
        super.setupTransforms(entity, matrices, age, entity.displayYaw(yaw,delta), delta);
    }

    @Override
    public void render(BloodthirsterEntity entity,float yaw,float delta,MatrixStack stack,
                       VertexConsumerProvider buffers,int light) {
        super.render(entity,yaw,delta,stack,buffers,light);
        if (!entity.clashOpen() || !entity.isAlive()) return;
        stack.push();
        stack.translate(0,entity.getHeight()+1.12,0);
        stack.multiply(dispatcher.getRotation());
        float size=.54f+.07f*(float)Math.sin((entity.age+delta)*.85);
        stack.scale(size,size,size);
        for (int i=0;i<4;i++) {
            stack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(90));
            var mesh=new CrimsonRibbon.Mesh(stack.peek().getPositionMatrix(),buffers.getBuffer(CrimsonRibbon.LAYER));
            mesh.strip(new Vec3d(-.76,0,0),new Vec3d(0,.76,0),new Vec3d(.048,-.048,0),0xffae31,255);
            mesh.quad(new Vec3d(-.115,.39,0),new Vec3d(0,1.15,0),new Vec3d(.115,.39,0),
                    new Vec3d(0,.075,0),0xffedaa,255);
        }
        stack.pop();
    }

    /** Модель огромная: ×1.3 (хитбокс 1.6×4.0 подобран под этот масштаб). */
    @Override
    protected void scale(BloodthirsterEntity entity, MatrixStack matrices, float amount) {
        float k = BloodthirsterEntity.MODEL_SCALE;
        matrices.scale(k, k, k);
    }

    @Override
    public Identifier getTexture(BloodthirsterEntity entity) {
        return entity.isPhase2() ? TEX2 : TEX1;
    }

    /** Светящиеся глаза, прожилки, кромки мечей — маска текущей фазы. */
    static class PhaseGlow extends FeatureRenderer<BloodthirsterEntity, BloodthirsterModel> {
        PhaseGlow(FeatureRendererContext<BloodthirsterEntity, BloodthirsterModel> context) {
            super(context);
        }

        @Override
        public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
                           BloodthirsterEntity entity, float limbAngle, float limbDistance, float tickDelta,
                           float animationProgress, float headYaw, float headPitch) {
            if (entity.frenzy()) {
                matrices.push();
                for (int i=0;i<4;i++) getContextModel().handChain(0)[i].rotate(matrices);
                matrices.translate(0,-.71,-.38);
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180));
                BloodKnotRenderer.heart(matrices,vertexConsumers,animationProgress,.54f,1);
                matrices.pop();
            }
            VertexConsumer vc = vertexConsumers.getBuffer(RenderLayer.getEyes(entity.isPhase2() ? GLOW2 : GLOW1));
            this.getContextModel().render(matrices, vc, 0xF00000, OverlayTexture.DEFAULT_UV, 1f, 1f, 1f, 1f);
        }
    }
}
