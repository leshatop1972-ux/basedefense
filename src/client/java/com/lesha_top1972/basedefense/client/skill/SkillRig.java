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
        /** Шлейф кулака: {время, кулак xyz, основание xyz}. */
        final ArrayDeque<float[]> trail = new ArrayDeque<>();
    }

    private SkillRig() {
    }

    public static void init() {
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
            if (entityRenderer instanceof PlayerEntityRenderer pr) {
                helper.register(new SkillArmsFeature(pr));
            }
        });
    }

    private static float smooth(float t) {
        t = Math.max(0f, Math.min(1f, t));
        return t * t * (3f - 2f * t);
    }

    private static float easeOut(float p) {
        p = Math.max(0f, Math.min(1f, p));
        return 1f - (1f - p) * (1f - p);
    }

    private static float easeIn(float p) {
        p = Math.max(0f, Math.min(1f, p));
        return p * p * p;
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static float bez(float a, float c, float b, float p) {
        return (1f - p) * (1f - p) * a + 2f * (1f - p) * p * c + p * p * b;
    }

    /**
     * «Блок‑Тремор»: стойка + контратака по времени ct (тики с её начала, −1 — нет). Та же кривая — в tools/skill_rig_gen.py (bt_pose).
     * Руки (0..17) и тело (18..) идут по своим кривым: тело ведёт, рука запаздывает и «хлещет» по дуге, после удара — перелёт и возврат.
     * 0–2 реакция (отшатывание), 2–8 замах (нагрузка), 8–8.6 пик, 8.6–11.5 разгон (дуга через управляющую позу), 11.5–16
     * удержание с перелётом, 16–30 возврат.
     */
    private static float[] btPose(float[][] t, float w, float ct, int n) {
        float[] rest = t[SkillRigKeys.REST];
        float[] g0 = t[SkillRigKeys.BT_GUARD];
        float[] wi = t[SkillRigKeys.BT_WIND];
        float[] mi = t[SkillRigKeys.BT_MID];
        float[] st = t[SkillRigKeys.BT_STRIKE];
        float[] v = new float[n];
        for (int i = 0; i < n; i++) {
            float g = rest[i] + (g0[i] - rest[i]) * w;
            if (ct < 0f) {
                v[i] = g;
            } else if (i < 18) {                                   // рука
                if (ct < 2f) {
                    v[i] = g;
                } else if (ct < 8.6f) {
                    v[i] = lerp(g, wi[i], smooth((ct - 2f) / 6f));
                } else if (ct < 11.5f) {
                    v[i] = bez(wi[i], mi[i], st[i], easeIn((ct - 8.6f) / 2.9f));
                } else if (ct < 16f) {
                    v[i] = st[i] + (st[i] - mi[i]) * 0.12f * (float) Math.exp(-(ct - 11.5f) * 0.9f);
                } else {
                    v[i] = lerp(st[i], g, smooth((ct - 16f) / 14f));
                }
            } else {                                               // тело, ноги
                if (ct < 2f) {
                    v[i] = g;
                } else if (ct < 7.8f) {
                    v[i] = lerp(g, wi[i], smooth((ct - 2f) / 5.8f));
                } else if (ct < 11.4f) {
                    v[i] = lerp(wi[i], st[i], easeOut((ct - 7.8f) / 3.6f));
                } else if (ct < 15.5f) {
                    v[i] = st[i] + (st[i] - wi[i]) * 0.08f * (float) Math.exp(-(ct - 11.4f) * 0.8f);
                } else {
                    v[i] = lerp(st[i], g, smooth((ct - 15.5f) / 14.5f));
                }
            }
        }
        if (ct >= 0f && n > 18) {
            v[18] -= 0.16f * (float) Math.sin(Math.PI * Math.max(0f, Math.min(1f, ct / 3.5f)));      // отшатывание от удара
            v[24] += 1.1f * Math.max(0f, Math.min(1f, 1f - Math.abs(ct - 11.8f) / 2.5f));            // проседание в момент удара
        }
        return v;
    }

    /** Поза из таблицы: покой → стойка по весу w (у «Блок‑Тремора» — ещё контратака); push — толчок рук при приёме удара. */
    private static float[] pose(float[][] table, int skill, float w, float ct, float push, int n) {
        if (skill == Skill.BLOCK_TREMOR.ordinal()) {
            return btPose(table, w, ct, n);
        }
        float[] v = new float[n];
        float[] rest = table[SkillRigKeys.REST];
        float[] g = table[SkillRigKeys.BLOCK];
        for (int i = 0; i < n; i++) {
            v[i] = rest[i] + (g[i] - rest[i]) * w;
        }
        v[2] -= push;
        v[11] -= push;
        return v;
    }

    private static boolean ours(int skill) {
        return skill == Skill.BLOCK.ordinal() || skill == Skill.BLOCK_TREMOR.ordinal();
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
        int id = entity.getId();
        int skill = SkillClient.skillOf(id);
        float w = SkillClient.weight(id);
        boolean on = ours(skill) && w > 0.001f && !pl.hasVehicle() && !pl.isFallFlying() && !pl.isSwimming() && !pl.isSleeping();
        if (!on) {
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
        st.skill = skill;
        st.weight = w;
        st.counter = skill == Skill.BLOCK_TREMOR.ordinal() ? ct : -1f;
        float[] v = pose(SkillRigKeys.TP, skill, w, ct, 1.2f * SkillClient.pulse(id), 26);

        float walk = MathHelper.clamp(1f - pl.limbAnimator.getSpeed() * 1.5f, 0f, 1f);   // на ходу ноги — свои
        float legL = v[20] * walk;
        float legR = v[21] * walk;
        float drop = 12f * (1f - MathHelper.cos((Math.abs(legL) + Math.abs(legR)) * 0.5f)) + v[24] * walk;
        float hipY = (model.rightLeg.pivotY + model.leftLeg.pivotY) * 0.5f + drop;
        float hipZ = (model.rightLeg.pivotZ + model.leftLeg.pivotZ) * 0.5f;
        float lean = v[18] + model.body.pitch;
        float twist = v[19];
        Matrix3f r = new Matrix3f().rotateY(twist).rotateX(lean);
        Vector3f neck = new Vector3f(0, hipY, hipZ).add(r.transform(new Vector3f(0, -12, 0)));
        Vector3f jR = r.transform(vec(SkillRigKeys.SH_R)).add(neck);
        Vector3f jL = r.transform(vec(SkillRigKeys.SH_L)).add(neck);
        float tip = SkillRigKeys.TIP;
        Vector3f tR = r.transform(vec(v, 0).add(vec(v, 3).normalize().mul(tip))).add(neck);
        Vector3f tL = r.transform(vec(v, 9).add(vec(v, 12).normalize().mul(tip))).add(neck);
        BlockyArm.solve(jR, tR, r.transform(vec(SkillRigKeys.POLE_R)), 1f, 1f, st.r);
        BlockyArm.solve(jL, tL, r.transform(vec(SkillRigKeys.POLE_L)), 1f, 1f, st.l);
        r.transform(st.outR.set(-1, 0, 0));
        r.transform(st.outL.set(1, 0, 0));

        model.body.pivotX = neck.x;
        model.body.pivotY = neck.y;
        model.body.pivotZ = neck.z;
        model.body.pitch = lean;
        model.body.yaw = twist;
        model.body.roll = 0f;
        model.head.pivotX = neck.x;
        model.head.pivotY = neck.y;
        model.head.pivotZ = neck.z;
        model.hat.copyTransform(model.head);
        DIRTY.add(model);
        // ванильные руки спрятаны (рисует SkillArmsFeature); их поворот — от плеча к локтю и вдвое короче:
        // так наплечники брони и рукава одежды садятся на плечо
        Vector3f xRef = r.transform(new Vector3f(1, 0, 0));
        Matrix3f m = new Matrix3f();
        Vector3f eu = new Vector3f();
        basis(new Vector3f(st.r.e).sub(st.r.s), xRef, m);
        euler(m, eu);
        set(r.transform(new Vector3f(-5, 2, 0)).add(neck), eu, model.rightArm);
        basis(new Vector3f(st.l.e).sub(st.l.s), xRef, m);
        euler(m, eu);
        set(r.transform(new Vector3f(5, 2, 0)).add(neck), eu, model.leftArm);
        model.rightArm.yScale = 0.5f;
        model.leftArm.yScale = 0.5f;
        model.rightArm.visible = false;
        model.leftArm.visible = false;
        model.leftLeg.pivotY += drop;
        model.rightLeg.pivotY += drop;
        model.leftLeg.pitch += legL;
        model.rightLeg.pitch += legR;
        model.leftLeg.roll += v[22] * walk;
        model.rightLeg.roll += v[23] * walk;
        pm.jacket.copyTransform(model.body);
        pm.rightSleeve.visible = false;
        pm.leftSleeve.visible = false;
        pm.leftPants.copyTransform(model.leftLeg);
        pm.rightPants.copyTransform(model.rightLeg);
        st.posed = true;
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
        BlockyArm.draw(pl, st.r, st.outR, 1f, true, 1f, 1f, matrices, vcp, light, overlay);
        BlockyArm.draw(pl, st.l, st.outL, 1f, false, 1f, 1f, matrices, vcp, light, overlay);
        if (st.skill == Skill.BLOCK_TREMOR.ordinal()) {
            float now = pl.age + tickDelta;
            float ct = st.counter;
            int rgb = Skill.BLOCK_TREMOR.color;
            if (ct >= 8.4f && ct <= 14.5f) {                 // шлейф правого кулака — только на самом ударе
                float[] last = st.trail.peekLast();
                if (last == null || now - last[0] > 0.04f) {
                    Vector3f t = st.r.t;
                    Vector3f b = new Vector3f(st.r.t).sub(new Vector3f(st.r.t).sub(st.r.e).normalize().mul(5f));
                    st.trail.addLast(new float[]{now, t.x, t.y, t.z, b.x, b.y, b.z});
                }
            }
            while (!st.trail.isEmpty() && now - st.trail.peekFirst()[0] > 3.5f) {
                st.trail.removeFirst();
            }
            if (st.trail.size() >= 2) {
                SkillFx.ribbon(st.trail, now, rgb, matrices, vcp);
            }
            if (ct >= 10.8f && ct <= 16f) {                  // вспышка у кулака в момент удара
                float k = 1f - (ct - 10.8f) / 5.2f;
                SkillFx.burst(st.r.t, 4f + 6f * (1f - k), k, rgb, matrices, vcp);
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
        if (!ours(skill)) {
            return;
        }
        float w = SkillClient.weight(id);
        if (w <= 0.02f || e.isInvisible()) {
            return;
        }
        float time = e.age + tickDelta;
        Skill s = Skill.byOrdinal(skill);
        if (skill == Skill.BLOCK_TREMOR.ordinal()) {
            SkillFx.ground(true, s.color, w, time, matrices, vcp);
            SkillFx.alert(e, SkillClient.counterTime(id), matrices, vcp);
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
        float[] v = pose(SkillRigKeys.FP, skill, w, SkillClient.counterTime(id), 0.07f * SkillClient.pulse(id), 18);
        float unit = SkillRigKeys.FP_UNIT;
        float lm = SkillRigKeys.FP_LM;
        float tip = SkillRigKeys.TIP * unit * lm;
        Vector3f tR = vec(v, 0).add(vec(v, 3).normalize().mul(tip));
        Vector3f tL = vec(v, 9).add(vec(v, 12).normalize().mul(tip));
        BlockyArm.solve(vec(SkillRigKeys.FP_ANCHOR_R), tR, vec(SkillRigKeys.FP_POLE_R), unit, lm, FP_R);
        BlockyArm.solve(vec(SkillRigKeys.FP_ANCHOR_L), tL, vec(SkillRigKeys.FP_POLE_L), unit, lm, FP_L);
        BlockyArm.draw(player, FP_R, new Vector3f(1, 0, 0), unit, true, SkillRigKeys.FP_WIDTH, lm, matrices, vcp, light,
                OverlayTexture.DEFAULT_UV);
        BlockyArm.draw(player, FP_L, new Vector3f(-1, 0, 0), unit, false, SkillRigKeys.FP_WIDTH, lm, matrices, vcp, light,
                OverlayTexture.DEFAULT_UV);
        return true;
    }
}
