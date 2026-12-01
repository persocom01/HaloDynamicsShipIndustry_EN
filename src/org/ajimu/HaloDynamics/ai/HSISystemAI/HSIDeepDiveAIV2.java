package org.ajimu.HaloDynamics.ai.HSISystemAI;

import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.impl.campaign.ids.Personalities;
import com.fs.starfarer.api.util.IntervalUtil;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.hullmods.HSITurbulanceShieldListenerV2;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.VectorUtils;
import org.lazywizard.lazylib.combat.AIUtils;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.util.PIDController;

import java.util.ArrayList;
import java.util.List;

public class HSIDeepDiveAIV2 implements ShipSystemAIScript {

    private ShipAPI ship;
    private CombatEngineAPI engine;
    private ShipSystemAPI system;

    private IntervalUtil threatChecker = new IntervalUtil(0.05f, 0.15f);

    private IntervalUtil weaponChecker = new IntervalUtil(0.2f,0.3f);

    private Vector2f weightedDefensiveDir = new Vector2f();

    private List<WeaponAPI> weaponPotentialHit = new ArrayList<>();

    private boolean shouldActivate = false;

    private boolean shouldDeactivate = false;

    private PIDController controller = new PIDController(2f, 2f, 6f, 0.5f);

    private float _DIVE_TIME;

    private int r = 0;

    private float keep = 0;

    private float _MAX_RANGE = 0;

    private String _PERSONALITY;


    public void init(ShipAPI ship, ShipSystemAPI system, ShipwideAIFlags flags, CombatEngineAPI engine) {
        this.ship = ship;
        this.engine = engine;
        this.system = ship.getPhaseCloak();
        r = (Math.random()>0.5f)?-1:1;
        if(ship.getShipAI()!=null){
            ship.getShipAI().getConfig().alwaysStrafeOffensively = true;
            ship.getShipAI().getConfig().turnToFaceWithUndamagedArmor = false;
        }
        _PERSONALITY = (ship.getCaptain()!=null)?ship.getCaptain().getPersonalityAPI().getId(): Personalities.RECKLESS;
        _DIVE_TIME = system.getChargeUpDur();
    }

    @Override
    public void advance(float amount, Vector2f missileDangerDir, Vector2f collisionDangerDir, ShipAPI target) {
        threatChecker.advance(amount);
        weaponChecker.advance(amount);
        if(weaponChecker.intervalElapsed()){
            weaponPotentialHit.clear();
            for(ShipAPI e: AIUtils.getNearbyEnemies(ship,ship.getCollisionRadius()+4000f)){
                for(WeaponAPI weapon:ship.getAllWeapons()){
                    if(weapon.isDecorative()) continue;
                    if(weapon.isDisabled()) continue;
                    if(weapon.getRange()*weapon.getRange()> 1.21f* MathUtils.getDistanceSquared(ship.getLocation(),e.getLocation())) continue;
                    weaponPotentialHit.add(weapon);
                }
            }
        }

        shouldActivate = false;
        shouldDeactivate = false;

        //决策
        if(threatChecker.intervalElapsed()) {
            float defenseCapacity = 0f;
            float shieldCapacity = 0f;
            _MAX_RANGE = -100f;
            float weight = 0;
            float cd_total = 0;
            for(WeaponAPI weapon:ship.getAllWeapons()){
                if(weapon.isDecorative()) continue;
                if(weapon.usesAmmo()&&weapon.getAmmo()<=0) continue;
                if(weapon.getType().equals(WeaponAPI.WeaponType.MISSILE)) {
                    cd_total+=weapon.getCooldownRemaining();
                }
                _MAX_RANGE += weapon.getRange()*(float) Math.pow(2,weapon.getSize().ordinal());
                cd_total+=weapon.getCooldownRemaining();
                weight+=(float) Math.pow(2,weapon.getSize().ordinal());
            }
            _MAX_RANGE = _MAX_RANGE/weight;
            if(HSITurbulanceShieldListenerV2.hasShield(ship)){
                shieldCapacity+=(HSITurbulanceShieldListenerV2.getInstance(ship).getShield().getCurrent()/HSITurbulanceShieldListenerV2.getInstance(ship).getStats().getShieldEffciency().getModifiedValue());
            }
            defenseCapacity+=shieldCapacity;
            float hullCapacity = 0.25f*ship.getMaxHitpoints()*ship.getHullLevel();
            float localFFP = 0,localEFP = 0;
            for(ShipAPI f:AIUtils.getNearbyAllies(ship,4000f)){
                localFFP+=((f.getFleetMember()!=null)?f.getFleetMember().getFleetPointCost():f.getHullSpec().getFleetPoints())
                        *(f.getMaxSpeed()/125)
                        *MathUtils.clamp(1f-f.getFluxTracker().getFluxLevel(),0,1)
                        *MathUtils.clamp(1f-f.getHullLevel(),0,1);
            }
            for(ShipAPI f:AIUtils.getNearbyEnemies(ship,4000f)){
                localFFP+=((f.getFleetMember()!=null)?f.getFleetMember().getFleetPointCost():f.getHullSpec().getFleetPoints())
                        *(f.getMaxSpeed()/125)
                        *MathUtils.clamp(1f-f.getFluxTracker().getFluxLevel(),0,1)
                        *MathUtils.clamp(1f-f.getHullLevel(),0,1);
            }
            if(localEFP>localFFP){
                defenseCapacity*=0.8f;
            }else{
                defenseCapacity+=hullCapacity;
            }
            //威胁检测
            if(!system.isOn()){
                float potential = 0;
                for (DamagingProjectileAPI proj : engine.getProjectiles()) {
                    if (proj.getOwner() == ship.getOwner()&&
                            (proj.getCollisionClass().equals(CollisionClass.PROJECTILE_NO_FF))||(proj.getCollisionClass().equals(CollisionClass.NONE)))
                        continue;
                    float dist = MathUtils.getDistance(proj.getLocation(), ship.getLocation());
                    if (dist / ((proj.getMoveSpeed() == 0) ? 1 : proj.getMoveSpeed()) > get_DIVE_TIME()*1.25f)
                        continue;
                    potential += ((proj.getDamageType().equals(DamageType.FRAGMENTATION)) ? 0.25f : 1f)
                                * proj.getDamage().getDamage();
                    Vector2f dir = VectorUtils.getDirectionalVector(ship.getLocation(), proj.getLocation());
                    VectorUtils.rotate(dir, 70f + 20f * (float) Math.random() * r, dir);
                    dir.scale(proj.getDamageAmount() / 10f);
                    Vector2f.add(weightedDefensiveDir, dir, weightedDefensiveDir);
                }

                for (BeamAPI beam : engine.getBeams()) {
                    if (beam.getSource().getOwner() == ship.getOwner()) continue;
                    Vector2f nearest = MathUtils.getNearestPointOnLine(ship.getLocation(), beam.getFrom(), beam.getTo());
                    if (MathUtils.getDistance(ship.getLocation(), nearest) < ship.getCollisionRadius() * 1.2f) {
                        potential += beam.getDamage().getDamage() / 10f*get_DIVE_TIME();
                    }
                }

                if(potential<defenseCapacity) {
                    shouldActivate = false;
                }
            }else {
                float potential = 0;
                for(WeaponAPI weapon:weaponPotentialHit){
                    if(Math.abs(weapon.distanceFromArc(ship.getLocation()))>0) continue;

                    float TR = 0;
                    if(weapon.getTurnRate() == 0){
                        TR = weapon.getShip().getMaxTurnRate()+0.1f;
                    }else{
                        TR = weapon.getShip().getMaxTurnRate()+weapon.getTurnRate();
                    }
                    if(Math.abs(MathUtils.getShortestRotation(weapon.getCurrAngle(),VectorUtils.getAngle(weapon.getLocation(),ship.getLocation())))/TR>1.5f*get_DIVE_TIME()) continue;

                    if(weapon.getCooldownRemaining()>2f*get_DIVE_TIME()) continue;

                    if(!weapon.isBeam()){
                        if(weapon.getProjectileSpeed()>0){
                            if(Misc.getDistance(weapon.getLocation(),ship.getLocation())-ship.getCollisionRadius()/weapon.getProjectileSpeed()>1.5f*get_DIVE_TIME()){
                                continue;
                            }
                        }
                    }
                    potential+=weapon.getDamage().getDamage();
                }
                if(potential>1.1f*defenseCapacity) shouldDeactivate = false;
            }

            //武器评估
            if(!system.isOn()&&cd_total>=3f*get_DIVE_TIME()&&ship.getHardFluxLevel()<=0.1f){
                shouldActivate = true;
            }else if(system.isOn()&&(cd_total<=1f||ship.getHardFluxLevel()>=0.4f)){
                shouldDeactivate = true;
            }

            //回盾评估
            if(HSITurbulanceShieldListenerV2.hasShield(ship)){
                HSITurbulanceShieldListenerV2 shield = HSITurbulanceShieldListenerV2.getInstance(ship);
                float shieldLevel = shield.getShield().getShieldLevel();
                if(shieldLevel<=0.8f){
                    if(system.isOn()){
                        shouldDeactivate = false;
                    }
                }

                if(shieldLevel<=0.1f&&shield.getShield().isShieldRegenBlocked()&&ship.getHardFluxLevel()<=0.4f){
                    shouldActivate = true;
                }
            }

            //机动评估
            float manuverDist = 0f;
            CombatEntityAPI manuverTarget = null;
            if(target!=null){
                manuverTarget = target;
            }else if(ship.getAIFlags().hasFlag(ShipwideAIFlags.AIFlags.MANEUVER_TARGET)&&ship.getAIFlags().getCustom(ShipwideAIFlags.AIFlags.MANEUVER_TARGET) instanceof CombatEntityAPI){
                manuverTarget = (CombatEntityAPI) ship.getAIFlags().getCustom(ShipwideAIFlags.AIFlags.MANEUVER_TARGET);
            }
            if(manuverTarget!=null) {
                manuverDist = Misc.getDistance(ship.getLocation(), manuverTarget.getLocation()) - ship.getCollisionRadius() - manuverTarget.getCollisionRadius() - _MAX_RANGE;
            }

            if(manuverDist>=600f&&ship.getHardFluxLevel()<=0.1f){
                if(!shouldActivate) shouldActivate = true;
                if(shouldDeactivate) shouldDeactivate= false;
            }
        }

        //幅能条件检测
        if(ship.getHardFluxLevel()>=0.9f){
            shouldActivate = false;
            shouldDeactivate = true;
        }

        if (shouldActivate) {
            if(!system.isOn()) {
                ship.giveCommand(ShipCommand.TOGGLE_SHIELD_OR_PHASE_CLOAK, ship.getMouseTarget(), 0);
            }
        }else{
            if(shouldDeactivate){
                if(system.isOn()) {
                    ship.giveCommand(ShipCommand.TOGGLE_SHIELD_OR_PHASE_CLOAK, ship.getMouseTarget(), 0);
                }
            }
        }


        //机动
        if(system.isOn()){
            if(ship.getShipAI()!=null) {
                ship.getAIFlags().setFlag(ShipwideAIFlags.AIFlags.PHASE_ATTACK_RUN_IN_GOOD_SPOT, 1f);
                ship.getAIFlags().setFlag(ShipwideAIFlags.AIFlags.PHASE_ATTACK_RUN, 1f);
                ship.getAIFlags().removeFlag(ShipwideAIFlags.AIFlags.BACK_OFF);
                ship.getShipAI().getConfig().personalityOverride = Personalities.RECKLESS;
            }
        }else{
            if(ship.getShipAI()!=null) {
                ship.getShipAI().getConfig().personalityOverride = _PERSONALITY;
            }
        }
    }


    private float get_DIVE_TIME(){
        if(system!=null){
            return _DIVE_TIME+system.getCooldownRemaining();
        }else{
            return _DIVE_TIME;
        }
    }


}
