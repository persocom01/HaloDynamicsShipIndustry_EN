package org.ajimu.HaloDynamics.ai.HSISystemAI;

import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.util.IntervalUtil;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.shipsystems.scripts.HSISoulCatcher;
import org.lazywizard.lazylib.combat.AIUtils;
import org.lwjgl.util.vector.Vector2f;

public class HSISoulCatcherAI implements ShipSystemAIScript {
    private ShipAPI ship;
    private CombatEngineAPI engine;
    private ShipSystemAPI system;
    private ShipwideAIFlags flags;

    private IntervalUtil threatChecker = new IntervalUtil(0.1f, 0.2f);

    private float overKept = 0f;

    public void init(ShipAPI ship, ShipSystemAPI system, ShipwideAIFlags flags, CombatEngineAPI engine) {
        this.ship = ship;
        this.flags = flags;
        this.engine = engine;
        this.system = ship.getPhaseCloak();
    }

    // private float sinceLast = 0f;

    public void advance(float amount, Vector2f missileDangerDir, Vector2f collisionDangerDir, ShipAPI target) {
        boolean shouldDo = false;
        if(system.isOutOfAmmo()||system.isCoolingDown()||system.isOn()){
            overKept = 0f;
            return;
        }
        overKept+=amount;
        ShipAPI targetPicked = null;
        threatChecker.advance(amount);
        if(threatChecker.intervalElapsed()){
            for(ShipAPI enemy: AIUtils.getNearbyEnemies(ship, HSISoulCatcher.getMaxRange(ship))){
                if(enemy.isFighter()) continue;
                if(enemy.getFluxLevel()>=0.85f||enemy.getFluxTracker().isOverloadedOrVenting()||(enemy.getSystem()!=null&&enemy.getSystem().isOn())||(enemy.getPhaseCloak()!=null&&enemy.getPhaseCloak().isOn())){
                    if(enemy.getFluxLevel()>=0.85f||enemy.getFluxTracker().isOverloadedOrVenting()){
                        float friendlyFP = 0,enemyFP = 0;
                        for(ShipAPI ally:AIUtils.getNearbyEnemies(enemy,2000f)){
                            float factor = getFactor(ally);
                            friendlyFP+=((ally.getFleetMember()!=null?ally.getFleetMember().getFleetPointCost()*factor:ally.getHullSpec().getFleetPoints()*factor));
                        }
                        for(ShipAPI e:AIUtils.getNearbyAllies(enemy,2000f)){
                            float factor = getFactor(e);
                            enemyFP+=((e.getFleetMember()!=null?e.getFleetMember().getFleetPointCost()*factor:e.getHullSpec().getFleetPoints()*factor));
                        }
                        if(enemy.equals(engine.getPlayerShip())&&friendlyFP>=0.6f*enemyFP){
                            shouldDo = true;
                            targetPicked = enemy;
                            break;
                        }
                        if(friendlyFP>=1.1f*enemyFP){
                            shouldDo = true;
                            targetPicked = enemy;
                            break;
                        }
                    }else{
                        float friendlyFP = 0,enemyFP = 0;
                        for(ShipAPI ally:AIUtils.getNearbyEnemies(enemy,3000f)){
                            float factor = getFactor(ally);
                            friendlyFP+=((ally.getFleetMember()!=null?ally.getFleetMember().getFleetPointCost()*factor:ally.getHullSpec().getFleetPoints()*factor));
                        }
                        for(ShipAPI e:AIUtils.getNearbyAllies(enemy,3000f)){
                            float factor = getFactor(e);
                            enemyFP+=((e.getFleetMember()!=null?e.getFleetMember().getFleetPointCost()*factor:e.getHullSpec().getFleetPoints()*factor));
                        }
                        if(friendlyFP>=1.4f*enemyFP){
                            shouldDo = true;
                            targetPicked = enemy;
                            break;
                        }
                    }
                }
            }
            if(overKept>=3f){
                float closest = 1200f;
                for(ShipAPI enemy:AIUtils.getNearbyEnemies(ship,HSISoulCatcher.getMaxRange(ship))){
                    if(enemy.isFighter()) continue;
                    if(Misc.getDistance(enemy.getLocation(),ship.getLocation())<closest){
                        closest = Misc.getDistance(enemy.getLocation(),ship.getLocation());
                        targetPicked = enemy;
                        shouldDo = true;
                    }
                }
                if(targetPicked!=null){
                    overKept = 0f;
                }
            }
        }

        if (shouldDo) {
            ship.useSystem();
            flags.setFlag(ShipwideAIFlags.AIFlags.TARGET_FOR_SHIP_SYSTEM,3f,targetPicked);
        }
    }

    private static float getFactor(ShipAPI e) {
        float factor = 1;
        if(e.getCaptain()!=null&&!e.getCaptain().isDefault()){
            for(MutableCharacterStatsAPI.SkillLevelAPI skill: e.getCaptain().getStats().getSkillsCopy()){
                if(skill.getSkill().isCombatOfficerSkill()){
                    factor*=1.08f;
                }
            }
        }
        if(e.getCaptain()!=null&&e.getCaptain().isPlayer()&& e.getAI()==null){
            factor*=1.5f;
        }
        return factor;
    }
}
