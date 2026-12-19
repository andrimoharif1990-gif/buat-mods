package com.challengemod;

import net.minecraft.core.BlockPos;

/** Progres satu pemain pada tantangan aktif. Setara dengan freshP() di main.js. */
final class Progress {
    boolean done;
    int n;
    BlockPos last;
    int streak;
    String dir;
    int turns;
    int rises;
    int horiz;
}
