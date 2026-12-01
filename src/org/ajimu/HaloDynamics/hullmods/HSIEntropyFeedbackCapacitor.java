package org.ajimu.HaloDynamics.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;
import org.ajimu.HaloDynamics.shipsystems.activators.HSIAntiEntropyActivator;
import org.magiclib.subsystems.MagicSubsystemsManager;

import java.awt.*;

public class HSIEntropyFeedbackCapacitor extends BaseHullMod {
    protected static final int FLUX_PER_LEVEL = 1000;

    protected static final float DAMAGE_BUFF = 1f;

    protected static final float ROF_BUFF = 1f;
    protected static final float FLUX_GEN_BUFF = 0.5f;

    protected static final float VENT_REGEN_MULT = 0.35f;

    protected static final float VENT_MULT = 1.5f;

    protected static final float FORCE_DISSIPATION_RATE_PER_LEVEL = 0.005f;
    protected static final float FORCE_DISSIPATION_RETURN_LIMIT = 0.6f;

    public static final float EXTRA_CAP_PER_LEVEL = 200;


    public static class HSIEntropyFeedbackCapacitorListener implements AdvanceableListener {
        private ShipAPI ship;
        private int flux_gen_level = 0;
        private int flux_cost_level = 0;
        private float fluxCost = 0;
        private float lastSoft = 0;
        private float lastHard = 0;


        private float mult = 1f;

        public int MAX_FLUX_STORE = 6;
        public int MAX_FLUX_COST = 19;

        public static final String KEY = "HSI_EntropyFeedbackCapacitor_Script";
        private HSIAntiEntropyActivator subsystem;

        public HSIEntropyFeedbackCapacitorListener(ShipAPI ship){
            this.ship = ship;
            if(ship.getVariant().hasHullMod(HullMods.SAFETYOVERRIDES)){
                MAX_FLUX_STORE = 10;
                MAX_FLUX_COST = 30;
            }
            ship.setCustomData(KEY,this);
        }

        public void setSubsystem(HSIAntiEntropyActivator subsystem){this.subsystem = subsystem;}

        private float LOCK = 0;
        private float lock_dissipation = 0;

        public void advance(float amount){
            if(LOCK>0){
                LOCK -= amount;
                if(LOCK<0) LOCK = 0;
                float toDecrease = Math.min(ship.getCurrFlux(),ship.getMaxFlux()*(flux_gen_level+flux_cost_level)*FORCE_DISSIPATION_RATE_PER_LEVEL*amount);
                ship.getFluxTracker().decreaseFlux(toDecrease);
                lock_dissipation+=toDecrease;
            }else {
                if(lock_dissipation>0){
                    float toIncrease = Math.max(lock_dissipation,ship.getMutableStats().getFluxDissipation().getModifiedValue()*FORCE_DISSIPATION_RETURN_LIMIT*amount);
                    ship.getFluxTracker().increaseFlux(toIncrease,false);
                    lock_dissipation-=toIncrease;
                }
                flux_cost_level = (int) (MAX_FLUX_STORE * mult * (Math.min(1f, ship.getFluxLevel() / 0.6f)));
                float hard = ship.getFluxTracker().getHardFlux();
                float soft = ship.getCurrFlux()-hard;
                float dissipation = ship.getMutableStats().getFluxDissipation().getModifiedValue()*amount;
                if(soft>0&&lastSoft>0){
                    fluxCost+=(Math.min(dissipation,lastSoft));
                }
                if(hard<lastHard){
                    fluxCost+=(lastHard-hard);
                }
                if(fluxCost>=FLUX_PER_LEVEL){
                    flux_gen_level = Math.min(MAX_FLUX_COST,flux_gen_level+1);
                    fluxCost -= FLUX_PER_LEVEL;
                }
                if (ship.getFluxTracker().isOverloadedOrVenting()) {
                            flux_gen_level = 0;
                            float diff = lastHard+lastSoft - ship.getCurrFlux();
                            if (ship.hasListenerOfClass(HSITurbulanceShieldListenerV2.class)) {
                                HSITurbulanceShieldListenerV2 shield = HSITurbulanceShieldListenerV2.getInstance(ship);
                                shield.getShield().regenShield(diff * VENT_REGEN_MULT,false);
                            }
                }
                lastHard = hard;
                lastSoft = soft;
            }
            int total_level = flux_cost_level+flux_gen_level;
            if(ship == Global.getCombatEngine().getPlayerShip()){
                Global.getCombatEngine().maintainStatusForPlayerShip("HSI_EntropyFeedback",
                        "graphics/icons/hullsys/temporal_shell.png",
                        Global.getSettings().getHullModSpec("HSI_EntropyFeedbackSystem").getDisplayName(), HSII18nUtil.getHullModString("HSIEntropyFeedBackBuff")+" : "+total_level, false);
            }
            if(!ship.isAlive()) return;
            ship.getMutableStats().getBallisticRoFMult().modifyMult(KEY,1f+total_level*ROF_BUFF/100f);
            ship.getMutableStats().getEnergyRoFMult().modifyPercent(KEY,1f+total_level*ROF_BUFF/100f);
            ship.getMutableStats().getBallisticWeaponDamageMult().modifyMult(KEY,1f+total_level*ROF_BUFF/100f);
            ship.getMutableStats().getEnergyWeaponDamageMult().modifyMult(KEY,1f+total_level*ROF_BUFF/100f);
            ship.getMutableStats().getBallisticWeaponFluxCostMod().modifyMult(KEY,(100f-total_level*FLUX_GEN_BUFF)/100f);
            ship.getMutableStats().getEnergyWeaponFluxCostMod().modifyMult(KEY,(100f-total_level*FLUX_GEN_BUFF)/100f);

            if(getTotalLevel()>25){
                int exceed = getTotalLevel()-25;
                ship.getMutableStats().getWeaponMalfunctionChance().modifyFlat(KEY, 0.005f * exceed);
                ship.getMutableStats().getEngineMalfunctionChance().modifyFlat(KEY, 0.005f * exceed);
            }else{
                ship.getMutableStats().getWeaponMalfunctionChance().unmodify(KEY);
                ship.getMutableStats().getEngineMalfunctionChance().unmodify(KEY);
            }

            if(subsystem.isOn()){
                subsystem.getBuiltInNormal().setForceNoFireOneFrame(true);
            }else{
                subsystem.getBuiltInSystem().setForceNoFireOneFrame(true);
            }
        }

        public void setLOCK(float LOCK) {
            this.LOCK = LOCK;
        }

        public int getTotalLevel(){
            return flux_gen_level+flux_cost_level;
        }

        public int getMaxLevel(){
            return MAX_FLUX_COST+MAX_FLUX_STORE;
        }

        public float getLock_dissipation() {
            return lock_dissipation;
        }
    }

    @Override
    public void applyEffectsBeforeShipCreation(ShipAPI.HullSize hullSize, MutableShipStatsAPI stats, String id) {
        stats.getVentRateMult().modifyMult(id,VENT_MULT);
        stats.getDynamic().getStat(Stats.CORONA_EFFECT_MULT).modifyMult(id,0f);
    }

    @Override
    public void applyEffectsAfterShipCreation(ShipAPI ship, String id) {
        HSIEntropyFeedbackCapacitorListener listener = new HSIEntropyFeedbackCapacitorListener(ship);
        ship.addListener(listener);
        HSIAntiEntropyActivator subsystem = new HSIAntiEntropyActivator(ship,listener);
        MagicSubsystemsManager.addSubsystemToShip(ship,subsystem);
        listener.setSubsystem(subsystem);
    }

    @Override
    public void advanceInCombat(ShipAPI ship, float amount) {
        if (Global.getCombatEngine().isPaused())
            return;

        MutableStat time = ship.getMutableStats().getTimeMult();
        if (time.getModifiedValue() > time.getBaseValue() && ship.areSignificantEnemiesInRange()) {
            if (ship.getPeakTimeRemaining() > 0) {
                float curr = 0;
                if (ship.getMutableStats().getPeakCRDuration().getFlatBonus(HSITimeAnchor.KEY) != null) {
                    curr = ship.getMutableStats().getPeakCRDuration().getFlatBonus(HSITimeAnchor.KEY).getValue();
                }
                ship.getMutableStats().getPeakCRDuration().modifyFlat(HSITimeAnchor.KEY, curr + (time.getModifiedValue() - time.getBaseValue()) / time.getModifiedValue() * amount);
            } else {
                ship.getMutableStats().getCRLossPerSecondPercent().modifyMult(HSITimeAnchor.KEY, 1f - (time.getModifiedValue() - time.getBaseValue()) / time.getModifiedValue());
            }
        } else {
            ship.getMutableStats().getCRLossPerSecondPercent().unmodify(HSITimeAnchor.KEY);
        }
    }

    @Override
    public void addPostDescriptionSection(TooltipMakerAPI tooltip, ShipAPI.HullSize hullSize, ShipAPI ship, float width,
                                          boolean isForModSpec) {
        // float pad = 3f;
        float opad = 10f;
        Color h = Misc.getHighlightColor();
        // Color bad = Misc.getNegativeHighlightColor();
        Color bg = new Color(75, 75, 175, 200);
        Color b = new Color(225, 225, 255, 225);
        Color c = new Color(175, 175, 225, 225);

        tooltip.addPara(HSII18nUtil.getHullModString("HSIEntropyFeedBackCapacitorIntro0"), opad,c,h,HSII18nUtil.getHullModString("HSIEntropyFeedBackBuff"),"60%","6");
        tooltip.addPara(HSII18nUtil.getHullModString("HSIEntropyFeedBackCapacitorIntro1"), opad,c,h,""+FLUX_PER_LEVEL,HSII18nUtil.getHullModString("HSIEntropyFeedBackBuff"),"19");
        tooltip.addPara(HSII18nUtil.getHullModString("HSIEntropyFeedBackCapacitorIntro2"), opad,c,h);

        tooltip.addPara(HSII18nUtil.getHullModString("HSIEntropyFeedBackBuffIntro"),opad,c,h,HSII18nUtil.getHullModString("HSIEntropyFeedBackBuff"),(int)DAMAGE_BUFF+"%",(int)ROF_BUFF+"%",String.format("%.1f",FLUX_GEN_BUFF)   +"%");

        tooltip.addSectionHeading(HSII18nUtil.getShipSystemString("HSIAntiEntropyName"), Alignment.MID, opad);
        {
            tooltip.addPara(HSII18nUtil.getHullModString("HSIAntiEntropyDesc"), opad,c,h);
        }

        tooltip.addSectionHeading(Global.getSettings().getHullModSpec(HullMods.SAFETYOVERRIDES).getDisplayName(), Alignment.MID, opad);
        {
            tooltip.addPara(HSII18nUtil.getHullModString("HSIEntropyFeedBackCapacitorSOIntro"), opad,c,h,"15");
        }
    }

    @Override
    public boolean shouldAddDescriptionToTooltip(ShipAPI.HullSize hullSize, ShipAPI ship, boolean isForModSpec) {
        return false;
    }
}
