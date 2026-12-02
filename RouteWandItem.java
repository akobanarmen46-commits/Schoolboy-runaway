package ru.schoolboyrunaway.item;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import ru.schoolboyrunaway.world.RunawayData;

public final class RouteWandItem extends Item {
    public RouteWandItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide || !(context.getPlayer() instanceof ServerPlayer player) || !player.hasPermissions(2)) {
            return InteractionResult.PASS;
        }
        RunawayData data = RunawayData.get(player.getServer());
        BlockPos clicked = context.getClickedPos().immutable();
        if (player.isShiftKeyDown()) {
            data.bellPos = clicked;
            data.bellRoute = data.selectedRoute;
            player.displayClientMessage(Component.literal(
                    "Звонок привязан к маршруту «" + data.bellRoute + "»."
            ), false);
        } else {
            data.routes.computeIfAbsent(data.selectedRoute, ignored -> new java.util.ArrayList<>()).add(clicked);
            player.displayClientMessage(Component.literal(
                    "Точка " + (data.routes.get(data.selectedRoute).size()) + " добавлена в маршрут «"
                            + data.selectedRoute + "»."
            ), false);
        }
        data.setDirty();
        return InteractionResult.SUCCESS;
    }
}
