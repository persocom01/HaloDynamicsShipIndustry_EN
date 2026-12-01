package org.ajimu.HaloDynamics.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.util.Misc;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;
import java.util.List;

/**
 * 鬼手船插
 * 
 * 每2秒一次，在900su内执行以下动作之一：
 * - 对导弹施加远离自身的推力，持续1秒
 * - 控制炸弹（地雷），并将其推回，1秒结束时引爆炸弹
 * - 熄火并移动一架战机远离自身
 * 
 * AI逻辑：寻找附近威胁最大（伤害最高）的目标，并自行选择使用的模式
 */
public class HSIGhostHand extends BaseHullMod
{
    /** 触发间隔，单位：秒 */
    public static final float INTERVAL = 2f;
    
    /** 作用范围，单位：su */
    public static final float RANGE = 900f;
    
    /** 每次动作持续时间，单位：秒 */
    public static final float DURATION = 1f;


    /** 战机jitter颜色 - 亮紫色，透明度175 */
    private static final Color FIGHTER_JITTER_COLOR = new Color(255, 100, 255, 175);

    /**
     * 炸弹类型列表
     * 使用weapon spec的typeString来判断是否为炸弹
     */
    private static final String[] BOMB_TYPES = {
        "BOMB",
        "BOMB_WITH_SLOW",
        "PHASE_MINE",
        "PHASE_CHARGE",
        "NO_AI"
    };

    /**
     * 鬼手模式枚举
     * - MISSILE: 导弹模式 - 向远离本舰的方向推导弹
     * - BOMB: 炸弹模式 - 推回并在结束时引爆炸弹
     * - FIGHTER: 战机模式 - 熄火并移动战机远离本舰
     */
    public static enum Mode
    {
        MISSILE,
        BOMB,
        FIGHTER
    }

    /**
     * 鬼手数据类
     * 
     * 每个安装了此船插的舰船都会创建一个实例，用于维护该舰船的鬼手状态
     * 由于BaseHullMod是单例，不能在其中直接存储舰船相关的数据，
     * 因此使用AdvanceableListener在每艘船上维护独立状态
     */
    public static class GhostHandData implements AdvanceableListener
    {
        /** 所属舰船 */
        private final ShipAPI ship;
        
        /** 距离上次触发经过的时间 */
        private float elapsed = 0f;
        
        /** 当前动作已持续的时间 */
        private float actionTime = 0f;
        
        /** 当前执行的模式 */
        private Mode currentMode = null;
        
        /** 当前选中的目标 */
        private CombatEntityAPI target = null;
        
        /** 是否正在执行动作 */
        private boolean isActive = false;

        /** 左手动画 */
        private WeaponAPI LA = null;
        
        /** 左手初始角度（归位用） */
        private float LA_baseAngle = 0f;
        
        /** 左手是否正在归位 */
        private boolean LA_returning = false;
        
        /** 归位进度 */
        private float LA_returnProgress = 0f;

        /**
         * 构造函数
         * @param ship 所属舰船
         */
        public GhostHandData(ShipAPI ship)
        {
            this.ship = ship;
            for(WeaponAPI weapon:ship.getAllWeapons()){
                if(weapon.getSpec().getWeaponId().equals("HSI_Sorcerer_LA")){
                    LA = weapon;
                    LA_baseAngle = weapon.getCurrAngle();
                }
            }
        }

        /**
         * 每帧回调
         * @param amount 距离上一帧的时间增量
         */
        @Override
        public void advance(float amount)
        {
            // 检查舰船是否有效
            if (ship == null || !ship.isAlive())
            {
                return;
            }

            // 如果正在执行动作
            if (isActive)
            {
                actionTime += amount;
                
                // 动作结束时的处理
                if (actionTime >= DURATION)
                {
                    // 如果是炸弹模式，在结束时引爆炸弹
                    if (currentMode == Mode.BOMB && target instanceof MissileAPI)
                    {
                        MissileAPI bomb = (MissileAPI) target;
                        if (Global.getCombatEngine().isEntityInPlay(bomb))
                        {
                            bomb.explode();
                        }
                    }
                    
                    // 重置状态（jitter会自动消失，无需手动清除）
                    isActive = false;
                    target = null;
                    currentMode = null;
                    
                    // 开始归位
                    LA_returning = true;
                    LA_returnProgress = 0f;
                }
                else
                {
                    // 继续执行效果
                    applyEffect();
                }

                // 左手动画：0-0.3s快速左摆到-22.5度，0.3-1s快速右挥到+22.5度
                float LA_angle = LA_baseAngle;
                if (actionTime <= 0.3f)
                {
                    // 前0.3秒：从0度快速转到-22.5度（最左侧）
                    float level = actionTime / 0.3f;
                    LA_angle -= level * 22.5f;
                }
                else
                {
                    // 0.3-1秒：从-22.5度快速转到+22.5度
                    float level = (actionTime - 0.3f) / 0.7f;
                    LA_angle += (level * 45f) - 22.5f;
                }
                LA.setCurrAngle(LA_angle);
                return;
            }
            else
            {
                // 归位逻辑：效果结束后以较慢的速度归位
                if (LA_returning)
                {
                    LA_returnProgress += amount * 0.5f; // 归位速度
                    if (LA_returnProgress >= 1f)
                    {
                        LA_returning = false;
                        LA_returnProgress = 0f;
                        LA.setCurrAngle(LA_baseAngle);
                    }
                    else
                    {
                        // 插值归位
                        float currentAngle = LA.getCurrAngle();
                        float targetAngle = LA_baseAngle;
                        LA.setCurrAngle(currentAngle + (targetAngle - currentAngle) * LA_returnProgress);
                    }
                }
            }

            // 没有正在执行动作时，计时器累加
            elapsed += amount;
            
            // 达到触发间隔，尝试选择目标并执行动作
            // 如果没有找到合适的目标，保留当前计时器值，下次继续尝试
            if (elapsed >= INTERVAL)
            {
                selectTargetAndAct();
                // 如果成功选择到目标，重置计时器
                // 如果没找到目标，elapsed保持不变，继续等待
                if (isActive)
                {
                    elapsed = 0f;
                }
            }
        }

        /**
         * 判断导弹是否为炸弹类型
         * @param missile 导弹
         * @return 是否为炸弹
         */
        private boolean isBomb(MissileAPI missile)
        {
            String typeString = missile.getSpec().getTypeString();
            for (String bombType : BOMB_TYPES)
            {
                if (typeString.equals(bombType))
                {
                    return true;
                }
            }
            return false;
        }

        /**
         * 选择目标并执行动作
         * 
         * 1. 寻找范围内威胁最大的目标
         * 2. 根据目标类型选择合适的模式
         * 3. 开始执行动作
         */
        private void selectTargetAndAct()
        {
            // 寻找威胁最大的目标
            CombatEntityAPI bestTarget = findHighestThreatTarget();
            if (bestTarget == null)
            {
                return;
            }

            target = bestTarget;

            // 根据目标类型选择模式
            if (bestTarget instanceof MissileAPI)
            {
                MissileAPI missile = (MissileAPI) bestTarget;
                // 使用spec的typeString来判断是否为炸弹
                if (isBomb(missile))
                {
                    currentMode = Mode.BOMB;
                }
                else
                {
                    // 普通导弹使用MISSILE模式
                    currentMode = Mode.MISSILE;
                }
            }
            else if (bestTarget instanceof ShipAPI)
            {
                ShipAPI targetShip = (ShipAPI) bestTarget;
                // 必须是战机且有编队
                if (targetShip.isFighter())
                {
                    currentMode = Mode.FIGHTER;
                }
                else
                {
                    return;
                }
            }
            else
            {
                return;
            }

            // 开始执行动作
            isActive = true;
            actionTime = 0f;
        }

        /**
         * 寻找威胁最大的目标
         * 
         * 遍历范围内所有敌方导弹和战机，计算威胁值并返回最高者
         * 威胁计算：导弹伤害 * 2（如果是炸弹），战机固定50
         * 
         * @return 威胁最大的目标，如果没有则返回null
         */
        private CombatEntityAPI findHighestThreatTarget()
        {
            float bestThreat = 0f;
            CombatEntityAPI bestTarget = null;

            // 遍历所有导弹
            List<MissileAPI> missiles = Global.getCombatEngine().getMissiles();
            for (MissileAPI missile : missiles)
            {
                // 距离检查
                float dist = Misc.getDistance(ship.getLocation(), missile.getLocation());
                if (dist > RANGE) continue;

                // 友军和NPC导弹不计入目标
                if (missile.getOwner() == ship.getOwner() || missile.getOwner() == 100) continue;

                // 计算威胁值
                float threat = calculateThreat(missile);
                if (threat > bestThreat)
                {
                    bestThreat = threat;
                    bestTarget = missile;
                }
            }

            // 遍历所有舰船，寻找战机
            List<ShipAPI> ships = Global.getCombatEngine().getShips();
            for (ShipAPI shipEntity : ships)
            {
                // 距离检查
                float dist = Misc.getDistance(ship.getLocation(), shipEntity.getLocation());
                if (dist > RANGE) continue;

                // 友军不计入目标
                if (shipEntity.getOwner() == ship.getOwner() || shipEntity.getOwner() == 100) continue;

                // 必须是战机且有编队
                if (!shipEntity.isFighter() || shipEntity.getWing() == null) continue;

                // 计算威胁值
                float threat = calculateThreat(shipEntity);
                if (threat > bestThreat)
                {
                    bestThreat = threat;
                    bestTarget = shipEntity;
                }
            }

            return bestTarget;
        }

        /**
         * 计算实体威胁值
         * 
         * 导弹：伤害值，炸弹翻倍
         * 战机：固定50
         * 
         * @param entity 目标实体
         * @return 威胁值
         */
        private float calculateThreat(CombatEntityAPI entity)
        {
            if (entity instanceof MissileAPI)
            {
                MissileAPI missile = (MissileAPI) entity;
                if (isBomb(missile))
                {
                    // 炸弹威胁翻倍
                    return missile.getDamageAmount() * 2f;
                }
                return missile.getDamageAmount();
            }

            if (entity instanceof ShipAPI)
            {
                ShipAPI shipEntity = (ShipAPI) entity;
                if (shipEntity.isFighter())
                {
                    // 战机固定威胁值
                    return 50f;
                }
            }

            return 0f;
        }

        /**
         * 根据当前模式应用效果
         */
        private void applyEffect()
        {
            // 检查目标是否仍然有效
            if (target == null || !Global.getCombatEngine().isEntityInPlay(target))
            {
                isActive = false;
                return;
            }

            // 根据模式执行对应效果
            switch (currentMode)
            {
                case MISSILE:
                    applyMissileEffect();
                    break;
                case BOMB:
                    applyBombEffect();
                    break;
                case FIGHTER:
                    applyFighterEffect();
                    break;
            }
        }

        /**
         * 导弹模式效果
         * 
         * 对导弹施加远离本舰方向的推力，使其偏离并远离本舰
         * 推力强度随时间衰减
         */
        private void applyMissileEffect()
        {
            if (!(target instanceof MissileAPI)) return;
            MissileAPI missile = (MissileAPI) target;

            // 计算导弹到本舰的方向向量（awayDir指向远离本舰的方向）
            Vector2f awayDir = Vector2f.sub(missile.getLocation(), ship.getLocation(), null);
            awayDir = (Vector2f) awayDir.normalise();

            // 获取当前速度
            Vector2f velocity = missile.getVelocity();
            float speed = velocity.length();
            if (speed < 1f) return;

            // 推力强度随时间衰减
            float pushStrength = 200f * (1f - actionTime / DURATION);
            Vector2f push = (Vector2f) awayDir.scale(pushStrength);

            // 应用推力到原速度
            Vector2f newVel = Vector2f.add(velocity, push, null);
            newVel = (Vector2f) newVel.normalise();
            newVel = (Vector2f) newVel.scale(speed);
            missile.getVelocity().set(newVel);
        }

        /**
         * 炸弹模式效果
         * 
         * 将炸弹推回本舰相反方向
         * （引爆炸弹在advance方法的结束时处理）
         */
        private void applyBombEffect()
        {
            if (!(target instanceof MissileAPI)) return;
            MissileAPI bomb = (MissileAPI) target;

            // 计算推回方向（远离本舰）
            Vector2f pushDir = Vector2f.sub(bomb.getLocation(), ship.getLocation(), null);
            pushDir = (Vector2f) pushDir.normalise();
            pushDir = (Vector2f) pushDir.scale(300f);

            Vector2f currentVel = bomb.getVelocity();
            Vector2f newVel = Vector2f.add(currentVel, pushDir, null);
            bomb.getVelocity().set(newVel);
        }

        /**
         * 战机模式效果
         * 
         * 熄火并使用设置速度的方法移动战机远离本舰，同时添加jitter效果
         */
        private void applyFighterEffect()
        {
            if (!(target instanceof ShipAPI fighter)) return;

            // 计算远离本舰的方向
            Vector2f retreatDir = Vector2f.sub(fighter.getLocation(), ship.getLocation(), null);
            retreatDir = (Vector2f) retreatDir.normalise();

            // 熄火
            fighter.getEngineController().forceFlameout();
            
            // 添加jitterUnder效果 - 亮紫色，透明度175，带渐入渐出
            // 计算渐变因子：开始和结束时淡入淡出
            float fadeFactor = 1f;
            if (actionTime < 0.2f)
            {
                // 前0.2秒渐入
                fadeFactor = actionTime / 0.2f;
            }
            else if (actionTime > DURATION - 0.2f)
            {
                // 后0.2秒渐出
                fadeFactor = (DURATION - actionTime) / 0.2f;
            }
            
            // 创建渐变后的颜色
            Color adjustedColor = new Color(
                FIGHTER_JITTER_COLOR.getRed(),
                FIGHTER_JITTER_COLOR.getGreen(),
                FIGHTER_JITTER_COLOR.getBlue(),
                (int)(FIGHTER_JITTER_COLOR.getAlpha() * fadeFactor)
            );
            
            fighter.setJitterUnder(this, adjustedColor, fadeFactor, 3, 0f, 15f);
            
            // 设置速度为远离本舰的方向
            float speed = fighter.getMaxSpeed() * 0.8f*(0.5f+0.5f*fadeFactor);
            Vector2f velocity = (Vector2f) retreatDir.scale(speed);
            fighter.getVelocity().set(velocity);
        }
    }

    /**
     * 船插应用后回调
     * 
     * 为每艘安装了此船插的舰船添加一个GhostHandData实例
     * 用于维护该舰船的鬼手状态
     * 
     * @param ship 安装了此船插的舰船
     * @param id 船插ID
     */
    @Override
    public void applyEffectsAfterShipCreation(ShipAPI ship, String id)
    {
        GhostHandData data = new GhostHandData(ship);
        ship.addListener(data);
    }

    /**
     * 获取描述参数
     * 
     * @param index 参数索引
     * @param hullSize 舰船大小
     * @return 描述文本
     */
    @Override
    public String getDescriptionParam(int index, ShipAPI.HullSize hullSize)
    {
        if (index == 0) return (int)RANGE + "";
        return null;
    }
}
