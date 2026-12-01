package org.ajimu.HaloDynamics.shipsystems.scripts;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.impl.combat.BaseShipSystemScript;
import com.fs.starfarer.api.util.IntervalUtil;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.api.util.TimeoutTracker;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;
import org.ajimu.HaloDynamics.scripts.HSIRenderer.HSICombatRendererV2;
import org.ajimu.HaloDynamics.scripts.HSIRenderer.HSITSControlFxObject;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.VectorUtils;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class HSITSControl extends BaseShipSystemScript {
    private ShipAPI ship;

    private Vector2f targetLoc = null;
    public static final Color JITTER_COLOR = new Color(25, 171, 224, 55);
    public static final Color JITTER_UNDER_COLOR = new Color(25, 171, 224, 55);
    public static final Color AFTERIMAGE_COLOR = new Color(25, 171, 224, 155);

    private IntervalUtil afterImageTest = new IntervalUtil(0.2f, 0.2f);

    private CombatEngineAPI engine = Global.getCombatEngine();

    private IntervalUtil projChecker = new IntervalUtil(0.1f,0.1f);

    private TimeoutTracker<BeamAPI> deflectBeam =  new TimeoutTracker<>();

    private Map<BeamAPI,Vector2f> beamEnd = new HashMap<>();

    @Override
    public void apply(MutableShipStatsAPI stats, String id, State state, float effectLevel) {
        if(ship==null){
            if(stats.getEntity() instanceof ShipAPI){
                ship = (ShipAPI) stats.getEntity();
            }else{
                return;
            }
        }

        if(fxObject == null) {
            fxObject = new HSITSControlFxObject(ship, ship.getPhaseCloak());
            HSICombatRendererV2.getInstance().addFxObject(fxObject);
        }
        float amount = engine.getElapsedInLastFrame();

        ship.getMutableStats().getTimeMult().modifyMult(id,(1f+effectLevel*3f));
        if(ship == Global.getCombatEngine().getPlayerShip()){
            Global.getCombatEngine().getTimeMult().modifyMult(id,1f/(1f+effectLevel*3f));
        }
        float jitterLevel = (float) (Math.pow(effectLevel, 2));
        ship.setJitter(this, JITTER_COLOR, jitterLevel, 1, 0, jitterLevel * 3f);
        ship.setJitterUnder(this, JITTER_UNDER_COLOR, jitterLevel, 15, 0f, 4f + jitterLevel * 3f);
        afterImageTest.advance(Global.getCombatEngine().getElapsedInLastFrame());
        if (afterImageTest.intervalElapsed()) {
            ship.addAfterimage(AFTERIMAGE_COLOR, 0, 0, ship.getVelocity().getX() * (-1),
                    ship.getVelocity().getY() * (-1), 1f, 0.1f, 0.3f, 0.1f, false, true, false);
        }
        //}
        projChecker.advance(amount);
        deflectBeam.advance(amount);
        if(!deflectBeam.getItems().isEmpty()){
            java.util.List<BeamAPI> toRemove = new ArrayList<>();
            for(BeamAPI beam: deflectBeam.getItems()){
                if(beam.getBrightness()<=0){
                    toRemove.add(beam);
                }
            }
            for(BeamAPI b:toRemove){
                deflectBeam.remove(b);
                beamEnd.remove(b);
            }
        }

        if(!beamEnd.isEmpty()){
            List<BeamAPI> toRemove = new ArrayList<>();
            for(BeamAPI key: beamEnd.keySet()){
                if(deflectBeam.contains(key)) continue;
                toRemove.add(key);
            }
            for(BeamAPI b:toRemove){
                beamEnd.remove(b);
            }
            for(BeamAPI b: beamEnd.keySet()){
                b.getTo().set(beamEnd.get(b));
            }
        }
        //偏转
        if(projChecker.intervalElapsed()) {
            for (DamagingProjectileAPI proj : engine.getProjectiles()) {
                if (proj.getOwner() != ship.getOwner()) {
                    if (Misc.getDistance(proj.getLocation(),
                            new Vector2f(ship.getLocation())) < (ship.getCollisionRadius() + 400f)) {
                        if (proj.getCustomData().containsKey("HSITSControlDeflected")) continue;
                        float dis = (float) (ship.getCollisionRadius() + 200f * Math.random());
                        float angle = 0;
                        float diff = MathUtils.getShortestRotation(ship.getFacing(), VectorUtils.getFacing(proj.getVelocity()));
                        if (diff < -120f) {
                            angle = VectorUtils.getFacing(proj.getVelocity()) + 30f + (float) Math.random() * 30f;
                        } else if (diff > 120f) {
                            angle = VectorUtils.getFacing(proj.getVelocity()) - 30f - (float) Math.random() * 30f;
                        } else {
                            angle = VectorUtils.getFacing(proj.getVelocity());
                        }
                        Vector2f vec = Misc.getUnitVectorAtDegreeAngle(angle);
                        float distMult = (proj instanceof MissileAPI)?3f:1f;
                        vec.scale(dis*distMult);
                        if(fxObject!=null) {
                            fxObject.addData(new HSITSControlFxObject.HSITSControlData(
                                    MathUtils.clamp(proj.getDamageAmount() / 200f, 0.7f, 1.5f),
                                    new Vector2f(proj.getLocation()),
                                    proj.getFacing(),
                                    Vector2f.add(new Vector2f(ship.getLocation()), vec, null),
                                    angle,
                                    MathUtils.clamp(proj.getDamageAmount() / 10f, 10f, 30f),
                                    null));
                        }
                        proj.getLocation().set(Vector2f.add(new Vector2f(ship.getLocation()), vec, null));
                        //engine.addNebulaParticle(proj.getLocation(), ship.getVelocity(),
                        //        proj.getCollisionRadius(),
                        //        0.2f, 0.7f, 0.4f, 1f, AFTERIMAGE_COLOR);
                        proj.getVelocity().set((Vector2f) Misc.getUnitVectorAtDegreeAngle(angle).scale(proj.getVelocity().length()));
                        proj.setCustomData("HSITSControlDeflected", true);
                    }
                }
            }
        }

        if(projChecker.intervalElapsed()) {
            for (BeamAPI beam : engine.getBeams()) {
                if (beam.getSource().getOwner() != ship.getOwner()&&!deflectBeam.contains(beam)) {
                    Vector2f nearest = MathUtils.getNearestPointOnLine(new Vector2f(ship.getLocation()), beam.getFrom(), beam.getTo());
                    float dist = MathUtils.getDistance(new Vector2f(ship.getLocation()), nearest);
                    if(dist<ship.getCollisionRadius()+100f&&beam.getRayEndPrevFrame()!=null&&Misc.getDistance(beam.getRayEndPrevFrame(),new Vector2f(ship.getLocation()))<ship.getCollisionRadius()+100f){
                        deflectBeam.add(beam,3f);
                    }
                    Vector2f end = Vector2f.add(new Vector2f(ship.getLocation()),(Vector2f)VectorUtils.getDirectionalVector(new Vector2f(ship.getLocation()),beam.getFrom()).scale(ship.getCollisionRadius()+75f) ,null);
                        /*fxObject.addData(new HSITSControlFxObject.HSITSControlData(
                                1f,
                                new Vector2f(end),
                                VectorUtils.getAngle(beam.getFrom(),end),
                                null,
                               0f,
                                beam.getWidth()+6f,
                                beam));*/
                    beamEnd.put(beam,end);
                }
            }
        }
    }

    private HSITSControlFxObject fxObject = null;

    @Override
    public void unapply(MutableShipStatsAPI stats, String id) {
        if(ship==null){
            if(stats.getEntity() instanceof ShipAPI){
                ship = (ShipAPI) stats.getEntity();
            }else{
                return;
            }
        }
        if(fxObject == null) {
            fxObject = new HSITSControlFxObject(ship, ship.getPhaseCloak());
            HSICombatRendererV2.getInstance().addFxObject(fxObject);
        }
        ship.getMutableStats().getTimeMult().unmodify(id);
        Global.getCombatEngine().getTimeMult().unmodify(id);
        targetLoc = null;
    }

    public StatusData getStatusData(int index, State state, float effectLevel) {
        if (index == 0) {
            return new StatusData(HSII18nUtil.getShipSystemString("HSITSControl"), false);
        }
        return null;
    }
}
