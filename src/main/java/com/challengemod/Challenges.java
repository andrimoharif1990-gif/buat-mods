package com.challengemod;

import com.challengemod.Challenge.Kind;
import com.challengemod.Challenge.Matcher;
import com.challengemod.Challenge.Type;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/** Daftar 120 tantangan, urutannya sama dengan main.js (BUILD 1-40, MINING 41-80, KILL 81-120). */
final class Challenges {
    private static final String MC = "minecraft";

    // ---------- Matcher ----------
    private static Matcher pred(Predicate<String> p) {
        return c -> c.id() != null && MC.equals(c.id().getNamespace()) && p.test(c.id().getPath());
    }

    static Matcher is(String... paths) {
        Set<String> set = Set.of(paths);
        return pred(set::contains);
    }

    static Matcher has(String part) {
        return pred(p -> p.contains(part));
    }

    private static final Matcher DIRT = is("dirt", "grass_block", "coarse_dirt");
    private static final Matcher SAND = is("sand", "red_sand");
    private static final Matcher WOOL = pred(p -> p.endsWith("_wool"));
    private static final Matcher WOOD = pred(p -> p.endsWith("_log") || p.endsWith("_wood") || p.contains("stripped_"));
    private static final Matcher GLASS = pred(p -> p.contains("glass") && !p.contains("pane"));

    private static final Matcher AIR_BELOW = c -> c.level().getBlockState(c.pos().below()).isAir();

    private static final Matcher NEAR_WATER = c -> {
        for (Direction d : Direction.values()) {
            if (c.level().getFluidState(c.pos().relative(d)).is(FluidTags.WATER)) return true;
        }
        return false;
    };

    // ---------- Daftar ----------
    static final List<Challenge> ALL = build();

    private Challenges() {}

    private static List<Challenge> build() {
        List<Challenge> c = new ArrayList<>();

        // --- BUILD 1-40 ---
        pattern(c, Kind.UP, "ke atas", 5, 10, 15, 20);
        pattern(c, Kind.SIDE, "ke samping", 5, 10, 15, 20);
        pattern(c, Kind.DOWN, "ke bawah", 5, 10);
        pattern(c, Kind.LINE, "lurus", 5, 10, 15, 20);
        pattern(c, Kind.CIRCLE, "melingkar", 5, 10);
        pattern(c, Kind.STAIRS, "bertingkat", 5, 10, 15, 20);
        pattern(c, Kind.DIAG, "diagonal", 5, 10, 15, 20);
        placeOf(c, "di udara", AIR_BELOW, 5, 10, 15, 20);
        placeOf(c, "di air", NEAR_WATER, 5, 10, 15, 20);
        placeOf(c, "dari Stone", is("stone"), 5);
        placeOf(c, "dari Dirt", DIRT, 10);
        placeOf(c, "dari Wood", WOOD, 5);
        placeOf(c, "dari Glass", GLASS, 10);
        placeOf(c, "dari Cobblestone", is("cobblestone"), 5);
        placeOf(c, "dari Sand", SAND, 10);
        placeOf(c, "dari Wool", WOOL, 5);
        placeOf(c, "dari Planks", has("planks"), 10);

        // --- MINING 41-80 ---
        breakOf(c, "Dirt", DIRT, 5, 10, 20);
        breakOf(c, "Stone", is("stone"), 5, 10, 20);
        breakOf(c, "Cobblestone", is("cobblestone"), 5, 10, 20);
        breakOf(c, "Sand", SAND, 5, 10, 20);
        breakOf(c, "Gravel", is("gravel"), 5, 10);
        breakOf(c, "Coal Ore", is("coal_ore", "deepslate_coal_ore"), 5, 10);
        breakOf(c, "Iron Ore", is("iron_ore", "deepslate_iron_ore"), 5);
        breakOf(c, "Gold Ore", is("gold_ore", "deepslate_gold_ore", "nether_gold_ore"), 3);
        breakOf(c, "Copper Ore", is("copper_ore", "deepslate_copper_ore"), 3);
        breakOf(c, "Diamond Ore", is("diamond_ore", "deepslate_diamond_ore"), 1);
        breakOf(c, "Oak Log", is("oak_log"), 5);
        breakOf(c, "Birch Log", is("birch_log"), 5);
        breakOf(c, "Spruce Log", is("spruce_log"), 5);
        breakOf(c, "Jungle Log", is("jungle_log"), 5);
        breakOf(c, "Acacia Log", is("acacia_log"), 5);
        breakOf(c, "Dark Oak Log", is("dark_oak_log"), 5);
        breakOf(c, "Leaves", has("leaves"), 5, 10);
        breakOf(c, "Glass", GLASS, 5, 10);
        breakOf(c, "Bricks", is("bricks"), 5);
        breakOf(c, "Clay", is("clay"), 5);
        breakOf(c, "Deepslate", is("deepslate"), 5, 10);
        breakOf(c, "Netherrack", is("netherrack"), 5, 10);
        breakOf(c, "Ice", is("ice", "packed_ice", "blue_ice"), 5);
        breakOf(c, "Snow", is("snow_block", "snow"), 5);
        breakOf(c, "Wool", WOOL, 5);
        breakOf(c, "Moss Block", is("moss_block"), 5);

        // --- KILL 81-120 ---
        killOf(c, "Zombie", is("zombie"), 1, 2, 5);
        killOf(c, "Skeleton", is("skeleton"), 1, 2, 5);
        killOf(c, "Spider", is("spider"), 1, 2, 5);
        killOf(c, "Creeper", is("creeper"), 1, 2, 5);
        killOf(c, "Enderman", is("enderman"), 1, 2);
        killOf(c, "Witch", is("witch"), 1, 2);
        killOf(c, "Slime", is("slime"), 1, 5);
        killOf(c, "Drowned", is("drowned"), 1, 3);
        killOf(c, "Husk", is("husk"), 1, 3);
        killOf(c, "Stray", is("stray"), 1, 3);
        killOf(c, "Pillager", is("pillager"), 1, 3);
        killOf(c, "Vindicator", is("vindicator"), 1);
        killOf(c, "Phantom", is("phantom"), 1, 3);
        killOf(c, "Blaze", is("blaze"), 1, 3);
        killOf(c, "Magma Cube", is("magma_cube"), 1, 3);
        killOf(c, "Ghast", is("ghast"), 1);
        killOf(c, "Zombified Piglin", is("zombified_piglin"), 1, 3);
        killOf(c, "Cow", is("cow"), 1);
        killOf(c, "Pig", is("pig"), 1);
        killOf(c, "Chicken", is("chicken"), 1);
        killOf(c, "Sheep", is("sheep"), 1);

        return List.copyOf(c);
    }

    private static void pattern(List<Challenge> out, Kind kind, String label, int... counts) {
        for (int n : counts) {
            out.add(new Challenge("Build " + n + " Block " + label, Type.PATTERN, kind, n, null));
        }
    }

    private static void placeOf(List<Challenge> out, String label, Matcher m, int... counts) {
        for (int n : counts) {
            out.add(new Challenge("Build " + n + " Block " + label, Type.PLACE, Kind.NONE, n, m));
        }
    }

    private static void breakOf(List<Challenge> out, String name, Matcher m, int... counts) {
        for (int n : counts) {
            out.add(new Challenge("Hancurkan " + n + " " + name, Type.BREAK, Kind.NONE, n, m));
        }
    }

    private static void killOf(List<Challenge> out, String name, Matcher m, int... counts) {
        for (int n : counts) {
            out.add(new Challenge("Kill " + n + " " + name, Type.KILL, Kind.NONE, n, m));
        }
    }
}
