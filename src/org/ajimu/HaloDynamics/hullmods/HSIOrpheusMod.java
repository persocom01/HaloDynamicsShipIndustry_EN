package org.ajimu.HaloDynamics.hullmods;

import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.ShipAPI;

public class HSIOrpheusMod extends BaseHullMod {
    @Override
    public void applyEffectsAfterShipCreation(ShipAPI ship, String id) {
        ship.getSpriteAPI().setSize(42f,54f);
        //HSIContrailEntityPlugin.getInstance(ship,8f,1);
    }
}
