package com.lesha_top1972.basedefense.fog;

import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.entity.ModEntities;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.Identifier;
import net.minecraft.world.PersistentState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.LightType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Один общий бросок на день Верхнего мира. Перезаход не меняет результат. */
public final class EternalFog extends PersistentState {
    public static final Identifier SYNC = new Identifier(Basedefense.MOD_ID, "eternal_fog");
    private static final String FOG_TAG = "basedefense.fog";
    private static final int FOG_PER_PLAYER = 6;
    private long day = -1;
    private boolean active;

    private static EternalFog read(NbtCompound nbt) {
        EternalFog fog = new EternalFog();
        fog.day = nbt.getLong("Day");
        fog.active = nbt.getBoolean("Active");
        return fog;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        nbt.putLong("Day", day);
        nbt.putBoolean("Active", active);
        return nbt;
    }

    private static EternalFog state(MinecraftServer server) {
        var saves = server.getOverworld().getPersistentStateManager();
        return saves.getOrCreate(EternalFog::read, () -> {
            // Переносим только результат текущего дня старого мира.
            EternalFog old = saves.get(nbt -> {
                EternalFog fog = new EternalFog();
                fog.day = nbt.getLong("TodayDay");
                fog.active = fog.day >= 4 && "eternal_fog".equals(nbt.getString("Today"));
                return fog;
            }, "basedefense_director");
            EternalFog fog = new EternalFog();
            if (old != null) {
                fog.day = old.day;
                fog.active = old.active;
            }
            fog.markDirty();
            return fog;
        }, "basedefense_fog");
    }

    public static void init() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                state(server).send(handler.player));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % 20 != 0) return;
            ServerWorld world = server.getOverworld();
            EternalFog fog = state(server);
            long today = world.getTimeOfDay() / 24000L + 1;
            if (today != fog.day) {
                if (fog.active) vanishTagged(server, FOG_TAG);
                fog.day = today;
                fog.active = today >= 4 && world.getRandom().nextInt(1000) < 60;
                fog.markDirty();
                server.getPlayerManager().getPlayerList().forEach(fog::send);
            }
            if (fog.active) fogTick(world, server.getTicks());
        });
    }

    private void send(ServerPlayerEntity player) {
        var buf = PacketByteBufs.create();
        buf.writeBoolean(active);
        ServerPlayNetworking.send(player, SYNC, buf);
    }

    private static void fogTick(ServerWorld w, int ticks) {
        Random r = w.getRandom();
        for (ServerPlayerEntity p : w.getPlayers()) {
            if (p.isSpectator() || p.isCreative()) {
                continue;
            }
            Box around = p.getBoundingBox().expand(64);
            List<MobEntity> mists = w.getEntitiesByClass(MobEntity.class, around,
                    m -> m.getCommandTags().contains(FOG_TAG));
            for (MobEntity m : mists) {
                BlockPos at = m.getBlockPos();
                if (w.getLightLevel(LightType.BLOCK, at) >= 9) {
                    vanish(w, m);
                }
            }
            if (ticks % 60 != 0
                    || w.getLightLevel(LightType.BLOCK, p.getBlockPos()) >= 8) {
                continue;
            }
            long close = mists.stream().filter(m -> m.isAlive() && m.squaredDistanceTo(p) < 40 * 40).count();
            if (close >= FOG_PER_PLAYER) {
                continue;
            }
            BlockPos at = groundAround(w, p.getBlockPos(), 16, 26, r);
            if (at != null && w.getLightLevel(LightType.BLOCK, at) < 6) {
                spawnTagged(w, ModEntities.MIST_ENTITY, at, FOG_TAG);
            }
        }
    }
    @Nullable
    private static BlockPos groundAround(ServerWorld w, BlockPos c, int min, int max, Random r) {
        for (int i = 0; i < 6; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            double d = min + r.nextDouble() * (max - min);
            int x = MathHelper.floor(c.getX() + Math.cos(a) * d);
            int z = MathHelper.floor(c.getZ() + Math.sin(a) * d);
            BlockPos probe = new BlockPos(x, c.getY(), z);
            if (!w.shouldTickEntity(probe)) {
                continue;
            }
            int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos p = new BlockPos(x, y, z);
            if (w.getFluidState(p.down()).isEmpty() && w.getFluidState(p).isEmpty()) {
                return p;
            }
        }
        return null;
    }

    @Nullable
    private static Entity spawnTagged(ServerWorld w, EntityType<?> type, BlockPos at, String tag) {
        Entity e = type.create(w);
        if (e == null) {
            return null;
        }
        e.refreshPositionAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, w.getRandom().nextFloat() * 360f, 0f);
        if (e instanceof MobEntity m) {
            m.initialize(w, w.getLocalDifficulty(at), SpawnReason.EVENT, null, null);
        }
        e.addCommandTag(tag);
        w.spawnEntity(e);
        return e;
    }

    private static void vanish(ServerWorld w, Entity e) {
        w.spawnParticles(ParticleTypes.CLOUD, e.getX(), e.getY() + e.getHeight() / 2, e.getZ(),
                10, e.getWidth() / 2, e.getHeight() / 3, e.getWidth() / 2, 0.02);
        e.discard();
    }

    private static void vanishTagged(MinecraftServer server, String tag) {
        for (ServerWorld w : server.getWorlds()) {
            List<Entity> list = new ArrayList<>();
            for (Entity e : w.iterateEntities()) {
                if (e.getCommandTags().contains(tag)) {
                    list.add(e);
                }
            }
            for (Entity e : list) {
                vanish(w, e);
            }
        }
    }
}
