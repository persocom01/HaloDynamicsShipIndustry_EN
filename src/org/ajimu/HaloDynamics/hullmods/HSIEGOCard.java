package org.ajimu.HaloDynamics.hullmods;

public class HSIEGOCard {
    public String id;
    public int lv;
    public boolean isSpecific = false;
    public String SpecificId = "";

    public HSIEGOCard(String id, int lv, boolean isSpecific, String SpecificId) {
        this.id = id;
        this.lv = lv;
        this.isSpecific = isSpecific;
        this.SpecificId = SpecificId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof HSIEGOCard)) return false;
        HSIEGOCard other = (HSIEGOCard) o;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return id == null ? 0 : id.hashCode();
    }
}