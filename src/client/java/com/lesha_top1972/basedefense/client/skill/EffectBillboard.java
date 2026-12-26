package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.skill.MobCounters;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

import java.util.Comparator;
import java.util.Map;
import java.util.WeakHashMap;

/** Server-owned counts, attached to one spawned entity only. */
public final class EffectBillboard {
    private static final Identifier ATLAS = new Identifier(Basedefense.MOD_ID, "textures/fx/status_marks.png");
    private static final List<String> SYMBOLS = List.of("tremor", "bleed", "tremor_burn", "damage_up",
            "oppression", "damage_down", "rush", "binding", "daze", "vulnerable", "freeze", "duelist",
            "sneaky_rat", "stun", "spikes", "cartridge", "noise", "dome", "requiem", "crack",
            "bell_mark", "scorch", "prey", "inner_strength", "tiger_rounds", "savage_rounds");
    private static final int DAZE = SYMBOLS.indexOf("daze");
    private record Badge(int index, String text, int priority) {}
    private static final Map<LivingEntity, List<Badge>> ACTIVE = new WeakHashMap<>();
    private static final float PIXEL = .0154f;
    private static final int ICON = 13;
    private static final int STEP = 18;
    private static final int COLUMNS = 4;
    private static final int LIMIT = 8;

    static void init() {
        ClientPlayNetworking.registerGlobalReceiver(MobCounters.PACKET, (client, handler, buf, sender) -> {
            int entityId = buf.readVarInt();
            var uuid = buf.readUuid();
            int n = buf.readVarInt();
            List<Badge> badges = new ArrayList<>();
            for (int i=0; i<n; i++) {
                Identifier id = buf.readIdentifier();
                int stacks = buf.readVarInt();
                if (!Basedefense.MOD_ID.equals(id.getNamespace())) continue;
                int priority = switch (id.getPath()) {
                    case "tremor" -> 0;
                    case "bleed" -> 1;
                    default -> 2;
                };
                int symbol = SYMBOLS.indexOf(id.getPath());
                badges.add(new Badge(symbol < 0 ? SYMBOLS.size() : symbol,
                        Integer.toString(stacks), priority));
            }
            badges.sort(Comparator.comparingInt(Badge::priority).thenComparingInt(Badge::index));
            client.execute(() -> {
                if (client.getNetworkHandler() != handler || client.world == null
                        || !(client.world.getEntityById(entityId) instanceof LivingEntity mob)
                        || !mob.getUuid().equals(uuid)) return;
                if (badges.isEmpty()) ACTIVE.remove(mob);
                else ACTIVE.put(mob, badges);
            });
        });
    }

    private static final int LIGHT = 0xF000F0;
    private static final double MAX_DIST = 24.0;

    private EffectBillboard() {
    }

    public static void render(LivingEntity e, MatrixStack matrices, VertexConsumerProvider vcp,
                              double cameraX, double cameraY, double cameraZ, float tickDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        List<Badge> list = ACTIVE.get(e);
        if (list == null || mc.options.hudHidden || e instanceof PlayerEntity || e.isInvisible() || !e.isAlive()) return;
        double dist = mc.gameRenderer.getCamera().getPos().distanceTo(e.getPos());
        if (dist > MAX_DIST) return;
        // Check the full snapshot even if the badge itself falls past the row limit.
        for (Badge badge : list) {
            if (badge.index()==DAZE) {
                DazeRing.render(e,matrices,vcp,cameraX,cameraY,cameraZ,tickDelta);
                break;
            }
        }
        TextRenderer tr = mc.textRenderer;
        matrices.push();
        matrices.translate(0.0, e.getHeight() + (e.hasCustomName() ? .62 : .26), 0.0);
        matrices.multiply(mc.getEntityRenderDispatcher().getRotation());
        float scale = PIXEL * (float)Math.min(1.55, Math.max(1, dist / 6));
        matrices.scale(-scale, -scale, scale);
        int n = Math.min(LIMIT, list.size());
        for (int i = 0; i < n; i++) {
            int cols = Math.min(COLUMNS, n - i / COLUMNS * COLUMNS);
            float x = (i % COLUMNS - cols / 2f) * STEP + 1;
            float y = -ICON - (i / COLUMNS) * 17;
            if (i == LIMIT - 1 && list.size() > LIMIT) {
                tr.draw("+" + (list.size() - i), x, y, 0xFFFFFFFF, true, matrices.peek().getPositionMatrix(),
                        vcp, TextRenderer.TextLayerType.NORMAL, 0, LIGHT);
                continue;
            }
            Badge badge = list.get(i);
            symbol(matrices, vcp, badge.index(), x, y, ICON);
            String t = badge.text();
            float k = Math.min(.84f, 13f/tr.getWidth(t));
            matrices.push();
            matrices.translate(x + ICON + 3f - tr.getWidth(t) * k, y + ICON - 7f * k + 2f, .08f);
            matrices.scale(k, k, 1f);
            int color = switch (badge.index()) {
                case 0, 2 -> 0xffffcd59;
                case 1 -> 0xffff6961;
                default -> 0xffffefd0;
            };
            tr.draw(t, 0, 0, color, false, matrices.peek().getPositionMatrix(), vcp,
                    TextRenderer.TextLayerType.POLYGON_OFFSET, 0xf4140e12, LIGHT);
            matrices.pop();
        }
        matrices.pop();
    }

    static void symbol(MatrixStack m, VertexConsumerProvider vcp, int index, float x, float y, float size) {
        Matrix4f pos = m.peek().getPositionMatrix();
        Matrix3f nor = m.peek().getNormalMatrix();
        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(ATLAS));
        float u=(index%6)/6f, v=(index/6)/5f;
        vertex(vc,pos,nor,x,y,u,v);
        vertex(vc,pos,nor,x,y+size,u,v+.2f);
        vertex(vc,pos,nor,x+size,y+size,u+1/6f,v+.2f);
        vertex(vc,pos,nor,x+size,y,u+1/6f,v);
    }

    private static void vertex(VertexConsumer vc, Matrix4f pos, Matrix3f nor, float x, float y, float u, float v) {
        vc.vertex(pos, x, y, 0f).color(255, 255, 255, 255).texture(u, v).overlay(OverlayTexture.DEFAULT_UV)
                .light(LIGHT).normal(nor, 0f, 0f, 1f).next();
    }
}
