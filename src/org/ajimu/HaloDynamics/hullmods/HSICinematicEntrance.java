package org.ajimu.HaloDynamics.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import org.ajimu.HaloDynamics.scripts.HSICinematicEntrancePlugin;

/**
 * 在安装舰船进入战场时启动一次电影化入场演出。
 *
 * 船插自身不保存舰船状态；单舰触发标记写入舰船自定义数据，正在播放的演出则由战斗引擎自定义数据协调。
 */
public class HSICinematicEntrance extends BaseHullMod
{
    /** 单舰的本场战斗触发标记。 */
    public static final String TRIGGERED_KEY = "HSI_CINEMATIC_ENTRANCE_TRIGGERED";

    /**
     * 在安装舰船首次进入战场时创建独立演出插件。
     *
     * @param ship 安装此船插的舰船
     * @param amount 本帧经过时间
     */
    @Override
    public void advanceInCombat(ShipAPI ship, float amount)
    {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null || engine.isPaused() || engine.isCombatOver() || engine.getViewport() == null)
        {
            return;
        }
        if (ship == null || ship.isFighter() || ship.isHulk() || !ship.isAlive() || !engine.isEntityInPlay(ship))
        {
            return;
        }
        if (ship.getCustomData().containsKey(TRIGGERED_KEY)
                || engine.getCustomData().containsKey(HSICinematicEntrancePlugin.ACTIVE_PLUGIN_KEY))
        {
            return;
        }

        HSICinematicEntrancePlugin plugin = new HSICinematicEntrancePlugin(ship);
        ship.setCustomData(TRIGGERED_KEY, Boolean.TRUE);
        engine.getCustomData().put(HSICinematicEntrancePlugin.ACTIVE_PLUGIN_KEY, plugin);
        engine.addPlugin(plugin);
    }
}
