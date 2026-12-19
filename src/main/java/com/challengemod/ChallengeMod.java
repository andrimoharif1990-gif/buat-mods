package com.challengemod;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;

@Mod(ChallengeMod.MODID)
public final class ChallengeMod {
    public static final String MODID = "challengemod";

    public ChallengeMod() {
        MinecraftForge.EVENT_BUS.register(ChallengeManager.INSTANCE);
    }
}
