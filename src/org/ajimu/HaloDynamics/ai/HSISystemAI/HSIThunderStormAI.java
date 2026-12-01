package org.ajimu.HaloDynamics.ai.HSISystemAI;

import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.impl.combat.threat.RoilingSwarmEffect;
import com.fs.starfarer.api.util.IntervalUtil;
import org.ajimu.HaloDynamics.shipsystems.scripts.HSIThunderStorm;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.combat.AIUtils;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class HSIThunderStormAI implements ShipSystemAIScript {
    private ShipAPI ship;
    private ShipSystemAPI system;
    private ShipwideAIFlags flags;
    private CombatEngineAPI engine;

    private IntervalUtil timer = new IntervalUtil(0.125f,0.2f);

    @Override
    public void init(ShipAPI ship, ShipSystemAPI system, ShipwideAIFlags flags, CombatEngineAPI engine) {
        this.ship = ship;
        this.system = system;
        this.flags = flags;
        this.engine = engine;
    }

    @Override
    public void advance(float amount, Vector2f missileDangerDir, Vector2f collisionDangerDir, ShipAPI target) {
        timer.advance(amount);
        if(system.getCooldownRemaining()>0||system.getAmmo()<=0||system.getFluxPerUse()>ship.getMaxFlux()*(1f-ship.getFluxLevel())) return;
        if(timer.intervalElapsed()){
            List<CombatEntityAPI> targets = new ArrayList<>();
            targets.addAll(AIUtils.getNearbyEnemies(ship,getRange(ship)));
            targets.addAll(AIUtils.getNearbyEnemyMissiles(ship,getRange(ship)));
            float[] weights = new float[targets.size()];
            float _SQR_AOE_R = getAOERange(ship)*getAOERange(ship);
            Arrays.fill(weights,0.0F);
            int low_lim = (int)Math.ceil(ship.getHullLevel()*3);
            for(int i = 0;i<targets.size();i++){
                if(targets.get(i).getOwner()==ship.getOwner()){
                    weights[i] = 0f;
                    continue;
                }
                Vector2f iLoc = targets.get(i).getLocation();
                weights[i]=weights[i]+K( MathUtils.clamp(MathUtils.getDistanceSquared(ship.getLocation(),iLoc)/(getRange(ship)*getRange(ship)),0,1))*getSpeedFactor(targets.get(i),ship);
                int jcount = 1;
                for(int j = i+1;j<targets.size();j++){
                    Vector2f jLoc = targets.get(j).getLocation();
                    float distSqr = MathUtils.getDistanceSquared(iLoc,jLoc);
                    if(distSqr<_SQR_AOE_R){
                        weights[i] = weights[i] + K(distSqr/_SQR_AOE_R)*getSpeedFactor(targets.get(j),ship);
                        weights[j] = weights[j] + K(distSqr/_SQR_AOE_R)*getSpeedFactor(targets.get(i),ship);
                        jcount++;
                    }
                }
                if(RoilingSwarmEffect.getSwarmFor(targets.get(i))==null) {
                    if (jcount < low_lim && !(targets.get(i) instanceof ShipAPI)) {
                        weights[i] = 0;
                    }
                }else{
                    weights[i] = weights[i]*1.25f;
                }
                if(targets.get(i) instanceof ShipAPI&& targets.get(i).equals(target)){
                    weights[i] = weights[i]*1.1f;
                }
            }
            float maxWeight = 0.75f;
            CombatEntityAPI finalTarget = null;
            for(int i = 0;i<targets.size();i++){
                if(weights[i]>maxWeight){
                    finalTarget = targets.get(i);
                }
            }
            if(finalTarget == null&&system.getAmmo()>2){
                if(target!=null&&MathUtils.getDistanceSquared(ship.getLocation(),target.getLocation())<=getRange(ship)*getRange(ship)){
                    finalTarget = target;
                }
            }
//            Global.getLogger(this.getClass()).info("__Time:"+engine.getTotalElapsedTime(true)+"__");
//            Global.getLogger(this.getClass()).info(targets);
//            Global.getLogger(this.getClass()).info(Arrays.toString(weights));
            if(finalTarget != null){
                flags.setFlag(ShipwideAIFlags.AIFlags.SYSTEM_TARGET_COORDS,0.5f,finalTarget.getLocation());
                ship.useSystem();
            }
        }
    }


    public static float getRange(ShipAPI ship){
        return HSIThunderStorm.getRange(ship);
    }

    public static float getAOERange(ShipAPI ship){
        return HSIThunderStorm.getAoeRange(ship);
    }

    protected static float K(float u){
        return 0.75f*(1f-u);
    }

    protected static float getSpeedFactor(CombatEntityAPI t,ShipAPI ship){
        return MathUtils.clamp(getAOERange(ship)/(Math.max(t.getVelocity().length(),1f)*4f),0.5f,4f);
    }

}
