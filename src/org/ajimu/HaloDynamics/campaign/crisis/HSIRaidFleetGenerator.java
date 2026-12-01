package org.ajimu.HaloDynamics.campaign.crisis;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.comm.IntelManagerAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.impl.campaign.fleets.RouteLocationCalculator;
import com.fs.starfarer.api.impl.campaign.intel.raid.ActionStage;
import com.fs.starfarer.api.impl.campaign.intel.raid.AssembleStage;
import com.fs.starfarer.api.impl.campaign.intel.raid.OrganizeStage;
import com.fs.starfarer.api.impl.campaign.intel.raid.RaidIntel;
import com.fs.starfarer.api.impl.campaign.intel.raid.ReturnStage;
import com.fs.starfarer.api.impl.campaign.intel.raid.TravelStage;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;
import java.util.Random;

/**
 * 袭击舰队生成器
 * 用于从指定市场生成袭击舰队并创建RaidIntel
 */
public class HSIRaidFleetGenerator
{
    /**
     * 从指定市场生成袭击舰队并创建RaidIntel
     * @param sourceMarket 起源市场（舰队将从这里出发）
     * @param targetMarket 目标市场（舰队将攻击这里）
     * @param factionId 阵营ID
     * @param fp 舰队点数（战斗力量）
     * @return 创建的RaidIntel，如果失败则返回null
     */
    public static RaidIntel generateRaidWithIntel(
            MarketAPI sourceMarket,
            MarketAPI targetMarket,
            String factionId,
            float fp)
    {
        if (sourceMarket == null || targetMarket == null)
        {
            Global.getLogger(HSIRaidFleetGenerator.class).warn("Source or target market is null");
            return null;
        }

        FactionAPI faction = Global.getSector().getFaction(factionId);
        if (faction == null)
        {
            Global.getLogger(HSIRaidFleetGenerator.class).warn("Faction not found: " + factionId);
            return null;
        }

        float organizeDays = 5f;
        
        SimpleRaidIntel raid = new SimpleRaidIntel(faction, sourceMarket, targetMarket, fp, organizeDays);
        
        Global.getSector().getIntelManager().addIntel(raid);
        
        return raid;
    }
    
    /**
     * 简单袭击Intel
     * 基于RaidIntel的简化实现
     */
    public static class SimpleRaidIntel extends RaidIntel
    {
        protected MarketAPI from;
        protected MarketAPI target;
        protected float fp;
        protected float orgDur;
        
        public SimpleRaidIntel(FactionAPI faction, MarketAPI from, MarketAPI target, float fp, float orgDur)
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
                
                SimpleRaidActionStage action = new SimpleRaidActionStage(this, target.getPrimaryEntity());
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
    }
}
