package org.ajimu.HaloDynamics.shipsystems.activators;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.BeamEffectPlugin;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.loading.BeamWeaponSpecAPI;
import com.fs.starfarer.api.util.IntervalUtil;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;
import org.lazywizard.lazylib.combat.AIUtils;
import org.magiclib.subsystems.MagicSubsystem;

import java.util.*;

public class HSIHarmonyFocusActivator extends MagicSubsystem {
    private float maxRangeSelf = 0;
    private float minRangeSelf = 1000;

    public HSIHarmonyFocusActivator(ShipAPI ship) {
        super(ship);
        for (WeaponAPI weapon : ship.getAllWeapons()) {
            if(weapon.isBeam()&&!weapon.isDecorative()&&(weapon.getId().startsWith("HSI_")||weapon.getId().startsWith("HWI_"))&&!weapon.isDisabled()) {
                float range = weapon.getRange();
                if (maxRangeSelf < range)
                    maxRangeSelf = range;
                if (minRangeSelf > range)
                    minRangeSelf = range;
            }
        }
    }

    public static final String KEY = "HSI_HarmonyFocus";

    @Override
    public int getOrder() {
        return 30;
    }

    @Override
    public float getBaseActiveDuration() {
        return 10f;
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
        return 1f;
    }

    @Override
    public float getInDuration() {
        return 1f;
    }

    @Override
    public float getBaseChargeRechargeDuration() {
        return 30f;
    }

    private IntervalUtil threatChecker = new IntervalUtil(0.05f, 0.1f);

    private Map<WeaponAPI, Set<BeamEffectPlugin>> effectMap = new HashMap<>();

    @Override
    public boolean shouldActivateAI(float amount) {
        boolean shouldDo = false;
        if(!canActivate()) return false;
        threatChecker.advance(amount);
        int score = 0;
        if(threatChecker.intervalElapsed()){
            if(!AIUtils.getNearbyEnemies(ship,maxRangeSelf).isEmpty()){
                score+=8;
            }
            for(WeaponAPI weapon:ship.getAllWeapons()){
                if(weaponIsAvailable(weapon)){
                    if(weapon.isFiring()){
                        score+=weapon.getSize().ordinal();
                    }
                }
            }
            if(ship.getFluxLevel()<=0.5f){
                score+=3;
            }
        }
        return score>=10;
    }

    @Override
    public void onActivate() {
        for(WeaponAPI weapon:ship.getAllWeapons()){
            if(weaponIsAvailable(weapon)){
                Set<String> WEAPON_IDS = new HashSet<>();
                Set<BeamEffectPlugin> plugins = new HashSet<>();
                for(WeaponAPI w:ship.getAllWeapons()){
                    if(weaponIsAvailable(w)){
                        for(String tag:w.getSpec().getTags()){
                            if(tag.startsWith("HSI_Harmony_Type_")){
                                if(!WEAPON_IDS.contains(tag)){
                                    if(((BeamWeaponSpecAPI)w.getSpec()).getBeamEffect()!=null) {
                                        try {
                                            plugins.add(((BeamWeaponSpecAPI) w.getSpec()).getBeamEffect().getClass().newInstance());
                                            WEAPON_IDS.add(tag);
                                            //Global.getLogger(this.getClass()).info("Added "+((BeamWeaponSpecAPI)weapon.getSpec()).getBeamEffect().getClass().getName());
                                        } catch (InstantiationException | IllegalAccessException e) {
                                            throw new RuntimeException(e);
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                effectMap.put(weapon,plugins);
            }
        }
    }

    @Override
    public void advance(float amount, boolean isPaused) {
        if(!isPaused&&isOn()){
            //ship.setCustomData(HSIIds.HullMod.SHARED_BEAM_EFFECT,true);
            if(ship == Global.getCombatEngine().getPlayerShip()){
                    addStatus();
            }
            for(WeaponAPI weapon:effectMap.keySet()){
                weapon.setGlowAmount(getEffectLevel()*0.5f,((BeamWeaponSpecAPI)weapon.getSpec()).getFringeColor());
                if(!weapon.getBeams().isEmpty()) {
                    for (BeamEffectPlugin plugin : effectMap.get(weapon)) {
                        for(BeamAPI beam:weapon.getBeams()) {
                            //beam.getDamage().getModifier().modifyMult("HSI_Harmony",0.5f);
                            //Global.getLogger(this.getClass()).info("Running "+plugin.getClass().getName());
                            plugin.advance(amount, Global.getCombatEngine(), beam);
                        }
                    }

                }
            }
        }
    }

    protected void addStatus() {
        String content = HSII18nUtil.getShipSystemString("HSIHarmonyFocusContent0");
        Global.getCombatEngine().maintainStatusForPlayerShip("HSIHarmonyFocusContent",
                "graphics/icons/hullsys/high_energy_focus.png", HSII18nUtil.getShipSystemString("HSIHarmonyFocusTitle"), content,
                false);
    }

    @Override
    public void onFinished() {
        for(WeaponAPI weapon:effectMap.keySet()){
            if(!weapon.getBeams().isEmpty()) {
                for (BeamEffectPlugin plugin : effectMap.get(weapon)) {
                    for(BeamAPI beam:weapon.getBeams()) {
                        beam.getDamage().getModifier().unmodify("HSI_Harmony");
                    }
                }

            }
        }
        effectMap.clear();
    }

    @Override
    public String getDisplayText() {
        return HSII18nUtil.getShipSystemString("HSIHarmonyFocusTitle");
    }

    private boolean weaponIsAvailable(WeaponAPI weapon){
        return weapon.isBeam()&&!weapon.isDecorative()&&(weapon.getId().startsWith("HSI_")||weapon.getId().startsWith("HWI_"))&&!weapon.isDisabled()&&!weapon.getSpec().hasTag("HSI_ignore_shared_beam_effect");
    }

}
