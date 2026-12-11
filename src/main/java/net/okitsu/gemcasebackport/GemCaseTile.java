package net.okitsu.gemcasebackport;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nullable;

import dev.shadowsoffire.apotheosis.adventure.Adventure;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import dev.shadowsoffire.apotheosis.adventure.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.Gem;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemInstance;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemItem;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.cutting.GemCuttingMenu;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemRegistry;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;

/**
 * Persistent storage for a Gem Case. The storage is keyed by Gem and Apotheosis LootRarity,
 * which is the 1.20.1 equivalent of the newer purity key.
 */
public abstract class GemCaseTile extends BlockEntity {

    public static final int UPGRADE_MAT_SLOTS = 6;

    protected final Map<DynamicHolder<Gem>, Map<DynamicHolder<LootRarity>, Integer>> gems = new LinkedHashMap<>();
    protected final Set<GemCaseMenu> activeMenus = new HashSet<>();
    protected final int maxCount;
    protected final ItemStackHandler upgradeMats = new ItemStackHandler(UPGRADE_MAT_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            GemCaseTile.this.setChanged();
            GemCaseTile.this.activeMenus.forEach(GemCaseMenu::onContentsChanged);
        }
    };

    private final IItemHandler itemHandler = new GemCaseItemHandler();
    private final LazyOptional<IItemHandler> itemHandlerOptional = LazyOptional.of(() -> this.itemHandler);
    private GemCaseAnimationState animationState;

    protected GemCaseTile(BlockEntityType<?> type, BlockPos pos, BlockState state, int maxCount) {
        super(type, pos, state);
        this.maxCount = maxCount;
    }

    public void depositGem(ItemStack stack) {
        GemInstance instance = GemInstance.unsocketed(stack);
        if (!instance.isValidUnsocketed()) {
            return;
        }

        DynamicHolder<Gem> gem = instance.gem();
        DynamicHolder<LootRarity> rarity = instance.rarity();
        int current = this.getCount(gem, rarity);
        int inserted = Math.min(stack.getCount(), Math.max(0, this.maxCount - current));
        if (inserted <= 0) {
            return;
        }

        this.getRarityMap(gem).put(rarity, current + inserted);
        this.changedAndSync();
    }

    public ItemStack extractGem(DynamicHolder<Gem> gem, DynamicHolder<LootRarity> rarity, int count) {
        if (!gem.isBound() || !rarity.isBound() || count <= 0) {
            return ItemStack.EMPTY;
        }

        int stored = this.getCount(gem, rarity);
        int extracted = Math.min(stored, count);
        if (extracted <= 0) {
            return ItemStack.EMPTY;
        }

        this.getRarityMap(gem).put(rarity, stored - extracted);
        ItemStack result = GemRegistry.createGemStack(gem.get(), rarity.get());
        result.setCount(extracted);
        this.changedAndSync();
        return result;
    }

    public int getCount(DynamicHolder<Gem> gem, DynamicHolder<LootRarity> rarity) {
        return this.getRarityMap(gem).getOrDefault(rarity, 0);
    }

    public int getCount(Gem gem, DynamicHolder<LootRarity> rarity) {
        return this.getCount(GemRegistry.INSTANCE.holder(gem), rarity);
    }

    public int getGemCount(Gem gem) {
        int total = 0;
        for (DynamicHolder<LootRarity> rarity : RarityRegistry.INSTANCE.getOrderedRarities()) {
            total += this.getCount(gem, rarity);
        }
        return total;
    }

    public ItemStack getUpgradeMaterial(int slot) {
        return this.upgradeMats.getStackInSlot(slot);
    }

    public ItemStackHandler getUpgradeMaterials() {
        return this.upgradeMats;
    }

    public boolean isValidUpgradeMaterial(ItemStack stack) {
        return stack.is(Adventure.Items.GEM_DUST.get()) || RarityRegistry.isMaterial(stack.getItem());
    }

    /** Finds the same upgrade that the 1.20.1 Gem Cutting Table uses. */
    @Nullable
    public GemUpgradeMatch getUpgradeMatch(DynamicHolder<Gem> gem, DynamicHolder<LootRarity> target) {
        if (!gem.isBound() || !target.isBound() || target.get() == gem.get().getMinRarity()) {
            return null;
        }
        if (!target.get().isAtMost(gem.get().getMaxRarity())) {
            return null;
        }

        DynamicHolder<LootRarity> source = RarityRegistry.prev(target);
        if (source == target || source.get().ordinal() < gem.get().getMinRarity().ordinal()) {
            return null;
        }

        int sourceCount = this.getCount(gem, source);
        if (sourceCount < 2 || this.getCount(gem, target) >= this.maxCount) {
            return null;
        }

        // Reuse the 1.20.1 Gem Cutting Table's public cost definitions instead
        // of duplicating the formula. This keeps datapack/module-side changes
        // aligned with the table implementation available on this loader.
        int dustCost = GemCuttingMenu.getDustCost(source.get());
        int dustSlot = -1;
        for (int i = 0; i < this.upgradeMats.getSlots(); i++) {
            ItemStack stack = this.upgradeMats.getStackInSlot(i);
            if (stack.is(Adventure.Items.GEM_DUST.get()) && stack.getCount() >= dustCost) {
                dustSlot = i;
                break;
            }
        }
        if (dustSlot < 0) {
            return null;
        }

        int materialSlot = -1;
        int materialCost = 0;
        for (int i = 0; i < this.upgradeMats.getSlots(); i++) {
            if (i == dustSlot) {
                continue;
            }
            ItemStack stack = this.upgradeMats.getStackInSlot(i);
            DynamicHolder<LootRarity> materialRarity = RarityRegistry.getMaterialRarity(stack.getItem());
            if (!materialRarity.isBound()) {
                continue;
            }

            if (materialRarity == RarityRegistry.next(source)) {
                materialCost = GemCuttingMenu.NEXT_MAT_COST;
            }
            else if (materialRarity == source) {
                materialCost = GemCuttingMenu.STD_MAT_COST;
            }
            else if (materialRarity == RarityRegistry.prev(source)) {
                materialCost = GemCuttingMenu.PREV_MAT_COST;
            }
            else {
                continue;
            }

            if (stack.getCount() >= materialCost) {
                materialSlot = i;
                break;
            }
        }
        return materialSlot < 0 ? null : new GemUpgradeMatch(source, target, dustSlot, dustCost, materialSlot, materialCost);
    }

    public boolean upgradeGem(DynamicHolder<Gem> gem, DynamicHolder<LootRarity> target) {
        GemUpgradeMatch match = this.getUpgradeMatch(gem, target);
        if (match == null) {
            return false;
        }

        Map<DynamicHolder<LootRarity>, Integer> map = this.getRarityMap(gem);
        map.put(match.source(), map.getOrDefault(match.source(), 0) - 2);
        map.put(match.target(), map.getOrDefault(match.target(), 0) + 1);
        this.upgradeMats.extractItem(match.dustSlot(), match.dustCost(), false);
        this.upgradeMats.extractItem(match.materialSlot(), match.materialCost(), false);
        this.changedAndSync();
        return true;
    }

    public void addListener(GemCaseMenu menu) {
        this.activeMenus.add(menu);
    }

    public void removeListener(GemCaseMenu menu) {
        this.activeMenus.remove(menu);
    }

    public void onContentsChanged() {
        this.activeMenus.forEach(GemCaseMenu::onContentsChanged);
    }

    public GemCaseAnimationState getAnimationState() {
        if (this.animationState == null) {
            this.animationState = new GemCaseAnimationState(this.level == null ? net.minecraft.util.RandomSource.create() : this.level.random);
        }
        return this.animationState;
    }

    public void clientTick(Level level, BlockPos pos, BlockState state) {
        int uniqueGems = 0;
        for (Map<DynamicHolder<LootRarity>, Integer> map : this.gems.values()) {
            if (map.values().stream().anyMatch(count -> count > 0)) {
                uniqueGems++;
            }
        }
        Player player = level.getNearestPlayer(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 4, false);
        this.getAnimationState().tick(Math.min(uniqueGems, 16), player != null);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.gems.clear();
        CompoundTag gemTag = tag.getCompound("gems");
        for (String gemId : gemTag.getAllKeys()) {
            ResourceLocation gemLocation = ResourceLocation.tryParse(gemId);
            if (gemLocation == null) {
                continue;
            }
            DynamicHolder<Gem> gem = GemRegistry.INSTANCE.holder(gemLocation);
            if (!gem.isBound()) {
                continue;
            }
            CompoundTag rarityTag = gemTag.getCompound(gemId);
            Map<DynamicHolder<LootRarity>, Integer> map = this.getRarityMap(gem);
            for (String rarityId : rarityTag.getAllKeys()) {
                ResourceLocation rarityLocation = ResourceLocation.tryParse(rarityId);
                if (rarityLocation == null) {
                    continue;
                }
                DynamicHolder<LootRarity> rarity = RarityRegistry.INSTANCE.holder(rarityLocation);
                if (rarity.isBound()) {
                    map.put(rarity, Math.max(0, rarityTag.getInt(rarityId)));
                }
            }
        }
        if (tag.contains("upgrade_materials")) {
            this.upgradeMats.deserializeNBT(tag.getCompound("upgrade_materials"));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        CompoundTag gemTag = new CompoundTag();
        for (Map.Entry<DynamicHolder<Gem>, Map<DynamicHolder<LootRarity>, Integer>> gemEntry : this.gems.entrySet()) {
            if (!gemEntry.getKey().isBound()) {
                continue;
            }
            CompoundTag rarityTag = new CompoundTag();
            for (Map.Entry<DynamicHolder<LootRarity>, Integer> rarityEntry : gemEntry.getValue().entrySet()) {
                if (rarityEntry.getKey().isBound() && rarityEntry.getValue() > 0) {
                    rarityTag.putInt(rarityEntry.getKey().getId().toString(), rarityEntry.getValue());
                }
            }
            if (!rarityTag.isEmpty()) {
                gemTag.put(gemEntry.getKey().getId().toString(), rarityTag);
            }
        }
        tag.put("gems", gemTag);
        tag.put("upgrade_materials", this.upgradeMats.serializeNBT());
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        this.saveGemData(tag);
        return tag;
    }

    private void saveGemData(CompoundTag tag) {
        CompoundTag gemTag = new CompoundTag();
        for (Map.Entry<DynamicHolder<Gem>, Map<DynamicHolder<LootRarity>, Integer>> gemEntry : this.gems.entrySet()) {
            if (!gemEntry.getKey().isBound()) continue;
            CompoundTag rarityTag = new CompoundTag();
            for (Map.Entry<DynamicHolder<LootRarity>, Integer> rarityEntry : gemEntry.getValue().entrySet()) {
                if (rarityEntry.getKey().isBound() && rarityEntry.getValue() > 0) {
                    rarityTag.putInt(rarityEntry.getKey().getId().toString(), rarityEntry.getValue());
                }
            }
            if (!rarityTag.isEmpty()) gemTag.put(gemEntry.getKey().getId().toString(), rarityTag);
        }
        tag.put("gems", gemTag);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet) {
        this.loadGemData(packet.getTag());
        this.onContentsChanged();
    }

    private void loadGemData(CompoundTag tag) {
        this.gems.clear();
        CompoundTag gemTag = tag.getCompound("gems");
        for (String gemId : gemTag.getAllKeys()) {
            ResourceLocation location = ResourceLocation.tryParse(gemId);
            if (location == null) continue;
            DynamicHolder<Gem> gem = GemRegistry.INSTANCE.holder(location);
            if (!gem.isBound()) continue;
            CompoundTag rarityTag = gemTag.getCompound(gemId);
            Map<DynamicHolder<LootRarity>, Integer> map = this.getRarityMap(gem);
            for (String rarityId : rarityTag.getAllKeys()) {
                ResourceLocation rarityLocation = ResourceLocation.tryParse(rarityId);
                if (rarityLocation == null) continue;
                DynamicHolder<LootRarity> rarity = RarityRegistry.INSTANCE.holder(rarityLocation);
                if (rarity.isBound()) map.put(rarity, Math.max(0, rarityTag.getInt(rarityId)));
            }
        }
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            return this.itemHandlerOptional.cast();
        }
        return super.getCapability(capability, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        this.itemHandlerOptional.invalidate();
    }

    public IItemHandler getItemHandler(Direction direction) {
        return this.itemHandler;
    }

    private void changedAndSync() {
        this.setChanged();
        if (this.level != null && !this.level.isClientSide) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
        }
        this.onContentsChanged();
    }

    private Map<DynamicHolder<LootRarity>, Integer> getRarityMap(DynamicHolder<Gem> gem) {
        return this.gems.computeIfAbsent(gem, ignored -> new LinkedHashMap<>());
    }

    private List<GemSlotKey> getSlotKeys() {
        List<GemSlotKey> keys = new ArrayList<>();
        for (DynamicHolder<Gem> gem : this.gems.keySet()) {
            for (DynamicHolder<LootRarity> rarity : RarityRegistry.INSTANCE.getOrderedRarities()) {
                keys.add(new GemSlotKey(gem, rarity));
            }
        }
        return keys;
    }

    private record GemSlotKey(DynamicHolder<Gem> gem, DynamicHolder<LootRarity> rarity) {}

    private final class GemCaseItemHandler implements IItemHandler {
        @Override
        public int getSlots() {
            return 1 + GemCaseTile.this.getSlotKeys().size();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            GemSlotKey key = this.getSlotKey(slot);
            if (key == null) return ItemStack.EMPTY;
            int count = GemCaseTile.this.getCount(key.gem(), key.rarity());
            if (count <= 0 || !key.gem().isBound() || !key.rarity().isBound()) return ItemStack.EMPTY;
            ItemStack stack = GemRegistry.createGemStack(key.gem().get(), key.rarity().get());
            stack.setCount(Math.min(count, stack.getMaxStackSize()));
            return stack;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            GemInstance instance = GemInstance.unsocketed(stack);
            // The original handler accepts insertion through any exposed slot;
            // the slot number only determines extraction/output enumeration.
            if (!instance.isValidUnsocketed()) return stack.copy();
            int stored = GemCaseTile.this.getCount(instance.gem(), instance.rarity());
            int inserted = Math.min(stack.getCount(), Math.max(0, GemCaseTile.this.maxCount - stored));
            if (inserted <= 0) return stack.copy();
            if (!simulate) {
                GemCaseTile.this.depositGem(stack.copyWithCount(inserted));
            }
            return stack.copyWithCount(stack.getCount() - inserted);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            GemSlotKey key = this.getSlotKey(slot);
            if (key == null || amount <= 0) return ItemStack.EMPTY;
            int count = Math.min(amount, GemCaseTile.this.getCount(key.gem(), key.rarity()));
            if (count <= 0) return ItemStack.EMPTY;
            if (simulate) {
                ItemStack preview = GemRegistry.createGemStack(key.gem().get(), key.rarity().get());
                preview.setCount(count);
                return preview;
            }
            return GemCaseTile.this.extractGem(key.gem(), key.rarity(), count);
        }

        @Override
        public int getSlotLimit(int slot) {
            return GemCaseTile.this.maxCount;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return GemInstance.unsocketed(stack).isValidUnsocketed();
        }

        @Nullable
        private GemSlotKey getSlotKey(int slot) {
            if (slot < 0 || slot >= this.getSlots()) return null;
            List<GemSlotKey> keys = GemCaseTile.this.getSlotKeys();
            // The original handler exposes one extra sentinel slot. It must stay
            // empty rather than indexing beyond the dynamic gem/rarity list.
            return slot < keys.size() ? keys.get(slot) : null;
        }
    }

    public static class BasicGemCaseTile extends GemCaseTile {
        public BasicGemCaseTile(BlockPos pos, BlockState state) {
            super(ModContent.GEM_CASE_TILE.get(), pos, state, Short.MAX_VALUE);
        }
    }

    public static class EnderGemCaseTile extends GemCaseTile {
        public EnderGemCaseTile(BlockPos pos, BlockState state) {
            super(ModContent.ENDER_GEM_CASE_TILE.get(), pos, state, Integer.MAX_VALUE);
        }
    }
}
