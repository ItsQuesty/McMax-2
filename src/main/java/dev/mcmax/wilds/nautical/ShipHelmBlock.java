package dev.mcmax.wilds.nautical;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

/**
 * Ship's Helm wheel & binnacle block.
 * - Right-Click: Assembles the connected custom block-built vessel into a live sailing VesselEntity
 *   and puts the captain at the helm.
 * - Sneak + Right-Click: Surveys the hull in drydock (class, tonnage, sail efficiency, anchor, cargo)
 *   without launching.
 */
public final class ShipHelmBlock extends HorizontalFacingBlock {
    public static final MapCodec<ShipHelmBlock> CODEC = createCodec(ShipHelmBlock::new);
    public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;

    public ShipHelmBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.NORTH));
    }

    @Override protected MapCodec<? extends HorizontalFacingBlock> getCodec() { return CODEC; }

    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override public BlockState getPlacementState(ItemPlacementContext ctx) {
        return getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing());
    }

    @Override protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient) return ActionResult.SUCCESS;
        if (!(world instanceof ServerWorld sw)) return ActionResult.PASS;

        Direction bowFacing = state.get(FACING);
        ShipBlueprint.Survey survey = ShipBlueprint.assembleFromWorld(sw, pos, bowFacing);
        if (!survey.valid()) {
            player.sendMessage(Text.literal("Shipwright: " + survey.reason()).formatted(Formatting.GOLD), true);
            return ActionResult.CONSUME;
        }

        if (player.isSneaking()) {
            int effPct = (int) Math.round(100.0 * Math.min(1.15, survey.effectiveSailArea() / Math.max(1.0, survey.vesselClass().idealSailArea())));
            player.sendMessage(Text.literal(String.format(
                "Drydock Survey · %s (%d blocks, %d×%d×%d) · Sail Power: %.0f (%d%%) · %s%s\n%s",
                survey.vesselClass().displayName, survey.parts().size(), survey.length(), survey.beam(), survey.height(),
                survey.effectiveSailArea(), effPct,
                survey.hasAnchor() ? "Anchor fitted" : "No anchor",
                survey.cargoContainers() > 0 ? " · " + survey.cargoContainers() + " cargo holds" : "",
                survey.vesselClass().seaworthinessNote()
            )).formatted(Formatting.AQUA), false);
            return ActionResult.SUCCESS;
        }

        // Launch custom vessel!
        VesselEntity ship = VesselEntity.launch(sw, pos, survey);
        if (ship == null) {
            player.sendMessage(Text.literal("Could not launch vessel here — ensure the hull sits over water or clear drydock space.")
                .formatted(Formatting.RED), true);
            return ActionResult.CONSUME;
        }
        player.startRiding(ship, true);
        player.sendMessage(Text.literal(String.format(
            "Launched %s (%d blocks, %.0f sail power) · W/S sails, A/D steer, X furl, G anchor/dock, B lifeboat!",
            survey.vesselClass().displayName, survey.parts().size(), survey.effectiveSailArea()
        )).formatted(Formatting.GREEN), true);
        return ActionResult.SUCCESS;
    }
}
