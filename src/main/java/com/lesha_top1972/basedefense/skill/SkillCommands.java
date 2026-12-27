package com.lesha_top1972.basedefense.skill;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/**
 * Команды для проверки (нужен уровень 2 — в своём мире включи читы):
 * /spirit, /spirit set N, /spirit add N; /skill set ЯЧЕЙКА(1-3) ID, /skill clear ЯЧЕЙКА;
 * /skill fastcd [on|off] — личный режим тестирования с перезарядкой 20 тиков до выхода с сервера.
 * /skill effect ID N (эффект на себя), /skill provoke, /skill ignite (провокация и зажигание тремора на себе).
 */
final class SkillCommands {

    private SkillCommands() {
    }

    static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) -> {
            dispatcher.register(CommandManager.literal("spirit").requires(s -> s.hasPermissionLevel(2))
                    .executes(ctx -> {
                        ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                        say(p, "СД: " + Spirit.get(p));
                        return 1;
                    })
                    .then(CommandManager.literal("set")
                            .then(CommandManager.argument("value", IntegerArgumentType.integer(Spirit.MIN, Spirit.MAX))
                                    .executes(ctx -> {
                                        ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                        Spirit.set(p, IntegerArgumentType.getInteger(ctx, "value"));
                                        say(p, "СД: " + Spirit.get(p));
                                        return 1;
                                    })))
                    .then(CommandManager.literal("add")
                            .then(CommandManager.argument("value", IntegerArgumentType.integer(-200, 200))
                                    .executes(ctx -> {
                                        ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                        Spirit.add(p, IntegerArgumentType.getInteger(ctx, "value"));
                                        say(p, "СД: " + Spirit.get(p));
                                        return 1;
                                    }))));
            dispatcher.register(CommandManager.literal("skill").requires(s -> s.hasPermissionLevel(2))
                    .then(CommandManager.literal("fastcd")
                            .executes(ctx -> {
                                ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                return fast(p, !Skills.fastCooldown(p));
                            })
                            .then(CommandManager.literal("on").executes(ctx -> fast(ctx.getSource().getPlayerOrThrow(), true)))
                            .then(CommandManager.literal("off").executes(ctx -> fast(ctx.getSource().getPlayerOrThrow(), false))))
                    .then(CommandManager.literal("set")
                            .then(CommandManager.argument("slot", IntegerArgumentType.integer(1, SpiritState.SLOTS))
                                    .then(CommandManager.argument("id", StringArgumentType.word())
                                            .suggests((ctx, b) -> {
                                                for (Skill s : Skill.values()) {
                                                    b.suggest(s.id);
                                                }
                                                return b.buildFuture();
                                            })
                                            .executes(ctx -> {
                                                ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                                String id = StringArgumentType.getString(ctx, "id");
                                                if (Skill.byId(id) == null) {
                                                    say(p, "Нет такого навыка: " + id);
                                                    return 0;
                                                }
                                                int slot = IntegerArgumentType.getInteger(ctx, "slot") - 1;
                                                if (!SkillBook.equip(p, slot, id, true)) return 0;
                                                say(p, "Ячейка " + (slot + 1) + ": " + id);
                                                return 1;
                                            }))))
                    .then(CommandManager.literal("effect")
                            .then(CommandManager.argument("id", StringArgumentType.word())
                                    .suggests((ctx, b) -> {
                                        for (String id : SkillEffects.IDS) {
                                            b.suggest(id);
                                        }
                                        return b.buildFuture();
                                    })
                                    .then(CommandManager.argument("stacks", IntegerArgumentType.integer(1, 100))
                                            .executes(ctx -> {
                                                ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                                String id = StringArgumentType.getString(ctx, "id");
                                                net.minecraft.entity.effect.StatusEffect fx = SkillEffects.byId(id);
                                                if (fx == null) {
                                                    say(p, "Нет такого эффекта: " + id);
                                                    return 0;
                                                }
                                                int n = IntegerArgumentType.getInteger(ctx, "stacks");
                                                SkillEffects.addUncapped(p, fx, n);
                                                say(p, id + ": " + SkillEffects.stacks(p, fx));
                                                return 1;
                                            }))))
                    .then(CommandManager.literal("provoke").executes(ctx -> {
                        ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                        say(p, SkillEffects.provokeTremor(p, p) ? "Провокация тремора сработала"
                                : "Нужно минимум " + SkillEffects.PROVOKE_COST + " Тремора");
                        return 1;
                    }))
                    .then(CommandManager.literal("ignite").executes(ctx -> {
                        ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                        say(p, "Тремор → ожог: " + SkillEffects.igniteTremor(p));
                        return 1;
                    }))
                    .then(CommandManager.literal("clear")
                            .then(CommandManager.argument("slot", IntegerArgumentType.integer(1, SpiritState.SLOTS))
                                    .executes(ctx -> {
                                        ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                        int slot = IntegerArgumentType.getInteger(ctx, "slot") - 1;
                                        if (!SkillBook.equip(p, slot, "", true)) return 0;
                                        say(p, "Ячейка " + (slot + 1) + " пуста");
                                        return 1;
                                    }))));
        });
    }

    private static int fast(ServerPlayerEntity p, boolean enabled) {
        Skills.setFastCooldown(p, enabled);
        say(p, enabled ? "КД всех твоих навыков сокращён до 1 секунды до выхода из игры."
                : "Обычная перезарядка навыков восстановлена.");
        return 1;
    }

    private static void say(ServerPlayerEntity p, String s) {
        p.sendMessage(Text.literal(s), false);
    }
}
