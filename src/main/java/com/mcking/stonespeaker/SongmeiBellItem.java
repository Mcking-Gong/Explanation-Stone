package com.mcking.stonespeaker;

import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;

/** 颂美铃物品：点墙面时直接放成贴墙版本，其他情况放普通版本。 */
public class SongmeiBellItem extends BlockItem {
    public SongmeiBellItem(Properties properties) {
        super(StoneSpeaker.SONGMEI_BELL.get(), properties);
    }

    @Override
    protected BlockState getPlacementState(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        System.out.println("[ES] SongmeiBell getPlacementState face=" + face + " pos=" + context.getClickedPos()
                + " replacing=" + context.replacingClickedOnBlock() + " client=" + context.getLevel().isClientSide);
        if (face.getAxis().isHorizontal() && !context.replacingClickedOnBlock()) {
            BlockState wall = StoneSpeaker.SONGMEI_BELL_WALL.get().defaultBlockState()
                    .setValue(StoneSpeaker.SpeakerBlock.FACING, face);
            boolean ok = wall.canSurvive(context.getLevel(), context.getClickedPos());
            System.out.println("[ES] wall support ok=" + ok + " support="
                    + context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite())));
            if (ok) {
                return wall;
            }
        }
        return super.getPlacementState(context);
    }

    @Override
    protected boolean canPlace(BlockPlaceContext context, BlockState state) {
        // 贴墙版允许玩家站得很近时也能放置（否则会被实体阻挡检查拦住）
        if (state.is(StoneSpeaker.SONGMEI_BELL_WALL.get())) {
            boolean ok = state.canSurvive(context.getLevel(), context.getClickedPos());
            System.out.println("[ES] wall canPlace survive=" + ok);
            return ok;
        }
        return super.canPlace(context, state);
    }
}
