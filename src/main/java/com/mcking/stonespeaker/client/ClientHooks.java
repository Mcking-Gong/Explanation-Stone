package com.mcking.stonespeaker.client;

import com.mcking.stonespeaker.SpeakerGuiActionPayload;
import com.mcking.stonespeaker.SpeakerGuiStatePayload;
import com.mcking.stonespeaker.SpeakerScreen;
import com.mcking.stonespeaker.UsbScreen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** 客户端专用入口，避免服务端加载 Screen 类。 */
public final class ClientHooks {
    private ClientHooks() {
    }

    public static void openUsbScreen(ItemStack stack) {
        Minecraft.getInstance().setScreen(new UsbScreen(stack));
    }

    public static void handleSpeakerRightClick(BlockPos pos, Player player) {
        SpeakerGuiStatePayload state = ClientSpeakerStates.get(pos);
        String mode = state != null ? state.actionMode() : "open_gui";
        if (Screen.hasControlDown() || player.isCrouching() || "open_gui".equals(mode)) {
            // 由服务端判断锁定权限后再打开界面
            PacketDistributor.sendToServer(new SpeakerGuiActionPayload(pos, "request_open", ""));
        } else {
            PacketDistributor.sendToServer(new SpeakerGuiActionPayload(pos, "right_click", ""));
        }
    }

    public static void onSpeakerState(SpeakerGuiStatePayload payload) {
        ClientSpeakerStates.put(payload.pos(), payload);
        Minecraft minecraft = Minecraft.getInstance();
        if (payload.open()) {
            minecraft.setScreen(new SpeakerScreen(payload.pos()));
        } else if (minecraft.screen instanceof SpeakerScreen screen
                && screen.getPos().equals(payload.pos())) {
            screen.onState(payload);
        }
    }
}
