package com.mcking.stonespeaker;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** 客户端 → 服务端：方块 GUI 的操作（request / apply / eject / playlist / transport）。 */
public record SpeakerGuiActionPayload(BlockPos pos, String action, String value)
        implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SpeakerGuiActionPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(StoneSpeaker.MODID, "speaker_gui_action"));

    public static final StreamCodec<FriendlyByteBuf, SpeakerGuiActionPayload> STREAM_CODEC =
            StreamCodec.of((buf, payload) -> {
                buf.writeBlockPos(payload.pos());
                buf.writeUtf(payload.action());
                buf.writeUtf(payload.value());
            }, buf -> new SpeakerGuiActionPayload(buf.readBlockPos(), buf.readUtf(), buf.readUtf()));

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
