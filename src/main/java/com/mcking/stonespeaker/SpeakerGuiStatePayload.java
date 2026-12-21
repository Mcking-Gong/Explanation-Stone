package com.mcking.stonespeaker;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** 服务端 → 客户端：同步方块 GUI 状态，并可在 open=true 时打开界面。 */
public record SpeakerGuiStatePayload(BlockPos pos, String titleKey, String name, String tracks,
                                     String playMode, String actionMode, String redstoneMode,
                                     int range, boolean locked, boolean particles, boolean hasUsb,
                                     String usbName, String ownerName, boolean open) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SpeakerGuiStatePayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(StoneSpeaker.MODID, "speaker_gui_state"));

    public static final StreamCodec<FriendlyByteBuf, SpeakerGuiStatePayload> STREAM_CODEC =
            StreamCodec.of((buf, payload) -> {
                buf.writeBlockPos(payload.pos());
                buf.writeUtf(payload.titleKey());
                buf.writeUtf(payload.name());
                buf.writeUtf(payload.tracks());
                buf.writeUtf(payload.playMode());
                buf.writeUtf(payload.actionMode());
                buf.writeUtf(payload.redstoneMode());
                buf.writeVarInt(payload.range());
                buf.writeBoolean(payload.locked());
                buf.writeBoolean(payload.particles());
                buf.writeBoolean(payload.hasUsb());
                buf.writeUtf(payload.usbName());
                buf.writeUtf(payload.ownerName());
                buf.writeBoolean(payload.open());
            }, buf -> new SpeakerGuiStatePayload(buf.readBlockPos(), buf.readUtf(), buf.readUtf(),
                    buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readVarInt(),
                    buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readUtf(),
                    buf.readUtf(), buf.readBoolean()));

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
