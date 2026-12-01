package org.ajimu.HaloDynamics.hullmods.SystemMod;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;
import org.ajimu.HaloDynamics.shipsystems.activators.HSITurretDeployActivator;
import org.lwjgl.input.Keyboard;
import org.magiclib.subsystems.MagicSubsystemsManager;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class HSITurretDeploy extends HSIBaseSystemMod {

    protected static final int MAX_INDEX = 3;

    public enum TURRET_SIZE{
        HEAVY,MEDIUM,LIGHT
    }

    public enum SENTRY_MODE{
        SR,LR
    }

    @Override
    public void applyEffectsAfterShipCreation(ShipAPI ship, String id) {
        //Global.getLogger(this.getClass()).info("TESTApply");
        MagicSubsystemsManager.addSubsystemToShip(ship, new HSITurretDeployActivator(ship));
    }

    @Override
    public String getDescriptionParam(int index, ShipAPI.HullSize hullSize) {
        return super.getDescriptionParam(index, hullSize);
    }

    @Override
    public boolean isApplicableToShip(ShipAPI ship) {
        //Global.getLogger(this.getClass()).info("TESTApply1");
        if(ship.isFrigate()) return false;
        return super.isApplicableToShip(ship);
    }

    @Override
    public String getUnapplicableReason(ShipAPI ship) {
        //Global.getLogger(this.getClass()).info("TESTApply2");
        if(ship.isFrigate()){
            return HSII18nUtil.getHullModString("HSI_NoFrigate_Warning");
        }
        return super.getUnapplicableReason(ship);
    }

    private static int getWeaponIndex(String id) {
        int tr = 0;
        switch (id) {
            case "HWI_heavyac" -> {
                return 0;
            }
            case "heavymg" -> {
                return 1;
            }
            case "HWI_Stella" -> {
                return 2;
            }
            case "HWI_Flamer" -> {
                return 3;
            }
        }
        return tr;
    }

    private static String getWeaponId(int index) {
        String tr = "HWI_heavyac";
        switch (index) {
            case  0 -> {
                return "HWI_heavyac";
            }
            case  1 -> {
                return "heavymg";
            }
            case  2-> {
                return "HWI_Stella";
            }
            case 3 -> {
                return "HWI_Flamer";
            }
        }
        return tr;
    }

    @Override
    public void addPostDescriptionSection(TooltipMakerAPI tooltip, ShipAPI.HullSize hullSize, ShipAPI ship, float width,
                                          boolean isForModSpec) {
        //Global.getLogger(this.getClass()).info("TESTAPPLY3");
        float pad = 3f;
        float opad = 10f;
        Color h = Misc.getHighlightColor();
        Color bad = Misc.getNegativeHighlightColor();
        TooltipMakerAPI text;
        if (ship == null || isForModSpec) return;
        int index = 0;
        List<String> toRemove = new ArrayList<String>();
        ShipVariantAPI variant = ship.getVariant();
        for (String tag : variant.getTags()) {
            if (tag.startsWith("HSI_SentryWeapon_")) {
                String weaponId = tag.substring("HSI_SentryWeapon_".length());
                index = getWeaponIndex(weaponId);
                toRemove.add(tag);
            }
            if (tag.startsWith("HSI_SentryWeaponSize_")) {
                toRemove.add(tag);
            }
            if (tag.startsWith("HSI_SentryMode_")) {
                toRemove.add(tag);
            }
            if (tag.equals("HSI_Sentry_Ambush")) {
                toRemove.add(tag);
            }
        }
        for (String tr : toRemove) {
            variant.removeTag(tr);
        }

        if (Keyboard.isKeyDown(Keyboard.KEY_LMENU)) {
            index++;
            if (index > MAX_INDEX) {
                index = 0;
            }
        }

        String weaponId = getWeaponId(index);
        WeaponSpecAPI spec = Global.getSettings().getWeaponSpec(weaponId);
        TURRET_SIZE size = TURRET_SIZE.HEAVY;
        variant.addTag("HSI_SentryWeapon_" + weaponId);
        String modeString = "";
        boolean ambush = false;
        switch (index) {
            case 0 -> {
                modeString = HSII18nUtil.getHullModString("HSISentryHeavy");
                variant.addTag("HSI_SentryWeaponSize_" + TURRET_SIZE.HEAVY);
                variant.addTag("HSI_SentryMode_" + SENTRY_MODE.LR);
            }
            case 1 -> {
                size = TURRET_SIZE.MEDIUM;
                modeString = HSII18nUtil.getHullModString("HSISentryMedium");
                variant.addTag("HSI_SentryWeaponSize_" + TURRET_SIZE.MEDIUM);
                variant.addTag("HSI_SentryMode_" + SENTRY_MODE.SR);
                ambush = true;
                variant.addTag("HSI_Sentry_Ambush");
            }
            case 2 -> {
                size = TURRET_SIZE.LIGHT;
                modeString = HSII18nUtil.getHullModString("HSISentryLight");
                variant.addTag("HSI_SentryWeaponSize_" + TURRET_SIZE.LIGHT);
                variant.addTag("HSI_SentryMode_" + SENTRY_MODE.LR);
            }
            case 3 -> {
                size = TURRET_SIZE.LIGHT;
                modeString = HSII18nUtil.getHullModString("HSISentryLight");
                variant.addTag("HSI_SentryWeaponSize_" + TURRET_SIZE.LIGHT);
                variant.addTag("HSI_SentryMode_" + SENTRY_MODE.SR);
                variant.addTag("HSI_Sentry_Ambush");
            }
        }


        tooltip.addSectionHeading(HSII18nUtil.getHullModString("HSISentryTitle") + spec.getWeaponName(),
                Alignment.TMID, 4f);
        tooltip.addPara(HSII18nUtil.getHullModString("HSISentryIntro0"), 10f, Misc.getHighlightColor(),
                spec.getWeaponName());
        tooltip.addPara(HSII18nUtil.getHullModString("HSISentryIntro1"), 10f, Misc.getHighlightColor(),
                "" + (int) HSITurretDeployActivator.getBaseCooldownDuration(size.name()));
       tooltip.addPara(HSII18nUtil.getHullModString("HSISentryIntro2"), 10f, Misc.getHighlightColor(),
                "" + (int) HSITurretDeployActivator.getBaseRechargeDuration(size.name()));
       tooltip.addPara(HSII18nUtil.getHullModString("HSISentryIntro3"), 10f, Misc.getHighlightColor(),
                "" + HSITurretDeployActivator.getMaxCharges(size.name()));
        tooltip.addPara(HSII18nUtil.getHullModString("HSISentryIntro4"), 10f, Misc.getHighlightColor(),
                modeString);
        if (ambush) {
            tooltip.addPara(HSII18nUtil.getHullModString("HSISentryIntro5"), 10f, Misc.getHighlightColor());
        }
        tooltip.addPara(HSII18nUtil.getHullModString("HSIClickToChange"), 10f, Misc.getHighlightColor(), "LAlt");
    }
}