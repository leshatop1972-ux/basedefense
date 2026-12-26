package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.skill.Skills;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** Material fragments stay low and leave the target silhouette visible. */
final class ProvokeFx {
    private ProvokeFx() {}

    static void init() {
        ClientPlayNetworking.registerGlobalReceiver(Skills.S2C_PROVOKE, (client, handler, buf, sender) -> {
            Vec3d pos = new Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble());
            float height = buf.readFloat();
            int burn = buf.readVarInt();
            client.execute(() -> {
                if (client.getNetworkHandler() == handler && client.world != null)
                    start(client.world, pos, height, burn);
            });
        });
    }

    private static void start(ClientWorld world, Vec3d p, float height, int burn) {
        CounterFx.burst(world,p,height,burn);
        var random = world.random;
        var floor = BlockPos.ofFloored(p.x, p.y - .05, p.z);
        var state = world.getBlockState(floor);
        var shape = state.getCollisionShape(world, floor);
        if (!shape.isEmpty() && Math.abs(floor.getY() + shape.getMax(net.minecraft.util.math.Direction.Axis.Y) - p.y) < .15) {
            var chips = new BlockStateParticleEffect(ParticleTypes.BLOCK, state);
            for (int i=0; i<16; i++) {
                double angle = (i + random.nextDouble()) * Math.PI / 8;
                double dx = Math.cos(angle), dz = Math.sin(angle);
                double speed = .11 + .21 * random.nextDouble();
                world.addParticle(chips, p.x + dx*.22, p.y + .06, p.z + dz*.22,
                        dx*speed, .09 + random.nextDouble()*.19, dz*speed);
            }
        }
        if (burn > 0) {
            for (int i=0; i<4; i++) {
                world.addParticle(ParticleTypes.FLAME, p.x + (random.nextDouble()-.5)*.5,
                        p.y + height*.48, p.z + (random.nextDouble()-.5)*.5, 0, .04, 0);
            }
        }
    }
}
