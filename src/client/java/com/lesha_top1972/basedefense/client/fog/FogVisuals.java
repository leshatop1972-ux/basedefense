package com.lesha_top1972.basedefense.client.fog;

import com.lesha_top1972.basedefense.fog.EternalFog;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import net.minecraft.world.World;

public final class FogVisuals {
    private static boolean active;
    private static float fog, fogPrev, light, lightPrev;

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(EternalFog.SYNC, (client, handler, buf, sender) -> {
            boolean enabled = buf.readBoolean();
            client.execute(() -> {
                if (client.getNetworkHandler() == handler) active = enabled;
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            active = false;
            reset();
        });
        ClientTickEvents.END_CLIENT_TICK.register(FogVisuals::tick);
    }

    private static void reset() {
        fog = fogPrev = light = lightPrev = 0f;
    }

    private static void tick(MinecraftClient client) {
        if (client.world == null || client.player == null || client.world.getRegistryKey() != World.OVERWORLD) {
            reset();
            return;
        }
        fogPrev = fog;
        lightPrev = light;
        fog = approach(fog, active ? 1f : 0f, 0.015f);
        BlockPos p = BlockPos.ofFloored(client.gameRenderer.getCamera().getPos());
        float l = client.world.getLightLevel(LightType.BLOCK, p) / 15f;
        light = approach(light, l, 0.04f);
    }

    private static float approach(float v, float target, float step) {
        return v < target ? Math.min(target, v + step) : Math.max(target, v - step);
    }

    public static float fog(float tickDelta) {
        return MathHelper.lerp(tickDelta, fogPrev, fog);
    }

    /** Туман: где начинается и где сплошной (в блоках). */
    public static float fogStart(float tickDelta, float vanilla) {
        float f = fog(tickDelta);
        float l = MathHelper.lerp(tickDelta, lightPrev, light);
        float mine = 1.5f + l * l * 40f;
        return MathHelper.lerp(f, vanilla, Math.min(vanilla, mine));
    }

    public static float fogEnd(float tickDelta, float vanilla) {
        float f = fog(tickDelta);
        float l = MathHelper.lerp(tickDelta, lightPrev, light);
        float mine = 7f + (float) Math.pow(l, 1.5) * 90f;
        return MathHelper.lerp(f, vanilla, Math.min(vanilla, mine));
    }

    public static Vec3d tint(Vec3d c, float tickDelta) {
        float f = fog(tickDelta);
        if (f <= 0f) return c;
        double lum = (c.x + c.y + c.z) / 3.0;
        double g = MathHelper.clamp(0.07 + lum * 1.3, 0.07, 0.66);
        return c.lerp(new Vec3d(g, g * 1.02, g * 1.05), f);
    }
}
