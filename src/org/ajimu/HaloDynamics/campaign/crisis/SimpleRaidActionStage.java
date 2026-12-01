package org.ajimu.HaloDynamics.campaign.crisis;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.impl.campaign.intel.raid.ActionStage;
import com.fs.starfarer.api.impl.campaign.intel.raid.RaidIntel;
import com.fs.starfarer.api.impl.campaign.intel.raid.RaidIntel.RaidStageStatus;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;

import java.awt.Color;

/**
 * 简单袭击行动阶段
 * 到达目标后等待一段时间然后返回成功
 */
public class SimpleRaidActionStage extends ActionStage
{
    protected SectorEntityToken targetEntity;
    
    public SimpleRaidActionStage(RaidIntel intel, SectorEntityToken target)
    {
        super(intel);
        this.targetEntity = target;
        maxDays = 10f;
    }
    
    @Override
    public void notifyStarted()
    {
        CampaignFleetAPI playerFleet = Global.getSector().getPlayerFleet();
        if (playerFleet != null && !playerFleet.isInHyperspace())
        {
            float dist = Misc.getDistance(playerFleet.getLocation(), targetEntity.getLocation());
            if (dist < 1000)
            {
                Global.getSector().getCampaignUI().showInteractionDialog(targetEntity);
            }
        }
    }
    
    @Override
    public boolean isPlayerTargeted()
    {
        return false;
    }
    
    @Override
    protected void updateStatus()
    {
        if (maxDays <= elapsed)
        {
            status = RaidStageStatus.SUCCESS;
        }
    }
    
    @Override
    public void showStageInfo(TooltipMakerAPI info)
    {
        Color h = Misc.getHighlightColor();
        float opad = 10f;
        
        if (status == RaidStageStatus.ONGOING)
        {
            info.addPara("袭击舰队正在攻击 " + targetEntity.getName() + "！", opad, h, targetEntity.getName());
        }
    }
}
