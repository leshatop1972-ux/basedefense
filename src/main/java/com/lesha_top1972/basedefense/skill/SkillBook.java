package com.lesha_top1972.basedefense.skill;

import java.util.UUID;
import java.util.Map;
import java.util.HashMap;
import net.fabricmc.fabric.api.networking.v1.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.world.World;

public final class SkillBook extends Item {
    public static final Identifier OPEN = new Identifier("basedefense", "book_open");
    public static final Identifier PICK = new Identifier("basedefense", "book_pick");
    public static final Identifier EQUIP = new Identifier("basedefense", "skill_equip");
    public static final Identifier RESULT = new Identifier("basedefense", "book_result");
    private static final String TAG = "BaseDefenseOffer";
    private static final Skill[] POOL = {Skill.BLOCK, Skill.BLOCK_TREMOR, Skill.STRENGTH_TEST, Skill.SEVERANCE, Skill.SPACE_RIFT, Skill.METAL_RING, Skill.STORM_WING, Skill.FAULT_BEAT, Skill.FOURTH_ECHO, Skill.UNDERTOW, Skill.BLOOD_SQUALL, Skill.BLOOD_FEAST};
    private final int[] weights;
    private record Offer(UUID token, Hand hand, ItemStack stack, Skill first, Skill second) {}
    private static final Map<UUID, Offer> pending = new HashMap<>();

    public SkillBook(int block, int counter, int test) {
        super(new Settings().maxCount(1));
        weights = new int[POOL.length];
        java.util.Arrays.fill(weights,test);
        weights[0]=block;
        weights[1]=counter;
    }

    private Skill draw(World world, Skill exclude) {
        int total = 0;
        for (int i = 0; i < POOL.length; i++) if (POOL[i] != exclude) total += weights[i];
        int roll = world.random.nextInt(total);
        for (int i = 0; i < POOL.length; i++)
            if (POOL[i] != exclude && (roll -= weights[i]) < 0) return POOL[i];
        throw new IllegalStateException("Invalid book weights");
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getStackInHand(hand);
        if (player instanceof ServerPlayerEntity p && !p.isSpectator() && !Skills.busy(p)) {
            var data = stack.getOrCreateSubNbt(TAG);
            Skill a = Skill.byId(data.getString("first"));
            Skill b = Skill.byId(data.getString("second"));
            if (a == null || b == null || a == b) {
                a = draw(world, null);
                b = draw(world, a);
                data.putString("first", a.id);
                data.putString("second", b.id);
                p.getInventory().markDirty();
            }
            UUID token = UUID.randomUUID();
            pending.put(p.getUuid(), new Offer(token, hand, stack, a, b));
            var buf = PacketByteBufs.create();
            buf.writeUuid(token);
            buf.writeEnumConstant(hand);
            buf.writeString(getTranslationKey());
            buf.writeVarInt(a.ordinal());
            buf.writeVarInt(b.ordinal());
            ServerPlayNetworking.send(p, OPEN, buf);
        }
        return TypedActionResult.success(stack, world.isClient);
    }

    static void init() {
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> pending.remove(h.player.getUuid()));
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> pending.clear());
        ServerPlayNetworking.registerGlobalReceiver(PICK, (server, p, handler, buf, sender) -> {
            UUID token = buf.readUuid();
            boolean second = buf.readBoolean();
            server.execute(() -> choose(p, token, second));
        });
        ServerPlayNetworking.registerGlobalReceiver(EQUIP, (server, p, handler, buf, sender) -> {
            int index = buf.readVarInt();
            String id = buf.readString(64);
            server.execute(() -> equip(p, index, id, false));
        });
    }

    private static void choose(ServerPlayerEntity p, UUID token, boolean second) {
        Offer offer = pending.get(p.getUuid());
        if (offer == null || !offer.token.equals(token)) return;
        pending.remove(p.getUuid());
        var reply = PacketByteBufs.create();
        reply.writeUuid(token);
        boolean ok = p.isAlive() && !p.isRemoved() && !p.isSpectator() && !Skills.busy(p)
                && p.getStackInHand(offer.hand) == offer.stack && !offer.stack.isEmpty();
        reply.writeBoolean(ok);
        if (ok) {
            Skill skill = second ? offer.second : offer.first;
            SpiritState.get(p.getServer()).learn(p.getUuid(), skill);
            offer.stack.decrement(1);
            p.getInventory().markDirty();
            p.currentScreenHandler.sendContentUpdates();
            Spirit.sync(p);
            p.getWorld().playSound(null, p.getBlockPos(), SoundEvents.ENTITY_PLAYER_LEVELUP,
                    net.minecraft.sound.SoundCategory.PLAYERS, .35f, 1.2f);
        }
        ServerPlayNetworking.send(p, RESULT, reply);
    }

    public static void combat(LivingEntity victim, DamageSource damage) {
        if (victim instanceof ServerPlayerEntity p) lock(p);
        if (damage.getAttacker() instanceof ServerPlayerEntity p && p != victim) lock(p);
    }

    private static void lock(ServerPlayerEntity p) {
        var server = p.getServer();
        var timers = SpiritState.get(server).combatUntil;
        int until = server.getTicks() + 200;
        if (timers.getOrDefault(p.getUuid(), 0) == until) return;
        timers.put(p.getUuid(), until);
        Spirit.sync(p);
    }

    static int remaining(ServerPlayerEntity p) {
        var server = p.getServer();
        return Math.max(0, SpiritState.get(server).combatUntil.getOrDefault(p.getUuid(), 0) - server.getTicks());
    }

    static boolean equip(ServerPlayerEntity p, int slot, String id, boolean admin) {
        if (slot < 0 || slot >= SpiritState.SLOTS || !p.isAlive() || p.isRemoved() || p.isSpectator()) return false;
        if (Skills.busy(p) || remaining(p) > 0) {
            p.sendMessage(Text.literal("Смена навыков временно недоступна"), true);
            Spirit.sync(p);
            return false;
        }
        if (!id.isEmpty()) {
            Skill skill = Skill.byId(id);
            if (skill == null || skill.passive() != (slot >= SpiritState.ACTIVE)) return false;
            var state = SpiritState.get(p.getServer());
            if (!state.available(p.getUuid(), skill, p.isCreative())) {
                if (!admin) return false;
                state.learn(p.getUuid(), skill);
            }
        }
        Spirit.setSlot(p, slot, id);
        return true;
    }
}
