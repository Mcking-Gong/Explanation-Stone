package com.mcking.stonespeaker.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.mcking.stonespeaker.SpeakerGuiStatePayload;

import net.minecraft.core.BlockPos;

/** 客户端缓存的方块 GUI 状态。 */
public final class ClientSpeakerStates {
    private static final Map<BlockPos, SpeakerGuiStatePayload> STATES = new ConcurrentHashMap<>();

    private ClientSpeakerStates() {
    }

    public static void put(BlockPos pos, SpeakerGuiStatePayload state) {
        STATES.put(pos.immutable(), state);
    }

    public static SpeakerGuiStatePayload get(BlockPos pos) {
        return STATES.get(pos);
    }
}
