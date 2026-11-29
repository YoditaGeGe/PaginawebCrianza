package dev.crianza;

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.api.pokemon.egg.EggGroup;
import com.cobblemon.mod.common.api.pokemon.stats.Stats;
import com.cobblemon.mod.common.pokemon.Gender;
import com.cobblemon.mod.common.pokemon.IVs;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.Species;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class IvSummary {
    public record StatIv(String key, String shortName, int value) {}

    private static final StatIv[] ORDER = {
        stat("hp", "PS", Stats.HP),
        stat("atk", "At", Stats.ATTACK),
        stat("def", "Def", Stats.DEFENCE),
        stat("spa", "AtE", Stats.SPECIAL_ATTACK),
        stat("spd", "DefE", Stats.SPECIAL_DEFENCE),
        stat("spe", "Vel", Stats.SPEED)
    };

    private IvSummary() {}

    public static List<StatIv> read(Pokemon pokemon) {
        IVs ivs = pokemon.getIvs();
        List<StatIv> values = new ArrayList<>(ORDER.length);
        for (StatIv template : ORDER) {
            Integer raw = ivs.get(statOf(template.key));
            int value = raw == null ? 0 : raw;
            values.add(new StatIv(template.key, template.shortName, value));
        }
        return values;
    }

    public static int perfectCount(List<StatIv> ivs) {
        int count = 0;
        for (StatIv iv : ivs) {
            if (iv.value == 31) count++;
        }
        return count;
    }

    public static List<StatIv> perfect(List<StatIv> ivs) {
        List<StatIv> perfect = new ArrayList<>();
        for (StatIv iv : ivs) {
            if (iv.value == 31) perfect.add(iv);
        }
        return perfect;
    }

    public static int color(String key) {
        return switch (key) {
            case "hp" -> 0xFF54FC54;
            case "atk" -> 0xFFFC5454;
            case "def" -> 0xFFFCA800;
            case "spa" -> 0xFFFC54FC;
            case "spd" -> 0xFFFCFC54;
            default -> 0xFF54FCFC;
        };
    }

    public static String gender(Pokemon pokemon) {
        if (pokemon.getGender() == Gender.MALE) return "male";
        if (pokemon.getGender() == Gender.FEMALE) return "female";
        return null;
    }

    public static String nature(Pokemon pokemon) {
        String path = pokemon.getNature().getName().getPath();
        if (path == null || path.isBlank()) return "";
        return path.substring(0, 1).toUpperCase(Locale.ROOT) + path.substring(1);
    }

    public static String eggLabel(String api) {
        return switch (api) {
            case "monster" -> "Monstruo";
            case "water1" -> "Agua 1";
            case "water2" -> "Agua 2";
            case "water3" -> "Agua 3";
            case "bug" -> "Bicho";
            case "flying" -> "Volador";
            case "ground" -> "Campo";
            case "fairy" -> "Hada";
            case "plant" -> "Planta";
            case "humanshape" -> "Humanoide";
            case "mineral" -> "Mineral";
            case "indeterminate" -> "Amorfo";
            case "ditto" -> "Ditto";
            case "dragon" -> "Dragón";
            case "no-eggs" -> "Desconocido";
            default -> api;
        };
    }

    public static int eggColor(String api) {
        return switch (api) {
            case "monster" -> 0xFF8FD18F;
            case "water1" -> 0xFF6EC8FC;
            case "water2" -> 0xFF3A7BD5;
            case "water3" -> 0xFF7FE7E0;
            case "bug" -> 0xFFB6D36A;
            case "flying" -> 0xFFC9B7F5;
            case "ground" -> 0xFFE0B15A;
            case "fairy" -> 0xFFF7A1D0;
            case "plant" -> 0xFF63C77A;
            case "humanshape" -> 0xFFE7C39A;
            case "mineral" -> 0xFFB9C4CE;
            case "indeterminate" -> 0xFFB48CFF;
            case "ditto" -> 0xFFD58CFF;
            case "dragon" -> 0xFF7A6CFF;
            default -> 0xFFCFCFCF;
        };
    }

    public static List<String> eggGroups(Pokemon pokemon) {
        List<String> groups = new ArrayList<>();
        for (EggGroup group : resolvedEggGroups(pokemon)) {
            String api = switch (group) {
                case MONSTER -> "monster";
                case WATER_1 -> "water1";
                case WATER_2 -> "water2";
                case WATER_3 -> "water3";
                case BUG -> "bug";
                case FLYING -> "flying";
                case FIELD -> "ground";
                case FAIRY -> "fairy";
                case GRASS -> "plant";
                case HUMAN_LIKE -> "humanshape";
                case MINERAL -> "mineral";
                case AMORPHOUS -> "indeterminate";
                case DITTO -> "ditto";
                case DRAGON -> "dragon";
                case UNDISCOVERED -> "no-eggs";
            };
            if (!groups.contains(api)) groups.add(api);
        }
        if (!groups.isEmpty()) return groups;
        return EggGroupIndex.groupsFor(pokemon);
    }

    private static java.util.Set<EggGroup> resolvedEggGroups(Pokemon pokemon) {
        java.util.Set<EggGroup> groups = new java.util.LinkedHashSet<>();
        try {
            Species live = pokemon.getSpecies();
            if (live == null) return groups;
            Species registered = PokemonSpecies.INSTANCE.getByIdentifier(live.getResourceIdentifier());
            if (registered == null) {
                registered = PokemonSpecies.INSTANCE.getByPokedexNumber(
                    live.getNationalPokedexNumber(),
                    live.getResourceIdentifier().getNamespace()
                );
            }
            Species source = registered != null ? registered : live;
            if (source.getEggGroups() != null) groups.addAll(source.getEggGroups());
        } catch (Throwable ignored) {
            return groups;
        }
        return groups;
    }

    private static StatIv stat(String key, String shortName, com.cobblemon.mod.common.api.pokemon.stats.Stat ignored) {
        return new StatIv(key, shortName, 0);
    }

    private static com.cobblemon.mod.common.api.pokemon.stats.Stat statOf(String key) {
        return switch (key) {
            case "hp" -> Stats.HP;
            case "atk" -> Stats.ATTACK;
            case "def" -> Stats.DEFENCE;
            case "spa" -> Stats.SPECIAL_ATTACK;
            case "spd" -> Stats.SPECIAL_DEFENCE;
            default -> Stats.SPEED;
        };
    }
}
