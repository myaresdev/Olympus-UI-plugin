package com.myares.olympus.rarevalues;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import gnu.trove.map.hash.TIntObjectHashMap;

public class RareValuesComposer extends MessageComposer {
    private final TIntObjectHashMap<int[]> values;

    public RareValuesComposer(TIntObjectHashMap<int[]> values) {
        this.values = values;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(RareValuesCatalog.RARE_VALUES);
        this.response.appendInt(this.values.size());

        for (int spriteId : this.values.keys()) {
            int[] value = this.values.get(spriteId);

            this.response.appendInt(spriteId);
            this.response.appendInt(value[0]);
            this.response.appendInt(value[1]);
            this.response.appendInt(value[2]);
        }

        return this.response;
    }
}
