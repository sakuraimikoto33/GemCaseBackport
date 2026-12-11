package net.okitsu.gemcasebackport;

import dev.shadowsoffire.apotheosis.adventure.Adventure;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** All registry entries owned by this addon. */
public final class ModContent {

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, GemCaseBackport.MOD_ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, GemCaseBackport.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, GemCaseBackport.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, GemCaseBackport.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GemCaseBackport.MOD_ID);

    public static final RegistryObject<Block> GEM_CASE = BLOCKS.register("gem_case", () -> new GemCaseBlock(
        BlockBehaviour.Properties.of().requiresCorrectToolForDrops()
            .strength(5.0F, 1200.0F).sound(SoundType.GLASS).noOcclusion().lightLevel(state -> 2), false));

    public static final RegistryObject<Block> ENDER_GEM_CASE = BLOCKS.register("ender_gem_case", () -> new GemCaseBlock(
        BlockBehaviour.Properties.of().requiresCorrectToolForDrops()
            .strength(5.0F, 1200.0F).sound(SoundType.GLASS).noOcclusion().lightLevel(state -> 2), true));

    public static final RegistryObject<Item> GEM_CASE_ITEM = ITEMS.register("gem_case", () -> new BlockItem(GEM_CASE.get(), new Item.Properties()));
    public static final RegistryObject<Item> ENDER_GEM_CASE_ITEM = ITEMS.register("ender_gem_case", () -> new BlockItem(ENDER_GEM_CASE.get(), new Item.Properties()));

    public static final RegistryObject<BlockEntityType<GemCaseTile.BasicGemCaseTile>> GEM_CASE_TILE = BLOCK_ENTITIES.register("gem_case",
        () -> BlockEntityType.Builder.of(GemCaseTile.BasicGemCaseTile::new, GEM_CASE.get()).build(null));
    public static final RegistryObject<BlockEntityType<GemCaseTile.EnderGemCaseTile>> ENDER_GEM_CASE_TILE = BLOCK_ENTITIES.register("ender_gem_case",
        () -> BlockEntityType.Builder.of(GemCaseTile.EnderGemCaseTile::new, ENDER_GEM_CASE.get()).build(null));

    public static final RegistryObject<MenuType<GemCaseMenu>> GEM_CASE_MENU = MENUS.register("gem_case",
        () -> IForgeMenuType.create((windowId, inventory, data) -> new GemCaseMenu(windowId, inventory, data.readBlockPos())));

    public static final RegistryObject<CreativeModeTab> GEM_CASE_TAB = CREATIVE_TABS.register("gem_case",
        () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.gemcasebackport.gem_case"))
            .icon(() -> new ItemStack(GEM_CASE_ITEM.get()))
            .displayItems((parameters, output) -> {
                output.accept(GEM_CASE_ITEM.get());
                output.accept(ENDER_GEM_CASE_ITEM.get());
            })
            .build());

    private ModContent() {}

    public static void register(net.minecraftforge.eventbus.api.IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
        CREATIVE_TABS.register(bus);
    }

    /** Commonly used Apotheosis item references, kept in one place for readable menu code. */
    public static net.minecraft.world.item.Item apotheosisGemItem() {
        return Adventure.Items.GEM.get();
    }
}
