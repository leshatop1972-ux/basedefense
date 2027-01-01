package com.lesha_top1972.basedefense.client.fog;

import com.lesha_top1972.basedefense.fog.EternalFog;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;
import net.minecraft.text.Text;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import net.minecraft.world.World;

public final class FogVisuals {
    private static boolean active, preview;
    private static float fog, fogPrev, light, lightPrev;
    private static int sampleTick;
    private static float targetLight;
    private static Vec3d sceneColor=new Vec3d(.4,.43,.47);

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(EternalFog.SYNC, (client, handler, buf, sender) -> {
            boolean enabled = buf.readBoolean();
            client.execute(() -> {
                if (client.getNetworkHandler() == handler) active = enabled;
            });
        });
        // A local visual test; it cannot hide a real event or change mob spawning/server state.
        ClientCommandRegistrationCallback.EVENT.register((dispatcher,registry)->dispatcher.register(
                literal("bdfogpreview").requires(source->MinecraftClient.getInstance().isInSingleplayer())
                        .then(literal("on").executes(ctx->{preview=true;ctx.getSource().sendFeedback(Text.translatable("commands.basedefense.fogpreview.on"));return 1;}))
                        .then(literal("clear").executes(ctx->{preview=false;ctx.getSource().sendFeedback(Text.translatable("commands.basedefense.fogpreview.clear"));return 1;}))));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            active = preview = false;
            reset();
        });
        ClientTickEvents.END_CLIENT_TICK.register(FogVisuals::tick);
    }

    private static void reset() {
        fog = fogPrev = light = lightPrev = targetLight = 0f; sampleTick=0;
        FogLightVolume.reset();
    }

    private static void tick(MinecraftClient client) {
        if (client.world == null || client.player == null || client.world.getRegistryKey() != World.OVERWORLD) {
            reset();
            return;
        }
        fogPrev = fog;
        lightPrev = light;
        boolean visible=active||preview;
        fog = approach(fog, visible ? 1f : 0f, 0.015f);
        FogLightVolume.tick(client,fog);
        if (!visible && fog<=0) { light=lightPrev=targetLight=0; sampleTick=0; return; }
        // Cached weighted block light, easing camera transitions at torches and lit entrances.
        if (sampleTick++%3==0) {
            BlockPos p=BlockPos.ofFloored(client.gameRenderer.getCamera().getPos());
            float center=blockLight(client,p)/15f;
            float surrounding=0;
            for(int x=-1;x<=1;x++) for(int z=-1;z<=1;z++) if(Math.abs(x)+Math.abs(z)==1)
                surrounding+=blockLight(client,p.add(x,0,z))/60f;
            targetLight=center*.82f+surrounding*.18f;
        }
        light = approach(light, targetLight, 0.04f);
    }

    private static int blockLight(MinecraftClient c,BlockPos p){
        return c.world.isChunkLoaded(p.getX()>>4,p.getZ()>>4)?c.world.getLightLevel(LightType.BLOCK,p):0;
    }

    private static float approach(float v, float target, float step) {
        return v < target ? Math.min(target, v + step) : Math.max(target, v - step);
    }

    public static float fog(float tickDelta) {
        return MathHelper.lerp(tickDelta, fogPrev, fog);
    }

    public static float light(float d) {return MathHelper.lerp(d,lightPrev,light);}
    public static float eventRange(float d) {return FogProfile.end(light(d));}
    public static void sceneColor(Vec3d color){sceneColor=color;}
    public static Vec3d sceneColor(){return sceneColor;}
    /** Туман: где начинается и где сплошной (в блоках). */
    public static float fogStart(float tickDelta, float vanilla) {
        float f = fog(tickDelta);
        float l = MathHelper.lerp(tickDelta, lightPrev, light);
        float mine = FogProfile.start(l);
        return MathHelper.lerp(f, vanilla, Math.min(vanilla, mine));
    }

    public static float fogEnd(float tickDelta, float vanilla) {
        float f = fog(tickDelta);
        float mine = eventRange(tickDelta);
        return MathHelper.lerp(f, vanilla, Math.min(vanilla, mine));
    }

    public static Vec3d tint(Vec3d c, float tickDelta) {
        float f = fog(tickDelta);
        if (f <= 0f) return c;
        double lum = (c.x + c.y + c.z) / 3.0;
        double g = MathHelper.clamp(0.065 + lum * 1.12, 0.065, 0.60);
        // Slate-grey by day, subdued steel blue at night. Warm light is a local relief, not a screen flash.
        double lamp=light(tickDelta)*.012;
        return c.lerp(new Vec3d(g*.94+lamp,g*.99+lamp*.65,g*1.06+lamp*.25), f);
    }
}
