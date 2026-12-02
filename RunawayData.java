package ru.schoolboyrunaway.world;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import ru.schoolboyrunaway.content.DefaultContent;

public final class RunawayData extends SavedData {
    private static final String DATA_NAME = "schoolboy_runaway";

    public final Map<UUID, PlayerProfile> players = new LinkedHashMap<>();
    public final Map<String, Decision> decisions = new LinkedHashMap<>();
    public final List<AmbientLine> ambientLines = new ArrayList<>();
    public final Map<String, List<BlockPos>> routes = new LinkedHashMap<>();
    public Settings settings = new Settings();
    public boolean running;
    public String selectedRoute = "father_toilet";
    public String bellRoute = "";
    public BlockPos bellPos;

    public RunawayData() {
        DefaultContent.seed(this);
    }

    public static RunawayData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(RunawayData::load, RunawayData::new, DATA_NAME);
    }

    public PlayerProfile profile(ServerPlayer player) {
        return players.computeIfAbsent(player.getUUID(), ignored -> new PlayerProfile());
    }

    public Role role(ServerPlayer player) {
        return profile(player).role;
    }

    public void setRole(ServerPlayer player, Role role) {
        PlayerProfile profile = profile(player);
        boolean wasChild = profile.role == Role.CHILD;
        profile.role = role;
        if (role == Role.CHILD && !wasChild) {
            profile.lives = settings.startingLives;
        }
        setDirty();
    }

    public List<Decision> decisionsFor(Role role) {
        return decisions.values().stream().filter(decision -> decision.actor == role).toList();
    }

    public static RunawayData load(CompoundTag tag) {
        RunawayData data = new RunawayData();
        data.players.clear();
        data.decisions.clear();
        data.ambientLines.clear();
        data.routes.clear();

        ListTag playerTags = tag.getList("players", Tag.TAG_COMPOUND);
        for (Tag raw : playerTags) {
            CompoundTag item = (CompoundTag) raw;
            try {
                PlayerProfile profile = new PlayerProfile();
                profile.role = Role.fromId(item.getString("role"));
                profile.lives = Math.max(0, item.getInt("lives"));
                profile.hasHome = item.getBoolean("hasHome");
                if (profile.hasHome) {
                    profile.home = BlockPos.of(item.getLong("home"));
                }
                data.players.put(UUID.fromString(item.getString("uuid")), profile);
            } catch (IllegalArgumentException ignored) {
                // Ignore an invalid record rather than preventing the world from loading.
            }
        }

        data.settings = Settings.load(tag.getCompound("settings"));
        data.running = tag.getBoolean("running");
        data.selectedRoute = tag.contains("selectedRoute") ? tag.getString("selectedRoute") : "father_toilet";
        data.bellRoute = tag.getString("bellRoute");
        if (tag.contains("bellPos")) {
            data.bellPos = BlockPos.of(tag.getLong("bellPos"));
        }

        ListTag decisionTags = tag.getList("decisions", Tag.TAG_COMPOUND);
        for (Tag raw : decisionTags) {
            Decision decision = Decision.load((CompoundTag) raw);
            data.decisions.put(decision.id, decision);
        }
        if (data.decisions.isEmpty()) {
            DefaultContent.seedDecisions(data);
        }

        ListTag ambientTags = tag.getList("ambient", Tag.TAG_COMPOUND);
        for (Tag raw : ambientTags) {
            data.ambientLines.add(AmbientLine.load((CompoundTag) raw));
        }
        if (data.ambientLines.isEmpty()) {
            DefaultContent.seedAmbient(data);
        }

        ListTag routeTags = tag.getList("routes", Tag.TAG_COMPOUND);
        for (Tag raw : routeTags) {
            CompoundTag routeTag = (CompoundTag) raw;
            List<BlockPos> points = new ArrayList<>();
            ListTag pointTags = routeTag.getList("points", Tag.TAG_LONG);
            for (Tag point : pointTags) {
                points.add(BlockPos.of(((net.minecraft.nbt.LongTag) point).getAsLong()));
            }
            data.routes.put(routeTag.getString("key"), points);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag playerTags = new ListTag();
        players.forEach((uuid, profile) -> {
            CompoundTag item = new CompoundTag();
            item.putString("uuid", uuid.toString());
            item.putString("role", profile.role.id());
            item.putInt("lives", profile.lives);
            item.putBoolean("hasHome", profile.hasHome);
            if (profile.hasHome) {
                item.putLong("home", profile.home.asLong());
            }
            playerTags.add(item);
        });
        tag.put("players", playerTags);
        tag.put("settings", settings.save());
        tag.putBoolean("running", running);
        tag.putString("selectedRoute", selectedRoute);
        tag.putString("bellRoute", bellRoute);
        if (bellPos != null) {
            tag.putLong("bellPos", bellPos.asLong());
        }

        ListTag decisionTags = new ListTag();
        decisions.values().forEach(decision -> decisionTags.add(decision.save()));
        tag.put("decisions", decisionTags);

        ListTag ambientTags = new ListTag();
        ambientLines.forEach(line -> ambientTags.add(line.save()));
        tag.put("ambient", ambientTags);

        ListTag routeTags = new ListTag();
        routes.forEach((key, points) -> {
            CompoundTag routeTag = new CompoundTag();
            routeTag.putString("key", key);
            ListTag pointTags = new ListTag();
            points.forEach(point -> pointTags.add(net.minecraft.nbt.LongTag.valueOf(point.asLong())));
            routeTag.put("points", pointTags);
            routeTags.add(routeTag);
        });
        tag.put("routes", routeTags);
        return tag;
    }

    public static final class PlayerProfile {
        public Role role = Role.NONE;
        public int lives = 3;
        public boolean hasHome;
        public BlockPos home = BlockPos.ZERO;
    }

    public static final class Decision {
        public String id;
        public Role actor;
        public String label;
        public String destination;
        public String routeKey;
        public final List<String> dialogues = new ArrayList<>();

        public Decision(String id, Role actor, String label, String destination, String routeKey) {
            this.id = id;
            this.actor = actor;
            this.label = label;
            this.destination = destination;
            this.routeKey = routeKey;
        }

        public CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("id", id);
            tag.putString("actor", actor.id());
            tag.putString("label", label);
            tag.putString("destination", destination);
            tag.putString("route", routeKey);
            ListTag lines = new ListTag();
            dialogues.forEach(line -> lines.add(net.minecraft.nbt.StringTag.valueOf(line)));
            tag.put("lines", lines);
            return tag;
        }

        public static Decision load(CompoundTag tag) {
            Decision decision = new Decision(
                    tag.getString("id"),
                    Role.fromId(tag.getString("actor")),
                    tag.getString("label"),
                    tag.getString("destination"),
                    tag.getString("route")
            );
            ListTag lines = tag.getList("lines", Tag.TAG_STRING);
            for (Tag line : lines) {
                decision.dialogues.add(line.getAsString());
            }
            return decision;
        }
    }

    public static final class AmbientLine {
        public Role actor;
        public int minSeconds;
        public int maxSeconds;
        public String text;

        public AmbientLine(Role actor, int minSeconds, int maxSeconds, String text) {
            this.actor = actor;
            this.minSeconds = minSeconds;
            this.maxSeconds = maxSeconds;
            this.text = text;
        }

        public CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("actor", actor.id());
            tag.putInt("min", minSeconds);
            tag.putInt("max", maxSeconds);
            tag.putString("text", text);
            return tag;
        }

        public static AmbientLine load(CompoundTag tag) {
            return new AmbientLine(
                    Role.fromId(tag.getString("actor")),
                    Math.max(1, tag.getInt("min")),
                    Math.max(1, tag.getInt("max")),
                    tag.getString("text")
            );
        }
    }

    public static final class Settings {
        public int decisionMinSeconds = 30;
        public int decisionMaxSeconds = 45;
        public int hearingRadius = 3;
        public int sightRadius = 12;
        public int chaseSeconds = 45;
        public int startingLives = 3;
        public int returnDelaySeconds = 10;
        public int ambientMinSeconds = 12;
        public int ambientMaxSeconds = 30;
        public int highlightSeconds = 5;

        public CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putInt("decisionMin", decisionMinSeconds);
            tag.putInt("decisionMax", decisionMaxSeconds);
            tag.putInt("hearingRadius", hearingRadius);
            tag.putInt("sightRadius", sightRadius);
            tag.putInt("chaseSeconds", chaseSeconds);
            tag.putInt("startingLives", startingLives);
            tag.putInt("returnDelay", returnDelaySeconds);
            tag.putInt("ambientMin", ambientMinSeconds);
            tag.putInt("ambientMax", ambientMaxSeconds);
            tag.putInt("highlightSeconds", highlightSeconds);
            return tag;
        }

        public static Settings load(CompoundTag tag) {
            Settings settings = new Settings();
            if (tag.isEmpty()) {
                return settings;
            }
            settings.decisionMinSeconds = clamp(tag.getInt("decisionMin"), 5, 3600);
            settings.decisionMaxSeconds = clamp(tag.getInt("decisionMax"), settings.decisionMinSeconds, 3600);
            settings.hearingRadius = clamp(tag.getInt("hearingRadius"), 1, 32);
            settings.sightRadius = clamp(tag.getInt("sightRadius"), 2, 64);
            settings.chaseSeconds = clamp(tag.getInt("chaseSeconds"), 5, 600);
            settings.startingLives = clamp(tag.getInt("startingLives"), 1, 20);
            settings.returnDelaySeconds = clamp(tag.getInt("returnDelay"), 1, 120);
            settings.ambientMinSeconds = clamp(tag.getInt("ambientMin"), 1, 3600);
            settings.ambientMaxSeconds = clamp(tag.getInt("ambientMax"), settings.ambientMinSeconds, 3600);
            settings.highlightSeconds = clamp(tag.getInt("highlightSeconds"), 1, 30);
            return settings;
        }

        private static int clamp(int value, int min, int max) {
            return Math.max(min, Math.min(max, value));
        }
    }
}
