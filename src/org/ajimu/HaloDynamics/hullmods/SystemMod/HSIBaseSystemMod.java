package org.ajimu.HaloDynamics.hullmods.SystemMod;

import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.ShipAPI;
import org.ajimu.HaloDynamics.kit.AjimusUtils;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;

import java.util.ArrayList;
import java.util.List;

public class HSIBaseSystemMod extends BaseHullMod {

    protected static List<String> Incompatible = new ArrayList<>();
    static {
        Incompatible.add("HSI_HarmonyMod");
        Incompatible.add("HSI_TurretDeployMod");
        Incompatible.add("HSI_EchoMod");
        Incompatible.add("HSI_DeadEyeMod");
    }

    public boolean showInRefitScreenModPickerFor(ShipAPI ship) {
        return ship.getHullSpec().getBaseHullId().startsWith("HSI_");
    }

    @Override
    public boolean isApplicableToShip(ShipAPI ship) {
        return super.isApplicableToShip(ship)&&ship.getHullSpec().getBaseHullId().startsWith("HSI_")&&!AjimusUtils.hasIncompatible(Incompatible,spec,ship);
    }

    @Override
    public String getUnapplicableReason(ShipAPI ship) {
        if(!super.isApplicableToShip(ship)) {
            return super.getUnapplicableReason(ship);
        }else{
            return HSII18nUtil.getHullModString("HSISystemModIncompatible");
        }
    }
}
