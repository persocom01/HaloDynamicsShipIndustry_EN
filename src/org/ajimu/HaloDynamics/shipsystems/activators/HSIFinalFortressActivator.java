package org.ajimu.HaloDynamics.shipsystems.activators;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.util.IntervalUtil;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.VectorUtils;
import org.lazywizard.lazylib.combat.AIUtils;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.subsystems.MagicSubsystem;

import java.util.HashMap;
import java.util.Map;

public class HSIFinalFortressActivator extends MagicSubsystem {

    public HSIFinalFortressActivator(ShipAPI ship) {
        super(ship);
    }

    private boolean once = true;

    @Override
    public int getOrder() {
        return 1000;
    }

    @Override
    public float getInDuration() {
        return 0.8f;
    }

    @Override
    public float getOutDuration() {
        return 0.8f;
    }

    @Override
    public float getBaseActiveDuration() {
        return 6.4f;
    }

    @Override
    public float getBaseCooldownDuration() {
        return 4f;
    }

    @Override
    public float getBaseChargeRechargeDuration() {
        return 10f;
    }

    @Override
    protected int getMaxCharges() {
        return 2;
    }

    private IntervalUtil threatChecker = new IntervalUtil(0.05f, 0.1f);

    private Vector2f weightedDefensiveDir = new Vector2f();
    private final int r = (Math.random()>0.5f)?-1:1;
    @Override
    public boolean shouldActivateAI(float amount) {
        if(!canActivate()) return false;
        //normal movement
        weightedDefensiveDir = new Vector2f();
        float potential = 0;
        for (DamagingProjectileAPI proj : Global.getCombatEngine().getProjectiles()) {
            if (proj.getOwner() == ship.getOwner())
                continue;
            float dist = MathUtils.getDistanceSquared(proj.getLocation(), ship.getLocation());
            if ( dist>90000)
                continue;
            if(dist<2.5f*ship.getCollisionRadius()*ship.getCollisionRadius()) {
                potential += ((proj.getDamageType().equals(DamageType.FRAGMENTATION)) ? 0.25f : 1f)
                        * proj.getDamage().getDamage();
            }
            Vector2f dir = VectorUtils.getDirectionalVector(ship.getLocation(),proj.getLocation());
            VectorUtils.rotate(dir,70f+20f*(float)Math.random()*r,dir);
            dir.scale(proj.getDamageAmount()/10f);
            Vector2f.add(weightedDefensiveDir,dir,weightedDefensiveDir);
        }

        for(BeamAPI beam:Global.getCombatEngine().getBeams()){
            if(beam.getSource().getOwner()==ship.getOwner()) continue;
            Vector2f nearest = MathUtils.getNearestPointOnLine(ship.getLocation(),beam.getFrom(),beam.getTo());
            if(MathUtils.getDistance(ship.getLocation(),nearest)<ship.getCollisionRadius()*1.2f){
                potential+=beam.getDamage().getDamage()/2f;
            }
            Vector2f dir = VectorUtils.getDirectionalVector(nearest,ship.getLocation());
            VectorUtils.rotate(dir,70f+20f*(float)Math.random()*r,dir);
            dir.scale(beam.getDamage().getDamage()/20f);
            Vector2f.add(weightedDefensiveDir,dir,weightedDefensiveDir);
        }

        for(ShipAPI e: AIUtils.getNearbyEnemies(ship,500f)){
            if(e.getHullLevel()<=0.05f){
                Vector2f.add(weightedDefensiveDir, (Vector2f) Misc.getUnitVectorAtDegreeAngle(Misc.getAngleInDegrees(e.getLocation(),ship.getLocation())-10f).scale(200f+50f*e.getHullSize().ordinal()),weightedDefensiveDir);
            }
        }

        //system burst movement
        boolean shouldDo = false;
        threatChecker.advance(amount);
        if (threatChecker.intervalElapsed()) {
            float lim = 500f*ship.getHullLevel();
            shouldDo = potential>=lim;
        }
        if (shouldDo) {
            ship.getAIFlags().setFlag(ShipwideAIFlags.AIFlags.SYSTEM_TARGET_COORDS,1f,Vector2f.add(ship.getLocation(),weightedDefensiveDir,null));
            ship.giveCommand(ShipCommand.TOGGLE_SHIELD_OR_PHASE_CLOAK, ship.getMouseTarget(), 0);
        }

        return shouldDo;
    }

    private static float RANGE = 3000;

    protected static float DAMAGE_REDUCTION = 50f;

    protected static float ROF_REDUCTION = 50f;

    private float ARMOR_CAL = 0f;

    protected static Map<ShipAPI.HullSize,Float> armorLevel = new HashMap<>();
    static {
        armorLevel.put(ShipAPI.HullSize.FIGHTER,3f);
        armorLevel.put(ShipAPI.HullSize.FRIGATE,8f);
        armorLevel.put(ShipAPI.HullSize.DESTROYER,11f);
        armorLevel.put(ShipAPI.HullSize.CRUISER,15f);
        armorLevel.put(ShipAPI.HullSize.CAPITAL_SHIP,20f);

    }

    protected static final String KEY = "HSIFinalFortress";

    @Override
    public void advance(float amount, boolean isPaused) {
        if(!isPaused&&isOn()){
            String id = KEY+ ship.getName();
            float effectLevel = getEffectLevel();
            for(ShipAPI enemies: AIUtils.getNearbyEnemies(ship,RANGE)){
                enemies.setShipTarget(ship);
                ARMOR_CAL+=armorLevel.get(enemies.getHullSize());
            }
            stats.getMaxArmorDamageReduction().modifyFlat(id,0.1f*effectLevel);
            stats.getMinArmorFraction().modifyFlat(id,0.15f*effectLevel);
            stats.getHullDamageTakenMult().modifyMult(id,1f-(DAMAGE_REDUCTION*effectLevel/100f));
            stats.getArmorDamageTakenMult().modifyMult(id,1f-(DAMAGE_REDUCTION*effectLevel/100f));
            //stats.getShieldDamageTakenMult().modifyMult(id,1f-(DAMAGE_REDUCTION*effectLevel/100f));
            stats.getEnergyRoFMult().modifyMult(id,(1f-ROF_REDUCTION*effectLevel/100f));
            stats.getBallisticRoFMult().modifyMult(id,(1f-ROF_REDUCTION*effectLevel/100f));
            stats.getMissileRoFMult().modifyMult(id,(1f-ROF_REDUCTION*effectLevel/100f));
            for(MissileAPI missile:AIUtils.getNearbyEnemyMissiles(ship,1500f+ship.getCollisionRadius())){
                if(missile.isFizzling()||missile.isExpired()||!missile.isGuided()) continue;
                if(missile.getOwner()==ship.getOwner()) continue;
                if(missile.getMissileAI() instanceof GuidedMissileAI){
                    ((GuidedMissileAI) missile.getMissileAI()).setTarget(ship);
                }

            }
        }
    }

    @Override
    public void onFinished() {
        String id = KEY+ ship.getName();
        stats.getMaxArmorDamageReduction().unmodify(id);
        stats.getMinArmorFraction().unmodify(id);
        stats.getMinArmorFraction().modifyFlat(id+"_Passive",0.05f);
        stats.getHullDamageTakenMult().unmodify(id);
        stats.getArmorDamageTakenMult().unmodify(id);

        stats.getEnergyRoFMult().unmodify(id);
        stats.getBallisticRoFMult().unmodify(id);
        stats.getMissileRoFMult().unmodify(id);
    }

    @Override
    public String getDisplayText() {
        return HSII18nUtil.getShipSystemString("HSIFFAName");
    }
}
