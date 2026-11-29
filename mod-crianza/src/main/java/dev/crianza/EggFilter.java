package dev.crianza;

import java.util.List;

public final class EggFilter {
    public static final List<String> IDS = List.of(
        "monster", "water1", "water2", "water3", "bug", "flying", "ground",
        "fairy", "plant", "humanshape", "mineral", "indeterminate", "ditto",
        "dragon", "no-eggs"
    );

    private static String selected;
    private static boolean menuOpen;

    private EggFilter() {}

    public static String selected() {
        return selected;
    }

    public static boolean menuOpen() {
        return menuOpen;
    }

    public static void toggleMenu() {
        menuOpen = !menuOpen;
    }

    public static void choose(String id) {
        selected = id;
        menuOpen = false;
    }

    public static String buttonText() {
        return selected == null ? "Grupo: Todos" : "Grupo: " + IvSummary.eggLabel(selected);
    }
}
