package ru.schoolboyrunaway.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import ru.schoolboyrunaway.network.NetworkHandler;
import ru.schoolboyrunaway.network.OpenEditorPacket;
import ru.schoolboyrunaway.event.GameplayHandler;
import ru.schoolboyrunaway.registry.ModItems;
import ru.schoolboyrunaway.world.Role;
import ru.schoolboyrunaway.world.RunawayData;

public final class RunawayCommands {
    @SubscribeEvent
    public void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("runaway")
                .requires(source -> source.hasPermission(2))
                .executes(context -> openEditor(context.getSource().getPlayerOrException()))
                .then(Commands.literal("edit")
                        .executes(context -> openEditor(context.getSource().getPlayerOrException())))
                .then(Commands.literal("start")
                        .executes(context -> {
                            RunawayData data = RunawayData.get(context.getSource().getServer());
                            data.running = true;
                            data.setDirty();
                            context.getSource().sendSuccess(
                                    () -> Component.literal("Раунд Schoolboy Runaway запущен."), true);
                            return 1;
                        }))
                .then(Commands.literal("stop")
                        .executes(context -> {
                            RunawayData data = RunawayData.get(context.getSource().getServer());
                            GameplayHandler.INSTANCE.stopRound(context.getSource().getServer(), data);
                            context.getSource().sendSuccess(
                                    () -> Component.literal("Раунд остановлен; игроки возвращены домой."), true);
                            return 1;
                        }))
                .then(Commands.literal("role")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("role", StringArgumentType.word())
                                        .suggests((context, builder) -> {
                                            builder.suggest("father");
                                            builder.suggest("mother");
                                            builder.suggest("grandfather");
                                            builder.suggest("child");
                                            builder.suggest("none");
                                            return builder.buildFuture();
                                        })
                                        .executes(context -> {
                                            ServerPlayer player = EntityArgument.getPlayer(context, "player");
                                            String roleName = StringArgumentType.getString(context, "role");
                                            Role role = Role.fromId(roleName);
                                            if (role == Role.NONE && !roleName.equalsIgnoreCase("none")) {
                                                context.getSource().sendFailure(Component.literal(
                                                        "Роль должна быть father, mother, grandfather, child или none."
                                                ));
                                                return 0;
                                            }
                                            RunawayData.get(context.getSource().getServer()).setRole(player, role);
                                            player.displayClientMessage(Component.literal("Ваша роль: " + role.russianName()), false);
                                            context.getSource().sendSuccess(
                                                    () -> Component.literal(player.getGameProfile().getName()
                                                            + " теперь: " + role.russianName()), true);
                                            return 1;
                                        }))))
                .then(Commands.literal("sethome")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> {
                                    ServerPlayer player = EntityArgument.getPlayer(context, "player");
                                    RunawayData.PlayerProfile profile = RunawayData.get(context.getSource().getServer())
                                            .profile(player);
                                    profile.home = player.blockPosition();
                                    profile.hasHome = true;
                                    RunawayData.get(context.getSource().getServer()).setDirty();
                                    context.getSource().sendSuccess(
                                            () -> Component.literal("Домашняя точка сохранена для "
                                                    + player.getGameProfile().getName() + "."), true);
                                    return 1;
                                })))
                .then(Commands.literal("lives")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 20))
                                        .executes(context -> {
                                            ServerPlayer player = EntityArgument.getPlayer(context, "player");
                                            int lives = IntegerArgumentType.getInteger(context, "count");
                                            RunawayData data = RunawayData.get(context.getSource().getServer());
                                            data.profile(player).lives = lives;
                                            data.setDirty();
                                            context.getSource().sendSuccess(
                                                    () -> Component.literal("У игрока "
                                                            + player.getGameProfile().getName() + " жизней: " + lives), true);
                                            return 1;
                                        }))))
                .then(Commands.literal("route")
                        .then(Commands.argument("key", StringArgumentType.word())
                                .executes(context -> {
                                    String key = StringArgumentType.getString(context, "key");
                                    RunawayData data = RunawayData.get(context.getSource().getServer());
                                    if (key.equalsIgnoreCase("clear")) {
                                        data.routes.remove(data.selectedRoute);
                                        data.setDirty();
                                        context.getSource().sendSuccess(
                                                () -> Component.literal("Текущий маршрут очищен."), true);
                                    } else {
                                        data.selectedRoute = key;
                                        data.setDirty();
                                        context.getSource().sendSuccess(
                                                () -> Component.literal("Выбран маршрут «" + key + "»."), true);
                                    }
                                    return 1;
                                })))
                .then(Commands.literal("bell")
                        .then(Commands.literal("clear")
                                .executes(context -> {
                                    RunawayData data = RunawayData.get(context.getSource().getServer());
                                    data.bellPos = null;
                                    data.bellRoute = "";
                                    data.setDirty();
                                    context.getSource().sendSuccess(
                                            () -> Component.literal("Привязка звонка удалена."), true);
                                    return 1;
                                })))
                .then(Commands.literal("give")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("tool", StringArgumentType.word())
                                        .suggests((context, builder) -> {
                                            builder.suggest("editor");
                                            builder.suggest("route");
                                            return builder.buildFuture();
                                        })
                                        .executes(context -> {
                                            ServerPlayer player = EntityArgument.getPlayer(context, "player");
                                            String tool = StringArgumentType.getString(context, "tool");
                                            ItemStack stack = switch (tool.toLowerCase()) {
                                                case "editor" -> new ItemStack(ModItems.EDITOR_WAND.get());
                                                case "route" -> new ItemStack(ModItems.ROUTE_WAND.get());
                                                default -> ItemStack.EMPTY;
                                            };
                                            if (stack.isEmpty()) {
                                                context.getSource().sendFailure(Component.literal("Инструмент должен быть editor или route."));
                                                return 0;
                                            }
                                            player.getInventory().add(stack);
                                            context.getSource().sendSuccess(
                                                    () -> Component.literal("Инструмент выдан игроку "
                                                            + player.getGameProfile().getName() + "."), true);
                                            return 1;
                                        }))))
                .then(Commands.literal("help")
                        .executes(context -> {
                            context.getSource().sendSuccess(() -> Component.literal(
                                    "/runaway — открыть редактор; /runaway role <игрок> <father|mother|grandfather|child|none>; "
                                            + "/runaway sethome <игрок>; /runaway route <ключ>; "
                                            + "/runaway give <игрок> <editor|route>"), false);
                            return 1;
                        })));
    }

    private int openEditor(ServerPlayer player) {
        NetworkHandler.CHANNEL.sendTo(new OpenEditorPacket(), player.connection.connection,
                net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT);
        return 1;
    }
}
