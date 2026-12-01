package org.ajimu.HaloDynamics.ai.HSIWeaponAI;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.util.Misc;
import org.lazywizard.lazylib.MathUtils;
import org.lwjgl.util.vector.Vector2f;

/**
 * 实时激光武器的自动开火AI
 * 
 * 功能说明:
 * 1. 优先搜索并锁定敌方射弹（800范围内），用于拦截敌方武器
 * 2. 支持手动选择的目标（shipTarget）
 * 3. 在充能期间保持锁定目标
 * 4. 通过getTarget()向OnFireEffect提供目标点坐标
 * 5. 无目标时延迟4秒后指向槽位前方作为待命状态（不开火）
 * 
 * 优先级:
 * - 最高: 充能中的目标（保持锁定）
 * - 高: 手动选择的目标
 * - 中: 800范围内的敌方射弹（拦截用）
 * - 待命: 4秒无目标后指向槽位前方（不开火）
 * 
 * 使用方式:
 * - 在武器配置中指定 ai: org.ajimu.HaloDynamics.ai.HSIWeaponAI.HSIRealtimeLaserAI
 * - 需要配合 HSIRealtimeLaserOnFire 使用
 */
public class HSIRealtimeLaserAI extends HSIBaseAutoFirePlugin
{
    /** 搜索敌方射弹的范围（800单位） */
    private static final float TARGET_SEARCH_RANGE = 800f;
    /** 没有目标时的等待时间（秒），之后指向槽位前方待命 */
    private static final float NO_TARGET_DELAY = 4f;
    /** 追踪没有目标的时间 */
    private float noTargetTimer = 0f;

    /**
     * 构造函数
     * 
     * @param weapon 被控制的武器
     */
    public HSIRealtimeLaserAI(WeaponAPI weapon)
    {
        super(weapon);
    }

    /**
     * 每帧调用，用于更新AI决策
     * 
     * @param amount 距离上一帧的时间（秒）
     */
    @Override
    public void advance(float amount)
    {
        // 检查武器冷却状态
        if (weapon.getCooldownRemaining() > 0)
        {
            shouldFire = false;
            return;
        }

        // 检查武器是否被禁用
        if (weapon.isDisabled())
        {
            shouldFire = false;
            return;
        }

        // 检查是否有足够的散热量开火
        float leftFlux = ship.getFluxTracker().getMaxFlux() - ship.getFluxTracker().getCurrFlux();
        if (leftFlux < weapon.getFluxCostToFire())
        {
            shouldFire = false;
            return;
        }

        // 获取武器充能等级
        float chargeLevel = weapon.getChargeLevel();
        
        // 如果正在充能，保持对当前目标的锁定
        if (chargeLevel > 0)
        {
            if (targetShip != null)
            {
                // 计算带领先预测的瞄准点
                Vector2f aimPoint = Global.getCombatEngine().getAimPointWithLeadForAutofire(
                        ship,
                        ship.getMutableStats().getAutofireAimAccuracy().getModifiedValue(),
                        targetShip,
                        weapon.getProjectileSpeed()
                );
                target = aimPoint;
                noTargetTimer = 0f;
            }
            shouldFire = true;
            return;
        }

        // 重置目标状态
        targetShip = null;
        targetMissile = null;

        // 1. 优先检查手动选择的目标（玩家通过Tab选择的目标）
        if (ship.getShipTarget() != null
                && ship.getShipTarget().isAlive()
                && ship.getShipTarget().isTargetable()
                && !ship.getShipTarget().isFighter())
        {
            Vector2f aimPoint = Global.getCombatEngine().getAimPointWithLeadForAutofire(
                    ship,
                    ship.getMutableStats().getAutofireAimAccuracy().getModifiedValue(),
                    ship.getShipTarget(),
                    weapon.getProjectileSpeed()
            );
            if (isTargetLegal(ship.getShipTarget(), aimPoint))
            {
                targetShip = ship.getShipTarget();
                target = aimPoint;
                noTargetTimer = 0f;
                shouldFire = true;
                return;
            }
        }

        // 2. 搜索800范围内的敌方射弹（拦截模式）
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine != null)
        {
            for (DamagingProjectileAPI proj : engine.getProjectiles())
            {
                if (proj == null) continue;
                // 排除友方射弹
                if (proj.getOwner() == ship.getOwner()) continue;

                float dist = MathUtils.getDistance(weapon.getLocation(), proj.getLocation());
                if (dist <= TARGET_SEARCH_RANGE)
                {
                    // 锁定该射弹位置作为目标
                    target = new Vector2f(proj.getLocation());
                    targetMissile = proj instanceof MissileAPI ? (MissileAPI) proj : null;
                    noTargetTimer = 0f;
                    shouldFire = true;
                    return;
                }
            }
        }

        // 3. 没有有效目标时
        // 累积无目标时间，达到4秒后指向槽位前方作为待命状态
        noTargetTimer += amount;
        if (noTargetTimer >= NO_TARGET_DELAY)
        {
            // 指向槽位正前方（待命状态）
            target = Vector2f.add(
                    weapon.getLocation(),
                    Misc.getUnitVectorAtDegreeAngle(weapon.getSlot().computeMidArcAngle(ship)),
                    null
            );
        }
        // 始终不开火（待命状态）
        shouldFire = false;
    }
}
