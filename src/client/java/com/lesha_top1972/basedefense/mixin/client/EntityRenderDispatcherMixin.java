package com.lesha_top1972.basedefense.mixin.client;

import com.lesha_top1972.basedefense.client.skill.EffectBillboard;
import com.lesha_top1972.basedefense.client.skill.SkillRig;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Надстройки над любой отрисованной сущностью (у кого свой рендерер — тоже): значки эффектов навыков над врагами
 * и кольцо/аура стойки навыка у игроков. Матрица здесь — начало мира с поправкой на камеру, поэтому сдвигаемся к сущности.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {

    @Inject(method = "render(Lnet/minecraft/entity/Entity;DDDFFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At("TAIL"))
    private void basedefense$skillOverlays(Entity entity, double x, double y, double z, float yaw, float tickDelta,
                                           MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
                                           CallbackInfo ci) {
        if (!(entity instanceof LivingEntity living)) {
            return;
        }
        matrices.push();
        matrices.translate(x, y, z);
        EffectBillboard.render(living, matrices, vertexConsumers, x, y, z, tickDelta);
        SkillRig.renderAura(living, tickDelta, matrices, vertexConsumers);
        matrices.pop();
    }
}
