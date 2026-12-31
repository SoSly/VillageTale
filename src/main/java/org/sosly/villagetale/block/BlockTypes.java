package org.sosly.villagetale.block;

import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import org.sosly.villagetale.ModRegister;

public class BlockTypes {
    public static final ModRegister<Block> BLOCKS =
        new ModRegister<>(BuiltInRegistries.BLOCK);

    public static final ModRegister<Item> ITEMS =
        new ModRegister<>(BuiltInRegistries.ITEM);

    public static final Supplier<Block> TOWNHALL = registerBlock("townhall",
        () -> new TownHallBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.WOOD)
            .strength(2.5F)
            .sound(SoundType.WOOD)));

    public static final ModRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        new ModRegister<>(BuiltInRegistries.BLOCK_ENTITY_TYPE);

    public static final Supplier<BlockEntityType<TownHallBlockEntity>> TOWNHALL_ENTITY = BLOCK_ENTITIES.register("townhall",
        () -> BlockEntityType.Builder.of(TownHallBlockEntity::new, TOWNHALL.get()).build(null));

    private static <T extends Block> Supplier<T> registerBlock(String name, Supplier<T> block) {
        Supplier<T> toReturn = BLOCKS.register(name, block);
        registerBlockItem(name, toReturn);
        return toReturn;
    }

    private static <T extends Block> Supplier<Item> registerBlockItem(String name, Supplier<T> block) {
        return ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
    }
}
