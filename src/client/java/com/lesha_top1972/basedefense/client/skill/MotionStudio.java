package com.lesha_top1972.basedefense.client.skill;

import static com.lesha_top1972.basedefense.skill.SkillTimeline.COUNTER;

import com.lesha_top1972.basedefense.skill.Skill;
import com.mojang.brigadier.arguments.FloatArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.*;

/** The stage owns its own time and actors. Legacy curve preview never inserts server casts. */
public final class MotionStudio {
    private static int preview = -1;
    private static float start, frame, speed, intensity = 1;
    private MotionStudio() {}

    static void init() {
        StudioFiles.load();
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
            literal("bdmotion")
                .executes(c -> {
                    c.getSource().sendFeedback(Text.literal("edit — студия 3D | curves — кривые контратаки | block | guard | play [0.1–2] | frame 0–36 | stop | camera 0–100"));
                    return 1;
                })
                .then(literal("edit").executes(c -> {
                    var client = MinecraftClient.getInstance();
                    stop();
                    client.send(() -> client.setScreen(new StageScreen()));
                    return 1;
                }))
                .then(literal("curves").executes(c -> {
                    var client=MinecraftClient.getInstance();
                    client.send(()->client.setScreen(new MotionScreen()));
                    return 1;
                }))
                .then(literal("stop").executes(c -> stop()))
                .then(literal("block").executes(c -> show(Skill.BLOCK,-1,0)))
                .then(literal("guard").executes(c -> show(Skill.BLOCK_TREMOR,-1,0)))
                .then(literal("frame").then(argument("tick",FloatArgumentType.floatArg(0,COUNTER.duration()))
                    .executes(c -> show(Skill.BLOCK_TREMOR,FloatArgumentType.getFloat(c,"tick"),0))))
                .then(literal("play").executes(c -> show(Skill.BLOCK_TREMOR,0,1))
                    .then(argument("speed",FloatArgumentType.floatArg(.1f,2))
                    .executes(c -> show(Skill.BLOCK_TREMOR,0,FloatArgumentType.getFloat(c,"speed")))))
                .then(literal("camera").then(argument("percent",FloatArgumentType.floatArg(0,100))
                    .executes(c -> {
                        intensity = FloatArgumentType.getFloat(c,"percent")*.01f;
                        return 1;
                    })))));
    }

    static int stop() {
        preview = -1;
        return 1;
    }

    static int show(Skill skill, float tick, float rate) {
        preview = skill.ordinal();
        frame = tick;
        speed = rate;
        start = SkillClient.now();
        return 1;
    }

    static int skill(int id) {
        var p = MinecraftClient.getInstance().player;
        return preview >= 0 && p != null && p.getId()==id && p.isAlive() && !p.isSpectator() ? preview : -1;
    }

    static float time() {
        return speed==0 ? frame : Math.min(COUNTER.duration(), (frame+(SkillClient.now()-start)*speed)%(COUNTER.duration()+10));
    }

    static float cameraStrength() { return intensity; }

    public static float dip(int id) {
        if (intensity==0 || SkillClient.skillOf(id)!=Skill.BLOCK_TREMOR.ordinal()) return 0;
        return Motion.DIP.at(SkillClient.counterTime(id))*intensity*SkillClient.weight(id);
    }

    public static float camera(int id, boolean yaw, boolean third) {
        if (intensity==0 || SkillClient.skillOf(id)<0) return 0;
        float t = SkillClient.counterTime(id);
        float offset = (yaw ? Motion.YAW : Motion.PITCH).at(t);
        if (!yaw) offset += .55f - 1.2f*SkillClient.pulse(id);
        return offset * intensity * SkillClient.weight(id) * (third ? .55f : 1);
    }
}
