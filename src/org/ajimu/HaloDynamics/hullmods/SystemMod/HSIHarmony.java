package org.ajimu.HaloDynamics.hullmods.SystemMod;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;
import org.ajimu.HaloDynamics.shipsystems.activators.HSIHarmonyFocusActivator;
import org.magiclib.subsystems.MagicSubsystemsManager;

import java.awt.*;

public class HSIHarmony extends HSIBaseSystemMod{

    private static final float FLUX_GEN_REDUCTION = 0.15f;

    @Override
    public void applyEffectsAfterShipCreation(ShipAPI ship, String id) {
        MagicSubsystemsManager.addSubsystemToShip(ship, new HSIHarmonyFocusActivator(ship));
        float Hop = 0;
        float op = 0;
        for(WeaponAPI weapon:ship.getAllWeapons()){
            float wop = weapon.getSpec().getOrdnancePointCost((ship.getCaptain()!=null)?ship.getCaptain().getStats():null,ship.getMutableStats());
            op+=wop;
            if((weapon.getSpec().getWeaponId().startsWith("HSI_")||weapon.getSpec().getWeaponId().startsWith("HWI_"))&&!weapon.getSpec().hasTag("HWI_unknown")){
                if(weapon.isBeam()) Hop+=wop;
            }
        }
        float frac = 0;
        if(op ==0){
            frac = 0;
        }
        else {
            frac = Hop/op;
        }
        ship.getMutableStats().getBeamWeaponFluxCostMult().modifyMult(id,(1f-FLUX_GEN_REDUCTION*frac));
    }

    public String getDescriptionParam(int index, ShipAPI.HullSize hullSize, ShipAPI ship) {
        if(index==0) return (int)(FLUX_GEN_REDUCTION*100f)+"%";
        if(index == 1){
            if(ship==null) return "--";
            float op = 0;
            float Hop = 0;
            for(WeaponAPI weapon:ship.getAllWeapons()){
                float wop = weapon.getSpec().getOrdnancePointCost((ship.getCaptain()!=null)?ship.getCaptain().getStats():null,ship.getMutableStats());
                op+=wop;
                if(weapon.getSpec().getWeaponId().startsWith("HSI_")||weapon.getSpec().getWeaponId().startsWith("HWI_")){
                    if(weapon.isBeam()) Hop+=wop;
                }
            }
            float frac = 0;
            if(op ==0){
                frac = 0;
            }
            else {
                frac = Hop/op;
            }
            return (int)(frac*100)+"%";
        }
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

        tooltip.addSectionHeading(HSII18nUtil.getShipSystemString("HSIHarmonyFocusTitle"),
                Alignment.TMID, 4f);
        tooltip.addPara(HSII18nUtil.getShipSystemString("HSIHarmonyFocusContent1"), 10f, Misc.getHighlightColor());
    }
}
