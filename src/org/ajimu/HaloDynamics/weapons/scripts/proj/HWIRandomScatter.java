package org.ajimu.HaloDynamics.weapons.scripts.proj;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.OnFireEffectPlugin;
import com.fs.starfarer.api.combat.WeaponAPI;
import org.lazywizard.lazylib.VectorUtils;

public class HWIRandomScatter implements OnFireEffectPlugin {


    @Override
    public void onFire(DamagingProjectileAPI projectile, WeaponAPI weapon, CombatEngineAPI engine) {
        float aim = (float) (0.5f-Math.random())*20f;
        projectile.setFacing(aim+projectile.getFacing());
        VectorUtils.rotate(projectile.getVelocity(),aim);
    }
}
