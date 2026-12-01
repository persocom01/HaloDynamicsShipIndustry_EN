package org.ajimu.HaloDynamics.hullmods;

import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.CombatEngineLayers;
import com.fs.starfarer.api.combat.ShipAPI;
import org.boxutil.util.RenderingUtil;
import org.lwjgl.util.vector.Vector4f;

import java.awt.*;

public class HSIAlternativeEngine extends BaseHullMod {

    @Override
    public void advanceInCombat(ShipAPI ship, float amount) {
        if(ship.isAlive()||!ship.isHulk()) {
            if (Math.random() < 0.08f * ship.getVelocity().length() / ship.getMaxSpeed()) {
                RenderingUtil.addCombatFlareField(ship.getLocation(), 2, ship.getFacing() + 180f, 30,
                            30.0f, new Vector4f(15, 3, 2, 5), new Color(100, 165, 255, 255), Color.WHITE,
                            0.3f, 0.2f, CombatEngineLayers.ABOVE_PARTICLES);
            }
        }
    }
}
