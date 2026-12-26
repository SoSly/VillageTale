package org.sosly.villagetale.structure;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

public final class StructurePlan {
    private final Map<BlockPos, BlockState> targets = new LinkedHashMap<>();

    public void overlay(StructureTemplate template, BlockPos origin, Rotation rotation, Predicate<BlockPos> include,
                        UnaryOperator<BlockState> substitute) {
        CompoundTag data = template.save(new CompoundTag());
        List<BlockState> palette = data.getList("palette", Tag.TAG_COMPOUND).stream()
                .map(tag -> NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), (CompoundTag) tag))
                .map(state -> substitute.apply(state.rotate(rotation))).toList();
        ListTag blocks = data.getList("blocks", Tag.TAG_COMPOUND);
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag block = blocks.getCompound(i);
            BlockState state = palette.get(block.getInt("state"));
            if (state.is(Blocks.STRUCTURE_VOID)) {
                continue;
            }
            ListTag coords = block.getList("pos", Tag.TAG_INT);
            BlockPos local = new BlockPos(coords.getInt(0), coords.getInt(1), coords.getInt(2));
            BlockPos pos = StructureTemplate.transform(local, Mirror.NONE, rotation, BlockPos.ZERO).offset(origin);
            if (include.test(pos)) {
                targets.put(pos, state);
            }
        }
    }

    public BlockState expected(BlockPos pos) {
        return targets.get(pos);
    }

    public Iterable<BlockPos> positions() {
        return targets.keySet();
    }

    public boolean matches(BlockGetter level) {
        for (Map.Entry<BlockPos, BlockState> entry : targets.entrySet()) {
            if (!matches(level.getBlockState(entry.getKey()), entry.getValue())) {
                return false;
            }
        }
        return !targets.isEmpty();
    }

    public static boolean matches(BlockState actual, BlockState expected) {
        return actual == expected || actual.isAir() && expected.isAir();
    }
}
