package org.ajimu.HaloDynamics.hullmods.SystemMod;

import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.hullmods.HSITurbulanceShieldListenerV2;
import org.ajimu.HaloDynamics.hullmods.ShieldMod.HSIShieldModEffect;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;
import org.ajimu.HaloDynamics.shipsystems.activators.HSIEchoActivator;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.subsystems.MagicSubsystemsManager;

import java.awt.*;

public class HSIEcho extends HSIBaseSystemMod implements HSIShieldModEffect {
    protected static final float SHIELD_CAP_REDUCTION = 0.08f;
    protected static final float SHIELD_EFFICIENCY = 0.1f;


    public float getApplicationOrder() {
        return 1;
    }

    @Override
    public float processShieldEffectBeforeShieldProcess(float baseDamage, HSITurbulanceShieldListenerV2.ParamType type, DamageAPI damage, Vector2f point, ShipAPI ship) {
        return baseDamage;
    }

    public float processShieldEffect(float processedDamage, HSITurbulanceShieldListenerV2.ParamType type, DamageAPI damage, Vector2f point, ShipAPI ship) {
        return processedDamage;
    }

    public void applyShieldModificationsAfterShipCreation(HSITurbulanceShieldListenerV2 shield) {
        shield.getStats().getShieldEffciency().modifyMult(getStandardId(shield),(1f-SHIELD_EFFICIENCY));
        shield.getStats().getShieldCap().modifyMult(getStandardId(shield),(1f-SHIELD_CAP_REDUCTION));
        MagicSubsystemsManager.addSubsystemToShip(shield.getShip(),new HSIEchoActivator(shield.getShip(),shield));
    }

    public void processEveryFrameShieldEffects(ShipAPI ship, float amount) {

    }

    @Override
    public HullModSpecAPI getSpec() {
        return spec;
    }

    public boolean showInRefitScreenModPickerFor(ShipAPI ship) {
        return ship.getVariant().hasHullMod("HSI_Halo")&&super.showInRefitScreenModPickerFor(ship);
    }

    @Override
    public boolean isApplicableToShip(ShipAPI ship) {
        return ship.getVariant().hasHullMod("HSI_Halo")&&super.isApplicableToShip(ship);
    }

    @Override
    public String getUnapplicableReason(ShipAPI ship) {
        if(!ship.getVariant().hasHullMod("HSI_Halo")) {
            return HSII18nUtil.getHullModString("HSINoTurbulanceWarning");
        }else{
            return super.getUnapplicableReason(ship);
        }
    }

    protected String getStandardId(HSITurbulanceShieldListenerV2 shield){
        return  shield.getShip().getId() + spec.getId();
    }

    @Override
    public boolean shouldShowInMainHullmod() {
        return false;
    }

    @Override
    public void notifyWhenTakeDamage(HSITurbulanceShieldListenerV2.ParamType type, DamageAPI damage, Vector2f point, ShipAPI ship) {

    }

    public String getDescriptionParam(int index, ShipAPI.HullSize hullSize, ShipAPI ship) {
        if(index==0) return (int)(SHIELD_CAP_REDUCTION*100f)+"%";
        if(index == 1) return (int)(SHIELD_EFFICIENCY*100f)+"%";
        return null;
    }

    @Override
    public void addPostDescriptionSection(TooltipMakerAPI tooltip, ShipAPI.HullSize hullSize, ShipAPI ship, float width,
                                          boolean isForModSpec) {
        float pad = 3f;
        float opad = 10f;
        Color h = Misc.getHighlightColor();
        Color bad = Misc.getNegativeHighlightColor();
        TooltipMakerAPI text;

        tooltip.addSectionHeading(HSII18nUtil.getShipSystemString("HSIEchoTitle"),
                Alignment.TMID, 4f);
        tooltip.addPara(HSII18nUtil.getShipSystemString("HSIEchoContent0"), 10f, Misc.getHighlightColor(),""+(int)HSIEchoActivator.RANGE,""+(int)(HSIEchoActivator.RATIO*100f)+"%");
    }
}
