package com.lesha_top1972.basedefense.client.weapon;

import com.lesha_top1972.basedefense.client.skill.SkillClient;
import com.lesha_top1972.basedefense.client.weapon.fp.FpAnim;
import com.lesha_top1972.basedefense.client.skill.SkillRig;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import com.lesha_top1972.basedefense.sound.ModSounds;
import com.lesha_top1972.basedefense.weapon.KatanaCombat;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

/**
 * Катана на клиенте.
 * <p>
 * 1‑е лицо (свой игрок): клипы assets/basedefense/fpanim/katana.json (сняты с видео‑образца, tools/katana_gen.py):
 * в ножнах у таза (правая рука на рукояти), 3 удара (из ножен — сразу с выхвата), после боя или на бегу — в ножны,
 * зарядка, готовность, особая атака. Плавные переходы, события
 * клипа (звуки, «стоп‑кадр» при попадании), наклон/крен камеры и обзор — из клипа (mixin GameRendererMixin).
 * <p>
 * Ввод: ЛКМ клик — серия (вместо ванильного удара), ЛКМ держать 1.5 с — особая атака, ПКМ держать — блок (KatanaItem).
 * Рывки своего игрока — здесь.
 * <p>
 * 3‑е лицо (все игроки): позы KatanaMotion (стойка у бедра в ножнах, удары, зарядка, особая атака).
 */
public final class KatanaClient {

    // =====================================================================
    // 3‑е лицо
    // =====================================================================
    /** Окна следа клинка от 3‑го лица (тики от начала клипа): {от, до, …}. */
    static final float[][] TRAIL_TP = {{2, 6}, {1.6f, 5}, {1.6f, 5, 9, 13}, {.85f, 4, 12.8f, 15}};

    static final class State {
        int clip = -1;
        float start = -1000f;
        float[] entry,cutEntry,cutExit;
        float cutSupport,exitTime;
        float returnAt=0, impactAt=-1000, recoilAt=-1000, strength;
        int lastContact=-1;
        float weight, opening, incomingSupport;
        boolean wasGuarding;
        int sprint;
        PlayerEntityModel<?> model;
        float charge;
        float block;
        /** Заряжает особую атаку (зажата ЛКМ) — с какого тика (−1 — нет). */
        float chargeStart = -1f;
        final BloodSwordPose.Frame katana = new BloodSwordPose.Frame();
        final BloodSwordPose.Frame saya = new BloodSwordPose.Frame();
        final SkillRig.WeaponArms arms = new SkillRig.WeaponArms();
        float sampleTime=-1;
        boolean posed;
        /** След от 3‑го лица: {время, основание xyz, острие xyz} в пространстве модели (блоки). */
        final ArrayDeque<float[]> trail = new ArrayDeque<>();
    }

    private static final Map<Integer, State> STATES = new HashMap<>();
    private static long ticks;
    /** Особая атака снова готова с этого тика (своя перезарядка — блок ПКМ при ней работает). */
    private static long specialReadyAt;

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
    private static double hitstopUntil;
    private static boolean active;
    /** Катана обнажена (иначе — в ножнах на поясе, рука на рукояти). */
    private static boolean drawn;
    /** Когда последний раз бил (часы 1‑го лица) — через SHEATHE_AFTER без ударов убирает в ножны. */
    private static double lastCombat;
    private static double sprintTime;
    private static boolean equipPending;
    private static final double SHEATHE_AFTER = 1.2;
    private static final double SHEATHE_SPRINT = 0.25;

    // ввод и бой (свой игрок)
    private static int comboIdx = -1;
    private static long comboStart = -1000;
    private static long restUntil;
    private static boolean buffered;
    private static boolean wasBlocking;
    /** Тик нажатия ЛКМ (−1 — не нажата): короткий клик — удар, держат — зарядка. */
    private static long pressTick = -1;
    private static boolean chargingLocal;
    private static long chargeStartTick;
    private static int dashTicks;
    private static Vec3d dashDir = Vec3d.ZERO;
    private static int dash2At = -1;
    private static boolean held;
    private static boolean specialRunning;
    /** Древняя сила (шлёт сервер). */
    static int power;

    private KatanaClient() {
    }

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(KatanaCombat.S2C, (client, handler, buf, sender) -> {
            int id = buf.readVarInt();
            int idx = buf.readByte();
            client.execute(() -> {
                if (client.player != null && id != client.player.getId()) {
                    State st = state(id);
                    if (idx == KatanaCombat.ANIM_CHARGE) {
                        st.chargeStart = ticks;
                    } else if (idx == KatanaCombat.ANIM_CHARGE_END) {
                        cancelChargePose(st);
                    } else {
                        st.chargeStart = -1f;
                        begin(st, idx, ticks);
                    }
                }
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(KatanaCombat.S2C_BLOCKED, (client, handler, buf, sender) ->
                client.execute(KatanaClient::onBlocked));
        ClientPlayNetworking.registerGlobalReceiver(com.lesha_top1972.basedefense.weapon.KatanaPower.SYNC,
                (client, handler, buf, sender) -> {
                    int v = buf.readVarInt();
                    client.execute(() -> power = v);
                });
        net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(KatanaHud::render);
        ClientTickEvents.END_CLIENT_TICK.register(KatanaClient::tick);
        KatanaWorldFx.init();
        SeveranceFx.init();
    }

    static FpAnim anim() {
        if (anim == null) {
            anim = FpAnim.load("katana");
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
        return p != null && KatanaCombat.holding(p);
    }

    public static void beginCut(AbstractClientPlayerEntity p,int elapsed){
        State s=state(p.getId());
        float t=now();
        s.cutEntry=elapsed==0 && s.clip>=0 && s.clip<3 ? pose(s,t) : null;
        s.cutSupport=s.cutEntry==null?0:KatanaMotion.support(s.clip,t-s.start,s.incomingSupport);
        s.cutExit=null;
        cancelChargePose(s);
    }

    public static void finishCut(AbstractClientPlayerEntity p,float t,boolean rift,boolean local){
        State s=state(p.getId());
        s.cutExit=rift?RiftMotion.pose(RiftMotion.frame(t),CutDirection.LIVE):SeveranceMotion.pose(t);
        s.exitTime=now();
        if(local && holdingLocal()){
            comboIdx=-1;
            drawn=!rift;
            startSwing(MinecraftClient.getInstance().player,false);
        }
    }

    private static void begin(State s, int idx, float t) {
        s.incomingSupport=idx==3 ? 1 : Math.max(s.charge,KatanaMotion.support(s.clip,t-s.start,s.incomingSupport));
        boolean linked=s.cutExit!=null && idx==0 && Math.abs(t-s.exitTime)<=2;
        s.entry = linked?s.cutExit:pose(s,t);
        if(linked)s.incomingSupport=1;
        s.cutExit=null;
        s.recoilAt = -1000;
        s.returnAt = KatanaMotion.returnAt(idx);
        s.impactAt = -1000;
        s.lastContact = -1;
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

    // =====================================================================
    // Ввод: вызывается вместо ванильного удара (MinecraftClient.doAttack)
    // =====================================================================
    /** @return true — клик съеден катаной. Удар — когда отпустят (держат дольше — зарядка особой атаки). */
    public static boolean onAttack() {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity p = client.player;
        if (p == null || !KatanaCombat.holding(p) || p.isSpectator()) {
            return false;
        }
        if (SkillClient.sliceAge(p.getId())>=0) return true;
        if (!p.isUsingItem() && !specialRunning && !chargingLocal) {
            pressTick = ticks;
        }
        return true;
    }

    /** Короткий клик ЛКМ: удар серии (с учётом темпа и отдыха). */
    private static void click(ClientPlayerEntity p) {
        if (p.isUsingItem() || specialRunning || ticks < restUntil) {
            return;
        }
        long age = ticks - comboStart;
        if (comboIdx >= 0 && comboIdx < 2 && age < KatanaCombat.NEXT_MIN) {
            if (age >= 2) {
                buffered = true;                         // нажал чуть раньше — удар начнётся сам
            }
            return;
        }
        startSwing(p);
    }

    private static boolean canCharge(ClientPlayerEntity p) {
        return !p.isUsingItem() && !specialRunning && ticks >= specialReadyAt;
    }

    private static void startCharge(ClientPlayerEntity p) {
        chargingLocal = true;
        chargeStartTick = ticks;
        state(p.getId()).chargeStart = ticks;
        buffered = false;
        startAction(drawn ? "charge_drawn" : "charge", drawn ? 0.12f : 0.25f);
        drawn = false;
        sendCharge(1);
    }

    private static void releaseCharge(ClientPlayerEntity p) {
        boolean ready = ticks - chargeStartTick >= KatanaCombat.CHARGE_TICKS - 2;
        chargingLocal = false;
        state(p.getId()).chargeStart = -1f;
        sendCharge(ready ? 2 : 0);
        if (ready) {
            startSpecial(p);
        } else if (charging(action)) {
            cancelChargePose(state(p.getId()));
            endAction(0.15f);                            // отпустил раньше — остаётся в ножнах
        }
    }

    private static void cancelChargePose(State st) {
        st.chargeStart=-1;
        st.start=-1000;
        st.incomingSupport=0;
        st.clip=-1;
        st.returnAt=0;
        st.entry=null;
        st.trail.clear();
    }

    private static void sendCharge(int what) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeByte(what);
        ClientPlayNetworking.send(KatanaCombat.C2S_CHARGE, buf);
    }

    /** Сервер: удар отбит блоком — отдача в руки. */
    // One reaction per contact, even when a cut strikes a whole group.
    static void contact(int actor,int type,int data) {
        State s=get(actor);
        if(s==null) return;
        float time=now();
        if(type==KatanaCombat.FX_BLOCK) {
            s.recoilAt=time;
            return;
        }
        int cut=data&7;
        if(type!=KatanaCombat.FX_HIT || cut/2!=s.clip || s.clip<0 || s.clip>2) return;
        int hit=cut&1;
        if(hit>=KatanaCombat.HITS[s.clip].length) return;
        float late=time-s.start-KatanaCombat.HITS[s.clip][hit];
        if(late< -2 || late>5) return;
        float strength=(data&KatanaCombat.FINISH)!=0?1.45f:(data&KatanaCombat.ARMORED)!=0?1.18f:1;
        if(s.lastContact==cut && s.strength>=strength) return;
        if(s.lastContact!=cut) s.impactAt=time;
        s.lastContact=cut;
        s.strength=strength;
        var player=MinecraftClient.getInstance().player;
        if(player!=null && player.getId()==actor && action!=null && action.name.startsWith("slash"))
            hitstopUntil=Math.max(hitstopUntil,s.impactAt/20.0+.047*strength);
    }

    private static void onBlocked() {
        if (holdingLocal()) {
            startAction("block_hit", 0.02f);
            hitstopUntil = lastReal + 0.05;
        }
    }

    private static void startSwing(ClientPlayerEntity p) { startSwing(p,true); }

    private static void startSwing(ClientPlayerEntity p,boolean request) {
        long age = ticks - comboStart;
        int idx = comboIdx >= 0 && comboIdx < 2 && age <= KatanaCombat.COMBO_WINDOW ? comboIdx + 1 : 0;
        comboIdx = idx;
        comboStart = ticks;
        buffered = false;
        if (idx == 2) {
            restUntil = ticks + KatanaCombat.FINISH_REST;
            dash2At = (int) (ticks + KatanaCombat.DASH2_TICK);
        }
        dash(p, KatanaCombat.DASH[idx]);
        State local=state(p.getId());
        begin(local,idx,ticks);
        // Local sheathing follows the actual first person clock, including impact pauses.
        local.returnAt=Float.POSITIVE_INFINITY;
        if (!drawn) {                                    // из ножен — выхват прямо в удар
            drawn = true;
            play(ModSounds.KATANA_DRAW, 0.6f, 1.15f);
            startAction("slash" + (idx + 1), 0.1f);
        } else {
            startAction("slash" + (idx + 1), 0.05f);
        }
        if(!request)return;
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeByte(idx);
        ClientPlayNetworking.send(KatanaCombat.C2S, buf);
    }

    private static void dash(ClientPlayerEntity p, float speed) {
        Vec3d look = p.getRotationVector();
        Vec3d flat = new Vec3d(look.x, 0, look.z);
        if (flat.lengthSquared() > 1e-4) {
            flat = flat.normalize().multiply(speed * (p.isOnGround() ? 1.0 : 0.35));
            p.addVelocity(flat.x, 0, flat.z);
        }
    }

    /** Сколько осталось до готовности особой атаки (1 — только что, 0 — готова) — для значка на панели. */
    public static float specialCooldown(float tickDelta) {
        float left = specialReadyAt - ticks - tickDelta;
        return left <= 0 ? 0f : Math.min(1f, left / KatanaCombat.SPECIAL_COOLDOWN);
    }

    private static void startSpecial(ClientPlayerEntity p) {
        Vec3d look = p.getRotationVector();
        Vec3d flat = new Vec3d(look.x, 0, look.z);
        dashDir = flat.lengthSquared() > 1e-4 ? flat.normalize() : Vec3d.ZERO;
        dashTicks = KatanaCombat.variant(p).dashTicks;
        specialRunning = true;
        specialReadyAt = ticks + KatanaCombat.SPECIAL_COOLDOWN;
        drawn = true;                                    // после выхвата катана обнажена (в ножны — как после ударов)
        begin(state(p.getId()), KatanaCombat.ANIM_SPECIAL, ticks);
        startAction("special", 0.03f);
    }

    private static void tick(MinecraftClient client) {
        ticks++;
        if (client.player == null || client.world == null) {
            STATES.clear();
            buffered = false;
            action = null;
            return;
        }
        ClientPlayerEntity p = client.player;
        boolean holding = KatanaCombat.holding(p);
        if (holding && !held) {
            drawn = false;                               // достал катану — она в ножнах на поясе
            action = null;
            equipPending = true;
        }
        held = holding;
        if (SkillClient.sliceAge(p.getId())>=0) {
            buffered=drawn=chargingLocal=equipPending=false;
            action=null;
            pressTick=dash2At=-1;
            state(p.getId()).clip=-1;
            return;
        }
        // --- серия: заранее нажатый удар ---
        if (buffered) {
            if (!holding) {
                buffered = false;
            } else if (ticks - comboStart >= KatanaCombat.NEXT_MIN) {
                startSwing(p);
            }
        }
        if (dash2At >= 0 && ticks >= dash2At) {
            dash2At = -1;
            if (holding) {
                dash(p, KatanaCombat.DASH2);
            }
        }
        // --- ЛКМ: короткий клик — удар, держат — зарядка особой атаки ---
        boolean down = client.options.attackKey.isPressed() && client.currentScreen == null;
        if (!holding) {
            pressTick = -1;
            if (chargingLocal) {
                chargingLocal = false;
                sendCharge(0);
            }
        } else if (chargingLocal) {
            if (!down || ticks - chargeStartTick >= KatanaCombat.AUTO_RELEASE) {
                releaseCharge(p);                        // отпустил (или готово и держат долго — бьёт сам)
                pressTick = -1;
            }
        } else if (pressTick >= 0) {
            if (!down) {
                pressTick = -1;
                click(p);
            } else if (ticks - pressTick >= KatanaCombat.HOLD_START && canCharge(p)) {
                pressTick = -1;
                startCharge(p);
            }
        }
        // --- ПКМ держат — блок ---
        boolean blocking = holding && p.isUsingItem() && p.getActiveItem().getItem() instanceof com.lesha_top1972.basedefense.weapon.KatanaItem;
        if (blocking && !wasBlocking) {
            if (chargingLocal) {
                chargingLocal = false;
                sendCharge(0);
            }
            state(p.getId()).chargeStart=-1;
            drawn = true;
            startAction("block", 0.08f);
        } else if (!blocking && wasBlocking && action != null && action.name.startsWith("block")) {
            endAction(0.12f);
            lastCombat = clock;
        }
        wasBlocking = blocking;
        if (dashTicks > 0) {
            dashTicks--;
            double sp = KatanaCombat.DASH_SPEED;
            p.setVelocity(dashDir.x * sp, Math.min(0.0, p.getVelocity().y * 0.2), dashDir.z * sp);
            p.fallDistance = 0f;
            if (dashTicks == 0) {
                p.setVelocity(dashDir.x * 0.25, p.getVelocity().y, dashDir.z * 0.25);
            }
        }
        // события клипа и время 1‑го лица — и без отрисовки (звуки идут и от 3‑го лица)
        update(0f);
        // частицы зарядки у всех игроков с катаной
        for (PlayerEntity pl : client.world.getPlayers()) {
            if (!KatanaCombat.holding(pl)) continue;
            State st = state(pl.getId());
            boolean guard=pl.isUsingItem() && KatanaRender.isKatana(pl.getActiveItem());
            if (!guard && st.wasGuarding && ticks>st.start) {
                st.clip=-1;
                st.incomingSupport=0;
                st.entry=null;
                st.start=ticks;
                st.returnAt=pl==p?Float.POSITIVE_INFINITY:24;
            }
            st.wasGuarding=guard;
            st.sprint=pl.isSprinting()?st.sprint+1:0;
            float age=ticks-st.start;
            if(pl!=p && !guard && st.chargeStart<0) {
                float end=st.clip==3?25:st.clip==2?26:st.clip<0?0:12.4f;
                if(st.sprint>5 && age>=end && age<st.returnAt) st.returnAt=age;
                if(st.clip==2 && age==8) remote(pl,ModSounds.KATANA_SWING_HEAVY,.85f);
                if(st.clip==3 && age==14) remote(pl,ModSounds.KATANA_FLICK,.74f);
                if((int)Math.ceil(st.returnAt+9.2f)==age) remote(pl,ModSounds.KATANA_SHEATHE,.6f);
            }
            if (st.chargeStart >= 0) {
                KatanaWorldFx.chargeParticles(client.world, pl, (int) (ticks - st.chargeStart), KatanaCombat.variant(pl).ancient);
            }
        }
        STATES.entrySet().removeIf(e -> {
            Entity ent = client.world.getEntityById(e.getKey());
            return !(ent instanceof PlayerEntity pl) || !KatanaCombat.holding(pl);
        });
    }

    // =====================================================================
    // 1‑е лицо: клипы
    // =====================================================================
    private static void remote(PlayerEntity p,SoundEvent sound,float volume) {
        p.getWorld().playSound(p.getX(),p.getY(),p.getZ(),sound,SoundCategory.PLAYERS,volume,1,false);
    }

    private static void startAction(String name, float blend) {
        startAction(name, blend, 0f);
    }

    /** offset — начать клип не с начала (удар из ножен — сразу с того места, где катана ушла за край экрана). */
    private static void startAction(String name, float blend, float offset) {
        FpAnim.Clip c = anim().clip(name);
        if (c == null) {
            return;
        }
        from.set(cur);
        blendStart = clock;
        blendLen = Math.max(0.001f, blend);
        action = c;
        actionStart = clock - offset;
        nextEvent = 0;
        while (nextEvent < c.events.length && c.eventTimes[nextEvent] < offset && !c.events[nextEvent].startsWith("swing")) {
            nextEvent++;
        }
        if (!name.equals("sheathe")) {
            lastCombat = clock;
        }
    }

    private static boolean charging(FpAnim.Clip c) {
        return c != null && (c.name.equals("charge") || c.name.equals("charge_drawn") || c.name.equals("charged"));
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
        if (p == null || !KatanaCombat.holding(p)) {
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
        double paused=Math.max(0,Math.min(dt,hitstopUntil-(real-dt)));
        clock += dt - .92*paused;
        active = true;
        FpAnim a = anim();
        // покой: обнажена — стойка, иначе — в ножнах на поясе
        a.sample(a.clip(drawn ? "idle" : "sheathed"), (float) clock, tmpA);
        if (equipPending) {                              // достал — рука с катаной поднимается снизу
            equipPending = false;
            from.set(tmpA);
            from.g.add(0f, -0.45f, 0.1f);
            from.lp.add(0f, -0.45f, 0.1f);
            from.sp.add(0f, -0.45f, 0.1f);
            blendStart = clock;
            blendLen = 0.3f;
        }
        sprintTime = p.isSprinting() ? sprintTime + dt : 0.0;
        if (drawn && action == null && (clock - lastCombat > SHEATHE_AFTER || sprintTime > SHEATHE_SPRINT)) {
            startAction("sheathe", 0.12f);
            State local=state(p.getId());
            local.returnAt=now()-local.start;
        }
        FpAnim.Pose target = tmpA;
        if (action != null) {
            float t = (float) (clock - actionStart);
            fireEvents(p, t);
            if (!action.loop && t >= action.length) {
                if (action.name.equals("charge") || action.name.equals("charge_drawn")) {
                    startAction("charged", 0.05f);
                } else if (action.name.equals("block_hit") && wasBlocking) {
                    startAction("block", 0.05f);
                } else {
                    String done = action.name;
                    a.sample(action, action.length, cur);
                    endAction(done.equals("special") ? 0.2f : 0.15f);
                    if (done.equals("special")) {
                        startAction("sheathe",.12f);
                        State local=state(p.getId());
                        local.returnAt=now()-local.start;
                    } else if (done.equals("sheathe")) {
                        drawn = false;
                    } else {
                        lastCombat = clock;
                    }
                }
            }
            if (action != null) {
                float phase=(float)(clock-actionStart);
                if(action.name.equals("sheathe")) {
                    // Leave time to align the tip, then seat the guard on the click.
                    phase=phase<.67f?phase*.5f/.67f:.5f+(phase-.67f)*.3f/.13f;
                }
                a.sample(action, phase, tmpB);
                target = tmpB;
            }
        }
        float w = (float) ((clock - blendStart) / blendLen);
        if (w < 1f) {
            w = MathHelper.clamp(w, 0f, 1f);
            w = w * w * (3f - 2f * w);
            cur.blend(from, target, w, a.sayaHide);
        } else {
            cur.set(target);
        }
        if(action!=null && action.name.startsWith("slash")) {
            State local=get(p.getId());
            if(local!=null) {
                float kick=local.strength*KatanaMotion.pulse(now()-local.impactAt,0,.7f,3.7f);
                cur.cam.x-=.74f*kick;
                cur.cam.z+=(local.lastContact==2 || local.lastContact==5 ? -.65f:.65f)*kick;
                cur.fov-=.009f*kick;
            }
        }
    }

    private static void fireEvents(ClientPlayerEntity p, float t) {
        while (action != null && nextEvent < action.events.length && t >= action.eventTimes[nextEvent]) {
            String ev = action.events[nextEvent++];
            switch (ev) {
                case "swing" -> play(KatanaCombat.swingSound(comboIdx), 0.9f, 0.95f + p.getRandom().nextFloat() * 0.1f);
                case "swing_heavy" -> play(ModSounds.KATANA_SWING_HEAVY, 0.9f, 1.0f);
                case "draw" -> play(ModSounds.KATANA_DRAW, 0.7f, 1.0f);
                case "charge" -> play(ModSounds.KATANA_CHARGE, 0.8f, 1.0f);
                case "sheathe" -> play(ModSounds.KATANA_SHEATHE, 0.8f, 1.0f);
                case "ready" -> {
                    play(ModSounds.KATANA_READY, 0.9f, 1.0f);
                    KatanaWorldFx.readyBurst(p.getWorld(), p);
                }
                case "special" -> play(ModSounds.KATANA_SPECIAL, 1.0f, 1.0f);
                case "flick" -> play(ModSounds.KATANA_FLICK, 0.8f, 1.0f);
                case "hit" -> { /* Contact is confirmed by the server FX packet. */ }
                default -> {
                }
            }
        }
    }

    /** Катана от 1‑го лица сейчас рисуется (своя, в руке, вид из глаз). */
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
        return (float) (clock - actionStart);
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

    /** Множитель обзора (рывок — шире, замах — чуть уже). */
    public static float fovMultiplier() {
        return firstPersonActive() ? MathHelper.clamp(cur.fov, 0.8f, 1.35f) : 1f;
    }

    // =====================================================================
    // 3‑е лицо: позы
    // =====================================================================
    private static float[] pose(State st,float now) {
        float age=now-st.start;
        float impact=st.strength*KatanaMotion.pulse(now-st.impactAt,0,.8f,3.4f);
        float recoil=KatanaMotion.pulse(now-st.recoilAt,0,.85f,4.4f);
        float t=age-.72f*impact;
        return KatanaMotion.perform(st.clip,t,st.returnAt,st.entry,st.charge,st.block,impact,recoil,st.weight);
    }

    static BloodSwordPose.Frame frame(Vector3f g, Vector3f b, Vector3f n, BloodSwordPose.Frame out) {
        b.normalize();
        Vector3f z = new Vector3f(n).sub(new Vector3f(b).mul(n.dot(b))).normalize();
        Vector3f x = new Vector3f(b).cross(z);
        out.p.set(g);
        out.q.setFromNormalized(new Matrix3f(x, b, z));
        return out;
    }

    /** Из миксина BipedEntityModel.setAngles: игрок с катаной в руке — стойка, удар, зарядка. */
    public static void applyModel(BipedEntityModel<?> model, LivingEntity entity) {
        if (!(model instanceof PlayerEntityModel<?> pm) || !(entity instanceof AbstractClientPlayerEntity pl)
                || !KatanaCombat.holding(pl)) return;
        if (SkillRig.usesHands(pl)) return;
        State st=state(entity.getId());
        float now=now();
        boolean blocking=pl.isUsingItem() && KatanaRender.isKatana(pl.getActiveItem());
        float dt=MathHelper.clamp(now-st.sampleTime,0,6);
        st.sampleTime=now;
        st.block+=MathHelper.clamp((blocking?1:0)-st.block,-dt/3,dt/3);
        st.charge=st.chargeStart>=0?KatanaMotion.clamp((now-st.chargeStart)/6):
                st.clip==3 && now-st.start<5?0:Math.max(0,st.charge-dt/3);
        st.model=pm;
        st.weight=switch(KatanaCombat.variant(pl)) {case REFINED -> -.65f; case ANCIENT -> 1; default -> 0;};
        float cut=SkillClient.sliceAge(pl.getId());
        boolean rift=SkillClient.rift(pl.getId());
        if(rift)cut=RiftMotion.frame(cut);
        float[] v=rift?RiftMotion.pose(cut,CutDirection.LIVE):cut>=0?SeveranceMotion.pose(cut):pose(st,now);
        if(cut>=0 && st.cutEntry!=null) WeaponTransfer.draw(v,st.cutEntry,cut);
        float age=now-st.start;
        boolean grounded=pl.isOnGround() && !pl.hasVehicle() && !pl.isSwimming() && !pl.isFallFlying();
        float delta=MinecraftClient.getInstance().getTickDelta();
        float speed=pl.limbAnimator.getSpeed(delta);
        float plant=grounded?Math.max(st.charge,KatanaMotion.support(st.clip,age,st.incomingSupport))*(1-st.block):0;
        if(cut>=0) plant=(st.cutSupport+(1-st.cutSupport)*KatanaMotion.smooth(cut/4))*KatanaMotion.smooth(((rift?66:85)-cut)/3);
        var step=KatanaMotion.step(cut>=0?v[10]*1.22f:v[10],plant,speed,grounded?v[12]:0,pl.isInSneakingPose());
        float stride=step.angle(),drop=step.drop();
        float ready=st.chargeStart<0?0:KatanaMotion.smooth((now-st.chargeStart-5)/19);
        st.opening=Math.max(ready*.94f,st.clip==3?1-KatanaMotion.smooth(age/.65f):0)+(st.clip==0?KatanaMotion.pulse(age,.7f,1.35f,1.7f):0);
        if(cut>=0) st.opening=rift?RiftMotion.opening(cut):SeveranceMotion.opening(cut);
        float hipY=(model.rightLeg.pivotY+model.leftLeg.pivotY)*.5f+drop;
        float hipZ=(model.rightLeg.pivotZ+model.leftLeg.pivotZ)*.5f;
        // Vanilla already lowers the hip pivot while crouching. Do not stack a
        // second torso rotation on top of the authored cut.
        float lean=model.body.pitch*(1-v[12])*.55f+v[7]*KatanaMotion.DEG;
        float twist=v[8]*KatanaMotion.DEG, bank=v[9]*KatanaMotion.DEG;
        float armor=pl.getEquippedStack(EquipmentSlot.CHEST).isEmpty()
                && pl.getEquippedStack(EquipmentSlot.LEGS).isEmpty()?0:.62f;
        float sway=MathHelper.sin(pl.limbAnimator.getPos(delta)*.6662f)*speed;
        float side=(float)(pl.getVelocity().x*Math.cos(Math.toRadians(pl.bodyYaw))
                +pl.getVelocity().z*Math.sin(Math.toRadians(pl.bodyYaw)));
        float drift=MathHelper.clamp(side,-.25f,.25f)*plant;
        bank+=drift*.12f;
        sway*=1-plant;
        var rig=KatanaMotion.solve(v,hipY,hipZ,lean,twist,bank,stride,armor,sway,st.opening);
        if(rift)rig=RiftMotion.raise(rig,cut);
        Vector3f neck=rig.neck();
        st.arms.pose(pm,rig.torso(),rig.right(),rig.left(),rig.handR(),rig.handL(),v[12]*v[6]*.003f);
        st.katana.set(rig.sword(),rig.rotation());
        st.saya.set(rig.saya(),rig.sheath());
        model.body.setPivot(neck.x,neck.y,neck.z);
        model.body.pitch=lean;
        model.body.yaw=twist;
        model.body.roll=bank;
        model.head.setPivot(neck.x,neck.y,neck.z);
        if(cut>=0) {
            model.head.pitch=model.head.pitch*(1-plant)+plant*(lean*.32f-.045f);
            float glance=rift?RiftMotion.glance(cut):KatanaMotion.pulse(cut,22,42,48)-KatanaMotion.pulse(cut,53,69,80);
            model.head.yaw=(twist*.32f+glance*.83f)*plant;
        }
        model.hat.copyTransform(model.head);
        model.leftLeg.pivotY+=drop;
        model.rightLeg.pivotY+=drop;
        float reach=st.clip==2?KatanaMotion.pulse(age,7,9,12)*.48f:0;
        model.leftLeg.pitch=model.leftLeg.pitch*step.gait()-stride;
        model.rightLeg.pitch=model.rightLeg.pitch*step.gait()+stride;
        if(grounded) {
            model.leftLeg.roll=-step.roll();
            model.rightLeg.roll=step.roll();
            model.leftLeg.yaw=-.035f*plant;
            model.rightLeg.yaw=.075f*plant;
        }
        float base=10*MathHelper.sin(stride);
        st.arms.stance(pm,pl,plant,hipY,hipZ,cut>=0?-base*.68f:-base,base-.36f*reach,reach,10*step.roll());
        pm.jacket.copyTransform(model.body);
        pm.leftPants.copyTransform(model.leftLeg);
        pm.rightPants.copyTransform(model.rightLeg);
        st.katana.p.div(16);
        st.saya.p.div(16);
        st.posed=true;
    }

    /** След от 3‑го лица идёт сейчас? */
    static float trailTP(State st, float now) {
        if (st.clip < 0 || st.clip >= TRAIL_TP.length) {
            return 0f;
        }
        float a = now - st.start;
        float[] w = TRAIL_TP[st.clip];
        for (int i = 0; i + 1 < w.length; i += 2) {
            if (a >= w[i] && a <= w[i + 1]) {
                return 1f;
            }
        }
        return 0f;
    }
}
