package org.ajimu.HaloDynamics.hullmods.ShieldMod;

import com.fs.starfarer.api.combat.ShipAPI;
import org.ajimu.HaloDynamics.hullmods.HSITurbulanceShieldListenerV2;
import org.ajimu.HaloDynamics.kit.AjimusUtils;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;

public class HSIEnhancedShield extends HSIBaseShieldModEffect{
    protected static final float SHIELD_CAP = 30f;
    protected static final float SHIELD_RECOV = 40f;
    protected static final float SHIELD_REC_DELAY = 5f;

    @Override
    public void applyShieldModificationsAfterShipCreation(HSITurbulanceShieldListenerV2 shield) {
        shield.getStats().getShieldCap().modifyPercent(getStandardId(shield),SHIELD_CAP);
        shield.getStats().getShieldRecoveryRate().modifyPercent(getStandardId(shield),SHIELD_RECOV);
        shield.getStats().getShieldRegenCooldown().modifyFlat(getStandardId(shield),SHIELD_REC_DELAY);
    }

    @Override
    public String getDescriptionParam(int index, ShipAPI.HullSize hullSize) {
        if (index == 0)
            return (int) (SHIELD_CAP)+"%";
        if (index == 1)
            return (int) (SHIELD_RECOV) + "%";
        if (index == 2)
            return (int) (SHIELD_REC_DELAY)+"";
        return null;
    }

    @Override
    public boolean isApplicableToShip(ShipAPI ship) {
        return super.isApplicableToShip(ship)&& !AjimusUtils.hasIncompatible(Incompatible,spec,ship);
    }

    @Override
    public String getUnapplicableReason(ShipAPI ship) {
        if(!super.isApplicableToShip(ship)) {
            return super.getUnapplicableReason(ship);
        }else{
            return HSII18nUtil.getHullModString("HSIShieldModIncompatible");
        }
    }
}
