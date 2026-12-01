package org.ajimu.HaloDynamics.shipsystems.activators;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.impl.campaign.ids.Personalities;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.util.FaderUtil;
import com.fs.starfarer.api.util.IntervalUtil;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;
import org.boxutil.util.CalculateUtil;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.VectorUtils;
import org.lazywizard.lazylib.combat.AIUtils;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.subsystems.MagicSubsystem;

import java.awt.*;
import java.util.Iterator;
import java.util.List;

public class HSITurretDeployActivator extends MagicSubsystem {

    public HSITurretDeployActivator(ShipAPI ship) {
        super(ship);
    }

    protected static final float RANGE = 1000f;

    public enum TURRET_SIZE{
        HEAVY,MEDIUM,LIGHT
    }

    public enum SENTRY_MODE{
        SR,LR
    }

    private float rangeForAI = RANGE;
    private float weaponRange = 300f;
    private TURRET_SIZE size = TURRET_SIZE.HEAVY;
    private SENTRY_MODE mode = SENTRY_MODE.LR;
    private boolean ambush = false;
    private String weaponId = "HWI_heavyac";

    @Override
    protected void init() {
        super.init();
        for(String tag:ship.getVariant().getTags()){
            if(tag.startsWith("HSI_SentryWeapon_")){
                weaponId = tag.substring("HSI_SentryWeapon_".length());
                WeaponSpecAPI spec = Global.getSettings().getWeaponSpec(weaponId);
                if(spec!=null){
                    rangeForAI+=spec.getMaxRange()*(spec.getType().equals(WeaponAPI.WeaponType.MISSILE)?1f:2f);
                    weaponRange = spec.getMaxRange();
                }
            }
            if(tag.startsWith("HSI_SentryWeaponSize_")){
                String tagSize = tag.substring("HSI_SentryWeaponSize_".length());
                size = TURRET_SIZE.valueOf(tagSize);
            }
            if(tag.startsWith("HSI_SentryMode_")){
                String tagMode = tag.substring("HSI_SentryMode_".length());
                mode = SENTRY_MODE.valueOf(tagMode);
            }
            if(tag.equals("HSI_Sentry_Ambush")){
                ambush = true;
            }
        }
        rangeForAI+=(calcRange()-RANGE);
    }

    @Override
    public float getBaseActiveDuration() {
        return 0.1f;
    }

    @Override
    public float getBaseCooldownDuration() {
        return getBaseCooldownDuration(size.name());
    }

    public static float getBaseCooldownDuration(String tsize) {
        TURRET_SIZE size = TURRET_SIZE.valueOf(tsize);
        switch (size){
            case HEAVY -> {
                return 9f;
            }
            case MEDIUM -> {
                return 5f;
            }
            case LIGHT -> {
                return 3f;
            }
        }
        return 12f;
    }

    @Override
    protected int getMaxCharges() {
        return getMaxCharges(size.name());
    }

    public static int getMaxCharges(String tsize) {
        TURRET_SIZE size = TURRET_SIZE.valueOf(tsize);
        switch (size){
            case HEAVY -> {
                return 2;
            }
            case MEDIUM -> {
                return 3;
            }
            case LIGHT -> {
                return 4;
            }
        }
        return 2;
    }

    @Override
    public float getBaseChargeRechargeDuration() {
        return getBaseRechargeDuration(size.name());
    }

    public static float getBaseRechargeDuration(String tsize){
        TURRET_SIZE size = TURRET_SIZE.valueOf(tsize);
        switch (size){
            case HEAVY -> {
                return 30f;
            }
            case MEDIUM -> {
                return 22f;
            }
            case LIGHT -> {
                return 12f;
            }
        }
        return 30f;
    }


    @Override
    public float getBaseInDuration() {
        return 1.5f;
    }

    @Override
    public float getBaseOutDuration() {
        return 0.5f;
    }

    private IntervalUtil timer = new IntervalUtil(0.1f,0.15f);


    @Override
    public boolean shouldActivateAI(float amount) {
        if(!canActivate()) return false;
        if(ship.getAI()==null) return false;
        boolean shouldDo = false;
        timer.advance(amount);
        if(timer.intervalElapsed()) shouldDo = shouldActivate();
        return shouldDo;
    }

    private Vector2f targetLoc = null;
    public static final Color JITTER_COLOR = new Color(25, 171, 224, 55);
    public static final Color JITTER_UNDER_COLOR = new Color(25, 171, 224, 55);

    private static String id = "HSISentryDeployActivator";
    @Override
    public void advance(float amount, boolean isPaused) {
        if(!isPaused&&isIn()){
            ship.setJitterUnder(this, JITTER_UNDER_COLOR, getEffectLevel(), 11, 0f, 3f + getEffectLevel()*25f);
            ship.setJitter(this, JITTER_COLOR, getEffectLevel(), 4, 0f, 0 + getEffectLevel()*25f);
        }
    }

    @Override
    public void onActivate() {
        super.onActivate();
        Vector2f finalLoc = targetLoc;
        if(ship.getAI() == null) finalLoc = ship.getMouseTarget();
        spawnTurret(ship,finalLoc,weaponId,size,ambush);
    }

    @Override
    public void onFinished() {
        super.onFinished();
        targetLoc = null;
    }


    public boolean shouldActivate(){
        ShipAPI enemy = AIUtils.getNearestEnemy(ship);
        if(enemy!=null&& Misc.getDistance(enemy.getLocation(),ship.getLocation())<=rangeForAI+ship.getCollisionRadius()+enemy.getCollisionRadius()){
            switch (mode){
                case SR -> {
                    float angle = VectorUtils.getFacing(enemy.getVelocity())+((float)Math.random()-0.5f)*20f;
                    if(CalculateUtil.checkIntersectionRayCircle(enemy.getLocation(),angle,ship.getLocation(),calcRange())){
                        targetLoc = CalculateUtil.getNearestIntersectionRayCircle(enemy.getLocation(),angle,ship.getLocation(),calcRange());
                    }else{
                        targetLoc = (Vector2f.add(ship.getLocation(),(Vector2f)VectorUtils.getDirectionalVector(ship.getLocation(), enemy.getLocation()).scale(calcRange()*(float)(0.9f+0.1f*Math.random())),null));
                        float distCheck = Misc.getDistance(targetLoc,enemy.getLocation());
                        if(distCheck<weaponRange*0.5f+enemy.getCollisionRadius()){
                            Vector2f.add(targetLoc,(Vector2f)VectorUtils.getDirectionalVector(enemy.getLocation(),ship.getLocation()).scale((float)(1f+0.2f*(Math.random()-0.5f))*(weaponRange*0.5f+enemy.getCollisionRadius()-distCheck)),targetLoc);
                        }
                    }
                    return true;
                }
                case LR -> {
                    float angle = VectorUtils.getAngle(enemy.getLocation(),ship.getLocation());
                    for(int dist = -2;dist<5;dist++) {
                        for (int i = 0; i < 7; i++) {
                            float testAngle = angle + i/2*(int)(Math.pow(-1,i%2)) * 10f + (float) (Math.random() - 0.5f) * 5f;
                            Vector2f testLocation = Vector2f.add(enemy.getLocation(), (Vector2f) Misc.getUnitVectorAtDegreeAngle(testAngle).scale(weaponRange * (1.5f+dist*0.1f)),null);
                            if(MathUtils.getDistanceSquared(ship.getLocation(),testLocation)<=calcRange()*calcRange()){
                                targetLoc = testLocation;
                                return true;
                            }
                        }
                    }
                }
            }
        }
        return false;
    }


    @Override
    public String getDisplayText() {
        return HSII18nUtil.getShipSystemString("HSISentryDeployName");
    }


    @Override
    protected float getRange() {
        return RANGE;
    }

    @Override
    public boolean canActivateInternal() {
        boolean canActivate = super.canActivateInternal();
        if(canActivate){
            if(ship.getAI() == null){
                if(MathUtils.getDistanceSquared(ship.getMouseTarget(),ship.getLocation())>calcRange()*calcRange()){
                    canActivate = false;
                }
            }
        }
        return canActivate;
    }

    public void spawnTurret(ShipAPI source, Vector2f currLoc, String weaponid, TURRET_SIZE size, boolean ambush) {
        CombatEngineAPI engine = Global.getCombatEngine();

        int side = 0;
        if (source != null) {
            side = source.getOwner();
        }

        ShipVariantAPI variant = Global.getSettings().getVariant("HSI_PhaseTurret_HMGTurret");
        variant.clearSlot("WS0001");
        variant.addWeapon("WS0001", weaponid);
        variant.addMod(HullMods.ADVANCED_TARGETING_CORE);
        switch (size){
            case LIGHT -> variant.addMod("HSI_LightTurret");
            case HEAVY -> variant.addMod("HSI_HeavyTurret");
        }
        ShipAPI turret = engine.createFXDrone(variant);
        turret.setCollisionClass(CollisionClass.SHIP);
        turret.setOwner(source.getOwner());
        turret.setDrone(false);
        turret.setHullSize(ShipAPI.HullSize.FRIGATE);
        engine.addEntity(turret);
        turret.getLocation().set(currLoc);
        MutableShipStatsAPI turretStats = turret.getMutableStats();
        ShipAIConfig config = new ShipAIConfig();
        config.alwaysStrafeOffensively = true;
        config.backingOffWhileNotVentingAllowed = false;
        config.turnToFaceWithUndamagedArmor = false;
        config.burnDriveIgnoreEnemies = true;
        boolean carrier = false;
        if (turret.getVariant() != null) {
            carrier = turret.getVariant().isCarrier() && !turret.getVariant().isCombat();
        }
        if (carrier) {
            config.personalityOverride = Personalities.AGGRESSIVE;
            config.backingOffWhileNotVentingAllowed = true;
        } else {
            config.personalityOverride = Personalities.RECKLESS;
        }
        turret.setShipAI(Global.getSettings().createDefaultShipAI(turret,config));
        turret.setHullSize(ShipAPI.HullSize.FIGHTER);

        Global.getCombatEngine().addPlugin(PhaseTurretStats(turret, side,ambush));

        Global.getSoundPlayer().playSound("mine_teleport", 1f, 1f, turret.getLocation(), turret.getVelocity());
    }

    protected EveryFrameCombatPlugin PhaseTurretStats(final ShipAPI mine, final int owner,boolean ambush) {
        return new BaseEveryFrameCombatPlugin() {
            FaderUtil fader = new FaderUtil(0, 0.5f, 0.5f, false, false);
            IntervalUtil maxFlightTime = new IntervalUtil(60f, 60f);

            @Override
            public void advance(float amount, List<InputEventAPI> events) {
                if (Global.getCombatEngine().isPaused())
                    return;
                maxFlightTime.advance(amount);
                if (maxFlightTime.intervalElapsed()) {
                    Global.getCombatEngine().removeEntity(mine);
                    Global.getCombatEngine().removePlugin(this);
                    return;
                }
                if(ambush) {
                    float checkrange = mine.getAllWeapons().get(0).getRange() / 1.5f;
                    Iterator<Object> c = Global.getCombatEngine().getAllObjectGrid().getCheckIterator(
                            mine.getLocation(),
                            checkrange, checkrange);
                    boolean hasEnemyAround = false;
                    while (c.hasNext()) {
                        Object o = c.next();
                        if (o instanceof ShipAPI) {
                            ShipAPI s = (ShipAPI) o;
                            if (s.getOwner() != owner && s.getOwner() != 100) {
                                fader.fadeIn();
                                hasEnemyAround = true;
                                break;
                            }
                        }
                    }
                    if (!hasEnemyAround) fader.fadeOut();
                    if (fader.getBrightness() < 0.2f) {
                        mine.setPhased(true);
                        mine.setOwner(100);
                    } else {
                        mine.setPhased(false);
                        mine.setOwner(owner);
                    }
                    if (fader.getBrightness() < 1) {
                        if (!mine.getAllWeapons().isEmpty())
                            mine.getAllWeapons().get(0).disable();
                    } else {
                        if (!mine.getAllWeapons().isEmpty())
                            mine.getAllWeapons().get(0).repair();
                    }
                    fader.advance(amount);
                    mine.setAlphaMult(Math.max(0, 0.5f + 0.5f * fader.getBrightness()));
                }
                mine.getVelocity().set(0f, 0f);
            }
        };
    }

    public static int getArmor(TURRET_SIZE size){
        switch (size){
            case HEAVY -> {
                return 500;
            }
            case MEDIUM -> {
                return 400;
            }
            case LIGHT -> {
                return 300;
            }
        }
        return 400;
    }

    public static int getHP(TURRET_SIZE size){
        switch (size){
            case HEAVY -> {
                return 1600;
            }
            case MEDIUM -> {
                return 1200;
            }
            case LIGHT -> {
                return 900;
            }
        }
        return 1200;
    }
}
