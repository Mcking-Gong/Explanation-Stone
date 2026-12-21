package com.mcking.stonespeaker;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** 世界级的讲解石/颂美铃编号计数器，放置方块时自动递增。 */
public class SpeakerNumberData extends SavedData {
    private static final String DATA_NAME = "explainationstone_speaker_numbers";
    private int next = 1;

    public int nextNumber() {
        int value = this.next;
        this.next++;
        this.setDirty();
        return value;
    }

    public static SpeakerNumberData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(SpeakerNumberData::new, SpeakerNumberData::load), DATA_NAME);
    }

    public static SpeakerNumberData load(CompoundTag tag, HolderLookup.Provider registries) {
        SpeakerNumberData data = new SpeakerNumberData();
        data.next = Math.max(1, tag.getInt("Next"));
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("Next", this.next);
        return tag;
    }
}
