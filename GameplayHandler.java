package ru.schoolboyrunaway.event;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import ru.schoolboyrunaway.registry.ModItems;
import ru.schoolboyrunaway.world.Role;
import ru.schoolboyrunaway.world.RunawayData;

public final class GameplayHandler {
    public static final GameplayHandler INSTANCE = new GameplayHandler();
    private final Map<UUID, Integer> decisionTimers = new HashMap<>();
    private final Map<UUID, Integer> ambientTimers = new HashMap<>();
    private final Map<UUID, Long> hearingCooldowns = new HashMap<>();
    private final Map<UUID, Travel> travels = new HashMap<>();
    private final Map<UUID, Chase> chases = new HashMap<>();

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = event.getServer();
        RunawayData data = RunawayData.get(server);
        if (!data.running) {
            return;
        }
        long now = server.getTickCount();

        tickTravels(server, data);
        tickChases(server, data, now);
        if (now % 5 == 0) {
            detectPlayers(server, data, now);
        }
        tickParents(server, data);
    }

    @SubscribeEvent
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack held = player.getMainHandItem();
        if (held.is(ModItems.ROUTE_WAND.get()) && player.hasPermissions(2)) {
            return;
        }
        RunawayData data = RunawayData.get(player.getServer());
        if (data.bellPos == null || !data.bellPos.equals(event.getPos())) {
            return;
        }
        Role role = Role.fromId(data.bellRoute.split("_", 2)[0]);
        if (!role.isParent()) {
            return;
        }
        List<ServerPlayer> parents = player.getServer().getPlayerList().getPlayers().stream()
                .filter(candidate -> data.role(candidate) == role)
                .toList();
        if (parents.isEmpty()) {
            broadcast(player.getServer(), "Звонок прозвенел, но роль «" + role.russianName() + "» никому не назначена.");
            return;
        }
        RunawayData.Decision decision = data.decisions.values().stream()
                .filter(candidate -> candidate.actor == role && candidate.routeKey.equals(data.bellRoute))
                .findFirst().orElse(null);
        String line = decision != null && !decision.dialogues.isEmpty()
                ? random(decision.dialogues)
                : "Кажется, кто-то звонит. Пойду проверю ворота.";
        broadcast(player.getServer(), role.russianName() + ": " + line);
        for (ServerPlayer parent : parents) {
            startTravel(parent, data, data.bellRoute, decision == null ? "к воротам" : decision.destination);
        }
        event.setCanceled(true);
    }

    @SubscribeEvent
    public void onPlayerAttack(AttackEntityEvent event) {
        if (event.getEntity().level().isClientSide || !(event.getEntity() instanceof ServerPlayer parent)
                || !(event.getTarget() instanceof ServerPlayer child)) {
            return;
        }
        RunawayData data = RunawayData.get(parent.getServer());
        if (!data.role(parent).isParent() || data.role(child) != Role.CHILD || !parent.getMainHandItem().isEmpty()) {
            return;
        }
        if (!chases.containsKey(child.getUUID())) {
            return;
        }
        event.setCanceled(true);
        catchChild(parent.getServer(), data, child);
    }

    private void tickParents(MinecraftServer server, RunawayData data) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Role role = data.role(player);
            if (!role.isParent()) {
                continue;
            }

            int ambientLeft = ambientTimers.computeIfAbsent(player.getUUID(),
                    ignored -> randomSeconds(data.settings.ambientMinSeconds, data.settings.ambientMaxSeconds) * 20);
            if (--ambientLeft <= 0) {
                List<RunawayData.AmbientLine> lines = data.ambientLines.stream()
                        .filter(line -> line.actor == role).toList();
                if (!lines.isEmpty()) {
                    RunawayData.AmbientLine line = random(lines);
                    broadcast(server, role.russianName() + ": " + line.text);
                    ambientLeft = randomSeconds(line.minSeconds, line.maxSeconds) * 20;
                } else {
                    ambientLeft = randomSeconds(data.settings.ambientMinSeconds, data.settings.ambientMaxSeconds) * 20;
                }
            }
            ambientTimers.put(player.getUUID(), ambientLeft);

            if (!chases.isEmpty() || travels.containsKey(player.getUUID())) {
                continue;
            }
            int decisionLeft = decisionTimers.computeIfAbsent(player.getUUID(),
                    ignored -> randomSeconds(data.settings.decisionMinSeconds, data.settings.decisionMaxSeconds) * 20);
            if (--decisionLeft <= 0) {
                List<RunawayData.Decision> options = data.decisionsFor(role);
                if (options.isEmpty()) {
                    decisionLeft = randomSeconds(data.settings.decisionMinSeconds, data.settings.decisionMaxSeconds) * 20;
                } else {
                    RunawayData.Decision decision = random(options);
                    String line = decision.dialogues.isEmpty() ? "Пойду кое-что проверю." : random(decision.dialogues);
                    broadcast(server, role.russianName() + ": " + line);
                    startTravel(player, data, decision.routeKey, decision.destination);
                    decisionLeft = randomSeconds(data.settings.decisionMinSeconds, data.settings.decisionMaxSeconds) * 20;
                }
            }
            decisionTimers.put(player.getUUID(), decisionLeft);
        }
    }

    public void stopRound(MinecraftServer server, RunawayData data) {
        data.running = false;
        for (Travel travel : travels.values()) {
            removeMarker(server, travel.markerId);
        }
        travels.clear();
        chases.keySet().forEach(id -> {
            ServerPlayer child = server.getPlayerList().getPlayer(id);
            if (child != null) child.removeEffect(MobEffects.GLOWING);
        });
        chases.clear();
        decisionTimers.clear();
        ambientTimers.clear();
        hearingCooldowns.clear();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            teleportHome(player, data);
        }
        data.setDirty();
    }

    private void detectPlayers(MinecraftServer server, RunawayData data, long now) {
        List<ServerPlayer> parents = server.getPlayerList().getPlayers().stream()
                .filter(player -> data.role(player).isParent()).toList();
        List<ServerPlayer> children = server.getPlayerList().getPlayers().stream()
                .filter(player -> data.role(player) == Role.CHILD && player.gameMode.getGameModeForPlayer() != GameType.SPECTATOR)
                .toList();

        for (ServerPlayer parent : parents) {
            for (ServerPlayer child : children) {
                if (parent.distanceToSqr(child) > data.settings.sightRadius * data.settings.sightRadius) {
                    continue;
                }
                if (isAimingAt(parent, child, data.settings.sightRadius)) {
                    if (!chases.containsKey(child.getUUID())) {
                        beginChase(server, data, parent, child, now);
                    }
                    break;
                }
            }
        }

        for (ServerPlayer child : children) {
            if (child.isShiftKeyDown()) {
                continue;
            }
            for (ServerPlayer parent : parents) {
                if (parent.distanceToSqr(child) > data.settings.hearingRadius * data.settings.hearingRadius) {
                    continue;
                }
                long cooldown = hearingCooldowns.getOrDefault(child.getUUID(), 0L);
                if (cooldown > now) {
                    break;
                }
                parent.lookAt(EntityAnchorArgument.Anchor.EYES, child.getEyePosition());
                broadcast(server, data.role(parent).russianName() + ": Что это за шум?");
                parent.level().playSound(null, parent.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(),
                        SoundSource.PLAYERS, 0.45F, 0.8F);
                hearingCooldowns.put(child.getUUID(), now + 80);
                break;
            }
        }
    }

    private boolean isAimingAt(ServerPlayer parent, ServerPlayer child, double radius) {
        Vec3 start = parent.getEyePosition();
        Vec3 end = start.add(parent.getViewVector(1.0F).scale(radius));
        AABB scanBox = parent.getBoundingBox().expandTowards(end.subtract(start)).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(
                parent.level(), parent, start, end, scanBox,
                candidate -> candidate == child && candidate.isAlive(),
                (float) (radius * radius)
        );
        if (hit == null || hit.getEntity() != child) {
            return false;
        }
        BlockHitResult blockHit = parent.level().clip(new ClipContext(
                start, hit.getLocation(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, parent
        ));
        return blockHit.getType() == HitResult.Type.MISS;
    }

    private void beginChase(MinecraftServer server, RunawayData data, ServerPlayer observer,
                            ServerPlayer child, long now) {
        chases.put(child.getUUID(), new Chase(child.getUUID(), now + data.settings.chaseSeconds * 20L));
        child.addEffect(new MobEffectInstance(
                MobEffects.GLOWING, data.settings.highlightSeconds * 20, 0, false, true, true
        ));
        broadcast(server, data.role(observer).russianName() + ": А ну стоять! Ребёнок убегает!");
        child.level().playSound(null, child.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(),
                SoundSource.PLAYERS, 0.9F, 1.25F);
    }

    private void tickChases(MinecraftServer server, RunawayData data, long now) {
        if (chases.isEmpty()) {
            return;
        }
        List<UUID> expired = new ArrayList<>();
        for (Chase chase : chases.values()) {
            ServerPlayer child = server.getPlayerList().getPlayer(chase.childId);
            if (child == null || !child.isAlive() || now >= chase.endsAt) {
                expired.add(chase.childId);
            }
        }
        for (UUID childId : expired) {
            chases.remove(childId);
            ServerPlayer child = server.getPlayerList().getPlayer(childId);
            if (child != null) {
                child.removeEffect(MobEffects.GLOWING);
            }
        }
        if (!expired.isEmpty() && chases.isEmpty()) {
            broadcast(server, "Погоня окончена. Родители возвращаются на свои места.");
            teleportParentsHome(server, data);
        }

        List<ServerPlayer> activeChildren = chases.keySet().stream()
                .map(server.getPlayerList()::getPlayer)
                .filter(player -> player != null && player.isAlive())
                .toList();
        if (activeChildren.isEmpty()) {
            return;
        }
        for (ServerPlayer parent : server.getPlayerList().getPlayers()) {
            if (!data.role(parent).isParent()) {
                continue;
            }
            ServerPlayer nearest = activeChildren.stream()
                    .min((a, b) -> Double.compare(parent.distanceToSqr(a), parent.distanceToSqr(b)))
                    .orElse(null);
            if (nearest != null) {
                moveToward(parent, nearest.position(), 0.12);
                parent.lookAt(EntityAnchorArgument.Anchor.EYES, nearest.getEyePosition());
            }
        }
    }

    private void catchChild(MinecraftServer server, RunawayData data, ServerPlayer child) {
        RunawayData.PlayerProfile profile = data.profile(child);
        profile.lives = Math.max(0, profile.lives - 1);
        broadcast(server, "Родитель: Попался! У игрока " + child.getGameProfile().getName()
                + " осталось жизней: " + profile.lives + ".");
        child.level().playSound(null, child.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG,
                SoundSource.PLAYERS, 0.8F, 0.8F);
        chases.clear();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.removeEffect(MobEffects.GLOWING);
            teleportHome(player, data);
        }
        travels.values().forEach(travel -> removeMarker(server, travel.markerId));
        travels.clear();
        if (profile.lives <= 0) {
            child.setGameMode(GameType.SPECTATOR);
            broadcast(server, child.getGameProfile().getName() + " выбыл и теперь наблюдает.");
        }
        data.setDirty();
    }

    private void startTravel(ServerPlayer parent, RunawayData data, String routeKey, String destination) {
        List<BlockPos> nodes = data.routes.getOrDefault(routeKey, List.of());
        if (nodes.isEmpty()) {
            parent.displayClientMessage(Component.literal(
                    "Маршрут «" + routeKey + "» пуст: отметьте точки палочкой маршрута."
            ), false);
            return;
        }
        Travel old = travels.remove(parent.getUUID());
        if (old != null) {
            removeMarker(parent.getServer(), old.markerId);
        }
        List<Vec3> points = nodes.stream()
                .map(pos -> new Vec3(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5))
                .toList();
        UUID markerId = spawnMarker(parent.serverLevel(), nodes.get(nodes.size() - 1));
        travels.put(parent.getUUID(), new Travel(points, markerId, routeKey));
        parent.displayClientMessage(Component.literal(
                data.role(parent).russianName() + " направляется: " + destination
        ), true);
    }

    private void tickTravels(MinecraftServer server, RunawayData data) {
        List<UUID> finished = new ArrayList<>();
        for (Map.Entry<UUID, Travel> entry : travels.entrySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            Travel travel = entry.getValue();
            if (player == null) {
                removeMarker(server, travel.markerId);
                finished.add(entry.getKey());
                continue;
            }
            if (travel.mode == TravelMode.WAITING) {
                if (--travel.waitTicks <= 0) {
                    removeMarker(server, travel.markerId);
                    travel.markerId = null;
                    travel.mode = TravelMode.RETURNING;
                    travel.points = returnPath(travel.points);
                    travel.index = 0;
                }
                continue;
            }
            if (travel.index >= travel.points.size()) {
                if (travel.mode == TravelMode.OUTBOUND) {
                    broadcast(server, data.role(player).russianName() + ": Я уже здесь.");
                    removeMarker(server, travel.markerId);
                    travel.markerId = null;
                    travel.mode = TravelMode.WAITING;
                    travel.waitTicks = data.settings.returnDelaySeconds * 20;
                } else {
                    RunawayData.PlayerProfile profile = data.profile(player);
                    if (profile.hasHome) {
                        travel.markerId = spawnMarker(player.serverLevel(), profile.home);
                    }
                    finished.add(entry.getKey());
                }
                continue;
            }
            Vec3 target = travel.points.get(travel.index);
            if (player.position().distanceToSqr(target) < 0.06) {
                travel.index++;
            } else if (!moveToward(player, target, 0.075)) {
                travel.stalledTicks++;
                if (travel.stalledTicks == 100) {
                    player.displayClientMessage(Component.literal(
                            "Маршрут заблокирован. Добавьте обходные точки палочкой маршрута."
                    ), false);
                }
            } else {
                travel.stalledTicks = 0;
            }
        }
        for (UUID id : finished) {
            Travel travel = travels.remove(id);
            if (travel != null && travel.mode != TravelMode.RETURNING) {
                removeMarker(server, travel.markerId);
            }
        }
    }

    private List<Vec3> returnPath(List<Vec3> outbound) {
        List<Vec3> reversed = new ArrayList<>(outbound.subList(0, Math.max(0, outbound.size() - 1)));
        Collections.reverse(reversed);
        return reversed;
    }

    private boolean moveToward(ServerPlayer player, Vec3 target, double speed) {
        Vec3 difference = target.subtract(player.position());
        double distance = difference.length();
        if (distance < 0.001) {
            return true;
        }
        Vec3 step = difference.scale(Math.min(speed, distance) / distance);
        if (!player.level().noCollision(player, player.getBoundingBox().move(step))) {
            return false;
        }
        player.teleportTo(player.getX() + step.x, player.getY() + step.y, player.getZ() + step.z);
        if (Math.abs(step.x) + Math.abs(step.z) > 0.001) {
            player.setYRot((float) Math.toDegrees(Math.atan2(-step.x, step.z)));
        }
        return true;
    }

    private void teleportParentsHome(MinecraftServer server, RunawayData data) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (data.role(player).isParent()) {
                teleportHome(player, data);
            }
        }
    }

    private void teleportHome(ServerPlayer player, RunawayData data) {
        RunawayData.PlayerProfile profile = data.profile(player);
        if (profile.hasHome) {
            BlockPos home = profile.home;
            player.teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        }
    }

    private UUID spawnMarker(ServerLevel level, BlockPos pos) {
        net.minecraft.world.entity.Display.TextDisplay marker = EntityType.TEXT_DISPLAY.create(level);
        if (marker == null) {
            return null;
        }
        CompoundTag markerData = new CompoundTag();
        markerData.putString("text", Component.Serializer.toJson(Component.literal("!")));
        markerData.putByte("text_opacity", (byte) 255);
        markerData.putInt("background", 0);
        markerData.putBoolean("see_through", true);
        markerData.putBoolean("default_background", false);
        markerData.putString("billboard", "center");
        marker.load(markerData);
        marker.setGlowingTag(true);
        marker.setPos(pos.getX() + 0.5, pos.getY() + 1.65, pos.getZ() + 0.5);
        return level.addFreshEntity(marker) ? marker.getUUID() : null;
    }

    private void removeMarker(MinecraftServer server, UUID markerId) {
        if (markerId == null) {
            return;
        }
        for (ServerLevel level : server.getAllLevels()) {
            Entity entity = level.getEntity(markerId);
            if (entity != null) {
                entity.discard();
                return;
            }
        }
    }

    private void broadcast(MinecraftServer server, String message) {
        Component component = Component.literal(message);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.displayClientMessage(component, true);
        }
    }

    private static int randomSeconds(int min, int max) {
        int safeMin = Math.max(1, Math.min(min, max));
        int safeMax = Math.max(safeMin, max);
        return ThreadLocalRandom.current().nextInt(safeMin, safeMax + 1);
    }

    private static <T> T random(List<T> values) {
        return values.get(ThreadLocalRandom.current().nextInt(values.size()));
    }

    private static final class Chase {
        private final UUID childId;
        private final long endsAt;

        private Chase(UUID childId, long endsAt) {
            this.childId = childId;
            this.endsAt = endsAt;
        }
    }

    private enum TravelMode {
        OUTBOUND, WAITING, RETURNING
    }

    private static final class Travel {
        private List<Vec3> points;
        private UUID markerId;
        private final String routeKey;
        private int index;
        private int waitTicks;
        private int stalledTicks;
        private TravelMode mode = TravelMode.OUTBOUND;

        private Travel(List<Vec3> points, UUID markerId, String routeKey) {
            this.points = new ArrayList<>(points);
            this.markerId = markerId;
            this.routeKey = routeKey;
        }
    }
}
