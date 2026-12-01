package org.ajimu.HaloDynamics.hullmods;

import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;

public class HSILightTurret extends BaseHullMod{
    public void applyEffectsBeforeShipCreation(HullSize hullSize,
											   MutableShipStatsAPI stats, String id) {
        stats.getArmorBonus().modifyFlat(id, -100f);
        stats.getHullBonus().modifyFlat(id, -300f);
	}
}
