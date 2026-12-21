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
        if (face.getAxis().isHorizontal() && !context.replacingClickedOnBlock()) {
            BlockState wall = StoneSpeaker.SONGMEI_BELL_WALL.get().defaultBlockState()
                    .setValue(StoneSpeaker.SpeakerBlock.FACING, face);
            if (wall.canSurvive(context.getLevel(), context.getClickedPos())) {
                return wall;
            }
        }
        return super.getPlacementState(context);
    }

    @Override
    protected boolean canPlace(BlockPlaceContext context, BlockState state) {
        // 贴墙版允许玩家站得很近时也能放置（否则会被实体阻挡检查拦住）
        if (state.is(StoneSpeaker.SONGMEI_BELL_WALL.get())) {
            return state.canSurvive(context.getLevel(), context.getClickedPos());
        }
        return super.canPlace(context, state);
    }
}
