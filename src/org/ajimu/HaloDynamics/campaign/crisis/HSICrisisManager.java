package org.ajimu.HaloDynamics.campaign.crisis;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;

/**
 * 危机管理器示例
 * 演示如何从起始市场生成袭击舰队攻击另一个市场
 * 
 * 使用方法:
 * 1. 在HSIModPlugin中调用triggerRaid方法来触发袭击
 * 2. 或者使用EveryFrameScript来实现周期性袭击
 * 
 * 示例调用:
 * // 从玩家市场攻击海盗市场
 * MarketAPI playerMarket = ...;  // 获取玩家市场
 * MarketAPI pirateMarket = ...; // 获取海盗市场
 * HSICrisisManager.triggerRaid(playerMarket, pirateMarket, Factions.PIRATES, 60);
 */
public class HSICrisisManager
{
    private static final float RAID_COOLDOWN_DAYS = 30f;
    
    /**
     * 触发一次袭击
     * @param sourceMarket 起源市场
     * @param targetMarket 目标市场
     * @param factionId 攻击方阵营ID
     * @param fp 舰队点数
     */
    public static void triggerRaid(MarketAPI sourceMarket, MarketAPI targetMarket, String factionId, float fp)
    {
        HSIRaidFleetGenerator.generateRaidWithIntel(sourceMarket, targetMarket, factionId, fp);
        Global.getLogger(HSICrisisManager.class).info(
                String.format("Raid triggered: %s -> %s by %s (FP: %.0f)",
                        sourceMarket.getName(),
                        targetMarket.getName(),
                        factionId,
                        fp));
    }
    
    /**
     * 报告玩家市场被攻击
     * 当玩家拥有的市场受到袭击时调用
     */
    public static void onPlayerMarketRaided(MarketAPI market)
    {
        Global.getLogger(HSICrisisManager.class).info("Player market raided: " + market.getName());
    }
    
    /**
     * 报告袭击结束
     */
    public static void onRaidComplete(MarketAPI source, MarketAPI target, boolean success)
    {
        Global.getLogger(HSICrisisManager.class).info(
                String.format("Raid complete: %s -> %s, success: %b",
                        source.getName(), target.getName(), success));
    }
}
