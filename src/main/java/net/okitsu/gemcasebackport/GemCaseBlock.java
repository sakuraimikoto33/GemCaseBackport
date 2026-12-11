package net.okitsu.gemcasebackport;

import java.text.DecimalFormat;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;

/** The visible case block and its two capacity variants. */
public class GemCaseBlock extends HorizontalDirectionalBlock implements EntityBlock {

    private static final DecimalFormat FORMAT = new DecimalFormat("##.#");
    public static final VoxelShape SHAPE = Shapes.join(box(0, 0, 0, 16, 16, 16), box(1, 13, 1, 15, 15, 15), BooleanOp.ONLY_FIRST);

    private final boolean ender;

    public GemCaseBlock(BlockBehaviour.Properties properties, boolean ender) {
        super(properties);
        this.ender = ender;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            NetworkHooks.openScreen(serverPlayer, this.getMenuProvider(state, level, pos), buffer -> buffer.writeBlockPos(pos));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
        return new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return Component.translatable(ender ? "block.gemcasebackport.ender_gem_case" : "block.gemcasebackport.gem_case");
            }

            @Override
            public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int id, net.minecraft.world.entity.player.Inventory inventory, Player player) {
                return new GemCaseMenu(id, inventory, pos);
            }
        };
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return ender ? new GemCaseTile.EnderGemCaseTile(pos, state) : new GemCaseTile.BasicGemCaseTile(pos, state);
    }

    /**
     * Preserve the contents when the block is picked with the middle mouse button.
     * 1.20.1 uses the BlockGetter/BlockPos/BlockState signature; the target and
     * player parameters were added by the newer loader version.
     */
    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        ItemStack stack = new ItemStack(this);
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity != null) blockEntity.saveToItem(stack);
        return stack;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!level.isClientSide) return null;
        return (level1, pos, state1, blockEntity) -> ((GemCaseTile) blockEntity).clientTick(level1, pos, state1);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!stack.hasTag() || !stack.getTag().contains("BlockEntityTag")) return;
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity != null) blockEntity.load(stack.getTag().getCompound("BlockEntityTag"));
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        ItemStack stack = new ItemStack(this);
        BlockEntity blockEntity = builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        if (blockEntity != null) blockEntity.saveToItem(stack);
        return List.of(stack);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (state.getBlock() != replacement.getBlock()) level.removeBlockEntity(pos);
        super.onRemove(state, level, pos, replacement, moving);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        int capacity = ender ? Integer.MAX_VALUE : Short.MAX_VALUE;
        tooltip.add(Component.translatable("tooltip.gemcasebackport.capacity", format(capacity)).withStyle(ChatFormatting.GOLD));
        if (stack.hasTag() && stack.getTag().contains("BlockEntityTag")) {
            int unique = stack.getTag().getCompound("BlockEntityTag").getCompound("gems").size();
            if (unique > 0) tooltip.add(Component.translatable("tooltip.gemcasebackport.unique_gems", unique).withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    public static String format(int value) {
        if (value < 10000) return String.valueOf(value);
        int log = (int) StrictMath.log10(value);
        if (log <= 6) return FORMAT.format(value / 1000D) + "K";
        if (log <= 8) return FORMAT.format(value / 1000000D) + "M";
        return FORMAT.format(value / 1000000000D) + "B";
    }
}
