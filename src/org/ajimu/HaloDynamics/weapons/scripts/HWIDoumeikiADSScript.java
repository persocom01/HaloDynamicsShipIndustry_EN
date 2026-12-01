package org.ajimu.HaloDynamics.weapons.scripts;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.EveryFrameWeaponEffectPlugin;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.util.IntervalUtil;

public class HWIDoumeikiADSScript implements EveryFrameWeaponEffectPlugin {

    private float AMMO_REGEN = 0.25f;
    private int AMMO_MAX = 4;
    private IntervalUtil AMMO_RELOAD = new IntervalUtil(1f,1f);
    private IntervalUtil SCAN = new IntervalUtil(0.05f,0.08f);

    @Override
    public void advance(float amount, CombatEngineAPI engine, WeaponAPI weapon) {
        if(AMMO_MAX<8&&weapon.getSlot().getWeaponType().equals(WeaponAPI.WeaponType.MISSILE)){
            AMMO_MAX = 8;
        }
        if(weapon.getAmmo()<AMMO_MAX){
            if(weapon.getShip().getFluxTracker().getMaxFlux()-weapon.getShip().getCurrFlux()>=weapon.getFluxCostToFire()){
                AMMO_RELOAD.advance(amount*AMMO_REGEN);
                if(AMMO_RELOAD.intervalElapsed()){
                    weapon.getAmmoTracker().addOneAmmo();
                }
            }
        }
        if(weapon.getAmmoTracker().getAmmo()>0){
            HWIADSData data = HWIADSData.generateADSData(weapon.getShip(),engine);
            if(data.dataUnits.isEmpty()) return;
        }
    }




}
