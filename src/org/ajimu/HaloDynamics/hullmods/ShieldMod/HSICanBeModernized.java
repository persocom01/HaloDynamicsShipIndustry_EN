package org.ajimu.HaloDynamics.hullmods.ShieldMod;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;

public class HSICanBeModernized extends HSIBaseShieldModEffect{

    @Override
    public void applyEffectsBeforeShipCreation(ShipAPI.HullSize hullSize, MutableShipStatsAPI stats, String id) {
        ShipVariantAPI v = stats.getVariant();
        if(v == null) return;
        if(v.getHullSpec().getBaseHullId().startsWith("HSI_Vision")){
            if(v.hasHullMod("HSI_Vision_Modernization")){
                if(v.getHullSpec().getBaseHullId().equals("HSI_Vision")){
                    v.setHullSpecAPI(Global.getSettings().getHullSpec("HSI_Vision_M"));
                    v.removePermaMod("HSI_TorpedoDesign");
                    v.removeMod("HSI_TorpedoDesign");
                }
            }else{
                if(v.getHullSpec().getBaseHullId().equals("HSI_Vision_M")){
                    v.setHullSpecAPI(Global.getSettings().getHullSpec("HSI_Vision"));
                }
            }
        }
    }
}
