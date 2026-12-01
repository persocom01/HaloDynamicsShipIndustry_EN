package org.ajimu.HaloDynamics.hullmods.ShieldMod;

import com.fs.starfarer.api.combat.ShipAPI;
import org.ajimu.HaloDynamics.hullmods.HSITurbulanceShieldListenerV2;

public class HSIOutdateShield extends HSIBaseShieldModEffect{

    protected static final float SHIELD_CAP_PENALTY = 0.85f;
    protected static final float SHIELD_REG_PENALTY = 0.7f;
    //protected static final float SHIELD_DEBUFF = 0.1f;
    @Override
    public void applyShieldModificationsAfterShipCreation(HSITurbulanceShieldListenerV2 shield) {
        shield.getStats().getShieldCap().modifyMult(getStandardId(shield),1f-SHIELD_CAP_PENALTY);
        shield.getStats().getShieldRegen().modifyMult(getStandardId(shield),1f-SHIELD_REG_PENALTY);
    }

    @Override
    public String getDescriptionParam(int index, ShipAPI.HullSize hullSize) {
        if(index == 0) return (int)(SHIELD_CAP_PENALTY*100f)+"%";
        if(index == 1) return (int)(SHIELD_REG_PENALTY*100f)+"%";
        //if(index == 1) return (int)(SHIELD_DEBUFF*100f)+"%";
        return null;
    }
}
