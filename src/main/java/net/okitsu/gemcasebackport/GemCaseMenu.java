package net.okitsu.gemcasebackport;

import java.util.List;

import javax.annotation.Nullable;

import dev.shadowsoffire.apotheosis.adventure.Adventure;
import dev.shadowsoffire.apotheosis.adventure.loot.LootCategory;
import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import dev.shadowsoffire.apotheosis.adventure.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.Gem;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemRegistry;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.SlotItemHandler;

/** Server-authoritative inventory and upgrade actions for the Gem Case screen. */
public class GemCaseMenu extends AbstractContainerMenu {

    public static final int INPUT_SLOT = 0;
    public static final int FILTER_SLOT = 1;
    public static final int FIRST_GEM_SLOT = 2;

    private final GemCaseTile tile;
    private final BlockPos pos;
    private final SimpleContainer ioInv = new SimpleContainer(2);
    private final int firstUpgradeSlot;
    private final int playerInvStart;
    private final List<DynamicHolder<LootRarity>> rarities;
    private Runnable notifier;

    @Nullable
    protected Gem selectedGem;

    public GemCaseMenu(int id, Inventory inventory, BlockPos pos) {
        super(ModContent.GEM_CASE_MENU.get(), id);
        this.pos = pos;
        this.rarities = List.copyOf(RarityRegistry.INSTANCE.getOrderedRarities());
        this.tile = inventory.player.level().getBlockEntity(pos) instanceof GemCaseTile caseTile ? caseTile : null;

        this.addSlot(new Slot(this.ioInv, INPUT_SLOT, 142, 99) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(Adventure.Items.GEM.get());
            }

            @Override
            public int getMaxStackSize() {
                return 64;
            }

            @Override
            public void setChanged() {
                super.setChanged();
                if (GemCaseMenu.this.tile != null && !GemCaseMenu.this.tile.getLevel().isClientSide && !this.getItem().isEmpty()) {
                    GemCaseMenu.this.tile.depositGem(this.getItem());
                    this.container.setItem(INPUT_SLOT, ItemStack.EMPTY);
                }
                if (!this.getItem().isEmpty() && GemCaseMenu.this.tile != null && GemCaseMenu.this.tile.getLevel().isClientSide) {
                    inventory.player.playSound(SoundEvents.AMETHYST_BLOCK_BREAK, 0.5F, 0.7F);
                    this.container.setItem(INPUT_SLOT, ItemStack.EMPTY);
                }
                GemCaseMenu.this.onContentsChanged();
            }
        });

        this.addSlot(new Slot(this.ioInv, FILTER_SLOT, 142, 18) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return !LootCategory.forItem(stack).isNone();
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public void setChanged() {
                super.setChanged();
                GemCaseMenu.this.onContentsChanged();
            }
        });

        for (int i = 0; i < this.rarities.size(); i++) {
            this.addSlot(new GemCaseSlot(this, this.rarities.get(i), 21 + i * 18, 91));
        }

        this.firstUpgradeSlot = this.slots.size();
        for (int i = 0; i < GemCaseTile.UPGRADE_MAT_SLOTS; i++) {
            final int slot = i;
            this.addSlot(new SlotItemHandler(this.tile == null ? new net.minecraftforge.items.ItemStackHandler(GemCaseTile.UPGRADE_MAT_SLOTS) : this.tile.getUpgradeMaterials(), i,
                -45 + 18 * (i % 2), 37 + 18 * (i / 2)) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return GemCaseMenu.this.isValidUpgradeMaterial(stack);
                }

                @Override
                public int getMaxStackSize() {
                    return 64;
                }

                @Override
                public void setChanged() {
                    super.setChanged();
                    GemCaseMenu.this.onContentsChanged();
                }
            });
        }

        this.playerInvStart = this.slots.size();
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 148 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(inventory, col, 8 + col * 18, 206));
        }

        if (this.tile != null) this.tile.addListener(this);
    }

    @Override
    public boolean stillValid(Player player) {
        return this.tile != null && !this.tile.isRemoved() && player.distanceToSqr(this.pos.getX() + 0.5D, this.pos.getY() + 0.5D, this.pos.getZ() + 0.5D) < 256D;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (this.tile != null) this.tile.removeListener(this);
        this.clearContainer(player, this.ioInv);
    }

    public void setNotifier(Runnable notifier) {
        this.notifier = notifier;
    }

    public void onContentsChanged() {
        if (this.notifier != null) this.notifier.run();
    }

    public GemCaseTile getTile() {
        return this.tile;
    }

    public List<DynamicHolder<LootRarity>> getRarities() {
        return this.rarities;
    }

    public int getGemCount(Gem gem) {
        return this.tile == null ? 0 : this.tile.getGemCount(gem);
    }

    public int getGemCount(Gem gem, DynamicHolder<LootRarity> rarity) {
        return this.tile == null ? 0 : this.tile.getCount(gem, rarity);
    }

    public ItemStack getFilterStack() {
        return this.ioInv.getItem(FILTER_SLOT);
    }

    public ItemStack getUpgradeMaterial(int slot) {
        return this.tile == null ? ItemStack.EMPTY : this.tile.getUpgradeMaterial(slot);
    }

    public boolean isValidUpgradeMaterial(ItemStack stack) {
        return this.tile != null && this.tile.isValidUpgradeMaterial(stack);
    }

    @Nullable
    public GemUpgradeMatch getUpgradeMatch(DynamicHolder<LootRarity> target) {
        if (this.tile == null || this.selectedGem == null) return null;
        return this.tile.getUpgradeMatch(GemRegistry.INSTANCE.holder(this.selectedGem), target);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (this.tile == null || this.selectedGem == null) return false;
        boolean all = (id & 0x1000) != 0;
        int rarityIndex = id & 0xFFF;
        if (rarityIndex < 0 || rarityIndex >= this.rarities.size()) return false;
        DynamicHolder<LootRarity> target = this.rarities.get(rarityIndex);
        int tries = all ? 64 : 1;
        boolean changed = false;
        while (tries-- > 0 && this.tile.upgradeGem(GemRegistry.INSTANCE.holder(this.selectedGem), target)) {
            changed = true;
            this.tile.getLevel().playSound(null, this.pos, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.BLOCKS,
                1.0F, 1.5F + 0.35F * (1 - 2 * this.tile.getLevel().random.nextFloat()));
        }
        return changed;
    }

    public void setSelectedGem(DynamicHolder<Gem> holder) {
        this.selectedGem = holder != null && holder.isBound() ? holder.get() : null;
        this.onContentsChanged();
    }

    public ItemStack extractSelected(DynamicHolder<LootRarity> rarity, int count) {
        if (this.tile == null || this.selectedGem == null) return ItemStack.EMPTY;
        return this.tile.extractGem(GemRegistry.INSTANCE.holder(this.selectedGem), rarity, count);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= this.slots.size()) return ItemStack.EMPTY;
        Slot slot = this.slots.get(index);

        if (slot instanceof GemCaseSlot gemSlot) {
            if (this.tile == null || this.selectedGem == null) return ItemStack.EMPTY;
            ItemStack extracted = this.tile.extractGem(GemRegistry.INSTANCE.holder(this.selectedGem), gemSlot.rarity, 64);
            if (extracted.isEmpty()) return ItemStack.EMPTY;
            ItemStack remainder = extracted.copy();
            if (!this.moveItemStackTo(remainder, this.playerInvStart, this.slots.size(), true)) {
                this.tile.depositGem(remainder);
            }
            return extracted;
        }

        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack original = slot.getItem().copy();
        ItemStack moving = slot.getItem();
        boolean moved;
        if (index < this.playerInvStart) {
            moved = this.moveItemStackTo(moving, this.playerInvStart, this.slots.size(), true);
        }
        else {
            moved = false;
            if (this.isValidUpgradeMaterial(moving)) {
                moved = this.moveItemStackTo(moving, this.firstUpgradeSlot, this.playerInvStart, false);
            }
            if (!moved && moving.is(Adventure.Items.GEM.get())) {
                moved = this.moveItemStackTo(moving, INPUT_SLOT, INPUT_SLOT + 1, false);
            }
            if (!moved && !LootCategory.forItem(moving).isNone()) {
                moved = this.moveItemStackTo(moving, FILTER_SLOT, FILTER_SLOT + 1, false);
            }
        }
        if (!moved) return ItemStack.EMPTY;
        if (moving.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        return original;
    }
}
