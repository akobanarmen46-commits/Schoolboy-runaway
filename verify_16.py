#!/usr/bin/env python3
"""Run exactly 16 source-level requirement checks for the first mod build."""

from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
FILES = {
    "metadata": ROOT / "gradle.properties",
    "main": ROOT / "src/main/java/ru/schoolboyrunaway/SchoolboyRunawayMod.java",
    "role": ROOT / "src/main/java/ru/schoolboyrunaway/world/Role.java",
    "data": ROOT / "src/main/java/ru/schoolboyrunaway/world/RunawayData.java",
    "defaults": ROOT / "src/main/java/ru/schoolboyrunaway/content/DefaultContent.java",
    "commands": ROOT / "src/main/java/ru/schoolboyrunaway/command/RunawayCommands.java",
    "screen": ROOT / "src/main/java/ru/schoolboyrunaway/client/RunawayScreen.java",
    "editor_wand": ROOT / "src/main/java/ru/schoolboyrunaway/item/EditorWandItem.java",
    "route_wand": ROOT / "src/main/java/ru/schoolboyrunaway/item/RouteWandItem.java",
    "gameplay": ROOT / "src/main/java/ru/schoolboyrunaway/event/GameplayHandler.java",
    "packet": ROOT / "src/main/java/ru/schoolboyrunaway/network/EditorActionPacket.java",
}


def text(name: str) -> str:
    path = FILES[name]
    if not path.exists():
        raise AssertionError(f"missing source: {path.relative_to(ROOT)}")
    return path.read_text(encoding="utf-8")


def check_version_and_registry() -> None:
    assert "minecraft_version=1.20.1" in text("metadata")
    assert "forge_version=47.2.0" in text("metadata")
    assert 'MOD_ID = "schoolboyrunaway"' in text("main")


def check_role_model() -> None:
    source = text("role")
    for role in ("FATHER", "MOTHER", "GRANDFATHER", "CHILD", "NONE"):
        assert re.search(rf"\b{role}\(", source), role
    assert "public boolean isParent()" in source


def check_default_choices_for_role(role: str) -> None:
    source = text("defaults")
    found = len(re.findall(rf"add\(data, Role\.{role},", source))
    assert found == 5, f"{role}: expected five default actions, found {found}"


def check_each_action_has_dialogues() -> None:
    source = text("defaults")
    calls = re.findall(r"add\(data, Role\.[A-Z]+,.*?\);", source, re.S)
    assert len(calls) == 15, f"expected 15 default role/action pairs, found {len(calls)}"
    for call in calls:
        # Each seed call has at least five quoted dialogue strings after its route key.
        quoted = re.findall(r'"((?:[^"\\]|\\.)*)"', call)
        assert len(quoted) >= 9, f"base action does not have five phrases: {call[:90]}"


def check_football_ambient_line() -> None:
    assert "Ну бей, бей!" in text("defaults")


def check_world_persistence() -> None:
    source = text("data")
    assert "computeIfAbsent" in source
    assert 'tag.put("players", playerTags)' in source
    assert 'tag.put("routes", routeTags)' in source
    assert 'tag.put("settings", settings.save())' in source


def check_role_and_home_commands() -> None:
    source = text("commands")
    assert 'Commands.literal("role")' in source
    assert 'Commands.literal("sethome")' in source
    assert 'Commands.literal("lives")' in source


def check_editor_is_operator_only() -> None:
    assert ".requires(source -> source.hasPermission(2))" in text("commands")
    assert "sender.hasPermissions(2)" in text("packet")


def check_editor_pages_exist() -> None:
    source = text("screen")
    for page in ("ROLES", "CHOICES", "DIALOGUES", "AMBIENT", "INTERACTION", "ROUTES"):
        assert page in source
    assert "new EditorActionPacket(action, payload)" in source


def check_editor_and_route_tools() -> None:
    assert "new OpenEditorPacket()" in text("editor_wand")
    route_source = text("route_wand")
    assert "player.isShiftKeyDown()" in route_source
    assert "data.bellRoute = data.selectedRoute" in route_source
    assert "computeIfAbsent(data.selectedRoute" in route_source


def check_dialogue_creation() -> None:
    source = text("packet")
    assert 'case "add_dialog"' in source
    assert "decision.dialogues.add(fields[2])" in source
    assert 'case "add_choice"' in source


def check_random_intervals() -> None:
    data_source = text("data")
    defaults = text("defaults")
    assert "decisionMinSeconds = 30" in data_source
    assert "decisionMaxSeconds = 45" in data_source
    assert "randomSeconds(data.settings.decisionMinSeconds, data.settings.decisionMaxSeconds)" in text("gameplay")
    assert "tickParents(server, data)" in text("gameplay")
    assert "ambientTimers" in text("gameplay")
    assert "new RunawayData.AmbientLine" in defaults


def check_non_sneaking_hearing_radius() -> None:
    source = text("gameplay")
    assert "data.settings.hearingRadius * data.settings.hearingRadius" in source
    assert "if (child.isShiftKeyDown())" in source
    assert "Что это за шум?" in source


def check_direct_sight_and_wall_blocking() -> None:
    source = text("gameplay")
    assert "ProjectileUtil.getEntityHitResult" in source
    assert "ClipContext.Block.COLLIDER" in source
    assert "data.settings.sightRadius" in source


def check_chase_glow_and_fallback() -> None:
    source = text("gameplay")
    assert "data.settings.highlightSeconds * 20" in source
    assert "data.settings.chaseSeconds * 20L" in source
    assert "Погоня окончена" in source


def check_individual_lives_and_spectator() -> None:
    source = text("gameplay")
    assert "profile.lives = Math.max(0, profile.lives - 1)" in source
    assert "child.setGameMode(GameType.SPECTATOR)" in source
    assert "data.profile(child)" in source


CHECKS = [
    ("Minecraft 1.20.1 and Forge 47.2.0 metadata", check_version_and_registry),
    ("parent and child role model", check_role_model),
    ("five default choices for father", lambda: check_default_choices_for_role("FATHER")),
    ("five default choices for mother", lambda: check_default_choices_for_role("MOTHER")),
    ("five default choices for grandfather", lambda: check_default_choices_for_role("GRANDFATHER")),
    ("five dialogue lines on every seeded choice", check_each_action_has_dialogues),
    ("random football line is included", check_football_ambient_line),
    ("world data saves roles, routes, and settings", check_world_persistence),
    ("commands assign roles, homes, and lives", check_role_and_home_commands),
    ("editor changes require operator permission", check_editor_is_operator_only),
    ("editor includes every requested page", check_editor_pages_exist),
    ("editor wand and route wand actions", check_editor_and_route_tools),
    ("custom choice and dialogue creation", check_dialogue_creation),
    ("parent choice and ambient intervals", check_random_intervals),
    ("hearing radius ignores sneaking children", check_non_sneaking_hearing_radius),
    ("line-of-sight chase, catch, and individual lives", lambda: (
        check_direct_sight_and_wall_blocking(),
        check_chase_glow_and_fallback(),
        check_individual_lives_and_spectator(),
    )),
]


def main() -> int:
    failures = []
    for index, (description, function) in enumerate(CHECKS, start=1):
        try:
            function()
            print(f"CHECK {index:02d}/16 PASS — {description}")
        except Exception as error:  # Report all failures in one run.
            failures.append((index, description, error))
            print(f"CHECK {index:02d}/16 FAIL — {description}: {error}")
    print(f"\nResult: {len(CHECKS) - len(failures)}/16 passed.")
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
