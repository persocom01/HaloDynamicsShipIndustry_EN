package org.ajimu.HaloDynamics.weapons.scripts.beam;

import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.util.IntervalUtil;
import com.fs.starfarer.api.util.Misc;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.combat.AIUtils;
import org.lwjgl.util.vector.Vector2f;

public class HWIGuardianEveryframeEffect implements EveryFrameWeaponEffectPlugin {
    private final IntervalUtil aiInterval = new IntervalUtil(0.06f, 0.12f);
    private CombatEntityAPI C0 = null, C1 = null, C2 = null;
    private float score0 = INITSCORE, score1 = INITSCORE, score2 = INITSCORE;
    private static float INITSCORE = 4000000;

    @Override
    public void advance(float amount, CombatEngineAPI engine, WeaponAPI weapon) {
        aiInterval.advance(amount);
        if (aiInterval.intervalElapsed()) {
            if (C0!=null&&(C0.isExpired() || C0.wasRemoved() || !engine.isEntityInPlay(C0) || C0.getOwner() == 100)) {
                C0 = null;
                score0 = INITSCORE;
            }
            if (C1!=null&&(C1.isExpired() || C1.wasRemoved() || !engine.isEntityInPlay(C1) || C1.getOwner() == 100)) {
                C1 = null;
                score1 = INITSCORE;
            }
            if (C2!=null&&(C2.isExpired() || C2.wasRemoved() || !engine.isEntityInPlay(C2) || C2.getOwner() == 100)) {
                C2 = null;
                score2 = INITSCORE;
            }
            if (C0 == null) {
                if (C1 != null) {
                    C0 = C1;
                    score0 = score1;
                    if (C2 != null) {
                        C1 = C2;
                        score1 = score2;
                        C2 = null;
                        score2 = INITSCORE;
                    }
                }
            } else if (C1 == null) {
                if (C2 != null) {
                    C1 = C2;
                    score1 = score2;
                    C2 = null;
                    score2 = INITSCORE;
                }
            }
            for (MissileAPI m : AIUtils.getNearbyEnemyMissiles(weapon.getShip(), weapon.getRange() + 100f)) {
                if (m.isFizzling() || m.isFading() || m.isFlare() || m.isDecoyFlare()) continue;
                if(m.getCollisionClass().equals(CollisionClass.NONE)) continue;
                if (Math.abs(MathUtils.getShortestRotation(weapon.getCurrAngle(),Misc.getAngleInDegrees(weapon.getLocation(),m.getLocation()))) > (weapon.getSlot().isHardpoint()?30f:15f)) continue;
                float ds = MathUtils.getDistanceSquared(weapon.getLocation(), m.getLocation());
                if (ds > weapon.getRange() * weapon.getRange()) continue;
                if (ds < score0) {
                    if (C0 != null) {
                        if (C1 != null) {
                            C2 = C1;
                            score2 = score1;
                        }
                        C1 = C0;
                        score1 = score0;
                    }
                    C0 = m;
                    score0 = ds;
                } else if (ds < score1) {
                    if (C1 != null) {
                        C2 = C1;
                        score2 = score1;
                    }
                    C1 = m;
                    score1 = ds;
                } else if (ds < score2) {
                    C2 = m;
                    score2 = ds;
                }
            }
            for (ShipAPI s : AIUtils.getNearbyEnemies(weapon.getShip(), weapon.getRange() + 100f)) {
                if(!s.isTargetable()) continue;
                if(s.getCollisionClass().equals(CollisionClass.NONE)) continue;
                if (s.getHullSize().compareTo(ShipAPI.HullSize.FRIGATE)>0) continue;
                if (Math.abs(MathUtils.getShortestRotation(weapon.getCurrAngle(),Misc.getAngleInDegrees(weapon.getLocation(),s.getLocation())))>(weapon.getSlot().isHardpoint()?30f:15f)) continue;
                float ds = MathUtils.getDistanceSquared(weapon.getLocation(), s.getLocation());
                if (ds > weapon.getRange() * weapon.getRange()) continue;
                if (ds < score0) {
                    if (C0 != null) {
                        if (C1 != null) {
                            C2 = C1;
                            score2 = score1;
                        }
                        C1 = C0;
                        score1 = score0;
                    }
                    C0 = s;
                    score0 = ds;
                } else if (ds < score1) {
                    if (C1 != null) {
                        C2 = C1;
                        score2 = score1;
                    }
                    C1 = s;
                    score1 = ds;
                } else if (ds < score2) {
                    C2 = s;
                    score2 = ds;
                }
            }
        }

        if (C0 == null) {//focus at end of range
            Vector2f focusLoc = Vector2f.add(weapon.getLocation(), (Vector2f) Misc.getUnitVectorAtDegreeAngle(weapon.getCurrAngle()).scale(weapon.getRange()), null);
            weapon.ensureClonedSpec();
            if (weapon.getSlot().isHardpoint()) {
                for (int i = 0; i < weapon.getSpec().getHardpointFireOffsets().size(); i++) {
                    weapon.getSpec().getHardpointAngleOffsets().set(i, Misc.getAngleInDegrees(weapon.getFirePoint(i), focusLoc) - weapon.getCurrAngle());
                }
            } else {
                for (int i = 0; i < weapon.getSpec().getTurretFireOffsets().size(); i++) {
                    weapon.getSpec().getTurretAngleOffsets().set(i, Misc.getAngleInDegrees(weapon.getFirePoint(i), focusLoc) - weapon.getCurrAngle());
                }
            }
        } else {
            if ((C0 instanceof ShipAPI ? C0.getHitpoints() * 2f : C0.getHitpoints()) < weapon.getDamage().computeDamageDealt(0.15f) + 100f) {
                int numCostOnC0 = (int) Math.ceil(C0 instanceof ShipAPI ? C0.getHitpoints() * 2f : C0.getHitpoints() / (0.2f * weapon.getDamage().computeDamageDealt(0.1f)));
                int numCostOnC1 = 0;
                if (numCostOnC0 < 5) {
                    int left = 5 - numCostOnC0;
                    if (C1 != null) {
                        if ((C1 instanceof ShipAPI ? C1.getHitpoints() * 2f : C1.getHitpoints()) < (weapon.getDamage().computeDamageDealt(0.15f) + 100f) * (left / 5f)) {
                            numCostOnC1 = (int) Math.ceil(C1 instanceof ShipAPI ? C1.getHitpoints() * 2f : C1.getHitpoints() / (0.2f * weapon.getDamage().computeDamageDealt(0.1f)));
                        }
                        if (numCostOnC1 < left) {
                            if (C2 ==null) {
                                numCostOnC1 = left;
                            }
                        }
                    }else{
                        numCostOnC0 = 5;
                    }
                }
                weapon.ensureClonedSpec();
                int fpSize = weapon.getSlot().isHardpoint()?weapon.getSpec().getHardpointFireOffsets().size():weapon.getSpec().getTurretFireOffsets().size();
                for(int i = 0;i<fpSize;i++){
                    if(i<numCostOnC0){
                        if (weapon.getSlot().isHardpoint()) {
                                weapon.getSpec().getHardpointAngleOffsets().set(i, Misc.getAngleInDegrees(weapon.getFirePoint(i), C0.getLocation()) - weapon.getCurrAngle());
                        } else {
                                weapon.getSpec().getTurretAngleOffsets().set(i, Misc.getAngleInDegrees(weapon.getFirePoint(i), C0.getLocation()) - weapon.getCurrAngle());
                        }
                    }else if(i<numCostOnC0+numCostOnC1){
                        if (weapon.getSlot().isHardpoint()) {
                            weapon.getSpec().getHardpointAngleOffsets().set(i, Misc.getAngleInDegrees(weapon.getFirePoint(i), C1.getLocation()) - weapon.getCurrAngle());
                        } else {
                            weapon.getSpec().getTurretAngleOffsets().set(i, Misc.getAngleInDegrees(weapon.getFirePoint(i), C1.getLocation()) - weapon.getCurrAngle());
                        }
                    }else{
                        if (weapon.getSlot().isHardpoint()) {
                            weapon.getSpec().getHardpointAngleOffsets().set(i, Misc.getAngleInDegrees(weapon.getFirePoint(i), C2.getLocation()) - weapon.getCurrAngle());
                        } else {
                            weapon.getSpec().getTurretAngleOffsets().set(i, Misc.getAngleInDegrees(weapon.getFirePoint(i), C2.getLocation()) - weapon.getCurrAngle());
                        }
                    }
                }
            }
        }
        //engine.maintainStatusForPlayerShip("PALADIN_","","","C0:"+C0+"||C1:"+C1+"||C2:"+C2,false);
    }
}
