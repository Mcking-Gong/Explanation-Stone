package com.mcking.stonespeaker;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** 讲解石 / 颂美铃保存的播放设置与插入的 U 盘歌单。 */
public class SpeakerBlockEntity extends BlockEntity {
    private List<String> tracks = List.of();
    private String playMode = "list";
    private String actionMode = "open_gui";
    private String redstoneMode = "toggle_switch";
    private int range = 16;
    private boolean locked = false;
    private boolean particles = true;
    private String customName = "";
    private String usbName = "";
    private boolean hasUsb = false;
    private String owner = "";
    private String ownerName = "";
    private int autoNumber = 0;
    private boolean playing = false;
    private boolean paused = false;

    public SpeakerBlockEntity(BlockPos pos, BlockState state) {
        super(StoneSpeaker.SPEAKER_BE.get(), pos, state);
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        // 旧版本方块的编号是历史编号，进入世界时登记进编号池，避免新方块撞号
        if (level instanceof ServerLevel serverLevel && this.autoNumber == 0) {
            try {
                int legacy = Integer.parseInt(this.customName.trim());
                if (legacy > 0) {
                    this.autoNumber = legacy;
                    SpeakerNumberData.get(serverLevel).markUsed(legacy);
                }
            } catch (NumberFormatException ignored) {
            }
        }
    }

    public List<String> getTracks() {
        return tracks;
    }

    public String getPlayMode() {
        return playMode;
    }

    public String getActionMode() {
        return actionMode;
    }

    public String getRedstoneMode() {
        return redstoneMode;
    }

    public int getRange() {
        return range;
    }

    public boolean isLocked() {
        return locked;
    }

    public boolean hasParticles() {
        return particles;
    }

    public String getCustomName() {
        return customName;
    }

    public String getUsbName() {
        return usbName;
    }

    public boolean hasUsb() {
        return hasUsb;
    }

    public String getOwner() {
        return owner;
    }

    public void setOwner(String owner) {
        this.owner = owner == null ? "" : owner;
        this.setChanged();
    }

    public String getOwnerName() {
        return ownerName;
    }

    public void setOwnerName(String ownerName) {
        this.ownerName = ownerName == null ? "" : ownerName;
        this.setChanged();
    }

    public int getAutoNumber() {
        return autoNumber;
    }

    public void setAutoNumber(int autoNumber) {
        this.autoNumber = autoNumber;
        this.setChanged();
    }

    public boolean isPlaying() {
        return playing;
    }

    public boolean isPaused() {
        return paused;
    }

    public void setTracks(List<String> newTracks) {
        this.tracks = List.copyOf(newTracks);
        this.setChanged();
    }

    public void setCustomName(String name) {
        this.customName = name == null ? "" : name;
        this.setChanged();
    }

    public void setUsb(List<String> newTracks, String newUsbName) {
        this.tracks = List.copyOf(newTracks);
        this.usbName = newUsbName == null ? "" : newUsbName;
        this.hasUsb = true;
        this.setChanged();
    }

    public void clearUsb() {
        this.tracks = List.of();
        this.usbName = "";
        this.hasUsb = false;
        this.setChanged();
    }

    public void setUsbName(String name) {
        this.usbName = name == null ? "" : name;
        this.setChanged();
    }

    public void applyGuiSettings(String name, String playMode, String actionMode, String redstoneMode,
                                 int range, boolean locked, boolean particles) {
        this.customName = name == null ? "" : name;
        this.playMode = playMode;
        this.actionMode = actionMode;
        this.redstoneMode = redstoneMode;
        this.range = range;
        this.locked = locked;
        this.particles = particles;
        this.setChanged();
    }

    public void setPlaying(boolean value) {
        this.playing = value;
        if (!value) {
            this.paused = false;
        }
    }

    public void setPaused(boolean value) {
        this.paused = value;
    }

    public boolean hasTracks() {
        return !this.tracks.isEmpty();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Tracks", String.join("\n", this.tracks));
        tag.putString("PlayMode", this.playMode);
        tag.putString("ActionMode", this.actionMode);
        tag.putString("RedstoneMode", this.redstoneMode);
        tag.putInt("Range", this.range);
        tag.putBoolean("Locked", this.locked);
        tag.putBoolean("Particles", this.particles);
        tag.putString("CustomName", this.customName);
        tag.putString("UsbName", this.usbName);
        tag.putBoolean("HasUsb", this.hasUsb);
        tag.putString("Owner", this.owner);
        tag.putString("OwnerName", this.ownerName);
        tag.putInt("AutoNumber", this.autoNumber);
        tag.putBoolean("GuiV2", true);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        String raw = tag.getString("Tracks");
        List<String> loaded = new ArrayList<>();
        if (!raw.isEmpty()) {
            for (String part : raw.split("\n")) {
                if (!part.isBlank()) {
                    loaded.add(part);
                }
            }
        }
        this.tracks = List.copyOf(loaded);
        this.playMode = tag.contains("PlayMode") ? tag.getString("PlayMode") : "list";
        this.redstoneMode = tag.contains("RedstoneMode") ? tag.getString("RedstoneMode") : "toggle_switch";
        this.range = tag.contains("Range") ? tag.getInt("Range") : 16;
        if (tag.getBoolean("GuiV2")) {
            this.actionMode = tag.contains("ActionMode") ? tag.getString("ActionMode") : "open_gui";
            this.locked = tag.getBoolean("Locked");
            this.particles = !tag.contains("Particles") || tag.getBoolean("Particles");
            this.customName = tag.getString("CustomName");
            this.usbName = tag.getString("UsbName");
            this.hasUsb = tag.getBoolean("HasUsb");
            this.owner = tag.getString("Owner");
            this.ownerName = tag.getString("OwnerName");
            this.autoNumber = tag.getInt("AutoNumber");
        } else {
            // 旧版本数据迁移：右键改为打开界面
            this.actionMode = "open_gui";
            this.locked = false;
            this.particles = true;
            this.customName = "";
            this.usbName = "";
            this.hasUsb = false;
            this.owner = "";
            this.ownerName = "";
            this.autoNumber = 0;
        }
    }
}
