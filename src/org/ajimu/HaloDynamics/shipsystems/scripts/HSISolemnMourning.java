package org.ajimu.HaloDynamics.shipsystems.scripts;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.impl.combat.BaseShipSystemScript;
import com.fs.starfarer.api.util.IntervalUtil;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.hullmods.HSIEGO;
import org.ajimu.HaloDynamics.scripts.HSIRenderer.HSIButterflyRenderObject;
import org.ajimu.HaloDynamics.scripts.HSIRenderer.HSICombatRendererV2;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.util.MagicRender;

import java.awt.*;
import java.util.Random;

public class HSISolemnMourning extends BaseShipSystemScript {

    private int count = 0;

    protected IntervalUtil butterflyTimer = new IntervalUtil(0.08f, 0.12f);
    protected ShipAPI ship = null;

    @Override
    public void apply(MutableShipStatsAPI stats, String id, State state, float effectLevel) {
        int level = 0;
        if (ship == null && stats.getEntity() instanceof ShipAPI) {
            ship = (ShipAPI) stats.getEntity();
        }
        if(ship==null) return;
        if (Global.getCurrentState() != GameState.COMBAT)
            return;
        if (Global.getCombatEngine().isPaused()) {
            return;
        }
        if (ship.hasListenerOfClass(HSIEGO.HSIEGOStats.class)) {
            level = ship.getListeners(HSIEGO.HSIEGOStats.class).get(0).getLevel();
        }
        float factor = 1;
        if (level >= 6) {
            factor *= 1.66f;
        } else if (level >= 2) {
            factor *= 1.33f;
        }
        butterflyTimer.advance(Global.getCombatEngine().getElapsedInLastFrame() * factor);
        float seed = (float) Math.random();
        if (butterflyTimer.intervalElapsed()) {
            MissileAPI proj = (MissileAPI)Global.getCombatEngine().spawnProjectile(ship, null, "HSI_ButterFly",
                    Misc.getPointAtRadius(ship.getLocation(),
                            effectLevel * ship.getCollisionRadius() * 0.8f),
                    seed * 360f,
                    null);
            if (level >= 4) {
                proj.getDamage().getModifier().modifyMult("HSIEGOButterFly", 1.5f);
            }
            HSICombatRendererV2.getInstance().addFxObject(new HSIButterflyRenderObject(proj,7,15));
            proj.setSpriteAlphaOverride(0f);
        }
        ship.setAlphaMult(1f-0.5f*effectLevel);
        MagicRender.singleframe(Global.getSettings().getSprite("HSI_Decoration","ButterFlyGlow1"),ship.getLocation(),
                new Vector2f(284,254),ship.getFacing()-90F,new Color(255,255,255,(int)(255*(0.3f+0.3f*effectLevel))),true);
        MagicRender.singleframe(Global.getSettings().getSprite("HSI_Decoration","ButterFlyGlow2"),ship.getLocation(),
                new Vector2f(284,254),ship.getFacing()-90F,new Color(255,255,255,(int)(255*(0.2f+0.2f*effectLevel))),true);
    }

    @Override
    public void unapply(MutableShipStatsAPI stats, String id) {
        if (ship == null && stats.getEntity() instanceof ShipAPI) {
            ship = (ShipAPI) stats.getEntity();
        }
        if(ship == null) return;
        if(draw()){
            ship.getPhaseCloak().setAmmo(ship.getPhaseCloak().getAmmo()+1);
        }
        ship.setAlphaMult(1f);
    }

    private final Random random = new Random();

    private final int[] STREAK_WEIGHTS = {0, 0, 0, 40, 25, 15, 10, 7, 3};

    public boolean draw() {
        if (count >= 8) {
            count = 0;
            return false;
        }

        if (count < 3) {
            count++;
            return true;
        }

        int totalWeightFromCurrent = 0;
        int weightForContinuing = 0;

        for (int i = count; i <= 8; i++) {
            totalWeightFromCurrent += STREAK_WEIGHTS[i];
        }

        for (int i = count + 1; i <= 8; i++) {
            weightForContinuing += STREAK_WEIGHTS[i];
        }

        double continueChance = (double) weightForContinuing / totalWeightFromCurrent;

        if (random.nextDouble() < continueChance) {
            count++;
            return true;
        } else {
            count = 0;
            return false;
        }
    }
}
