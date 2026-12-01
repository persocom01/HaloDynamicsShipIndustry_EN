package org.ajimu.HaloDynamics.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.characters.FullName;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.api.util.WeightedRandomPicker;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;
import org.lazywizard.lazylib.combat.AIUtils;

import java.awt.*;

public class HSIPowerProjection extends BaseHullMod {
    protected static final float FIGHTER_WING_RANGE_BONUS = 100f;

    //protected static final float SKILL_PROB = 20f;


    @Override
    public void applyEffectsBeforeShipCreation(ShipAPI.HullSize hullSize, MutableShipStatsAPI stats, String id) {
        stats.getFighterWingRange().modifyPercent(id,FIGHTER_WING_RANGE_BONUS);
    }

    @Override
    public void advanceInCombat(ShipAPI ship, float amount) {
        if(Math.random()>(1f-0.15f*amount*60f*((ship.isAlive())?1f:0.5f))){
            for(ShipAPI ally: AIUtils.getAlliesOnMap(ship)){
                if(ally.isFighter()) continue;
                if(ship.isAlive()) {
                    ally.getMutableStats().getFighterWingRange().modifyPercent("HSIPowerProjectionAllyBonus", FIGHTER_WING_RANGE_BONUS);
                }else{
                    ally.getMutableStats().getFighterWingRange().unmodify("HSIPowerProjectionAllyBonus");
                }
            }
        }
    }

    @Override
    public void applyEffectsToFighterSpawnedByShip(ShipAPI fighter, ShipAPI ship, String id) {
        if(!fighter.getCustomData().containsKey(id)){
            if(ship.getCaptain()!=null&&!ship.getCaptain().getStats().getSkillsCopy().isEmpty()){
                if(fighter.getCaptain()==null||fighter.getCaptain().isDefault()){
                    PersonAPI person = Global.getFactory().createPerson();
                    WeightedRandomPicker<String> picker = new WeightedRandomPicker<>();
                    picker.addAll(Global.getSettings().getFactionSpec("HSI").getAllPortraits(FullName.Gender.ANY));
                    person.setPortraitSprite(picker.pick());
                    fighter.setCaptain(person);
                    int level = 0;
                    for(MutableCharacterStatsAPI.SkillLevelAPI skill:ship.getCaptain().getStats().getSkillsCopy()){
                        if(skill.getSkill().isCombatOfficerSkill()){
                            person.getStats().setSkillLevel(skill.getSkill().getId(),skill.getLevel());
                            level++;
                        }
                    }
                    person.getStats().setLevel(level);
                }
            }
            fighter.setCustomData(id,true);
        }
    }

    @Override
    public String getDescriptionParam(int index, ShipAPI.HullSize hullSize) {
        if(index == 0) return (int)FIGHTER_WING_RANGE_BONUS+"%";
        //if(index == 1) return (int)SKILL_PROB+"%";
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
        title = HSII18nUtil.getShipSystemString("HSIDLSAName");
        desc = HSII18nUtil.getHullModString("HSIDLSDesc");

        tooltip.addSectionHeading(title, Alignment.MID, opad);
        {
            tooltip.addPara(desc, opad,c,h);
        }
    }
}
