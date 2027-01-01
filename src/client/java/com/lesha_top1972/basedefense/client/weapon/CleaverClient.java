package com.lesha_top1972.basedefense.client.weapon;

import com.lesha_top1972.basedefense.client.skill.SkillRig;
import com.lesha_top1972.basedefense.client.skill.SkillClient;
import com.lesha_top1972.basedefense.client.skill.Score;
import com.lesha_top1972.basedefense.skill.Skill;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;
import com.lesha_top1972.basedefense.client.weapon.fp.FpAnim;
import com.lesha_top1972.basedefense.sound.ModSounds;
import com.lesha_top1972.basedefense.weapon.CleaverCombat;
import com.lesha_top1972.basedefense.weapon.CleaverItem;
import com.lesha_top1972.basedefense.weapon.CleaverTimings;
import com.lesha_top1972.basedefense.weapon.KatanaCombat;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

/**
 * Тесак Громового тигра на клиенте (устроен как катана — KatanaClient).
 * <p>
 * 1‑е лицо (свой игрок): клипы assets/basedefense/fpanim/cleaver.json (tools/cleaver_gen.py): стойка, 3 обычных удара,
 * 3 взрывных, перезарядка, зарядки и две особые атаки. Плавные переходы, события клипа (звуки, «стоп‑кадр»),
 * наклон/крен камеры и обзор — из клипа.
 * <p>
 * Ввод: ЛКМ клик — обычный удар серии, ПКМ клик — взрывной удар серии (патрон), зажать ЛКМ — «Тигриный выпад»,
 * зажать ПКМ — «Тесак в узел», клавиша (V) — перезарядка. Шаги, рывок и подскок своего игрока — здесь.
 * <p>
 * 3‑е лицо (все игроки): позы CleaverMotion — тесак лежит на правом плече (покой; после удара возвращается туда же),
 * удары, зарядки, особые атаки, перезарядка; бёдра опускаются при широкой стойке. Руки — суставные (SkillRig.WeaponArms):
 * ванильные прячутся, вместо них рисуются гнутые в локте и запястье, кисть — точно на рукояти.
 */
public final class CleaverClient {

    // =====================================================================
    // 3‑е лицо
    // =====================================================================
    /** Нагрев клинка: остывает за столько тиков. */
    private static final float COOL_TICKS = 110f;

    static final class State {
        float test = -1, returnStart = -100;
        float[] returnPose,testEntry,testExit;
        float testSupport,exitTime;
        int clip = -1;
        float start = -1000f;
        float[] entry;
        float sampled=-100, impact=-100, carry;
        final SkillRig.WeaponArms arms=new SkillRig.WeaponArms();
        float charge1;
        float charge2;
        /** Заряжает особую атаку: вид (0 — нет) и с какого тика. */
        int chargeKind;
        float chargeStart = -1f;
        /** Нагрев: значение на момент heatAt (остывает линейно). */
        float heat;
        float heatAt;
        final Vector3f loader=new Vector3f();
        final BloodSwordPose.Frame weapon = new BloodSwordPose.Frame();
        boolean posed;
        /** След от 3‑го лица: {время, основание xyz, острие xyz, идёт ли} в пространстве модели (блоки). */
        record Edge(float[] line,CleaverMotion.TrailRoot root){}
        final ArrayDeque<Edge> trail = new ArrayDeque<>();

        float heat(float now) {
            return Math.max(0f, this.heat - (now - this.heatAt) / COOL_TICKS);
        }

        void addHeat(float now, float v) {
            this.heat = Math.min(1f, this.heat(now) + v);
            this.heatAt = now;
        }
    }

    private static final Map<Integer, State> STATES = new HashMap<>();
    private static long ticks;
    private static boolean bodyDirty;

    // =====================================================================
    // 1‑е лицо (свой игрок)
    // =====================================================================
    private static FpAnim anim;
    private static FpAnim.Clip action;
    private static double actionStart;
    private static int nextEvent;
    private static final FpAnim.Pose cur = new FpAnim.Pose();
    private static final FpAnim.Pose from = new FpAnim.Pose();
    private static final FpAnim.Pose tmpA = new FpAnim.Pose();
    private static final FpAnim.Pose tmpB = new FpAnim.Pose();
    private static double blendStart = -10;
    private static float blendLen = 0.1f;
    private static double clock;
    private static double lastReal = -1;

    private static boolean active;
    private static boolean held;

    // ввод и бой (свой игрок)
    private static KeyBinding reloadKey;
    private static int comboIdx = -1;
    private static boolean comboBlast;
    private static long comboStart = -1000;
    private static long restUntil;
    /** Заранее нажатый удар: 0 — нет, 1 — обычный, 2 — взрывной. */
    private static int buffered;
    private static long pressL = -1;
    private static long pressR = -1;
    private static boolean wasUse;
    private static int chargingKind;
    private static long chargeStartTick;
    private static boolean specialRunning;
    private static long busyUntil;                    // перезарядка / особая атака — до этого тика удары не идут
    private static long s1ReadyAt;
    private static long s2ReadyAt;
    private static int dashTicks;
    private static Vec3d dashDir = Vec3d.ZERO;
    /** Запланированные шаги «Тесака в узел»: тики и скорость; подскок. */
    private static final long[] stepAt = new long[3];
    private static long hopAt = -1;
    /** Предсказание патронов, пока сервер не прислал новое число. */
    private static int predRounds = -1;
    private static long predUntil;
    /** Внутренняя сила (шлёт сервер). */
    static int inner;

    private CleaverClient() {
    }

    public static void init() {
        reloadKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.basedefense.cleaver_reload", InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_V, "category.basedefense"));
        ClientPlayNetworking.registerGlobalReceiver(CleaverCombat.S2C, (client, handler, buf, sender) -> {
            int id = buf.readVarInt();
            int code = buf.readByte();
            client.execute(() -> {
                if (client.player==null) return;
                if (code>=CleaverCombat.CONTACT) {
                    State st=get(id);
                    if(st!=null && st.clip==code-CleaverCombat.CONTACT && now()-st.start<30)
                        st.impact=now();
                } else if (id != client.player.getId()) {
                    remoteAnim(state(id), code);
                }
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(CleaverCombat.SYNC, (client, handler, buf, sender) -> {
            int v = buf.readVarInt();
            client.execute(() -> inner = v);
        });
        HudRenderCallback.EVENT.register(CleaverHud::render);
        ClientTickEvents.END_CLIENT_TICK.register(CleaverClient::tick);
    }

    private static void remoteAnim(State st, int code) {
        if (code == CleaverCombat.ANIM_CHARGE1 || code == CleaverCombat.ANIM_CHARGE2) {
            st.chargeKind = code == CleaverCombat.ANIM_CHARGE1 ? 1 : 2;
            st.chargeStart = ticks;
        } else if (code == CleaverCombat.ANIM_CHARGE_END) {
            st.chargeKind = 0;
        } else if (code >= 0 && code < CleaverKeys.TP_CLIPS.length) {
            st.chargeKind = 0;
            begin(st, code, ticks);
            if (code >= CleaverCombat.ANIM_B && code < CleaverCombat.ANIM_RELOAD) {
                st.addHeat(ticks, code >= CleaverCombat.ANIM_S1 ? 1f : 0.4f);
            }
        }
    }

    static FpAnim anim() {
        if (anim == null) {
            anim = FpAnim.load("cleaver");
        }
        return anim;
    }

    static float now() {
        return ticks + MinecraftClient.getInstance().getTickDelta();
    }

    static State state(int id) {
        return STATES.computeIfAbsent(id, k -> new State());
    }

    static State get(int id) {
        return STATES.get(id);
    }

    public static boolean holdingLocal() {
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        return p != null && CleaverCombat.holding(p);
    }

    /** Патронов в барабане у своего игрока (с учётом только что сделанных выстрелов). */
    static int rounds(PlayerEntity p) {
        int r = CleaverItem.rounds(p.getMainHandStack());
        return predRounds >= 0 && ticks < predUntil ? Math.min(r, predRounds) : r;
    }

    private static void spend(PlayerEntity p, int n) {
        predRounds = Math.max(0, rounds(p) - n);
        predUntil = ticks + 12;
    }

    public static void beginTest(AbstractClientPlayerEntity p,int elapsed){
        State s=state(p.getId());
        float t=now()-s.start;
        s.testEntry=elapsed==0 && s.clip>=0 && s.clip<6 ?
                CleaverMotion.sample(s.clip,t-CleaverMotion.delay(s.clip,now()-s.impact),s.entry,s.charge1,s.charge2):null;
        s.testSupport=s.testEntry==null?0:CleaverMotion.plantWeight(s.clip,t,s.carry);
        s.testExit=null;
    }

    public static void finishTest(AbstractClientPlayerEntity p,float t,boolean local){
        State s=state(p.getId());
        s.testExit=TestMotion.body(t);
        s.exitTime=now();
        s.test=-1;
        s.returnPose=null;
        if(local && CleaverCombat.holding(p)){
            comboIdx=-1;
            startSwing(MinecraftClient.getInstance().player,false,false);
        }
    }

    private static void begin(State s, int idx, float t) {
        s.entry=CleaverMotion.sample(s.clip,t-s.start,s.entry,s.charge1,s.charge2);
        s.carry=CleaverMotion.plantWeight(s.clip,t-s.start,s.carry);
        if(s.testExit!=null && idx==0 && Math.abs(t-s.exitTime)<=2){
            s.entry=s.testExit;
            s.carry=1;
        }
        s.testExit=null;
        s.impact=-100;
        s.charge1=s.charge2=0;
        s.clip = idx;
        s.start = t;
        s.trail.clear();
    }

    private static void play(SoundEvent ev, float vol, float pitch) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player != null && c.world != null) {
            c.world.playSound(c.player.getX(), c.player.getY(), c.player.getZ(), ev, SoundCategory.PLAYERS, vol, pitch, false);
        }
    }

    private static void send(int act, int arg) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeByte(act);
        buf.writeByte(arg);
        ClientPlayNetworking.send(CleaverCombat.C2S, buf);
    }

    // =====================================================================
    // Ввод
    // =====================================================================
    /** Вместо ванильного удара (MinecraftClient.doAttack). @return true — клик съеден тесаком. */
    public static boolean onAttack() {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity p = client.player;
        if (p == null || !CleaverCombat.holding(p) || p.isSpectator()) {
            return false;
        }
        if (SkillClient.testAge(p.getId())>=0) return true;
        if (!specialRunning && chargingKind == 0) {
            pressL = ticks;
        }
        return true;
    }

    private static boolean busyLocal() {
        return specialRunning || chargingKind != 0 || ticks < busyUntil;
    }

    /** Короткий клик: удар серии (с учётом темпа и отдыха). blast — ПКМ. */
    private static void click(ClientPlayerEntity p, boolean blast) {
        if (busyLocal() || ticks < restUntil) {
            return;
        }
        if (blast && rounds(p) <= 0) {
            play(ModSounds.CLEAVER_DRY,.65f,1);
            startReload(p);                              // пусто — щелчок курка и сразу перезарядка
            return;
        }
        long age = ticks - comboStart;
        int min = comboBlast ? CleaverCombat.NEXT_MIN_B : CleaverCombat.NEXT_MIN_N;
        if (comboIdx >= 0 && comboIdx < 2 && age < min) {
            if (age >= 2) {
                buffered = blast ? 2 : 1;                // нажал чуть раньше — удар начнётся сам
            }
            return;
        }
        startSwing(p, blast);
    }

    private static void startSwing(ClientPlayerEntity p, boolean blast) { startSwing(p,blast,true); }

    private static void startSwing(ClientPlayerEntity p, boolean blast,boolean request) {
        if (blast && rounds(p) <= 0) {
            buffered = 0;
            return;
        }
        long age = ticks - comboStart;
        int idx = comboIdx >= 0 && comboIdx < 2 && age <= CleaverCombat.COMBO_WINDOW ? comboIdx + 1 : 0;
        comboIdx = idx;
        comboBlast = blast;
        comboStart = ticks;
        buffered = 0;
        if (idx == 2) {
            restUntil = ticks + (blast ? CleaverCombat.REST_B : CleaverCombat.REST_N);
        }
        queuedReload = false;
        comboSlot = p.getInventory().selectedSlot;
        State st = state(p.getId());
        begin(st, (blast ? CleaverCombat.ANIM_B : CleaverCombat.ANIM_N) + idx, ticks);
        if (blast) {
            spend(p, 1);
            st.addHeat(ticks, 0.4f);
        }
        startAction((blast ? "b" : "n") + (idx + 1), 0.09f);
        if(request)send(CleaverCombat.ACT_SWING, idx | (blast ? 4 : 0));
    }

    private static int comboSlot = -1;
    private static int reloadSlot = -1;
    private static boolean queuedReload;

    private static boolean cutting() {
        return comboIdx >= 0 && ticks - comboStart <= CleaverMotion.contactTick(comboIdx + (comboBlast ? 3 : 0));
    }

    /** Drive through the cut in two beats. Let vanilla collisions and friction finish the step. */
    private static void driveCut(ClientPlayerEntity p) {
        if (comboIdx < 0 || comboSlot != p.getInventory().selectedSlot || !p.isAlive()
                || p.isSpectator() || p.hasVehicle() || p.getAbilities().flying || p.isSneaking()
                || !p.isOnGround() || p.isTouchingWater() || p.isFallFlying()) return;
        int clip = comboIdx + (comboBlast ? 3 : 0);
        int lead = CleaverMotion.contactTick(clip) - (int)(ticks - comboStart);
        if (lead != 2 && lead != 1) return;
        Vec3d forward = Vec3d.fromPolar(0, p.getYaw());
        Vec3d side = new Vec3d(-forward.z, 0, forward.x);
        double cross = switch (comboIdx) {
            case 0 -> -.18;
            case 1 -> .38;
            default -> 0;
        };
        Vec3d axis = forward.add(side.multiply(cross)).normalize();
        double speed = (comboBlast ? CleaverCombat.DASH_B : CleaverCombat.DASH_N)[comboIdx];
        speed *= lead == 2 ? 1 : .71;
        // Leave room for the edge against a close target, including large mobs.
        var box = p.getBoundingBox();
        for (LivingEntity target : p.getWorld().getEntitiesByClass(LivingEntity.class,
                box.stretch(axis.multiply(2)).expand(.25), e -> e != p && e.isAlive() && !e.isSpectator())) {
            Vec3d delta = target.getPos().subtract(p.getPos());
            if (delta.dotProduct(axis) <= 0) continue;
            double gap = Math.sqrt(delta.horizontalLengthSquared()) - .5 * (p.getWidth() + target.getWidth());
            speed = Math.min(speed, Math.max(0, (gap - .54) * .55));
        }
        double extra = speed - p.getVelocity().dotProduct(axis);
        if (extra <= 0 || speed <= .01) return;
        Vec3d step = axis.multiply(speed);
        if (!p.getWorld().isSpaceEmpty(p, box.stretch(step))
                || p.getWorld().isSpaceEmpty(p, box.offset(step.multiply(1.6)).offset(0,-.45,0))) return;
        p.addVelocity(axis.x * Math.min(speed,extra), 0, axis.z * Math.min(speed,extra));
    }

    private static void dash(ClientPlayerEntity p, float speed) {
        Vec3d look = p.getRotationVector();
        Vec3d flat = new Vec3d(look.x, 0, look.z);
        if (flat.lengthSquared() > 1e-4) {
            flat = flat.normalize().multiply(speed * (p.isOnGround() ? 1.0 : 0.35));
            p.addVelocity(flat.x, 0, flat.z);
        }
    }

    private static boolean canCharge(ClientPlayerEntity p, int kind) {
        if (busyLocal() || cutting() || ticks < restUntil) {
            return false;
        }
        if (kind == 1) {
            return ticks >= s1ReadyAt && rounds(p) >= CleaverCombat.S1_ROUNDS;
        }
        return ticks >= s2ReadyAt && rounds(p) >= 1 && inner >= CleaverCombat.S2_INNER_MIN;
    }

    private static void startCharge(ClientPlayerEntity p, int kind) {
        chargingKind = kind;
        chargeStartTick = ticks;
        State st = state(p.getId());
        st.chargeKind = kind;
        st.chargeStart = ticks;
        buffered = 0;
        comboIdx = -1;
        startAction("charge" + kind, 0.15f);
        send(CleaverCombat.ACT_CHARGE, kind);
    }

    private static int chargeTicks(int kind) {
        return kind == 1 ? CleaverTimings.S1_CHARGE : CleaverTimings.S2_CHARGE;
    }

    private static void releaseCharge(ClientPlayerEntity p) {
        int kind = chargingKind;
        boolean ready = ticks - chargeStartTick >= chargeTicks(kind) - 2;
        chargingKind = 0;
        state(p.getId()).chargeKind = 0;
        if (ready) {
            send(CleaverCombat.ACT_RELEASE, kind);
            startSpecial(p, kind);
        } else {
            send(CleaverCombat.ACT_CANCEL, 0);
            if (action != null && action.name.startsWith("charge")) {
                endAction(0.18f);
            }
        }
    }

    private static void startSpecial(ClientPlayerEntity p, int kind) {
        Vec3d look = p.getRotationVector();
        Vec3d flat = new Vec3d(look.x, 0, look.z);
        dashDir = flat.lengthSquared() > 1e-4 ? flat.normalize() : Vec3d.ZERO;
        specialRunning = true;
        State st = state(p.getId());
        st.addHeat(ticks, 1f);
        if (kind == 1) {
            dashTicks = CleaverCombat.S1_DASH_TICKS;
            s1ReadyAt = ticks + CleaverCombat.S1_COOLDOWN;
            spend(p, CleaverCombat.S1_ROUNDS);
            begin(st, CleaverCombat.ANIM_S1, ticks);
        } else {
            s2ReadyAt = ticks + CleaverCombat.S2_COOLDOWN;
            spend(p, CleaverItem.MAX_ROUNDS);
            for (int i = 0; i < 3; i++) {
                stepAt[i] = ticks + CleaverTimings.S2_CUTS[i] - 1;
            }
            hopAt = ticks + CleaverTimings.S2_HOP;
            begin(st, CleaverCombat.ANIM_S2, ticks);
        }
        startAction("special" + kind, 0.03f);
    }

    private static void startReload(ClientPlayerEntity p) {
        if (busyLocal() || CleaverItem.rounds(p.getMainHandStack()) >= CleaverItem.MAX_ROUNDS) {
            return;
        }
        if (CleaverItem.reserve(p) == 0) {
            p.sendMessage(net.minecraft.text.Text.translatable("item.basedefense.tiger_cleaver.empty"), true);
            return;
        }
        if (cutting()) {
            queuedReload = true;
            buffered = 0;
            return;
        }
        reloadSlot = p.getInventory().selectedSlot;
        busyUntil = ticks + CleaverTimings.RELOAD_LEN - 5;
        buffered = 0;
        comboIdx = -1;
        predRounds = -1;
        begin(state(p.getId()), CleaverCombat.ANIM_RELOAD, ticks);
        startAction("reload", 0.08f);
        send(CleaverCombat.ACT_RELOAD, 0);
    }

    /** Сколько осталось до готовности особой атаки (1 — только что, 0 — готова) — для значков. */
    static float cooldown(int kind, float tickDelta) {
        float left = (kind == 1 ? s1ReadyAt : s2ReadyAt) - ticks - tickDelta;
        return left <= 0 ? 0f : Math.min(1f, left / (kind == 1 ? CleaverCombat.S1_COOLDOWN : CleaverCombat.S2_COOLDOWN));
    }

    private static void tick(MinecraftClient client) {
        ticks++;
        if (client.player == null || client.world == null) {
            STATES.clear();
            queuedReload = false;
            reloadSlot = -1;
            busyUntil = 0;
            comboIdx = -1;
            predRounds = -1;
            buffered = 0;
            action = null;
            inner = 0;
            return;
        }
        ClientPlayerEntity p = client.player;
        boolean holding = CleaverCombat.holding(p);
        if (holding && SkillClient.testAge(p.getId())>=0) {
            held=true;
            pressL=pressR=-1;
            comboIdx=-1;
            chargingKind=buffered=dashTicks=0;
            specialRunning=queuedReload=false;
            busyUntil=0;
            reloadSlot=predRounds=-1;
            wasUse=client.options.useKey.isPressed();
            while (reloadKey.wasPressed()) { /* no reload during the cast */ }
            update(0);
            return;
        }
        int slot = p.getInventory().selectedSlot;
        if (comboSlot != slot || !holding) {
            queuedReload = false;
            comboIdx = -1;
            buffered = 0;
        }
        if (reloadSlot >= 0 && (ticks >= busyUntil || !holding || slot != reloadSlot)) {
            if (ticks < busyUntil && action != null && "reload".equals(action.name)) {
                busyUntil = 0;
                STATES.remove(p.getId());
                if (holding) held = false;
            }
            reloadSlot = -1;
        }
        if (holding && !held) {                          // достал тесак
            action = null;
            specialRunning = false;
            startAction("draw", 0.02f);
        }
        if (!holding && held) {
            if (chargingKind != 0) {
                chargingKind = 0;
                send(CleaverCombat.ACT_CANCEL, 0);
            }
            specialRunning = false;
            busyUntil = 0;
            dashTicks = 0;
            comboIdx = -1;
            predRounds = -1;
            hopAt = -1;
            pressL = -1;
            pressR = -1;
            buffered = 0;
        }
        held = holding;
        if (holding) {
            // --- серия: заранее нажатый удар ---
            if (buffered != 0 && ticks - comboStart >= (comboBlast ? CleaverCombat.NEXT_MIN_B : CleaverCombat.NEXT_MIN_N)) {
                startSwing(p, buffered == 2);
            }
            boolean screen = client.currentScreen != null;
            boolean downL = client.options.attackKey.isPressed() && !screen;
            boolean downR = client.options.useKey.isPressed() && !screen;
            if (downR && !wasUse && !specialRunning && chargingKind == 0) {
                pressR = ticks;
            }
            wasUse = downR;
            if (chargingKind != 0) {
                boolean down = chargingKind == 1 ? downL : downR;
                if (!down || ticks - chargeStartTick >= chargeTicks(chargingKind) + CleaverCombat.AUTO_RELEASE) {
                    releaseCharge(p);                    // отпустил (или готово и держат долго — бьёт сам)
                    pressL = -1;
                    pressR = -1;
                }
            } else {
                // --- ЛКМ: клик — обычный удар, держат — «Тигриный выпад» ---
                if (pressL >= 0) {
                    if (!downL) {
                        pressL = -1;
                        click(p, false);
                    } else if (ticks - pressL >= CleaverCombat.HOLD_START && canCharge(p, 1)) {
                        pressL = -1;
                        pressR = -1;
                        startCharge(p, 1);
                    }
                }
                // --- ПКМ: клик — взрывной удар, держат — «Тесак в узел» ---
                if (pressR >= 0 && chargingKind == 0) {
                    if (!downR) {
                        pressR = -1;
                        click(p, true);
                    } else if (ticks - pressR >= CleaverCombat.HOLD_START && canCharge(p, 2)) {
                        pressR = -1;
                        pressL = -1;
                        startCharge(p, 2);
                    }
                }
            }
            if (queuedReload && !cutting()) {
                queuedReload = false;
                startReload(p);
            }
            while (reloadKey.wasPressed()) {
                startReload(p);
            }
            driveCut(p);
            // --- движение особых атак ---
            if (dashTicks > 0) {
                dashTicks--;
                double sp = CleaverCombat.S1_DASH_SPEED;
                p.setVelocity(dashDir.x * sp, Math.min(0.0, p.getVelocity().y * 0.2), dashDir.z * sp);
                p.fallDistance = 0f;
                if (dashTicks == 0) {
                    p.setVelocity(dashDir.x * 0.2, p.getVelocity().y, dashDir.z * 0.2);
                }
            }
            if (specialRunning && hopAt >= 0) {
                for (int i = 0; i < 3; i++) {
                    if (ticks == stepAt[i]) {
                        dash(p, CleaverCombat.S2_STEP[i]);
                    }
                }
                if (ticks == hopAt) {
                    hopAt = -1;
                    if (p.isOnGround()) {
                        Vec3d look = p.getRotationVector();
                        Vec3d flat = new Vec3d(look.x, 0, look.z);
                        flat = flat.lengthSquared() > 1e-4 ? flat.normalize().multiply(0.35) : Vec3d.ZERO;
                        p.setVelocity(flat.x, 0.40, flat.z);
                    }
                }
            }
        } else {
            while (reloadKey.wasPressed()) {
                // не тесак в руке — нажатие пропадает
            }
            wasUse = false;
        }
        // события клипа и время 1‑го лица — и без отрисовки (звуки идут и от 3‑го лица)
        update(0f);
        // частицы у всех игроков с тесаком: зарядка, аура внутренней силы у себя
        for (PlayerEntity pl : client.world.getPlayers()) {
            State st = STATES.get(pl.getId());
            if (st != null && st.chargeKind != 0 && CleaverCombat.holding(pl) && ticks % 2 == 0) {
                Vec3d c = pl.getPos().add(0, 0.9, 0);
                double ang = client.world.random.nextDouble() * Math.PI * 2;
                double rad = 1.2 + client.world.random.nextDouble() * 0.6;
                Vec3d s = c.add(Math.cos(ang) * rad, (client.world.random.nextDouble() - 0.4) * 1.2, Math.sin(ang) * rad);
                Vec3d vel = c.subtract(s).multiply(0.09);
                client.world.addParticle(st.chargeKind == 2 ? ParticleTypes.FLAME : ParticleTypes.SMALL_FLAME, s.x, s.y, s.z, vel.x, vel.y, vel.z);
            }
        }
        if (holding && inner >= CleaverCombat.S2_INNER_MIN && ticks % 4 == 0 && !client.options.getPerspective().isFirstPerson()) {
            double ang = client.world.random.nextDouble() * Math.PI * 2;
            client.world.addParticle(ParticleTypes.WAX_ON, p.getX() + Math.cos(ang) * 0.5, p.getY() + 0.2 + client.world.random.nextDouble() * 1.4,
                    p.getZ() + Math.sin(ang) * 0.5, 0, 0.6, 0);
        }
        STATES.entrySet().removeIf(e -> {
            Entity ent = client.world.getEntityById(e.getKey());
            return !(ent instanceof PlayerEntity pl) || !CleaverCombat.holding(pl);
        });
    }

    // =====================================================================
    // 1‑е лицо: клипы
    // =====================================================================
    private static void startAction(String name, float blend) {
        FpAnim.Clip c = anim().clip(name);
        if (c == null) {
            return;
        }
        from.set(cur);
        blendStart = clock;
        blendLen = Math.max(0.001f, blend);
        action = c;
        actionStart = clock;
        nextEvent = 0;
    }

    private static void endAction(float blend) {
        from.set(cur);
        blendStart = clock;
        blendLen = blend;
        action = null;
        specialRunning = false;
    }

    /** Обновить время и позу 1‑го лица (из тика — tickDelta 0, из кадра — настоящий). */
    public static void update(float tickDelta) {
        MinecraftClient c = MinecraftClient.getInstance();
        ClientPlayerEntity p = c.player;
        if (p == null || !CleaverCombat.holding(p)) {
            active = false;
            action = null;
            specialRunning = false;
            return;
        }
        double real = (ticks + tickDelta) / 20.0;
        if (lastReal < 0 || real - lastReal > 1.0) {
            lastReal = real;
        }
        double dt = real - lastReal;
        if (dt <= 0 && active) {
            return;
        }
        lastReal = real;
        clock += dt;
        boolean first = !active;
        active = true;
        FpAnim a = anim();
        a.sample(a.clip("idle"), (float) clock, tmpA);
        float test=SkillClient.testAge(p.getId());
        if (test>=0) {
            action=null;
            tmpB.set(tmpA);
            TestMotion.view(tmpB,test);
            cur.blend(tmpA,tmpB,TestMotion.weight(test));
            from.set(cur);
            blendStart=clock;
            blendLen=.14f;
            return;
        }
        if (first) {
            cur.set(tmpA);
            from.set(tmpA);
        }
        FpAnim.Pose target = tmpA;
        if (action != null) {
            float t = (float) (clock - actionStart);
            fireEvents(p, t);
            if (action != null && !action.loop && t >= action.length) {
                if (action.name.equals("charge1") || action.name.equals("charge2")) {
                    startAction(action.name.equals("charge1") ? "charged1" : "charged2", 0.05f);
                } else {
                    String done = action.name;
                    a.sample(action, action.length, cur);
                    endAction(done.startsWith("special") ? 0.2f : 0.15f);
                }
            }
            if (action != null) {
                a.sample(action, actionTime(), tmpB);
                target = tmpB;
            }
        }
        float w = (float) ((clock - blendStart) / blendLen);
        if (w < 1f) {
            w = MathHelper.clamp(w, 0f, 1f);
            w = w * w * (3f - 2f * w);
            cur.blend(from, target, w);
        } else {
            cur.set(target);
        }
        State owner=get(p.getId());
        if (owner!=null && action!=null && !action.name.startsWith("charge")) {
            float age=now()-owner.start;
            float recoil=CleaverMotion.exhaust(owner.clip,age);
            float hit=pulse(now()-owner.impact,0,.8f,3.6f);
            float push=hit+.6f*recoil;
            // The hands load the shoulder together. Keep the thrust
            // and the cartridges on the same clock as the server.
            float wind=CleaverMotion.wind(owner.clip,age);
            float side=(owner.clip%3==0?1:owner.clip%3==1?-1:0)*wind;
            float lift=(owner.clip%3==2 || owner.clip==7?.044f:-.018f)*wind;
            float drive=owner.clip==6?pulse(age,0,2,8):0;
            float x=.049f*side, y=.012f*push+lift, z=.029f*push+.036f*wind-.06f*drive;
            if (CleaverMotion.combo(owner.clip)) {
                int cut=owner.clip%3;
                float d=age-CleaverMotion.contactTick(owner.clip);
                float force=owner.clip>=3?1.15f:1;
                float rush=pulse(d,-2.55f,-.22f,2.4f)*force;
                float follow=pulse(d,0,1.8f,5.5f)*force;
                float dir=cut==0?1:cut==1?-1:0;
                x+=.024f*side-.062f*dir*follow;
                y+=cut==2?.046f*wind-.072f*follow:cut==1?.042f*(follow-wind):-.032f*follow;
                z+=.032f*wind-.104f*rush+.027f*follow;
                cur.cam.y+=dir*(1.35f*wind-1.95f*follow);
                cur.cam.z+=dir*(1.25f*follow-.65f*wind);
                cur.cam.x+=cut==2?2.45f*wind-3.1f*follow:dir*(wind-follow);
                cur.fov+=.035f*rush-.009f*wind;
            }
            cur.g.add(x,y,z);
            cur.lp.add(x,y,z);
            cur.cam.z-=.95f*side;
            cur.fov-=.014f*wind;
            cur.cam.x-=1.15f*push;
            cur.cam.z+=(owner.clip%3==1?-1:1)*.68f*push;
            cur.fov-=.012f*hit;
        }
    }

    private static void fireEvents(ClientPlayerEntity p, float t) {
        while (action != null && nextEvent < action.events.length && t >= action.eventTimes[nextEvent]) {
            String ev = action.events[nextEvent++];
            float rnd = p.getRandom().nextFloat();
            switch (ev) {
                case "swing" -> play(ModSounds.CLEAVER_SWING, 0.9f, 0.95f + rnd * 0.1f);
                case "swing_heavy" -> play(ModSounds.CLEAVER_SWING_HEAVY, 0.9f, 0.95f + rnd * 0.1f);
                case "draw", "flick" -> play(ModSounds.CLEAVER_FLICK,.72f,1);
                case "spin" -> play(ModSounds.CLEAVER_SPIN,.72f,1);
                case "shot" -> play(ModSounds.CLEAVER_SHOT, 1.0f, 0.97f + rnd * 0.08f);
                case "dash" -> play(ModSounds.CLEAVER_DASH, 1.0f, 1.0f);
                case "charge", "ignite" -> play(ModSounds.CLEAVER_IGNITE, 0.8f, ev.equals("charge") ? 1.1f : 0.9f);
                case "rev" -> play(ModSounds.CLEAVER_DRUM_CLOSE, 0.6f, 1.4f);
                case "ready" -> play(ModSounds.CLEAVER_READY, 0.9f, 0.8f);
                case "drum_open" -> play(ModSounds.CLEAVER_DRUM_OPEN, 0.8f, 1.0f);
                case "shells" -> play(ModSounds.CLEAVER_SHELL, 0.8f, 1.0f);
                case "drum_load" -> play(ModSounds.CLEAVER_DRUM_LOAD, 0.8f, 1.0f);
                case "drum_close" -> play(ModSounds.CLEAVER_DRUM_CLOSE, 0.8f, 1.0f);
                default -> {
                }
            }
        }
    }

    /** Тесак от 1‑го лица сейчас рисуется (свой, в руке, вид из глаз). */
    public static boolean firstPersonActive() {
        MinecraftClient c = MinecraftClient.getInstance();
        return active && c.options.getPerspective().isFirstPerson() && holdingLocal();
    }

    static FpAnim.Pose pose() {
        return cur;
    }

    static FpAnim.Clip actionClip() {
        return action;
    }

    static float actionTime() {
        float phase=(float)(clock-actionStart);
        var p=MinecraftClient.getInstance().player;
        State st=p==null?null:get(p.getId());
        if(st==null || action==null || action.name.startsWith("charge")) return phase;
        return Math.max(0,CleaverMotion.phase(st.clip,phase*20-CleaverMotion.delay(st.clip,now()-st.impact))/20);
    }

    /** Камера (mixin GameRendererMixin, tiltViewWhenHurt): крен, наклон и поворот из клипа. */
    public static void applyCamera(MatrixStack matrices, float tickDelta) {
        update(tickDelta);
        if (!firstPersonActive()) {
            return;
        }
        Vector3f c = cur.cam;
        if (c.z != 0f) {
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(c.z));
        }
        if (c.x != 0f) {
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(c.x));
        }
        if (c.y != 0f) {
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(c.y));
        }
    }

    public static float[] strengthCamera() {
        var client=MinecraftClient.getInstance();
        var p=client.player;
        if (p==null || client.getCameraEntity()!=p || !CleaverCombat.holding(p)) return null;
        float t=SkillClient.testAge(p.getId());
        return t<0 ? null : TestMotion.camera(t);
    }

    public static float fovMultiplier() {
        return firstPersonActive() ? MathHelper.clamp(cur.fov, 0.8f, 1.35f) : 1f;
    }

    // =====================================================================
    // 3‑е лицо: позы
    // =====================================================================
    public static void applyModel(BipedEntityModel<?> model, LivingEntity entity) {
        if (!(model instanceof PlayerEntityModel<?> pm) || !(entity instanceof AbstractClientPlayerEntity pl)) return;
        model.rightArm.yScale=model.leftArm.yScale=1;
        if(!CleaverCombat.holding(pl)) {
            if(bodyDirty && !KatanaCombat.holding(pl)) {
                bodyDirty=false;
                model.body.pivotX=model.body.pivotZ=model.head.pivotX=model.head.pivotZ=0;
                model.hat.copyTransform(model.head);
            }
            return;
        }
        if(SkillRig.usesHands(pl)) return;
        State st=state(pl.getId());
        float now=now(),dt=MathHelper.clamp(now-st.sampled,0,5);
        st.sampled=now;
        float test=SkillClient.testAge(pl.getId());
        if ((test>=0)!=(st.test>=0)) {
            st.trail.clear();
            st.returnPose=test<0 ? TestMotion.body(st.test) : null;
            st.returnStart=now;
            st.clip=-1;
            st.chargeKind=0;
            st.charge1=st.charge2=0;
            st.entry=null;
        }
        st.test=test;
        float age=now-st.start;
        st.charge1=st.chargeKind==1?clamp((now-st.chargeStart)/10):Math.max(0,st.charge1-dt/4);
        st.charge2=st.chargeKind==2?clamp((now-st.chargeStart)/12):Math.max(0,st.charge2-dt/4);
        float[] v=test>=0 ? TestMotion.body(test) : CleaverMotion.sample(st.clip,age-CleaverMotion.delay(st.clip,now-st.impact),st.entry,st.charge1,st.charge2);
        if(test>=0 && st.testEntry!=null)WeaponTransfer.load(v,st.testEntry,test);
        if (st.returnPose!=null) {
            if (now-st.returnStart>=4 || st.clip>=0 || st.chargeKind!=0) st.returnPose=null;
            else KatanaMotion.blend(v,st.returnPose,1-smooth((now-st.returnStart)/4));
        }
        boolean ground=pl.isOnGround() && !pl.hasVehicle() && !pl.isSwimming() && !pl.isFallFlying();
        float support=ground?Math.max(Math.max(st.charge1,st.charge2),CleaverMotion.plantWeight(st.clip,age,st.carry)):0;
        if (test>=0) support=Math.max(TestMotion.weight(test),st.testSupport*(1-smooth(test/15)));
        float delta=MinecraftClient.getInstance().getTickDelta();
        float speed=pl.limbAnimator.getSpeed(delta);
        float sway=MathHelper.sin(pl.limbAnimator.getPos(delta)*.6662f)*speed*(1-support);
        var step=step(v[10],support,speed,ground?v[11]:0,pl.isInSneakingPose());
        float y=(model.leftLeg.pivotY+model.rightLeg.pivotY)*.5f+step.drop();
        float z=(model.leftLeg.pivotZ+model.rightLeg.pivotZ)*.5f;
        v[7]+=model.body.pitch*(1-support)*.55f/DEG;
        float armor=pl.getEquippedStack(EquipmentSlot.CHEST).isEmpty()?0:.75f;
        float load=st.clip==8?CleaverMotion.load(age):0;
        var r=CleaverMotion.solve(v,y,z,armor,sway,load);
        if(test>=0)CleaverMotion.counterbalance(r,test);
        Score score=Score.live(Skill.STRENGTH_TEST);
        st.arms.pose(pm,r.chest(),r.right(),r.left(),r.grip(),r.support(),MathHelper.clamp(v[6]*.0016f,-.23f,.23f),score.at(Score.Lane.ELBOW,test),score.at(Score.Lane.LEFT,test));
        st.loader.set(r.support()).div(16);
        st.weapon.set(r.grip(),r.orientation());
        st.weapon.p.div(16);
        var neck=r.neck();
        model.body.setPivot(neck.x,neck.y,neck.z);
        model.body.pitch=v[7]*DEG;
        model.body.yaw=v[8]*DEG;
        model.body.roll=v[9]*DEG;
        model.head.setPivot(neck.x,neck.y,neck.z);
        model.hat.copyTransform(model.head);
        bodyDirty=true;
        model.leftLeg.pivotY+=step.drop();
        model.rightLeg.pivotY+=step.drop();
        model.leftLeg.pitch=model.leftLeg.pitch*step.gait()-step.angle();
        model.rightLeg.pitch=model.rightLeg.pitch*step.gait()+step.angle();
        if(ground) {
            model.leftLeg.roll=-step.roll();
            model.rightLeg.roll=step.roll();
        }
        float reach=10*MathHelper.sin(step.angle());
        float heel = test<0 ? 0 : TestMotion.heel(test);
        if (test>=0) {
            heel+=score.at(Score.Lane.HEEL,test);
            model.head.pitch+=score.at(Score.Lane.HEAD,test)*DEG;
            model.rightLeg.pivotY-=heel;
            // Keep the gaze on the opponent while the shoulder passes underneath it.
            model.head.yaw*=1-support;
            model.head.pitch+=support*v[7]*DEG*.21f;
            model.hat.copyTransform(model.head);
        }
        if (ground && CleaverMotion.combo(st.clip) && !pl.isInSneakingPose()) {
            float d = age - CleaverMotion.contactTick(st.clip);
            heel = support * pulse(d,-2.6f,-1.1f,.55f) * (st.clip%3==2 ? .95f : .68f);
            model.rightLeg.pivotY -= heel;
        }
        float front=reach;
        if (test>=0) front=front*(1-.34f*support)+score.at(Score.Lane.STEP,test);
        st.arms.stance(pm,pl,support,y,z,-front,reach,heel,10*step.roll());
        pm.jacket.copyTransform(model.body);
        pm.leftPants.copyTransform(model.leftLeg);
        pm.rightPants.copyTransform(model.rightLeg);
        st.posed=true;
    }

    /** След от 3‑го лица идёт сейчас? */
    static float trailTP(State st, float now) {
        if (st.test>=0) return TestMotion.cut(st.test);
        if (st.clip < 0 || st.clip >= CleaverKeys.TRAIL.length) {
            return 0f;
        }
        float a = CleaverMotion.phase(st.clip, now - st.start);
        float[] w = CleaverKeys.TRAIL[st.clip];
        for (int i = 0; i + 1 < w.length; i += 2) {
            if (a >= w[i] && a <= w[i + 1]) {
                return 1f;
            }
        }
        return 0f;
    }

    /** Клип 3‑го лица — «огненный» (взрывные удары и особые атаки)? */
    static boolean fiery(State st) {
        return st.clip >= CleaverCombat.ANIM_B && st.clip < CleaverCombat.ANIM_RELOAD;
    }

    /** Барабан откинут (3‑е лицо, перезарядка): 0..1. */
    static float drumOpenTP(State st, float now) {
        if (st.clip != CleaverCombat.ANIM_RELOAD) {
            return 0f;
        }
        float a = now - st.start;
        return Math.min(smooth((a - 5f) / 2f), 1f - smooth((a - 25f) / 1.5f));
    }
}
