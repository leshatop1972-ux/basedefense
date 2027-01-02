package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.skill.Skill;
import com.lesha_top1972.basedefense.weapon.CleaverCombat;
import com.lesha_top1972.basedefense.weapon.KatanaCombat;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3f;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Позы навыков («Блок», «Блок‑Тремор») на блочных руках с локтями: корпус, ноги, руки от 3‑го и 1‑го лица.
 * Числа поз — в SkillRigKeys (генерируется tools/skill_rig_gen.py). Ванильные руки на время позы прячем (броню на них
 * оставляем), а свои рисует SkillArmsFeature.
 */
public final class SkillRig {

    /** Optional ankle and boot frame supplied by a weapon with authored footwork. */
    public record LegPose(Vector3f hip,Vector3f ankle,Vector3f side,Vector3f down,float weight){}

    /** Two-bone weapon grip, shared skin, sleeves and shoulder armour with skill poses. */
    public static final class WeaponArms {
        private final BlockyArm.Sol right=new BlockyArm.Sol(), left=new BlockyArm.Sol();

        public void pose(PlayerEntityModel<?> model, Matrix3f torso, Vector3f r, Vector3f l,
                         Vector3f targetR, Vector3f targetL, float roll) {
            pose(model,torso,r,l,targetR,targetL,roll,0,0);
        }

        public void pose(PlayerEntityModel<?> model, Matrix3f torso, Vector3f r, Vector3f l,
                         Vector3f targetR, Vector3f targetL, float roll,float elbow,float leftElbow) {
            solve(model.rightArm,right,torso,r,targetR,-1,roll,elbow);
            solve(model.leftArm,left,torso,l,targetL,1,-roll*.6f,leftElbow);
            model.rightSleeve.visible=model.leftSleeve.visible=false;
        }

        static void solve(ModelPart part, BlockyArm.Sol arm, Matrix3f torso,
                                  Vector3f shoulder, Vector3f grip, int sign, float roll,float elbow) {
            Vector3f forward=torso.transform(new Vector3f(0,0,-1));
            Vector3f outer=torso.transform(new Vector3f(sign,0,0));
            Vector3f pole=torso.transform(new Vector3f((.62f+elbow)*sign,1,.24f));
            // Solver ends at the knuckles. The handle passes through the palm.
            Vector3f end=new Vector3f(grip);
            arm.wrist=roll;
            for(int i=0;i<3;i++) {
                BlockyArm.solve(shoulder,end,pole,forward,outer,1,1,arm);
                end.set(arm.t).sub(arm.e).normalize(1.45f).add(grip);
            }
            if (part==null) return;
            Matrix3f upper=new Matrix3f();
            basis(new Vector3f(arm.e).sub(arm.s),new Vector3f(arm.side).mul(sign),upper);
            Vector3f angles=new Vector3f();
            euler(upper,angles);
            set(new Vector3f(shoulder).sub(upper.getColumn(0,new Vector3f()).mul(sign)),angles,part);
            part.yScale=.5f;
            part.visible=false;
        }

        /** The rendered hand and a point on the upper surface of the opposite forearm, in model pixels. */
        public Vector3f handCenter(boolean rightHand) {
            BlockyArm.Sol arm=rightHand?right:left;
            return new Vector3f(arm.t).fma(-1.45f,new Vector3f(arm.t).sub(arm.e).normalize());
        }

        public Vector3f forearmSurface(boolean rightHand) {
            BlockyArm.Sol arm=rightHand?right:left;
            Vector3f axis=new Vector3f(arm.t).sub(arm.e).normalize();
            Vector3f top=new Vector3f(0,-1,0).fma(axis.y,axis);
            if(top.lengthSquared()<.0001f)top.set(0,0,-1).fma(axis.z,axis);
            return new Vector3f(arm.e).lerp(arm.t,.56f).fma(2.15f,top.normalize());
        }

        private LegPose frontLeg,backLeg;
        public void articulated(PlayerEntityModel<?> model,LegPose front,LegPose back){
            DIRTY.add(model);
            bent=false;
            frontLeg=front;backLeg=back;
            if(front!=null && back!=null){
                model.leftLeg.visible=model.rightLeg.visible=false;
                model.leftPants.visible=model.rightPants.visible=false;
            }
        }

        private boolean bent;
        private float hip,depth,leftZ,rightZ,lift,spread;

        public void stance(PlayerEntityModel<?> model, AbstractClientPlayerEntity player,float plant,
                           float hipY,float hipZ,float front,float back,float heel,float width) {
            DIRTY.add(model);
            frontLeg=backLeg=null;
            bent=plant>.96f && !player.isInSneakingPose()
                    && player.getEquippedStack(net.minecraft.entity.EquipmentSlot.LEGS).isEmpty()
                    && player.getEquippedStack(net.minecraft.entity.EquipmentSlot.FEET).isEmpty();
            if(!bent) return;
            hip=hipY;
            depth=hipZ;
            leftZ=hipZ+front;
            rightZ=hipZ+back;
            lift=heel;
            spread=width;
            model.leftLeg.visible=model.rightLeg.visible=false;
            model.leftPants.visible=model.rightPants.visible=false;
        }

        public void silhouette(AbstractClientPlayerEntity player, MatrixStack m,
                               net.minecraft.client.render.VertexConsumer vc,int light,int overlay) {
            boolean slim="slim".equals(player.getModel());
            BlockyArm.render(right,1,true,slim,1,0,1,false,m,vc,light,overlay);
            BlockyArm.render(left,1,false,slim,1,0,1,false,m,vc,light,overlay);
        }

        public void draw(AbstractClientPlayerEntity player, MatrixStack m, VertexConsumerProvider vcp,
                         int light, int overlay) {
            m.push();
            m.scale(1/16f,1/16f,1/16f);
            if(frontLeg!=null && backLeg!=null && !player.isInvisible()){
                BlockyArm.articulatedLeg(player,false,frontLeg,m,vcp,light,overlay);
                BlockyArm.articulatedLeg(player,true,backLeg,m,vcp,light,overlay);
            }
            if(bent && !player.isInvisible()) {
                BlockyArm.leg(player,false,hip,depth,leftZ,0,spread,m,vcp,light,overlay);
                BlockyArm.leg(player,true,hip,depth,rightZ,lift,spread,m,vcp,light,overlay);
            }
            BlockyArm.draw(player,right,1,true,1,1,m,vcp,light,overlay);
            BlockyArm.draw(player,left,1,false,1,1,m,vcp,light,overlay);
            m.pop();
        }
    }

    private static final Map<Integer, St> STATES = new HashMap<>();
    /** Модели, у которых мы сдвинули опоры тела и головы (ваниль их не сбрасывает). */
    private static final Set<Object> DIRTY = Collections.newSetFromMap(new WeakHashMap<>());
    private static final BlockyArm.Sol FP_R = new BlockyArm.Sol();
    private static final BlockyArm.Sol FP_L = new BlockyArm.Sol();

    /** Состояние позы игрока на этот кадр. */
    static final class St {
        final BlockyArm.Sol r = new BlockyArm.Sol();
        final BlockyArm.Sol l = new BlockyArm.Sol();
        final Vector3f outR = new Vector3f();
        final Vector3f outL = new Vector3f();
        boolean posed;
        int skill = -1;
        float counter = -1f;
        float weight;
        boolean planted, torso;
        final Vector3f neck = new Vector3f();
        float pelvis;
        float hipY, hipZ, stance, leftFoot, rightFoot, leftLift, rightLift;
        /** Шлейф кулака: {время, кулак xyz, основание xyz}. */
        final ArrayDeque<float[]> trail = new ArrayDeque<>();
    }

    private SkillRig() {
    }

    static void clear() { STATES.clear(); }

    public static void init() {
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
            if (entityRenderer instanceof PlayerEntityRenderer pr) {
                helper.register(new SkillArmsFeature(pr));
            }
        });
    }

    /** Поза из таблицы: покой → стойка по весу w (у «Блок‑Тремора» — ещё контратака); push — толчок рук при приёме удара. */
    static float[] pose(float[][] table, int skill, float w, float ct, float push, int n) {
        if (skill == Skill.BLOCK_TREMOR.ordinal()) {
            return Motion.sample(table, w, ct, n);
        }
        float[] v = new float[n];
        float[] rest = table[SkillRigKeys.REST];
        float[] g = table[SkillRigKeys.BLOCK];
        for (int i = 0; i < n; i++) {
            v[i] = rest[i] + (g[i] - rest[i]) * w;
        }
        // Sweep out and forward before crossing, with a staggered leading arm.
        float arc = 4*w*(1-w);
        float side = n==18 ? .105f : -1.7f;
        v[0] += side*arc;
        v[9] -= side*arc;
        v[10] += (n==18 ? .055f : -1.1f)*arc;
        v[2] -= (n==18 ? .105f : 2.1f)*arc;
        v[11] -= (n==18 ? .08f : 1.45f)*arc;
        v[2] -= push;
        v[11] -= push;
        return v;
    }

    private static boolean ours(int skill) {
        return skill==Skill.BLOOD_SQUALL.ordinal() || Skill.handAction(skill) || skill == Skill.BLOCK.ordinal() || skill == Skill.BLOCK_TREMOR.ordinal();
    }

    public static boolean usesHands(AbstractClientPlayerEntity pl) {
        int id=pl.getId();
        return ours(SkillClient.skillOf(id)) && SkillClient.weight(id)>.001f &&
                !pl.hasVehicle() && !pl.isFallFlying() && !pl.isSwimming() && !pl.isSleeping();
    }

    private static Vector3f vec(float[] a) {
        return new Vector3f(a[0], a[1], a[2]);
    }

    private static Vector3f vec(float[] a, int i) {
        return new Vector3f(a[i], a[i + 1], a[i + 2]);
    }

    /** Идёт поза навыка у этого игрока (3‑е лицо): предметы в руках не рисуем. */
    public static boolean overrides(LivingEntity entity) {
        St st = STATES.get(entity.getId());
        return st != null && st.posed;
    }

    static St state(int id) {
        return STATES.get(id);
    }

    // =====================================================================
    // 3‑е лицо (из BipedEntityModelMixin, после ванильных поз и поз оружия)
    // =====================================================================
    public static void applyModel(BipedEntityModel<?> model, LivingEntity entity) {
        if (!(model instanceof PlayerEntityModel<?> pm) || !(entity instanceof AbstractClientPlayerEntity pl)) {
            return;
        }
        // Models are shared by multiple players and armor passes.
        if (DIRTY.contains(model)) model.leftLeg.yScale = model.rightLeg.yScale = 1f;
        int id = entity.getId();
        int skill = SkillClient.skillOf(id);
        float w = SkillClient.weight(id);
        if (!usesHands(pl)) {
            STATES.remove(id);
            if (DIRTY.contains(model) && !CleaverCombat.holding(pl) && !KatanaCombat.holding(pl)) {
                DIRTY.remove(model);                         // вернуть сдвинутые нами опоры
                model.body.pivotX = 0f;
                model.body.pivotZ = 0f;
                model.head.pivotX = 0f;
                model.head.pivotZ = 0f;
                model.hat.copyTransform(model.head);
            }
            return;
        }
        St st = STATES.computeIfAbsent(id, k -> new St());
        float ct = SkillClient.counterTime(id);
        Score score=Score.live(Skill.byOrdinal(skill));
        float time=skill==Skill.BLOCK_TREMOR.ordinal()?ct:SkillClient.age(id);
        var combo=score.skill.hands;
        float[] punch=score.skill==Skill.BLOOD_SQUALL?CrimsonBow.pose(time):combo==null?null:HandMotion.sample(combo,time);
        if(st.skill!=skill)st.trail.clear();
        st.skill = skill;
        st.weight = w;
        if (combo==null && (ct < st.counter || ct < 0)) st.trail.clear();
        st.counter = skill == Skill.BLOCK_TREMOR.ordinal() ? ct : -1f;
        float[] v = pose(SkillRigKeys.TP, skill, w, ct, 1.2f * SkillClient.pulse(id), 26);

        float walk = MathHelper.clamp(1f - pl.limbAnimator.getSpeed() * 1.5f, 0f, 1f);   // на ходу ноги — свои
        if (ct >= 0 && ct < 30 && pl.isOnGround() && !pl.isSneaking()) walk = 1;
        if(punch!=null){
            walk=1;
            v[18]=(float)Math.toRadians(punch[1])*w;
            v[19]=(float)Math.toRadians(punch[2])*w;
            v[20]=v[21]=v[22]=v[23]=0;
            v[24]=punch[4]*w;
            model.head.pitch+=v[18]*.24f;
        }
        float legL = v[20] * walk;
        float legR = v[21] * walk;
        float drop = 12f * (1f - MathHelper.cos((Math.abs(legL) + Math.abs(legR)) * 0.5f)) + v[24] * walk;
        boolean braced = walk > .98f && pl.isOnGround() && !pl.isSneaking();
        boolean armoredLegs = braced && (!pl.getEquippedStack(net.minecraft.entity.EquipmentSlot.LEGS).isEmpty()
                || !pl.getEquippedStack(net.minecraft.entity.EquipmentSlot.FEET).isEmpty());
        drop+=score.at(Score.Lane.STANCE,time)*4*w;
        if (armoredLegs) drop *= .62f;
        float hipY = (model.rightLeg.pivotY + model.leftLeg.pivotY) * 0.5f + drop;
        float hipZ = (model.rightLeg.pivotZ + model.leftLeg.pivotZ) * 0.5f;
        float drive = Motion.TRANSFER.at(ct)*w*walk;
        hipZ += punch==null?drive:punch[5]*w;
        st.planted = braced && !armoredLegs;
        st.hipY = hipY;
        st.hipZ = hipZ;
        st.stance = w*(skill == Skill.BLOCK_TREMOR.ordinal() ? 1f : .55f);
        st.leftFoot = -3.2f*st.stance + Motion.LEAD.at(ct)*w;
        st.rightFoot = 2.6f*st.stance + Motion.REAR.at(ct)*w;
        st.leftLift = Motion.LEAD_UP.at(ct)*w;
        st.rightLift = Motion.REAR_UP.at(ct)*w;
        float impact = SkillClient.impact(id)*w;
        float lean = v[18] + model.body.pitch - .042f*impact;
        float twist = v[19];
        float bank = Motion.BANK.at(ct)*w;
        if(punch!=null){
            bank=(float)Math.toRadians(punch[3])*w;
            st.stance=w;
            st.leftFoot=punch[6]*w;
            st.rightFoot=punch[7]*w;
            st.leftLift=punch[8]*w;
            st.rightLift=punch[9]*w;
        }
        lean+=(float)Math.toRadians(score.at(Score.Lane.LEAN,time));
        twist+=(float)Math.toRadians(score.at(Score.Lane.TURN,time));
        bank+=(float)Math.toRadians(score.at(Score.Lane.BANK,time));
        st.leftFoot-=score.at(Score.Lane.STEP,time);
        st.rightLift+=score.at(Score.Lane.HEEL,time);
        model.head.pitch+=(float)Math.toRadians(score.at(Score.Lane.HEAD,time));
        Matrix3f r = new Matrix3f().rotateZ(bank).rotateY(twist).rotateX(lean);
        Vector3f neck = new Vector3f(0, hipY, hipZ).add(r.transform(new Vector3f(0, -12, 0)));
        st.torso = st.planted && pl.getEquippedStack(net.minecraft.entity.EquipmentSlot.CHEST).isEmpty();
        st.neck.set(neck);
        st.pelvis = twist*.32f + (Motion.HIPS.at(ct)-Motion.SPINE.at(ct))*.32f*w;
        if (st.torso) {
            model.body.visible = false;
            pm.jacket.visible = false;
        }
        if(punch!=null)HandMotion.fists(st,r,neck,punch,w,score,time);
        else guardArms(st,r,neck,v,w,ct,impact,score,time);
        Vector3f jR=st.r.s,jL=st.l.s;
        model.body.pivotX = neck.x;
        model.body.pivotY = neck.y;
        model.body.pivotZ = neck.z;
        model.body.pitch = lean;
        model.body.yaw = twist;
        model.body.roll = bank;
        model.head.pivotX = neck.x;
        model.head.pivotY = neck.y;
        model.head.pivotZ = neck.z;
        model.hat.copyTransform(model.head);
        DIRTY.add(model);
        // ванильные руки спрятаны (рисует SkillArmsFeature); их поворот — от плеча к локтю и вдвое короче:
        // так наплечники брони и рукава одежды садятся на плечо
        Matrix3f m = new Matrix3f();
        Vector3f eu = new Vector3f();
        basis(new Vector3f(st.r.e).sub(st.r.s), new Vector3f(st.r.side).negate(), m);
        euler(m, eu);
        set(new Vector3f(jR).add(m.getColumn(0, new Vector3f())), eu, model.rightArm);
        basis(new Vector3f(st.l.e).sub(st.l.s), st.l.side, m);
        euler(m, eu);
        set(new Vector3f(jL).sub(m.getColumn(0, new Vector3f())), eu, model.leftArm);
        model.rightArm.yScale = 0.5f;
        model.leftArm.yScale = 0.5f;
        model.rightArm.visible = false;
        model.leftArm.visible = false;
        if (st.planted) {
            model.leftLeg.visible = model.rightLeg.visible = false;
            pm.leftPants.visible = pm.rightPants.visible = false;
        }
        model.leftLeg.pivotY += drop;
        model.rightLeg.pivotY += drop;
        model.leftLeg.pitch += legL;
        model.rightLeg.pitch += legR;
        model.leftLeg.roll += v[22] * walk;
        model.rightLeg.roll += v[23] * walk;
        if (armoredLegs) {
            // Keep vanilla armor layers, dyes, trims and glint on the same axes as the skin.
            fitGreave(model.leftLeg, hipZ, st.leftFoot,st.leftLift, -.085f*st.stance);
            fitGreave(model.rightLeg, hipZ, st.rightFoot,st.rightLift, .085f*st.stance);
        }
        pm.jacket.copyTransform(model.body);
        pm.rightSleeve.visible = false;
        pm.leftSleeve.visible = false;
        pm.leftPants.copyTransform(model.leftLeg);
        pm.rightPants.copyTransform(model.rightLeg);
        st.posed = true;
    }

    static void guardArms(St st,Matrix3f r,Vector3f neck,float[] v,float w,float ct,float impact,Score score,float time) {
        Vector3f jR = r.transform(vec(SkillRigKeys.SH_R)).add(neck);
        Vector3f jL = r.transform(vec(SkillRigKeys.SH_L)).add(neck);
        float reach = Motion.SHOULDER.at(ct)*w;
        jR.z += reach + .46f*impact;
        jL.z -= reach*.36f;
        st.r.wrist = Motion.WRIST.at(ct)*w;
        float tip = SkillRigKeys.TIP;
        Vector3f tR = r.transform(vec(v, 0).add(vec(v, 3).normalize().mul(tip))).add(neck);
        Vector3f tL = r.transform(vec(v, 9).add(vec(v, 12).normalize().mul(tip))).add(neck);
        // Avoid sending a local-space jab sideways when the chest turns.
        float extension = Math.max(0,Math.min(1,Motion.FIST.at(ct)-1f))*w;
        tR.x += (neck.x-1.2f-tR.x)*extension;
        // Compensate for the deeper lean so the cross stays at shoulder height.
        tR.y += (jR.y-.65f-tR.y)*extension;
        tR.z += (jR.z-9.15f-tR.z)*extension;
        float follow = Motion.FOLLOW.at(ct)*w;
        tR.add(3.2f*follow, 1.25f*follow, 1.7f*follow);
        tL.add(1.25f*extension, 1.5f*extension, 2.1f*extension);
        tL.add(score.at(Score.Lane.OFFX,time),score.at(Score.Lane.OFFY,time),score.at(Score.Lane.OFFZ,time));
        tR.add(score.at(Score.Lane.X,time),score.at(Score.Lane.Y,time),score.at(Score.Lane.Z,time));
        Vector3f forward = r.transform(new Vector3f(0,0,-1));
        r.transform(st.outR.set(-1, 0, 0));
        r.transform(st.outL.set(1, 0, 0));
        BlockyArm.solve(jR,tR,r.transform(vec(SkillRigKeys.POLE_R).add(-score.at(Score.Lane.ELBOW,time),0,0)),forward,st.outR,1,1,st.r);
        BlockyArm.solve(jL,tL,r.transform(vec(SkillRigKeys.POLE_L).add(score.at(Score.Lane.LEFT,time),0,0)),forward,st.outL,1,1,st.l);

    }

    private static void fitGreave(ModelPart leg, float hipZ, float footZ, float lift, float roll) {
        leg.pivotZ = hipZ;
        leg.yaw = 0;
        leg.roll = roll;
        float dy = (24f - lift*.65f - leg.pivotY) / MathHelper.cos(roll);
        float dz = footZ - hipZ;
        leg.pitch = (float)Math.atan2(dz, dy);
        leg.yScale = (float)Math.hypot(dy, dz) / 12f;
    }

    private static void set(Vector3f pivot, Vector3f euler, ModelPart part) {
        part.pivotX = pivot.x;
        part.pivotY = pivot.y;
        part.pivotZ = pivot.z;
        part.pitch = euler.x;
        part.yaw = euler.y;
        part.roll = euler.z;
    }

    /** Матрица с осью y вдоль yAxis и осью x, ближайшей к xRef. */
    private static void basis(Vector3f yAxis, Vector3f xRef, Matrix3f out) {
        Vector3f y = new Vector3f(yAxis).normalize();
        Vector3f x = new Vector3f(xRef).sub(new Vector3f(y).mul(xRef.dot(y)));
        if (x.lengthSquared() < 1e-8f) {
            x.set(0, 0, 1).cross(y);
        }
        x.normalize();
        Vector3f z = new Vector3f(x).cross(y);
        out.set(x, y, z);
    }

    /** Углы ModelPart (pitch, yaw, roll): R = Rz·Ry·Rx. */
    private static void euler(Matrix3f r, Vector3f out) {
        float yaw = (float) Math.asin(Math.max(-1f, Math.min(1f, -r.m02)));
        float pitch = (float) Math.atan2(r.m12, r.m22);
        float roll = (float) Math.atan2(r.m01, r.m00);
        out.set(pitch, yaw, roll);
    }

    // =====================================================================
    // Отрисовка 3‑го лица (SkillArmsFeature): руки, шлейф, вспышка — пространство модели
    // =====================================================================
    static void renderFeature(AbstractClientPlayerEntity pl, float tickDelta, MatrixStack matrices, VertexConsumerProvider vcp,
                              int light) {
        St st = STATES.get(pl.getId());
        if (st == null || !st.posed) {
            return;
        }
        int overlay = LivingEntityRenderer.getOverlay(pl, 0f);
        matrices.push();
        matrices.scale(1f / 16f, 1f / 16f, 1f / 16f);
        if (st.torso && !pl.isInvisible()) BlockyArm.torso(pl,st,matrices,vcp,light,overlay);
        if (st.planted && !pl.isInvisible()) {
            BlockyArm.leg(pl,true,st.hipY,st.hipZ,st.rightFoot,st.rightLift,.85f*st.stance,matrices,vcp,light,overlay);
            BlockyArm.leg(pl,false,st.hipY,st.hipZ,st.leftFoot,st.leftLift,.85f*st.stance,matrices,vcp,light,overlay);
        }
        BlockyArm.draw(pl, st.r, 1f, true, 1f, 1f, matrices, vcp, light, overlay);
        BlockyArm.draw(pl, st.l, 1f, false, 1f, 1f, matrices, vcp, light, overlay);
        Skill action=Skill.byOrdinal(st.skill);
        if(action==Skill.BLOOD_SQUALL && !pl.isInvisible()){
            CrimsonBow.draw(st,SkillClient.age(pl.getId()),matrices,vcp);
        }else if(action!=null && action.hands!=null && !pl.isInvisible()){
            HandFx.hands(pl,tickDelta,st,action,SkillClient.age(pl.getId()),matrices,vcp);
        } else if (st.skill == Skill.BLOCK_TREMOR.ordinal() && !pl.isInvisible()) {
            float now = pl.age + tickDelta;
            float ct = st.counter;
            int rgb = Skill.BLOCK_TREMOR.color;
            if (ct>=0) CounterFx.sparks(matrices,vcp,st.r.t,SkillClient.contactAge(pl.getId()),st.weight,16);
            if (ct >= 15f && ct <= 19f) {                 // шлейф правого кулака — только на самом ударе
                float[] last = st.trail.peekLast();
                if (last == null || now - last[0] > 0.04f) {
                    Vector3f t = st.r.t;
                    Vector3f b = new Vector3f(st.r.t).sub(new Vector3f(st.r.t).sub(st.r.e).normalize().mul(5f));
                    st.trail.addLast(new float[]{now, t.x, t.y, t.z, b.x, b.y, b.z});
                }
            }
            while (!st.trail.isEmpty() && now - st.trail.peekFirst()[0] > 2f) {
                st.trail.removeFirst();
            }
            if (st.trail.size() >= 2) {
                SkillFx.ribbon(st.trail, now, rgb, matrices, vcp);
            }
        } else {
            st.trail.clear();
        }
        matrices.pop();
    }

    // =====================================================================
    // Эффекты вокруг игрока (из LivingEntityRendererMixin, пространство сущности)
    // =====================================================================
    public static void renderAura(LivingEntity e, float tickDelta, MatrixStack matrices, VertexConsumerProvider vcp) {
        if (!(e instanceof PlayerEntity)) {
            return;
        }
        int id = e.getId();
        int skill = SkillClient.skillOf(id);
        if (skill==Skill.STRENGTH_TEST.ordinal()) {
            TigerSweep.render(e,tickDelta,matrices,vcp);
            return;
        }
        if (!ours(skill)) {
            return;
        }
        float w = SkillClient.weight(id);
        if (w <= 0.02f || e.isInvisible()) {
            return;
        }
        float time = e.age + tickDelta;
        Skill s = Skill.byOrdinal(skill);
        if(s.hands!=null || s.crimson())return;
        if (skill == Skill.BLOCK_TREMOR.ordinal()) {
            SkillFx.ground(true, s.color, w, time, matrices, vcp);
        } else {
            SkillFx.ground(false, s.color, w * (0.7f + 0.6f * SkillClient.pulse(id)), time, matrices, vcp);
        }
    }

    // =====================================================================
    // 1‑е лицо (из HeldItemRendererMixin): обе руки рисуем сами, предметы прячем. true — ванильное отменить
    // =====================================================================
    public static boolean renderFirstPerson(AbstractClientPlayerEntity player, Hand hand, MatrixStack matrices,
                                            VertexConsumerProvider vcp, int light) {
        if (player != MinecraftClient.getInstance().player) {
            return false;
        }
        int id = player.getId();
        int skill = SkillClient.skillOf(id);
        if (!ours(skill)) {
            return false;
        }
        float w = SkillClient.weight(id);
        if (w <= 0.001f) {
            return false;
        }
        if (hand != Hand.MAIN_HAND) {
            return true;                                   // обе руки рисуются одним вызовом
        }
        float ct = SkillClient.counterTime(id);
        float[] v = pose(SkillRigKeys.FP, skill, w, ct, 0.07f * SkillClient.pulse(id), 18);
        float unit = SkillRigKeys.FP_UNIT;
        float lm = SkillRigKeys.FP_LM;
        float tip = SkillRigKeys.TIP * unit * lm;
        Vector3f tR = vec(v, 0).add(vec(v, 3).normalize().mul(tip));
        Vector3f tL = vec(v, 9).add(vec(v, 12).normalize().mul(tip));
        FP_R.wrist = -Motion.WRIST.at(ct)*w;
        Vector3f shoulder = vec(SkillRigKeys.FP_ANCHOR_R);
        Vector3f pole = vec(SkillRigKeys.FP_POLE_R);
        Vector3f left = vec(SkillRigKeys.FP_ANCHOR_L);
        boolean counter = skill == Skill.BLOCK_TREMOR.ordinal() && ct >= 0;
        if (skill == Skill.BLOCK_TREMOR.ordinal()) {
            ArmPath.counter(ct,w,SkillClient.impact(id),shoulder,pole,tR,left,tL);
            ArmPath.soften(shoulder,tR,unit,lm);
            ArmPath.soften(left,tL,unit,lm);
        }
        Vector3f forward = new Vector3f(0,0,-1);
        BlockyArm.solve(shoulder,tR,pole,forward,new Vector3f(1,0,0),unit,lm,FP_R);
        BlockyArm.solve(left, tL, vec(SkillRigKeys.FP_POLE_L), forward, new Vector3f(-1,0,0), unit, lm, FP_L);
        BlockyArm.draw(player, FP_R, unit, true, SkillRigKeys.FP_WIDTH, lm, matrices, vcp, light,
                OverlayTexture.DEFAULT_UV);
        BlockyArm.draw(player, FP_L, unit, false, SkillRigKeys.FP_WIDTH, lm, matrices, vcp, light,
                OverlayTexture.DEFAULT_UV);
        if (counter) CounterFx.firstPerson(matrices,vcp,FP_R.t,SkillClient.contactAge(id),w);
        return true;
    }
}
