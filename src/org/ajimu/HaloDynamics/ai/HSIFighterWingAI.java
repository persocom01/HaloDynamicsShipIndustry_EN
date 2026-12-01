package org.ajimu.HaloDynamics.ai;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.FighterLaunchBayAPI;
import com.fs.starfarer.api.combat.FighterWingAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipCommand;
import com.fs.starfarer.api.combat.ShipwideAIFlags;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponGroupAPI;
import com.fs.starfarer.api.loading.WingRole;
import com.fs.starfarer.api.util.IntervalUtil;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.api.util.WeightedRandomPicker;
import org.ajimu.HaloDynamics.kit.HSIAIUtils;
import org.ajimu.HaloDynamics.kit.HSIAIUtils.FormationType;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.combat.AIUtils;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.util.PIDController;

import java.util.List;
import java.util.Set;

/**
 * 自定义战机组 AI - 基于状态机的战术行为实现
 * 
 * 功能特性：
 * - 状态机控制：SEARCH → APPROACH → ATTACK → REGROUP → PATROL/RETURNING
 * - 角色支持：INTERCEPTOR, BOMBER, FIGHTER, SUPPORT
 * - Tag 支持：rapid_reform, leader_no_swarm, wingmen_no_swarm, match_leader_facing, attack_at_an_angle
 * - 编队控制：根据阵型类型保持编队飞行
 * - 母舰指令：优先响应召回指令
 */
public class HSIFighterWingAI extends HSIBaseFighterAI {
    
    /**
     * 战机组 AI 状态枚举
     */
    public enum WingState {
        /** 搜索目标状态 - 寻找并锁定敌方目标 */
        SEARCH,
        /** 接近状态 - 保持联队阵型飞向目标 */
        APPROACH,
        /** 攻击状态 - 解散编队，自由机动并倾泻火力 */
        ATTACK,
        /** 重组状态 - 脱离目标，重新集结恢复编队 */
        REGROUP,
        /** 巡逻状态 - 母舰召回或无目标时，在母舰附近巡逻 */
        PATROL,
        /** 返航状态 - 轰炸机投弹后/召回/需要维修 */
        RETURNING
    }
    
    // ==================== 核心字段 ====================
    
    /** 当前状态 */
    private WingState state = WingState.SEARCH;
    /** 之前的状态（用于状态切换时的处理） */
    private WingState previousState = null;
    
    /** 母舰（航母） */
    private ShipAPI carrier = null;
    /** 战机组 */
    private FighterWingAPI wing = null;
    /** 发射架 */
    private FighterLaunchBayAPI bay = null;
    
    /** 当前目标 */
    private CombatEntityAPI target = null;
    
    // ==================== 位置和朝向控制 ====================
    
    /** 期望位置（用于编队或机动） */
    private Vector2f expectedLocation = new Vector2f();
    /** 期望朝向 */
    private float expectedFacing = 0f;
    /** 期望速度 */
    private float expectedSpeed = 0f;
    
    // ==================== 计时器 ====================
    
    /** 状态检查周期 */
    private IntervalUtil stateCheckInterval = new IntervalUtil(0.3f, 0.5f);
    /** 目标更新周期 */
    private IntervalUtil targetUpdateInterval = new IntervalUtil(0.1f, 0.2f);
    /** 编队重组计时器 */
    private IntervalUtil regroupTimer = new IntervalUtil(1.0f, 2.0f);
    /** 攻击持续计时器 */
    private IntervalUtil attackTimer = new IntervalUtil(2.0f, 4.0f);
    
    // ==================== PID 控制器 ====================
    
    /** 位置 PID 控制器 */
    private PIDController positionController = new PIDController(2f, 2f, 4f, 0.5f);
    /** 转向 PID 控制器 */
    private PIDController facingController = new PIDController(6f, 0.5f, 2f, 0.1f);
    
    // ==================== Tag 缓存 ====================
    
    /** 是否具有 rapid_reform tag */
    private boolean hasRapidReform = false;
    /** 是否具有 leader_no_swarm tag */
    private boolean hasLeaderNoSwarm = false;
    /** 是否具有 wingmen_no_swarm tag */
    private boolean hasWingmenNoSwarm = false;
    /** 是否具有 match_leader_facing tag */
    private boolean hasMatchLeaderFacing = false;
    /** 是否具有 attack_at_an_angle tag */
    private boolean hasAttackAtAngle = false;
    
    // ==================== 配置参数 ====================
    
    /** 战机组作战范围（wing range）*/
    private float wingRange = 0f;
    /** 战机组攻击距离（attack run range）*/
    private float attackRunRange = 0f;
    
    /** 默认攻击距离阈值（当无法从战机组获取时使用）*/
    private static final float DEFAULT_ATTACK_RANGE = 800f;
    /** 巡逻距离占战机组范围的百分比 */
    private static final float PATROL_DISTANCE_RATIO = 0.1f;
    /** 攻击距离阈值（动态，从 attackRunRange 获取）*/
    private float getAttackRangeThreshold() {
        return Math.max(attackRunRange > 0 ? attackRunRange : DEFAULT_ATTACK_RANGE, DEFAULT_ATTACK_RANGE);
    }
    /** 巡逻距离限制（支援机最大距离，动态计算） */
    private float getPatrolDistanceLimit() {
        // 支援机巡逻距离为战机组范围的 10%，最低 300 菲斯特
        return Math.max(wingRange * PATROL_DISTANCE_RATIO, 300f);
    }
    
    /**
     * 检查目标是否超出战机组范围
     * 无航母时返回 false（不受距离限制）
     * @param target 目标
     * @return 是否超出范围
     */
    private boolean isTargetOutOfRange(CombatEntityAPI target) {
        // 无航母时不受距离限制
        if (carrier == null) return false;
        if (target == null) return true;
        float dist = Misc.getDistance(ship.getLocation(), target.getLocation());
        return dist > wingRange;
    }
    
    /**
     * 检查长机是否超出战机组范围（允许 10% 溢出）
     * @return 长机是否超出范围
     */
    private boolean isLeaderOutOfRange() {
        if (carrier == null) return false;
        float dist = Misc.getDistance(carrier.getLocation(), wing.getLeader().getLocation());
        return dist > wingRange * LEADER_OUT_OF_RANGE_RATIO;
    }
    /** 编队间距系数 */
    private static final float FORMATION_SPACING = 3f;
    /** 重组完成距离阈值 */
    private static final float REGROUP_DISTANCE = 200f;
    /** 长机超出范围阈值（10%）*/
    private static final float LEADER_OUT_OF_RANGE_RATIO = 1.1f;
    
    // ==================== 构造函数 ====================
    
    /**
     * 构造函数
     * @param ship 战机实例
     */
    public HSIFighterWingAI(ShipAPI ship) {
        super(ship);
        
        // 初始化战机组引用
        if (ship.getWing() != null) {
            wing = ship.getWing();
            if (wing.getSourceShip() != null) {
                carrier = wing.getSourceShip();
            }
            if (wing.getSource() != null) {
                bay = wing.getSource();
            }
            
            // 加载战机组范围参数
            wingRange = wing.getRange();
            if (wing.getSpec() != null) {
                attackRunRange = wing.getSpec().getAttackRunRange();
            }
            
            // 加载 Tag 设置
            loadWingTags();
        }
        
        // 初始化武器组
        initWeaponGroups();
    }
    
    // ==================== 初始化方法 ====================
    
    /**
     * 初始化武器组配置
     */
    private void initWeaponGroups() {
        for (WeaponGroupAPI group : ship.getWeaponGroupsCopy()) {
            group.toggleOn();
        }
    }
    
    /**
     * 加载战机组 Tag 设置
     */
    private void loadWingTags() {
        if (wing == null) return;
        
        hasRapidReform = HSIAIUtils.hasWingTag(wing, "rapid_reform");
        hasLeaderNoSwarm = HSIAIUtils.hasWingTag(wing, "leader_no_swarm");
        hasWingmenNoSwarm = HSIAIUtils.hasWingTag(wing, "wingmen_no_swarm");
        hasMatchLeaderFacing = HSIAIUtils.hasWingTag(wing, "match_leader_facing");
        hasAttackAtAngle = HSIAIUtils.hasWingTag(wing, "attack_at_an_angle");
    }
    
    // ==================== 主循环 ====================
    
    /**
     * AI 主循环
     * @param amount 时间增量（秒）
     */
    @Override
    public void advance(float amount) {
        // 暂停时跳过
        if (Global.getCombatEngine().isPaused()) return;
        
        // 无效数据检查
        if (wing == null || carrier == null) {
            state = WingState.RETURNING;
            executeReturningState();
            return;
        }
        
        // 更新计时器
        updateTimers(amount);
        
        // 1. 检查母舰召回指令（最高优先级）
        if (isPullBackOrdered()) {
            switchToState(WingState.PATROL);
        }
        
        // 2. 检查是否需要返航
        if (shouldReturn()) {
            switchToState(WingState.RETURNING);
        }
        
        // 3. 周期性的状态更新
        if (stateCheckInterval.intervalElapsed()) {
            updateState();
        }
        
        // 4. 周期性的目标更新
        if (targetUpdateInterval.intervalElapsed()) {
            updateTarget();
        }
        
        // 5. 执行当前状态的行为
        executeCurrentState();
        
        // 6. 执行机动控制
        executeManeuver();
    }
    
    /**
     * 更新所有计时器
     */
    private void updateTimers(float amount) {
        stateCheckInterval.advance(amount);
        targetUpdateInterval.advance(amount);
        regroupTimer.advance(amount);
        attackTimer.advance(amount);
    }
    
    // ==================== 状态机核心 ====================
    
    /**
     * 切换到新状态
     */
    private void switchToState(WingState newState) {
        if (state == newState) return;
        
        previousState = state;
        state = newState;
        
        // 状态切换时的初始化处理
        onStateEnter(newState);
    }
    
    /**
     * 进入新状态时的初始化处理
     */
    private void onStateEnter(WingState newState) {
        switch (newState) {
            case SEARCH:
                target = null;
                break;
            case ATTACK:
                attackTimer = new IntervalUtil(2.0f, 4.0f);
                break;
            case REGROUP:
                // 根据 rapid_reform tag 调整重组时间
                float timerMin = hasRapidReform ? 0.5f : 1.0f;
                float timerMax = hasRapidReform ? 1.0f : 2.0f;
                regroupTimer = new IntervalUtil(timerMin, timerMax);
                break;
            case RETURNING:
                if (bay != null && carrier != null) {
                    expectedLocation = bay.getLandingLocation(carrier);
                }
                break;
        }
    }
    
    /**
     * 更新状态（状态流转逻辑）
     */
    private void updateState() {
        switch (state) {
            case SEARCH:
                // 有目标则进入接近状态
                if (target != null) {
                    // 检查目标是否超出范围
                    if (isTargetOutOfRange(target)) {
                        target = null; // 放弃超出范围的目标
                    } else {
                        switchToState(WingState.APPROACH);
                    }
                } else {
                    // 无目标时，如果是支援机则保持巡逻
                    if (isSupportWing()) {
                        switchToState(WingState.PATROL);
                    }
                }
                break;
                
            case APPROACH:
                // 失去目标则返回搜索
                if (target == null) {
                    switchToState(WingState.SEARCH);
                }
                // 目标超出范围，放弃并返回搜索
                else if (isTargetOutOfRange(target)) {
                    target = null;
                    switchToState(WingState.SEARCH);
                }
                // 进入攻击距离
                else if (isInAttackRange()) {
                    switchToState(WingState.ATTACK);
                }
                break;
                
            case ATTACK:
                // 攻击持续一定时间后脱离
                if (attackTimer.intervalElapsed()) {
                    switchToState(WingState.REGROUP);
                }
                // 失去目标
                else if (target == null || !isTargetValid(target)) {
                    switchToState(WingState.REGROUP);
                }
                // 长机超出范围 10% 强制结束进攻
                else if (wing.isLeader(ship) && isLeaderOutOfRange()) {
                    switchToState(WingState.REGROUP);
                }
                // 目标超出范围（非长机可忽略，继续攻击）
                else if (!wing.isLeader(ship) && isTargetOutOfRange(target)) {
                    switchToState(WingState.REGROUP);
                }
                break;
                
            case REGROUP:
                // 重组完成
                if (hasReformed()) {
                    switchToState(WingState.SEARCH);
                }
                break;
                
            case PATROL:
                // 召回解除且有目标
                if (!isPullBackOrdered() && target != null) {
                    switchToState(WingState.SEARCH);
                }
                break;
                
            case RETURNING:
                // 接近母舰时可以重新起飞
                if (!shouldReturn() && hasReformed()) {
                    switchToState(WingState.SEARCH);
                }
                break;
        }
    }
    
    /**
     * 执行当前状态的行为
     */
    private void executeCurrentState() {
        switch (state) {
            case SEARCH:
                executeSearchState();
                break;
            case APPROACH:
                executeApproachState();
                break;
            case ATTACK:
                executeAttackState();
                break;
            case REGROUP:
                executeRegroupState();
                break;
            case PATROL:
                executePatrolState();
                break;
            case RETURNING:
                executeReturningState();
                break;
        }
    }
    
    // ==================== 状态行为实现 ====================
    
    /**
     * SEARCH 状态行为：搜索目标
     * 无航母时自由搜索目标，不受距离限制
     */
    private void executeSearchState() {
        // 如果没有目标，尝试选择新目标
        if (target == null) {
            pickTarget();
        }
        
        // 无航母时自由行动
        if (carrier == null) {
            // 自由搜索和巡逻
            if (target != null) {
                expectedLocation = new Vector2f(target.getLocation());
                expectedFacing = Misc.getAngleInDegrees(ship.getLocation(), target.getLocation());
                expectedSpeed = ship.getMaxSpeed();
            } else {
                // 无目标时在当前位置附近巡逻
                expectedLocation = new Vector2f(ship.getLocation());
                expectedFacing = ship.getFacing();
                expectedSpeed = ship.getMaxSpeed() * 0.3f;
            }
            return;
        }
        
        // 有航母时按正常逻辑行动
        // 长机负责寻找目标，僚机跟随长机
        if (wing.isLeader(ship)) {
            // 计算母舰附近的巡逻位置
            calculatePatrolPosition();
        } else {
            // 僚机跟随长机位置
            followLeaderPosition();
        }
    }
    
    /**
     * APPROACH 状态行为：接近目标，保持编队
     */
    private void executeApproachState() {
        if (target == null) return;
        
        if (wing.isLeader(ship)) {
            // 长机直接飞向目标
            expectedLocation = new Vector2f(target.getLocation());
            expectedFacing = Misc.getAngleInDegrees(ship.getLocation(), target.getLocation());
            expectedSpeed = ship.getMaxSpeed();
            
            // 检查是否需要减速进入攻击距离
            float dist = Misc.getDistance(ship.getLocation(), target.getLocation());
            if (dist < getAttackRangeThreshold() * 1.5f) {
                expectedSpeed = ship.getMaxSpeed() * 0.5f;
            }
        } else {
            // 僚机跟随长机，同时保持对目标的攻击方向
            followLeaderWithAttack();
        }
    }
    
    /**
     * ATTACK 状态行为：攻击（解散编队，自由机动）
     */
    private void executeAttackState() {
        if (target == null) return;
        
        // 根据角色类型选择攻击方式
        if (isBomberWing()) {
            executeBomberAttack();
        } else if (isInterceptorWing()) {
            executeInterceptorAttack();
        } else {
            executeFighterAttack();
        }
        
        // 处理 swarm tag 行为
        handleSwarmBehavior();
    }
    
    /**
     * REGROUP 状态行为：脱离并重新集结
     */
    private void executeRegroupState() {
        if (target != null && isTargetValid(target)) {
            // 远离目标
            Vector2f awayDir = Vector2f.sub(ship.getLocation(), target.getLocation(), null);
            awayDir = (Vector2f) awayDir.scale(1f / awayDir.length());
            expectedLocation = Vector2f.add(ship.getLocation(), 
                (Vector2f) awayDir.scale(500f), null);
            expectedFacing = Misc.getAngleInDegrees(ship.getLocation(), expectedLocation);
        } else {
            // 无目标时向母舰集结
            calculatePatrolPosition();
        }
        
        expectedSpeed = ship.getMaxSpeed();
        
        // 检查编队是否已重组
        if (wing.isLeader(ship)) {
            if (regroupTimer.intervalElapsed()) {
                // 检查所有僚机是否已就位
                if (areAllWingmenInPosition()) {
                    // 重新创建计时器以重置
                    float timerMin = hasRapidReform ? 0.5f : 1.0f;
                    float timerMax = hasRapidReform ? 1.0f : 2.0f;
                    regroupTimer = new IntervalUtil(timerMin, timerMax);
                }
            }
        }
    }
    
    /**
     * PATROL 状态行为：巡逻（召回/支援机/无航母时）
     * 无航母时自由搜索和攻击
     */
    private void executePatrolState() {
        // 无航母时自由行动，像战斗机一样
        if (carrier == null) {
            if (target != null) {
                expectedLocation = new Vector2f(target.getLocation());
                expectedFacing = Misc.getAngleInDegrees(ship.getLocation(), target.getLocation());
                expectedSpeed = ship.getMaxSpeed();
            } else {
                // 自由巡逻
                float angle = Global.getCombatEngine().getTotalElapsedTime(false) * 20f;
                Vector2f offset = Misc.getUnitVectorAtDegreeAngle(angle);
                expectedLocation = Vector2f.add(ship.getLocation(), 
                    (Vector2f) offset.scale(300f), null);
                expectedFacing = ship.getFacing();
                expectedSpeed = ship.getMaxSpeed() * 0.5f;
            }
            return;
        }
        
        // 有母舰时在母舰附近巡逻
        float distToCarrier = Misc.getDistance(ship.getLocation(), carrier.getLocation());
        
        if (distToCarrier > getPatrolDistanceLimit()) {
            // 距离过远，返回
            expectedLocation = new Vector2f(carrier.getLocation());
            expectedFacing = Misc.getAngleInDegrees(ship.getLocation(), carrier.getLocation());
        } else {
            // 在母舰周围巡逻
            float angle = Global.getCombatEngine().getTotalElapsedTime(false) * 20f + 
                (wing.getWingMembers().indexOf(ship) * 45f);
            expectedLocation = new Vector2f(carrier.getLocation());
            Vector2f offset = Misc.getUnitVectorAtDegreeAngle(angle);
            expectedLocation = Vector2f.add(expectedLocation, 
                (Vector2f) offset.scale(getPatrolDistanceLimit() * 0.5f), null);
            expectedFacing = carrier.getFacing();
        }
        
        expectedSpeed = ship.getMaxSpeed() * 0.5f;
    }
    
    /**
     * RETURNING 状态行为：返航
     * 无航母时自由行动
     */
    private void executeReturningState() {
        // 无航母时自由行动
        if (carrier == null || bay == null) {
            // 像战斗机一样自由攻击
            if (target != null) {
                expectedLocation = new Vector2f(target.getLocation());
                expectedFacing = Misc.getAngleInDegrees(ship.getLocation(), target.getLocation());
                expectedSpeed = ship.getMaxSpeed();
            } else {
                // 自由巡逻
                float angle = Global.getCombatEngine().getTotalElapsedTime(false) * 20f;
                Vector2f offset = Misc.getUnitVectorAtDegreeAngle(angle);
                expectedLocation = Vector2f.add(ship.getLocation(), 
                    (Vector2f) offset.scale(300f), null);
                expectedFacing = ship.getFacing();
                expectedSpeed = ship.getMaxSpeed() * 0.5f;
            }
            return;
        }
        
        // 有母舰时飞向降落位置
        expectedLocation = bay.getLandingLocation(carrier);
        expectedFacing = Misc.getAngleInDegrees(ship.getLocation(), expectedLocation);
        expectedSpeed = ship.getMaxSpeed();
        
        // 检查是否到达降落位置
        float dist = Misc.getDistance(ship.getLocation(), expectedLocation);
        if (dist < 50f && !ship.isLanding()) {
            ship.beginLandingAnimation(carrier);
        }
        
        // 尝试降落
        if (ship.isLanding() && ship.isFinishedLanding()) {
            bay.land(ship);
        }
    }
    
    // ==================== 角色特定行为 ====================
    
    /**
     * 执行轰炸机攻击行为
     */
    private void executeBomberAttack() {
        if (target == null) return;
        
        // 轰炸机保持一定距离，接近后投射武器
        float dist = Misc.getDistance(ship.getLocation(), target.getLocation());
        float attackRunRange = wing.getSpec().getAttackRunRange();
        
        if (dist > attackRunRange) {
            // 距离过远，继续接近
            expectedLocation = new Vector2f(target.getLocation());
            expectedFacing = Misc.getAngleInDegrees(ship.getLocation(), target.getLocation());
            expectedSpeed = ship.getMaxSpeed();
        } else {
            // 进入投弹距离，执行攻击航线
            executeAttackRun(target);
        }
    }
    
    /**
     * 执行拦截机攻击行为
     */
    private void executeInterceptorAttack() {
        if (target == null) return;
        
        // 拦截机快速接近并攻击
        float dist = Misc.getDistance(ship.getLocation(), target.getLocation());
        
        if (dist > getAttackRangeThreshold()) {
            expectedLocation = new Vector2f(target.getLocation());
            expectedFacing = Misc.getAngleInDegrees(ship.getLocation(), target.getLocation());
            expectedSpeed = ship.getMaxSpeed();
        } else {
            // 执行快速攻击后脱离
            executeAttackRun(target);
        }
    }
    
    /**
     * 执行战斗机攻击行为
     */
    private void executeFighterAttack() {
        if (target == null) return;
        
        float dist = Misc.getDistance(ship.getLocation(), target.getLocation());
        
        if (hasAttackAtAngle && target instanceof ShipAPI) {
            // 使用侧舷攻击
            float attackAngle = HSIAIUtils.calculateAttackAngle(ship, (ShipAPI) target, 60f);
            Vector2f targetLoc = target.getLocation();
            Vector2f offset = Misc.getUnitVectorAtDegreeAngle(attackAngle);
            expectedLocation = Vector2f.add(targetLoc, 
                (Vector2f) offset.scale(getAttackRangeThreshold()), null);
        } else {
            // 环绕攻击
            if (dist > getAttackRangeThreshold()) {
                expectedLocation = new Vector2f(target.getLocation());
            } else {
                // 环绕目标
                float angle = Global.getCombatEngine().getTotalElapsedTime(false) * 30f;
                Vector2f offset = Misc.getUnitVectorAtDegreeAngle(angle);
                expectedLocation = Vector2f.add(target.getLocation(), 
                    (Vector2f) offset.scale(getAttackRangeThreshold() * 0.8f), null);
            }
        }
        
        expectedFacing = Misc.getAngleInDegrees(ship.getLocation(), target.getLocation());
        expectedSpeed = ship.getMaxSpeed();
    }
    
    /**
     * 处理蜂群行为（swarm tag）
     */
    private void handleSwarmBehavior() {
        boolean isLeader = wing.isLeader(ship);
        
        // leader_no_swarm: 长机不蜂群
        if (isLeader && hasLeaderNoSwarm) {
            // 长机拉开距离
            float angle = MathUtils.getRandom().nextFloat() > 0.5f ? 60f : -60f;
            Vector2f offset = Misc.getUnitVectorAtDegreeAngle(
                Misc.getAngleInDegrees(ship.getLocation(), target.getLocation()) + angle);
            expectedLocation = Vector2f.add(target.getLocation(), 
                (Vector2f) offset.scale(getAttackRangeThreshold() * 1.2f), null);
        }
        // wingmen_no_swarm: 僚机不蜂群
        else if (!isLeader && hasWingmenNoSwarm) {
            // 僚机保持距离
            followLeaderWithAttack();
        }
    }
    
    // ==================== 目标选择 ====================
    
    /**
     * 更新目标
     */
    private void updateTarget() {
        // 检查当前目标是否有效
        if (target != null && !isTargetValid(target)) {
            target = null;
        }
        
        // 僚机从长机获取目标
        if (!wing.isLeader(ship) && target == null) {
            Object maneuverTarget = wing.getLeader().getShipAI().getAIFlags()
                .getCustom(ShipwideAIFlags.AIFlags.MANEUVER_TARGET);
            if (maneuverTarget instanceof CombatEntityAPI) {
                target = (CombatEntityAPI) maneuverTarget;
            }
        }
    }
    
    /**
     * 选择目标（根据角色类型）
     * 无航母时像战斗机一样自由选择目标
     */
    private void pickTarget() {
        float range = wing.getRange();
        
        // 无航母时像战斗机一样自由选择目标
        if (carrier == null) {
            target = pickFighterTarget(null, 10000f);
            return;
        }
        
        // 根据角色选择目标
        switch (wing.getRole()) {
            case INTERCEPTOR:
                target = pickInterceptorTarget(carrier, range);
                break;
            case BOMBER:
                target = pickBomberTarget(carrier, range);
                break;
            case SUPPORT:
                target = pickSupportTarget(carrier);
                break;
            default: // FIGHTER, ASSAULT
                target = pickFighterTarget(carrier, range);
        }
        
        // 设置 AI 标志
        if (target != null) {
            flags.setFlag(ShipwideAIFlags.AIFlags.MANEUVER_TARGET, 1f, target);
        }
    }
    
    /**
     * 选择拦截机目标（优先敌方战机）
     */
    private CombatEntityAPI pickInterceptorTarget(ShipAPI carrier, float range) {
        WeightedRandomPicker<CombatEntityAPI> picker = new WeightedRandomPicker<>();
        
        // 优先选择敌方战机
        for (ShipAPI enemy : AIUtils.getNearbyEnemies(ship, range)) {
            if (!enemy.isFighter()) continue;
            if (enemy.getWing() != null && enemy.getWing().getLeader() != enemy) continue;
            
            float score = 10f - enemy.getHullSize().ordinal();
            
            // 轰炸机更高优先级
            if (enemy.getWing() != null && enemy.getWing().getRole() == WingRole.BOMBER) {
                score *= 1.5f;
            }
            
            picker.add(enemy, score);
        }
        
        // 如果没有战机，选择其他目标
        if (picker.isEmpty()) {
            for (ShipAPI enemy : AIUtils.getNearbyEnemies(ship, range)) {
                if (enemy.isFighter()) continue;
                picker.add(enemy, 10f - enemy.getHullSize().ordinal());
            }
        }
        
        return picker.isEmpty() ? null : picker.pick();
    }
    
    /**
     * 选择轰炸机目标（优先舰船）
     */
    private CombatEntityAPI pickBomberTarget(ShipAPI carrier, float range) {
        WeightedRandomPicker<CombatEntityAPI> picker = new WeightedRandomPicker<>();
        
        // 优先选择舰船（按尺寸从小到大）
        for (ShipAPI enemy : AIUtils.getNearbyEnemies(ship, range)) {
            if (enemy.isFighter()) continue;
            
            float score = enemy.getHullSize().ordinal() + 1f;
            picker.add(enemy, score);
        }
        
        return picker.isEmpty() ? null : picker.pick();
    }
    
    /**
     * 选择支援机目标（优先航母）
     * 支援机优先在航母附近待命护航
     */
    private CombatEntityAPI pickSupportTarget(ShipAPI carrier) {
        // 支援机优先在航母附近待命
        if (carrier != null) {
            return carrier;
        }
        return null;
    }
    
    /**
     * 选择战斗机目标（通用）
     */
    private CombatEntityAPI pickFighterTarget(ShipAPI carrier, float range) {
        WeightedRandomPicker<CombatEntityAPI> picker = new WeightedRandomPicker<>();
        
        for (ShipAPI enemy : AIUtils.getNearbyEnemies(ship, range)) {
            float score = 10f - enemy.getHullSize().ordinal();
            picker.add(enemy, score);
        }
        
        return picker.isEmpty() ? null : picker.pick();
    }
    
    // ==================== 位置计算 ====================
    
    /**
     * 计算巡逻位置
     */
    private void calculatePatrolPosition() {
        if (carrier == null) return;
        
        expectedLocation = new Vector2f(carrier.getLocation());
        expectedFacing = carrier.getFacing();
        
        // 根据成员索引计算偏移
        int memberIndex = wing.getWingMembers().indexOf(ship);
        float angleOffset = 30f + 120f * (memberIndex / (float) wing.getWingMembers().size());
        
        Vector2f offset = Misc.getUnitVectorAtDegreeAngle(
            Misc.normalizeAngle(carrier.getFacing() + angleOffset));
        float distance = carrier.getCollisionRadius() + 50f + memberIndex * 40f;
        
        expectedLocation = Vector2f.add(expectedLocation, 
            (Vector2f) offset.scale(distance), null);
        
        expectedSpeed = ship.getMaxSpeed() * 0.5f;
    }
    
    /**
     * 跟随长机位置
     */
    private void followLeaderPosition() {
        ShipAPI leader = wing.getLeader();
        if (leader == null) {
            calculatePatrolPosition();
            return;
        }
        
        // 获取编队位置
        int memberIndex = wing.getWingMembers().indexOf(ship);
        FormationType formation = HSIAIUtils.getFormationType(wing);
        
        expectedLocation = HSIAIUtils.getFormationOffset(leader, memberIndex, 
            formation, FORMATION_SPACING);
        
        // match_leader_facing: 保持与长机相同朝向
        if (hasMatchLeaderFacing) {
            expectedFacing = leader.getFacing();
        } else {
            expectedFacing = Misc.getAngleInDegrees(ship.getLocation(), leader.getLocation());
        }
        
        expectedSpeed = ship.getMaxSpeed();
    }
    
    /**
     * 跟随长机同时保持攻击方向
     */
    private void followLeaderWithAttack() {
        if (target == null) {
            followLeaderPosition();
            return;
        }
        
        ShipAPI leader = wing.getLeader();
        if (leader == null) {
            followLeaderPosition();
            return;
        }
        
        // 僚机位置跟随长机，但朝向指向目标
        int memberIndex = wing.getWingMembers().indexOf(ship);
        FormationType formation = HSIAIUtils.getFormationType(wing);
        
        expectedLocation = HSIAIUtils.getFormationOffset(leader, memberIndex, 
            formation, FORMATION_SPACING);
        
        expectedFacing = Misc.getAngleInDegrees(ship.getLocation(), target.getLocation());
        expectedSpeed = ship.getMaxSpeed();
    }
    
    /**
     * 执行攻击航线
     */
    private void executeAttackRun(CombatEntityAPI target) {
        if (target == null) return;
        
        // 简单攻击航线：飞向目标后绕行
        float dist = Misc.getDistance(ship.getLocation(), target.getLocation());
        
        if (dist > getAttackRangeThreshold() * 0.5f) {
            expectedLocation = new Vector2f(target.getLocation());
            expectedFacing = Misc.getAngleInDegrees(ship.getLocation(), target.getLocation());
            expectedSpeed = ship.getMaxSpeed();
        } else {
            // 已到达攻击位置，绕行
            float angle = Global.getCombatEngine().getTotalElapsedTime(false) * 45f;
            Vector2f offset = Misc.getUnitVectorAtDegreeAngle(angle);
            expectedLocation = Vector2f.add(target.getLocation(), 
                (Vector2f) offset.scale(getAttackRangeThreshold() * 0.6f), null);
            expectedFacing = Misc.getAngleInDegrees(ship.getLocation(), target.getLocation());
            expectedSpeed = ship.getMaxSpeed() * 0.7f;
            
            // 开火
            fireWeapons();
        }
    }
    
    // ==================== 机动控制 ====================
    
    /**
     * 执行机动
     */
    private void executeManeuver() {
        // 使用 PID 控制器平滑移动
        positionController.move(expectedLocation, ship);
        facingController.rotate(expectedFacing, ship);
        
        // 推进控制
        float dist = Misc.getDistance(ship.getLocation(), expectedLocation);
        if (dist > 50f) {
            ship.giveCommand(ShipCommand.ACCELERATE, null, 0);
        }
        
        // 启用引擎视觉效果
        ship.getEngineController().forceShowAccelerating();
    }
    
    /**
     * 开火武器
     */
    private void fireWeapons() {
        if (target == null) return;
        
        // 遍历所有武器组，尝试开火
        List<WeaponGroupAPI> weaponGroups = ship.getWeaponGroupsCopy();
        int groupIndex = 0;
        for (WeaponGroupAPI group : weaponGroups) {
            // 尝试开火，游戏会自动检查武器是否可用
            ship.giveCommand(ShipCommand.FIRE, target.getLocation(), groupIndex);
            groupIndex++;
        }
    }
    
    // ==================== 判断方法 ====================
    
    /**
     * 检查是否母舰召回
     */
    private boolean isPullBackOrdered() {
        return carrier != null && carrier.isPullBackFighters();
    }
    
    /**
     * 检查是否应该返航
     * 无航母时永远不返回
     */
    private boolean shouldReturn() {
        // 无航母时自由战斗，不返航
        if (carrier == null) return false;
        return HSIAIUtils.needsReturnToCarrier(ship);
    }
    
    /**
     * 检查是否在攻击距离内
     */
    private boolean isInAttackRange() {
        if (target == null) return false;
        
        float dist = Misc.getDistance(ship.getLocation(), target.getLocation());
        
        // 获取武器最大射程
        float maxRange = 0f;
        for (WeaponAPI weapon : ship.getUsableWeapons()) {
            if (!weapon.isDecorative() && weapon.getRange() > maxRange) {
                maxRange = weapon.getRange();
            }
        }
        
        return dist < Math.min(maxRange * 1.2f, getAttackRangeThreshold() * 1.5f);
    }
    
    /**
     * 检查目标是否有效
     */
    private boolean isTargetValid(CombatEntityAPI target) {
        if (target == null) return false;
        
        if (target instanceof ShipAPI) {
            ShipAPI ship = (ShipAPI) target;
            return ship.isAlive() && !ship.isHulk() && 
                Global.getCombatEngine().isEntityInPlay(target);
        }
        
        return Global.getCombatEngine().isEntityInPlay(target) && !target.isExpired();
    }
    
    /**
     * 检查编队是否已重组
     */
    private boolean hasReformed() {
        if (wing.isLeader(ship)) {
            return regroupTimer.intervalElapsed();
        }
        
        // 检查僚机是否已回到长机附近
        ShipAPI leader = wing.getLeader();
        if (leader == null) return true;
        
        float dist = Misc.getDistance(ship.getLocation(), leader.getLocation());
        return dist < REGROUP_DISTANCE * 2f;
    }
    
    /**
     * 检查所有僚机是否就位
     */
    private boolean areAllWingmenInPosition() {
        ShipAPI leader = wing.getLeader();
        if (leader == null) return true;
        
        for (ShipAPI member : wing.getWingMembers()) {
            if (member == ship) continue;
            
            float dist = Misc.getDistance(member.getLocation(), leader.getLocation());
            if (dist > REGROUP_DISTANCE * 2f) {
                return false;
            }
        }
        
        return true;
    }
    
    /**
     * 是否为支援机
     */
    private boolean isSupportWing() {
        return wing != null && wing.getRole() == WingRole.SUPPORT;
    }
    
    /**
     * 是否为轰炸机
     */
    private boolean isBomberWing() {
        return wing != null && wing.getRole() == WingRole.BOMBER;
    }
    
    /**
     * 是否为拦截机
     */
    private boolean isInterceptorWing() {
        return wing != null && wing.getRole() == WingRole.INTERCEPTOR;
    }
    
    // ==================== 接口实现 ====================
    
    /**
     * 强制情况重新评估
     */
    @Override
    public void forceCircumstanceEvaluation() {
        target = null;
        state = WingState.SEARCH;
    }
    
    /**
     * 是否需要维修
     */
    @Override
    public boolean needsRefit() {
        return shouldReturn();
    }
}
