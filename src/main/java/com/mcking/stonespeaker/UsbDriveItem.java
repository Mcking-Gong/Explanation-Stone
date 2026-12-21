package com.mcking.stonespeaker;

import java.util.List;

import com.mcking.stonespeaker.client.ClientHooks;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** U 盘：右键空气打开歌单编辑界面；右键讲解石插入歌单。 */
public class UsbDriveItem extends Item {
    public static final String NAME_PREFIX = "U盘#";

    public UsbDriveItem(Properties properties) {
        super(properties);
    }

    /** 从物品显示名/自定义名里取出“编号”部分（去掉 U盘# 前缀）。 */
    public static String stripPrefix(String display) {
        if (display == null) {
            return "";
        }
        String value = display.trim();
        for (String prefix : new String[]{"U盘#", "U 盘#", "USB #", "USB#"}) {
            if (value.startsWith(prefix)) {
                return value.substring(prefix.length()).trim();
            }
        }
        return value;
    }

    public static String numberFromComponent(Component name) {
        return name == null ? "" : stripPrefix(name.getString());
    }

    public static void applyNumber(ItemStack stack, String number) {
        if (number == null || number.isEmpty()) {
            stack.remove(DataComponents.CUSTOM_NAME);
        } else {
            stack.set(DataComponents.CUSTOM_NAME, Component.literal(NAME_PREFIX + number));
        }
    }

    /** 方块界面里改了 U 盘编号时，把身上对应的 U 盘物品名也同步改掉。 */
    public static void renameMatching(Player player, List<String> tracks, String number) {
        for (ItemStack stack : player.getInventory().items) {
            if (matches(stack, tracks)) {
                applyNumber(stack, number);
                return;
            }
        }
        for (ItemStack stack : player.getInventory().offhand) {
            if (matches(stack, tracks)) {
                applyNumber(stack, number);
                return;
            }
        }
    }

    private static boolean matches(ItemStack stack, List<String> tracks) {
        return stack.getItem() instanceof UsbDriveItem && ModComponents.getPlaylist(stack).equals(tracks);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            ClientHooks.openUsbScreen(stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return !ModComponents.getPlaylist(stack).isEmpty();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context,
                                List<Component> tooltip, TooltipFlag flag) {
        int count = ModComponents.getPlaylist(stack).size();
        tooltip.add(Component.translatable("tooltip.explainationstone.usb_tracks", count)
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.explainationstone.usb_hint")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
