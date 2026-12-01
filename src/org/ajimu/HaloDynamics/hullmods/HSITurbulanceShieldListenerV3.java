package org.ajimu.HaloDynamics.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.hullmods.ShieldMod.HSIShieldModEffect;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;
import org.ajimu.HaloDynamics.scripts.HSIRenderer.HSICombatRendererV2;
import org.ajimu.HaloDynamics.scripts.HSIRenderer.HSIShieldHitData;
import org.lazywizard.lazylib.VectorUtils;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;

public class HSITurbulanceShieldListenerV3 extends HSITurbulanceShieldListenerV2{

    public static HSITurbulanceShieldListenerV2 getInstance(ShipAPI ship) {
        if (HSITurbulanceShieldListenerV3.hasShield(ship)) {
            return ship.getListeners(HSITurbulanceShieldListenerV3.class).get(0);
        } else {
            HSITurbulanceShieldListenerV3 l = new HSITurbulanceShieldListenerV3(ship);
            ship.addListener(l);
            return l;
        }
    }
    public static boolean hasShield(ShipAPI ship) {
        return ship.hasListenerOfClass(HSITurbulanceShieldListenerV3.class);
    }
    public HSITurbulanceShieldListenerV3(ShipAPI ship) {
        super(ship);
    }
    @Override
    public void init(ShipAPI ship) {
        stats = new HSITurbulanceShieldMutableStats();
        shield = new HSITurbulanceShieldStats();
        if (ship.getVariant().hasHullMod(HullMods.SAFETYOVERRIDES)) {
            stats.getShieldRecoveryRate().modifyMult(HullMods.SAFETYOVERRIDES, 0.5f);
        }
        HSICombatRendererV2.getInstance();
        saveArmor();
        renderData = new HSIShieldRenderData();
        for (HSIShieldModEffect e : shieldEffects) {
            e.applyShieldModificationsAfterShipCreation(this);
        }
        shield.update();
        SHIELD_CONTROL = ship.getShield()!=null;
        shield.setEngageArmorProcess(true);
        getStats().getShieldArmorValue().modifyFlat("HSI_BASE",Math.min(getShield().getShieldCap()*HSIHaloV2.ARMOR_FRAC,HSIHaloV2.SHIELD_ARMOR_MAX));
        if(SHIELD_CONTROL){
            ship.getShield().setArc(0f);
            ship.getShield().setRadius(Math.max(1f,ship.getCollisionRadius()-ship.getHullSize().ordinal()*10f));
            ship.getShield().setSkipRendering(true);
            ship.getShield().setInnerColor(new Color(0,0,0,0));
            ship.getShield().setRingColor(new Color(0,0,0,0));
        }
        stats.getShieldBlockWhenVenting().modifyFlat("HSI_BASE",2f);
    }

    @Override
    public String modifyDamageTaken(Object param, CombatEntityAPI target,
            DamageAPI damage, Vector2f point, boolean shieldHit) {
        log("Start damage record.");
        log("Current Damage:"+damage.getDamage());
        damage.getModifier().unmodify(KEY);
        if ((shield.getCurrent() + shield.getExtra()) <= 0) {
            log("Shield not available.");
            log("Damage record end.");
            log("-------------------------------------------");
            return null;
        }
        if(SHIELD_CONTROL){
            if(!ship.getShield().isOn()&&!(ship.getFluxTracker().isOverloadedOrVenting())){
                log("Shield not available.");
                log("Damage record end.");
                log("-------------------------------------------");
                return null;
            }
        }else{
            if(shieldHit){
                log("Hit on vanlia shield.");
                log("Damage record end.");
                log("-------------------------------------------");
                return null;
            }
        }
        /*if(param instanceof  DamagingProjectileAPI){
            DamagingProjectileAPI explosion = (DamagingProjectileAPI) param;
            if(explosion.getSpawnType().equals(ProjectileSpawnType.OTHER)&&explosion.getProjectileSpec()==null){
                damage.getModifier().modifyMult("HSI_CloseCombat",0.25f);
                log("Explosion type:OTHER.");
            }
        }*/
        if(param == null){
            damage.getModifier().modifyMult("HSI_CloseCombat",0.25f);
            log("Param:null.");
        }
        //if (ship.getFluxTracker().isOverloadedOrVenting()&&isShieldBlockWhileVenting()) return null;
        ParamType type = getType(param,damage);
        log("Damage type:"+type.name());
        float strength = getPierceStrength(damage);
        float damageTakenBase = preProcessDamage(type, damage, point,param);
        if(shield.isEngageArmorProcess()){
            damageTakenBase = engageArmorProcess(damageTakenBase,point,(type.equals(ParamType.BEAM)),strength);
        }
        if (damageTakenBase <= 0.1) {
            damage.getModifier().modifyMult(KEY, 0.0001f);
            log("Damage processed to 0");
            log("Damage record end.");
            log("-------------------------------------------");
            return KEY;
        }
        boolean isSoft = damage.isSoftFlux();
        if(damage.isDps()&&!damage.isForceHardFlux()) isSoft = true;
        if(param instanceof DamagingProjectileAPI){
            if(((DamagingProjectileAPI) param).isFading()) isSoft = true;
        }
        if(param instanceof EmpArcEntityAPI){
            isSoft = true;
        }
        float damageTaken = processDamage(damageTakenBase, type, damage, point);
        if (damageTaken > 0) {
            {
                float t = damageTakenBase / 300f;
                if (t < 1.3f)
                    t = 1.3f;
                if (t > 3f)
                    t = 3f;
                // t += 0.5f;
                float radius = (float) Math.pow(damageTaken, 0.3333333) * 5f;
                if (radius < 10f)
                    radius = 10f;
                if (type == ParamType.BEAM) {
                    BeamAPI beam = (BeamAPI)param;
                    if(beam!=null&&!beamController.contains(beam)&&beam.getBrightness()>0){
                        t = 1f;
                        radius = Math.min(15f,(float) Math.pow(damageTaken, 0.5) * 5f);
                        beamController.add(beam,1f);
                    }
                }
                if(radius>=24){
                    radius = 24;
                }
                // renderer.requestHitData(new HSIShieldHitData(ship, point, Color.WHITE,
                // radius, t));
                // renderer.requestShieldRender(new HSIShieldHitData(ship, point, Color.WHITE,
                // radius, t), t);
                if(!getRenderData().getBlockRender()) {
                    renderData.getHitData().add(new HSIShieldHitData(ship, point, Color.WHITE, radius, t), t);
                }
                if (type == ParamType.PROJ) {
                    createHitRipple(point, ship.getVelocity(), damageTakenBase,
                            damage.getType(),
                            VectorUtils.getFacing(VectorUtils.getDirectionalVector(ship.getLocation(),
                                    point)),
                            ship.getCollisionRadius());
                }
            }
            boolean isHitExtra = shield.getExtra() >= damageTaken;
            float damageLeft = shield.takeDamage(damageTaken,isSoft||isHitExtra);
            if (damageTaken - damageLeft >= 0.01f) {
                Global.getCombatEngine().addFloatingDamageText(point, damageTaken - damageLeft, DMG_TEXT, ship, target);
                ship.getFluxTracker().increaseFlux((damageTaken-damageLeft)*0.5f,!((isSoft||isHitExtra)&&(ship.getHardFluxLevel()>=0.5f)));
            }
            if (!isHitExtra&&!isSoft) {
                shield.setShieldRegenBlocked(true);
            }
            float computed = damageLeft/damage.getDamage();
            if(shield.getExtra()+shield.getCurrent()<=shield.getShieldCap()*0.05f){
                computed = (damage.getDamage()-(damageTaken-damageLeft))/damage.getDamage();
            }
            damage.getModifier().modifyMult(KEY, Math.max(computed,0.0001f));
            if(type == ParamType.BEAM){
                if(effected.contains((BeamAPI) param)){
                    effected.set((BeamAPI)param,1.1f);
                }else{
                    effected.add((BeamAPI)param,1.1f);
                }
            }
            log("Damage record end.");
            log("-------------------------------------------");
            return KEY;
        }
        log("Damage record end.");
        log("-------------------------------------------");
        return null;
    }


    @Override
    public void advance(float amount) {
        if(!effected.getItems().isEmpty()){
            for(BeamAPI b:effected.getItems()){
                if(effected.getRemaining(b)<1f){
                    b.getDamage().getModifier().unmodify(KEY);
                }
            }
        }
        effected.advance(1);
        beamController.advance(amount);
        if (ship.getFluxTracker().isOverloadedOrVenting()) {
            stats.getShieldRecoveryRate().modifyMult("HSIOverload", (1f - HSIHaloV2.VENTING_REG_LOSS));
        } else {
            stats.getShieldRecoveryRate().unmodify("HSIOverload");
        }
        if(SHIELD_CONTROL) {
            SHIELD_CONTROL = ship.getVariant().hasHullMod("HSI_EliteForge") && ship.getShield() != null;
        }
        if(ship.getCurrentCR()<=0.0001f){
            shield.setExtra(0);
            shield.setCurrent(0);
            stats.getShieldRegen().modifyMult("NO_CR",0f);
        }

        if (Global.getCombatEngine().isPaused())
            return;
        if (ship.getTravelDrive() != null && ship.getTravelDrive().isActive()) {

        } else {
            renderData.advance(amount);
        }
        renderData.setBlockRender(SHIELD_CONTROL && ship.getShield() != null && !ship.getShield().isOn());

        if (checkSurvival())
            return;
        if (shield.checkRegen(amount)) {
            shield.setShieldRegenBlocked(false);
            regen(amount);
        }
        regen(amount * shield.getShipStatsShieldRegenSync());
        for (HSIShieldModEffect effect : shieldEffects) {
            effect.processEveryFrameShieldEffects(ship, amount);
        }
        if (shield.getShieldLevel() >= 0.5) {
            if(ship.getFluxTracker().isOverloadedOrVenting()) {
                if(!isShieldBlockWhileVenting()){
                    immuneOverload();
                }
            }
        }
        boolean shouldRetain = shield.getShieldLevel() >= 0.05f && (!SHIELD_CONTROL || (ship.getShield() != null && (ship.getFluxTracker().isOverloadedOrVenting() || ship.getShield().isOn())));
        if(shouldRetain) {
            if (ship.getFluxTracker().isOverloadedOrVenting()) {
                if (!isShieldBlockWhileVenting()) {
                    retainArmor();
                    if (ship.getHitpoints() < lastFrameHitpoint) {
                        ship.setHitpoints(lastFrameHitpoint);
                    }
                    lastFrameHitpoint = ship.getHitpoints();
                }
            }else{
                retainArmor();
                if (ship.getHitpoints() < lastFrameHitpoint) {
                    ship.setHitpoints(lastFrameHitpoint);
                }
                lastFrameHitpoint = ship.getHitpoints();
            }
        }
        saveArmor();
        lastFrameHitpoint = ship.getHitpoints();

        lastFrameSystemActive = ship.getSystem()!=null&&ship.getSystem().isOn();
        lastFramePhaseCloackActive = ship.getPhaseCloak()!=null&&ship.getPhaseCloak().isOn();

        immuneEMPEffects(shield.getShieldLevel());

        if(shield.getCurrent()+shield.getExtra()>1000f+ship.getHullSize().ordinal()*1000f){
            if(ship.getShipAI()!=null){
                ship.getShipAI().getConfig().alwaysStrafeOffensively = true;
                ShipwideAIFlags flags = ship.getAIFlags();
                if (flags == null) return;
                if(ship.getVariant().hasHullMod(HullMods.SAFETYOVERRIDES)||ship.getVariant().hasHullMod("HSI_Stalker")) {
                    flags.setFlag(ShipwideAIFlags.AIFlags.DO_NOT_BACK_OFF, 0.5f);
                    flags.setFlag(ShipwideAIFlags.AIFlags.DO_NOT_AVOID_BORDER,1f);
                }
            }
        }else{
            if(ship.getShipAI()!=null){
                ship.getShipAI().getConfig().alwaysStrafeOffensively = false;
            }
        }
        if(SHIELD_CONTROL&&ship.getShield()!=null){
            if(shield.getShieldLevel()<=0){
                if(ship.getShield()!=null){
                    ship.getShield().toggleOff();
                }
            }
            if(shield.getShieldLevel()<=0.25f){
                stats.getShieldRecoveryRate().modifyMult("HSI_HF_BUFF",2f);
            }else if(shield.getShieldLevel()<=0.5f){
                stats.getShieldRecoveryRate().modifyMult("HSI_HF_BUFF",1.33f);
            }else{
                stats.getShieldRecoveryRate().unmodify("HSI_HF_BUFF");
            }
            if(ship.getShipAI()!=null){
                if(ship.getHullLevel()>0.5f){
                    if(shield.getShieldLevel()<=0.2f){
                        ship.getShield().toggleOff();
                    }
                }
            }
            getStats().getShieldEffciency().applyMods(ship.getMutableStats().getShieldAbsorptionMult());
            if(ship.getShield().isOn()){
                getRenderData().setBlockRender(false);
                ship.getShield().forceFacing(Misc.normalizeAngle(ship.getFacing()+180f));
                if(ship.equals(Global.getCombatEngine().getPlayerShip())){
                    Global.getCombatEngine().maintainStatusForPlayerShip("HSIShieldControl","graphics/icons/hullsys/fortress_shield.png", HSII18nUtil.getHullModString("HSIShieldControl"),
                            HSII18nUtil.getHullModString("HSIShieldControlOn"),false);
                }
            }else{
                getRenderData().setBlockRender(true);
            }
        }

        if(!(ship.getSystem()!=null&&ship.getSystem().isActive())&&ship.getAI()!=null) {
            if (ship.getFluxTracker().getFluxLevel() > 0.8f && ship.getHullLevel() > 0.8f && isShieldBlockWhileVenting() && shield.getCurrent() + shield.getExtra() > 4000f) {
                boolean blockVent = false;
                for(WeaponAPI weapon:ship.getAllWeapons()){
                    if(weapon.getSize().compareTo(WeaponAPI.WeaponSize.MEDIUM)>=0){
                        if(weapon.isFiring()&&weapon.getSpec().isInterruptibleBurst()){
                            blockVent = true;
                            break;
                        }
                    }
                }
                if(!blockVent) ship.giveCommand(ShipCommand.VENT_FLUX, null, 0);
            }
        }
    }

}
