package org.ajimu.HaloDynamics.shipsystems.scripts;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.impl.combat.BaseShipSystemScript;
import org.ajimu.HaloDynamics.hullmods.HSITurbulanceShieldListenerV2;

public class HSISuperShieldCharge extends BaseShipSystemScript {
    private ShipAPI ship;
    private CombatEngineAPI engine = Global.getCombatEngine();
    private HSITurbulanceShieldListenerV2 shield = null;
    private static final float SUPER_CHARGE_RATE = 0.1f;
    private static final float SUPER_CHARGE_HF_RATE = 1f;

    public void apply(MutableShipStatsAPI stats, String id, State state, float effectLevel) {
        if (stats.getEntity() instanceof ShipAPI) {
            ship = (ShipAPI) stats.getEntity();
        } else {
            return;
        }
        if(shield == null){
            if(ship.hasListenerOfClass(HSITurbulanceShieldListenerV2.class)){
                shield = ship.getListeners(HSITurbulanceShieldListenerV2.class).get(0);
            }
        }
        if(shield != null){
            shield.getShield().regenShield(SUPER_CHARGE_RATE*shield.getShield().getShieldCap()*engine.getElapsedInLastFrame(),true);
        }

    }

    public void unapply(MutableShipStatsAPI stats, String id) {
        if (stats.getEntity() instanceof ShipAPI) {
            ship = (ShipAPI) stats.getEntity();
        } else {
            return;
        }
        if(ship.hasListenerOfClass(HSITurbulanceShieldListenerV2.class)){
            shield = ship.getListeners(HSITurbulanceShieldListenerV2.class).get(0);
        }
    }

    @Override
    public boolean isUsable(ShipSystemAPI system, ShipAPI ship) {
        if(shield == null){
            if(ship.hasListenerOfClass(HSITurbulanceShieldListenerV2.class)){
                shield = ship.getListeners(HSITurbulanceShieldListenerV2.class).get(0);
            }
        }
        if(shield!=null){
            if(!system.isOn()) {
                return shield.getShield().getShieldLevel() < 1;
            }else{
                return true;
            }
        }
        return false;
    }
}
