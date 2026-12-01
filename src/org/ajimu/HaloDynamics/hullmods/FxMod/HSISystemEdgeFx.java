package org.ajimu.HaloDynamics.hullmods.FxMod;

import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.ShipAPI;
import org.ajimu.HaloDynamics.scripts.HSIRenderer.HSICombatRendererV2;
import org.ajimu.HaloDynamics.scripts.HSIRenderer.HSINormalDarkEdgeFxObject;

public class HSISystemEdgeFx extends BaseHullMod{

    @Override
    public void advanceInCombat(ShipAPI ship, float amount) {
        if(!ship.isAlive()) return;
        if(ship.getSystem()!=null){
            if(ship.getSystem().getEffectLevel()>0&&!ship.getCustomData().containsKey(HSINormalDarkEdgeFxObject.HSIDisplacerKey)){
                HSICombatRendererV2.getInstance().addFxObject(new HSINormalDarkEdgeFxObject(ship));
                ship.setCustomData(HSINormalDarkEdgeFxObject.HSIDisplacerKey, true);
            }else if(ship.getSystem().getEffectLevel()<=0&&ship.getCustomData().containsKey(HSINormalDarkEdgeFxObject.HSIDisplacerKey)){
                ship.getCustomData().remove(HSINormalDarkEdgeFxObject.HSIDisplacerKey);
            }
        }
    }
}
