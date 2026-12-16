package com.iafenvoy.stellar.runtime.sky;

import com.iafenvoy.stellar.Stellar;
import com.iafenvoy.stellar.runtime.universe.State;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;

final class SkySavedData extends SavedData {
    static final SavedDataType<SkySavedData> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(Stellar.MOD_ID, "universe_v3"), () -> new SkySavedData(new SkySave("", Map.of())), SkySave.CODEC.xmap(SkySavedData::new, data -> data.snapshot));
    private SkySave snapshot;

    private SkySavedData(SkySave snapshot) {
        this.snapshot = snapshot;
    }

    String profileOverride() {
        return this.snapshot.override();
    }

    State state(String key) {
        return this.snapshot.states().get(key);
    }

    void setProfileOverride(String override) {
        this.snapshot = new SkySave(override, this.snapshot.states());
        this.setDirty();
    }

    void updateStates(Map<String, State> states) {
        SkySave previous = this.snapshot;
        Map<String, State> merged = new HashMap<>(previous.states());
        merged.putAll(states);
        this.snapshot = new SkySave(previous.override(), Map.copyOf(merged));
        this.setDirty();
    }
}
