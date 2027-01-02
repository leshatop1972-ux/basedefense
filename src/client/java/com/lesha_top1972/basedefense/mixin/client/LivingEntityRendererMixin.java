package com.lesha_top1972.basedefense.mixin.client;
import com.lesha_top1972.basedefense.client.weapon.SpearClient;

import com.lesha_top1972.basedefense.entity.enemy.curb.CurbEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Боря228 после смерти ещё ~14 с стоит на колене (пока играет звук смерти) — красная подсветка урона
 * держится только первые полсекунды, а не всё это время.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {

    @Inject(method="render(Lnet/minecraft/entity/LivingEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at=@At("HEAD"),cancellable=true)
    private void basedefense$nearShoulder(LivingEntity entity,float yaw,float tickDelta,MatrixStack matrices,
            net.minecraft.client.render.VertexConsumerProvider buffers,int light,CallbackInfo ci) {
        if(com.lesha_top1972.basedefense.client.weapon.SpearView.insideModel(entity))ci.cancel();
    }

    // Vanilla turns the torso toward the strafe velocity. The cleaver needs to face the victim instead.
    @Inject(method="setupTransforms",at=@At("TAIL"))
    private void basedefense$faceStrike(LivingEntity entity,MatrixStack m,float anim,float bodyYaw,float delta,CallbackInfo ci) {
        if (!(entity instanceof net.minecraft.client.network.AbstractClientPlayerEntity p)) return;
        SpearClient.face(p,m,bodyYaw,delta);
        com.lesha_top1972.basedefense.client.weapon.HammerClient.face(p,m,bodyYaw,delta);
        com.lesha_top1972.basedefense.client.weapon.BloodBladesClient.face(p,m,bodyYaw,delta);
        float t=com.lesha_top1972.basedefense.client.skill.SkillClient.cinematicAge(p.getId());
        if (t<0 || !p.isAlive()) return;
        float yaw=net.minecraft.util.math.MathHelper.lerpAngleDegrees(delta,p.prevHeadYaw,p.headYaw);
        float turn=net.minecraft.util.math.MathHelper.wrapDegrees(bodyYaw-yaw);
        int length=com.lesha_top1972.basedefense.client.skill.SkillClient.stormAge(p.getId())>=0?com.lesha_top1972.basedefense.skill.Skill.STORM_WING.duration:com.lesha_top1972.basedefense.client.skill.SkillClient.ringAge(p.getId())>=0?com.lesha_top1972.basedefense.skill.Skill.METAL_RING.duration:com.lesha_top1972.basedefense.client.skill.SkillClient.rift(p.getId())?com.lesha_top1972.basedefense.skill.SeveranceSequence.RIFT_LENGTH:com.lesha_top1972.basedefense.client.skill.SkillClient.sliceAge(p.getId())>=0
                ?com.lesha_top1972.basedefense.skill.SeveranceSequence.LENGTH:com.lesha_top1972.basedefense.skill.TestSequence.LENGTH;
        if(com.lesha_top1972.basedefense.client.skill.SkillClient.handAge(p.getId())>=0
                || com.lesha_top1972.basedefense.client.skill.SkillClient.bloodAge(p.getId())>=0)
            length=com.lesha_top1972.basedefense.skill.Skill.byOrdinal(
                    com.lesha_top1972.basedefense.client.skill.SkillClient.skillOf(p.getId())).duration;
        float weight=Math.min(1,Math.min(t/6,(length-t)/7));
        m.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotationDegrees(turn*weight));
    }

    @Inject(method = "getOverlay", at = @At("HEAD"), cancellable = true)
    private static void basedefense$curbDeathOverlay(LivingEntity entity, float whiteOverlayProgress,
                                                     CallbackInfoReturnable<Integer> cir) {
        if (entity instanceof CurbEntity && entity.deathTime > 10 && entity.hurtTime <= 0) {
            cir.setReturnValue(OverlayTexture.packUv(OverlayTexture.getU(whiteOverlayProgress), OverlayTexture.getV(false)));
        }
    }
}
