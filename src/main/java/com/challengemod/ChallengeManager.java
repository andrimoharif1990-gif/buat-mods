package com.challengemod;

import com.challengemod.Challenge.Context;
import com.challengemod.Challenge.Type;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static com.challengemod.Texts.clock;
import static com.challengemod.Texts.txt;

/**
 * Port dari scripts/main.js (Bedrock). Mengatur siklus: idle -> (elect) -> roll -> choose -> wait -> spin -> active -> result.
 * Timer dihitung dalam tick server, sama seperti runTimeout / runInterval di Bedrock.
 */
public final class ChallengeManager {
    public static final ChallengeManager INSTANCE = new ChallengeManager();

    private static final Random RNG = new Random();
    private static final List<Challenge> CHALLENGES = Challenges.ALL;

    private enum Phase { IDLE, ELECT, ROLL, CHOOSE, WAIT, SPIN, ACTIVE, RESULT }

    private record Task(long due, long seq, Runnable action) {}

    private MinecraftServer server;
    private long now;
    private long seq;
    private final PriorityQueue<Task> tasks = new PriorityQueue<>(
            Comparator.comparingLong(Task::due).thenComparingLong(Task::seq));

    private Phase phase = Phase.IDLE;
    private Challenge forced;      // tantangan pilihan Chairman
    private String chairmanName;
    private UUID chairmanId;
    private int choiceToken;
    private Challenge current;
    private int timeLeft = 60;
    private Map<UUID, Progress> progress = new HashMap<>();
    private final Set<UUID> lostSet = new HashSet<>();

    private ChallengeManager() {}

    // ===================== EVENT FORGE =====================

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent e) {
        server = e.getServer();
        reset();
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent e) {
        server = null;
        reset();
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END && server != null) {
            tick();
        }
    }

    @SubscribeEvent
    public void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer sp) || e.isCanceled()) return;
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(e.getState().getBlock());
        onEvt(Type.BREAK, sp, new Context(id, e.getLevel(), e.getPos()));
    }

    @SubscribeEvent
    public void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp) || e.isCanceled()) return;
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(e.getPlacedBlock().getBlock());
        BlockPos pos = e.getPos();
        onEvt(Type.PLACE, sp, new Context(id, e.getLevel(), pos));

        if (phase == Phase.ACTIVE && current != null && current.type == Type.PATTERN) {
            Progress p = progressOf(sp);
            if (!p.done) PatternTracker.track(current.kind, current.count, p, pos);
        }
    }

    @SubscribeEvent
    public void onDeath(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer killer)) return;
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(e.getEntity().getType());
        onEvt(Type.KILL, killer, new Context(id, null, null));
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        UUID id = sp.getUUID();
        later(40, () -> {
            ServerPlayer p = find(id);
            if (p != null) {
                p.sendSystemMessage(txt("[Tantangan Acak] ", ChatFormatting.GOLD)
                        .append(txt("Selesaikan tantangan dalam 1 menit atau kamu mati!", ChatFormatting.WHITE)));
            }
        });
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        UUID id = sp.getUUID();
        if (lostSet.remove(id)) {
            later(10, () -> {
                ServerPlayer p = find(id);
                if (p != null) {
                    title(p, txt("Kekalahan", ChatFormatting.RED),
                            txt("Kamu gagal menyelesaikan tantangan", ChatFormatting.GRAY));
                }
            });
        }
    }

    @SubscribeEvent
    public void onContainerClose(PlayerContainerEvent.Close e) {
        // Jika Chairman menutup menu tanpa memilih, buka lagi setelah 1 detik (sama dengan retry di askForm).
        if (e.getContainer() instanceof ChairmanMenu menu && phase == Phase.CHOOSE && menu.token == choiceToken) {
            later(20, () -> openForm(menu.chairman, menu.token));
        }
    }

    // ===================== SCHEDULER & TICK =====================

    private void later(int delay, Runnable action) {
        tasks.add(new Task(now + Math.max(1, delay), ++seq, action));
    }

    private void tick() {
        now++;
        while (!tasks.isEmpty() && tasks.peek().due() <= now) {
            tasks.poll().action().run();
        }
        if (now % 5 == 0) checkCompletion();   // setara runInterval(..., 5)
        if (now % 20 == 0) mainLoop();         // setara runInterval(..., 20), ~1 detik
    }

    private void reset() {
        tasks.clear();
        phase = Phase.IDLE;
        forced = null;
        chairmanName = null;
        chairmanId = null;
        choiceToken++;
        current = null;
        timeLeft = 60;
        progress.clear();
        lostSet.clear();
    }

    // ===================== SIKLUS =====================

    private void startCycle() {
        current = null;
        progress = new HashMap<>();
        forced = null;
        chairmanName = null;
        chairmanId = null;
        choiceToken++;
        // 50% kemungkinan ada pemilihan Chairman (hanya jika pemain 2 atau lebih)
        if (players().size() >= 2 && RNG.nextDouble() < 0.5) {
            phase = Phase.ELECT;
            timeLeft = 30;
        } else {
            phase = Phase.WAIT;
            timeLeft = 60;
        }
    }

    private void rollChairman() {
        phase = Phase.ROLL;
        List<ServerPlayer> list = players();
        ServerPlayer win = list.get(RNG.nextInt(list.size()));
        rollStep(2, win.getUUID(), win.getGameProfile().getName());
    }

    private void rollStep(int d, UUID winId, String winName) {
        boolean last = d > 12;
        List<ServerPlayer> cur = players();
        String name = winName;
        if (!last && !cur.isEmpty()) {
            name = cur.get(RNG.nextInt(cur.size())).getGameProfile().getName();
        }
        for (ServerPlayer pl : cur) {
            actionBar(pl, last
                    ? txt("Chairman: " + name, ChatFormatting.GREEN, ChatFormatting.BOLD)
                    : txt("* " + name + " *", ChatFormatting.AQUA));
            sound(pl, last ? SoundEvents.PLAYER_LEVELUP : SoundEvents.NOTE_BLOCK_HAT);
        }
        if (last) {
            later(30, () -> chooseChallenge(winId, winName));
            return;
        }
        int nd = d + 1;
        later(nd, () -> rollStep(nd, winId, winName));
    }

    private void chooseChallenge(UUID id, String name) {
        ServerPlayer pl = find(id);
        if (pl == null) {
            phase = Phase.WAIT;
            timeLeft = 60;
            return;
        }
        chairmanName = name;
        chairmanId = id;
        phase = Phase.CHOOSE;
        timeLeft = 45;
        int token = ++choiceToken;
        title(pl, txt("Kamu Chairman!", ChatFormatting.GOLD), txt("Pilih tantangan berikutnya", ChatFormatting.WHITE));
        later(20, () -> openForm(id, token));
    }

    private void openForm(UUID id, int token) {
        if (phase != Phase.CHOOSE || token != choiceToken) return;
        ServerPlayer pl = find(id);
        if (pl == null) return;
        pl.openMenu(new SimpleMenuProvider(
                (wid, inv, p) -> new ChairmanMenu(wid, inv, this, id, token),
                txt("Pilih Tantangan", ChatFormatting.DARK_PURPLE)));
    }

    /** Dipanggil ChairmanMenu saat Chairman mengklik tantangan. */
    void onChairmanPick(ServerPlayer sp, int index) {
        if (phase != Phase.CHOOSE || !sp.getUUID().equals(chairmanId)) return;
        forced = CHALLENGES.get(index);
        phase = Phase.WAIT;
        timeLeft = 60;
        choiceToken++;
        sp.closeContainer();

        Component msg = txt("[Chairman] ", ChatFormatting.GOLD)
                .append(txt(chairmanName + " ", ChatFormatting.WHITE))
                .append(txt("sudah memilih tantangan berikutnya!", ChatFormatting.GRAY));
        for (ServerPlayer p : players()) {
            p.sendSystemMessage(msg);
        }
    }

    private void spin() {
        phase = Phase.SPIN;
        Challenge fin = forced != null ? forced : randomChallenge();
        spinStep(2, fin);
    }

    private void spinStep(int d, Challenge fin) {
        boolean last = d > 12;
        String name = last ? fin.text : randomChallenge().text;
        for (ServerPlayer pl : players()) {
            actionBar(pl, last
                    ? txt(">> " + name + " <<", ChatFormatting.GREEN, ChatFormatting.BOLD)
                    : txt("* " + name + " *", ChatFormatting.AQUA));
            sound(pl, last ? SoundEvents.PLAYER_LEVELUP : SoundEvents.NOTE_BLOCK_HAT);
        }
        if (last) {
            later(30, () -> beginChallenge(fin));
            return;
        }
        int nd = d + 1;
        later(nd, () -> spinStep(nd, fin));
    }

    private void beginChallenge(Challenge ch) {
        current = ch;
        phase = Phase.ACTIVE;
        timeLeft = 60;
        progress = new HashMap<>();
        String sub = ch.text + (forced != null && chairmanName != null ? " (pilihan " + chairmanName + ")" : "");
        for (ServerPlayer pl : players()) {
            progressOf(pl);
            title(pl, txt("Tantangan!", ChatFormatting.GOLD), txt(sub, ChatFormatting.WHITE));
        }
    }

    private void endChallenge() {
        phase = Phase.RESULT;
        for (ServerPlayer pl : players()) {
            if (progressOf(pl).done) continue;
            title(pl, txt("Kekalahan", ChatFormatting.RED), txt(current.text, ChatFormatting.GRAY));
            lostSet.add(pl.getUUID());
            pl.kill();
        }
        later(100, this::startCycle);
    }

    private void checkCompletion() {
        if (phase != Phase.ACTIVE || current == null) return;
        boolean allDone = true;
        for (ServerPlayer pl : players()) {
            Progress p = progressOf(pl);
            if (p.done) continue;
            if (p.n >= current.count) {
                p.done = true;
                title(pl, txt("Kemenangan", ChatFormatting.GREEN), txt(current.text, ChatFormatting.WHITE));
                sound(pl, SoundEvents.PLAYER_LEVELUP);
            } else {
                allDone = false;
            }
        }
        if (allDone && !players().isEmpty()) {
            phase = Phase.RESULT;
            later(100, this::startCycle);
        }
    }

    /** Dipanggil tiap 20 tick, sama seperti loop utama di main.js. */
    private void mainLoop() {
        if (phase == Phase.IDLE) {
            if (!players().isEmpty()) startCycle();
        } else if (phase == Phase.ELECT) {
            if (players().size() < 2) {
                phase = Phase.WAIT;
                timeLeft = 60;
                return;
            }
            broadcast(txt("Electing the Chairman ... ", ChatFormatting.GOLD)
                    .append(txt("(" + timeLeft + " detik)", ChatFormatting.WHITE)));
            if (timeLeft <= 0) {
                rollChairman();
                return;
            }
            timeLeft--;
        } else if (phase == Phase.CHOOSE) {
            ServerPlayer chair = chairmanId == null ? null : find(chairmanId);
            if (chair == null || timeLeft <= 0) {
                // Chairman keluar atau kelamaan: pakai tantangan acak
                choiceToken++;
                forced = null;
                chairmanName = null;
                chairmanId = null;
                phase = Phase.WAIT;
                timeLeft = 60;
                return;
            }
            for (ServerPlayer pl : players()) {
                if (pl.getUUID().equals(chairmanId)) {
                    actionBar(pl, txt("Pilih tantangan di menu! (" + timeLeft + " detik)", ChatFormatting.GREEN));
                } else {
                    actionBar(pl, txt("Chairman " + chairmanName + " sedang memilih tantangan... (" + timeLeft + " detik)",
                            ChatFormatting.YELLOW));
                }
            }
            timeLeft--;
        } else if (phase == Phase.WAIT) {
            broadcast(txt("Tantangan Selanjutnya Dalam " + clock(timeLeft), ChatFormatting.YELLOW));
            if (timeLeft <= 0) {
                spin();
                return;
            }
            timeLeft--;
        } else if (phase == Phase.ACTIVE && current != null) {
            for (ServerPlayer pl : players()) {
                Progress p = progressOf(pl);
                if (p.done) {
                    actionBar(pl, txt("Kemenangan! ", ChatFormatting.GREEN, ChatFormatting.BOLD)
                            .append(txt("Tunggu tantangan berikutnya...", ChatFormatting.GRAY)));
                } else {
                    String prog = current.count > 1 ? " | " + Math.min(p.n, current.count) + "/" + current.count : "";
                    actionBar(pl, txt(current.text + prog + " | " + clock(timeLeft), ChatFormatting.YELLOW));
                }
            }
            if (timeLeft <= 0) {
                endChallenge();
                return;
            }
            timeLeft--;
        }
    }

    // ===================== HELPER =====================

    private void onEvt(Type type, ServerPlayer pl, Context ctx) {
        if (phase != Phase.ACTIVE || current == null || current.type != type) return;
        Progress p = progressOf(pl);
        if (p.done) return;
        if (current.matcher == null || current.matcher.test(ctx)) p.n++;
    }

    private Progress progressOf(ServerPlayer pl) {
        return progress.computeIfAbsent(pl.getUUID(), k -> new Progress());
    }

    private Challenge randomChallenge() {
        return CHALLENGES.get(RNG.nextInt(CHALLENGES.size()));
    }

    private List<ServerPlayer> players() {
        return server == null ? List.of() : server.getPlayerList().getPlayers();
    }

    private ServerPlayer find(UUID id) {
        return server == null ? null : server.getPlayerList().getPlayer(id);
    }

    private void broadcast(Component c) {
        for (ServerPlayer pl : players()) actionBar(pl, c);
    }

    private static void actionBar(ServerPlayer pl, Component c) {
        pl.displayClientMessage(c, true);
    }

    private static void title(ServerPlayer pl, Component main, Component sub) {
        pl.connection.send(new ClientboundSetTitlesAnimationPacket(5, 70, 15));
        pl.connection.send(new ClientboundSetSubtitleTextPacket(sub));
        pl.connection.send(new ClientboundSetTitleTextPacket(main));
    }

    private static void sound(ServerPlayer pl, SoundEvent s) {
        pl.level.playSound(null, pl.getX(), pl.getY(), pl.getZ(), s, SoundSource.PLAYERS, 1.0F, 1.0F);
    }
}
