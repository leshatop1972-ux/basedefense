package com.lesha_top1972.basedefense.skill;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/**
 * Команды для проверки (нужен уровень 2 — в своём мире включи читы):
 * /spirit, /spirit set N, /spirit add N; /skill set ЯЧЕЙКА(1-4) ID, /skill clear ЯЧЕЙКА.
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
                                                Spirit.setSlot(p, slot, id);
                                                say(p, "Ячейка " + (slot + 1) + ": " + id);
                                                return 1;
                                            }))))
                    .then(CommandManager.literal("clear")
                            .then(CommandManager.argument("slot", IntegerArgumentType.integer(1, SpiritState.SLOTS))
                                    .executes(ctx -> {
                                        ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                        int slot = IntegerArgumentType.getInteger(ctx, "slot") - 1;
                                        Spirit.setSlot(p, slot, "");
                                        say(p, "Ячейка " + (slot + 1) + " пуста");
                                        return 1;
                                    }))));
        });
    }

    private static void say(ServerPlayerEntity p, String s) {
        p.sendMessage(Text.literal(s), false);
    }
}
