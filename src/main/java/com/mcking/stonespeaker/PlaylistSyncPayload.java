package com.mcking.stonespeaker;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** 服务端 → 客户端：同步某个方块的歌单、播放模式、传播距离与粒子开关（不开始播放）。 */
public record PlaylistSyncPayload(BlockPos pos, String tracks, String playMode, int range, boolean particles)
        implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<PlaylistSyncPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(StoneSpeaker.MODID, "playlist_sync"));

    public static final StreamCodec<FriendlyByteBuf, PlaylistSyncPayload> STREAM_CODEC =
            StreamCodec.of((buf, payload) -> {
                buf.writeBlockPos(payload.pos());
                buf.writeUtf(payload.tracks());
                buf.writeUtf(payload.playMode());
                buf.writeVarInt(payload.range());
                buf.writeBoolean(payload.particles());
            }, buf -> new PlaylistSyncPayload(buf.readBlockPos(), buf.readUtf(), buf.readUtf(),
                    buf.readVarInt(), buf.readBoolean()));

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
