package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.client.weapon.fp.FpFx;
import com.lesha_top1972.basedefense.skill.Skills;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * «Провокация тремора» на враге: вспышка, три расходящихся кольца по земле, столб света, трещины в земле, пыль и
 * осколки песчаника — бежево‑жёлтая гамма. Светящиеся ленты рисуем в мире (слой «глаз»), пыль — частицами.
 */
final class ProvokeFx {

    private static final FpFx FX = new FpFx(new Identifier(Basedefense.MOD_ID, "textures/fx/skill_white.png"), 0.5f, 0.5f);
    private static final int LIFE = 28;
    private static final float[] OFF = {0f, 0f, 0f};
    private static final DustParticleEffect SAND = new DustParticleEffect(new Vector3f(0.96f, 0.84f, 0.55f), 2.2f);
    private static final DustParticleEffect GOLD = new DustParticleEffect(new Vector3f(1.0f, 0.74f, 0.22f), 1.6f);

    private record Blast(Vec3d pos, float height, int burn, float born, float seed) {
    }

    private static final List<Blast> BLASTS = new ArrayList<>();

    private ProvokeFx() {
    }

    static void init() {
        ClientPlayNetworking.registerGlobalReceiver(Skills.S2C_PROVOKE, (client, handler, buf, sender) -> {
            Vec3d p = new Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble());
            float h = buf.readFloat();
            int burn = buf.readVarInt();
            client.execute(() -> start(p, h, burn));
        });
        WorldRenderEvents.AFTER_ENTITIES.register(ProvokeFx::render);
    }

    private static float time() {
        MinecraftClient c = MinecraftClient.getInstance();
        return c.world == null ? 0f : c.world.getTime();
    }

    private static void start(Vec3d p, float h, int burn) {
        ClientWorld w = MinecraftClient.getInstance().world;
        if (w == null) {
            return;
        }
        BLASTS.add(new Blast(p, h, burn, time(), w.random.nextFloat() * 100f));
        Random r = w.random;
        double cy = p.y + h * 0.5;
        w.addParticle(ParticleTypes.FLASH, p.x, cy, p.z, 0, 0, 0);
        w.addParticle(ParticleTypes.EXPLOSION_EMITTER, p.x, cy, p.z, 0, 0, 0);
        BlockStateParticleEffect rock = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.SANDSTONE.getDefaultState());
        BlockStateParticleEffect sand = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.SAND.getDefaultState());
        for (int i = 0; i < 70; i++) {                         // осколки и песок во все стороны и вверх
            double a = r.nextDouble() * Math.PI * 2;
            double sp = 0.15 + r.nextDouble() * 0.5;
            w.addParticle(i % 3 == 0 ? rock : sand, p.x, p.y + 0.2, p.z, Math.cos(a) * sp, 0.25 + r.nextDouble() * 0.6, Math.sin(a) * sp);
        }
        for (int i = 0; i < 48; i++) {                         // пылевая ударная волна по земле
            double a = i * Math.PI * 2 / 48;
            double sp = 0.45 + r.nextDouble() * 0.15;
            w.addParticle(SAND, p.x, p.y + 0.15, p.z, Math.cos(a) * sp, 0.02, Math.sin(a) * sp);
            if (i % 2 == 0) {
                w.addParticle(ParticleTypes.CLOUD, p.x, p.y + 0.2, p.z, Math.cos(a) * sp * 0.7, 0.03, Math.sin(a) * sp * 0.7);
            }
        }
        for (int i = 0; i < 36; i++) {                         // золотые искры столбом
            double a = r.nextDouble() * Math.PI * 2;
            double d = r.nextDouble() * 0.5;
            w.addParticle(i % 2 == 0 ? GOLD : ParticleTypes.END_ROD, p.x + Math.cos(a) * d, p.y + 0.1, p.z + Math.sin(a) * d,
                    0, 0.25 + r.nextDouble() * 0.5, 0);
        }
        for (int i = 0; i < 24; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            w.addParticle(ParticleTypes.CRIT, p.x, cy, p.z, Math.cos(a) * 0.7, (r.nextDouble() - 0.3) * 0.6, Math.sin(a) * 0.7);
        }
        if (burn > 0) {
            for (int i = 0; i < 8 + Math.min(burn, 20); i++) {
                w.addParticle(ParticleTypes.FLAME, p.x + (r.nextDouble() - 0.5) * 0.6, cy + (r.nextDouble() - 0.5) * h * 0.6,
                        p.z + (r.nextDouble() - 0.5) * 0.6, (r.nextDouble() - 0.5) * 0.2, 0.1, (r.nextDouble() - 0.5) * 0.2);
            }
        }
    }

    private static float[] col(float r, float g, float b, float k) {
        return new float[]{r * k, g * k, b * k};
    }

    private static void quad2(VertexConsumer vc, MatrixStack m, Vector3f a, Vector3f b, Vector3f c, Vector3f d,
                              float[] ca, float[] cb, float[] cc, float[] cd) {
        FX.quad(vc, m, a, b, c, d, ca, cb, cc, cd);
        FX.quad(vc, m, d, c, b, a, cd, cc, cb, ca);
    }

    private static void render(WorldRenderContext ctx) {
        if (BLASTS.isEmpty() || ctx.consumers() == null) {
            return;
        }
        float now = time() + ctx.tickDelta();
        BLASTS.removeIf(b -> now - b.born() > LIFE);
        Vec3d cam = ctx.camera().getPos();
        MatrixStack m = ctx.matrixStack();
        VertexConsumerProvider vcp = ctx.consumers();
        VertexConsumer vc = FX.buffer(vcp);
        for (Iterator<Blast> it = BLASTS.iterator(); it.hasNext(); ) {
            Blast b = it.next();
            float age = now - b.born();
            m.push();
            m.translate(b.pos().x - cam.x, b.pos().y - cam.y, b.pos().z - cam.z);
            rings(vc, m, age);
            pillar(vc, m, age, b.height(), b.seed());
            cracks(vc, m, age, b.seed());
            flash(vc, m, age, b.height(), ctx);
            m.pop();
        }
    }

    /** Три кольца, расходящиеся по земле. */
    private static void rings(VertexConsumer vc, MatrixStack m, float age) {
        float[] maxR = {6.0f, 4.4f, 3.0f};
        for (int i = 0; i < 3; i++) {
            float a = age - i * 2.2f;
            if (a < 0f || a > 16f) {
                continue;
            }
            float p = a / 16f;
            float r = maxR[i] * (1f - (1f - p) * (1f - p) * (1f - p));
            float k = (1f - p) * (1f - p);
            float wd = 0.55f * (1f - p) + 0.12f;
            int n = 40;
            for (int j = 0; j < n; j++) {
                double a0 = j * Math.PI * 2 / n;
                double a1 = (j + 1) * Math.PI * 2 / n;
                float c0 = (float) Math.cos(a0);
                float s0 = (float) Math.sin(a0);
                float c1 = (float) Math.cos(a1);
                float s1 = (float) Math.sin(a1);
                float ri = Math.max(0f, r - wd);
                quad2(vc, m, new Vector3f(c0 * ri, 0.06f, s0 * ri), new Vector3f(c0 * r, 0.07f, s0 * r),
                        new Vector3f(c1 * r, 0.07f, s1 * r), new Vector3f(c1 * ri, 0.06f, s1 * ri),
                        col(1f, 0.72f, 0.25f, 0f), col(1f, 0.93f, 0.62f, 1.1f * k), col(1f, 0.93f, 0.62f, 1.1f * k),
                        col(1f, 0.72f, 0.25f, 0f));
                float ro = r + wd * 1.4f;                      // мягкий внешний край
                quad2(vc, m, new Vector3f(c0 * r, 0.06f, s0 * r), new Vector3f(c0 * ro, 0.06f, s0 * ro),
                        new Vector3f(c1 * ro, 0.06f, s1 * ro), new Vector3f(c1 * r, 0.06f, s1 * r),
                        col(1f, 0.93f, 0.62f, 0.9f * k), OFF, OFF, col(1f, 0.93f, 0.62f, 0.9f * k));
            }
        }
    }

    /** Столб света: несколько вертикальных лент, расходящихся от земли вверх. */
    private static void pillar(VertexConsumer vc, MatrixStack m, float age, float height, float seed) {
        if (age > 14f) {
            return;
        }
        float p = age / 14f;
        float up = (1f - (1f - Math.min(1f, p * 3f)) * (1f - Math.min(1f, p * 3f)));
        float top = (height + 5.5f) * up;
        float w = 0.55f * (1f - p * 0.7f);
        float k = (1f - p) * (1f - p) * 1.2f;
        int blades = 6;
        for (int i = 0; i < blades; i++) {
            double a = i * Math.PI / blades + seed + age * 0.05;
            float dx = (float) Math.cos(a) * w;
            float dz = (float) Math.sin(a) * w;
            quad2(vc, m, new Vector3f(-dx, 0f, -dz), new Vector3f(dx, 0f, dz), new Vector3f(dx * 0.25f, top, dz * 0.25f),
                    new Vector3f(-dx * 0.25f, top, -dz * 0.25f), col(1f, 0.88f, 0.5f, k), col(1f, 0.88f, 0.5f, k),
                    col(1f, 0.7f, 0.25f, 0f), col(1f, 0.7f, 0.25f, 0f));
        }
    }

    /** Трещины в земле: ломаные лучи от центра, растут и гаснут. */
    private static void cracks(VertexConsumer vc, MatrixStack m, float age, float seed) {
        if (age > 20f) {
            return;
        }
        float grow = MathHelper.clamp(age / 4f, 0f, 1f);
        float k = 1f - MathHelper.clamp((age - 8f) / 12f, 0f, 1f);
        int rays = 11;
        for (int i = 0; i < rays; i++) {
            float base = (float) (i * Math.PI * 2 / rays + Math.sin(seed + i * 12.9) * 0.25);
            float len = (2.6f + 1.8f * (float) Math.abs(Math.sin(seed * 3 + i * 7.1))) * grow;
            Vector3f prev = new Vector3f(0f, 0.08f, 0f);
            float ang = base;
            int segs = 4;
            for (int s = 1; s <= segs; s++) {
                ang += (float) Math.sin(seed + i * 5.3 + s * 2.1) * 0.35f;
                float d = len * s / segs;
                Vector3f cur = new Vector3f((float) Math.cos(ang) * d, 0.08f, (float) Math.sin(ang) * d);
                Vector3f side = new Vector3f(-(cur.z - prev.z), 0f, cur.x - prev.x);
                if (side.lengthSquared() > 1e-8f) {
                    side.normalize().mul(0.07f * (1f - (float) s / (segs + 1)));
                }
                float kk = k * (1f - 0.18f * s);
                quad2(vc, m, new Vector3f(prev).sub(side), new Vector3f(prev).add(side), new Vector3f(cur).add(side),
                        new Vector3f(cur).sub(side), col(1f, 0.85f, 0.45f, kk), col(1f, 0.85f, 0.45f, kk),
                        col(1f, 0.8f, 0.4f, kk * 0.8f), col(1f, 0.8f, 0.4f, kk * 0.8f));
                prev = cur;
            }
        }
    }

    /** Большая звезда‑вспышка на теле цели, лицом к камере. */
    private static void flash(VertexConsumer vc, MatrixStack m, float age, float height, WorldRenderContext ctx) {
        if (age > 6f) {
            return;
        }
        float g = 1f - age / 6f;
        m.push();
        m.translate(0.0, height * 0.55, 0.0);
        m.multiply(ctx.camera().getRotation());
        FX.star(vc, m, new Vector3f(0f, 0f, 0f), (2.2f + age * 0.5f), g * 1.2f, 1.0f, 0.88f, 0.5f);
        m.pop();
    }
}
