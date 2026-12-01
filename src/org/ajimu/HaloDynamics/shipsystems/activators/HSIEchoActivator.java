package org.ajimu.HaloDynamics.shipsystems.activators;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import org.ajimu.HaloDynamics.hullmods.HSITurbulanceShieldListenerV2;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;
import org.lazywizard.lazylib.combat.AIUtils;
import org.magiclib.subsystems.MagicSubsystem;

import java.awt.*;

public class HSIEchoActivator extends MagicSubsystem {

    private HSITurbulanceShieldListenerV2 shield;
    public static final float RATIO = 0.05f;

    public HSIEchoActivator(ShipAPI ship,HSITurbulanceShieldListenerV2 shield) {
        super(ship);
        this.shield = shield;
    }

    public static final String KEY = "HSI_Echo";

    @Override
    public int getOrder() {
        return 30;
    }

    @Override
    public float getBaseActiveDuration() {
        return 0.1f;
    }

    @Override
    public float getBaseCooldownDuration() {
        return 30f;
    }

    @Override
    protected int getMaxCharges() {
        return 0;
    }

    @Override
    public float getOutDuration() {
        return 0.35f;
    }

    @Override
    public float getInDuration() {
        return 0.25f;
    }

    @Override
    public float getBaseChargeRechargeDuration() {
        return 30f;
    }

    public static final float RANGE = 2500;


    @Override
    public boolean shouldActivateAI(float amount) {
        boolean shouldDo = false;
        if(!canActivate()) return false;
        float shieldAboutToGet = 0;
        for(ShipAPI ally:AIUtils.getNearbyAllies(ship,RANGE)){
            if(HSITurbulanceShieldListenerV2.hasShield(ally)){
                HSITurbulanceShieldListenerV2 allyShield = HSITurbulanceShieldListenerV2.getInstance(ally);
                shieldAboutToGet+=allyShield.getShield().getCurrent()*RATIO;
            }
        }
        if((shield.getShield().getExtraShieldCap()-shield.getShield().getExtra()>=1000&&shield.getShield().getShieldLevel()<=0.5f&&shieldAboutToGet>0)||(shieldAboutToGet>=1500)){
            shouldDo = true;
        }
        return shouldDo;
    }

    @Override
    public void onActivate() {
        float shieldAboutToGet = 0;
        for(ShipAPI ally:AIUtils.getNearbyAllies(ship,RANGE)){
            if(HSITurbulanceShieldListenerV2.hasShield(ally)){
                HSITurbulanceShieldListenerV2 allyShield = HSITurbulanceShieldListenerV2.getInstance(ally);
                shieldAboutToGet+=allyShield.getShield().getCurrent()*RATIO;
            }
        }
        shield.getShield().addExtraShield(shieldAboutToGet);
    }

    public static final Color JITTER_COLOR = new Color(25, 171, 224, 55);
    public static final Color JITTER_UNDER_COLOR = new Color(25, 171, 224, 55);

    @Override
    public void advance(float amount, boolean isPaused) {
        if(!isPaused&&isOn()){
            float jitterLevel = (float) (Math.pow(getEffectLevel(), 2));
            ship.setJitter(this, JITTER_COLOR, jitterLevel, 1, 0, jitterLevel * 3f);
            ship.setJitterUnder(this, JITTER_UNDER_COLOR, jitterLevel, 15, 0f, 4f + jitterLevel * 3f);
        }
    }


    @Override
    public void onFinished() {
        float shieldAboutToGet = 0;
        for(ShipAPI ally:AIUtils.getNearbyAllies(ship,RANGE)){
            if(HSITurbulanceShieldListenerV2.hasShield(ally)){
                HSITurbulanceShieldListenerV2 allyShield = HSITurbulanceShieldListenerV2.getInstance(ally);
                shieldAboutToGet+=allyShield.getShield().getCurrent()*RATIO;
            }
        }
        shield.getShield().setExtra(shield.getShield().getExtra()+shieldAboutToGet);
    }

    @Override
    public String getDisplayText() {
        return HSII18nUtil.getShipSystemString("HSIEchoTitle");
    }

    private boolean weaponIsAvailable(WeaponAPI weapon){
        return weapon.isBeam()&&!weapon.isDecorative()&&(weapon.getId().startsWith("HSI_")||weapon.getId().startsWith("HWI_"))&&!weapon.isDisabled();
    }

}
