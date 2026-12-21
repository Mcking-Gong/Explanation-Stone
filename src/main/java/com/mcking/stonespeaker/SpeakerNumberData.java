package com.mcking.stonespeaker;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** 世界级编号分配器：始终分配当前未被占用的最小正整数，拆掉的编号会被回收。 */
public class SpeakerNumberData extends SavedData {
    private static final String DATA_NAME = "explainationstone_speaker_numbers";
    private final Set<Integer> used = new HashSet<>();

    public int claimNumber() {
        int value = 1;
        while (this.used.contains(value)) {
            value++;
        }
        this.used.add(value);
        this.setDirty();
        return value;
    }

    public void release(int value) {
        if (value > 0 && this.used.remove(value)) {
            this.setDirty();
        }
    }

    public void markUsed(int value) {
        if (value > 0 && this.used.add(value)) {
            this.setDirty();
        }
    }

    public static SpeakerNumberData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(SpeakerNumberData::new, SpeakerNumberData::load), DATA_NAME);
    }

    public static SpeakerNumberData load(CompoundTag tag, HolderLookup.Provider registries) {
        SpeakerNumberData data = new SpeakerNumberData();
        if (tag.contains("Used")) {
            for (int value : tag.getIntArray("Used")) {
                if (value > 0) {
                    data.used.add(value);
                }
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("Used", new IntArrayTag(this.used.stream().mapToInt(Integer::intValue).sorted().toArray()));
        return tag;
    }
}
