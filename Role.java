package ru.schoolboyrunaway.world;

import java.util.Locale;

public enum Role {
    NONE("нет роли", false),
    FATHER("отец", true),
    MOTHER("мать", true),
    GRANDFATHER("дедушка", true),
    CHILD("ребёнок", false);

    private final String russianName;
    private final boolean parent;

    Role(String russianName, boolean parent) {
        this.russianName = russianName;
        this.parent = parent;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String russianName() {
        return russianName;
    }

    public boolean isParent() {
        return parent;
    }

    public static Role fromId(String value) {
        if (value == null) {
            return NONE;
        }
        for (Role role : values()) {
            if (role.id().equalsIgnoreCase(value) || role.russianName.equalsIgnoreCase(value)) {
                return role;
            }
        }
        return NONE;
    }
}
