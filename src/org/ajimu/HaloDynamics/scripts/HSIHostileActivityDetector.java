package org.ajimu.HaloDynamics.scripts;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.listeners.BaseFleetEventListener;
import org.ajimu.HaloDynamics.kit.HSIIds;

public class HSIHostileActivityDetector extends BaseFleetEventListener {

    public void reportBattleOccurred(CampaignFleetAPI nothingHere,
                                     CampaignFleetAPI primaryWinner, BattleAPI battle) {
        if (battle == null || !battle.isPlayerInvolved()) return;
        if(Global.getSector().getFaction("HSI")==null) return;
        if(!(Global.getSector().getMemoryWithoutUpdate().contains(HSIIds.CAMPAIGN_FLAG.TRAITOR_BASE))) return;
        for (CampaignFleetAPI fleet : battle.getNonPlayerSideSnapshot()) {
            if(fleet.getFaction().getId().equals("HSI")&&!fleet.getMemoryWithoutUpdate().contains("$HSI_HostileActivityException")){
                Global.getSector().getFaction("HSI").getMemoryWithoutUpdate().set(HSIIds.CAMPAIGN_FLAG.IS_TRAITOR,true);
                return;
            }
        }
    }
}
