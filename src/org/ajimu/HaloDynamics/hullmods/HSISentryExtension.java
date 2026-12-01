package org.ajimu.HaloDynamics.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.ShipAPI;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;

import java.util.List;

public class HSISentryExtension extends BaseHullMod {
    protected static final int MAX_INDEX = 3;

    protected static final List<String> ID_CAT = List.of(
            "HWI_heavyac",
            "heavymg",
            "HWI_Stella",
            "HWI_Flamer"
    );

    @Override
    public void applyEffectsAfterShipCreation(ShipAPI ship, String id) {
        Global.getLogger(this.getClass()).info("TESTApply");
        //MagicSubsystemsManager.addSubsystemToShip(ship, new HSISentryDeployActivator(ship));
    }



    @Override
    public boolean isApplicableToShip(ShipAPI ship) {
        if(ship.isFrigate()) return false;
        return ship.getHullSpec().getBaseHullId().startsWith("HSI");
    }

    @Override
    public String getUnapplicableReason(ShipAPI ship) {
        if(ship.isFrigate()){
            return HSII18nUtil.getHullModString("HSI_NoFrigate_Warning");
        }
        return HSII18nUtil.getHullModString("HSI_Restricted_Warning");
    }


//    @Override
//    public void addPostDescriptionSection(TooltipMakerAPI tooltip, ShipAPI.HullSize hullSize, ShipAPI ship, float width,
//                                          boolean isForModSpec) {
//        float pad = 3f;
//        float opad = 10f;
//        Color h = Misc.getHighlightColor();
//        Color bad = Misc.getNegativeHighlightColor();
//        TooltipMakerAPI text;
//        if(ship== null||isForModSpec) return;
//        //Global.getLogger(this.getClass()).info("TEST");
//        int index = 0;
//        List<String> toRemove = new ArrayList<>();
//        ShipVariantAPI variant = ship.getVariant();
//        for(String tag:variant.getTags()){
//            if(tag.startsWith("HSI_SentryWeapon_")){
//                String weaponId = tag.substring("HSI_SentryWeapon_".length());
//                index = ID_CAT.indexOf(weaponId);
//                toRemove.add(tag);
//            }
//            if(tag.startsWith("HSI_SentryWeaponSize_")){
//                toRemove.add(tag);
//            }
//            if(tag.startsWith("HSI_SentryMode_")){
//                toRemove.add(tag);
//            }
//            if(tag.equals("HSI_Sentry_Ambush")){
//                toRemove.add(tag);
//            }
//        }
//        for(String tr :toRemove){
//           variant.removeTag(tr);
//        }
//
//        if (Keyboard.isKeyDown(Keyboard.KEY_LMENU)) {
//            index++;
//            if(index>MAX_INDEX){
//                index = 0;
//            }
//        }
//
//        String weaponId = ID_CAT.get(index);
//        WeaponSpecAPI spec = Global.getSettings().getWeaponSpec(weaponId);
//        HSISentryDeployActivator.TURRET_SIZE size = HSISentryDeployActivator.TURRET_SIZE.HEAVY;
//        variant.addTag("HSI_SentryWeapon_"+weaponId);
//        String modeString = "";
//        boolean ambush = false;
//        switch (index){
//            case 0->{
//                modeString = HSII18nUtil.getHullModString("HSISentryHeavy");
//                variant.addTag("HSI_SentryWeaponSize_"+ HSISentryDeployActivator.TURRET_SIZE.HEAVY);
//                variant.addTag("HSI_SentryMode_"+ HSISentryDeployActivator.SENTRY_MODE.LR);
//            }
//            case 1->{
//                size = HSISentryDeployActivator.TURRET_SIZE.MEDIUM;
//                modeString = HSII18nUtil.getHullModString("HSISentryMedium");
//                variant.addTag("HSI_SentryWeaponSize_"+ HSISentryDeployActivator.TURRET_SIZE.MEDIUM);
//                variant.addTag("HSI_SentryMode_"+HSISentryDeployActivator.SENTRY_MODE.SR);
//                ambush = true;
//                variant.addTag("HSI_Sentry_Ambush");
//            }
//            case 2->{
//                size = HSISentryDeployActivator.TURRET_SIZE.LIGHT;
//                modeString = HSII18nUtil.getHullModString("HSISentryLight");
//                variant.addTag("HSI_SentryWeaponSize_"+ HSISentryDeployActivator.TURRET_SIZE.LIGHT);
//                variant.addTag("HSI_SentryMode_"+HSISentryDeployActivator.SENTRY_MODE.LR);
//            }
//            case 3->{
//                size = HSISentryDeployActivator.TURRET_SIZE.LIGHT;
//                modeString = HSII18nUtil.getHullModString("HSISentryLight");
//                variant.addTag("HSI_SentryWeaponSize_"+ HSISentryDeployActivator.TURRET_SIZE.LIGHT);
//                variant.addTag("HSI_SentryMode_"+HSISentryDeployActivator.SENTRY_MODE.SR);
//                variant.addTag("HSI_Sentry_Ambush");
//            }
//        }
//
//
//        tooltip.addSectionHeading(HSII18nUtil.getHullModString("HSISentryTitle")+spec.getWeaponName(),
//                Alignment.TMID, 4f);
//        tooltip.addPara(HSII18nUtil.getHullModString("HSISentryIntro0"), 10f, Misc.getHighlightColor(),
//                spec.getWeaponName());
//        tooltip.addPara(HSII18nUtil.getHullModString("HSISentryIntro1"), 10f, Misc.getHighlightColor(),
//                ""+(int)HSISentryDeployActivator.getBaseCooldownDuration(size));
//        tooltip.addPara(HSII18nUtil.getHullModString("HSISentryIntro2"), 10f, Misc.getHighlightColor(),
//                ""+(int)HSISentryDeployActivator.getBaseRechargeDuration(size));
//        tooltip.addPara(HSII18nUtil.getHullModString("HSISentryIntro3"), 10f, Misc.getHighlightColor(),
//                ""+HSISentryDeployActivator.getMaxCharges(size));
//        tooltip.addPara(HSII18nUtil.getHullModString("HSISentryIntro4"), 10f, Misc.getHighlightColor(),
//                modeString);
//        if(ambush){
//            tooltip.addPara(HSII18nUtil.getHullModString("HSISentryIntro5"), 10f, Misc.getHighlightColor());
//        }
//        tooltip.addPara(HSII18nUtil.getHullModString("HSIClickToChange"),10f,Misc.getHighlightColor(),"LAlt");
//
//    }
}
