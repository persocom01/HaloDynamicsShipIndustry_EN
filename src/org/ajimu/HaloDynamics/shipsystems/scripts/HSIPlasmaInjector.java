package org.ajimu.HaloDynamics.shipsystems.scripts;

import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.impl.combat.BaseShipSystemScript;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.kit.HSIAIUtils;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.VectorUtils;
import org.lazywizard.lazylib.combat.AIUtils;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.util.PIDController;

public class HSIPlasmaInjector extends BaseShipSystemScript
{
    protected static final float SPEED = 300f;
    protected static final float ACC = 200f;
    protected static final float TURN = 90f;

    private final PIDController controller = new PIDController(2f, 1.5f, 1.5f, 2f);
    private ShipAPI ship = null;
    private ShipAPI target = null;
    private ShipAPI carrier = null;

    @Override
    public void apply(MutableShipStatsAPI stats, String id, State state, float effectLevel)
    {
        if (stats.getEntity() instanceof ShipAPI)
        {
            this.ship = (ShipAPI) stats.getEntity();
        }
        else
        {
            return;
        }

        // 获取母舰引用（如果是战机）
        if (carrier == null)
        {
            if (ship.getWing() != null && ship.getWing().getSourceShip() != null)
            {
                carrier = ship.getWing().getSourceShip();
            }
        }

        // 母舰召回时阻止系统使用
        if (carrier != null && carrier.isPullBackFighters())
        {
            ship.blockCommandForOneFrame(ShipCommand.USE_SYSTEM);
            return;
        }

        // 获取/更新目标
        acquireTarget();

        if (target == null) return;

        float dist = Misc.getDistance(ship.getLocation(), target.getLocation());
        if (dist > 5000f) return;

        // 计算预瞄点
        float speedForAim = Math.max(ship.getVelocity().length(), ship.getMaxSpeed() * 0.8f);
        Vector2f AP = HSIAIUtils.getAimPoint(ship.getLocation(), target, speedForAim);

        // PID 控制：移动和转向
        controller.move(AP, ship);
        controller.rotate(VectorUtils.getAngle(ship.getLocation(), AP), ship);

        if (effectLevel > 0)
        {
            // 系统激活：施加加速/转向加成
            stats.getMaxSpeed().modifyFlat(id, SPEED);
            stats.getAcceleration().modifyFlat(id, ACC * effectLevel);
            stats.getMaxTurnRate().modifyFlat(id, TURN);
            stats.getTurnAcceleration().modifyFlat(id, TURN);

            // 弹药耗尽则放弃攻击
            if (!hasUsableWeapons()) return;

            // 开火条件：速度方向对准预瞄点 + 足够速度 + 射程内
            boolean aligned = Math.abs(MathUtils.getShortestRotation(
                VectorUtils.getFacing(ship.getVelocity()),
                VectorUtils.getAngle(ship.getLocation(), AP)
            )) <= 3f;

            float speedRatio = ship.getVelocity().length() / ship.getMaxSpeed();
            boolean atSpeed = speedRatio >= 0.6f;
            boolean inRange = dist <= 4000f;

            if (aligned && atSpeed && inRange)
            {
                for (WeaponAPI weapon : ship.getAllWeapons())
                {
                    if (!weapon.isDecorative())
                    {
                        weapon.setForceFireOneFrame(true);
                    }
                }
            }
        }
        else
        {
            // 系统空闲时自动激活（进入攻击航向且距离合适）
            if (state == State.IDLE && isInAttackRun(dist))
            {
                ship.useSystem();
            }
        }
    }

    @Override
    public void unapply(MutableShipStatsAPI stats, String id)
    {
        if (stats.getEntity() instanceof ShipAPI)
        {
            this.ship = (ShipAPI) stats.getEntity();
        }
        else
        {
            return;
        }
        target = null;
        stats.getMaxSpeed().unmodify(id);
        stats.getAcceleration().unmodify(id);
        stats.getTurnAcceleration().unmodify(id);
        stats.getMaxTurnRate().unmodify(id);
    }

    /**
     * 获取目标（母舰目标或最近敌人）
     */
    private void acquireTarget()
    {
        if (target != null && target.isAlive()) return;

        target = null;

        if (carrier != null)
        {
            if (carrier.getAIFlags() != null)
            {
                if (carrier.getAIFlags().hasFlag(ShipwideAIFlags.AIFlags.CARRIER_FIGHTER_TARGET))
                {
                    target = (ShipAPI) carrier.getAIFlags().getCustom(ShipwideAIFlags.AIFlags.CARRIER_FIGHTER_TARGET);
                }
            }
            if (target == null)
            {
                target = carrier.getShipTarget();
            }
        }

        if (target == null)
        {
            target = AIUtils.getNearestEnemy(ship);
        }
    }

    /**
     * 检查是否有可用的武器
     * @return true 表示还有可用武器
     */
    private boolean hasUsableWeapons()
    {
        for (WeaponAPI weapon : ship.getAllWeapons())
        {
            if (!weapon.isDecorative())
            {
                // 非弹药武器（能量/光束）总是可用，弹药武器需有剩余弹药
                if (!weapon.usesAmmo() || weapon.getAmmo() > 0)
                {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 判断是否处于攻击航向
     * @param dist 到目标的距离
     * @return true 表示正在朝向目标冲刺
     */
    private boolean isInAttackRun(float dist)
    {
        if (target == null) return false;

        if (dist > 4500f) return false;

        float angleToTarget = VectorUtils.getAngle(ship.getLocation(), target.getLocation());
        float velAngle = VectorUtils.getFacing(ship.getVelocity());
        float diff = Math.abs(MathUtils.getShortestRotation(velAngle, angleToTarget));

        return diff <= 45f;
    }
}
