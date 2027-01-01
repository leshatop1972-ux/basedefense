package com.lesha_top1972.basedefense.client.item;

import com.lesha_top1972.basedefense.client.skill.SkillRig;
import com.lesha_top1972.basedefense.client.weapon.fp.ArmRig;
import com.lesha_top1972.basedefense.item.SyringeItem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

/** Original two-handed injection choreography. No game-specific reference assets or camera lock. */
public final class SyringeRender {
    private static final Identifier WHITE = new Identifier("basedefense", "textures/fx/skill_white.png");
    private static final float FP_UNIT = .0625f, FP_LENGTH = 1.45f, FP_SCALE = .79f, TP_SCALE = .72f;
    private static final ArmRig.Sol FP_MAIN = new ArmRig.Sol(), FP_OFF = new ArmRig.Sol();
    private static final Map<AbstractClientPlayerEntity, ThirdPose> THIRD = new WeakHashMap<>();
    static final class ThirdPose {
        final SkillRig.WeaponArms arms = new SkillRig.WeaponArms();
        Vector3f grip, axis, contact;
        float time;
    }

    private SyringeRender() {}

    private static float age(LivingEntity player, float delta) {
        return Math.max(0, Math.min(SyringeItem.USE_TICKS,
                SyringeItem.USE_TICKS - player.getItemUseTimeLeft() + delta));
    }

    private static Vector3f v(float x, float y, float z) { return new Vector3f(x,y,z); }

    /** Camera-space hands have elbows and actual player skin, including sleeves / slim model. */
    public static boolean firstPerson(AbstractClientPlayerEntity p, Hand hand, float delta,
                                      MatrixStack matrices, VertexConsumerProvider buffers, int light) {
        if (!SyringeItem.injecting(p)) return false;
        if (hand != p.getActiveHand()) return true;
        SyringeItem item = (SyringeItem)p.getActiveItem().getItem();
        float t = age(p, delta);
        boolean mainRight = p.getMainArm() == Arm.RIGHT;
        float side = mainRight ? 1 : -1;
        FirstPose pose = sampleFirst(t, mainRight);
        ArmRig.draw(p,FP_OFF,v(0,1,0),v(-side,0,0),FP_UNIT,!mainRight,.9f,FP_LENGTH,
                matrices,buffers,light,OverlayTexture.DEFAULT_UV);
        drawSyringe(item,pose.grip(),pose.axis(),FP_SCALE,SyringeMotion.press(t),matrices,buffers,light,OverlayTexture.DEFAULT_UV);
        ArmRig.draw(p,FP_MAIN,v(side,.1f,.4f),v(side,0,0),FP_UNIT,mainRight,.9f,FP_LENGTH,
                matrices,buffers,light,OverlayTexture.DEFAULT_UV);
        return true;
    }

    record FirstPose(Vector3f grip,Vector3f axis,Vector3f contact,float mainStretch,float offStretch) {}
    static FirstPose sampleFirst(float t, boolean mainRight) {
        float lift = SyringeMotion.lift(t), approach = SyringeMotion.approach(t);
        float recoil = SyringeMotion.recoil(t);
        float side = mainRight ? 1 : -1;
        Vector3f shoulderMain = v(.30f*side,-.42f,.11f);
        Vector3f shoulderOff = v(-.30f*side,-.42f,.11f);
        Vector3f offGrip = v(-.39f*side,-.67f,-.35f).lerp(v(-.14f*side,-.27f,-.66f),lift);
        offGrip.add(.025f*side*approach,-.032f*recoil,-.015f*approach);
        Vector3f offHand = v(.28f*side,.12f,-1).normalize();
        ArmRig.solve(shoulderOff,offGrip,offHand,v(-.7f*side,-1,.22f),FP_UNIT,FP_LENGTH,null,FP_OFF);
        // Keep the tip on the visible surface of the forearm while the barrel moves with the breathing hand.
        Vector3f axisOff = new Vector3f(FP_OFF.w).sub(FP_OFF.e).normalize();
        Vector3f top = v(0,1,0).fma(-axisOff.y,axisOff).normalize();
        Vector3f contact = new Vector3f(FP_OFF.e).lerp(FP_OFF.w,.69f).fma(FP_UNIT*2.15f,top);
        Vector3f up = v(.43f*side,.87f,.21f).normalize();
        Vector3f axis = v(.14f*side,.97f,.18f).normalize().lerp(up,approach).normalize();
        Vector3f presenting = v(.35f*side,-.59f,-.36f).lerp(v(.18f*side,-.105f,-.64f),lift);
        Vector3f injecting = new Vector3f(contact).fma(7*FP_UNIT*FP_SCALE,up);
        Vector3f grip = presenting.lerp(injecting,approach);
        grip.add(0,.0025f*(float)Math.sin(t*.6)*approach,0);
        Vector3f mainHand = v(-.8f*side,-.12f,-.50f).normalize();
        ArmRig.solve(shoulderMain,grip,mainHand,v(.73f*side,-1,.15f),FP_UNIT,FP_LENGTH,axis,FP_MAIN);
        return new FirstPose(grip,axis,contact,FP_MAIN.k,FP_OFF.k);
    }

    /** World-space upper body pose. The same item-use tracker is visible to other players. */
    public static void pose(BipedEntityModel<?> model, LivingEntity entity) {
        if (!(model instanceof PlayerEntityModel<?> pm) || !(entity instanceof AbstractClientPlayerEntity p)) return;
        if (!SyringeItem.injecting(p)) { THIRD.remove(p); return; }
        ThirdPose state = THIRD.computeIfAbsent(p, k -> new ThirdPose());
        float t = age(p,MinecraftClient.getInstance().getTickDelta());
        sampleThird(pm,t,p.getMainArm() == Arm.RIGHT,state);
    }

    static void sampleThird(PlayerEntityModel<?> pm,float t,boolean mainRight,ThirdPose state) {
        float lift = SyringeMotion.lift(t), approach = SyringeMotion.approach(t);
        float side = mainRight ? -1 : 1;
        // A small head dip and torso tilt; legs retain normal locomotion.
        pm.body.pitch += .085f*lift;
        pm.head.pitch += .18f*lift + .10f*approach;
        pm.hat.copyTransform(pm.head);
        pm.jacket.copyTransform(pm.body);
        Matrix3f torso = new Matrix3f().rotateZ(pm.body.roll).rotateY(pm.body.yaw).rotateX(pm.body.pitch);
        Vector3f neck = v(pm.body.pivotX,pm.body.pivotY,pm.body.pivotZ);
        Vector3f shR = torso.transform(v(-6,2,0)).add(neck);
        Vector3f shL = torso.transform(v(6,2,0)).add(neck);
        Vector3f off = torso.transform(v(-side*6,10,-1).lerp(v(-side*2.5f,7,-6.8f),lift)
                .add(0,.32f*SyringeMotion.recoil(t),0)).add(neck);
        Vector3f present = torso.transform(v(side*6,10,-1).lerp(v(side*3.4f,4.6f,-6.7f),lift)).add(neck);
        state.arms.pose(pm,torso,shR,shL,mainRight?present:off,mainRight?off:present,.18f*lift,.25f,.18f);
        Vector3f contact = state.arms.forearmSurface(!mainRight);
        Vector3f injectAxis = torso.transform(v(side*.67f,-.73f,-.12f).normalize());
        Vector3f grip = new Vector3f(present).lerp(new Vector3f(contact).fma(7*TP_SCALE,injectAxis),approach);
        state.arms.pose(pm,torso,shR,shL,mainRight?grip:off,mainRight?off:grip,.18f*lift,.25f,.18f);
        state.grip = state.arms.handCenter(mainRight);
        state.axis = torso.transform(v(side*.15f,-.98f,-.10f).normalize()).lerp(injectAxis,approach).normalize();
        state.contact = contact;
        state.time = t;
    }

    public static boolean thirdPerson(LivingEntity entity, Arm arm, MatrixStack matrices,
                                      VertexConsumerProvider buffers, int light) {
        if (!(entity instanceof AbstractClientPlayerEntity p) || !SyringeItem.injecting(p)) return false;
        ThirdPose state = THIRD.get(p);
        if (state == null || state.grip == null) return false;
        if (arm != p.getMainArm()) return true;
        int overlay = LivingEntityRenderer.getOverlay(p,0);
        state.arms.draw(p,matrices,buffers,light,overlay);
        drawSyringe((SyringeItem)p.getActiveItem().getItem(),new Vector3f(state.grip).mul(1/16f),state.axis,
                TP_SCALE,SyringeMotion.press(state.time),matrices,buffers,light,overlay);
        return true;
    }

    // Solid, faceted medical cartridge with an open inspection window, independent plunger and color-coded guard.
    // Local geometry is in the same 16-pixel space as the inventory model, with the tip 7 px below the grip.
    private static void drawSyringe(SyringeItem item, Vector3f grip, Vector3f axis, float scale, float press,
                                    MatrixStack matrices, VertexConsumerProvider buffers,int light,int overlay) {
        matrices.push();
        matrices.translate(grip.x,grip.y,grip.z);
        matrices.multiply(new Quaternionf().rotationTo(v(0,1,0),axis));
        matrices.scale(scale/16,scale/16,scale/16);
        Mesh m = new Mesh(matrices.peek(),buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(WHITE)),light,overlay);
        int color = switch (item.formula()) {
            case ADRENALINE -> 0xe9aa42;
            case NEUROSTIM -> 0x4ab7ce;
            case OVERDRIVE -> 0xd95368;
        };
        m.box(-.20f,-7,-.20f,.20f,-3.9f,.20f,0xc0d1dc);
        m.box(-.47f,-4.25f,-.47f,.47f,-3.15f,.47f,0x596c78);
        m.box(-1.43f,-3.35f,-1.43f,1.43f,-2.70f,1.43f,0xdbe4df);
        m.box(-1.18f,-2.70f,-1.18f,1.18f,2.4f,1.18f,0x344953); // backing
        float fluidTop = 2.26f - press*4.70f;
        m.box(-.86f,-2.64f,-1.30f,.86f,fluidTop,-.82f,color);
        m.box(-.86f,-2.64f,.82f,.86f,fluidTop,1.30f,color);
        m.box(-1.30f,-2.64f,-.72f,-.82f,fluidTop,.72f,color);
        m.box(.82f,-2.64f,-.72f,1.30f,fluidTop,.72f,color);
        for (int x : new int[]{-1,1}) for(int z : new int[]{-1,1})
            m.box(x*1.16f-.26f,-2.68f,z*1.16f-.26f,x*1.16f+.26f,2.45f,z*1.16f+.26f,0xb7c9cb);
        for(int i=0;i<4;i++) {
            float y=-1.95f+i*1.02f;
            m.box(-1.16f,y,-1.34f,-.48f,y+.095f,-1.30f,0xe6e9df);
            m.box(.48f,y,1.30f,1.16f,y+.095f,1.34f,0xe6e9df);
        }
        m.box(-1.56f,2.38f,-1.56f,1.56f,3.04f,1.56f,0xdbe4df);
        m.box(-2.28f,2.46f,-.64f,2.28f,3.02f,.64f,0x52636c);
        m.box(-.74f,3.04f,-.74f,.74f,7.40f-press*3.9f,.74f,0xa9bbc0);
        float topY=7.40f-press*3.9f;
        m.box(-1.72f,topY,-1.46f,1.72f,topY+.56f,1.46f,0x293d45);
        m.box(-1.48f,topY+.56f,-1.20f,1.48f,topY+.78f,1.20f,color);
        matrices.pop();
    }

    private record Mesh(MatrixStack.Entry entry, VertexConsumer out, int light, int overlay) {
        void box(float x0,float y0,float z0,float x1,float y1,float z1,int color) {
            // Different face brightness preserves the small shape in distant third-person views.
            face(color,0,0,-1,x0,y0,z0,x0,y1,z0,x1,y1,z0,x1,y0,z0);
            face(color,0,0,1,x1,y0,z1,x1,y1,z1,x0,y1,z1,x0,y0,z1);
            face(color,-1,0,0,x0,y0,z1,x0,y1,z1,x0,y1,z0,x0,y0,z0);
            face(color,1,0,0,x1,y0,z0,x1,y1,z0,x1,y1,z1,x1,y0,z1);
            face(color,0,-1,0,x0,y0,z1,x0,y0,z0,x1,y0,z0,x1,y0,z1);
            face(color,0,1,0,x0,y1,z0,x0,y1,z1,x1,y1,z1,x1,y1,z0);
        }
        void face(int color,float nx,float ny,float nz,float... xyz) {
            float shade=ny>0?1f:ny<0?.69f:nx!=0?.84f:.94f;
            int r=(int)((color>>16&255)*shade),g=(int)((color>>8&255)*shade),b=(int)((color&255)*shade);
            for (int i=0;i<xyz.length;i+=3) out.vertex(entry.getPositionMatrix(),xyz[i],xyz[i+1],xyz[i+2])
                    .color(r,g,b,255).texture(.5f,.5f).overlay(overlay).light(light)
                    .normal(entry.getNormalMatrix(),nx,ny,nz).next();
        }
    }
}
