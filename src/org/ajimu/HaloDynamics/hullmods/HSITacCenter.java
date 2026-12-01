package org.ajimu.HaloDynamics.hullmods;

import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;

import java.awt.*;

public class HSITacCenter extends BaseHullMod {

    protected static final float ECM_PANELTY = 0f;
    protected static final float ECM_BUFF = 10f;

    protected static final float SIGHT_BONUS = 50f;

    @Override
    public void applyEffectsBeforeShipCreation(ShipAPI.HullSize hullSize, MutableShipStatsAPI stats, String id) {
        stats.getDynamic().getMod(Stats.ELECTRONIC_WARFARE_PENALTY_MOD).modifyMult(id, ECM_PANELTY);
        stats.getDynamic().getMod(Stats.ELECTRONIC_WARFARE_FLAT).modifyFlat(id,ECM_BUFF);
        stats.getSightRadiusMod().modifyPercent(id,SIGHT_BONUS);
    }

    @Override
    public String getDescriptionParam(int index, ShipAPI.HullSize hullSize) {
        if(index == 0) return (int)((1f-ECM_PANELTY)*100f)+"%";
        if(index == 1) return (int)ECM_BUFF+"%";
        if(index == 2) return (int)SIGHT_BONUS+"%";
        return null;
    }

    @Override
    public void addPostDescriptionSection(TooltipMakerAPI tooltip, ShipAPI.HullSize hullSize, ShipAPI ship, float width,
                                          boolean isForModSpec) {
        // float pad = 3f;
        float opad = 10f;
        Color h = Misc.getHighlightColor();
        // Color bad = Misc.getNegativeHighlightColor();
        Color bg = new Color(75, 75, 175, 200);
        Color b = new Color(225, 225, 255, 225);
        Color c = new Color(175, 175, 225, 225);
        String title = "";
        String desc = "";
        title = HSII18nUtil.getShipSystemString("HSIUFCAName");
        desc = HSII18nUtil.getHullModString("HSIUFCDesc");
        tooltip.addSectionHeading(title, Alignment.MID, opad);
        {
            tooltip.addPara(desc, opad,c,h);
        }
    }
}
