package org.ajimu.HaloDynamics.shipsystems.scripts;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.impl.combat.BaseShipSystemScript;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.VectorUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;
import java.util.EnumSet;

public class HSISoulCatcher extends BaseShipSystemScript {
    private static final float RANGE = 2500f;
    private static final float LOCK_LIM = 300f;
    private static final float DUR = 5f;
    private static final float PUNISHMENT_OL_DUR = 7f;
    private static final float OL_DUR = 0.5f;
    private boolean once = false;

    public static Color JITTER_COLOR = new Color(155,150,255,135);
    public static Color JITTER_UNDER_COLOR = new Color(255,100,100,155);
    public static Color TEXT_COLOR = new Color(255,55,55,255);

    @Override
    public void apply(MutableShipStatsAPI stats, String id, State state, float effectLevel) {
        ShipAPI ship = null;
        if (stats.getEntity() instanceof ShipAPI) {
            ship = (ShipAPI) stats.getEntity();
        } else {
            return;
        }
        if(!once){
            ShipAPI target = findTarget(ship);
            if(target == null) return;
            Global.getCombatEngine().addLayeredRenderingPlugin(new HSISoulCaterScript(target,target.getLocation(),LOCK_LIM,DUR,OL_DUR,PUNISHMENT_OL_DUR));
            if (target.getFluxTracker().showFloaty() ||
                    ship == Global.getCombatEngine().getPlayerShip() ||
                    target == Global.getCombatEngine().getPlayerShip()) {
                target.getFluxTracker().showOverloadFloatyIfNeeded(HSII18nUtil.getShipSystemString("HSISoulCatcherFloaty"), TEXT_COLOR, 4f, true);
            }
            once = true;
        }

        if (effectLevel > 0) {
            float shipJitterLevel = effectLevel;
            float maxRangeBonus = 50f;
            float jitterRangeBonus = shipJitterLevel * maxRangeBonus;

            Color color = JITTER_COLOR;
            ship.setJitter(this, color, shipJitterLevel, 4, 0f, 0 + jitterRangeBonus);
        }
    }

    @Override
    public void unapply(MutableShipStatsAPI stats, String id) {
        once = false;
    }

    protected ShipAPI findTarget(ShipAPI ship) {
        float range = getMaxRange(ship);
        boolean player = ship == Global.getCombatEngine().getPlayerShip();
        ShipAPI target = ship.getShipTarget();

        if (ship.getShipAI() != null && ship.getAIFlags().hasFlag(ShipwideAIFlags.AIFlags.TARGET_FOR_SHIP_SYSTEM)){
            target = (ShipAPI) ship.getAIFlags().getCustom(ShipwideAIFlags.AIFlags.TARGET_FOR_SHIP_SYSTEM);
            if (target != null && target.getOriginalOwner() == ship.getOriginalOwner()) target = null;
        }

        if (target != null) {
            float dist = Misc.getDistance(ship.getLocation(), target.getLocation());
            float radSum = ship.getCollisionRadius() + target.getCollisionRadius();
            if (dist > range + radSum) target = null;
        } else {
            if (target == null || target.getOwner() == ship.getOwner()) {
                if (player) {
                    target = Misc.findClosestShipEnemyOf(ship, ship.getMouseTarget(), ShipAPI.HullSize.FRIGATE, range, true);
                } else {
                    Object test = ship.getAIFlags().getCustom(ShipwideAIFlags.AIFlags.MANEUVER_TARGET);
                    if (test instanceof ShipAPI) {
                        target = (ShipAPI) test;
                        float dist = Misc.getDistance(ship.getLocation(), target.getLocation());
                        float radSum = ship.getCollisionRadius() + target.getCollisionRadius();
                        if (dist > range + radSum || target.isFighter()) target = null;
                        if (target != null && target.getOriginalOwner() == ship.getOriginalOwner()) target = null;
                    }
                }
            }
        }

        if (target != null && target.isFighter()) target = null;
        if (target == null) {
            target = Misc.findClosestShipEnemyOf(ship, ship.getLocation(), ShipAPI.HullSize.FRIGATE, range, true);
        }

        return target;
    }


    public static float getMaxRange(ShipAPI ship) {
        return ship.getMutableStats().getSystemRangeBonus().computeEffective(RANGE);
    }


    @Override
    public String getInfoText(ShipSystemAPI system, ShipAPI ship) {
        if (system.isOutOfAmmo()) return null;
        if (system.getState() != ShipSystemAPI.SystemState.IDLE) return null;

        ShipAPI target = findTarget(ship);
        if (target != null && target != ship) {
            return HSII18nUtil.getShipSystemString("HSIUsable");
        }
        if ((target == null) && ship.getShipTarget() != null) {
            return HSII18nUtil.getShipSystemString("HSIOutOfRange");
        }
        return HSII18nUtil.getShipSystemString("HSINoTarget");
    }


    @Override
    public boolean isUsable(ShipSystemAPI system, ShipAPI ship) {
        //if (true) return true;
        ShipAPI target = findTarget(ship);
        return target != null && target != ship;
    }

    public static class HSISoulCaterScript extends BaseCombatLayeredRenderingPlugin {
        private ShipAPI ship;
        private Vector2f location,lastFrameLocation;
        private float maxRange,dur,elapsed,overloadDur,punishmentOverloadDur;
        private boolean expired = false;
        private final SpriteAPI Lock = Global.getSettings().getSprite("graphics/hud/holo_target.png");
        public static Color LINK = new Color(155,155,255,255);

        public HSISoulCaterScript(ShipAPI ship, Vector2f location,float maxRange,float dur,float overloadDur,float punishmentOverloadDur){
            this.ship = ship;
            this.location = new Vector2f(location);
            this.maxRange = maxRange;
            this.dur = dur;
            this.overloadDur = overloadDur;
            this.punishmentOverloadDur = punishmentOverloadDur;
            this.elapsed = 0;

        }

        @Override
        public void advance(float amount) {
            elapsed+=amount;
            if(elapsed>=dur){
                end();
            }
            Vector2f currLocation = ship.getLocation();
            float dist = Misc.getDistance(currLocation,location);
            if(dist>4*maxRange){
                ship.getFluxTracker().beginOverloadWithTotalBaseDuration(punishmentOverloadDur);
                end();
            }else if(dist>maxRange){
                ship.getVelocity().set((Vector2f)Misc.getUnitVector(ship.getLocation(),location).scale(100f));
                ship.getFluxTracker().beginOverloadWithTotalBaseDuration(0.25f);
            }

            if(ship.isPhased()){
                ship.getFluxTracker().beginOverloadWithTotalBaseDuration(0.1f);
            }

            if(ship.getFluxTracker().isOverloaded()){
                if(ship.getSystem()!=null) ship.getSystem().setCooldownRemaining(4f);
                if(ship.getPhaseCloak()!=null) ship.getSystem().setCooldownRemaining(4f);
            }
        }

        @Override
        public void render(CombatEngineLayers layer, ViewportAPI viewport) {
            if (layer == this.layer) {
                SpriteAPI sprite = Global.getSettings().getSprite("graphics/fx/HSI_ContrailParticle.png");
                {
                    ShipAPI s = ship;
                    float alpha = 1f;
                    Vector2f from = location;
                    Vector2f to = ship.getLocation();
                    GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
                    GL11.glPushMatrix();
                    GL11.glEnable(GL11.GL_TEXTURE_2D);
                    sprite.bindTexture();
                    GL11.glEnable(GL11.GL_BLEND);
                    GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                    GL11.glBegin(GL11.GL_QUAD_STRIP);
                    float textLength = sprite.getWidth();
                    float textProgress = elapsed * 1.5f;
                    float linkAngle = VectorUtils.getAngle(from, to);
                        // float width = WIDTH*midpoints.get(i).getOpacity()*0.5f;
                    float width = 24f;
                    float length = MathUtils.getDistance(from, to) / 10f;
                    for (int i = 0; i < 11; i++) {
                        Vector2f center = new Vector2f(0.1f * i * from.x + 0.1f * (10 - i) * to.x,
                                    0.1f * i * from.y + 0.1f * (10 - i) * to.y);
                        Vector2f v0 = MathUtils.getPointOnCircumference(center, width, linkAngle + 90f);
                        Vector2f v1 = MathUtils.getPointOnCircumference(center, width, linkAngle - 90f);
                        GL11.glColor4ub((byte) LINK.getRed(), (byte) LINK.getGreen(),
                                    (byte) LINK.getBlue(),
                                    (byte) (LINK.getAlpha()
                                            * alpha * Math.sin(0.314f * i)));
                        GL11.glTexCoord2f(textProgress, 0f);
                        GL11.glVertex2f(v0.x, v0.y);
                        GL11.glTexCoord2f(textProgress, 1f);
                        GL11.glVertex2f(v1.x, v1.y);
                        textProgress += (length / (10f * textLength));
                    }
                    GL11.glEnd();
                    GL11.glPopMatrix();
                    GL11.glPopAttrib();
                    Lock.setSize(s.getHullSize().ordinal() * 16f, s.getHullSize().ordinal() * 16f);
                    Lock.setAngle(s.getFacing() + elapsed * 0.5f);
                    Lock.setAlphaMult(alpha);
                    Lock.renderAtCenter(s.getLocation().x, s.getLocation().y);
                }
            }
        }

        @Override
        public EnumSet<CombatEngineLayers> getActiveLayers() {
            return EnumSet.of(layer);
        }

        @Override
        public float getRenderRadius() {
            return 100000f;
        }

        protected void end(){
            expired = true;
        }

        @Override
        public boolean isExpired() {
            return expired;
        }
    }
}
