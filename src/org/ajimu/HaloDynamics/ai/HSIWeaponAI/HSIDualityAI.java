package org.ajimu.HaloDynamics.ai.HSIWeaponAI;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.util.IntervalUtil;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.VectorUtils;
import org.lwjgl.util.vector.Vector2f;

public class HSIDualityAI implements AutofireAIPlugin {
    protected WeaponAPI weapon;
    protected ShipAPI ship;
    protected CombatEngineAPI engine;

    public HSIDualityAI(WeaponAPI weapon) {
        this.weapon = weapon;
        this.ship = weapon.getShip();
        this.engine = Global.getCombatEngine();
    }

    protected boolean shouldFire = false;

    protected Vector2f target = new Vector2f();

    protected ShipAPI targetShip = null;
    protected MissileAPI targetMissile = null;

    protected IntervalUtil scanTimer = new IntervalUtil(0.05f, 0.15f);

    @Override
    public void advance(float amount) {
        scanTimer.advance(amount);
        if (!scanTimer.intervalElapsed()) {
            if (targetShip != null || targetMissile != null) {
                target = calculateIterativeLeadTarget();
                if (target == null) {
                    targetShip = null;
                    targetMissile = null;
                }
            }
            return;
        }

        shouldFire = false;

        if (targetShip != null && isTargetLegal(targetShip, targetShip.getLocation())) {
            target = calculateIterativeLeadTarget();
            if (target == null) {
                targetShip = null;
            } else {
                shouldFire = true;
                return;
            }
        }

        /*if (targetMissile != null && isTargetLegal(targetMissile, targetMissile.getLocation())) {
            target = calculateIterativeLeadTarget();
            if (target == null) {
                targetMissile = null;
            } else {
                shouldFire = true;
                return;
            }
        }*/

        targetShip = null;
        targetMissile = null;

        findBestTarget();

        if (targetShip != null /*|| targetMissile != null*/) {
            target = calculateIterativeLeadTarget();
            shouldFire = target != null&&ship.getFluxLevel()<=0.9f;
        }
    }

    protected void findBestTarget() {
        float bestScore = 0f;
        CombatEntityAPI bestTarget = null;

        for (ShipAPI potential : engine.getShips()) {
            if (potential == ship) continue;
            if (potential.getOwner() == ship.getOwner()) continue;
            if (potential.getOwner() == 100) continue;
            if (!engine.isEntityInPlay(potential)) continue;

            if (!isTargetLegal(potential, potential.getLocation())) continue;

            float dist = MathUtils.getDistance(weapon.getLocation(), potential.getLocation());
            float basePriority = getShipPriority(potential);
            float score = basePriority / (dist * 0.01f + 1f);

            if (score > bestScore) {
                bestScore = score;
                bestTarget = potential;
            }
        }

        if (bestTarget instanceof ShipAPI) {
            targetShip = (ShipAPI) bestTarget;
        } /*else if (bestTarget instanceof MissileAPI) {
            targetMissile = (MissileAPI) bestTarget;
        }

        if (targetShip == null) {
            bestScore = 0f;
            for (MissileAPI missile : engine.getMissiles()) {
                if (missile.getOwner() == ship.getOwner()) continue;
                if (missile.isFlare()) continue;
                if (missile.isFizzling() || missile.isFading()) continue;
                if (!engine.isEntityInPlay(missile)) continue;

                if (!isTargetLegal(missile, missile.getLocation())) continue;

                float dist = MathUtils.getDistance(weapon.getLocation(), missile.getLocation());
                float score = missile.getDamageAmount() / (dist * 0.01f + 1f);

                if (score > bestScore) {
                    bestScore = score;
                    targetMissile = missile;
                }
            }
        }*/
    }

    protected float getShipPriority(ShipAPI ship) {
        if (ship.isFighter()) {
            return 4000f;
        }
        return switch (ship.getHullSize()) {
            case FRIGATE -> 4000f;
            case DESTROYER -> 2000f;
            case CRUISER -> 1000f;
            case CAPITAL_SHIP -> 1000f;
            default -> 500f;
        };
    }

    protected Vector2f calculateIterativeLeadTarget() {
        CombatEntityAPI t = targetShip != null ? targetShip : targetMissile;
        if (t == null) return null;

        Vector2f aimPoint = new Vector2f(t.getLocation());
        Vector2f tVel = t.getVelocity();
        float projSpeed = weapon.getProjectileSpeed();

        float maxRange = weapon.getRange();
        float maxFlightTime = maxRange / projSpeed;

        if (projSpeed <= 0) {
            if (Math.abs(weapon.distanceFromArc(aimPoint)) <= weapon.getArc() / 2f) {
                return aimPoint;
            }
            return null;
        }

        float previousDist = Float.MAX_VALUE;
        Vector2f stepVelocity = new Vector2f();

        for (int i = 0; i < 4; i++) {
            float dist = MathUtils.getDistance(weapon.getFirePoint(0), aimPoint);

            if (dist > previousDist) {
                break;
            }
            previousDist = dist;

            float flightTime = dist / projSpeed;

            if (flightTime > maxFlightTime) {
                flightTime = maxFlightTime;
            }

            stepVelocity.set(tVel);
            stepVelocity.scale(flightTime);
            aimPoint = Vector2f.add(t.getLocation(), stepVelocity, null);
        }

        if (Math.abs(weapon.distanceFromArc(aimPoint)) > weapon.getArc() / 2f) {
            return null;
        }

        return aimPoint;
    }

    @Override
    public boolean shouldFire() {
        if (target == null) return false;
        float angleToTarget = VectorUtils.getAngle(weapon.getLocation(), target);
        float shortestRotation = MathUtils.getShortestRotation(weapon.getCurrAngle(), angleToTarget);
        return shouldFire && Math.abs(shortestRotation) <= 0.5f;
    }

    @Override
    public void forceOff() {
        shouldFire = false;
    }

    @Override
    public Vector2f getTarget() {
        return target;
    }

    @Override
    public ShipAPI getTargetShip() {
        return targetShip;
    }

    @Override
    public WeaponAPI getWeapon() {
        return weapon;
    }

    @Override
    public MissileAPI getTargetMissile() {
        return targetMissile;
    }

    protected boolean isTargetLegal(CombatEntityAPI t, Vector2f loc) {
        if (t == null || !engine.isEntityInPlay(t)) return false;
        if (t instanceof MissileAPI) {
            MissileAPI m = (MissileAPI) t;
            if (m.isFizzling() || m.isFading() || m.isFlare()) return false;
        }
        if(t instanceof ShipAPI){
            if(!((ShipAPI) t).isAlive()||((ShipAPI) t).isHulk()) return false;
        }
        float dist = MathUtils.getDistance(weapon.getLocation(), loc);
        if (dist > weapon.getRange()) return false;
        return Math.abs(weapon.distanceFromArc(loc)) <= 0.1f;
    }
}
