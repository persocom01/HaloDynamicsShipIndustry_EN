package org.ajimu.HaloDynamics.ai.HSIWeaponAI;

import com.fs.starfarer.api.combat.WeaponAPI;

public class HSIDensityPDAI extends HSIBaseAutoFirePlugin {

    private float range;

    public HSIDensityPDAI(WeaponAPI weapon){
        super(weapon);
        range = weapon.getRange();
    }

    @Override
    public void advance(float amount) {
        super.advance(amount);
    }
}
