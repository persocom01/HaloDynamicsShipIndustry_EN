package org.ajimu.HaloDynamics.hullmods.WeaponMod;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;

public class HSIProtocalEclipse extends HSIBaseWeaponModEffect
{
    public static final float FIGHTER_REFIT_SPEED_BONUS = 10f;
    public static final float FIGHTER_SPEED_BONUS = 15f;
    public static final float FIGHTER_THRESHOLD_LIMIT = 400f;
    public static final float FIGHTER_THRESHOLD_DAMAGE_REDUCTION = 80f;

    @Override
    public void upgrade(MutableShipStatsAPI stats)
    {
        super.upgrade(stats);
        stats.getFighterRefitTimeMult().modifyMult(spec.getId(), 1f - FIGHTER_REFIT_SPEED_BONUS / 100f);
    }

    @Override
    public void applyEffectsToFighterSpawnedByShip(ShipAPI fighter, ShipAPI ship, String id)
    {
        fighter.getMutableStats().getMaxSpeed().modifyPercent(id, FIGHTER_SPEED_BONUS);
        if(isSMod(ship)){
            fighter.setNextHitHullDamageThresholdMult(FIGHTER_THRESHOLD_LIMIT,(1f-FIGHTER_THRESHOLD_DAMAGE_REDUCTION/100f));
        }
    }

    @Override
    public String getDescriptionParam(int index, ShipAPI.HullSize hullSize, ShipAPI ship)
    {
        if (index == 0) return (int)FIGHTER_REFIT_SPEED_BONUS + "%";
        if (index == 1) return (int)FIGHTER_SPEED_BONUS + "%";
        return null;
    }

    @Override
    public boolean hasSModEffect() {
        return super.hasSModEffect();
    }

    @Override
    public String getSModDescriptionParam(int index, ShipAPI.HullSize hullSize, ShipAPI ship)
    {
        if (index == 0) return (int)FIGHTER_THRESHOLD_LIMIT+"";
        if (index == 1) return (int)FIGHTER_THRESHOLD_DAMAGE_REDUCTION + "%";
        return null;
    }
}
