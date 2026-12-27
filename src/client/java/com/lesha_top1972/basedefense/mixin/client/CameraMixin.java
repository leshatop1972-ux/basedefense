package com.lesha_top1972.basedefense.mixin.client;

import com.lesha_top1972.basedefense.client.skill.MotionStudio;
import com.lesha_top1972.basedefense.client.fx.CameraShake;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Лёгкая тряска камеры (удары «Громового тигра»): после расчёта камеры чуть сдвигаем yaw/pitch. */
@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    public abstract float getYaw();

    @Shadow
    public abstract float getPitch();

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    protected abstract void setPos(double x, double y, double z);

    @Shadow
    public abstract net.minecraft.util.math.Vec3d getPos();

    @Shadow private double clipToSpace(double distance) { throw new AssertionError(); }
    @Shadow protected abstract void moveBy(double x,double y,double z);

    @Inject(method = "update", at = @At("TAIL"))
    private void basedefense$shake(BlockView area, Entity focusedEntity, boolean thirdPerson, boolean inverseView,
                                   float tickDelta, CallbackInfo ci) {
        float dy = CameraShake.yaw(tickDelta);
        float dp = CameraShake.pitch(tickDelta);
        if (!inverseView && focusedEntity != null && focusedEntity == net.minecraft.client.MinecraftClient.getInstance().player) {
            if (thirdPerson) {
                var shot=com.lesha_top1972.basedefense.client.skill.SkillView.view(focusedEntity,tickDelta);
                if (shot!=null) {
                    var pivot=shot.pivot();
                    setPos(pivot.x,pivot.y,pivot.z);
                    setRotation(shot.yaw(),shot.pitch());
                    moveBy(-clipToSpace(shot.distance()),0,0);
                    if(shot.cinematic()) return;
                } else {
                    var combat=com.lesha_top1972.basedefense.client.weapon.SpearView.frame(area,focusedEntity,getYaw(),getPitch(),tickDelta);
                    if(combat!=null){
                        var pos=combat.position();
                        setPos(pos.x,pos.y,pos.z);
                        setRotation(combat.yaw(),combat.pitch());
                    }
                }
            }
            var origin = getPos();
            var follow = com.lesha_top1972.basedefense.client.skill.CounterFx.follow(origin, thirdPerson);
            if (follow != origin) setPos(follow.x, follow.y, follow.z);
            if (!thirdPerson) {
                float[] shot=com.lesha_top1972.basedefense.client.weapon.CleaverClient.strengthCamera();
                if (shot!=null) {
                    double angle=Math.toRadians(getYaw());
                    var eye=getPos();
                    var dest=eye.add(-Math.cos(angle)*shot[2],shot[1],-Math.sin(angle)*shot[2]);
                    var ray=new net.minecraft.world.RaycastContext(eye,dest,
                            net.minecraft.world.RaycastContext.ShapeType.VISUAL,
                            net.minecraft.world.RaycastContext.FluidHandling.NONE,focusedEntity);
                    if (area.raycast(ray).getType()==net.minecraft.util.hit.HitResult.Type.MISS)
                        setPos(dest.x,dest.y,dest.z);
                    dp+=shot[3];
                    dy+=shot[4];
                }
                float dip = MotionStudio.dip(focusedEntity.getId());
                var pos = getPos();
                if (dip != 0) setPos(pos.x, pos.y + dip, pos.z);
            }
            dy += MotionStudio.camera(focusedEntity.getId(),true,thirdPerson);
            dp += MotionStudio.camera(focusedEntity.getId(),false,thirdPerson);
        }
        if (dy != 0f || dp != 0f) {
            this.setRotation(this.getYaw() + dy, this.getPitch() + dp);
        }
    }
}
