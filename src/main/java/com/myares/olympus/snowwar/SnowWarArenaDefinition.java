/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar;

public final class SnowWarArenaDefinition {
    private final int id;
    private final String name;
    private final String modelName;
    private final boolean official;

    public SnowWarArenaDefinition(int id, String name, String modelName, boolean official) {
        this.id = id;
        this.name = name;
        this.modelName = modelName;
        this.official = official;
    }

    public int id() {
        return this.id;
    }

    public String name() {
        return this.name;
    }

    public String modelName() {
        return this.modelName;
    }

    public boolean official() {
        return this.official;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SnowWarArenaDefinition)) return false;
        SnowWarArenaDefinition other = (SnowWarArenaDefinition) o;
        return this.id == other.id
                && java.util.Objects.equals(this.name, other.name)
                && java.util.Objects.equals(this.modelName, other.modelName)
                && this.official == other.official;
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(id, name, modelName, official);
    }

    @Override
    public String toString() {
        return "SnowWarArenaDefinition[id=" + this.id + ", name=" + this.name + ", modelName=" + this.modelName + ", official=" + this.official + "]";
    }
}
