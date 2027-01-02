package com.lesha_top1972.basedefense.skill;

import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.weapon.KatanaCombat;
import com.lesha_top1972.basedefense.weapon.CleaverCombat;
import com.lesha_top1972.basedefense.effect.ModEffects;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.TypedActionResult;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import java.util.UUID;

/**
 * Применение навыков (всё решает сервер): клавиша слота → пакет {@link #C2S_USE} → проверки → запуск,
 * перезарядка, окончание. Клиент получает {@link #S2C_ANIM} (поза — своя и чужие), {@link #S2C_HIT} (толчок рук
 * при ударе по блоку) и {@link #S2C_CD} (перезарядка для панели).
 */
public final class Skills {

    /** C2S: varInt номер ячейки 0..2 или FOLLOW_INPUT для продолжения ЛКМ. */
    public static final Identifier C2S_USE = new Identifier(Basedefense.MOD_ID, "skill_use");
    /** S2C: varInt entityId, varInt номер навыка (−1 — конец, −2 — продолжение ЛКМ), varInt длительность. */
    public static final Identifier S2C_ANIM = new Identifier(Basedefense.MOD_ID, "skill_anim");
    /** S2C: varInt entityId — удар приняла стойка. */
    public static final Identifier S2C_HIT = new Identifier(Basedefense.MOD_ID, "skill_hit");
    /** S2C: varInt entityId, varInt фаза навыка (1 — началась контратака «Блок‑Тремора»). */
    public static final Identifier S2C_PHASE = new Identifier(Basedefense.MOD_ID, "skill_phase");
    /** S2C: varInt номер навыка, varInt тиков перезарядки. */
    public static final Identifier S2C_CD = new Identifier(Basedefense.MOD_ID, "skill_cd");
    /** S2C: double x, y, z цели, float высота, varInt число стаков ожога — «Провокация тремора» сработала. */
    public static final Identifier S2C_PROVOKE = new Identifier(Basedefense.MOD_ID, "skill_provoke");

    /** Идущий навык игрока. */
    public static final class Active {
        public final Skill skill;
        public final int start;
        /** Когда стойка кончится (сдвигается раньше, если она приняла удар). */
        public int end;
        /** Когда последний раз сработал «приём удара» (чтобы один взмах не считался дважды). */
        public int lastHit = -100;
        /** «Блок‑Тремор»: тик начала контратаки (−1 — её нет), ударила ли уже, и кого бьёт. */
        public int counterStart = -1;
        StrengthTest test;
        Severance slice;
        MetalRing ring;
        HandStrike hands;
        CrimsonCast blood;
        StormWing storm;
        boolean pendingDaze,follow;
        SkillTimeline.Cursor contacts;
        public UUID counterTarget;
        boolean steppedBack, lunged;
        CounterStep.Run run;
        double counterFloor = Double.NaN;

        Active(Skill skill, int start, int end) {
            this.skill = skill;
            this.start = start;
            this.end = end;
        }
    }

    // A short press during recovery belongs only to this weapon, world and equipped skill.
    private record Link(Skill skill,int slot,int hotbar,net.minecraft.item.ItemStack weapon,
                        net.minecraft.server.world.ServerWorld world,int due) {
        boolean valid(ServerPlayerEntity p) {
            return p.isAlive() && !p.isRemoved() && !p.isUsingItem() && !busy(p)
                    && p.getServerWorld()==world && p.getInventory().selectedSlot==hotbar
                    && p.getMainHandStack()==weapon && !ModEffects.isFrozen(p) && !ModEffects.isStunned(p)
                    && skill.id.equals(Spirit.loadout(p)[slot]);
        }
    }
    private static final Map<ServerPlayerEntity,Link> LINKS=new HashMap<>();
    public static final int FOLLOW_INPUT=-1, FOLLOW_ANIM=-2;
    private static final Map<UUID, Active> ACTIVE = new HashMap<>();
    private static final Map<UUID, EnumMap<Skill, Integer>> COOLDOWN = new HashMap<>();

    private static final Set<UUID> FAST_CD = new HashSet<>();

    private Skills() {
    }

    public static void init() {
        SkillEffects.init();
        MobCounters.init();
        Spirit.init();
        ServerPlayNetworking.registerGlobalReceiver(C2S_USE, (server, player, handler, buf, sender) -> {
            int slot = buf.readVarInt();
            server.execute(() -> {
                if (server.getPlayerManager().getPlayer(player.getUuid())!=player) return;
                if (slot!=FOLLOW_INPUT) { use(server,player,slot); return; }
                Active cast=active(player);
                if (cast!=null && WeaponTempo.accepts(cast.skill,server.getTicks()-cast.start)) cast.follow=true;
            });
        });
        ServerTickEvents.END_SERVER_TICK.register(Skills::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            LINKS.remove(handler.player);
            StrengthTest.release(handler.player);
            removeCast(handler.player.getUuid());
            FAST_CD.remove(handler.player.getUuid());
            COOLDOWN.remove(handler.player.getUuid());
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            LINKS.remove(oldPlayer);
            StrengthTest.release(newPlayer);
            removeCast(newPlayer.getUuid());
            COOLDOWN.remove(newPlayer.getUuid());
        });
        // в стойке и под оглушением нельзя бить, ломать, ставить блоки и пользоваться предметами
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) ->
                busy(player) || com.lesha_top1972.basedefense.item.SyringeItem.injecting(player) ? ActionResult.FAIL : ActionResult.PASS);
        AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) ->
                busy(player) || com.lesha_top1972.basedefense.item.SyringeItem.injecting(player) ? ActionResult.FAIL : ActionResult.PASS);
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> busy(player) || com.lesha_top1972.basedefense.item.SyringeItem.injecting(player) ? ActionResult.FAIL : ActionResult.PASS);
        UseItemCallback.EVENT.register((player, world, hand) ->
                busy(player) || com.lesha_top1972.basedefense.item.SyringeItem.injecting(player) ? TypedActionResult.fail(player.getStackInHand(hand)) : TypedActionResult.pass(player.getStackInHand(hand)));
        net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents.START_TRACKING.register((entity,viewer)->{
            if (!(entity instanceof ServerPlayerEntity actor)) return;
            Active cast=active(actor);
            if (cast==null || (cast.blood==null && cast.hands==null && cast.test==null && cast.slice==null && cast.storm==null && cast.ring==null)) return;
            int left=cast.end-actor.getServer().getTicks();
            if (left>0) sendOne(viewer,actor,cast.skill.ordinal(),left);
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            for (UUID id : new ArrayList<>(ACTIVE.keySet())) removeCast(id);
            LINKS.clear();
            FAST_CD.clear();
            COOLDOWN.clear();
        });
        CrimsonCast.init();
        SkillCommands.init();
    }

    /** Игрок занят: держит стойку или оглушён. (На клиенте идущий навык неизвестен — там работает только «оглушён».) */
    public static boolean busy(PlayerEntity p) {
        return ACTIVE.containsKey(p.getUuid()) || SkillEffects.isDazed(p);
    }

    public static boolean punching(Entity e) {
        Active cast=active(e);
        return cast!=null && cast.hands!=null;
    }

    public static Active active(Entity e) {
        return e == null ? null : ACTIVE.get(e.getUuid());
    }

    public static boolean isActive(Entity e, Skill skill) {
        Active a = active(e);
        return a != null && a.skill == skill;
    }

    // ------------------------------------------------------------------ запуск

    static void use(MinecraftServer server, ServerPlayerEntity p, int slot) {
        if (com.lesha_top1972.basedefense.item.SyringeItem.injecting(p) || slot < 0 || slot >= SpiritState.ACTIVE || !p.isAlive() || p.isSpectator() || ACTIVE.containsKey(p.getUuid())
                || SkillEffects.isDazed(p) || ModEffects.isFrozen(p) || ModEffects.isStunned(p)) {
            return;
        }
        Skill skill = Skill.byId(Spirit.loadout(p)[slot]);
        if (skill == null || skill.passive() || !SpiritState.get(server).available(p.getUuid(), skill, p.isCreative())) {
            return;
        }
        int now = server.getTicks();
        EnumMap<Skill, Integer> cds = COOLDOWN.computeIfAbsent(p.getUuid(), k -> new EnumMap<>(Skill.class));
        if (cds.getOrDefault(skill, 0) > now) {
            return;
        }
        int delay=switch(skill){
            case SEVERANCE, SPACE_RIFT -> KatanaCombat.skillDelay(p);
            case STRENGTH_TEST -> CleaverCombat.skillDelay(p);
            case BLOOD_FEAST -> BloodBladesCombat.feastDelay(p);
            default -> 0;
        };
        if(delay>0){
            if(delay<=5) LINKS.put(p,new Link(skill,slot,p.getInventory().selectedSlot,p.getMainHandStack(),p.getServerWorld(),now+delay));
            return;
        }
        int length=WeaponTempo.duration(skill);
        Active cast = new Active(skill, now, now + length);
        if(skill.crimson()){
            cast.blood=CrimsonCast.start(p,skill);
            if(cast.blood==null)return;
        }else if(skill.hands!=null){
            cast.hands=HandStrike.start(p,skill);
            if(cast.hands==null)return;
        } else if (skill == Skill.SEVERANCE || skill == Skill.SPACE_RIFT) {
            cast.slice = Severance.start(p,skill == Skill.SPACE_RIFT);
            if (cast.slice == null) return;
        }
        if (skill == Skill.STORM_WING) {
            if(SpearCombat.deferStorm(p,slot))return;
            cast.storm = StormWing.start(p);
            if (cast.storm == null) return;
        }
        if (skill == Skill.METAL_RING) {
            if(HammerCombat.deferRing(p,slot))return;
            cast.ring = MetalRing.start(p);
            if (cast.ring == null) return;
        }
        if (skill == Skill.STRENGTH_TEST) {
            cast.test = StrengthTest.start(p);
            if (cast.test == null) return;
        }
        int duration = skill.cooldownTicks(FAST_CD.contains(p.getUuid()));
        cds.put(skill, now + duration);
        LINKS.remove(p);
        ACTIVE.put(p.getUuid(), cast);
        Entity foe = cast.test != null ? p.getWorld().getEntityById(cast.test.targetId())
                : cast.slice != null ? cast.slice.target : cast.storm != null ? cast.storm.target
                : cast.ring != null ? cast.ring.target : cast.hands!=null ? cast.hands.target : cast.blood!=null ? cast.blood.target : null;
        if (foe instanceof com.lesha_top1972.basedefense.entity.enemy.bloodthirster.BloodthirsterEntity boss) {
            boss.clash(p);
        }
        if (skill == Skill.SPACE_RIFT) Spirit.remember(p);
        if (skill.spiritOnUse != 0) {
            cast.pendingDaze=skill.spiritOnUse<0 && Spirit.get(p)+skill.spiritOnUse<Spirit.DAZE_BELOW;
            Spirit.add(p, skill.spiritOnUse);
        }
        if (cast.test != null) {
            cast.test.bind(p.getUuid());
            // Discard any impulse queued in the same tick before the server accepted the cast.
            p.setVelocity(net.minecraft.util.math.Vec3d.ZERO);
            p.velocityModified = true;
        } else if (cast.slice == null && cast.storm == null && cast.ring == null && cast.hands == null && cast.blood == null) p.getServerWorld().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ITEM_ARMOR_EQUIP_IRON,
                SoundCategory.PLAYERS, 1.0f, 0.7f);
        sendAnim(p, skill.ordinal(), length);
        sendCooldown(p, skill, duration);
    }

    static boolean fastCooldown(ServerPlayerEntity p) {
        return FAST_CD.contains(p.getUuid());
    }

    static void setFastCooldown(ServerPlayerEntity p, boolean enabled) {
        UUID id = p.getUuid();
        if (!enabled) {
            FAST_CD.remove(id);
            return;
        }
        FAST_CD.add(id);
        int now = p.getServer().getTicks();
        var cds = COOLDOWN.get(id);
        if (cds == null) return;
        for (var entry : cds.entrySet()) {
            Skill skill = entry.getKey();
            int left = entry.getValue() - now;
            if (left <= 0) continue;
            int capped = Math.min(left, skill.cooldownTicks(true));
            entry.setValue(now + capped);
            sendCooldown(p, skill, capped);
        }
    }

    private static void sendCooldown(ServerPlayerEntity p, Skill skill, int ticks) {
        PacketByteBuf cd = PacketByteBufs.create();
        cd.writeVarInt(skill.ordinal());
        cd.writeVarInt(ticks);
        ServerPlayNetworking.send(p, S2C_CD, cd);
    }

    private static Active removeCast(UUID id) {
        Active a = ACTIVE.remove(id);
        if (a != null && a.test != null) a.test.unbind(id);
        return a;
    }

    static void end(MinecraftServer server, UUID id) {
        end(server,id,false);
    }

    private static void end(MinecraftServer server, UUID id, boolean follow) {
        Active a = removeCast(id);
        ServerPlayerEntity p = server.getPlayerManager().getPlayer(id);
        if (a != null && p != null) {
            if (a.blood!=null || a.hands!=null || a.test!=null || a.slice!=null || a.ring!=null || a.storm!=null) StrengthTest.release(p);
            if (a.pendingDaze && p.isAlive()) Spirit.daze(p);
            sendAnim(p, follow ? FOLLOW_ANIM : -1, 0);
        }
    }

    private static void tick(MinecraftServer server) {
        if(!LINKS.isEmpty())for(var p:new ArrayList<>(LINKS.keySet())){
            var link=LINKS.get(p);
            if(!link.valid(p)){ LINKS.remove(p); continue; }
            if(server.getTicks()>=link.due){
                LINKS.remove(p);
                // A later ordinary swing supersedes the old request.
                int delay=link.skill==Skill.BLOOD_FEAST?BloodBladesCombat.feastDelay(p):link.skill==Skill.STRENGTH_TEST ? CleaverCombat.skillDelay(p) : KatanaCombat.skillDelay(p);
                if(server.getTicks()==link.due && delay==0)use(server,p,link.slot);
            }
        }
        if (ACTIVE.isEmpty()) {
            return;
        }
        int now = server.getTicks();
        for (UUID id : new ArrayList<>(ACTIVE.keySet())) {
            Active a = ACTIVE.get(id);
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(id);
            // Control effects still prevent activation. Once committed, finish the braced sequence.
            if (a == null || p == null || !p.isAlive() || p.isSpectator()
                    || (!a.skill.holdsStance() && (SkillEffects.isDazed(p) || ModEffects.isFrozen(p) || ModEffects.isStunned(p)))) {
                end(server, id);
                continue;
            }
            int ageTicks=now-a.start;
            int score=Math.round(WeaponTempo.score(a.skill,ageTicks));
            if(a.blood!=null && !a.blood.tick(p,ageTicks)){
                end(server,id);
                continue;
            }
            if(a.hands!=null && !a.hands.tick(p,ageTicks)){
                end(server,id);
                continue;
            }
            if (a.storm != null && !a.storm.tick(p, score)) {
                end(server, id);
                continue;
            }
            if (a.ring != null && !a.ring.tick(p, now - a.start)) {
                end(server, id);
                continue;
            }
            if (a.ring!=null && a.ring.follow && now-a.start>=SkillTimeline.RING_NEXT){
                end(server,id);
                HammerCombat.press(p);
                continue;
            }
            if (a.slice != null && !a.slice.tick(p, score)) {
                end(server, id);
                continue;
            }
            if (a.test != null && !a.test.tick(p, score)) {
                end(server, id);
                continue;
            }
            if (a.follow && ageTicks>=WeaponTempo.next(a.skill) && !p.isUsingItem() && !a.pendingDaze
                    && !ModEffects.isFrozen(p) && !ModEffects.isStunned(p) && !SkillEffects.isDazed(p)) {
                end(server,id,true);
                if(a.skill==Skill.BLOOD_FEAST) BloodBladesCombat.afterFeast(p);
                else if (a.storm!=null) SpearCombat.press(p);
                else if(a.test!=null) CleaverCombat.followSkill(p);
                else KatanaCombat.followSkill(p);
                continue;
            }
            if (a.counterStart >= 0) {                       // контратака «Блок‑Тремора»
                int age = now - a.counterStart;
                CounterStep.tick(p, a, age);
                while (a.contacts.poll(age) >= 0) {
                    BlockTremorSkill.strike(p, a);
                }
                if (age >= SkillTimeline.COUNTER.duration()) {
                    a.counterStart = -1;
                    a.end = now;                             // контратака отыграла — стойка сбрасывается
                }
            }
            if (now >= a.end && a.counterStart < 0) {
                end(server, id);
            }
        }
    }

    // ------------------------------------------------------------------ пакеты

    /** Поза навыка — самому игроку и всем, кто его видит. */
    static void sendAnim(ServerPlayerEntity p, int skillOrdinal, int duration) {
        ArrayList<ServerPlayerEntity> to = new ArrayList<>(PlayerLookup.tracking(p));
        to.add(p);
        for (ServerPlayerEntity other : to) sendOne(other,p,skillOrdinal,duration);
    }

    private static void sendOne(ServerPlayerEntity viewer,ServerPlayerEntity actor,int ordinal,int remaining) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeVarInt(actor.getId());
        buf.writeVarInt(ordinal);
        buf.writeVarInt(remaining);
        if (Skill.aimed(ordinal) && ordinal!=Skill.STRENGTH_TEST.ordinal()) {
            var cast=active(actor);
            var target=cast.blood!=null?cast.blood.target:cast.hands!=null?cast.hands.target:cast.storm!=null?cast.storm.target:cast.ring!=null?cast.ring.target:cast.slice.target;
            buf.writeVarInt(target.getId());
            buf.writeDouble(target.getX()).writeDouble(target.getY()).writeDouble(target.getZ());
        }
        if(ordinal==Skill.STRENGTH_TEST.ordinal()) {
            buf.writeVarInt(active(actor).test.targetId());
            var point=active(actor).test.aim();
            buf.writeDouble(point.x); buf.writeDouble(point.y); buf.writeDouble(point.z);
        }
        ServerPlayNetworking.send(viewer,S2C_ANIM,buf);
    }

    public static final Identifier S2C_STEP = new Identifier(Basedefense.MOD_ID, "counter_step");

    static void sendStep(ServerPlayerEntity p, net.minecraft.util.math.Vec3d start,
                         net.minecraft.util.math.Vec3d end, boolean forward) {
        for (var viewer : PlayerLookup.around(p.getServerWorld(), end, 48)) {
            var buf = PacketByteBufs.create();
            buf.writeVarInt(p.getId());
            buf.writeBoolean(forward);
            buf.writeDouble(start.x).writeDouble(start.y).writeDouble(start.z);
            buf.writeDouble(end.x).writeDouble(end.y).writeDouble(end.z);
            ServerPlayNetworking.send(viewer, S2C_STEP, buf);
        }
    }

    static void sendPhase(ServerPlayerEntity p, int phase) {
        ArrayList<ServerPlayerEntity> to = new ArrayList<>(PlayerLookup.tracking(p));
        to.add(p);
        for (ServerPlayerEntity other : to) {
            PacketByteBuf buf = PacketByteBufs.create();
            buf.writeVarInt(p.getId());
            buf.writeVarInt(phase);
            ServerPlayNetworking.send(other, S2C_PHASE, buf);
        }
    }

    /** Стойка приняла удар: через несколько тиков (пока играет толчок рук) она сбрасывается. */
    static void dropSoon(MinecraftServer server, Active a) {
        a.end = Math.min(a.end, server.getTicks() + 7);
    }

    /** «Провокация тремора» сработала на цели — громкий эффект всем рядом. */
    static void sendProvoke(net.minecraft.server.world.ServerWorld w, net.minecraft.entity.LivingEntity target, int burn) {
        for (ServerPlayerEntity other : PlayerLookup.around(w, target.getPos(), 80.0)) {
            PacketByteBuf buf = PacketByteBufs.create();
            buf.writeDouble(target.getX());
            buf.writeDouble(target.getY());
            buf.writeDouble(target.getZ());
            buf.writeFloat(target.getHeight());
            buf.writeVarInt(burn);
            ServerPlayNetworking.send(other, S2C_PROVOKE, buf);
        }
    }

    static void sendHit(ServerPlayerEntity p) {
        ArrayList<ServerPlayerEntity> to = new ArrayList<>(PlayerLookup.tracking(p));
        to.add(p);
        for (ServerPlayerEntity other : to) {
            PacketByteBuf buf = PacketByteBufs.create();
            buf.writeVarInt(p.getId());
            ServerPlayNetworking.send(other, S2C_HIT, buf);
        }
    }
}
