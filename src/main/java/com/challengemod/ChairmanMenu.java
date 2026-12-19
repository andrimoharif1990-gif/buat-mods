package com.challengemod;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.UUID;

/**
 * Pengganti ActionFormData di main.js: peti 6 baris berhalaman untuk memilih tantangan.
 * Slot 0-44 = tantangan, slot 45 = halaman sebelumnya, 49 = info halaman, 53 = halaman berikutnya.
 */
final class ChairmanMenu extends AbstractContainerMenu {
    private static final int CHEST_SLOTS = 54;
    private static final int PER_PAGE = 45;
    private static final int PAGES = (Challenges.ALL.size() + PER_PAGE - 1) / PER_PAGE;
    private static final int SLOT_PREV = 45;
    private static final int SLOT_INFO = 49;
    private static final int SLOT_NEXT = 53;

    final UUID chairman;
    final int token;
    private final ChallengeManager manager;
    private final SimpleContainer box = new SimpleContainer(CHEST_SLOTS);
    private int page;

    ChairmanMenu(int id, Inventory inv, ChallengeManager manager, UUID chairman, int token) {
        super(MenuType.GENERIC_9x6, id);
        this.manager = manager;
        this.chairman = chairman;
        this.token = token;

        for (int i = 0; i < CHEST_SLOTS; i++) {
            addSlot(new Slot(box, i, 8 + (i % 9) * 18, 18 + (i / 9) * 18));
        }
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 103 + r * 18));
            }
        }
        for (int c = 0; c < 9; c++) {
            addSlot(new Slot(inv, c, 8 + c * 18, 161));
        }
        refresh();
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        // Semua klik lain diabaikan: slot pemain tidak bisa dipindah dan menu tidak bisa diambil isinya.
        if (!(player instanceof ServerPlayer sp)) return;
        if (clickType != ClickType.PICKUP || slotId < 0 || slotId >= CHEST_SLOTS) return;

        if (slotId == SLOT_PREV && page > 0) {
            page--;
            refresh();
            broadcastChanges();
            return;
        }
        if (slotId == SLOT_NEXT && page < PAGES - 1) {
            page++;
            refresh();
            broadcastChanges();
            return;
        }
        if (slotId >= PER_PAGE) return;

        int index = page * PER_PAGE + slotId;
        if (index < Challenges.ALL.size()) {
            manager.onChairmanPick(sp, index);
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    private void refresh() {
        box.clearContent();
        int start = page * PER_PAGE;
        for (int i = 0; i < PER_PAGE && start + i < Challenges.ALL.size(); i++) {
            Challenge ch = Challenges.ALL.get(start + i);
            ItemStack stack = new ItemStack(iconFor(ch));
            stack.setHoverName(Texts.txt((start + i + 1) + ". " + ch.text, ChatFormatting.AQUA));
            box.setItem(i, stack);
        }
        if (page > 0) {
            box.setItem(SLOT_PREV, named(Items.ARROW, "<< Halaman sebelumnya"));
        }
        box.setItem(SLOT_INFO, named(Items.PAPER, "Halaman " + (page + 1) + "/" + PAGES));
        if (page < PAGES - 1) {
            box.setItem(SLOT_NEXT, named(Items.ARROW, "Halaman berikutnya >>"));
        }
    }

    private static ItemStack named(Item item, String name) {
        ItemStack stack = new ItemStack(item);
        stack.setHoverName(Component.literal(name));
        return stack;
    }

    private static Item iconFor(Challenge c) {
        return switch (c.type) {
            case PATTERN -> Items.BRICKS;
            case PLACE -> Items.GRASS_BLOCK;
            case BREAK -> Items.IRON_PICKAXE;
            case KILL -> Items.IRON_SWORD;
        };
    }
}
