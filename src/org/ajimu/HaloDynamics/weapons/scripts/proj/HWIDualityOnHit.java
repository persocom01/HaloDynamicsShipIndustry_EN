package org.ajimu.HaloDynamics.weapons.scripts.proj;

import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import org.lwjgl.util.vector.Vector2f;

public class HWIDualityOnHit implements OnHitEffectPlugin{

    private static final float DAMAGE = 50f;
    private static final DamageType type = DamageType.FRAGMENTATION;

    public void onHit(DamagingProjectileAPI projectile, CombatEntityAPI target, Vector2f point, boolean shieldHit,
                      ApplyDamageResultAPI damageResult, CombatEngineAPI engine) {
        boolean shouldApply = target instanceof ShipAPI&&((ShipAPI) target).getHullSize().ordinal()<3;
        if(shouldApply){
            engine.applyDamage(projectile, target, point,
                    DAMAGE, type, 0f, false, false, projectile.getSource(), true);
        }
    }
}
