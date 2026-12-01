package org.ajimu.HaloDynamics.ai.HSIShipAI;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.loading.WingRole;
import com.fs.starfarer.api.util.IntervalUtil;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.api.util.WeightedRandomPicker;
import org.lazywizard.lazylib.combat.AIUtils;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.util.PIDController;

import java.awt.*;
import java.util.Random;

public class HSIInterceptorAI implements ShipAIPlugin {
    private ShipAPI ship;
    public enum INTERCEPTOR_STATE{
        HOLDING,MOVING,KEEP_AND_FIRE,RETURNING,LANDING
    }
    private float noFireDelay = 0f;
    private CombatEntityAPI target = null;
    private INTERCEPTOR_STATE state = INTERCEPTOR_STATE.HOLDING;
    private ShipAPI carrier = null;
    private FighterWingAPI wing = null;
    private FighterLaunchBayAPI bay = null;

    private final float KpX = 2f;  // 移动比例系数
    private final float KdX = 2f;  // 移动微分系数
    private final float KpR = 6f;  // 转向比例系数
    private final float KdR = 0.5f; // 转向微分系数

    private final PIDController controller = new PIDController(KpX,KdX,KpR,KdR);

    private Vector2f expectedLocation = new Vector2f();
    private float expectedFacing = 0f;

    private IntervalUtil AIInterval = new IntervalUtil(0.1f,0.2f);

    public HSIInterceptorAI(ShipAPI ship){
        this.ship = ship;
        if(ship.getWing()!=null){
            wing = ship.getWing();
            if(wing.getSourceShip()!=null) carrier = wing.getSourceShip();
            if(wing.getSource()!=null) bay = wing.getSource();
        }

        for(WeaponGroupAPI group:ship.getWeaponGroupsCopy()){
            group.toggleOff();
        }
    }

    @Override
    public void setDoNotFireDelay(float amount) {
        this.noFireDelay = amount;
    }

    @Override
    public void forceCircumstanceEvaluation() {
        target = null;
    }

    @Override
    public void advance(float amount) {
        if(noFireDelay>0){
            noFireDelay -= amount;
        }
        AIInterval.advance(amount);

        if(carrier == null||wing == null){
            state = INTERCEPTOR_STATE.RETURNING;
        }else {
            if(AIInterval.intervalElapsed()) {
                checkTarget();
                if (wing.getLeader()!=ship) {
                    if(target == null){
                        pickTarget();
                    }else{
                        aiFlags.setFlag(ShipwideAIFlags.AIFlags.MANEUVER_TARGET,1f,target);
                    }
                }else{
                    Object t = wing.getLeader().getShipAI().getAIFlags().getCustom(ShipwideAIFlags.AIFlags.MANEUVER_TARGET);
                    if(t instanceof CombatEntityAPI){
                        target = (CombatEntityAPI) t;
                    }else{
                        target = null;
                    }
                }
            }

            if(state == INTERCEPTOR_STATE.LANDING){
                if(!ship.isLanding()){
                    ship.beginLandingAnimation(carrier);
                }else{
                    if(ship.isFinishedLanding()){
                        bay.land(ship);
                    }
                }
            }else {
                if (needsRefit()) {
                    state = INTERCEPTOR_STATE.RETURNING;
                    expectedLocation = bay.getLandingLocation(carrier);
                    expectedFacing = Misc.getAngleInDegrees(ship.getLocation(), expectedLocation);

                } else {
                    if (target == null) {
                        state = INTERCEPTOR_STATE.HOLDING;
                        expectedLocation = new Vector2f(carrier.getLocation());
                        int wingIndex = carrier.getAllWings().indexOf(ship.getWing());
                        int i = 0;
                        int level  = 1;
                        while (wingIndex>Math.pow(2,level)){
                            wingIndex-=(int)Math.pow(2,level);
                            level++;
                        }
                        i += wingIndex;


                        Vector2f.add(expectedLocation,(Vector2f) Misc.getUnitVectorAtDegreeAngle(Misc.normalizeAngle(carrier.getFacing()+30f+120f*(float)(i/(Math.pow(2,level)-1)))).scale(carrier.getCollisionRadius()+50f+(level-1)*150f),expectedLocation);
                        if(!wing.isLeader(ship)){
                            if(wing.getLeader()!=null) {
                                int index = wing.getWingMembers().indexOf(ship);
                                int ii = 0;
                                int ilevel = 1;
                                while (index > Math.pow(2, ilevel)) {
                                    index -= (int) Math.pow(2, ilevel);
                                    ilevel++;
                                }
                                ii += index;
                                Vector2f.add(expectedLocation, (Vector2f) Misc.getUnitVectorAtDegreeAngle(Misc.normalizeAngle(wing.getLeader().getFacing() + 30f + 120f * (float) (ii / (Math.pow(2, ilevel) - 1)))).scale(50f + (ilevel - 1) * 40), expectedLocation);
                                expectedFacing = wing.getLeader().getFacing();
                            }else{
                                expectedLocation = Misc.getPointWithinRadius(expectedLocation,100f,new Random());
                                expectedFacing = carrier.getFacing();
                            }
                        }else{
                            expectedFacing = carrier.getFacing();
                        }

                    } else {
                        float dist = Misc.getDistance(ship.getLocation(), target.getLocation()) - ship.getCollisionRadius() - target.getCollisionRadius();
                        if (dist > 1000f) {
                            state = INTERCEPTOR_STATE.MOVING;

                            if(wing.isLeader(ship)) {
                                expectedLocation = target.getLocation();
                                expectedFacing = Misc.getAngleInDegrees(ship.getLocation(), target.getLocation());
                            }else{
                                if(wing.getLeader()!=null) {
                                    expectedLocation = new Vector2f(wing.getLeader().getLocation());
                                    int index = wing.getWingMembers().indexOf(ship);
                                    int ii = 0;
                                    int ilevel = 1;
                                    while (index > Math.pow(2, ilevel)) {
                                        index -= (int) Math.pow(2, ilevel);
                                        ilevel++;
                                    }
                                    ii += index;
                                    Vector2f.add(expectedLocation, (Vector2f) Misc.getUnitVectorAtDegreeAngle(Misc.normalizeAngle(wing.getLeader().getFacing() + 30f + 120f * (float) (ii / (Math.pow(2, ilevel) - 1)))).scale(50f + (ilevel - 1) * 40), expectedLocation);
                                    expectedFacing = wing.getLeader().getFacing();
                                }else{
                                    expectedLocation = target.getLocation();
                                    expectedFacing = Misc.getAngleInDegrees(ship.getLocation(), target.getLocation());
                                }
                            }
                        } else {
                            state = INTERCEPTOR_STATE.KEEP_AND_FIRE;
                            expectedLocation = new Vector2f(target.getLocation());

                            Vector2f.add(expectedLocation,(Vector2f) Misc.getUnitVector(target.getLocation(),ship.getLocation()).scale(800f),expectedLocation);

                            expectedFacing = Misc.getAngleInDegrees(ship.getLocation(),target.getLocation());

                            if(wing.isLeader(ship)){
                                float fired = 0;
                                if(!ship.getAIFlags().hasFlag(ShipwideAIFlags.AIFlags.IN_ATTACK_RUN)) {
                                    for (ShipAPI f : wing.getWingMembers()) {
                                        for (WeaponAPI weapon : f.getAllWeapons()) {
                                            if (weapon.isDecorative()) continue;
                                            if (weapon.isDisabled()) continue;
                                            if (weapon.getCooldownRemaining() > 0) continue;
                                            if (weapon.usesAmmo() && weapon.getAmmo() <= 0) continue;
                                            fired+=weapon.getDamage().getDamage();
                                            int index = f.getWeaponGroupsCopy().indexOf(f.getWeaponGroupFor(weapon));
                                            f.giveCommand(ShipCommand.FIRE,target.getLocation(),index);
                                        }
                                        if(fired>target.getHitpoints()){
                                            aiFlags.setFlag(ShipwideAIFlags.AIFlags.IN_ATTACK_RUN,0.5f);
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Global.getCombatEngine().addFloatingText(ship.getLocation(),state.toString(),1f, Color.ORANGE,ship,10f,10f);
        }
    }

    @Override
    public boolean needsRefit() {
        return ship.getHullLevel()<0.8f||(ship.getWing()!=null&&ship.getWing().isReturning(ship));
    }
    private ShipwideAIFlags aiFlags = new ShipwideAIFlags();
    @Override
    public ShipwideAIFlags getAIFlags() {
        return aiFlags;
    }

    @Override
    public void cancelCurrentManeuver() {

    }
    private ShipAIConfig config = new ShipAIConfig();
    @Override
    public ShipAIConfig getConfig() {
        return config;
    }

    protected void pickTarget(){
        WeightedRandomPicker<CombatEntityAPI> tp = new WeightedRandomPicker<>();
        for(MissileAPI missile: AIUtils.getNearbyEnemyMissiles(carrier,2000f)){
            if(missile.getDamageAmount()>=2000f){
                float mScore = missile.getDamageAmount()/2000f*(2000f-(Misc.getDistance(carrier.getLocation(),missile.getLocation())))/2000f*(missile.getMaxSpeed()/200f);
                tp.add(missile,mScore);
            }
        }
        for(ShipAPI f:AIUtils.getNearbyEnemies(carrier,wing.getRange())){
                if(!f.isFighter()) continue;
                if(f.getWing()!=null&&!f.getWing().getLeader().equals(f)) continue;
                float mScore = 1;
                float factor = 1;
                if(f.getWing()!=null){
                    if(f.getWing().getRole().equals(WingRole.BOMBER)) factor*=1.5f;
                    if(f.getWing().getRole().equals(WingRole.SUPPORT)) factor*=0.5f;
                    if(f.getWing().getRole().equals(WingRole.INTERCEPTOR)) factor*=1.1f;
                    mScore = f.getWing().getSpec().getOpCost(null);
                }
            tp.add(f,mScore*factor);
        }
        if(tp.isEmpty()){
            for(ShipAPI s:AIUtils.getNearbyEnemies(carrier,wing.getRange())){
                float mScore = 10-s.getHullSize().ordinal();
                tp.add(s,mScore);
            }
        }
        if(tp.isEmpty()){
            target = null;
            aiFlags.unsetFlag(ShipwideAIFlags.AIFlags.MANEUVER_TARGET);
        }else{
            target = tp.pick();
            aiFlags.setFlag(ShipwideAIFlags.AIFlags.MANEUVER_TARGET,1f,target);
        }
    }

    protected void checkTarget(){
        if(target.isExpired()||!Global.getCombatEngine().isEntityInPlay(target)){
            target = null;
            aiFlags.unsetFlag(ShipwideAIFlags.AIFlags.MANEUVER_TARGET);
        }
        if(target instanceof ShipAPI){
            if(!((ShipAPI) target).isAlive()|| ((ShipAPI) target).isHulk()){
                target = null;
                aiFlags.unsetFlag(ShipwideAIFlags.AIFlags.MANEUVER_TARGET);
            }
        }
    }
}
