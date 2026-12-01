package org.ajimu.HaloDynamics.hullmods.ShieldMod;

import com.fs.starfarer.api.combat.ShipAPI;
import org.ajimu.HaloDynamics.hullmods.HSITurbulanceShieldListenerV2;

import java.util.HashMap;
import java.util.Map;

public class HSIArmoredShield extends HSIBaseShieldModEffect{

    protected static Map<ShipAPI.HullSize,Float> ARMOR_VALUE = new HashMap<>();
    static{
        ARMOR_VALUE.put(ShipAPI.HullSize.FRIGATE,200f);
        ARMOR_VALUE.put(ShipAPI.HullSize.DESTROYER,200f);
        ARMOR_VALUE.put(ShipAPI.HullSize.CRUISER,200f);
        ARMOR_VALUE.put(ShipAPI.HullSize.CAPITAL_SHIP,200f);
    }

    //protected static final float SHIELD_DEBUFF = 0.1f;
    @Override
    public void applyShieldModificationsAfterShipCreation(HSITurbulanceShieldListenerV2 shield) {
        shield.getShield().setEngageArmorProcess(true);
        shield.getStats().getShieldArmorValue().modifyFlat(getStandardId(shield),getAromorValueFlat(shield.getShip().getHullSize()));
        //shield.getStats().getShieldCap().modifyMult(getStandardId(shield),(1-SHIELD_DEBUFF));
    }

    @Override
    public String getDescriptionParam(int index, ShipAPI.HullSize hullSize) {
        if(index == 0) return (int)getAromorValueFlat(hullSize)+"";
        //if(index == 1) return (int)(SHIELD_DEBUFF*100f)+"%";
        return null;
    }

    protected static float getAromorValueFlat(ShipAPI.HullSize hullsize){
        return ARMOR_VALUE.get(hullsize);
    }
}
