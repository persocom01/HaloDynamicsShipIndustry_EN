package org.ajimu.HaloDynamics.weapons.scripts.beam;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.BeamEffectPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;

public class HWISlicingBeam implements BeamEffectPlugin {
    public static final float ARC = 60f;

    public void advance(float amount, CombatEngineAPI engine, BeamAPI beam) {
        if (engine.isPaused())
            return;
        float turnRate = ARC/beam.getWeapon().getSpec().getBurstDuration();
        if(beam.getBrightness()<=0&&beam.getWeapon().getBurstFireTimeRemaining()>0){
            beam.getWeapon().setCurrAngle(beam.getWeapon().getCurrAngle()-ARC/2);
        }else{
            beam.getWeapon().setCurrAngle(beam.getWeapon().getCurrAngle()+amount*turnRate);
        }
    }
}
