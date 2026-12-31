package com.lesha_top1972.basedefense.weather;

import com.lesha_top1972.basedefense.Basedefense;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.PersistentState;
import net.minecraft.world.biome.Biome;
import java.util.UUID;
import static net.minecraft.server.command.CommandManager.literal;

/** Vanilla controls time, sleeping, and the weather gamerule; extend intensity only. */
public final class Atmosphere extends PersistentState {
    public static final Identifier SYNC = new Identifier(Basedefense.MOD_ID, "weather_state_v1");
    public static final Identifier THUNDER = new Identifier(Basedefense.MOD_ID, "weather_thunder_v1");
    private static final UUID SLOW = UUID.fromString("75dba738-616e-4b85-a946-a918f4c53920");
    private final java.util.Map<ServerPlayerEntity, Vec3d> previousPositions = new java.util.WeakHashMap<>();
    private float rain, wet;
    private int age, manualTicks, nextThunder = 25, stormHold;
    private boolean heavy, wasRain, wasThunder, stormActive;
    private long seed;
    private WeatherModel.Mode mode = WeatherModel.Mode.AUTO;

    private static Atmosphere read(NbtCompound nbt) {
        Atmosphere a = new Atmosphere();
        a.rain = WeatherModel.clamp(nbt.getFloat("Rain")); a.wet = WeatherModel.clamp(nbt.getFloat("Wet"));
        a.age = Math.max(0, nbt.getInt("Age")); a.wasRain = nbt.getBoolean("WasRain"); a.heavy = nbt.getBoolean("Heavy");
        a.stormHold=Math.max(0,nbt.getInt("StormHold")); a.wasThunder=nbt.getBoolean("WasThunder");
        a.seed = nbt.getLong("Seed"); a.manualTicks = Math.max(0, nbt.getInt("ManualTicks"));
        try { a.mode = WeatherModel.Mode.valueOf(nbt.getString("Mode")); } catch (IllegalArgumentException ignored) {}
        if(a.manualTicks==0) a.mode=WeatherModel.Mode.AUTO;
        return a;
    }
    @Override public NbtCompound writeNbt(NbtCompound nbt) {
        nbt.putFloat("Rain", rain); nbt.putFloat("Wet", wet); nbt.putInt("Age", age);
        nbt.putBoolean("WasRain", wasRain); nbt.putBoolean("Heavy", heavy);
        nbt.putInt("StormHold",stormHold); nbt.putBoolean("WasThunder",wasThunder);
        nbt.putLong("Seed", seed); nbt.putInt("ManualTicks", manualTicks); nbt.putString("Mode", mode.name());
        return nbt;
    }
    public static Atmosphere get(ServerWorld world) {
        return world.getPersistentStateManager().getOrCreate(Atmosphere::read, () -> {
            Atmosphere a = new Atmosphere(); a.seed = world.getRandom().nextLong(); a.markDirty(); return a;
        }, "basedefense_weather");
    }
    public static void init() {
        WeatherSounds.init();
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> get(server.getOverworld()).send(server.getOverworld(), handler.player));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            ServerWorld w = server.getOverworld(); Atmosphere a = get(w); a.tick(w);
            if (server.getTicks() % 5 == 0) for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) a.movement(w, p);
            if (server.getTicks() % 20 == 0) for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) a.send(w, p);
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> {
            var root = literal("bdweather").requires(source -> source.hasPermissionLevel(2));
            for (WeatherModel.Mode m : WeatherModel.Mode.values()) {
                root.then(literal(m.name().toLowerCase(java.util.Locale.ROOT)).executes(ctx -> {
                    ServerWorld w = ctx.getSource().getServer().getOverworld(); Atmosphere a = get(w);
                    a.mode = m; a.manualTicks = m == WeatherModel.Mode.AUTO ? 0 : 12000;
                    if (m != WeatherModel.Mode.AUTO) w.setWeather(m == WeatherModel.Mode.CLEAR ? 12000 : 0,
                            12000, m != WeatherModel.Mode.CLEAR, m == WeatherModel.Mode.STORM);
                    a.markDirty();
                    ctx.getSource().sendFeedback(() -> Text.literal("BaseDefense: " + m.name()), true);
                    return 1;
                }));
            }
            dispatcher.register(root);
        });
    }
    private void tick(ServerWorld world) {
        boolean changed=rain>0||wet>0||wasRain||wasThunder||manualTicks>0||stormHold>0;
        boolean raining = world.isRaining();
        if (raining && !wasRain) { age = 0; heavy = world.getRandom().nextFloat() < .24f; }
        wasRain = raining; age = raining ? Math.min(age + 1, 240000) : 0;
        if (manualTicks > 0 && (--manualTicks == 0 || (manualTicks < 11800 && ((mode == WeatherModel.Mode.CLEAR && raining) || (mode != WeatherModel.Mode.CLEAR && mode != WeatherModel.Mode.AUTO && !raining))))) { mode = WeatherModel.Mode.AUTO; manualTicks=0; }
        boolean thunder=world.isThundering();
        if(raining && thunder && !wasThunder) stormHold=3000;
        wasThunder=thunder;
        if(!raining) stormHold=0;
        else if(stormHold>0) stormHold--;
        float target = WeatherModel.rainTarget(mode, raining, thunder || stormHold>0, heavy, age);
        rain = WeatherModel.approach(rain, target, .0025f); wet = WeatherModel.wetness(wet, WeatherModel.forcedSnow(mode)?0:rain);
        if(changed||raining||thunder)markDirty();
        boolean inStorm=!WeatherModel.forcedSnow(mode)&&target>=.98f && rain>=.72f;
        if(inStorm&&!stormActive) nextThunder=18+world.getRandom().nextInt(30);
        stormActive=inStorm;
        if (inStorm && --nextThunder <= 0) {
            nextThunder = 105 + world.getRandom().nextInt(105);
            // Shared, non-damaging atmospheric lightning; no loading chunks or block changes.
            // One storm front per group of nearby players.
            java.util.List<ServerPlayerEntity> unserved = new java.util.ArrayList<>(world.getPlayers());
            unserved.removeIf(p->!rainyBiome(world,p.getBlockPos().up()));
            while (!unserved.isEmpty()) {
                ServerPlayerEntity p = unserved.remove(0);
                double angle = world.getRandom().nextDouble() * Math.PI * 2;
                double distance = 72 + world.getRandom().nextDouble() * 78;
                double x = p.getX() + Math.cos(angle) * distance, z = p.getZ() + Math.sin(angle) * distance;
                double y = p.getY() + 58 + world.getRandom().nextDouble()*34; long boltSeed = world.getRandom().nextLong();
                java.util.List<ServerPlayerEntity> group = new java.util.ArrayList<>();
                group.add(p);
                unserved.removeIf(other -> { if (other.squaredDistanceTo(p) < 180 * 180) { group.add(other); return true; } return false; });
                for (ServerPlayerEntity targetPlayer : group) {
                    if (!ServerPlayNetworking.canSend(targetPlayer, THUNDER)) continue;
                    var buf = PacketByteBufs.create(); buf.writeDouble(x); buf.writeDouble(y); buf.writeDouble(z); buf.writeLong(boltSeed);
                    ServerPlayNetworking.send(targetPlayer, THUNDER, buf);
                }
            }
        }
    }
    private void send(ServerWorld w, ServerPlayerEntity p) {
        if (!ServerPlayNetworking.canSend(p, SYNC)) return;
        var buf = PacketByteBufs.create();
        float speed = WeatherModel.strength(rain, w.getTime(), seed);
        double angle = WeatherModel.direction(w.getTime(), seed);
        buf.writeFloat(rain); buf.writeFloat(wet); buf.writeFloat((float)Math.cos(angle) * speed); buf.writeFloat((float)Math.sin(angle) * speed);
        // Optional trailing flag: old readers still see the original four floats.
        buf.writeBoolean(WeatherModel.forcedSnow(mode));
        ServerPlayNetworking.send(p, SYNC, buf);
    }
    public static boolean rainyBiome(net.minecraft.world.World w, BlockPos pos) {
        return w.getBiome(pos).value().getPrecipitation(pos) == Biome.Precipitation.RAIN;
    }
    public static Biome.Precipitation precipitation(Biome biome,BlockPos pos,boolean forcedSnow) {
        var type=biome.getPrecipitation(pos);
        return forcedSnow&&type!=Biome.Precipitation.NONE?Biome.Precipitation.SNOW:type;
    }
    public static Biome.Precipitation precipitation(net.minecraft.world.World w,BlockPos pos,boolean forcedSnow) {
        return precipitation(w.getBiome(pos).value(),pos,forcedSnow);
    }
    private void movement(ServerWorld w, ServerPlayerEntity p) {
        EntityAttributeInstance attr = p.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);
        if (attr == null) return;
        Vec3d previous=previousPositions.put(p,p.getPos());
        double slow = 0;
        BlockPos pos = p.getBlockPos().up();
        if (rain > .66f && p.getWorld() == w && !p.isCreative() && !p.isSpectator() && !p.hasVehicle() && !p.isSwimming()
                && !p.isFallFlying() && w.isSkyVisible(pos)) {
            var type=precipitation(w,pos,WeatherModel.forcedSnow(mode));
            float wind = WeatherModel.strength(rain, w.getTime(), seed);
            double angle = WeatherModel.direction(w.getTime(), seed);
            Vec3d v = previous == null ? Vec3d.ZERO : p.getPos().subtract(previous).multiply(1,0,1);
            if (v.lengthSquared()>25) v=Vec3d.ZERO;
            Vec3d dir = v.lengthSquared() > .0025 ? v.normalize() : Vec3d.ZERO;
            double against=-dir.dotProduct(new Vec3d(Math.cos(angle),0,Math.sin(angle)));
            if(type==Biome.Precipitation.RAIN) slow=WeatherModel.slow(rain,wind,against);
            else if(type==Biome.Precipitation.SNOW) slow=WeatherModel.snowSlow(rain,wind,against);
        }
        EntityAttributeModifier old = attr.getModifier(SLOW);
        if (old != null && Math.abs(old.getValue() + slow) < .001) return;
        if (old != null) attr.removeModifier(SLOW);
        if (slow > 0) attr.addTemporaryModifier(new EntityAttributeModifier(SLOW, "BaseDefense Storm resistance", -slow, EntityAttributeModifier.Operation.MULTIPLY_TOTAL));
    }
}
