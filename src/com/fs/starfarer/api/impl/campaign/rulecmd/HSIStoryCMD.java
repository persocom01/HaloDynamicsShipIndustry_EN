package com.fs.starfarer.api.impl.campaign.rulecmd;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.impl.campaign.intel.group.PerseanLeagueBlockade;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.campaign.HSIExpectedReality.HSIExpectedRealityTravelMissionIntel;
import org.ajimu.HaloDynamics.kit.HSIIds;
import org.ajimu.HaloDynamics.scripts.HSIGenerator.HSIIPManager;

import java.util.List;
import java.util.Map;

public class HSIStoryCMD extends BaseCommandPlugin{
    public boolean execute(String ruleId, InteractionDialogAPI dialog, List<Misc.Token> params,
                           Map<String, MemoryAPI> memoryMap) {
        String command = params.get(0).getString(memoryMap);
        boolean success = false;
        switch (command) {
            case "isPLBlockadeOnGoing":
                return PerseanLeagueBlockade.get()!=null;
            case "beginChap2Travel":
                HSIExpectedRealityTravelMissionIntel mission = new HSIExpectedRealityTravelMissionIntel();
                mission.createAndAbortIfFailed(null,false);
                mission.accept(null,null);

                return true;
            case "removeDirectorToSpaceBridge":
                if(Global.getSector().getEconomy().getMarket("HSI_SpaceBridge_Market")!=null){
                    Global.getSector().getEconomy().getMarket("HSI_SpaceBridge_Market").removePerson(Global.getSector().getImportantPeople().getPerson(HSIIds.PERSON.THE_COMMISSIONER));
                }
                return true;
            case "addDirectorToSpaceBridge":
                if(Global.getSector().getEconomy().getMarket("HSI_SpaceBridge_Market")!=null&&!Global.getSector().getEconomy().getMarket("HSI_SpaceBridge_Market").getPeopleCopy().contains(Global.getSector().getImportantPeople().getPerson(HSIIds.PERSON.THE_COMMISSIONER))){
                    Global.getSector().getEconomy().getMarket("HSI_SpaceBridge_Market").addPerson(Global.getSector().getImportantPeople().getPerson(HSIIds.PERSON.THE_COMMISSIONER));
                }
                return true;
            case "checkRep":
                String personId = params.get(1).getString(memoryMap);
                String compare = params.get(2).getString(memoryMap);
                float value = params.get(3).getFloat(memoryMap);
                if(Global.getSector().getImportantPeople().getPerson(personId)!=null){
                    PersonAPI person = Global.getSector().getImportantPeople().getPerson(personId);
                    switch (compare){
                        case "L":
                            return person.getRelToPlayer().getRel()>(value/100f);
                        case "S":
                            return person.getRelToPlayer().getRel()<(value/100f);
                        case "LE":
                            return person.getRelToPlayer().getRel()>=(value/100f);
                        case "SE":
                            return person.getRelToPlayer().getRel()<=(value/100f);
                    }
                }
                return false;
            case "addDirectorTo": {
                String targetMarket = params.get(1).getString(memoryMap);
                MarketAPI market = Global.getSector().getEconomy().getMarket(targetMarket);
                if (market == null) return false;
                PersonAPI director = HSIIPManager.getDirector();
                if (director == null) {
                    return false;
                } else {
                    market.addPerson(director);
                    market.setAdmin(director);
                    return true;
                }
            }
            case "removeDirectorFrom": {
                String targetMarket = params.get(1).getString(memoryMap);
                MarketAPI market = Global.getSector().getEconomy().getMarket(targetMarket);
                if (market == null) return false;
                PersonAPI toRemove = null;
                for(PersonAPI person:market.getPeopleCopy()){
                    if(person.getId().equals(HSIIds.PERSON.THE_COMMISSIONER)){
                        toRemove = person;
                    }
                }
                if(toRemove==null){
                    return false;
                }else{
                    market.removePerson(toRemove);
                    return true;
                }
            }
        }
        return success;
    }
}
