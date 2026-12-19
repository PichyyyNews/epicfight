package yesman.epicfight.world.level.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import yesman.epicfight.registry.entries.EpicFightEntityTypes;
import yesman.epicfight.world.entity.TrainingDummyEntity;

import java.util.List;

/**
 * Placeable pedestal block that spawns and anchors an immortal {@link TrainingDummyEntity}.
 * Break the pedestal block to remove the linked dummy.
 */
public class TrainingDummyBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<TrainingDummyBlock> CODEC = simpleCodec(TrainingDummyBlock::new);
    private static final VoxelShape PEDESTAL_SHAPE = Block.box(1.0D, 0.0D, 1.0D, 15.0D, 2.0D, 15.0D);

    public TrainingDummyBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return PEDESTAL_SHAPE;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide()) {
            removeLinkedDummies(level, pos);
            TrainingDummyEntity dummy = EpicFightEntityTypes.TRAINING_DUMMY.get().create(level);
            if (dummy != null) {
                float yaw = state.getValue(FACING).toYRot();
                dummy.setAnchor(pos, yaw);
                level.addFreshEntity(dummy);
            }
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide()) {
            removeLinkedDummies(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    private static void removeLinkedDummies(Level level, BlockPos pos) {
        AABB searchBox = new AABB(
                pos.getX() - 0.5D, pos.getY() - 0.5D, pos.getZ() - 0.5D,
                pos.getX() + 1.5D, pos.getY() + 2.5D, pos.getZ() + 1.5D
        );
        List<TrainingDummyEntity> dummies = level.getEntitiesOfClass(TrainingDummyEntity.class, searchBox);
        for (TrainingDummyEntity dummy : dummies) {
            BlockPos anchor = dummy.getAnchorPos();
            if (anchor == null || anchor.equals(pos)) {
                dummy.discard();
            }
        }
    }
}
