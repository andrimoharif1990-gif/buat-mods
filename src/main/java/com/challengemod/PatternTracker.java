package com.challengemod;

import com.challengemod.Challenge.Kind;
import net.minecraft.core.BlockPos;

/** Port dari fungsi track() di main.js: mengecek pola susunan blok yang dipasang berurutan. */
final class PatternTracker {
    private PatternTracker() {}

    static void track(Kind kind, int n, Progress p, BlockPos loc) {
        BlockPos l = p.last;
        p.last = loc;
        if (l == null) {
            fresh(p);
            return;
        }

        int dx = loc.getX() - l.getX();
        int dy = loc.getY() - l.getY();
        int dz = loc.getZ() - l.getZ();
        int hd = Math.abs(dx) + Math.abs(dz);
        String key = dx + "," + dz;
        boolean ok;

        switch (kind) {
            case UP:
                ok = dx == 0 && dz == 0 && dy == 1;
                break;
            case DOWN:
                ok = dx == 0 && dz == 0 && dy == -1;
                break;
            case SIDE:
                ok = dy == 0 && hd == 1;
                break;
            case LINE:
                ok = dy == 0 && hd == 1 && (p.dir == null || p.dir.equals(key));
                if (ok) p.dir = key;
                break;
            case CIRCLE:
                ok = dy == 0 && hd == 1;
                if (ok) {
                    if (p.dir != null && !p.dir.equals(key)) p.turns++;
                    p.dir = key;
                }
                break;
            case STAIRS:
                ok = (dy == 1 && hd == 0) || (dy == 0 && hd == 1);
                if (ok) {
                    if (dy == 1) p.rises++;
                    else p.horiz++;
                }
                break;
            case DIAG:
                ok = dy == 0 && Math.abs(dx) == 1 && Math.abs(dz) == 1;
                break;
            default:
                ok = false;
        }

        if (!ok) {
            fresh(p);
            return;
        }

        p.streak++;
        p.n = p.streak;
        if (p.streak >= n) {
            if (kind == Kind.CIRCLE && p.turns < (n >= 10 ? 3 : 2)) p.n = n - 1;
            if (kind == Kind.STAIRS && (p.rises < n / 2 || p.horiz < n / 2)) p.n = n - 1;
        }
    }

    private static void fresh(Progress p) {
        p.streak = 1;
        p.dir = null;
        p.turns = 0;
        p.rises = 0;
        p.horiz = 0;
        p.n = 1;
    }
}
