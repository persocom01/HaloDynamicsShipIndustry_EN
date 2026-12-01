package org.ajimu.HaloDynamics.weapons.scripts.proj;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.AutofireAIPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.OnFireEffectPlugin;
import com.fs.starfarer.api.combat.WeaponAPI;
import org.lazywizard.lazylib.MathUtils;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.util.MagicFakeBeam;

import java.awt.Color;
import java.util.Iterator;

/**
 * 实时激光武器的开火效果器
 * 
 * 功能说明:
 * 1. 移除实际发射的弹体（不造成真实伤害）
 * 2. 使用MagicFakeBeam生成激光视觉效果
 * 3. 从武器AI获取目标点，生成指向目标的激光
 * 4. 若AI有目标，则降低目标射弹150点伤害，若伤害<0.1则移除目标
 * 
 * 使用方式:
 * - 在武器配置中指定 onFireEffect: org.ajimu.HaloDynamics.weapons.scripts.proj.HSIRealtimeLaserOnFire
 * - 需要配合 HSIRealtimeLaserAI 使用以获取目标信息
 */
public class HSIRealtimeLaserOnFire implements OnFireEffectPlugin
{
    /** 激光宽度 */
    private static final float BEAM_WIDTH = 20f;
    /** 激光全亮度持续时间（秒） */
    private static final float BEAM_FULL_TIME = 0.1f;
    /** 激光淡出时间（秒） */
    private static final float BEAM_FADE_TIME = 0.15f;
    /** 命中点光晕大小 */
    private static final float IMPACT_SIZE = 30f;
    /** 激光核心颜色（金黄色） */
    private static final Color CORE_COLOR = new Color(255, 200, 100, 255);
    /** 激光边缘颜色（橙红色） */
    private static final Color FRINGE_COLOR = new Color(255, 100, 50, 255);
    /** 对目标射弹造成的伤害量 */
    private static final float DAMAGE_AMOUNT = 150f;
    /** 搜索目标的范围半径 */
    private static final float TARGET_SEARCH_RADIUS = 100f;

    /**
     * 武器开火时调用
     * 
     * @param projectile 发射的弹体（将被移除）
     * @param weapon 开火的武器
     * @param engine 战斗引擎
     */
    @Override
    public void onFire(DamagingProjectileAPI projectile, WeaponAPI weapon, CombatEngineAPI engine)
    {
        // 1. 移除实际弹体，不造成真实伤害
        engine.removeEntity(projectile);

        // 获取武器位置、角度和射程
        Vector2f start = weapon.getLocation();
        float angle = weapon.getCurrAngle();
        float range = weapon.getRange();

        Vector2f end;
        // 用于存储从AI获取的目标点
        Vector2f targetPoint = null;

        // 2. 从武器AI获取目标信息
        // 通过武器所属的武器组获取自动开火AI插件
        AutofireAIPlugin ai = null;
        if (weapon.getShip() != null)
        {
            ai = weapon.getShip().getWeaponGroupFor(weapon).getAutofirePlugin(weapon);
        }

        // 3. 根据AI目标确定激光终点
        if (ai != null)
        {
            // 从AI获取预瞄点（包含目标领先预测）
            targetPoint = ai.getTarget();
            if (targetPoint != null)
            {
                // 有目标时，激光射向目标点
                end = new Vector2f(targetPoint);
                // 激光长度调整为到目标的实际距离
                range = MathUtils.getDistance(start, end);
            }
            else
            {
                // AI没有有效目标时，向正前方发射
                end = MathUtils.getPoint(start, range, angle);
            }
        }
        else
        {
            // 没有AI（如手动开火），向正前方发射
            end = MathUtils.getPoint(start, range, angle);
        }

        // 4. 生成视觉激光效果（FakeBeam）
        // 使用MagicFakeBeam创建不造成实际伤害的激光视觉效果
        MagicFakeBeam.spawnFakeBeam(
                engine,          // 战斗引擎
                start,           // 起点（武器位置）
                range,           // 激光长度
                angle,           // 激光角度
                BEAM_WIDTH,      // 激光宽度
                BEAM_FULL_TIME,  // 全亮度持续时间
                BEAM_FADE_TIME,  // 淡出时间
                IMPACT_SIZE,     // 命中点光晕大小
                CORE_COLOR,      // 核心颜色
                FRINGE_COLOR,    // 边缘颜色
                0f,             // 伤害量（0表示不造成伤害）
                null,           // 伤害类型
                0f,             // EMP伤害
                weapon.getShip() // 伤害来源（用于计算技能加成）
        );

        // 5. 若AI提供了有效目标，则对目标射弹造成伤害
        if (targetPoint != null)
        {
            applyDamageToTarget(weapon, targetPoint);
        }
    }

    /**
     * 对目标附近的敌方射弹造成伤害
     * 
     * 逻辑:
     * - 在目标点附近搜索最近的敌方射弹
     * - 降低其伤害值150点
     * - 若伤害降至0.1以下，则移除该射弹
     * 
     * @param weapon 开火的武器
     * @param targetPoint 目标点位置
     */
    private void applyDamageToTarget(WeaponAPI weapon, Vector2f targetPoint)
    {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null) return;

        // 存储最近的目标射弹
        DamagingProjectileAPI target = null;
        float closestDist = Float.MAX_VALUE;

        // 在目标点附近搜索射弹
        Iterator<Object> iter = engine.getAllObjectGrid().getCheckIterator(targetPoint, TARGET_SEARCH_RADIUS, TARGET_SEARCH_RADIUS);
        while (iter.hasNext())
        {
            Object obj = iter.next();
            if (obj instanceof DamagingProjectileAPI)
            {
                DamagingProjectileAPI proj = (DamagingProjectileAPI) obj;
                // 计算到目标点的距离
                float dist = MathUtils.getDistance(targetPoint, proj.getLocation());
                if (dist < closestDist)
                {
                    closestDist = dist;
                    target = proj;
                }
            }
        }

        // 对找到的目标射弹进行处理
        if (target != null)
        {
            // 获取当前伤害值并减少150点
            float currentDamage = target.getDamageAmount();
            float newDamage = currentDamage - DAMAGE_AMOUNT;

            // 若伤害降至0.1以下，移除该射弹
            if (newDamage < 0.1f)
            {
                engine.removeEntity(target);
            }
            else
            {
                // 否则更新伤害值
                target.setDamageAmount(newDamage);
            }
        }
    }
}
