package org.sosly.villagetale.mine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.structure.StructurePlan;
import org.sosly.villagetale.zone.type.MineEntrance;
import org.sosly.villagetale.zone.type.Mineshaft;

public final class MineLayout {
    public static final int WIDTH = 16;
    public static final int HEIGHT = 5;
    public static final ResourceLocation STAIRS = ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "mineshaft/overlays/stairs");
    private final StructureTemplate chamber;
    private final StructureTemplate stairs;
    private final StructurePlan plan = new StructurePlan();
    private final String wood;
    private final BlockPos landing;
    private final List<BlockPos> incoming;
    private final List<BlockPos> chamberOrder;

    public MineLayout(StructureTemplate chamber, StructureTemplate stairs, IVillageZone zone, String wood) {
        this.chamber = chamber;
        this.stairs = stairs;
        this.wood = wood;
        Mineshaft shaft = (Mineshaft) zone.getType();
        BlockPos origin = origin(zone);
        plan.overlay(chamber, origin, Rotation.NONE, zone::containsPosition, this::substitute);
        landing = landing(origin, shaft);
        if (shaft.descending()) {
            addStairs(top(origin, shaft.travel()), shaft.travel(), zone, shaft.sequence() == 0);
        }
        if (shaft.exit() != null) {
            addStairs(top(origin.below(HEIGHT), shaft.exit()), shaft.exit(), zone, false);
        }
        incoming = shaft.descending() ? incomingStairs(top(origin, shaft.travel()), shaft.travel()) : List.of();
        chamberOrder = fromEntrance(plan.positions());
    }

    private List<BlockPos> incomingStairs(BlockPos top, Direction travel) {
        List<BlockPos> positions = new ArrayList<>();
        for (BlockPos pos : staircase(stairs, top, travel).positions()) {
            BlockState step = plan.expected(pos);
            if (step == null) {
                continue;
            }
            positions.add(pos);
            BlockState support = plan.expected(pos.below());
            if (step.getBlock() instanceof StairBlock && support != null && !support.isAir()) {
                positions.add(pos.below());
            }
        }
        return fromEntrance(positions);
    }

    private List<BlockPos> fromEntrance(Iterable<BlockPos> positions) {
        List<BlockPos> ordered = new ArrayList<>();
        positions.forEach(ordered::add);
        ordered.sort(Comparator.comparingDouble(landing::distSqr));
        return List.copyOf(ordered);
    }

    public List<BlockPos> unfinishedStairs(BlockGetter level) {
        return incoming.stream().filter(pos -> !StructurePlan.matches(level.getBlockState(pos), plan.expected(pos))).toList();
    }

    public List<BlockPos> chamberOrder() {
        return chamberOrder;
    }

    public static MineLayout get(ServerLevel level, IVillageZone zone, IVillageZone entrance) {
        Mineshaft shaft = (Mineshaft) zone.getType();
        StructureTemplate chamber = level.getStructureManager().get(shaft.structure()).orElse(null);
        StructureTemplate stairs = level.getStructureManager().get(STAIRS).orElse(null);
        if (chamber == null || stairs == null) {
            return null;
        }
        MineLayout layout = shaft.layout();
        String wood = MineEntrance.WOODS.get(entrance.getConfiguration(MineEntrance.WOOD));
        if (layout == null || layout.chamber != chamber || layout.stairs != stairs || !layout.wood.equals(wood)) {
            layout = new MineLayout(chamber, stairs, zone, wood);
            shaft.setLayout(layout);
        }
        return layout;
    }

    public StructurePlan plan() {
        return plan;
    }

    public BlockPos landing() {
        return landing;
    }

    public static BlockPos origin(IVillageZone zone) {
        AABB box = zone.getShape().getBounds();
        return BlockPos.containing(box.minX, box.minY, box.minZ);
    }

    public static AABB bounds(BlockPos origin) {
        return new AABB(Vec3.atLowerCornerOf(origin), Vec3.atLowerCornerOf(origin.offset(WIDTH, HEIGHT, WIDTH)));
    }

    public static BlockPos landing(BlockPos origin, Mineshaft shaft) {
        Direction travel = shaft.travel();
        if (shaft.descending()) {
            return top(origin, travel).relative(travel.getOpposite());
        }
        return origin.offset(7, 0, 7).relative(travel.getOpposite(),
                travel.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 8 : 9);
    }

    public static BlockPos top(BlockPos origin, Direction descent) {
        return switch (descent) {
            case WEST -> origin.offset(6, HEIGHT, 1);
            case NORTH -> origin.offset(14, HEIGHT, 6);
            case EAST -> origin.offset(9, HEIGHT, 14);
            case SOUTH -> origin.offset(1, HEIGHT, 9);
            default -> throw new IllegalArgumentException("Vertical stair direction");
        };
    }

    private void addStairs(BlockPos top, Direction descent, IVillageZone zone, boolean surface) {
        plan.overlay(stairs, bottom(top, descent), rotation(descent), pos -> surface || zone.containsPosition(pos), this::substitute);
    }

    public static StructurePlan staircase(StructureTemplate stairs, BlockPos top, Direction descent) {
        StructurePlan footprint = new StructurePlan();
        footprint.overlay(stairs, bottom(top, descent), rotation(descent), pos -> true, state -> state);
        return footprint;
    }

    private static Rotation rotation(Direction descent) {
        return switch (descent) {
            case WEST -> Rotation.NONE;
            case NORTH -> Rotation.CLOCKWISE_90;
            case EAST -> Rotation.CLOCKWISE_180;
            case SOUTH -> Rotation.COUNTERCLOCKWISE_90;
            default -> throw new IllegalArgumentException("Vertical stair direction");
        };
    }

    private static BlockPos bottom(BlockPos top, Direction descent) {
        return top.relative(descent, HEIGHT - 1).below(HEIGHT - 1);
    }

    private BlockState substitute(BlockState state) {
        String suffix;
        if (state.is(Blocks.OAK_LOG)) {
            suffix = switch (wood) {
                case "bamboo" -> "block";
                case "crimson", "warped" -> "stem";
                default -> "log";
            };
        } else if (state.is(Blocks.OAK_PLANKS)) {
            suffix = "planks";
        } else if (state.is(Blocks.OAK_STAIRS)) {
            suffix = "stairs";
        } else {
            return state;
        }
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace(wood + "_" + suffix));
        return block.withPropertiesOf(state);
    }
}
