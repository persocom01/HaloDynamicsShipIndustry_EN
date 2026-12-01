package org.ajimu.HaloDynamics.shipsystems.activators;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.impl.campaign.ids.Personalities;
import org.ajimu.HaloDynamics.hullmods.SystemMod.HSIDeadEye;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;
import org.lazywizard.lazylib.MathUtils;
import org.magiclib.subsystems.MagicSubsystem;

import static org.ajimu.HaloDynamics.hullmods.SystemMod.HSIDeadEye.DAMAGE_EXTRA;

public class HSIDeadEyeActivator extends MagicSubsystem {

    private String id = "";
    private float range = 0;
    public HSIDeadEyeActivator(ShipAPI ship,String id){
        super(ship);
        this.id = id;
        float longest = 0;
        float shortest = 5000;
        for(WeaponAPI weapon:ship.getAllWeapons()){
            if(weapon.getType().equals(WeaponAPI.WeaponType.MISSILE)){
                continue;
            }
            if(weapon.getRange()>longest){
                longest = weapon.getRange();
            }
            if(weapon.getRange()<shortest){
                shortest = weapon.getRange();
            }
        }
        String personality = Personalities.STEADY;
        if(ship.getCaptain()!=null){
            personality = ship.getCaptain().getPersonalityAPI().getId();
        }
        switch (personality){
            case Personalities.RECKLESS -> {
                range = shortest*0.7f+longest*0.3f;
            }
            case Personalities.AGGRESSIVE -> {
                range = shortest*0.5f+longest*0.5f;
            }
            default -> {
                range = shortest*0.05f+longest*0.95f;
            }
        }
        range*=1.5f;

    }

    @Override
    public void advance(float amount, boolean isPaused) {
        if(!isPaused&&getEffectLevel()>0){
            ship.setCustomData(HSIDeadEye.KEY,true);
            ship.getMutableStats().getEnergyWeaponDamageMult().modifyMult(id,1+(DAMAGE_EXTRA*getEffectLevel()/100f));
            ship.getMutableStats().getBallisticWeaponDamageMult().modifyMult(id,1+(DAMAGE_EXTRA*getEffectLevel()/100f));
            ship.getMutableStats().getMissileWeaponDamageMult().modifyMult(id,1+(DAMAGE_EXTRA*getEffectLevel()/100f));
        }
        if(isOn()) {
            if (Global.getCombatEngine().getPlayerShip() == ship) {
                Global.getCombatEngine().maintainStatusForPlayerShip("HSIDeadEyeActivator",
                        "graphics/icons/hullsys/HSI_DeadEye.png", HSII18nUtil.getHullModString("HSIDeadEyeSystemName"), HSII18nUtil.getShipSystemString("HSIDeadEye"),
                        false);
            }
        }
    }

    @Override
    public void onFinished() {
        super.onFinished();
        ship.setCustomData(HSIDeadEye.KEY,false);
        ship.getMutableStats().getEnergyWeaponDamageMult().unmodify(id);
        ship.getMutableStats().getBallisticWeaponDamageMult().unmodify(id);
        ship.getMutableStats().getMissileWeaponDamageMult().unmodify(id);
    }


    @Override
    public float getBaseActiveDuration() {
        return 10f;
    }

    @Override
    public float getBaseCooldownDuration() {
        return 20f;
    }

    @Override
    public float getInDuration() {
        return 2f;
    }

    @Override
    public float getOutDuration() {
        return 2f;
    }

    @Override
    public int getOrder() {
        return 30;
    }

    @Override
    public boolean shouldActivateAI(float amount) {
        boolean shouldActivate = false;
        if(ship.getFluxLevel()<=0.75f&&ship.getShipTarget()!=null){
            if(MathUtils.getDistanceSquared(ship, ship.getShipTarget())<=range*range){
                shouldActivate = true;
            }
        }
        return shouldActivate;
    }

    @Override
    public String getDisplayText() {
        return HSII18nUtil.getHullModString("HSIDeadEyeSystemName");
    }
}
