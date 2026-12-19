package com.challengemod;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.LevelAccessor;

/** Satu tantangan. Setara dengan objek di array C pada main.js. */
final class Challenge {
    enum Type { PATTERN, PLACE, BREAK, KILL }

    enum Kind { UP, SIDE, DOWN, LINE, CIRCLE, STAIRS, DIAG, NONE }

    /** Konteks pencocokan: id blok/entitas, serta level dan posisi bila ada. */
    record Context(ResourceLocation id, LevelAccessor level, BlockPos pos) {}

    @FunctionalInterface
    interface Matcher {
        boolean test(Context ctx);
    }

    final String text;
    final Type type;
    final Kind kind;
    final int count;
    final Matcher matcher; // null = semua aksi dihitung

    Challenge(String text, Type type, Kind kind, int count, Matcher matcher) {
        this.text = text;
        this.type = type;
        this.kind = kind;
        this.count = count;
        this.matcher = matcher;
    }
}
