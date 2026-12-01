package org.ajimu.HaloDynamics.weapons.scripts.proj;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.kit.AjimusUtils;
import org.boxutil.util.CalculateUtil;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.VectorUtils;
import org.lazywizard.lazylib.combat.AIUtils;
import org.lwjgl.util.vector.Vector2f;

public class HSIInstantHitOnFireEffect implements OnFireEffectPlugin {

    protected static final boolean TEST = false;

    /** Extra distance used to include targets whose near edge is inside the weapon's nominal range. */
    protected static final float RANGE_EXTENSION = 30f;

    /** Maximum spacing between sample rays used for finite-width exact-bound collision checks. */
    protected static final float EXACT_BOUND_SAMPLE_INTERVAL = 5f;

    @Override
    public void onFire(DamagingProjectileAPI projectile, WeaponAPI weapon, CombatEngineAPI engine) {
        Vector2f start = projectile.getLocation();
        float dist = weapon.getRange() + RANGE_EXTENSION;
        float velFacing = projectile.getFacing();
        float projectileHalfWidth = projectile.getProjectileSpec() == null
                ? 0f
                : Math.max(0f, projectile.getProjectileSpec().getWidth() * 0.5f);
        boolean shieldHit = false;
        ShipAPI target = null;
        Vector2f point = null;
        Vector2f rayDirection = Misc.getUnitVectorAtDegreeAngle(velFacing);
        Vector2f end = Vector2f.add(start, (Vector2f) new Vector2f(rayDirection).scale(dist), null);
        for(ShipAPI e: AIUtils.getNearbyEnemies(weapon.getShip(),weapon.getRange()+weapon.getShip().getCollisionRadius()+300f)){
            if(e.isShipWithModules()){
                for(ShipAPI module: e.getChildModulesCopy()){
                    boolean isUsingShield = module.getShield()!=null&&module.getShield().isOn();
                    boolean shouldConsiderShield = isUsingShield;
                    if(isUsingShield){
                        float shieldFacing = module.getShield().getFacing();
                        float arc = module.getShield().getActiveArc();
                        float linkFacing = VectorUtils.getAngle(module.getShieldCenterEvenIfNoShield(),start);
                        shouldConsiderShield = Math.abs(MathUtils.getShortestRotation(linkFacing, shieldFacing)) <= arc / 2f;
                    }
                    if(shouldConsiderShield){
                        Vector2f hitPoint = getCircleSurfaceHitPoint(start, end,
                                module.getShieldCenterEvenIfNoShield(),
                                module.getShieldRadiusEvenIfNoShield(), projectileHalfWidth);
                        if(hitPoint != null){
                            float d = getDistanceAlongRay(start, hitPoint, rayDirection);
                            if(d<dist){
                                dist = d;
                                target = module;
                                point = hitPoint;
                                shieldHit = true;
                            }
                        }
                    }else{
                        if(CalculateUtil.checkIntersectionRayCircle(start,velFacing,module.getLocation(),
                                module.getCollisionRadius() + projectileHalfWidth)){
                            if(module.getExactBounds() == null){
                                Vector2f hitPoint = getCircleSurfaceHitPoint(start, end, module.getLocation(),
                                        module.getCollisionRadius(), projectileHalfWidth);
                                if(hitPoint == null) continue;
                                float d = getDistanceAlongRay(start, hitPoint, rayDirection);
                                if(d<dist){
                                    dist = d;
                                    target = module;
                                    point = hitPoint;
                                    shieldHit = false;
                                }
                            }else{
                                Vector2f hitPoint = AjimusUtils.getThickRayIntersectionOnBoundV2(
                                        start, end, module.getExactBounds(), module.getLocation(), module.getFacing(),
                                        projectileHalfWidth, EXACT_BOUND_SAMPLE_INTERVAL);
                                if(hitPoint == null) continue;
                                float d = getDistanceAlongRay(start, hitPoint, rayDirection);
                                if(d<dist){
                                    dist = d;
                                    target = module;
                                    point = hitPoint;
                                    shieldHit = false;
                                }
                            }
                        }
                    }
                }
            }

                boolean isUsingShield = e.getShield()!=null&&e.getShield().isOn();
                boolean shouldConsiderShield = isUsingShield;
                if(TEST) Global.getLogger(this.getClass()).info(e.getName()+" using Shield "+shouldConsiderShield);
                if(isUsingShield){
                    float shieldFacing = e.getShield().getFacing();
                    float arc = e.getShield().getActiveArc();
                    float linkFacing = VectorUtils.getAngle(e.getShieldCenterEvenIfNoShield(),start);
                    shouldConsiderShield = Math.abs(MathUtils.getShortestRotation(linkFacing, shieldFacing)) <= arc / 2f;
                }
                if(TEST) Global.getLogger(this.getClass()).info(e.getName()+" shouldConsiderShield "+shouldConsiderShield);
                if(shouldConsiderShield){
                    Vector2f hitPoint = getCircleSurfaceHitPoint(start, end, e.getShieldCenterEvenIfNoShield(),
                            e.getShieldRadiusEvenIfNoShield(), projectileHalfWidth);
                    if(hitPoint != null){
                        float d = getDistanceAlongRay(start, hitPoint, rayDirection);
                        if(TEST) Global.getLogger(this.getClass()).info(e.getName()+" intersect shield,dist :"+d);
                        if(d<dist){
                            dist = d;
                            target = e;
                            point = hitPoint;
                            shieldHit = true;
                        }
                    }else{
                        if(TEST) Global.getLogger(this.getClass()).info(e.getName()+" no intersect shield ");
                    }
                }else{
                    if(CalculateUtil.checkIntersectionRayCircle(start,velFacing,e.getLocation(),
                            e.getCollisionRadius() + projectileHalfWidth)){
                        if(e.getExactBounds() == null){
                            Vector2f hitPoint = getCircleSurfaceHitPoint(start, end, e.getLocation(),
                                    e.getCollisionRadius(), projectileHalfWidth);
                            if(hitPoint == null) continue;
                            float d = getDistanceAlongRay(start, hitPoint, rayDirection);
                            if(TEST) Global.getLogger(this.getClass()).info(e.getName()+" intersect bound,dist :"+d);
                            if(d<dist){
                                dist = d;
                                target = e;
                                point = hitPoint;
                                shieldHit = false;
                            }
                        }else{
                            Vector2f hitPoint = AjimusUtils.getThickRayIntersectionOnBoundV2(
                                    start, end, e.getExactBounds(), e.getLocation(), e.getFacing(),
                                    projectileHalfWidth, EXACT_BOUND_SAMPLE_INTERVAL);
                            if(hitPoint == null) continue;
                            float d = getDistanceAlongRay(start, hitPoint, rayDirection);
                            if(TEST) Global.getLogger(this.getClass()).info(e.getName()+" intersect bound,dist :"+d);
                            if(d<dist){
                                dist = d;
                                target = e;
                                point = hitPoint;
                                shieldHit = false;
                            }
                        }
                    }
                }
            }
        if (target != null && point != null) {
            engine.applyDamage(projectile, target, point,
                    projectile.getDamageAmount(), projectile.getDamageType(), projectile.getEmpAmount(),
                    false, false, projectile.getSource(), true);

            if (projectile.getProjectileSpec() != null && projectile.getProjectileSpec().getOnHitEffect() != null) {
                projectile.getProjectileSpec().getOnHitEffect().onHit(projectile, target, point, shieldHit, null, engine);
            }
            engine.removeEntity(projectile);
            if(TEST) Global.getLogger(this.getClass()).info(target.getName()+" instant hit ");
        }else{
            if(TEST) Global.getLogger(this.getClass()).info(" no target found ");
        }
    }

    /**
     * Finds the physical circle surface touched by a finite-width ray segment.
     *
     * @param start ray segment start
     * @param end ray segment end
     * @param center circle center
     * @param radius physical circle radius
     * @param rayRadius half of the ray collision width
     * @return contact point on the physical circle, or null if the expanded circle is not reached
     */
    protected static Vector2f getCircleSurfaceHitPoint(
            Vector2f start,
            Vector2f end,
            Vector2f center,
            float radius,
            float rayRadius)
    {
        float expandedRadius = Math.max(0f, radius + rayRadius);
        Vector2f expandedHit = CalculateUtil.getNearestIntersectionSegmentShield(
                start, end, center, expandedRadius);
        if (expandedHit == null)
            return null;

        Vector2f surfaceDirection = Vector2f.sub(expandedHit, center, null);
        float directionLength = surfaceDirection.length();
        if (directionLength <= 0.001f)
            return new Vector2f(center);

        surfaceDirection.scale(Math.max(0f, radius) / directionLength);
        return Vector2f.add(center, surfaceDirection, null);
    }

    /**
     * Calculates a hit point's forward distance along a normalized ray.
     *
     * @param start ray start
     * @param hitPoint physical hit point
     * @param rayDirection normalized ray direction
     * @return signed distance from the start along the ray direction
     */
    protected static float getDistanceAlongRay(Vector2f start, Vector2f hitPoint, Vector2f rayDirection)
    {
        Vector2f fromStart = Vector2f.sub(hitPoint, start, null);
        return Vector2f.dot(fromStart, rayDirection);
    }
}
