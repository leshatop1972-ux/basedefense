package com.lesha_top1972.basedefense.client.item;

import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.PlayerModelPart;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

/** Vanilla arm UV layout and sleeve layers, built once and moved as rigid geometry. */
final class SyringeViewArms {
    private SyringeViewArms() {}

    private static final class Parts {
        // arm / slim / sleeve — no mutable pose belongs to the baked model.
        private static final ModelPart[][][] MODELS = bake();
        private static ModelPart[][][] bake() {
            ModelPart[][][] result = new ModelPart[2][2][2];
            for (int r=0;r<2;r++) for (int s=0;s<2;s++) for (int layer=0;layer<2;layer++) {
                boolean right = r == 1, sleeve = layer == 1;
                int width = s == 1 ? 3 : 4;
                int u = right ? 40 : sleeve ? 48 : 32;
                int v = right ? sleeve ? 32 : 16 : 48;
                ModelData data = new ModelData();
                data.getRoot().addChild("arm", ModelPartBuilder.create().uv(u,v)
                        .cuboid(-width/2f,0,-2,width,12,4,new Dilation(sleeve?SyringeViewMotion.SLEEVE:0)), ModelTransform.NONE);
                result[r][s][layer] = TexturedModelData.of(data,64,64).createModel().getChild("arm");
            }
            return result;
        }
    }

    static void draw(AbstractClientPlayerEntity player, SyringeViewMotion.ArmFrame arm, boolean right,
                     MatrixStack matrices, VertexConsumerProvider buffers, int light) {
        if (player.isInvisible()) return;
        boolean slim = "slim".equals(player.getModel());
        Identifier skin = player.getSkinTexture();
        drawLayer(arm,right,slim,false,matrices,buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(skin)),light);
        if (player.isPartVisible(right?PlayerModelPart.RIGHT_SLEEVE:PlayerModelPart.LEFT_SLEEVE)) {
            drawLayer(arm,right,slim,true,matrices,buffers.getBuffer(RenderLayer.getEntityTranslucent(skin)),light);
        }
    }

    /** Shared by the game and the geometry regression check. */
    static void drawLayer(SyringeViewMotion.ArmFrame arm, boolean right, boolean slim, boolean sleeve,
                          MatrixStack matrices, VertexConsumer out, int light) {
        ModelPart part = Parts.MODELS[right?1:0][slim?1:0][sleeve?1:0];
        matrices.push();
        matrices.translate(arm.origin().x,arm.origin().y,arm.origin().z);
        Matrix3f basis = new Matrix3f().setColumn(0,arm.across())
                .setColumn(1,arm.direction()).setColumn(2,arm.normal());
        matrices.multiply(new Quaternionf().setFromNormalized(basis));
        matrices.scale(16*SyringeViewMotion.PIXEL,16*SyringeViewMotion.LENGTH_PIXEL,16*SyringeViewMotion.PIXEL);
        part.render(matrices,out,light,OverlayTexture.DEFAULT_UV);
        matrices.pop();
    }
}
