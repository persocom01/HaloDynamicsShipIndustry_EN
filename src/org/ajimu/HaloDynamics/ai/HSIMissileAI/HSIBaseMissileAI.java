package org.ajimu.HaloDynamics.ai.HSIMissileAI;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.ai.HSIThreatSharedData;
import org.lazywizard.lazylib.CollisionUtils;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.VectorUtils;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.util.MagicTargeting;
import org.magiclib.util.MagicTargeting.missilePriority;
import org.magiclib.util.MagicTargeting.targetSeeking;

public class HSIBaseMissileAI implements MissileAIPlugin, GuidedMissileAI {
    private CombatEntityAPI target;
    private MissileAPI missile;
    private final float DAMPING = 0.05f;
    private float elapsed = 0f;
    private boolean finishedAim = false;

    public HSIBaseMissileAI(CombatEntityAPI target, MissileAPI missile) {
        this.target = target;
        this.missile = missile;
        HSIThreatSharedData.addProjAuto(missile, target);
    }

    @Override
    public void advance(float amount) {
        if (!isTargetLegal()) {
            repickTarget(missile.getWeapon());
        }
        if (!isTargetLegal()) {
            missile.giveCommand(ShipCommand.ACCELERATE);
            return;
        }
        HSIThreatSharedData.addProjAuto(missile, target);
        float expectedAngle = computeExpectedAngle(missile, target, amount);
        if(!finishedAim) {
            if (VectorUtils.getCrossProduct(missile.getVelocity(), target.getVelocity()) == 0) {
                expectedAngle = Misc.getAngleInDegrees(missile.getLocation(), target.getLocation());
            } else {
                if (CollisionUtils.getCollisionPoint(missile.getLocation(), Vector2f.add(missile.getLocation(), (Vector2f) new Vector2f(missile.getVelocity()).scale(5f), null), target.getLocation(), Vector2f.add(target.getLocation(), (Vector2f) new Vector2f(target.getVelocity()).scale(5f), null)) == null) {
                    expectedAngle = Misc.getAngleInDegrees(missile.getLocation(), target.getLocation());
                }
            }
        }
        float rotation = MathUtils.getShortestRotation(missile.getFacing(), expectedAngle);
        if(!finishedAim&&Math.abs(rotation)<=0.2f){
            finishedAim = true;
        }
        if (Math.abs(rotation) > missile.getMaxTurnRate() * amount) {
            rotation = Math.signum(rotation) * missile.getMaxTurnRate() * amount;
        }
        expectedAngle = VectorUtils.getFacing(missile.getVelocity()) + rotation;
        if(!missile.isFizzling()) manuver(expectedAngle, amount);
        elapsed+=amount;
    }

    @Override
    public CombatEntityAPI getTarget() {
        return target;
    }

    @Override
    public void setTarget(CombatEntityAPI target) {
        if (missile != null && !missile.getWeapon().hasAIHint(AIHints.IGNORES_FLARES))
            this.target = target;
    }

    private boolean isTargetLegalBasic(){
        return target != null && !target.isExpired() && Global.getCombatEngine().isEntityInPlay(target);
    }


    private boolean isTargetLegal() {
        if (target instanceof ShipAPI) {
            return ((ShipAPI) target).isAlive()&&isTargetLegalBasic();
        } else if (target instanceof MissileAPI) {
            return (!((MissileAPI) target).isFading())
                    && (!((MissileAPI) target).isFizzling())&&isTargetLegalBasic();
        }else{
            return isTargetLegalBasic();
        }
    }

    private void repickTarget(WeaponAPI weapon) {
        finishedAim = false;
        if(missile.getSource()!=null&&missile.getSource().getShipTarget()!=null){
            target = missile.getSource().getShipTarget();
            return;
        }

        if (weapon == null||weapon.getSpec().getAIHints().contains(AIHints.PD)) {
            target = MagicTargeting.randomMissile(missile, missilePriority.DAMAGE_PRIORITY, missile.getLocation(), missile.getFacing(), getSearchCone(), (int) ((missile.getMaxFlightTime() - missile.getFlightTime()) * missile.getMaxSpeed() * 0.75f));
            if (target == null) {
                if(weapon==null){
                    return;
                }else if(!weapon.hasAIHint(AIHints.PD_ONLY)){
                    target = MagicTargeting.pickMissileTarget(missile, targetSeeking.FULL_RANDOM, (int) ((missile.getMaxFlightTime() - missile.getFlightTime()) * missile.getMaxSpeed() * 0.75f), getSearchCone(), 100, 40, 20, 10, 5);
                }
            }
        } else {
            if(weapon.getSpec().getAIHints().contains(AIHints.STRIKE)) {
                target = MagicTargeting.pickMissileTarget(missile, targetSeeking.FULL_RANDOM, (int) ((missile.getMaxFlightTime() - missile.getFlightTime()) * missile.getMaxSpeed() * 0.75f), 360, weapon.getSpec().getAIHints().contains(AIHints.ANTI_FTR) ? 20 : 0, weapon.getSpec().getAIHints().contains(AIHints.USE_VS_FRIGATES) ? 20 : 0, 20, 30, 50);
            }else{
                target = MagicTargeting.pickMissileTarget(missile, targetSeeking.FULL_RANDOM, (int) ((missile.getMaxFlightTime() - missile.getFlightTime()) * missile.getMaxSpeed() * 0.75f), 360, weapon.getSpec().getAIHints().contains(AIHints.ANTI_FTR) ? 20 : 0,20, 20, 20, 20);
            }
        }
    }

    public float computeExpectedAngle(MissileAPI source, CombatEntityAPI target, float dt) {
        Vector2f sourceLoc = new Vector2f(source.getLocation());
        Vector2f targetLoc = new Vector2f(target.getLocation());
        Vector2f sourceLocNext = Vector2f.add(sourceLoc, (Vector2f) (new Vector2f(source.getVelocity()).scale(dt)), null);
        Vector2f targetLocNext = Vector2f.add(targetLoc, (Vector2f) (new Vector2f(target.getVelocity()).scale(dt)), null);
        float vs = source.getVelocity().length();
        if(vs==0) vs = 1f;
        //float vt = target.getVelocity().length();
        double deltaS = VectorUtils.getFacing(source.getVelocity());
        double deltaT = VectorUtils.getFacing(target.getVelocity());
        double q = VectorUtils.getFacing(Vector2f.sub(targetLoc, sourceLoc, null));
        double qnext = VectorUtils.getFacing(Vector2f.sub(targetLocNext, sourceLocNext, null));
        float r = MathUtils.getDistance(sourceLoc, targetLoc);
        //double yitaS = q - deltaS;
        //double yitaT = q - deltaT;
        double dq = (qnext - q) / dt;
        double As = getProp(r) * vs * dq;
        double dds = As / vs;
        double nextds = deltaS + dds * dt;
        return (float) (nextds);
    }

    public float getProp(float r) {
        return MathUtils.clamp(8 - (float) Math.floor(r / 800f), 3f, 7);
        //return 3.2f;
    }

    public void manuver(float expectedAngle, float amount) {
        missile.giveCommand(ShipCommand.ACCELERATE);
        missile.getVelocity().set((new Vector2f((Vector2f) Misc.getUnitVectorAtDegreeAngle(expectedAngle).scale(Math.min(missile.getVelocity().length(), missile.getMaxSpeed())))));
        //missile.getVelocity().set((new Vector2f((Vector2f) Misc.getUnitVectorAtDegreeAngle(expectedAngle).scale(Math.min(missile.getVelocity().length() + missile.getEngineStats().getAcceleration().getModifiedValue() * amount, missile.getMaxSpeed())))));
        missile.setFacing(expectedAngle);
    }

    protected int getSearchCone(){
        return (missile.getWeapon()==null||!missile.getWeapon().hasAIHint(AIHints.DO_NOT_AIM))?180:360;
    }
}
