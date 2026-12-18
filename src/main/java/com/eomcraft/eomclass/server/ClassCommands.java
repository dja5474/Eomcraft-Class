package com.eomcraft.eomclass.server;

import com.eomcraft.eomclass.data.ClassDefinition;
import com.eomcraft.eomclass.data.ClassRegistry;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import java.util.Collection;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

/**
 * /eomclass, /eomclass list, /eomclass of &lt;player&gt;,
 * OP: /eomclass set &lt;players&gt; &lt;class&gt; [giveKit], clear, open, ring, reload,
 * remove [players], choose [players].
 */
public final class ClassCommands {
    private ClassCommands() {
    }

    private static final DynamicCommandExceptionType UNKNOWN_CLASS =
            new DynamicCommandExceptionType(id -> Component.translatable("eomcraft_class.msg.unknown", id));

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("eomclass")
                .executes(ctx -> {
                    ClassManager.openMenu(ctx.getSource().getPlayerOrException(), true);
                    return 1;
                })
                .then(Commands.literal("list").executes(ClassCommands::list))
                .then(Commands.literal("of")
                        .then(Commands.argument("player", EntityArgument.player()).executes(ctx -> {
                            ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
                            ClassDefinition def = ClassRegistry.get(PlayerClassData.getClassId(p));
                            Component cls = def == null ? Component.translatable("eomcraft_class.msg.none") : named(def);
                            ctx.getSource().sendSuccess(() -> Component.translatable("eomcraft_class.msg.of", p.getDisplayName(), cls), false);
                            return 1;
                        })))
                .then(Commands.literal("set").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("players", EntityArgument.players())
                                .then(Commands.argument("class", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(ClassRegistry.all().stream().map(d -> d.id), b))
                                        .executes(ctx -> set(ctx, null))
                                        .then(Commands.argument("giveKit", BoolArgumentType.bool())
                                                .executes(ctx -> set(ctx, BoolArgumentType.getBool(ctx, "giveKit")))))))
                .then(Commands.literal("clear").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("players", EntityArgument.players()).executes(ctx -> {
                            Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "players");
                            players.forEach(ClassManager::clearClass);
                            ctx.getSource().sendSuccess(() -> Component.translatable("eomcraft_class.msg.cleared", players.size()), true);
                            return players.size();
                        })))
                .then(Commands.literal("open").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("players", EntityArgument.players()).executes(ctx -> {
                            Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "players");
                            players.forEach(ClassManager::openMenu);
                            return players.size();
                        })))
                .then(Commands.literal("remove").requires(s -> s.hasPermission(2))
                        .executes(ctx -> remove(ctx, List.of(ctx.getSource().getPlayerOrException())))
                        .then(Commands.argument("players", EntityArgument.players())
                                .executes(ctx -> remove(ctx, EntityArgument.getPlayers(ctx, "players")))))
                .then(Commands.literal("choose").requires(s -> s.hasPermission(2))
                        .executes(ctx -> choose(ctx, List.of(ctx.getSource().getPlayerOrException())))
                        .then(Commands.argument("players", EntityArgument.players())
                                .executes(ctx -> choose(ctx, EntityArgument.getPlayers(ctx, "players")))))
                .then(Commands.literal("ring").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("players", EntityArgument.players()).executes(ctx -> {
                            Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "players");
                            players.forEach(ClassManager::reopenRing);
                            return players.size();
                        })))
                .then(Commands.literal("reload").requires(s -> s.hasPermission(2)).executes(ctx -> {
                    ClassRegistry.load();
                    ClassManager.afterReload(ctx.getSource().getServer());
                    ctx.getSource().sendSuccess(() -> Component.translatable("eomcraft_class.msg.reloaded", ClassRegistry.all().size()), true);
                    return 1;
                })));
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        MutableComponent line = Component.translatable("eomcraft_class.msg.list", ClassRegistry.all().size()).append(" ");
        boolean first = true;
        for (ClassDefinition d : ClassRegistry.all()) {
            if (!first) {
                line.append(Component.literal(", ").withStyle(ChatFormatting.GRAY));
            }
            first = false;
            MutableComponent n = named(d).append(Component.literal(" (" + d.id + ")").withStyle(ChatFormatting.DARK_GRAY));
            if (d.hidden) {
                n.withStyle(ChatFormatting.ITALIC);
            }
            line.append(n);
        }
        ctx.getSource().sendSuccess(() -> line, false);
        return ClassRegistry.all().size();
    }

    private static int remove(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> players) {
        players.forEach(ClassManager::removeClass);
        ctx.getSource().sendSuccess(() -> Component.translatable("eomcraft_class.msg.cleared", players.size()), true);
        return players.size();
    }

    private static int choose(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> players) {
        if (ClassRegistry.selectable().isEmpty()) {
            ctx.getSource().sendFailure(Component.translatable("eomcraft_class.msg.no_classes"));
            return 0;
        }
        players.forEach(ClassManager::rechoose);
        return players.size();
    }

    private static int set(CommandContext<CommandSourceStack> ctx, @Nullable Boolean giveKit) throws CommandSyntaxException {
        String id = StringArgumentType.getString(ctx, "class");
        ClassDefinition def = ClassRegistry.get(id);
        if (def == null) {
            throw UNKNOWN_CLASS.create(id);
        }
        Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "players");
        for (ServerPlayer p : players) {
            ClassManager.setClass(p, def, giveKit);
        }
        ctx.getSource().sendSuccess(() -> Component.translatable("eomcraft_class.msg.set", players.size(), named(def)), true);
        return players.size();
    }

    private static MutableComponent named(ClassDefinition d) {
        return d.name.copy().withStyle(ChatFormatting.GOLD);
    }
}
