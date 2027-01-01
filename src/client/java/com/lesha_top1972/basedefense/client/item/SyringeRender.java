package com.lesha_top1972.basedefense.client.item;

import com.lesha_top1972.basedefense.client.skill.SkillRig;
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
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

/** Flat held sprite for the owner, world-space injection for observers. */
public final class SyringeRender {
    private static final Identifier WHITE = new Identifier("basedefense", "textures/fx/skill_white.png");
    private static final Identifier HAND = new Identifier("basedefense", "textures/item/syringe_hand.png");
    private static final float TP_SCALE = .72f;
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

    /** Keep the same first-person grip when idle, at entry and at the end of use. */
    public static boolean firstPerson(AbstractClientPlayerEntity p, Hand hand, ItemStack displayed, float delta,
                                      float equipProgress, float swingProgress, MatrixStack matrices,
                                      VertexConsumerProvider buffers, int light) {
        boolean active = SyringeItem.injecting(p);
        if (active && hand != p.getActiveHand()) return true;
        if (!active && hand != Hand.MAIN_HAND) return false;
        ItemStack stack = active ? p.getActiveItem() : displayed;
        if (!(stack.getItem() instanceof SyringeItem item)) return false;
        float t = active ? age(p, delta) : 0;
        boolean mainRight = p.getMainArm() == Arm.RIGHT;
        drawFlat(item.formula(), t, mainRight, active ? 0 : equipProgress, active ? 0 : swingProgress,
                matrices, buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(HAND)), light);
        return true;
    }

    static void drawFlat(SyringeItem.Formula formula, float t, boolean right, float equip, float swing,
                         MatrixStack matrices, VertexConsumer out, int light) {
        float side = right ? 1 : -1;
        float reach = SyringeMotion.ease(t, 0, 32) * (1 - SyringeMotion.ease(t, 62, 80));
        float length = .39f * (1 + .32f * reach - .07f * SyringeMotion.press(t) * reach);
        float motion = (float)Math.sin(Math.sqrt(swing) * Math.PI);
        // Anchor the plunger end. Only the long axis stretches towards the needle.
        matrices.push();
        matrices.translate(side * (.48f - .055f * motion), -.435f - .55f * equip - .06f * motion, -.77f);
        matrices.multiply(new Quaternionf().rotationZ(side * .67f));
        float u = switch (formula) {
            case ADRENALINE -> 0f;
            case NEUROSTIM -> 1f/3;
            case OVERDRIVE -> 2f/3;
        };
        var entry = matrices.peek();
        corner(entry,out,light,-.0585f,0,u,1);
        corner(entry,out,light, .0585f,0,u+1f/3,1);
        corner(entry,out,light, .0585f,length,u+1f/3,0);
        corner(entry,out,light,-.0585f,length,u,0);
        matrices.pop();
    }

    private static void corner(MatrixStack.Entry entry, VertexConsumer out, int light,
                               float x, float y, float u, float v) {
        out.vertex(entry.getPositionMatrix(),x,y,0).color(255,255,255,255).texture(u,v)
                .overlay(OverlayTexture.DEFAULT_UV).light(light).normal(entry.getNormalMatrix(),0,0,1).next();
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
        drawGeometry(item.formula(),grip,axis,scale,press,matrices,
                buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(WHITE)),light,overlay);
    }

    static void drawGeometry(SyringeItem.Formula formula, Vector3f grip, Vector3f axis, float scale, float press,
                             MatrixStack matrices, VertexConsumer out, int light, int overlay) {
        matrices.push();
        matrices.translate(grip.x,grip.y,grip.z);
        matrices.multiply(new Quaternionf().rotationTo(v(0,1,0),axis));
        matrices.scale(scale/16,scale/16,scale/16);
        Mesh m = new Mesh(matrices.peek(),out,light,overlay);
        int color = switch (formula) {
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
