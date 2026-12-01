package org.ajimu.HaloDynamics.shipsystems.scripts;

import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.impl.combat.BaseShipSystemScript;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.scripts.HSIRenderer.HSICombatRendererV2;
import org.ajimu.HaloDynamics.scripts.HSIRenderer.HSIThunderStormObject;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;

public class HSIThunderStorm extends BaseShipSystemScript{
        protected static float RANGE = 800f;
        protected static float AOE_RANGE = 225f;

        public static final float STORM_DUR = 4f;
        public static final float STORM_IN = 0.5f;
        public static final float STORM_OUT = 0.5f;

        public static final float DPS = 250;
        public static final float EDPS = 250;

        public static final Color JITTER_COLOR = new Color(155, 175, 255, 75);
        public static final Color JITTER_UNDER_COLOR = new Color(155, 175, 255, 155);

        public static float getRange(ShipAPI ship) {
            if (ship == null)
                return RANGE;
            return ship.getMutableStats().getSystemRangeBonus().computeEffective(RANGE);
        }

        public static float getAoeRange(ShipAPI ship){
            if (ship == null)
                return AOE_RANGE;
            return ship.getMutableStats().getSystemRangeBonus().computeEffective(AOE_RANGE);
        }


        public void apply(MutableShipStatsAPI stats, String id, State state, float effectLevel) {
            ShipAPI ship = null;
            // boolean player = false;
            if (stats.getEntity() instanceof ShipAPI) {
                ship = (ShipAPI) stats.getEntity();
            } else {
                return;
            }

            float jitterLevel = effectLevel;
            if (state == State.OUT) {
                jitterLevel *= jitterLevel;
            }
            float maxRangeBonus = 25f;
            float jitterRangeBonus = jitterLevel * maxRangeBonus;
            if (state == State.OUT) {
            }

            ship.setJitterUnder(this, JITTER_UNDER_COLOR, jitterLevel, 11, 0f, 3f + jitterRangeBonus);
            ship.setJitter(this, JITTER_COLOR, jitterLevel, 4, 0f, 0 + jitterRangeBonus);

            if (state == State.IN) {
            } else if (effectLevel >= 1) {
                Vector2f target = ship.getMouseTarget();
                if (ship.getShipAI() != null && ship.getAIFlags().hasFlag(ShipwideAIFlags.AIFlags.SYSTEM_TARGET_COORDS)) {
                    target = (Vector2f) ship.getAIFlags().getCustom(ShipwideAIFlags.AIFlags.SYSTEM_TARGET_COORDS);
                }

                if (target != null) {
                    float dist = Misc.getDistance(ship.getLocation(), target);
                    float max = getMaxRange(ship) + ship.getCollisionRadius();
                    if (dist > max) {
                        float dir = Misc.getAngleInDegrees(ship.getLocation(), target);
                        target = Misc.getUnitVectorAtDegreeAngle(dir);
                        target.scale(max);
                        Vector2f.add(target, ship.getLocation(), target);
                    }

                    spawnStorm(ship, target);
                }

            } else if (state == State.OUT) {
            }
        }

        public void unapply(MutableShipStatsAPI stats, String id) {
        }

        public void spawnStorm(ShipAPI source, Vector2f loc) {
            HSICombatRendererV2.getInstance().addFxObject(
                    new HSIThunderStormObject(source, loc, getAoeRange(source), DPS, EDPS, DamageType.ENERGY, STORM_IN,STORM_OUT,STORM_DUR, source.getFacing()));
        }

        protected float getMaxRange(ShipAPI ship) {
            return getRange(ship);
        }

        @Override
        public String getInfoText(ShipSystemAPI system, ShipAPI ship) {
            if (system.isOutOfAmmo())
                return null;
            if (system.getState() != ShipSystemAPI.SystemState.IDLE)
                return null;

            Vector2f target = ship.getMouseTarget();
            if (target != null) {
                float dist = Misc.getDistance(ship.getLocation(), target);
                float max = getMaxRange(ship) + ship.getCollisionRadius();
                if (dist > max) {
                    return "OUT OF RANGE";
                } else {
                    return "READY";
                }
            }
            return null;
        }

        @Override
        public boolean isUsable(ShipSystemAPI system, ShipAPI ship) {
            return ship.getMouseTarget() != null;
        }


}
