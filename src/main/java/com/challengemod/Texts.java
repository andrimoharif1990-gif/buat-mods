package com.challengemod;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

final class Texts {
    private Texts() {}

    static MutableComponent txt(String s, ChatFormatting... styles) {
        return Component.literal(s).withStyle(styles);
    }

    /** Format waktu m:ss seperti fmt() di main.js. */
    static String clock(int seconds) {
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }
}
