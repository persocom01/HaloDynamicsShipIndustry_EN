package org.ajimu.HaloDynamics.character.scripts;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import com.fs.starfarer.api.combat.listeners.DamageTakenModifier;
import com.fs.starfarer.api.util.IntervalUtil;
import com.fs.starfarer.api.util.TimeoutTracker;
import com.fs.starfarer.api.util.WeightedRandomPicker;
import org.lwjgl.util.vector.Vector2f;

public class HSIKnightSkillEiliteScriptV2 implements AdvanceableListener, DamageDealtModifier, DamageTakenModifier {

    private ShipAPI ship;

    public HSIKnightSkillEiliteScriptV2(ShipAPI ship){
        this.ship = ship;
    }

    public static final float RATIO = 0.66f;

    private TimeoutTracker<ShipAPI> potentialTargets = new TimeoutTracker<>();
    private float damage_taken_count = 0;
    private int self_stabbed = 0;
    private IntervalUtil targetChecker = new IntervalUtil(10f,15f);
    private Boolean[] status = new Boolean[3];
    private ShipAPI[] targets = {null,null,null};

    @Override
    public void advance(float amount) {
        WeightedRandomPicker<ShipAPI> picker = new WeightedRandomPicker<>();
        for(ShipAPI s:potentialTargets.getItems()){
            picker.add(ship,potentialTargets.getRemaining(s));
        }
        for(int i = 0;i<3;i++){
            if(targets[i]!=null&&(!targets[i].isAlive()||targets[i].isHulk()||!Global.getCombatEngine().isEntityInPlay(targets[i]))){
                targets[i] = null;
            }
            if(targets[i]==null){
                targets[i] = picker.pick();
            }
        }

    }

    public String modifyDamageDealt(Object param,
                                    CombatEntityAPI target, DamageAPI damage,
                                    Vector2f point, boolean shieldHit) {
        if(target instanceof  ShipAPI){
            if(target.getOwner()==ship.getOwner()) return null;
            if(target.getOwner()==100) return null;
            if(potentialTargets.contains((ShipAPI) target)){
                potentialTargets.set((ShipAPI) target,potentialTargets.getRemaining((ShipAPI) target)+damage.getBaseDamage());
            }else{
                potentialTargets.set((ShipAPI) target,damage.getBaseDamage());
            }
        }
        return null;
    }

    public String modifyDamageTaken(Object param, CombatEntityAPI target,
                                    DamageAPI damage, Vector2f point, boolean shieldHit) {

        if(damage.getType().equals(DamageType.FRAGMENTATION)){
            damage_taken_count+=damage.getBaseDamage()*0.25f;
        }else {
            damage_taken_count += damage.getBaseDamage();
        }
        if(damage_taken_count>=ship.getMaxFlux()*RATIO){
            self_stabbed++;
            damage_taken_count = 0;
            if(status[0]){
                status[0] = false;
            }else if(status[1]){
                status[1] = false;
            }else if(status[2]){
                status[2] = false;
            }
        }
        return null;
    }

//    public static class HSIKnightSwordControlScript{
//        private Vector2f location,velocity;
//        private float facing;
//        private static final float MAX_SPEED = 500f,ACC = 400f,TURN_RATE = 240f;
//        public enum State {
//            ATTACK_MOVE,ATTACK,PIERCEING,WAIT,SELF_STABING,OUT;
//        }
//        private ShipAPI ship;
//        private State state = State.WAIT;
//        private int index = 0;
//        private ShipAPI target = null;
//        private Vector2f targetOffset = new Vector2f();
//        private float angleOffset = 0f;
//        private float stageElapsed = 0f;
//        private FaderUtil fader  = new FaderUtil(1f,0.2f,0.2f);
//
//        public HSIKnightSwordControlScript(ShipAPI ship,int index){
//            this.ship = ship;
//            this.index = index;
//        }
//
//        public void advance(float amount){
//            Vector2f expectedLocation = new Vector2f();
//            float expectedFacing = 0;
//            fader.advance(amount);
//            switch (state) {
//                case WAIT-> {
//                    expectedFacing = Misc.normalizeAngle((index - 1) * 15f + ship.getFacing());
//                    float locationAngle = ship.getFacing();
//                    float locationDist = ship.getCollisionRadius();
//                    switch (index) {
//                        case 0:
//                            locationAngle += 75f;
//                            break;
//                        case 1:
//                            locationAngle += 180f;
//                            locationDist *= 0.33f;
//                            break;
//                        case 2:
//                            locationAngle -= 75f;
//                    }
//                    fader.fadeIn();
//                    locationAngle = Misc.normalizeAngle(locationAngle);
//                    Vector2f add = (Vector2f) Misc.getUnitVectorAtDegreeAngle(locationAngle).scale(locationDist);
//                    Vector2f.add(ship.getLocation(), add, expectedLocation);
//                    float angleDiff = MathUtils.getShortestRotation(facing,expectedFacing);
//                    if(Math.abs(angleDiff)>TURN_RATE*amount){
//                        facing = angleDiff*TURN_RATE*amount/Math.abs(angleDiff);
//                    }else{
//                        facing = expectedFacing;
//                    }
//                    float acc = ACC,max = MAX_SPEED;
//                    velocity = (Vector2f) Misc.getUnitVector(location,
//                            expectedLocation).scale(Math.min(Math.min(velocity.length()+ACC*amount,MAX_SPEED),
//                            Misc.getDistance(location,expectedLocation)));
//                }
//                case ATTACK_MOVE -> {
//                    if(target == null||!target.isAlive()||target.isHulk()){
//                        target = null;
//                        state = State.WAIT;
//                    }else{
//                        Vector2f.add(target.getLocation(), VectorUtils.rotate(targetOffset,target.getFacing()-90f),expectedLocation);
//                        expectedFacing = Misc.getAngleInDegrees(location,expectedLocation);
//                        stageElapsed+=amount;
//                        float angleDiff = MathUtils.getShortestRotation(facing,expectedFacing);
//                        if(Math.abs(angleDiff)>TURN_RATE*amount){
//                            facing = angleDiff*TURN_RATE*amount/Math.abs(angleDiff);
//                        }else{
//                            facing = expectedFacing;
//                        }
//                        float acc = ACC,max = MAX_SPEED;
//                        velocity = (Vector2f) Misc.getUnitVector(location,
//                                expectedLocation).scale(Math.min(Math.min(velocity.length()+ACC*amount,MAX_SPEED),
//                                Misc.getDistance(location,expectedLocation)));
//                        if(fader.isFadedOut()&&stageElapsed>=1.2f){
//                            state = State.ATTACK;
//                            location = new Vector2f(expectedLocation);
//                            facing = Misc.getAngleInDegrees(location,target.getLocation());
//                            expectedFacing = facing;
//                            velocity = (Vector2f) Misc.getUnitVector(location,target.getLocation()).scale(MAX_SPEED);
//                        }
//                    }
//                    fader.fadeOut();
//                }
//                case ATTACK -> {
//                    if(target == null||!target.isAlive()||target.isHulk()){
//                        target = null;
//                        state = State.WAIT;
//                    }else{
//                        expectedLocation = target.getLocation();
//                        expectedFacing = Misc.getAngleInDegrees(location,target.getLocation());
//                        float angleDiff = MathUtils.getShortestRotation(facing,expectedFacing);
//                        if(Math.abs(angleDiff)>TURN_RATE*amount){
//                            facing = angleDiff*TURN_RATE*amount/Math.abs(angleDiff);
//                        }else{
//                            facing = expectedFacing;
//                        }
//                        float acc = ACC,max = MAX_SPEED;
//                        velocity = (Vector2f) Misc.getUnitVector(location,
//                                expectedLocation).scale(Math.min(Math.min(velocity.length()+ACC*amount,MAX_SPEED),
//                                Misc.getDistance(location,expectedLocation)));
//                        if(CollisionUtils.isPointWithinBounds(location,target)){
//                            if(target.getOwner()!=ship.getOwner()) {
//                                state = State.PIERCEING;
//                            }else if(target.getOwner() == ship.getOwner()){
//                                state = State.SELF_STABING;
//                            }
//                            targetOffset = Vector2f.sub(location, target.getLocation(), null);
//                            angleOffset = target.getFacing();
//                            velocity = new Vector2f();
//                        }
//
//                    }
//                    fader.fadeIn();
//                }
//                case PIERCEING -> {
//                    expectedLocation = Vector2f.add(target.getLocation(),
//                            VectorUtils.rotate(targetOffset, MathUtils.getShortestRotation(target.getFacing(),angleOffset)),null);
//                    expectedFacing = Misc.getAngleInDegrees(expectedLocation,target.getLocation());
//                    location = expectedLocation;
//                    facing = expectedFacing;
//                    stageElapsed+=amount;
//                    if(stageElapsed>=5f){
//                        state = State.OUT;
//                        stageElapsed = 0f;
//                    }
//                    fader.fadeIn();
//                }
//                case SELF_STABING -> {
//                    expectedLocation = Vector2f.add(ship.getLocation(),
//                            VectorUtils.rotate(targetOffset, MathUtils.getShortestRotation(ship.getFacing(),angleOffset)),null);
//                    expectedFacing = Misc.getAngleInDegrees(expectedLocation,ship.getLocation());
//                    location = expectedLocation;
//                    facing = expectedFacing;
//                    fader.fadeIn();
//                }
//                case OUT -> {
//                    expectedLocation = Vector2f.add(location,(Vector2f) Misc.getUnitVector(target.getLocation(),location).scale(40f),null);
//                    expectedFacing = Misc.getAngleInDegrees(expectedLocation,target.getLocation());
//                    float acc = ACC*0.25f,max = MAX_SPEED*0.25f;
//                    if(target!=null&&target.getOwner() != ship.getOwner()){
//                        fader.fadeOut();
//                        if(Misc.getDistance(location,target.getLocation())>target.getCollisionRadius()*1.1f&&fader.isFadedOut()){
//                            state = State.WAIT;
//                            target = null;
//                        }
//                    }else{
//                        fader.fadeIn();
//                        expectedFacing = Misc.normalizeAngle((index - 1) * 15f + ship.getFacing());
//                        float locationAngle = ship.getFacing();
//                        float locationDist = ship.getCollisionRadius();
//                        switch (index) {
//                            case 0:
//                                locationAngle += 75f;
//                                break;
//                            case 1:
//                                locationAngle += 180f;
//                                locationDist *= 0.33f;
//                                break;
//                            case 2:
//                                locationAngle -= 75f;
//                        }
//                        fader.fadeIn();
//                        locationAngle = Misc.normalizeAngle(locationAngle);
//                        Vector2f add = (Vector2f) Misc.getUnitVectorAtDegreeAngle(locationAngle).scale(locationDist);
//                        Vector2f.add(ship.getLocation(), add, expectedLocation);
//                    }
//                    float angleDiff = MathUtils.getShortestRotation(facing,expectedFacing);
//                    if(Math.abs(angleDiff)>TURN_RATE*amount){
//                        facing = angleDiff*TURN_RATE*amount/Math.abs(angleDiff);
//                    }else{
//                        facing = expectedFacing;
//                    }
//                    velocity = (Vector2f) Misc.getUnitVector(location,
//                            expectedLocation).scale(Math.min(Math.min(velocity.length()+acc*amount,max),
//                            Misc.getDistance(location,expectedLocation)));
//                }
//            }
//        }
//    }
}
