package yesman.epicfight.registry.entries;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import yesman.epicfight.main.EpicFightMod;
import yesman.epicfight.world.level.block.FractureBlock;
import yesman.epicfight.world.level.block.TrainingDummyBlock;

public final class EpicFightBlocks {
	private EpicFightBlocks() {}
	
	public static final DeferredRegister<Block> REGISTRY = DeferredRegister.create(Registries.BLOCK, EpicFightMod.MODID);
	
	public static final DeferredHolder<Block, FractureBlock> FRACTURE = REGISTRY.register("fracture_block", () -> new FractureBlock(BlockBehaviour.Properties.of()));

	public static final DeferredHolder<Block, TrainingDummyBlock> TRAINING_DUMMY = REGISTRY.register("training_dummy", () ->
		new TrainingDummyBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F, 3600000.0F).sound(SoundType.WOOD).noOcclusion())
	);
}