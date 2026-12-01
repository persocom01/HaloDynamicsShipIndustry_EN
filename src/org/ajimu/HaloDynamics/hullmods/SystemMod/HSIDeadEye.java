package org.ajimu.HaloDynamics.hullmods.SystemMod;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import com.fs.starfarer.api.combat.listeners.DamageListener;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.api.util.TimeoutTracker;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;
import org.ajimu.HaloDynamics.shipsystems.activators.HSIDeadEyeActivator;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.subsystems.MagicSubsystemsManager;

import java.awt.*;

public class HSIDeadEye extends HSIBaseSystemMod {
    public static final String KEY = "HSIDeadEyeActive";
    protected static final float PIERCE_BASE = 15f;
    protected static final float PIERCE_EXTRA = 45f;
    protected static final float DAMAGE_BASE = 3f;
    public static final float DAMAGE_EXTRA = 3f;

    protected static final String _DAMAGE = "HSIDeadEyeDamage";
    protected static final String _POINT = "HSIDeadEyePoint";
    protected static final String _PARAM = "HSIDeadEyeParam";
    protected static final String _SHIELDHIT = "HSIDeadEyeShieldHit";

    @Override
    public void applyEffectsAfterShipCreation(ShipAPI ship, String id) {
        super.applyEffectsAfterShipCreation(ship, id);
        if (Global.getCombatEngine() != null) {
            if (!Global.getCombatEngine().getListenerManager().hasListenerOfClass(HSIDeadEyeEndDamageGetter.class)) {
                Global.getCombatEngine().getListenerManager().addListener(new HSIDeadEyeEndDamageGetter());
            }
        }
        ship.addListener(new HSIDeadEyeDamageSave(ship));
        MagicSubsystemsManager.addSubsystemToShip(ship, new HSIDeadEyeActivator(ship, id));
        ship.getMutableStats().getEnergyWeaponDamageMult().modifyMult(id + "_1", 1 + (DAMAGE_BASE / 100f));
        ship.getMutableStats().getBallisticWeaponDamageMult().modifyMult(id + "_1", 1 + (DAMAGE_BASE / 100f));
        ship.getMutableStats().getMissileWeaponDamageMult().modifyMult(id + "_1", 1 + (DAMAGE_BASE / 100f));
    }

    @Override
    public String getDescriptionParam(int index, ShipAPI.HullSize hullSize) {
        if (index == 0) {
            return (int) PIERCE_BASE + "%";
        }
        if (index == 1) {
            return (int) DAMAGE_BASE + "%";
        }
        return super.getDescriptionParam(index, hullSize);
    }


    @Override
    public void addPostDescriptionSection(TooltipMakerAPI tooltip, ShipAPI.HullSize hullSize, ShipAPI ship, float width, boolean isForModSpec) {
        super.addPostDescriptionSection(tooltip, hullSize, ship, width, isForModSpec);
        float pad = 3f;
        float opad = 10f;
        Color h = Misc.getHighlightColor();
        Color bad = Misc.getNegativeHighlightColor();
        TooltipMakerAPI text;

        tooltip.addSectionHeading(HSII18nUtil.getHullModString("HSIDeadEyeSystemName"),
                Alignment.TMID, 4f);
        tooltip.addPara(HSII18nUtil.getHullModString("HSIDeadEyeSystemDesc"), 10f, Misc.getHighlightColor(), (int) (PIERCE_BASE + PIERCE_EXTRA) + "%", (int) (DAMAGE_EXTRA) + "%");
    }

    public static class HSIDeadEyeDamageSave implements DamageDealtModifier {

        private ShipAPI ship;

        public HSIDeadEyeDamageSave(ShipAPI ship) {
            this.ship = ship;
        }

        @Override
        public String modifyDamageDealt(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
            //Global.getLogger(this.getClass()).info("Start save data --");
            ship.getCustomData().put(_DAMAGE, damage);
            ship.getCustomData().put(_POINT, point);
            ship.getCustomData().put(_PARAM, param);
            ship.getCustomData().put(_SHIELDHIT, shieldHit);
            //Global.getLogger(this.getClass()).info("End save data --");
            return "";
        }
    }

    public static class HSIDeadEyeEndDamageGetter implements DamageListener {
        private TimeoutTracker<CombatEntityAPI> stackProtection = new TimeoutTracker<>();

        @Override
        public void reportDamageApplied(Object source, CombatEntityAPI target, ApplyDamageResultAPI result) {
            //Global.getLogger(this.getClass()).info("Start--");

            ShipAPI t = null, from = null;
            BeamAPI b = null;
            DamagingProjectileAPI p = null;
            if (target instanceof ShipAPI) {
                t = (ShipAPI) target;
            }
            if (source instanceof ShipAPI) {
                from = (ShipAPI) source;
            }
            if (from == null || t == null) return;
            if(stackProtection.contains(t)){
                stackProtection.remove(t);
                return;
            }
            if (from.getVariant() != null && from.getVariant().hasHullMod("HSI_DeadEyeMod")) {
                String id = from.getId() + "_HSI_DeadEye";
                boolean isSystemActive = false;
                DamageAPI damage = null;
                Vector2f point = t.getLocation();
                boolean shieldHit = result.getDamageToShields() > 0;
                Object param = null;
                if (from.getCustomData() != null) {
                    if (from.getCustomData().containsKey(KEY)) isSystemActive = (boolean) from.getCustomData().get(KEY);
                    if (from.getCustomData().containsKey(_DAMAGE))
                        damage = (DamageAPI) from.getCustomData().get(_DAMAGE);
                    if (from.getCustomData().containsKey(_PARAM)) param = from.getCustomData().get(_PARAM);
                    if (from.getCustomData().containsKey(_SHIELDHIT))
                        shieldHit = (boolean) from.getCustomData().get(_SHIELDHIT);
                    if (from.getCustomData().containsKey(_POINT)) point = (Vector2f) from.getCustomData().get(_POINT);
                }
                float pierce = (isSystemActive) ? (PIERCE_BASE + PIERCE_EXTRA) : PIERCE_BASE;
                pierce *= 0.01f;
                Global.getLogger(this.getClass()).info(source);
                if (damage == null) return;
                DamageType type = damage.getType();
                float damageFactor = 1f;
                if (param instanceof BeamAPI) {
                    damageFactor = damage.getDpsDuration();
                }
                if (damage.getDamage() <= 0.001f) return;
                if (shieldHit) {
                    float damageToApply = (damage.getDamage() * damageFactor * damage.getType().getShieldMult() - result.getDamageToShields()) * pierce;
                    t.getFluxTracker().increaseFlux(damageToApply, damage.isSoftFlux());

                    //Global.getLogger(this.getClass()).info("DamageToShield:Extra damage = "+damageToApply);
                } else {
                    float damageToArmor = result.getTotalDamageToArmor();
                    float damageToHull = result.getDamageToHull();
                    float damageReduction = damage.getDamage() * damageFactor - damageToArmor / damage.getType().getArmorMult() - damageToHull;
                    float damageToApply = damageReduction * pierce;
                    if (damageToApply <= 0.001f) return;
                    CombatEngineAPI engine = Global.getCombatEngine();
                    float damageDealt = 0;
                    ArmorGridAPI grid = t.getArmorGrid();
                    if (grid != null) {
                        int[] cell = grid.getCellAtLocation(point);
                        if (cell != null) {
                            int gridWidth = grid.getGrid().length;
                            int gridHeight = grid.getGrid()[0].length;


                            damageToApply *= type.getArmorMult();
                            for (int i = -2; i <= 2; i++) {
                                for (int j = -2; j <= 2; j++) {
                                    if ((i == 2 || i == -2) && (j == 2 || j == -2)) continue; // skip corners

                                    int cx = cell[0] + i;
                                    int cy = cell[1] + j;

                                    if (cx < 0 || cx >= gridWidth || cy < 0 || cy >= gridHeight) continue;

                                    float damMult = 1 / 30f;
                                    if (i == 0 && j == 0) {
                                        damMult = 1 / 15f;
                                    } else if (i <= 1 && i >= -1 && j <= 1 && j >= -1) { // S hits
                                        damMult = 1 / 15f;
                                    } else { // T hits
                                        damMult = 1 / 30f;
                                    }

                                    float armorInCell = grid.getArmorValue(cx, cy);
                                    float damageInCell = damageToApply * damMult;
                                    damageInCell = Math.min(damageInCell, armorInCell);
                                    if (damageInCell <= 0) continue;

                                    t.getArmorGrid().setArmorValue(cx, cy, Math.max(0, armorInCell - damageInCell));
                                    damageDealt += damageInCell;
                                }
                            }
                        }
                    }
                    //Global.getLogger(this.getClass()).info("DamageToArmor:Extra damage = "+damageDealt);
                    if (damageDealt > 0) {
                        if (Misc.shouldShowDamageFloaty(from, t)) {
                            engine.addFloatingDamageText(point, damageDealt, Misc.FLOATY_ARMOR_DAMAGE_COLOR, t, from);
                        }

                        t.syncWithArmorGridState();
                    }
                    if (damageToApply - damageDealt > 0) {
                        float leftDamage = damageToApply - damageDealt;
                        leftDamage /= type.getArmorMult();
                        leftDamage *= type.getHullMult();
                        float reduction = getDamageReduction(type, t);
                        float totalReduction = t.getMutableStats().getHullDamageTakenMult().getModifiedValue() * reduction;
                        if (totalReduction <= 0 && !t.isStation() && t.getHitpoints() > 100f && !t.isPhased() && !t.getCollisionClass().equals(CollisionClass.NONE)) {
                            if (leftDamage >= t.getHitpoints()) {
                                //shouldKill
                                t.getMutableStats().getHullDamageTakenMult().unmodify();
                                engine.applyDamage(t, point, leftDamage, damage.getType(), damage.getFluxComponent(), false, damage.isSoftFlux(), from, false);
                            } else {
                                t.setHitpoints(t.getHitpoints() - leftDamage);
                            }
                        } else {
                            stackProtection.add(t,1);
                            engine.applyDamage(t, point, leftDamage / totalReduction, damage.getType(), damage.getFluxComponent(), false, damage.isSoftFlux(), from, false);

                        }
                        //Global.getLogger(this.getClass()).info("DamageToHull:Extra damage = "+leftDamage);
                    }
                }
            }
        }
    }

    public static float getDamageReduction(DamageType type, ShipAPI ship) {
        float reduction = 1f;
        switch (type) {
            case ENERGY -> {
                reduction = ship.getMutableStats().getEnergyDamageTakenMult().getModifiedValue();
            }
            case FRAGMENTATION -> {
                reduction = ship.getMutableStats().getFragmentationDamageTakenMult().getModifiedValue();
            }
            case HIGH_EXPLOSIVE -> {
                reduction = ship.getMutableStats().getHighExplosiveDamageTakenMult().getModifiedValue();
            }
            case KINETIC -> {
                reduction = ship.getMutableStats().getKineticDamageTakenMult().getModifiedValue();
            }
        }
        return reduction;
    }
}
