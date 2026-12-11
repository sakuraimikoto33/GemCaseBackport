package net.okitsu.gemcasebackport;

import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.Gem;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemRegistry;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** A read-only, virtual slot for one selected Gem and one LootRarity. */
public final class GemCaseSlot extends Slot {

    private static final Container EMPTY = new SimpleContainer(0);
    final GemCaseMenu menu;
    final DynamicHolder<LootRarity> rarity;

    public GemCaseSlot(GemCaseMenu menu, DynamicHolder<LootRarity> rarity, int x, int y) {
        super(EMPTY, -1, x, y);
        this.menu = menu;
        this.rarity = rarity;
    }

    @Override
    public ItemStack getItem() {
        Gem gem = this.menu.selectedGem;
        if (gem == null || !this.rarity.isBound() || !this.isActive()) return ItemStack.EMPTY;
        int count = this.menu.getGemCount(gem, this.rarity);
        if (count <= 0) return ItemStack.EMPTY;
        ItemStack stack = GemRegistry.createGemStack(gem, this.rarity.get());
        // Keep the render stack at one item.  The screen draws the real stored count
        // separately; returning 64 here would make vanilla render a second "64".
        stack.setCount(1);
        return stack;
    }

    public int getStoredCount() {
        Gem gem = this.menu.selectedGem;
        return gem == null ? 0 : this.menu.getGemCount(gem, this.rarity);
    }

    @Override
    public boolean hasItem() {
        return this.getStoredCount() > 0 && this.isActive();
    }

    @Override
    public ItemStack remove(int amount) {
        int count = Math.min(Math.max(0, amount), this.getStoredCount());
        if (count <= 0 || !this.isActive()) return ItemStack.EMPTY;
        ItemStack stack = GemRegistry.createGemStack(this.menu.selectedGem, this.rarity.get());
        stack.setCount(count);
        return stack;
    }

    @Override
    public void onTake(Player player, ItemStack stack) {
        if (!stack.isEmpty()) this.menu.extractSelected(this.rarity, stack.getCount());
        super.onTake(player, stack);
    }

    @Override
    public boolean mayPickup(Player player) {
        return this.hasItem();
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return false;
    }

    @Override
    public void set(ItemStack stack) {}

    @Override
    public void setChanged() {
        this.menu.onContentsChanged();
    }

    @Override
    public int getMaxStackSize() {
        return 64;
    }

    @Override
    public boolean isSameInventory(Slot other) {
        return false;
    }

    public boolean isActive() {
        Gem gem = this.menu.selectedGem;
        return gem != null && this.rarity.isBound()
            && this.rarity.get().isAtLeast(gem.getMinRarity())
            && this.rarity.get().isAtMost(gem.getMaxRarity());
    }
}
