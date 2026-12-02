package ru.schoolboyrunaway.network;

import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import ru.schoolboyrunaway.world.Role;
import ru.schoolboyrunaway.world.RunawayData;

public final class EditorActionPacket {
    private final String action;
    private final String payload;

    public EditorActionPacket(String action, String payload) {
        this.action = action == null ? "" : action;
        this.payload = payload == null ? "" : payload;
    }

    public static void encode(EditorActionPacket packet, FriendlyByteBuf buffer) {
        buffer.writeUtf(packet.action, 32);
        buffer.writeUtf(packet.payload, 1024);
    }

    public static EditorActionPacket decode(FriendlyByteBuf buffer) {
        return new EditorActionPacket(buffer.readUtf(32), buffer.readUtf(1024));
    }

    public static void handle(EditorActionPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer sender = context.getSender();
            if (sender == null || !sender.hasPermissions(2)) {
                return;
            }
            RunawayData data = RunawayData.get(sender.getServer());
            boolean changed;
            try {
                changed = apply(packet.action, packet.payload, sender, data);
            } catch (IllegalArgumentException invalidInput) {
                sender.displayClientMessage(Component.literal(
                        "Проверьте введённые данные: числовые поля должны содержать целые числа."
                ), false);
                return;
            }
            if (changed) {
                data.setDirty();
                sender.displayClientMessage(Component.literal("Настройка сохранена."), false);
            }
        });
        context.setPacketHandled(true);
    }

    private static boolean apply(String action, String payload, ServerPlayer sender, RunawayData data) {
        String[] fields = payload.split("\\|", -1);
        switch (action) {
            case "cycle_role" -> {
                if (fields.length < 1) return false;
                ServerPlayer target = sender.getServer().getPlayerList().getPlayerByName(fields[0]);
                if (target == null) return false;
                Role[] order = {Role.NONE, Role.FATHER, Role.MOTHER, Role.GRANDFATHER, Role.CHILD};
                Role current = data.role(target);
                int index = 0;
                for (int i = 0; i < order.length; i++) {
                    if (order[i] == current) index = i;
                }
                Role next = order[(index + 1) % order.length];
                data.setRole(target, next);
                target.displayClientMessage(Component.literal("Ваша роль: " + next.russianName()), false);
                return true;
            }
            case "sethome" -> {
                if (fields.length < 1) return false;
                ServerPlayer target = sender.getServer().getPlayerList().getPlayerByName(fields[0]);
                if (target == null) return false;
                RunawayData.PlayerProfile profile = data.profile(target);
                profile.home = target.blockPosition();
                profile.hasHome = true;
                target.displayClientMessage(Component.literal("Ваша домашняя точка сохранена."), false);
                return true;
            }
            case "set_lives" -> {
                if (fields.length < 2) return false;
                ServerPlayer target = sender.getServer().getPlayerList().getPlayerByName(fields[0]);
                if (target == null || data.role(target) != Role.CHILD) return false;
                data.profile(target).lives = Math.max(1, Math.min(20, Integer.parseInt(fields[1])));
                target.displayClientMessage(Component.literal(
                        "Ваши жизни: " + data.profile(target).lives
                ), false);
                return true;
            }
            case "add_choice" -> {
                if (fields.length < 5) return false;
                Role actor = Role.fromId(fields[0]);
                if (!actor.isParent() || fields[1].isBlank()) return false;
                String rawId = fields[1].toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
                String prefix = actor.id() + "_";
                String id = rawId.startsWith(prefix) ? rawId.substring(prefix.length()) : rawId;
                if (id.isBlank()) return false;
                RunawayData.Decision decision = new RunawayData.Decision(
                        id, actor, fields[2], fields[3], fields[4]
                );
                decision.dialogues.add("Пойду " + fields[3] + ", там надо кое-что проверить.");
                data.decisions.put(actor.id() + "_" + id, decision);
                return true;
            }
            case "add_dialog" -> {
                if (fields.length < 3) return false;
                Role actor = Role.fromId(fields[0]);
                String rawId = fields[1].toLowerCase(Locale.ROOT);
                String prefix = actor.id() + "_";
                String id = rawId.startsWith(prefix) ? rawId.substring(prefix.length()) : rawId;
                String key = actor.id() + "_" + id;
                RunawayData.Decision decision = data.decisions.get(key);
                if (decision == null || fields[2].isBlank()) return false;
                decision.dialogues.add(fields[2]);
                return true;
            }
            case "add_ambient" -> {
                if (fields.length < 4) return false;
                Role actor = Role.fromId(fields[0]);
                if (!actor.isParent() || fields[3].isBlank()) return false;
                int min = Math.max(1, Math.min(3600, Integer.parseInt(fields[1])));
                int max = Math.max(min, Math.min(3600, Integer.parseInt(fields[2])));
                data.ambientLines.add(new RunawayData.AmbientLine(actor, min, max, fields[3]));
                return true;
            }
            case "set_setting" -> {
                if (fields.length < 2) return false;
                int value = Math.max(1, Math.min(3600, Integer.parseInt(fields[1])));
                switch (fields[0]) {
                    case "decision_min" -> data.settings.decisionMinSeconds = Math.min(value, data.settings.decisionMaxSeconds);
                    case "decision_max" -> data.settings.decisionMaxSeconds = Math.max(value, data.settings.decisionMinSeconds);
                    case "hearing" -> data.settings.hearingRadius = Math.min(value, 32);
                    case "sight" -> data.settings.sightRadius = Math.min(value, 64);
                    case "chase" -> data.settings.chaseSeconds = Math.min(value, 600);
                    case "lives" -> data.settings.startingLives = Math.min(value, 20);
                    case "return_delay" -> data.settings.returnDelaySeconds = Math.min(value, 120);
                    case "ambient_min" -> data.settings.ambientMinSeconds = Math.min(value, data.settings.ambientMaxSeconds);
                    case "ambient_max" -> data.settings.ambientMaxSeconds = Math.max(value, data.settings.ambientMinSeconds);
                    case "highlight" -> data.settings.highlightSeconds = Math.min(value, 30);
                    default -> { return false; }
                }
                return true;
            }
            case "select_route" -> {
                if (fields.length < 1 || fields[0].isBlank()) return false;
                data.selectedRoute = fields[0].trim();
                return true;
            }
            case "game" -> {
                if (data.running) {
                    ru.schoolboyrunaway.event.GameplayHandler.INSTANCE.stopRound(sender.getServer(), data);
                } else {
                    data.running = true;
                    data.setDirty();
                }
                sender.displayClientMessage(Component.literal(
                        data.running ? "Раунд Schoolboy Runaway запущен." : "Раунд Schoolboy Runaway остановлен."
                ), false);
                return false;
            }
            case "give" -> {
                if (fields.length < 2) return false;
                ServerPlayer target = sender.getServer().getPlayerList().getPlayerByName(fields[0]);
                if (target == null) return false;
                net.minecraft.world.item.Item item = switch (fields[1]) {
                    case "editor" -> ru.schoolboyrunaway.registry.ModItems.EDITOR_WAND.get();
                    case "route" -> ru.schoolboyrunaway.registry.ModItems.ROUTE_WAND.get();
                    default -> null;
                };
                if (item == null) return false;
                target.getInventory().add(new net.minecraft.world.item.ItemStack(item));
                return true;
            }
            default -> {
                return false;
            }
        }
    }
}
