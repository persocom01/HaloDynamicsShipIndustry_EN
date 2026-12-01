package org.ajimu.HaloDynamics.ai;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import org.ajimu.HaloDynamics.kit.AjimusUtils;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.combat.AIUtils;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.util.PIDController;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CollisionClass;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.GuidedMissileAI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.ShipAIConfig;
import com.fs.starfarer.api.combat.ShipAIPlugin;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipCommand;
import com.fs.starfarer.api.combat.ShipwideAIFlags;
import com.fs.starfarer.api.util.Misc;

/**
 * 僚机无人机 AI V2。
 *
 * AI 会识别飞向母舰的高伤害射弹和正在照射母舰的持续光束，以机体撞击方式进行拦截。
 * 同一母舰的所有 V2 实例通过战斗引擎 custom data 共享目标占用表，避免重复追逐同一威胁。
 * 没有即时威胁时，僚机会在附近敌舰与母舰之间的小角度扇区内形成拦截屏障。
 */
public class HSIWingManAIV2 implements ShipAIPlugin
{
    /** 同一场战斗内共享协调器所使用的 custom data 键。 */
    private static final String COORDINATOR_KEY = "HSI_WINGMAN_AI_V2_COORDINATORS";

    /** 主动搜索来袭射弹的最大距离。 */
    private static final float THREAT_SCAN_RANGE = 2200f;

    /** 同一母舰两轮共享威胁扫描之间的最短战斗时间。 */
    private static final float THREAT_SCAN_INTERVAL = 0.2f;

    /** 参与拦截的射弹最低伤害。 */
    private static final float MIN_PROJECTILE_DAMAGE = 200f;

    /** 参与拦截的持续光束最低单次伤害。 */
    private static final float MIN_BEAM_DAMAGE = 500f;

    /** 无即时威胁时搜索敌舰的半径。 */
    private static final float IDLE_ENEMY_RANGE = 2000f;

    /** 僚机待机扇区相对敌舰方向的最大半角。 */
    private static final float IDLE_SECTOR_HALF_ANGLE = 12f;

    /** 待机位置随时间进行的小幅角度摆动。 */
    private static final float IDLE_ANGLE_WOBBLE = 2f;

    /** 寿命结束前进入主动撞击阶段的时间。 */
    private static final float TERMINAL_ATTACK_TIME = 5f;

    /** 僚机自爆造成的高爆伤害。 */
    private static final float EXPLOSION_DAMAGE = 500f;

    /** 当前由 AI 控制的僚机。 */
    private final ShipAPI ship;

    /** 当前保护的母舰。 */
    private ShipAPI source;

    /** AI 标志容器。 */
    private final ShipwideAIFlags flags = new ShipwideAIFlags();

    /** 用于平滑移动和转向的 PID 控制器。 */
    private final PIDController controller = new PIDController(2f, 2f, 4f, 0.5f);

    /** 每个实例独立的待机摆动相位。 */
    private final float idlePhase = (float) (Math.random() * Math.PI * 2d);

    /** 该僚机的总寿命。 */
    private final float maxLifeTime;

    /** 已经存活的时间。 */
    private float elapsed;

    /** 当前分配到的即时威胁。 */
    private ThreatCandidate assignedThreat;

    /** 当前实例最后处理过的共享威胁快照版本。 */
    private long processedThreatSnapshotVersion = -1L;

    /** 寿命末段要撞击的最终目标。 */
    private CombatEntityAPI finalTarget;

    /** 当前用于计算待机拦截扇区的敌舰。 */
    private ShipAPI idleEnemy;

    /** 当前注册到的母舰，用于母舰改变时注销旧分组。 */
    private ShipAPI registeredSource;

    /** 防止自爆和致死伤害被重复触发。 */
    private boolean terminated;

    /**
     * 创建僚机 AI。
     *
     * @param ship 受控僚机
     * @param source 需要保护的母舰
     * @param lifeTime 僚机寿命
     */
    public HSIWingManAIV2(ShipAPI ship, ShipAPI source, float lifeTime)
    {
        this.ship = ship;
        this.source = source;
        this.maxLifeTime = lifeTime;
    }

    /**
     * 推进 AI 状态、更新目标分配并执行移动。
     *
     * @param amount 本帧经过的战斗时间
     */
    @Override
    public void advance(float amount)
    {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null || terminated || ship == null || !ship.isAlive())
        {
            releaseCoordination();
            return;
        }

        if (source == null || !source.isAlive())
        {
            source = AIUtils.getNearestAlly(ship);
        }
        if (source == null || source == ship)
        {
            return;
        }

        flags.advance(amount);
        CoordinationGroup group = ensureCoordinationGroup();
        keepShieldActive();

        if (ship.getFluxTracker().isOverloaded())
        {
            terminate();
            return;
        }

        if (!engine.isPaused())
        {
            elapsed += amount;
        }

        if (elapsed >= maxLifeTime)
        {
            terminate();
            return;
        }

        float remaining = maxLifeTime - elapsed;
        if (remaining <= TERMINAL_ATTACK_TIME)
        {
            advanceTerminalAttack();
            return;
        }

        group.refreshThreatSnapshot(source, this, false);
        if (processedThreatSnapshotVersion != group.getThreatSnapshotVersion())
        {
            updateThreatAssignment(group);
            idleEnemy = findIdleEnemy();
        }

        if (assignedThreat != null && !assignedThreat.isValid(ship, source))
        {
            releaseAssignedTarget();
        }

        if (assignedThreat != null)
        {
            moveToThreat(assignedThreat);
        }
        else
        {
            moveToIdleInterceptPosition();
        }
    }

    /**
     * 清除当前帧的机动命令。
     */
    @Override
    public void cancelCurrentManeuver()
    {
        ship.blockCommandForOneFrame(ShipCommand.ACCELERATE);
        ship.blockCommandForOneFrame(ShipCommand.ACCELERATE_BACKWARDS);
        ship.blockCommandForOneFrame(ShipCommand.STRAFE_LEFT);
        ship.blockCommandForOneFrame(ShipCommand.STRAFE_RIGHT);
        ship.blockCommandForOneFrame(ShipCommand.TURN_LEFT);
        ship.blockCommandForOneFrame(ShipCommand.TURN_RIGHT);
    }

    /**
     * 立即重新评估威胁和目标分配。
     */
    @Override
    public void forceCircumstanceEvaluation()
    {
        if (source != null && source.isAlive())
        {
            CoordinationGroup group = ensureCoordinationGroup();
            group.refreshThreatSnapshot(source, this, true);
            updateThreatAssignment(group);
            idleEnemy = findIdleEnemy();
        }
    }

    /**
     * 返回该 AI 的舰船级标志。
     *
     * @return AI 标志容器
     */
    @Override
    public ShipwideAIFlags getAIFlags()
    {
        return flags;
    }

    /**
     * 本 AI 不覆盖核心 AI 配置。
     *
     * @return 始终为 null
     */
    @Override
    public ShipAIConfig getConfig()
    {
        return null;
    }

    /**
     * 僚机不需要返回整备。
     *
     * @return 始终为 false
     */
    @Override
    public boolean needsRefit()
    {
        return false;
    }

    /**
     * 僚机 AI 不使用默认开火延迟。
     *
     * @param amount 请求的延迟时间
     */
    @Override
    public void setDoNotFireDelay(float amount)
    {
    }

    /**
     * 保持可用护盾开启。
     */
    private void keepShieldActive()
    {
        if (ship.getShield() != null
                && ship.getShield().isOff()
                && !ship.getFluxTracker().isOverloadedOrVenting())
        {
            ship.giveCommand(ShipCommand.TOGGLE_SHIELD_OR_PHASE_CLOAK, ship.getMouseTarget(), 0);
        }
    }

    /**
     * 扫描母舰周围的即时威胁，并选择尚未被同组僚机占用的最高优先级目标。
     */
    private void updateThreatAssignment(CoordinationGroup group)
    {
        group.release(this);
        assignedThreat = null;

        List<ThreatCandidate> candidates = new ArrayList<ThreatCandidate>();
        for (ThreatCandidate sharedThreat : group.getThreatSnapshot())
        {
            ThreatCandidate localCandidate = sharedThreat.forInterceptor(ship, source);
            if (localCandidate != null)
            {
                candidates.add(localCandidate);
            }
        }
        Collections.sort(candidates, new Comparator<ThreatCandidate>()
        {
            @Override
            public int compare(ThreatCandidate left, ThreatCandidate right)
            {
                return Float.compare(right.score, left.score);
            }
        });

        for (ThreatCandidate candidate : candidates)
        {
            if (!group.isClaimedByOther(candidate.key, HSIWingManAIV2.this))
            {
                assignedThreat = candidate;
                group.claim(candidate.key, HSIWingManAIV2.this);
                processedThreatSnapshotVersion = group.getThreatSnapshotVersion();
                return;
            }
        }
        processedThreatSnapshotVersion = group.getThreatSnapshotVersion();
    }

    /**
     * 收集当前确实会威胁母舰的射弹和持续光束。
     *
     * @return 按后续评分使用的候选集合
     */
    private List<ThreatCandidate> collectThreatCandidates(CoordinationGroup group)
    {
        List<ThreatCandidate> result = new ArrayList<ThreatCandidate>();
        CombatEngineAPI engine = Global.getCombatEngine();

        for (DamagingProjectileAPI projectile : engine.getProjectiles())
        {
            if (!isHostileProjectile(projectile) || projectile.getDamageAmount() < MIN_PROJECTILE_DAMAGE)
            {
                continue;
            }

            float timeToImpact = getTimeToImpact(projectile);
            if (timeToImpact == Float.MAX_VALUE)
            {
                continue;
            }

            float threatValue = projectile.getDamageAmount() + projectile.getEmpAmount() * 0.35f;
            if (projectile instanceof MissileAPI)
            {
                threatValue *= 1.25f;
            }
            float score = threatValue / (0.35f + timeToImpact);
            result.add(ThreatCandidate.forProjectile(
                    projectile,
                    projectile.getLocation(),
                    score));
        }

        for (BeamAPI beam : engine.getBeams())
        {
            if (!isBeamThreatToSource(beam, group)
                    || beam.getWeapon() == null
                    || beam.getWeapon().isBurstBeam()
                    || beam.getDamage().getDamage() < MIN_BEAM_DAMAGE)
            {
                continue;
            }

            Vector2f intercept = new Vector2f(source.getLocation());
            float score = beam.getDamage().getDamage() * 2f;
            result.add(ThreatCandidate.forBeam(beam, intercept, score));
        }

        return result;
    }

    /**
     * 判断光束是否正在命中母舰，或已被同组僚机挡住但延长线仍会命中母舰。
     *
     * 后一种情况可防止僚机成功挡住光束后立即判定威胁消失并离开光束路径。
     *
     * @param beam 待检查光束
     * @return 光束仍威胁母舰时返回 true
     */
    private boolean isBeamThreatToSource(BeamAPI beam, CoordinationGroup group)
    {
        return beam.getDamageTarget() == source
                || (group.isMemberShip(beam.getDamageTarget())
                && isBeamAimedAtShip(beam, source));
    }

    /**
     * 判断光束当前射线的延长线是否穿过指定舰船的防御圆。
     *
     * @param beam 待检查光束
     * @param target 待保护舰船
     * @return 射线延长线穿过目标时返回 true
     */
    private static boolean isBeamAimedAtShip(BeamAPI beam, ShipAPI target)
    {
        Vector2f direction = Vector2f.sub(beam.getTo(), beam.getFrom(), new Vector2f());
        float lengthSquared = direction.lengthSquared();
        if (lengthSquared < 1f)
        {
            return false;
        }

        Vector2f toTarget = Vector2f.sub(target.getLocation(), beam.getFrom(), new Vector2f());
        float projection = Vector2f.dot(toTarget, direction) / lengthSquared;
        if (projection < 0f)
        {
            return false;
        }

        direction.scale(projection);
        Vector2f closest = Vector2f.add(beam.getFrom(), direction, new Vector2f());
        float hitRadius = target.getShieldRadiusEvenIfNoShield() + 25f;
        return Misc.getDistance(closest, target.getLocation()) <= hitRadius;
    }

    /**
     * 判断射弹是否属于有效敌对威胁来源。
     *
     * @param projectile 待检查射弹
     * @return 射弹有效且敌对时返回 true
     */
    private boolean isHostileProjectile(DamagingProjectileAPI projectile)
    {
        return projectile != null
                && projectile.getOwner() != 100
                && projectile.getOwner() != source.getOwner()
                && !projectile.isFading()
                && Global.getCombatEngine().isEntityInPlay(projectile)
                && Misc.getDistance(source.getLocation(), projectile.getLocation()) <= THREAT_SCAN_RANGE;
    }

    /**
     * 估算射弹与移动中母舰的最近接时间。
     *
     * 对明确锁定母舰的制导导弹使用距离估算；其他射弹使用相对运动最近点，
     * 并要求最近点落在母舰碰撞圆附近。
     *
     * @param projectile 待估算射弹
     * @return 预计命中时间；不构成威胁时返回 Float.MAX_VALUE
     */
    private float getTimeToImpact(DamagingProjectileAPI projectile)
    {
        if (projectile instanceof MissileAPI)
        {
            MissileAPI missile = (MissileAPI) projectile;
            if (missile.isGuided()
                    && missile.getAI() instanceof GuidedMissileAI
                    && ((GuidedMissileAI) missile.getAI()).getTarget() == source)
            {
                float relativeSpeed = Vector2f.sub(
                        missile.getVelocity(),
                        source.getVelocity(),
                        new Vector2f()).length();
                return Misc.getDistance(missile.getLocation(), source.getLocation())
                        / Math.max(100f, relativeSpeed);
            }
        }

        Vector2f relativePosition = Vector2f.sub(
                source.getLocation(),
                projectile.getLocation(),
                new Vector2f());
        Vector2f relativeVelocity = Vector2f.sub(
                projectile.getVelocity(),
                source.getVelocity(),
                new Vector2f());
        float speedSquared = relativeVelocity.lengthSquared();
        if (speedSquared < 1f)
        {
            return Float.MAX_VALUE;
        }

        float time = Vector2f.dot(relativePosition, relativeVelocity) / speedSquared;
        if (time < 0f || time > 8f)
        {
            return Float.MAX_VALUE;
        }

        Vector2f projectileClosest = new Vector2f(projectile.getVelocity());
        projectileClosest.scale(time);
        Vector2f.add(projectile.getLocation(), projectileClosest, projectileClosest);

        Vector2f sourceClosest = new Vector2f(source.getVelocity());
        sourceClosest.scale(time);
        Vector2f.add(source.getLocation(), sourceClosest, sourceClosest);

        float hitRadius = source.getShieldRadiusEvenIfNoShield()
                + projectile.getCollisionRadius()
                + 25f;
        if (Misc.getDistance(projectileClosest, sourceClosest) > hitRadius)
        {
            return Float.MAX_VALUE;
        }
        return time;
    }

    /**
     * 向分配到的威胁拦截点移动，并让机首朝向威胁来源。
     *
     * @param candidate 当前威胁
     */
    private void moveToThreat(ThreatCandidate candidate)
    {
        Vector2f destination = candidate.getCurrentInterceptPoint(ship, source);
        if (destination == null)
        {
            releaseAssignedTarget();
            moveToIdleInterceptPosition();
            return;
        }

        controller.move(destination, ship);
        Vector2f facingPoint = candidate.getFacingPoint(source);
        if (facingPoint != null)
        {
            controller.rotate(Misc.getAngleInDegrees(ship.getLocation(), facingPoint), ship);
        }
    }

    /**
     * 找到当前最适合定义防御方向的附近敌舰。
     *
     * 优先采用母舰的舰船目标；否则选择距离母舰最近的有效敌舰。
     *
     * @return 附近敌舰；不存在时返回 null
     */
    private ShipAPI findIdleEnemy()
    {
        ShipAPI sourceTarget = source.getShipTarget();
        if (isValidIdleEnemy(sourceTarget)
                && Misc.getDistance(source.getLocation(), sourceTarget.getLocation()) <= IDLE_ENEMY_RANGE)
        {
            return sourceTarget;
        }

        ShipAPI nearest = null;
        float nearestDistance = Float.MAX_VALUE;
        for (ShipAPI enemy : AIUtils.getNearbyEnemies(source, IDLE_ENEMY_RANGE))
        {
            if (!isValidIdleEnemy(enemy))
            {
                continue;
            }

            float distance = Misc.getDistance(source.getLocation(), enemy.getLocation());
            if (distance < nearestDistance)
            {
                nearest = enemy;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    /**
     * 判断舰船能否作为待机防御方向的参考敌舰。
     *
     * @param enemy 待检查舰船
     * @return 敌舰有效时返回 true
     */
    private boolean isValidIdleEnemy(ShipAPI enemy)
    {
        return enemy != null
                && enemy.isAlive()
                && !enemy.isHulk()
                && enemy.getOwner() != 100
                && enemy.getOwner() != source.getOwner();
    }

    /**
     * 将僚机移动到敌舰和母舰之间的窄扇区。
     *
     * 同组成员会在正负十二度内分配不同角度槽位，从而减少重叠，又不会离开主要来袭方向。
     */
    private void moveToIdleInterceptPosition()
    {
        if (!isValidIdleEnemy(idleEnemy)
                || Misc.getDistance(source.getLocation(), idleEnemy.getLocation()) > IDLE_ENEMY_RANGE)
        {
            idleEnemy = findIdleEnemy();
        }

        CoordinationGroup group = ensureCoordinationGroup();
        float baseAngle;
        float enemyDistance = Float.MAX_VALUE;
        if (idleEnemy != null)
        {
            baseAngle = Misc.getAngleInDegrees(source.getLocation(), idleEnemy.getLocation());
            enemyDistance = Misc.getDistance(source.getLocation(), idleEnemy.getLocation());
        }
        else if (source.getVelocity().lengthSquared() > 100f)
        {
            baseAngle = Misc.getAngleInDegrees(source.getVelocity());
        }
        else
        {
            baseAngle = source.getFacing();
        }

        float slotAngle = group.getIdleSlotAngle(this, IDLE_SECTOR_HALF_ANGLE);
        float wobble = (float) Math.sin(elapsed * 0.8f + idlePhase) * IDLE_ANGLE_WOBBLE;
        float angle = baseAngle + slotAngle + wobble;

        float guardDistance = source.getCollisionRadius()
                + Math.max(100f, ship.getCollisionRadius() * 3f);
        if (enemyDistance != Float.MAX_VALUE)
        {
            guardDistance = Math.min(guardDistance, Math.max(80f, enemyDistance * 0.45f));
        }

        Vector2f destination = Misc.getUnitVectorAtDegreeAngle(angle);
        destination.scale(guardDistance);
        Vector2f.add(source.getLocation(), destination, destination);

        Vector2f sourceLead = new Vector2f(source.getVelocity());
        sourceLead.scale(0.3f);
        Vector2f.add(destination, sourceLead, destination);

        controller.move(destination, ship);
        controller.rotate(baseAngle, ship);
    }

    /**
     * 在寿命末段选择一个未被同组成员占用的敌方实体并主动撞击。
     */
    private void advanceTerminalAttack()
    {
        if (!isValidFinalTarget(finalTarget))
        {
            finalTarget = selectFinalTarget();
        }

        if (finalTarget != null)
        {
            controller.move(finalTarget.getLocation(), ship);
            controller.rotate(
                    Misc.getAngleInDegrees(ship.getLocation(), finalTarget.getLocation()),
                    ship);
        }
        else
        {
            moveToIdleInterceptPosition();
        }
    }

    /**
     * 为寿命末段选择一个与其他僚机不同的撞击目标。
     *
     * @return 分配到的敌方舰船或导弹；没有可用目标时返回 null
     */
    private CombatEntityAPI selectFinalTarget()
    {
        CoordinationGroup group = ensureCoordinationGroup();
        group.release(this);
        assignedThreat = null;

        List<CombatEntityAPI> candidates = new ArrayList<CombatEntityAPI>();
        candidates.addAll(AIUtils.getNearbyEnemyMissiles(ship, 1200f));
        candidates.addAll(AIUtils.getNearbyEnemies(ship, 1200f));
        Collections.sort(candidates, new Comparator<CombatEntityAPI>()
        {
            @Override
            public int compare(CombatEntityAPI left, CombatEntityAPI right)
            {
                float leftDistance = Misc.getDistance(ship.getLocation(), left.getLocation());
                float rightDistance = Misc.getDistance(ship.getLocation(), right.getLocation());
                return Float.compare(leftDistance, rightDistance);
            }
        });

        for (CombatEntityAPI candidate : candidates)
        {
            if (isValidFinalTarget(candidate) && !group.isClaimedByOther(candidate, this))
            {
                group.claim(candidate, this);
                return candidate;
            }
        }
        return null;
    }

    /**
     * 判断寿命末段的撞击目标是否仍然有效。
     *
     * @param target 待检查目标
     * @return 目标仍在战斗中且敌对时返回 true
     */
    private boolean isValidFinalTarget(CombatEntityAPI target)
    {
        if (target == null
                || target.getOwner() == 100
                || target.getOwner() == source.getOwner()
                || !Global.getCombatEngine().isEntityInPlay(target))
        {
            return false;
        }
        return !(target instanceof ShipAPI)
                || (((ShipAPI) target).isAlive() && !((ShipAPI) target).isHulk());
    }

    /**
     * 注册到当前母舰的协调分组，并清理已失效成员和占用。
     *
     * @return 当前母舰的协调分组
     */
    private CoordinationGroup ensureCoordinationGroup()
    {
        if (registeredSource != source)
        {
            releaseCoordination();
            registeredSource = source;
        }

        Map<ShipAPI, CoordinationGroup> coordinators = getCoordinators();
        CoordinationGroup group = coordinators.get(source);
        if (group == null)
        {
            group = new CoordinationGroup();
            coordinators.put(source, group);
        }
        group.register(this);
        group.prune(source);
        return group;
    }

    /**
     * 获取当前战斗的母舰到协调分组映射。
     *
     * @return 当前战斗共享的协调器映射
     */
    @SuppressWarnings("unchecked")
    private Map<ShipAPI, CoordinationGroup> getCoordinators()
    {
        CombatEngineAPI engine = Global.getCombatEngine();
        Object existing = engine.getCustomData().get(COORDINATOR_KEY);
        if (existing instanceof Map)
        {
            return (Map<ShipAPI, CoordinationGroup>) existing;
        }

        Map<ShipAPI, CoordinationGroup> created = new HashMap<ShipAPI, CoordinationGroup>();
        engine.getCustomData().put(COORDINATOR_KEY, created);
        return created;
    }

    /**
     * 释放当前占用的即时威胁或最终目标。
     */
    private void releaseAssignedTarget()
    {
        if (registeredSource != null && Global.getCombatEngine() != null)
        {
            CoordinationGroup group = getCoordinators().get(registeredSource);
            if (group != null)
            {
                group.release(this);
            }
        }
        assignedThreat = null;
        finalTarget = null;
    }

    /**
     * 从旧母舰协调分组中注销当前实例。
     */
    private void releaseCoordination()
    {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (registeredSource == null || engine == null)
        {
            registeredSource = null;
            return;
        }

        Object existing = engine.getCustomData().get(COORDINATOR_KEY);
        if (existing instanceof Map)
        {
            @SuppressWarnings("unchecked")
            Map<ShipAPI, CoordinationGroup> coordinators =
                    (Map<ShipAPI, CoordinationGroup>) existing;
            CoordinationGroup group = coordinators.get(registeredSource);
            if (group != null)
            {
                group.remove(this);
                if (group.isEmpty())
                {
                    coordinators.remove(registeredSource);
                }
            }
        }
        registeredSource = null;
    }

    /**
     * 触发僚机自爆并以不可修复伤害移除机体。
     */
    private void terminate()
    {
        if (terminated)
        {
            return;
        }
        terminated = true;
        releaseCoordination();

        CombatEngineAPI engine = Global.getCombatEngine();
        engine.spawnDamagingExplosion(
                AjimusUtils.createExplosionSpec(
                        EXPLOSION_DAMAGE,
                        DamageType.HIGH_EXPLOSIVE,
                        new Color(255, 255, 255, 255),
                        new Color(100, 100, 255, 175),
                        125f,
                        175f,
                        0.1f),
                source,
                ship.getLocation(),
                false).setCollisionClass(CollisionClass.MISSILE_NO_FF);
        engine.applyDamage(
                ship,
                ship.getLocation(),
                99999f,
                DamageType.OTHER,
                0f,
                true,
                false,
                ship,
                false);
    }

    /**
     * 表示一个经过评分的即时威胁。
     */
    private static final class ThreatCandidate
    {
        /** 用于跨实例目标去重的对象键。 */
        private final Object key;

        /** 射弹威胁；光束威胁时为 null。 */
        private final DamagingProjectileAPI projectile;

        /** 光束威胁；射弹威胁时为 null。 */
        private final BeamAPI beam;

        /** 上次扫描得到的拦截位置。 */
        private final Vector2f interceptPoint;

        /** 越高越应优先分配。 */
        private final float score;

        /**
         * 创建威胁候选。
         *
         * @param key 去重键
         * @param projectile 射弹威胁
         * @param beam 光束威胁
         * @param interceptPoint 初始拦截位置
         * @param score 威胁评分
         */
        private ThreatCandidate(
                Object key,
                DamagingProjectileAPI projectile,
                BeamAPI beam,
                Vector2f interceptPoint,
                float score)
        {
            this.key = key;
            this.projectile = projectile;
            this.beam = beam;
            this.interceptPoint = new Vector2f(interceptPoint);
            this.score = score;
        }

        /**
         * 创建射弹威胁。
         *
         * @param projectile 敌方射弹
         * @param interceptPoint 拦截位置
         * @param score 威胁评分
         * @return 射弹威胁候选
         */
        private static ThreatCandidate forProjectile(
                DamagingProjectileAPI projectile,
                Vector2f interceptPoint,
                float score)
        {
            return new ThreatCandidate(
                    projectile,
                    projectile,
                    null,
                    interceptPoint,
                    score);
        }

        /**
         * 创建光束威胁。
         *
         * @param beam 敌方光束
         * @param interceptPoint 拦截位置
         * @param score 威胁评分
         * @return 光束威胁候选
         */
        private static ThreatCandidate forBeam(
                BeamAPI beam,
                Vector2f interceptPoint,
                float score)
        {
            return new ThreatCandidate(
                    beam.getWeapon(),
                    null,
                    beam,
                    interceptPoint,
                    score);
        }

        /**
         * 根据具体僚机的位置把共享威胁转换为本地拦截候选。
         *
         * 共享扫描只计算威胁本身的基础优先级；此处再加入僚机抵达拦截点所需的时间，
         * 因而不会为了减少扫描次数而牺牲多机之间的距离分配质量。
         *
         * @param interceptor 要参与分配的僚机
         * @param protectedShip 当前母舰
         * @return 适用于该僚机的候选；威胁已经失效时返回 null
         */
        private ThreatCandidate forInterceptor(ShipAPI interceptor, ShipAPI protectedShip)
        {
            if (!isValid(interceptor, protectedShip))
            {
                return null;
            }

            Vector2f localIntercept = getCurrentInterceptPoint(interceptor, protectedShip);
            if (localIntercept == null)
            {
                return null;
            }

            float travelTime = Misc.getDistance(interceptor.getLocation(), localIntercept)
                    / Math.max(1f, interceptor.getMaxSpeedWithoutBoost());
            float localScore = score / (1f + travelTime * 0.35f);
            return new ThreatCandidate(
                    key,
                    projectile,
                    beam,
                    localIntercept,
                    localScore);
        }

        /**
         * 检查威胁是否仍然存在。
         *
         * @param protectedShip 当前母舰
         * @return 威胁仍有效时返回 true
         */
        private boolean isValid(ShipAPI interceptor, ShipAPI protectedShip)
        {
            CombatEngineAPI engine = Global.getCombatEngine();
            if (projectile != null)
            {
                return engine.isEntityInPlay(projectile)
                        && !projectile.isFading()
                        && projectile.getOwner() != protectedShip.getOwner();
            }

            if (beam != null)
            {
                return beam.getBrightness() > 0f
                        && beam.getWeapon() != null
                        && (beam.getDamageTarget() == protectedShip
                        || (beam.getDamageTarget() == interceptor
                        && isBeamAimedAtShip(beam, protectedShip)));
            }
            return false;
        }

        /**
         * 获取当前帧应追逐的拦截点。
         *
         * @param interceptor 僚机
         * @param protectedShip 母舰
         * @return 当前拦截点；威胁消失时返回 null
         */
        private Vector2f getCurrentInterceptPoint(ShipAPI interceptor, ShipAPI protectedShip)
        {
            if (projectile != null)
            {
                Vector2f updated = AIUtils.getBestInterceptPoint(
                        interceptor.getLocation(),
                        Math.max(1f, interceptor.getMaxSpeedWithoutBoost()),
                        projectile.getLocation(),
                        projectile.getVelocity());
                return updated == null ? new Vector2f(projectile.getLocation()) : updated;
            }

            if (beam != null)
            {
                if (beam.getBrightness() > 0f
                        && (beam.getDamageTarget() == protectedShip
                        || (beam.getDamageTarget() == interceptor
                        && isBeamAimedAtShip(beam, protectedShip))))
                {
                    return MathUtils.getNearestPointOnLine(
                            interceptor.getLocation(),
                            beam.getFrom(),
                            protectedShip.getLocation());
                }
            }
            return new Vector2f(interceptPoint);
        }

        /**
         * 获取机首应朝向的位置。
         *
         * @param protectedShip 当前母舰
         * @return 射弹位置或光束武器位置
         */
        private Vector2f getFacingPoint(ShipAPI protectedShip)
        {
            if (projectile != null)
            {
                return projectile.getLocation();
            }
            if (beam != null && beam.getSource() != null)
            {
                return beam.getSource().getLocation();
            }
            return protectedShip.getLocation();
        }
    }

    /**
     * 管理同一母舰所属 V2 僚机的成员、目标占用和待机槽位。
     */
    private static final class CoordinationGroup
    {
        /** 当前仍属于该母舰的僚机 AI。 */
        private final List<HSIWingManAIV2> members = new ArrayList<HSIWingManAIV2>();

        /** 威胁或最终目标到占用者的映射。 */
        private final Map<Object, HSIWingManAIV2> claims =
                new HashMap<Object, HSIWingManAIV2>();

        /** 最近一次针对本母舰完成的共享威胁扫描结果。 */
        private final List<ThreatCandidate> threatSnapshot =
                new ArrayList<ThreatCandidate>();

        /** 最近一次共享扫描对应的战斗时间戳。 */
        private float lastThreatScanTimestamp = Float.NEGATIVE_INFINITY;

        /** 每完成一轮共享扫描就递增，用于通知全部成员重新分配。 */
        private long threatSnapshotVersion;

        /**
         * 注册一个僚机实例。
         *
         * @param member 要注册的实例
         */
        private void register(HSIWingManAIV2 member)
        {
            if (!members.contains(member))
            {
                members.add(member);
            }
        }

        /**
         * 按战斗时间戳刷新本母舰唯一的威胁快照。
         *
         * 同一个刷新周期中无论有多少僚机调用本方法，都只由第一个调用者遍历一次
         * CombatEngineAPI 的射弹和光束集合，其余成员直接复用缓存。
         *
         * @param protectedShip 本分组保护的母舰
         * @param scanner 执行本轮共享扫描的僚机实例
         * @param force 是否忽略常规扫描间隔；同一时间戳仍只扫描一次
         */
        private void refreshThreatSnapshot(
                ShipAPI protectedShip,
                HSIWingManAIV2 scanner,
                boolean force)
        {
            float now = Global.getCombatEngine().getTotalElapsedTime(false);
            if (Float.compare(now, lastThreatScanTimestamp) == 0)
            {
                return;
            }
            if (!force && now - lastThreatScanTimestamp < THREAT_SCAN_INTERVAL)
            {
                return;
            }

            prune(protectedShip);
            threatSnapshot.clear();
            threatSnapshot.addAll(scanner.collectThreatCandidates(this));
            lastThreatScanTimestamp = now;
            threatSnapshotVersion++;
        }

        /**
         * 返回当前共享威胁快照。
         *
         * 该集合只在协调组内部刷新，调用者仅遍历读取，避免为每架僚机复制一次列表。
         *
         * @return 本母舰最近一轮扫描得到的威胁
         */
        private List<ThreatCandidate> getThreatSnapshot()
        {
            return threatSnapshot;
        }

        /**
         * 返回共享威胁快照版本。
         *
         * @return 每次实际扫描后递增的版本号
         */
        private long getThreatSnapshotVersion()
        {
            return threatSnapshotVersion;
        }

        /**
         * 判断一个战斗实体是否为本分组的僚机机体。
         *
         * @param entity 光束当前命中的实体
         * @return 命中实体属于本组时返回 true
         */
        private boolean isMemberShip(CombatEntityAPI entity)
        {
            if (!(entity instanceof ShipAPI))
            {
                return false;
            }
            for (HSIWingManAIV2 member : members)
            {
                if (member.ship == entity)
                {
                    return true;
                }
            }
            return false;
        }

        /**
         * 移除死亡、离场或已更换母舰的实例，并同步清理其目标占用。
         *
         * @param protectedShip 本分组对应的母舰
         */
        private void prune(ShipAPI protectedShip)
        {
            Iterator<HSIWingManAIV2> memberIterator = members.iterator();
            while (memberIterator.hasNext())
            {
                HSIWingManAIV2 member = memberIterator.next();
                if (member.terminated
                        || member.ship == null
                        || !member.ship.isAlive()
                        || member.source != protectedShip)
                {
                    memberIterator.remove();
                }
            }

            Iterator<Map.Entry<Object, HSIWingManAIV2>> claimIterator =
                    claims.entrySet().iterator();
            while (claimIterator.hasNext())
            {
                Map.Entry<Object, HSIWingManAIV2> entry = claimIterator.next();
                if (!members.contains(entry.getValue()))
                {
                    claimIterator.remove();
                }
            }
        }

        /**
         * 记录一个目标占用。
         *
         * @param key 目标键
         * @param member 占用目标的僚机
         */
        private void claim(Object key, HSIWingManAIV2 member)
        {
            release(member);
            claims.put(key, member);
        }

        /**
         * 判断目标是否已被另一架同组僚机占用。
         *
         * @param key 目标键
         * @param requester 发起查询的僚机
         * @return 被其他成员占用时返回 true
         */
        private boolean isClaimedByOther(Object key, HSIWingManAIV2 requester)
        {
            HSIWingManAIV2 owner = claims.get(key);
            return owner != null && owner != requester;
        }

        /**
         * 释放指定僚机的全部目标占用。
         *
         * @param member 要释放占用的僚机
         */
        private void release(HSIWingManAIV2 member)
        {
            Iterator<Map.Entry<Object, HSIWingManAIV2>> iterator =
                    claims.entrySet().iterator();
            while (iterator.hasNext())
            {
                if (iterator.next().getValue() == member)
                {
                    iterator.remove();
                }
            }
        }

        /**
         * 完全移除指定成员。
         *
         * @param member 要移除的僚机
         */
        private void remove(HSIWingManAIV2 member)
        {
            release(member);
            members.remove(member);
        }

        /**
         * 判断分组是否已经没有成员。
         *
         * @return 没有成员时返回 true
         */
        private boolean isEmpty()
        {
            return members.isEmpty();
        }

        /**
         * 按稳定的舰船 ID 为成员分配对称待机角度。
         *
         * @param member 待分配槽位的成员
         * @param halfAngle 允许使用的最大半角
         * @return 相对主要敌情方向的角度偏移
         */
        private float getIdleSlotAngle(HSIWingManAIV2 member, float halfAngle)
        {
            List<HSIWingManAIV2> sorted = new ArrayList<HSIWingManAIV2>(members);
            Collections.sort(sorted, new Comparator<HSIWingManAIV2>()
            {
                @Override
                public int compare(HSIWingManAIV2 left, HSIWingManAIV2 right)
                {
                    String leftId = left.ship.getId() == null ? "" : left.ship.getId();
                    String rightId = right.ship.getId() == null ? "" : right.ship.getId();
                    return leftId.compareTo(rightId);
                }
            });

            int count = sorted.size();
            int index = sorted.indexOf(member);
            if (count <= 1 || index < 0)
            {
                return 0f;
            }
            return -halfAngle + (halfAngle * 2f * index) / (count - 1f);
        }
    }
}
