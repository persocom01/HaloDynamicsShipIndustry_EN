package org.ajimu.HaloDynamics.hullmods.WeaponMod;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.util.Misc;
import org.lazywizard.lazylib.MathUtils;

public class HSIProtocalAssault extends HSIBaseWeaponModEffect{
    protected static final float BUFF = 15f;
    protected static final float DAMAGE_REDUCTION = 0.12f;
    protected static final int RANGE_LOW = 600;
    protected static final int RANGE_HIGH = 1200;

    protected static final float lim = 0.6f;

    @Override
    public void advanceInCombat(ShipAPI ship, float amount) {
        float level = Math.min(1,ship.getFluxLevel()/lim);
        ship.getMutableStats().getBallisticRoFMult().modifyPercent(getStandardId(ship),BUFF*level);
        ship.getMutableStats().getEnergyRoFMult().modifyPercent(getStandardId(ship),BUFF*level);

        if(ship.getShipTarget()!=null){
            float dist = Misc.getDistance(ship.getLocation(),ship.getShipTarget().getLocation())-ship.getCollisionRadius()-ship.getShipTarget().getCollisionRadius();
            float frac = 0;
            if(dist<600){
                frac = 1;
            }else if(dist<1200){
                frac = 1f-(dist-RANGE_LOW)/(RANGE_HIGH-RANGE_LOW);
            }
            MathUtils.clamp(frac,0,1);
            ship.getMutableStats().getShieldDamageTakenMult().modifyMult(getStandardId(ship),1f-frac*DAMAGE_REDUCTION);
            ship.getMutableStats().getHullDamageTakenMult().modifyMult(getStandardId(ship),1f-frac*DAMAGE_REDUCTION);
            ship.getMutableStats().getArmorDamageTakenMult().modifyMult(getStandardId(ship),1f-frac*DAMAGE_REDUCTION);
        }

        if(isSMod(ship)){
            ship.getMutableStats().getBallisticWeaponFluxCostMod().modifyMult(getStandardId(ship),(100f-BUFF*level)/100f);
            ship.getMutableStats().getEnergyWeaponFluxCostMod().modifyPercent(getStandardId(ship),(100f-BUFF*level)/100f);
        }

        //ship.getMutableStats().getBallisticWeaponFluxCostMod().modifyMult(getStandardId(ship),(100f-BUFF*level)/100f);
        //ship.getMutableStats().getEnergyWeaponFluxCostMod().modifyPercent(getStandardId(ship),(100f-BUFF*level)/100f);

    }

    @Override
    public boolean hasSModEffect() {
        return true;
    }


    @Override
    public String getSModDescriptionParam(int index, ShipAPI.HullSize hullSize, ShipAPI ship) {
        if(index == 0) return (int)BUFF+"%";
        return null;
    }

    @Override
    public String getDescriptionParam(int index, ShipAPI.HullSize hullSize) {
        if(index==0) return (int)BUFF+"%";
        if(index==1) return (int)(lim*100f)+"%";
        if(index==2) return (int)(DAMAGE_REDUCTION*100f)+"%";
        if(index==3) return (int)(RANGE_LOW)+"";
        if(index==4) return (int)(RANGE_HIGH)+"";
        return null;
    }

}
