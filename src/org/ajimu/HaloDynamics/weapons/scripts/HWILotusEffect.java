package org.ajimu.HaloDynamics.weapons.scripts;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.EveryFrameWeaponEffectPlugin;
import com.fs.starfarer.api.combat.WeaponAPI;
import org.lazywizard.lazylib.MathUtils;

public class HWILotusEffect implements EveryFrameWeaponEffectPlugin {

    @Override
    public void advance(float amount, CombatEngineAPI engine, WeaponAPI weapon) {
        int frame = 0;
        if(weapon.getCooldownRemaining()>0){
            float level = weapon.getCooldownRemaining()/weapon.getCooldown();
            frame = 1+(int) MathUtils.clamp((float) Math.floor(4-4f*level),0,4);
        }
        if(weapon.getAnimation()!=null){
            weapon.getAnimation().setFrame(frame);
        }
    }
}
