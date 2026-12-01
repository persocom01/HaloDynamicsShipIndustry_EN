package org.ajimu.HaloDynamics.campaign.crisis;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.impl.campaign.fleets.RouteLocationCalculator;
import com.fs.starfarer.api.impl.campaign.intel.raid.ActionStage;
import com.fs.starfarer.api.impl.campaign.intel.raid.AssembleStage;
import com.fs.starfarer.api.impl.campaign.intel.raid.OrganizeStage;
import com.fs.starfarer.api.impl.campaign.intel.raid.RaidIntel;
import com.fs.starfarer.api.impl.campaign.intel.raid.RaidIntel.RaidStageStatus;
import com.fs.starfarer.api.impl.campaign.intel.raid.ReturnStage;
import com.fs.starfarer.api.impl.campaign.intel.raid.TravelStage;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;

import java.awt.Color;

/**
 * 简化版袭击舰队生成器 - 不依赖Exerelin
 * 
 * 使用方法:
 * HSISimpleRaidIntel raid = HSISimpleRaidGenerator.createRaid(sourceMarket, targetMarket, factionId, 80f);
 */
public class HSISimpleRaidGenerator
{
    /**
     * 创建袭击舰队并添加到intel管理器
     * @param sourceMarket 起源市场
     * @param targetMarket 目标市场
     * @param factionId 阵营ID
     * @param fp 舰队点数
     * @return 创建的袭击Intel
     */
    public static HSISimpleRaidIntel createRaid(
            MarketAPI sourceMarket,
            MarketAPI targetMarket,
            String factionId,
            float fp)
    {
        if (sourceMarket == null || targetMarket == null)
        {
            Global.getLogger(HSISimpleRaidGenerator.class).warn("Source or target market is null");
            return null;
        }

        FactionAPI faction = Global.getSector().getFaction(factionId);
        if (faction == null)
        {
            Global.getLogger(HSISimpleRaidGenerator.class).warn("Faction not found: " + factionId);
            return null;
        }

        float organizeDays = 5f;
        
        HSISimpleRaidIntel raid = new HSISimpleRaidIntel(faction, sourceMarket, targetMarket, fp, organizeDays);
        
        Global.getSector().getIntelManager().addIntel(raid);
        
        Global.getLogger(HSISimpleRaidGenerator.class).info(
                String.format("Created raid: %s -> %s by %s (FP: %.0f)",
                        sourceMarket.getName(),
                        targetMarket.getName(),
                        factionId,
                        fp));
        
        return raid;
    }
    
    /**
     * 简单袭击Intel - 继承RaidIntel
     * 包含完整的阶段流程
     */
    public static class HSISimpleRaidIntel extends RaidIntel
    {
        protected MarketAPI from;
        protected MarketAPI target;
        protected float fp;
        protected float orgDur;
        
        public HSISimpleRaidIntel(FactionAPI faction, MarketAPI from, MarketAPI target, float fp, float orgDur)
        {
            super(target.getStarSystem(), faction, null);
            this.from = from;
            this.target = target;
            this.fp = fp;
            this.orgDur = orgDur;
            
            addStage(new OrganizeStage(this, from, orgDur));
            
            float successMult = 0.4f;
            AssembleStage assemble = new AssembleStage(this, from.getPrimaryEntity());
            assemble.addSource(from);
            assemble.setSpawnFP(fp);
            assemble.setAbortFP(fp * successMult);
            addStage(assemble);
            
            SectorEntityToken raidJump = RouteLocationCalculator.findJumpPointToUse(
                    getFactionForUIColors(), target.getPrimaryEntity());
            if (raidJump != null)
            {
                TravelStage travel = new TravelStage(this, from.getPrimaryEntity(), raidJump, false);
                travel.setAbortFP(fp * successMult);
                addStage(travel);
                
                HSIRaidActionStage action = new HSIRaidActionStage(this, target.getPrimaryEntity());
                action.setAbortFP(fp * successMult);
                addStage(action);
            }
            
            addStage(new ReturnStage(this));
        }
        
        @Override
        public boolean shouldSendUpdate()
        {
            return true;
        }
        
        @Override
        public String getName()
        {
            return faction.getDisplayName() + " 袭击";
        }
    }
    
    /**
     * 袭击行动阶段 - 到达目标后进行资源掠夺
     */
    public static class HSIRaidActionStage extends ActionStage
    {
        protected SectorEntityToken targetEntity;
        protected boolean hasRaided = false;
        
        public HSIRaidActionStage(RaidIntel intel, SectorEntityToken target)
        {
            super(intel);
            this.targetEntity = target;
            maxDays = 15f;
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
            return targetEntity.isVisibleToPlayerFleet();
        }
        
        @Override
        protected void updateStatus()
        {
            if (maxDays <= elapsed && !hasRaided)
            {
                performRaid();
                hasRaided = true;
            }
            
            if (hasRaided)
            {
                status = RaidStageStatus.SUCCESS;
            }
        }
        
        protected void performRaid()
        {
            Global.getLogger(HSISimpleRaidGenerator.class).info(
                    "Raid completed on " + targetEntity.getName());
        }
        
        @Override
        public void showStageInfo(TooltipMakerAPI info)
        {
            Color h = Misc.getHighlightColor();
            float opad = 10f;
            
            String factionName = intel.getFaction().getDisplayName();
            
            if (status == RaidStageStatus.ONGOING)
            {
                info.addPara(factionName + " 正在袭击 " + targetEntity.getName(), 
                        opad, h, targetEntity.getName());
            }
            else if (status == RaidStageStatus.SUCCESS)
            {
                info.addPara(factionName + " 已完成对 " + targetEntity.getName() + " 的袭击", 
                        opad, h, targetEntity.getName());
            }
        }
    }
}
