package org.ajimu.HaloDynamics.kit;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.loading.DamagingExplosionSpec;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.api.util.WeightedRandomPicker;
import org.boxutil.units.standard.entity.SpriteEntity;
import org.boxutil.util.RenderingUtil;
import org.boxutil.util.TransformUtil;
import org.jetbrains.annotations.Nullable;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.VectorUtils;
import org.lwjgl.util.vector.Matrix2f;
import org.lwjgl.util.vector.Vector2f;
import org.lwjgl.util.vector.Vector4f;

import java.awt.*;
import java.util.List;
import java.util.Map;

public class AjimusUtils {
    public static final Vector2f ZERO_VECTOR = new Vector2f(0, 0);

    public static float EnsurePositive(float base){
        if(base<0) return 0;
        return base;
    }

    public static CombatEntityAPI PickAutoFireTarget(WeaponAPI weapon) {
        ShipAPI source = weapon.getShip();
        if (source != null) {
            WeaponGroupAPI group = source.getWeaponGroupFor(weapon);
            if (group != null) {
                if (group.isAutofiring()) {
                    AutofireAIPlugin ai = group.getAutofirePlugin(weapon);
                    ShipAPI targetShip = ai.getTargetShip();
                    MissileAPI targetMissile = ai.getTargetMissile();
                    if (weapon.getSpec().getAIHints().contains(AIHints.PD_ALSO) && targetShip != null) {
                        return targetShip;
                    } else if (weapon.getSpec().getAIHints().contains(AIHints.PD_ONLY)) {
                        return targetMissile;
                    } else {
                        if (targetShip != null) {
                            return targetShip;
                        } else {
                            return targetMissile;
                        }
                    }
                } else {
                    Vector2f interestPoint = source.getMouseTarget();
                    ShipAPI targetShip = Misc.findClosestShipEnemyOf(source, interestPoint, HullSize.FIGHTER, 600f,
                            true);
                    return targetShip;
                }
            } else {
                Vector2f interestPoint = source.getMouseTarget();
                ShipAPI targetShip = Misc.findClosestShipEnemyOf(source, interestPoint, HullSize.FIGHTER, 600f, true);
                return targetShip;
            }
        } else {
            return null;
        }
    }

    public static Vector2f getEngineCoordFromRelativeCoord(Vector2f pivot, Vector2f relative, float angle) {
        Vector2f currLoc = new Vector2f(0, 0);
        VectorUtils.rotateAroundPivot(relative, currLoc, angle, currLoc);
        return Vector2f.add(pivot, currLoc, null);
    }

    public static Vector2f getRelativeCoordFromEngineCoord(Vector2f pivot, Vector2f point, float angle) {
        Vector2f relative = Vector2f.sub(point, pivot, null);
        VectorUtils.rotateAroundPivot(relative, ZERO_VECTOR, -angle);
        return new Vector2f(relative);
    }

    public static void ExecuteShipManeuver(ShipAPI ship, float ExpectAngle, float ExpectSpeed) {
        float aimAngle = MathUtils.getShortestRotation(ship.getFacing(), ExpectAngle);
        if (aimAngle < 0) {
            ship.giveCommand(ShipCommand.TURN_RIGHT, null, 0);
        } else {
            ship.giveCommand(ShipCommand.TURN_LEFT, null, 0);
        }
        Global.getCombatEngine().headInDirectionWithoutTurning(ship, ExpectAngle, ExpectSpeed);
    }

    public static void ExecuteMissileManeuver(MissileAPI missile, float ExpectAngle, float ExpectSpeed) {
        float aimAngle = MathUtils.getShortestRotation(missile.getFacing(), ExpectAngle);
        if (aimAngle < 0) {
            missile.giveCommand(ShipCommand.TURN_RIGHT);
        } else {
            missile.giveCommand(ShipCommand.TURN_LEFT);
        }
        float spd = missile.getMoveSpeed();
        if (ExpectSpeed > spd * 1.05f) {
            missile.giveCommand(ShipCommand.ACCELERATE);
        } else if (ExpectSpeed < spd * 0.95f) {
            missile.giveCommand(ShipCommand.DECELERATE);
        }
        if (Math.abs(aimAngle) < Math.abs(missile.getAngularVelocity()) * 0.05f) {
            missile.setAngularVelocity(aimAngle / 0.05f);
        }
    }

    public static boolean isTargetLegal(CombatEntityAPI target) {
        if (target instanceof ShipAPI) {
            return ((ShipAPI) target).isAlive();
        } else if (target instanceof MissileAPI) {
            return !((MissileAPI) target).isExpired() && (!((MissileAPI) target).isFading())
                    && (!((MissileAPI) target).isFizzling());
        }
        return target != null && !target.isExpired() && Global.getCombatEngine().isEntityInPlay(target);
    }

    public static void repairHP(ShipAPI ship, float repairHP) {
        ship.setHitpoints(
                Math.min(ship.getMaxHitpoints(), ship.getHitpoints() + repairHP));
    }

    public static void repairArmorGenerally(ShipAPI ship, float repairArmor) {
        ArmorGridAPI aromr = ship.getArmorGrid();
        int y = 0;
        for (float[] row : aromr.getGrid()) {
            int x = 0;
            for (float col : row) {
                if (col < aromr.getMaxArmorInCell()) {
                    aromr.setArmorValue(x, y, Math.max(aromr.getArmorRating() / 15f,
                            aromr.getArmorValue(x, y) + repairArmor));
                }
                x++;
            }
            y++;
        }
    }

    public static void repairArmorTotal(ShipAPI ship, float repairArmor) {
        ArmorGridAPI aromr = ship.getArmorGrid();
        int y = 0;
        float r = repairArmor;
        for (float[] row : aromr.getGrid()) {
            int x = 0;
            for (float col : row) {
                if (r>0&&col < aromr.getMaxArmorInCell()) {
                    if (r > aromr.getMaxArmorInCell() - col) {
                        aromr.setArmorValue(x, y, aromr.getMaxArmorInCell());
                        r-=(aromr.getMaxArmorInCell() - col);
                    }else{
                        aromr.setArmorValue(x, y, col+r);
                        r = 0;
                    }
                }
                x++;
            }
            y++;
        }
    }
    //from alex
    public static Vector2f findClearLocation(Vector2f dest,float checkDist) {
		if (AjimusUtils.isLocationClear(dest,checkDist)) return dest;
		
		float incr = 50f;

		WeightedRandomPicker<Vector2f> tested = new WeightedRandomPicker<Vector2f>();
		for (float distIndex = 1; distIndex <= 32f; distIndex *= 2f) {
			float start = (float) Math.random() * 360f;
			for (float angle = start; angle < start + 360; angle += (30f+(float)Math.random()*60f)) {
				Vector2f loc = Misc.getUnitVectorAtDegreeAngle(angle);
				loc.scale(incr * distIndex);
				Vector2f.add(dest, loc, loc);
				tested.add(loc);
				if (AjimusUtils.isLocationClear(loc,checkDist)) {
					return loc;
				}
			}
		}
		
		if (tested.isEmpty()) return dest; // shouldn't happen
		
		return tested.pick();
	}
	//from alex
	private static boolean isLocationClear(Vector2f loc,float checkDist) {
		for (ShipAPI other : Global.getCombatEngine().getShips()) {
			if (other.isShuttlePod()) continue;
			if (other.isFighter()) continue;
			
			Vector2f otherLoc = other.getShieldCenterEvenIfNoShield();
			float otherR = other.getShieldRadiusEvenIfNoShield();
			if (other.isPiece()) {
				otherLoc = other.getLocation();
				otherR = other.getCollisionRadius();
			}
			
			
			float dist = Misc.getDistance(loc, otherLoc);
			float r = otherR;
			//r = Math.min(r, Misc.getTargetingRadius(loc, other, false) + r * 0.25f);
			if (dist < r + checkDist) {
				return false;
			}
		}
		for (CombatEntityAPI other : Global.getCombatEngine().getAsteroids()) {
			float dist = Misc.getDistance(loc, other.getLocation());
			if (dist < other.getCollisionRadius() + checkDist) {
				return false;
			}
		}
		
		return true;
	}

    //MissileTypes:"MISSILE","ROCKET","MISSILE_TWO_STAGE_SECOND_UNGUIDED","BOMB","BOMB_WITH_SLOW","CIRCLE_TARGET","HEATSEEKER","PHASE_MINE","PHASE_CHARGE","NO_AI","MIRV"
    public static boolean isGuidedMissile(String typeString){
        return (typeString.equals("MISSILE")||typeString.equals("MISSILE_TWO_STAGE_SECOND_UNGUIDED")||typeString.equals("CIRCLE_TARGET")||typeString.equals("HEATSEEKER")||(typeString.equals("MIRV")));
    }

    public static DamagingExplosionSpec createExplosionSpec(float damage,DamageType type,Color particleC,Color explosionC,float coreR,float R,float dur) {
        DamagingExplosionSpec spec = new DamagingExplosionSpec(
                dur, // duration
                R, // radius
                coreR, // coreRadius
                damage, // maxDamage
                damage / 2f, // minDamage
                CollisionClass.PROJECTILE_FF, // collisionClass
                CollisionClass.PROJECTILE_FIGHTER, // collisionClassByFighter
                3f, // particleSizeMin
                3f, // particleSizeRange
                0.5f, // particleDuration
                150, // particleCount
                particleC, // particleColor
                explosionC // explosionColor
        );

        spec.setDamageType(type);
        spec.setUseDetailedExplosion(false);
        spec.setSoundSetId("explosion_guardian");
        return spec;
    }

    public static boolean hasIncompatible(List<String> IncompatibleMods, HullModSpecAPI spec, ShipAPI ship){
        boolean hasIc = false;
        for(String ic:IncompatibleMods){
            if(!spec.getId().equals(ic)) hasIc = hasIc||ship.getVariant().hasHullMod(ic);
        }
        return hasIc;
    }

    public static String FormatMapOutPut(Map<HullSize,Float> m){
        String o = "";
        if(m.containsKey(HullSize.FIGHTER)){
            o+=(int)((float)m.get(HullSize.FIGHTER));
            o+="/";
        }
        if(m.containsKey(HullSize.FRIGATE)){
            o+=(int)((float)m.get(HullSize.FRIGATE));
            o+="/";
        }
        if(m.containsKey(HullSize.DESTROYER)){
            o+=(int)((float)m.get(HullSize.DESTROYER));
            o+="/";
        }
        if(m.containsKey(HullSize.CRUISER)){
            o+=(int)((float)m.get(HullSize.CRUISER));
            o+="/";
        }
        if(m.containsKey(HullSize.CAPITAL_SHIP)){
            o+=(int)((float)m.get(HullSize.CAPITAL_SHIP));

        }
        return o;
    }

    public static String FormatMapOutPutWithPercentage(Map<HullSize,Float> m){
        String o = "";
        if(m.containsKey(HullSize.FIGHTER)){
            o+=(int)((float)m.get(HullSize.FIGHTER));
            o+="%";
            o+="/";
        }
        if(m.containsKey(HullSize.FRIGATE)){
            o+=(int)((float)m.get(HullSize.FRIGATE));
            o+="%";
            o+="/";
        }
        if(m.containsKey(HullSize.DESTROYER)){
            o+=(int)((float)m.get(HullSize.DESTROYER));
            o+="%";
            o+="/";
        }
        if(m.containsKey(HullSize.CRUISER)){
            o+=(int)((float)m.get(HullSize.CRUISER));
            o+="%";
            o+="/";
        }
        if(m.containsKey(HullSize.CAPITAL_SHIP)){
            o+=(int)((float)m.get(HullSize.CAPITAL_SHIP));
            o+="%";
        }
        return o;
    }


    public static void setTraitorTrigger(){
        if(!Global.getSector().getMemoryWithoutUpdate().contains(HSIIds.CAMPAIGN_FLAG.TRAITOR_BASE)){
            Global.getSector().getMemoryWithoutUpdate().set(HSIIds.CAMPAIGN_FLAG.TRAITOR_BASE,true);
        }
    }

    //from AnyIDElse
    public static boolean isInRefit(ShipAPI ship) {
        if (ship.getOriginalOwner() != -1) return false; // however, when outside refit screen, ship's orig owner may be -1
        if (Global.getCurrentState() == GameState.COMBAT) return false; // not in combat
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null) return false; // why
        if (engine.isSimulation()) return false; // not in sim
        if (engine.getCombatUI() != null) return false; // not ui
        return true;
    }

    public static SpriteEntity renderInBattleSpace(SpriteAPI sprite,
                                                       Vector2f loc,
                                                       Vector2f vel,
                                                       Vector2f size,
                                                       Vector2f growth,
                                                       float angle,
                                                       float spin,
                                                       Color color,
                                                       boolean additive,
                                                       float fadein,
                                                       float full,
                                                       float fadeout){
        return RenderingUtil.createParticleField(loc,1,VectorUtils.getFacing(vel),0,null,new Vector2f(vel.length(),vel.length()),
                new Vector2f(angle,angle),new Vector2f(spin,spin),new Vector4f(size.x,size.x,size.y,size.y),new Vector4f(growth.x,growth.x,growth.y,growth.y),
                color,null,null,null,sprite,null,fadein,full,fadeout,0f,additive);
    }

    public static void DeployEnemyShipsInLine(List<FleetMemberAPI> toDeploy,CombatFleetManagerAPI manager,CombatEngineAPI engine){
        float accumulatedL= 0,accumulatedR = 0;
        float backward = 1000f,backwardToAdd = 500f;
        int lastBackWard = 0;
        for(int i = 0;i<toDeploy.size();i++){
            Vector2f loc = new Vector2f();
            if(i%2==0){
                if((i-lastBackWard)!=0){
                    accumulatedR+=toDeploy.get(i).getHullSpec().getCollisionRadius()+50f;
                    if(accumulatedR>engine.getMapWidth()*0.33f){
                        lastBackWard = i;
                        backward+=backwardToAdd;
                        accumulatedR = 0;
                    }
                }
                loc = new Vector2f(engine.getMapWidth()/2f+accumulatedR,engine.getMapHeight()/2f+backward);
            }else{
                if((i-lastBackWard)!=0){
                    accumulatedL+=toDeploy.get(i).getHullSpec().getCollisionRadius()+50f;
                    if(accumulatedL>engine.getMapWidth()*0.33f){
                        lastBackWard = i;
                        backward+=backwardToAdd;
                        accumulatedL = 0;
                    }
                }
                loc = new Vector2f(engine.getMapWidth()/2f+accumulatedL,engine.getMapHeight()/2f+backward);
            }
            manager.spawnFleetMember(toDeploy.get(i),loc,270f,(backward+2000f)/600f);
            backwardToAdd = Math.max(backwardToAdd,toDeploy.get(i).getHullSpec().getCollisionRadius()+50f);
            if(i-lastBackWard!=0) {
                if (i % 2 == 0) {
                    accumulatedR += toDeploy.get(i).getHullSpec().getCollisionRadius();
                } else {
                    accumulatedL += toDeploy.get(i).getHullSpec().getCollisionRadius();
                }
            }else{
                accumulatedR += toDeploy.get(i).getHullSpec().getCollisionRadius();
                accumulatedL += toDeploy.get(i).getHullSpec().getCollisionRadius();
            }
        }
    }

    public static Vector2f getClosestPointOnBound(
            Vector2f from, float radius,
            BoundsAPI bound) {
        Vector2f result = null;
        float minDistSq = radius * radius;
        boolean found = false;

        float closestX = 0;
        float closestY = 0;

        for (BoundsAPI.SegmentAPI seg:bound.getSegments()) {

            float abx = seg.getP2().getX() - seg.getP1().getX();
            float aby = seg.getP2().getY() - seg.getP1().getY();

            float apx = from.getX() - seg.getP1().getX();
            float apy = from.getY() - seg.getP1().getY();

            float dotAPAB = apx * abx + apy * aby;
            float dotABAB = abx * abx + aby * aby;

            float t = 0f;
            if (dotABAB > 0f) {
                t = dotAPAB / dotABAB;
                if (t < 0f) t = 0f;
                else if (t > 1f) t = 1f;
            }

            float cx = seg.getP1().getX() + t * abx;
            float cy = seg.getP1().getY() + t * aby;

            float dx = from.getX() - cx;
            float dy = from.getY() - cy;
            float distSq = dx * dx + dy * dy;

            if (distSq < minDistSq) {
                minDistSq = distSq;
                closestX = cx;
                closestY = cy;
                found = true;
            }
        }

        if (found) {
            result = new Vector2f(closestX,closestY);
        }

        return result;
    }

    public static boolean rayIntersectsBound(
            float ox, float oy, float dx, float dy,
            BoundsAPI bound) {
        final float EPS = 1e-5f;

        // 保证方向向量归一化
        float len = (float)Math.sqrt(dx * dx + dy * dy);
        if (len < EPS) return false;

        dx /= len;
        dy /= len;

        for (BoundsAPI.SegmentAPI seg : bound.getSegments()) {

            float ax = seg.getP1().x;
            float ay = seg.getP1().y;

            float bx = seg.getP2().x;
            float by = seg.getP2().y;

            float abx = bx - ax;
            float aby = by - ay;

            // cross(D,AB)
            float det = dx * aby - dy * abx;

            if (Math.abs(det) < EPS)
                continue;

            float aox = ax - ox;
            float aoy = ay - oy;

            float t = (aox * aby - aoy * abx) / det;
            float u = (aox * dy - aoy * dx) / det;

            if (t >= -EPS &&
                    u >= -EPS &&
                    u <= 1f + EPS) {
                return true;
            }
        }

        return false;
    }

    @Nullable
    public static Vector2f getRayIntersectionOnBound(
            float ox, float oy, float dx, float dy,
            BoundsAPI bound) {
        final float EPS = 1e-5f;

        float len = (float)Math.sqrt(dx * dx + dy * dy);
        if (len < EPS)
            return null;

        dx /= len;
        dy /= len;

        float minT = Float.MAX_VALUE;

        boolean found = false;

        for (BoundsAPI.SegmentAPI seg : bound.getSegments()) {

            float ax = seg.getP1().x;
            float ay = seg.getP1().y;

            float bx = seg.getP2().x;
            float by = seg.getP2().y;

            float abx = bx - ax;
            float aby = by - ay;

            float det = dx * aby - dy * abx;

            if (Math.abs(det) < EPS)
                continue;

            float aox = ax - ox;
            float aoy = ay - oy;

            float t = (aox * aby - aoy * abx) / det;
            float u = (aox * dy - aoy * dx) / det;

            if (t >= -EPS &&
                    u >= -EPS &&
                    u <= 1f + EPS) {

                if (t < minT) {
                    minT = t;
                    found = true;
                }
            }
        }

        if (!found)
            return null;

        return new Vector2f(
                ox + dx * minT,
                oy + dy * minT
        );
    }

    public static Vector2f getThickRayIntersectionOnBound(float ox, float oy, float dx, float dy,
                                                          BoundsAPI bound,float testInterval,int testCount){
        Vector2f normal =
                new Vector2f(-dy, dx);

        for(float r=-testInterval*testCount;r<=testCount*testInterval;r+=testInterval){

            float x = ox + normal.x*r;
            float y = oy + normal.y*r;

            Vector2f out = getRayIntersectionOnBound(x,y,dx,dy,bound);
            if(out!=null) return out;
        }

        return null;
    }

    public static Vector2f getRayIntersectionOnBoundV2(
            Vector2f start,
            Vector2f end,
            BoundsAPI bounds,
            Vector2f entityCenter,
            float entityFacing)
    {
        if (bounds == null)
            return null;

        final float epsilon = 1e-5f;
        Matrix2f transform = new Matrix2f();
        TransformUtil.createSimpleRotateMatrix(entityFacing, transform);

        Vector2f rayDirection = Vector2f.sub(end, start, null);
        if (rayDirection.lengthSquared() <= epsilon * epsilon)
            return null;

        float bestRayFactor = Float.MAX_VALUE;
        Vector2f bestPoint = null;

        Vector2f p1 = new Vector2f();
        Vector2f p2 = new Vector2f();
        Vector2f segmentDirection = new Vector2f();

        for (BoundsAPI.SegmentAPI segment : bounds.getOrigSegments()) {

            p1.set(segment.getP1());
            p2.set(segment.getP2());

            Matrix2f.transform(transform, p1, p1);
            Matrix2f.transform(transform, p2, p2);

            p1.x += entityCenter.x;
            p1.y += entityCenter.y;

            p2.x += entityCenter.x;
            p2.y += entityCenter.y;

            Vector2f.sub(p2, p1, segmentDirection);
            float cross = rayDirection.x * segmentDirection.y
                    - rayDirection.y * segmentDirection.x;
            if (Math.abs(cross) <= epsilon)
                continue;

            float relativeX = p1.x - start.x;
            float relativeY = p1.y - start.y;
            float rayFactor = (relativeX * segmentDirection.y
                    - relativeY * segmentDirection.x) / cross;
            float segmentFactor = (relativeX * rayDirection.y
                    - relativeY * rayDirection.x) / cross;

            if (rayFactor < -epsilon || rayFactor > 1f + epsilon
                    || segmentFactor < -epsilon || segmentFactor > 1f + epsilon)
                continue;

            rayFactor = MathUtils.clamp(rayFactor, 0f, 1f);
            if (rayFactor < bestRayFactor) {
                bestRayFactor = rayFactor;
                bestPoint = new Vector2f(
                        start.x + rayDirection.x * rayFactor,
                        start.y + rayDirection.y * rayFactor);
            }
        }

        return bestPoint;
    }

    /**
     * Finds the nearest intersection between a finite-width ray segment and an entity's exact bounds.
     *
     * The ray width is sampled evenly across its diameter. Each sample uses the endpoint-inclusive
     * segment intersection above, and the earliest hull contact along the firing direction is returned.
     *
     * @param start ray segment start in combat coordinates
     * @param end ray segment end in combat coordinates
     * @param bounds entity bounds in their original local coordinates
     * @param entityCenter entity center in combat coordinates
     * @param entityFacing entity facing in degrees
     * @param rayRadius half of the ray's collision width
     * @param sampleInterval maximum spacing between adjacent sample rays
     * @return nearest point on the exact bounds touched by the finite-width ray, or null if none is found
     */
    @Nullable
    public static Vector2f getThickRayIntersectionOnBoundV2(
            Vector2f start,
            Vector2f end,
            BoundsAPI bounds,
            Vector2f entityCenter,
            float entityFacing,
            float rayRadius,
            float sampleInterval)
    {
        if (bounds == null)
            return null;

        Vector2f rayDirection = Vector2f.sub(end, start, null);
        float rayLength = rayDirection.length();
        if (rayLength <= 0.001f)
            return null;

        if (rayRadius <= 0f)
            return getRayIntersectionOnBoundV2(start, end, bounds, entityCenter, entityFacing);

        rayDirection.scale(1f / rayLength);
        Vector2f rayNormal = new Vector2f(-rayDirection.y, rayDirection.x);

        float diameter = rayRadius * 2f;
        int intervalCount = Math.max(2, (int) Math.ceil(diameter / Math.max(sampleInterval, 0.001f)));
        if ((intervalCount & 1) != 0)
            intervalCount++;

        float bestAlongRay = Float.MAX_VALUE;
        float bestOffsetMagnitude = Float.MAX_VALUE;
        Vector2f bestPoint = null;

        for (int index = 0; index <= intervalCount; index++) {
            float offset = -rayRadius + diameter * index / intervalCount;
            Vector2f offsetVector = new Vector2f(rayNormal);
            offsetVector.scale(offset);

            Vector2f sampleStart = Vector2f.add(start, offsetVector, null);
            Vector2f sampleEnd = Vector2f.add(end, offsetVector, null);
            Vector2f hitPoint = getRayIntersectionOnBoundV2(
                    sampleStart,
                    sampleEnd,
                    bounds,
                    entityCenter,
                    entityFacing);
            if (hitPoint == null)
                continue;

            Vector2f fromStart = Vector2f.sub(hitPoint, start, null);
            float alongRay = Vector2f.dot(fromStart, rayDirection);
            float offsetMagnitude = Math.abs(offset);
            if (alongRay < bestAlongRay - 0.001f
                    || (Math.abs(alongRay - bestAlongRay) <= 0.001f
                    && offsetMagnitude < bestOffsetMagnitude)) {
                bestAlongRay = alongRay;
                bestOffsetMagnitude = offsetMagnitude;
                bestPoint = hitPoint;
            }
        }

        return bestPoint;
    }

}
