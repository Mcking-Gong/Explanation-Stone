package com.mcking.stonespeaker;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** 客户端 → 服务端：保存 U 盘歌单与编号（自定义名称）。 */
public record SetPlaylistPayload(String tracks, String name) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SetPlaylistPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(StoneSpeaker.MODID, "set_playlist"));

    public static final StreamCodec<FriendlyByteBuf, SetPlaylistPayload> STREAM_CODEC =
            StreamCodec.of((buf, payload) -> {
                buf.writeUtf(payload.tracks());
                buf.writeUtf(payload.name());
            }, buf -> new SetPlaylistPayload(buf.readUtf(), buf.readUtf()));

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
