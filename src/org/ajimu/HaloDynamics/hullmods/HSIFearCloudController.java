package org.ajimu.HaloDynamics.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.combat.listeners.HullDamageAboutToBeTakenListener;
import com.fs.starfarer.api.graphics.SpriteAPI;
import org.boxutil.base.BaseControlData;
import org.boxutil.base.api.InstanceDataAPI;
import org.boxutil.base.api.InstanceRenderAPI;
import org.boxutil.base.api.RenderDataAPI;
import org.boxutil.config.BoxConfigs;
import org.boxutil.define.BoxEnum;
import org.boxutil.manager.CombatRenderingManager;
import org.boxutil.units.standard.attribute.Instance2Data;
import org.boxutil.units.standard.entity.SpriteEntity;
import org.lazywizard.lazylib.MathUtils;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 恐惧云舰船的实体粒子控制船插。
 *
 * 母体不参与碰撞，全部碰撞和伤害由一百个真实 {@link ShipAPI} 粒子承担。
 * 母体当前 hull 等于所有存活粒子的当前 hull 总和，母体最大 hull 等于成功
 * 生成的全部粒子的初始最大 hull 总和。
 *
 * 轨道和存活检测在同一个低频控制刻中完成，hull 总和每帧刷新。粒子之间的
 * 帧间移动依靠 ShipAPI 速度与 BoxUtil 实例速度保持平滑。
 */
public class HSIFearCloudController extends BaseHullMod
{
    /**
     * 粒子装配 ID。
     *
     * 粒子 hullspec 和装配完成后，将此常量替换为最终 variant ID。
     * 粒子装配本身不能安装本船插。
     */
    public static final String PARTICLE_VARIANT_ID = "HSI_FearCloudParticle_variant";

    /** 实际 ShipAPI 粒子数量。 */
    public static final int PARTICLE_COUNT = 100;

    /** 逻辑控制频率，八赫兹。 */
    public static final float CONTROL_UPDATE_INTERVAL = 0.125f;

    /** 单次控制刻允许消化的最大累计时间，避免暂停或卡顿后轨道大幅跳跃。 */
    public static final float MAX_CONTROL_ELAPSED = 0.35f;

    /** 粒子参与标准舰船碰撞和命中判定时使用的碰撞类型。 */
    public static final CollisionClass PARTICLE_COLLISION_CLASS = CollisionClass.SHIP;

    /** BoxUtil 粒子精灵所在的战斗渲染层。 */
    public static final CombatEngineLayers PARTICLE_RENDER_LAYER =
            CombatEngineLayers.ABOVE_SHIPS_LAYER;

    /** 常态轨道超出母体碰撞半径的最小长轴距离。 */
    public static final float NORMAL_MAJOR_EXTRA_MIN = 120f;

    /** 常态轨道超出母体碰撞半径的最大长轴距离。 */
    public static final float NORMAL_MAJOR_EXTRA_MAX = 360f;

    /** 常态椭圆短轴相对长轴的最小比例。 */
    public static final float NORMAL_MINOR_RATIO_MIN = 0.42f;

    /** 常态椭圆短轴相对长轴的最大比例。 */
    public static final float NORMAL_MINOR_RATIO_MAX = 0.82f;

    /** 粒子最小轨道角速度，单位为度每秒。 */
    public static final float ANGULAR_SPEED_MIN = 16f;

    /** 粒子最大轨道角速度，单位为度每秒。 */
    public static final float ANGULAR_SPEED_MAX = 34f;

    /** 攻击椭圆在母体和目标之外额外延伸的最小距离。 */
    public static final float ATTACK_MARGIN_MIN = 100f;

    /** 攻击椭圆在母体和目标之外额外延伸的最大距离。 */
    public static final float ATTACK_MARGIN_MAX = 280f;

    /** 攻击椭圆短轴的最小值。 */
    public static final float ATTACK_MINOR_MIN = 100f;

    /** 常态与攻击状态之间的过渡时间，单位为秒。 */
    public static final float MODE_TRANSITION_TIME = 1.25f;

    /**
     * 动态实例的安全寿命。
     *
     * 每个控制刻都会重新提交并复位该计时器，因此只需明显长于控制间隔。
     */
    public static final float RENDER_INSTANCE_LIFETIME = 2f;

    /** 写入粒子速度时允许的最大值。 */
    public static final float MAX_REPORTED_PARTICLE_SPEED = 2500f;

    /** 平滑回轨控制器的自然响应频率，单位为每秒。 */
    public static final float ORBIT_RESPONSE_FREQUENCY = 3f;

    /** 平滑回轨控制器允许施加的最大加速度。 */
    public static final float MAX_PARTICLE_ACCELERATION = 1800f;

    /** 速度上限的平方缓存。 */
    private static final float MAX_REPORTED_PARTICLE_SPEED_SQUARED =
            MAX_REPORTED_PARTICLE_SPEED * MAX_REPORTED_PARTICLE_SPEED;

    /** 最大粒子加速度的平方缓存。 */
    private static final float MAX_PARTICLE_ACCELERATION_SQUARED =
            MAX_PARTICLE_ACCELERATION * MAX_PARTICLE_ACCELERATION;

    /** 角度转弧度系数。 */
    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0);

    /** 完整一周对应的弧度。 */
    private static final float TWO_PI = (float) (Math.PI * 2.0);

    /** 母体自定义数据中的管理器键。 */
    private static final String MANAGER_KEY =
            "HSI_FearCloudController_Manager_" + HSIFearCloudController.class.getName();

    /**
     * 粒子云运动模式。
     */
    public enum MovementMode
    {
        /** 每个粒子在各自的倾斜椭圆上环绕母体。 */
        NORMAL,

        /** 每个粒子在以母体和目标为双焦点的椭圆上运动。 */
        ATTACK
    }

    /**
     * 为母体安装独立的粒子管理器并禁用母体碰撞。
     *
     * @param ship 安装船插的母体舰船
     * @param id 船插效果 ID
     */
    @Override
    public void applyEffectsAfterShipCreation(ShipAPI ship, String id)
    {
        if (ship == null || isParticleVariant(ship))
        {
            return;
        }

        ship.setCollisionClass(CollisionClass.NONE);
        Object existing = ship.getCustomData().get(MANAGER_KEY);
        if (existing instanceof FearCloudManager)
        {
            return;
        }

        FearCloudManager manager = new FearCloudManager(ship);
        ship.setCustomData(MANAGER_KEY, manager);
        ship.addListener(manager);
    }

    /**
     * 获取指定母体的粒子云管理器。
     *
     * @param motherShip 母体舰船
     * @return 管理器；船插尚未初始化时返回 null
     */
    public static FearCloudManager getManager(ShipAPI motherShip)
    {
        if (motherShip == null)
        {
            return null;
        }

        Object data = motherShip.getCustomData().get(MANAGER_KEY);
        if (data instanceof FearCloudManager)
        {
            return (FearCloudManager) data;
        }
        return null;
    }

    /**
     * 命令粒子云包围母体和指定目标。
     *
     * @param motherShip 母体舰船
     * @param target 攻击目标
     */
    public static void orderAttack(ShipAPI motherShip, ShipAPI target)
    {
        FearCloudManager manager = getManager(motherShip);
        if (manager != null)
        {
            manager.setAttackTarget(target);
        }
    }

    /**
     * 命令粒子云返回常态轨道。
     *
     * @param motherShip 母体舰船
     */
    public static void orderNormal(ShipAPI motherShip)
    {
        FearCloudManager manager = getManager(motherShip);
        if (manager != null)
        {
            manager.setMovementMode(MovementMode.NORMAL);
        }
    }

    /**
     * 恢复根据母体 ship target 自动选择运动模式。
     *
     * @param motherShip 母体舰船
     */
    public static void useAutomaticTargeting(ShipAPI motherShip)
    {
        FearCloudManager manager = getManager(motherShip);
        if (manager != null)
        {
            manager.setAutomaticTargeting(true);
        }
    }

    /**
     * 判断舰船是否使用粒子装配，防止递归生成。
     *
     * @param ship 待检查舰船
     * @return 使用粒子装配时返回 true
     */
    private static boolean isParticleVariant(ShipAPI ship)
    {
        return ship.getVariant() != null
                && PARTICLE_VARIANT_ID.equals(ship.getVariant().getHullVariantId());
    }

    /**
     * 单艘母体的粒子云运行时管理器。
     *
     * 管理器同时维护紧凑存活数组、可复用空闲槽和 BoxUtil 实例列表。
     */
    public static class FearCloudManager
            implements AdvanceableListener, HullDamageAboutToBeTakenListener
    {
        /** 本管理器所属的母体舰船。 */
        private final ShipAPI motherShip;

        /** 存活粒子使用的紧凑数组。 */
        private final ParticleData[] activeParticles = new ParticleData[PARTICLE_COUNT];

        /** 已释放包装对象使用的空闲池。 */
        private final ParticleData[] freeParticles = new ParticleData[PARTICLE_COUNT];

        /** BoxUtil 持有的固定容量实例列表。 */
        private final List<InstanceDataAPI> renderInstances =
                new ArrayList<InstanceDataAPI>(PARTICLE_COUNT);

        /** 初始化轨道参数时使用的一次性随机数生成器。 */
        private final Random random;

        /** 当前存活粒子数量。 */
        private int activeParticleCount = 0;

        /** 当前空闲包装对象数量。 */
        private int freeParticleCount = 0;

        /** 成功生成的全部粒子初始最大 hull 总和。 */
        private float totalParticleMaxHitpoints = 0f;

        /** 距离上次控制刻累计的战斗时间。 */
        private float controlElapsed = CONTROL_UPDATE_INTERVAL;

        /** 是否已尝试生成粒子。 */
        private boolean spawnAttempted = false;

        /** 是否已完成清理。 */
        private boolean cleanedUp = false;

        /** 是否自动采用母体 ship target。 */
        private boolean automaticTargeting = true;

        /** 当前请求的运动模式。 */
        private MovementMode requestedMode = MovementMode.NORMAL;

        /** 当前攻击目标。 */
        private ShipAPI attackTarget = null;

        /** 攻击轨道混合比例。 */
        private float attackBlend = 0f;

        /** BoxUtil 精灵批次。 */
        private SpriteEntity renderEntity = null;

        /** BoxUtil 批次是否存在未提交的实例更新。 */
        private boolean renderDataDirty = false;

        /** 当前是否使用 BoxUtil 代替舰船原始精灵。 */
        private boolean boxRenderingActive = false;

        /** 当前时刻复用的公共轨道计算缓存。 */
        private final OrbitFrame currentOrbitFrame = new OrbitFrame();

        /** 下一控制刻复用的公共轨道计算缓存。 */
        private final OrbitFrame futureOrbitFrame = new OrbitFrame();

        /**
         * 创建母体专属管理器并一次性建立全部可复用包装对象。
         *
         * @param motherShip 母体舰船
         */
        public FearCloudManager(ShipAPI motherShip)
        {
            this.motherShip = motherShip;
            long seed = ((long) System.identityHashCode(motherShip) << 32)
                    ^ Float.floatToIntBits(motherShip.getFacing());
            this.random = new Random(seed);

            for (int i = 0; i < PARTICLE_COUNT; i++)
            {
                ParticleData data = new ParticleData(
                        i,
                        PARTICLE_COUNT,
                        motherShip.getCollisionRadius(),
                        random);
                freeParticles[freeParticleCount++] = data;
                renderInstances.add(data.renderData);
            }
        }

        /**
         * 获取当前请求的运动模式。
         *
         * @return 当前运动模式
         */
        public MovementMode getMovementMode()
        {
            return requestedMode;
        }

        /**
         * 获取当前攻击目标。
         *
         * @return 当前目标；无目标时返回 null
         */
        public ShipAPI getAttackTarget()
        {
            return attackTarget;
        }

        /**
         * 获取当前存活粒子数量。
         *
         * @return 存活粒子数量
         */
        public int getActiveParticleCount()
        {
            return activeParticleCount;
        }

        /**
         * 判断是否自动采用母体目标。
         *
         * @return 自动目标模式开启时返回 true
         */
        public boolean isAutomaticTargeting()
        {
            return automaticTargeting;
        }

        /**
         * 设置运动模式并关闭自动目标模式。
         *
         * @param mode 新运动模式
         */
        public void setMovementMode(MovementMode mode)
        {
            automaticTargeting = false;
            requestedMode = mode == null ? MovementMode.NORMAL : mode;
            if (requestedMode == MovementMode.NORMAL)
            {
                attackTarget = null;
            }
        }

        /**
         * 设置显式攻击目标并关闭自动目标模式。
         *
         * @param target 新攻击目标；null 表示返回常态
         */
        public void setAttackTarget(ShipAPI target)
        {
            automaticTargeting = false;
            if (attackTarget != target)
            {
                attackBlend = 0f;
            }
            attackTarget = target;
            requestedMode = target == null ? MovementMode.NORMAL : MovementMode.ATTACK;
        }

        /**
         * 开启或关闭自动读取母体 ship target。
         *
         * @param automaticTargeting 为 true 时自动采用母体目标
         */
        public void setAutomaticTargeting(boolean automaticTargeting)
        {
            this.automaticTargeting = automaticTargeting;
        }

        /**
         * 处理战斗帧，每帧刷新母体 hull，并按控制间隔执行轨道逻辑。
         *
         * @param amount 本帧经过的战斗时间
         */
        @Override
        public void advance(float amount)
        {
            CombatEngineAPI engine = Global.getCombatEngine();
            if (cleanedUp || engine == null || engine.isPaused())
            {
                return;
            }

            if (!isMotherValid(engine))
            {
                cleanup(engine);
                return;
            }

            if (!spawnAttempted)
            {
                spawnParticles(engine);
            }

            if (activeParticleCount <= 0)
            {
                return;
            }

            refreshMotherHitpoints();
            controlElapsed += amount;
            if (controlElapsed < CONTROL_UPDATE_INTERVAL)
            {
                return;
            }

            float elapsed = Math.min(controlElapsed, MAX_CONTROL_ELAPSED);
            controlElapsed = 0f;
            runControlTick(elapsed, engine);
        }

        /**
         * 母体本身不接受 hull 伤害。
         *
         * 母体 hull 只由粒子 hull 总和确定，因此任何绕过无碰撞设置抵达母体
         * hull 的伤害也会被拒绝。
         *
         * @param param 伤害来源参数
         * @param ship 受到伤害的舰船
         * @param point 命中位置
         * @param damageAmount hull 伤害量
         * @return 粒子池存在时返回 true
         */
        @Override
        public boolean notifyAboutToTakeHullDamage(
                Object param,
                ShipAPI ship,
                Vector2f point,
                float damageAmount)
        {
            return !cleanedUp && ship == motherShip && activeParticleCount > 0;
        }

        /**
         * 判断母体是否仍可维持粒子云。
         *
         * @param engine 当前战斗引擎
         * @return 母体有效时返回 true
         */
        private boolean isMotherValid(CombatEngineAPI engine)
        {
            return engine.isEntityInPlay(motherShip)
                    && motherShip.isAlive()
                    && !motherShip.isHulk();
        }

        /**
         * 一次性创建全部实际 ShipAPI 粒子。
         *
         * @param engine 当前战斗引擎
         */
        private void spawnParticles(CombatEngineAPI engine)
        {
            spawnAttempted = true;

            ShipVariantAPI template;
            try
            {
                template = Global.getSettings().getVariant(PARTICLE_VARIANT_ID);
            }
            catch (RuntimeException ex)
            {
                Global.getLogger(HSIFearCloudController.class).warn(
                        "Unable to load fear cloud particle variant '"
                                + PARTICLE_VARIANT_ID + "': " + ex.getMessage());
                return;
            }

            if (template == null)
            {
                Global.getLogger(HSIFearCloudController.class).warn(
                        "Fear cloud particle variant is missing: " + PARTICLE_VARIANT_ID);
                return;
            }

            float originalMotherMax = Math.max(1f, motherShip.getMaxHitpoints());
            float motherHullFraction = clamp(
                    motherShip.getHitpoints() / originalMotherMax,
                    0f,
                    1f);

            for (int i = 0; i < PARTICLE_COUNT; i++)
            {
                ShipAPI particle = createParticle(engine, template, i, motherHullFraction);
                if (particle == null)
                {
                    continue;
                }

                ParticleData data = acquireParticleData(particle);
                if (data == null)
                {
                    engine.removeEntity(particle);
                    break;
                }

                initializeParticleOnOrbit(data);
                engine.addEntity(particle);
                particle.setShipAI(null);
                totalParticleMaxHitpoints += data.maxHitpoints;
            }

            if (activeParticleCount <= 0)
            {
                return;
            }

            initializeRendering(template);
            runControlTick(0f, engine);
            controlElapsed = 0f;
        }

        /**
         * 创建并初始化一个真实粒子舰船。
         *
         * @param engine 当前战斗引擎
         * @param template 粒子装配模板
         * @param index 粒子索引
         * @param motherHullFraction 母体初始 hull 比例
         * @return 创建的粒子；失败时返回 null
         */
        private ShipAPI createParticle(
                CombatEngineAPI engine,
                ShipVariantAPI template,
                int index,
                float motherHullFraction)
        {
            ShipAPI particle;
            try
            {
                particle = engine.createFXDrone(template.clone());
            }
            catch (RuntimeException ex)
            {
                Global.getLogger(HSIFearCloudController.class).warn(
                        "Unable to create fear cloud particle " + index + ": " + ex.getMessage());
                return null;
            }

            if (particle == null)
            {
                return null;
            }

            particle.setOwner(motherShip.getOwner());
            particle.setOriginalOwner(motherShip.getOriginalOwner());
            particle.setAlly(motherShip.isAlly());
            particle.setDrone(true);
            particle.setShipAI(null);
            particle.setCollisionClass(PARTICLE_COLLISION_CLASS);
            particle.setFacing(0f);
            particle.getLocation().set(motherShip.getLocation());
            particle.getVelocity().set(motherShip.getVelocity());
            particle.setHitpoints(particle.getMaxHitpoints() * motherHullFraction);
            return particle;
        }

        /**
         * 从空闲池获取包装对象并放入紧凑存活区。
         *
         * @param particle 新粒子舰船
         * @return 已绑定包装对象；池为空时返回 null
         */
        private ParticleData acquireParticleData(ShipAPI particle)
        {
            if (particle == null || freeParticleCount <= 0)
            {
                return null;
            }

            ParticleData data = freeParticles[--freeParticleCount];
            freeParticles[freeParticleCount] = null;
            data.bind(particle);
            activeParticles[activeParticleCount] = data;
            renderInstances.set(activeParticleCount, data.renderData);
            activeParticleCount++;
            return data;
        }

        /**
         * 释放指定存活槽，并用末尾粒子填补空槽。
         *
         * @param index 待释放的存活区索引
         * @param engine 当前战斗引擎
         */
        private void releaseParticleData(int index, CombatEngineAPI engine)
        {
            ParticleData removed = activeParticles[index];
            int lastIndex = activeParticleCount - 1;
            ParticleData moved = activeParticles[lastIndex];

            if (removed != null
                    && removed.ship != null
                    && engine.isEntityInPlay(removed.ship))
            {
                engine.removeEntity(removed.ship);
            }

            activeParticleCount--;
            if (index != lastIndex)
            {
                activeParticles[index] = moved;
                renderInstances.set(index, moved.renderData);
            }
            activeParticles[lastIndex] = null;

            removed.unbind();
            renderInstances.set(activeParticleCount, removed.renderData);
            freeParticles[freeParticleCount++] = removed;
            renderDataDirty = true;
        }

        /**
         * 在粒子加入战斗引擎前设置其初始轨道位置和切向速度。
         *
         * 初始化坐标不会作用于已加入引擎的实体，因此运行过程中不存在位置
         * 重设或传送。
         *
         * @param data 待初始化的粒子包装对象
         */
        private void initializeParticleOnOrbit(ParticleData data)
        {
            float motherX = motherShip.getLocation().x;
            float motherY = motherShip.getLocation().y;
            float cosine = (float) Math.cos(data.phase);
            float sine = (float) Math.sin(data.phase);
            float axisX = data.normalMajorRadius * cosine;
            float axisY = data.normalMinorRadius * sine;
            float locationX = motherX
                    + axisX * data.normalTiltCos
                    - axisY * data.normalTiltSin;
            float locationY = motherY
                    + axisX * data.normalTiltSin
                    + axisY * data.normalTiltCos;
            float tangentAxisX = -data.normalMajorRadius * sine * data.angularVelocity;
            float tangentAxisY = data.normalMinorRadius * cosine * data.angularVelocity;
            float velocityX = motherShip.getVelocity().x
                    + tangentAxisX * data.normalTiltCos
                    - tangentAxisY * data.normalTiltSin;
            float velocityY = motherShip.getVelocity().y
                    + tangentAxisX * data.normalTiltSin
                    + tangentAxisY * data.normalTiltCos;

            data.ship.getLocation().set(locationX, locationY);
            data.ship.getVelocity().set(velocityX, velocityY);
            updateRenderInstance(data);
            renderDataDirty = true;
        }

        /**
         * 建立单个 BoxUtil SpriteEntity 实例批次。
         *
         * @param template 粒子装配模板
         */
        private void initializeRendering(ShipVariantAPI template)
        {
            if (!BoxConfigs.isShaderEnable() || !BoxConfigs.isTBOSupported())
            {
                return;
            }

            try
            {
                String spriteName = template.getHullSpec().getSpriteName();
                SpriteAPI sprite = Global.getSettings().getSprite(spriteName);
                SpriteEntity entity = new SpriteEntity(sprite);
                entity.setBaseSizePerTiles(sprite.getWidth(), sprite.getHeight());
                entity.setNormalBlend();
                entity.setLayer(PARTICLE_RENDER_LAYER);
                entity.setControlData(new FearCloudRenderControlData(this));

                byte result = CombatRenderingManager.addEntity(BoxEnum.ENTITY_SPRITE, entity);
                if (result != BoxEnum.STATE_SUCCESS)
                {
                    entity.delete();
                    return;
                }

                renderEntity = entity;
                boxRenderingActive = true;
                setVanillaParticleVisibility(false);
                renderDataDirty = true;
            }
            catch (RuntimeException ex)
            {
                Global.getLogger(HSIFearCloudController.class).warn(
                        "Unable to initialize fear cloud BoxUtil rendering: " + ex.getMessage());
            }
        }

        /**
         * 执行一次合并控制刻。
         *
         * 单次紧凑循环同时完成实体有效性检查、死亡回收、轨道速度规划和
         * BoxUtil 实例更新。
         *
         * @param elapsed 距离上次控制刻的时间
         * @param engine 当前战斗引擎
         */
        private void runControlTick(float elapsed, CombatEngineAPI engine)
        {
            updateAutomaticTarget(engine);
            boolean attacking = requestedMode == MovementMode.ATTACK
                    && isTargetValid(attackTarget, engine);
            float currentBlendStep = MODE_TRANSITION_TIME <= 0f
                    ? 1f
                    : elapsed / MODE_TRANSITION_TIME;
            attackBlend = moveToward(
                    attackBlend,
                    attacking ? 1f : 0f,
                    currentBlendStep);
            float plannedBlendStep = MODE_TRANSITION_TIME <= 0f
                    ? 1f
                    : CONTROL_UPDATE_INTERVAL / MODE_TRANSITION_TIME;
            float plannedAttackBlend = moveToward(
                    attackBlend,
                    attacking ? 1f : 0f,
                    plannedBlendStep);

            boolean useBoxRendering = renderEntity != null
                    && !renderEntity.hasDelete()
                    && BoxConfigs.isShaderEnable()
                    && BoxConfigs.isTBOSupported();
            if (useBoxRendering != boxRenderingActive)
            {
                boxRenderingActive = useBoxRendering;
                setVanillaParticleVisibility(!boxRenderingActive);
            }

            currentOrbitFrame.update(
                    motherShip,
                    attacking ? attackTarget : null,
                    0f);
            futureOrbitFrame.update(
                    motherShip,
                    attacking ? attackTarget : null,
                    CONTROL_UPDATE_INTERVAL);
            int index = 0;

            while (index < activeParticleCount)
            {
                ParticleData data = activeParticles[index];
                if (!isParticleAlive(data, engine))
                {
                    releaseParticleData(index, engine);
                    continue;
                }

                data.phase = wrapRadians(data.phase + data.angularVelocity * elapsed);
                planParticleVelocity(
                        data,
                        currentOrbitFrame,
                        futureOrbitFrame,
                        attackBlend,
                        plannedAttackBlend);
                data.ship.setAlphaMult(boxRenderingActive ? 0f : 1f);
                updateRenderInstance(data);
                index++;
            }

            renderDataDirty = true;

            if (activeParticleCount <= 0)
            {
                motherShip.setHitpoints(0f);
                cleanup(engine);
            }
        }

        /**
         * 更新自动攻击目标。
         *
         * @param engine 当前战斗引擎
         */
        private void updateAutomaticTarget(CombatEngineAPI engine)
        {
            if (!automaticTargeting)
            {
                if (requestedMode == MovementMode.ATTACK && !isTargetValid(attackTarget, engine))
                {
                    requestedMode = MovementMode.NORMAL;
                    attackTarget = null;
                }
                return;
            }

            ShipAPI newTarget = motherShip.getShipTarget();
            if (!isTargetValid(newTarget, engine))
            {
                newTarget = null;
            }
            if (attackTarget != newTarget)
            {
                attackBlend = 0f;
            }
            attackTarget = newTarget;
            requestedMode = newTarget == null ? MovementMode.NORMAL : MovementMode.ATTACK;
        }

        /**
         * 判断目标是否适合成为攻击轨道焦点。
         *
         * @param target 待检查目标
         * @param engine 当前战斗引擎
         * @return 目标有效时返回 true
         */
        private boolean isTargetValid(ShipAPI target, CombatEngineAPI engine)
        {
            return target != null
                    && target != motherShip
                    && target.getOwner() != motherShip.getOwner()
                    && target.getOwner() != 100
                    && engine.isEntityInPlay(target)
                    && target.isAlive()
                    && !target.isHulk()
                    && MathUtils.getDistanceSquared(motherShip,target)<=640000f
                    ;
        }

        /**
         * 判断粒子是否仍可参与控制刻。
         *
         * @param data 粒子包装对象
         * @param engine 当前战斗引擎
         * @return 粒子有效时返回 true
         */
        private boolean isParticleAlive(ParticleData data, CombatEngineAPI engine)
        {
            return data != null
                    && data.ship != null
                    && engine.isEntityInPlay(data.ship)
                    && data.ship.isAlive()
                    && !data.ship.isHulk()
                    && data.ship.getHitpoints() > 0f;
        }

        /**
         * 根据当前和下一时刻的期望轨道状态平滑规划粒子速度。
         *
         * 轨道提供期望位置与切向速度，粒子本身的位置和速度作为反馈。使用
         * 临界阻尼形式的位置/速度误差控制，并限制最大加速度，因此轨道或
         * 目标发生变化时不会直接改写位置或瞬间切换到目标速度。
         *
         * @param data 粒子包装对象
         * @param currentFrame 当前时刻的公共轨道参数
         * @param futureFrame 下一控制刻的公共轨道参数
         * @param currentAttackBlend 当前攻击轨道混合比例
         * @param plannedAttackBlend 下一控制刻的攻击轨道混合比例
         */
        private void planParticleVelocity(
                ParticleData data,
                OrbitFrame currentFrame,
                OrbitFrame futureFrame,
                float currentAttackBlend,
                float plannedAttackBlend)
        {
            calculateDesiredOrbitPosition(
                    data,
                    currentFrame,
                    data.phase,
                    currentAttackBlend,
                    false);
            float futurePhase = wrapRadians(
                    data.phase + data.angularVelocity * CONTROL_UPDATE_INTERVAL);
            calculateDesiredOrbitPosition(
                    data,
                    futureFrame,
                    futurePhase,
                    plannedAttackBlend,
                    true);

            float desiredVelocityX =
                    (data.desiredFutureX - data.desiredCurrentX)
                            / CONTROL_UPDATE_INTERVAL;
            float desiredVelocityY =
                    (data.desiredFutureY - data.desiredCurrentY)
                            / CONTROL_UPDATE_INTERVAL;
            float positionErrorX =
                    data.desiredCurrentX - data.ship.getLocation().x;
            float positionErrorY =
                    data.desiredCurrentY - data.ship.getLocation().y;
            float velocityErrorX = desiredVelocityX - data.ship.getVelocity().x;
            float velocityErrorY = desiredVelocityY - data.ship.getVelocity().y;
            float response = ORBIT_RESPONSE_FREQUENCY;
            float accelerationX =
                    positionErrorX * response * response
                            + velocityErrorX * 2f * response;
            float accelerationY =
                    positionErrorY * response * response
                            + velocityErrorY * 2f * response;
            float accelerationSquared =
                    accelerationX * accelerationX + accelerationY * accelerationY;
            if (accelerationSquared > MAX_PARTICLE_ACCELERATION_SQUARED)
            {
                float scale = MAX_PARTICLE_ACCELERATION
                        / (float) Math.sqrt(accelerationSquared);
                accelerationX *= scale;
                accelerationY *= scale;
            }

            float velocityX = data.ship.getVelocity().x
                    + accelerationX * CONTROL_UPDATE_INTERVAL;
            float velocityY = data.ship.getVelocity().y
                    + accelerationY * CONTROL_UPDATE_INTERVAL;
            float speedSquared = velocityX * velocityX + velocityY * velocityY;
            if (speedSquared > MAX_REPORTED_PARTICLE_SPEED_SQUARED)
            {
                float scale = MAX_REPORTED_PARTICLE_SPEED
                        / (float) Math.sqrt(speedSquared);
                velocityX *= scale;
                velocityY *= scale;
            }

            data.ship.getVelocity().set(velocityX, velocityY);
            data.ship.setAngularVelocity(0f);
        }

        /**
         * 计算单个粒子在指定相位上的期望轨道位置。
         *
         * @param data 粒子包装对象
         * @param frame 对应时刻的公共轨道参数
         * @param phase 对应时刻的轨道相位
         * @param attackBlend 攻击轨道混合比例
         * @param future 为 true 时写入下一时刻缓存，否则写入当前时刻缓存
         */
        private void calculateDesiredOrbitPosition(
                ParticleData data,
                OrbitFrame frame,
                float phase,
                float attackBlend,
                boolean future)
        {
            float cosine = (float) Math.cos(phase);
            float sine = (float) Math.sin(phase);
            float normalAxisX = data.normalMajorRadius * cosine;
            float normalAxisY = data.normalMinorRadius * sine;
            float targetX = frame.motherX
                    + normalAxisX * data.normalTiltCos
                    - normalAxisY * data.normalTiltSin;
            float targetY = frame.motherY
                    + normalAxisX * data.normalTiltSin
                    + normalAxisY * data.normalTiltCos;

            if (attackBlend > 0f && frame.hasAttackTarget)
            {
                float attackMajorRadius =
                        frame.focusHalfDistance + frame.attackClearance + data.attackMargin;
                float attackMinorSquared = attackMajorRadius * attackMajorRadius
                        - frame.focusHalfDistance * frame.focusHalfDistance;
                float attackMinorRadius = Math.max(
                        ATTACK_MINOR_MIN,
                        (float) Math.sqrt(Math.max(0f, attackMinorSquared))
                                * data.attackMinorScale);
                float attackAxisX = attackMajorRadius * cosine;
                float attackAxisY = attackMinorRadius * sine;
                float attackX = frame.attackCenterX
                        + attackAxisX * frame.attackBasisX
                        - attackAxisY * frame.attackBasisY;
                float attackY = frame.attackCenterY
                        + attackAxisX * frame.attackBasisY
                        + attackAxisY * frame.attackBasisX;

                targetX += (attackX - targetX) * attackBlend;
                targetY += (attackY - targetY) * attackBlend;
            }

            if (future)
            {
                data.desiredFutureX = targetX;
                data.desiredFutureY = targetY;
            }
            else
            {
                data.desiredCurrentX = targetX;
                data.desiredCurrentY = targetY;
            }
        }

        /**
         * 把粒子当前物理状态写入持久化 Instance2Data。
         *
         * @param data 粒子包装对象
         */
        private void updateRenderInstance(ParticleData data)
        {
            data.renderData.setLocation(
                    data.ship.getLocation().x,
                    data.ship.getLocation().y);
            data.renderData.setVelocity(
                    data.ship.getVelocity().x,
                    data.ship.getVelocity().y);
            data.renderData.setScaleAll(1f);
            data.renderData.setAlpha(1f);
        }

        /**
         * 更新母体最大 hull 和当前 hull。
         *
         * @param currentHitpointSum 全部存活粒子当前 hull 总和
         */
        private void updateMotherHitpoints(float currentHitpointSum)
        {
            if (totalParticleMaxHitpoints > 0f
                    && Math.abs(motherShip.getMaxHitpoints()
                            - totalParticleMaxHitpoints) > 0.01f)
            {
                motherShip.setMaxHitpoints(totalParticleMaxHitpoints);
            }

            float clamped = clamp(
                    currentHitpointSum,
                    0f,
                    totalParticleMaxHitpoints);
            if (Math.abs(motherShip.getHitpoints() - clamped) > 0.01f)
            {
                motherShip.setHitpoints(clamped);
            }
        }

        /**
         * 每帧汇总全部粒子的当前 hull 并同步到母体。
         *
         * 死亡粒子在八赫兹控制刻回收前仍可能存在于紧凑区，但其 hull 会按零
         * 处理，因此不会延迟母体血量反馈。
         */
        private void refreshMotherHitpoints()
        {
            float total = 0f;
            for (int i = 0; i < activeParticleCount; i++)
            {
                ParticleData data = activeParticles[i];
                if (data != null && data.ship != null)
                {
                    total += Math.max(0f, data.ship.getHitpoints());
                }
            }
            updateMotherHitpoints(total);
        }

        /**
         * 设置全部存活粒子的原始舰船精灵可见性。
         *
         * @param visible 为 true 时显示原始精灵
         */
        private void setVanillaParticleVisibility(boolean visible)
        {
            float alpha = visible ? 1f : 0f;
            for (int i = 0; i < activeParticleCount; i++)
            {
                activeParticles[i].ship.setAlphaMult(alpha);
            }
        }

        /**
         * 移除全部粒子、注销渲染批次并释放监听器。
         *
         * @param engine 当前战斗引擎
         */
        private void cleanup(CombatEngineAPI engine)
        {
            if (cleanedUp)
            {
                return;
            }
            cleanedUp = true;

            for (int i = 0; i < activeParticleCount; i++)
            {
                ParticleData data = activeParticles[i];
                if (data != null
                        && data.ship != null
                        && engine.isEntityInPlay(data.ship))
                {
                    engine.removeEntity(data.ship);
                }
                if (data != null)
                {
                    data.unbind();
                }
                activeParticles[i] = null;
            }
            activeParticleCount = 0;

            if (renderEntity != null && !renderEntity.hasDelete())
            {
                renderEntity.delete();
            }
            renderEntity = null;
            motherShip.removeCustomData(MANAGER_KEY);
            motherShip.removeListener(this);
        }

        /**
         * 让数值以指定最大步长接近目标值。
         *
         * @param value 当前值
         * @param target 目标值
         * @param maximumStep 最大变化量
         * @return 更新后的值
         */
        private float moveToward(float value, float target, float maximumStep)
        {
            if (value < target)
            {
                return Math.min(target, value + maximumStep);
            }
            return Math.max(target, value - maximumStep);
        }
    }

    /**
     * BoxUtil SpriteEntity 的控制数据。
     *
     * 实例列表固定为一百个对象。只有八赫兹控制刻改变基础位置和速度时才重新
     * 提交实例输入，BoxUtil 在其余渲染帧中继续推进位置。
     */
    private static class FearCloudRenderControlData extends BaseControlData
    {
        /** 所属粒子云管理器。 */
        private final FearCloudManager manager;

        /**
         * 创建渲染控制数据。
         *
         * @param manager 所属粒子云管理器
         */
        private FearCloudRenderControlData(FearCloudManager manager)
        {
            this.manager = manager;
        }

        /**
         * 初始化二维 FP32 动态实例列表。
         *
         * @param renderEntity BoxUtil 渲染实体
         */
        @Override
        public void controlInit(RenderDataAPI renderEntity)
        {
            if (!(renderEntity instanceof InstanceRenderAPI))
            {
                return;
            }

            InstanceRenderAPI instance = (InstanceRenderAPI) renderEntity;
            instance.setUseInstanceData2D();
            instance.setUseNormalFormatFloatInstanceData();
            instance.setInstanceData(manager.renderInstances);
            instance.setRenderingCount(manager.activeParticleCount);
            instance.setAlwaysRefreshInstanceData(true);
            manager.renderDataDirty = true;
        }

        /**
         * 在逻辑阶段提交被控制刻修改的实例区间。
         *
         * @param renderEntity BoxUtil 渲染实体
         * @param amount 本帧经过的时间
         */
        @Override
        public void controlAdvance(RenderDataAPI renderEntity, float amount)
        {
            if (!manager.renderDataDirty || !(renderEntity instanceof InstanceRenderAPI))
            {
                return;
            }

            InstanceRenderAPI instance = (InstanceRenderAPI) renderEntity;
            instance.setRenderingCount(manager.activeParticleCount);
            if (manager.activeParticleCount > 0)
            {
                instance.setInstanceDataRefreshIndex(0);
                instance.setInstanceDataRefreshSize(manager.activeParticleCount);
                byte result = instance.submitInstanceData();
                if (result == BoxEnum.STATE_SUCCESS)
                {
                    manager.renderDataDirty = false;
                }
            }
        }

        /**
         * 判断渲染实体当前是否应当绘制。
         *
         * @param renderEntity BoxUtil 渲染实体
         * @return 渲染条件有效时返回 true
         */
        @Override
        public boolean controlCanRenderNow(RenderDataAPI renderEntity)
        {
            return !manager.cleanedUp
                    && manager.activeParticleCount > 0
                    && BoxConfigs.isShaderEnable()
                    && BoxConfigs.isTBOSupported();
        }

        /**
         * 禁止全局计时器删除长期存在的粒子批次。
         *
         * @param renderEntity BoxUtil 渲染实体
         * @return 始终返回 false
         */
        @Override
        public boolean controlRemoveBasedTimer(RenderDataAPI renderEntity)
        {
            return false;
        }

        /**
         * 粒子颜色不继承渲染实体全局计时器透明度。
         *
         * @param renderEntity BoxUtil 渲染实体
         * @return 始终返回 false
         */
        @Override
        public boolean controlAlphaBasedTimer(RenderDataAPI renderEntity)
        {
            return false;
        }

        /**
         * 管理器清理后通知 BoxUtil 移除批次。
         *
         * @param renderEntity BoxUtil 渲染实体
         * @return 管理器已清理时返回 true
         */
        @Override
        public boolean controlIsDone(RenderDataAPI renderEntity)
        {
            return manager.cleanedUp;
        }
    }

    /**
     * 可复用的粒子包装对象。
     *
     * ShipAPI 会在每次获取槽位时重新绑定；轨道参数和 Instance2Data 在整个
     * 战斗期间只创建一次。
     */
    private static class ParticleData
    {
        /** 当前绑定的真实粒子舰船。 */
        private ShipAPI ship = null;

        /** 持久化 BoxUtil 二维实例数据。 */
        private final Instance2Data renderData = new Instance2Data();

        /** 当前绑定粒子的最大 hull。 */
        private float maxHitpoints = 0f;

        /** 当前轨道相位，单位为弧度。 */
        private float phase;

        /** 轨道角速度，单位为弧度每秒。 */
        private final float angularVelocity;

        /** 常态椭圆长轴半径。 */
        private final float normalMajorRadius;

        /** 常态椭圆短轴半径。 */
        private final float normalMinorRadius;

        /** 常态椭圆倾角的余弦缓存。 */
        private final float normalTiltCos;

        /** 常态椭圆倾角的正弦缓存。 */
        private final float normalTiltSin;

        /** 攻击椭圆相对双焦点的额外长轴边距。 */
        private final float attackMargin;

        /** 攻击椭圆短轴的个体缩放。 */
        private final float attackMinorScale;

        /** 当前时刻期望轨道位置的 X 缓存。 */
        private float desiredCurrentX = 0f;

        /** 当前时刻期望轨道位置的 Y 缓存。 */
        private float desiredCurrentY = 0f;

        /** 下一控制刻期望轨道位置的 X 缓存。 */
        private float desiredFutureX = 0f;

        /** 下一控制刻期望轨道位置的 Y 缓存。 */
        private float desiredFutureY = 0f;

        /**
         * 创建一个可复用槽并生成固定轨道参数。
         *
         * @param index 初始粒子索引
         * @param count 粒子总数
         * @param motherCollisionRadius 母体原始碰撞半径
         * @param random 一次性随机数生成器
         */
        private ParticleData(
                int index,
                int count,
                float motherCollisionRadius,
                Random random)
        {
            float evenPhase = TWO_PI * index / Math.max(1, count);
            phase = evenPhase + randomRange(random, -0.08f, 0.08f);

            float direction = random.nextBoolean() ? 1f : -1f;
            angularVelocity = randomRange(random, ANGULAR_SPEED_MIN, ANGULAR_SPEED_MAX)
                    * DEG_TO_RAD * direction;
            normalMajorRadius = motherCollisionRadius
                    + randomRange(random, NORMAL_MAJOR_EXTRA_MIN, NORMAL_MAJOR_EXTRA_MAX);
            normalMinorRadius = Math.max(
                    motherCollisionRadius + 40f,
                    normalMajorRadius
                            * randomRange(
                                    random,
                                    NORMAL_MINOR_RATIO_MIN,
                                    NORMAL_MINOR_RATIO_MAX));

            float tilt = randomRange(random, 0f, TWO_PI);
            normalTiltCos = (float) Math.cos(tilt);
            normalTiltSin = (float) Math.sin(tilt);
            attackMargin = randomRange(random, ATTACK_MARGIN_MIN, ATTACK_MARGIN_MAX);
            attackMinorScale = randomRange(random, 0.72f, 1.08f);

            renderData.setScaleAll(1f);
            renderData.setFacing(0f);
            renderData.setTurnRate(0f);
            renderData.setAlpha(0f);
            renderData.setTimer(0f, RENDER_INSTANCE_LIFETIME, 0f);
        }

        /**
         * 将包装对象绑定到新的实际粒子。
         *
         * @param ship 新粒子舰船
         */
        private void bind(ShipAPI ship)
        {
            this.ship = ship;
            maxHitpoints = Math.max(1f, ship.getMaxHitpoints());
            renderData.setAlpha(1f);
        }

        /**
         * 清空运行时绑定并隐藏实例。
         */
        private void unbind()
        {
            ship = null;
            maxHitpoints = 0f;
            renderData.setVelocity(0f, 0f);
            renderData.setAlpha(0f);
        }
    }

    /**
     * 一个控制刻共享的预测轨道参数。
     */
    private static class OrbitFrame
    {
        /** 下一控制刻预测的母体 X 坐标。 */
        private float motherX;

        /** 下一控制刻预测的母体 Y 坐标。 */
        private float motherY;

        /** 是否存在有效攻击目标。 */
        private boolean hasAttackTarget;

        /** 攻击椭圆中心 X 坐标。 */
        private float attackCenterX;

        /** 攻击椭圆中心 Y 坐标。 */
        private float attackCenterY;

        /** 攻击椭圆主轴单位向量 X。 */
        private float attackBasisX;

        /** 攻击椭圆主轴单位向量 Y。 */
        private float attackBasisY;

        /** 两个焦点距离的一半。 */
        private float focusHalfDistance;

        /** 攻击椭圆避让母体和目标碰撞半径所需的距离。 */
        private float attackClearance;

        /**
         * 创建空的公共轨道计算缓存。
         */
        private OrbitFrame()
        {
        }

        /**
         * 根据母体和目标速度预测下一控制刻公共参数。
         *
         * @param motherShip 母体舰船
         * @param target 攻击目标；无目标时为 null
         * @param predictionTime 预测时间
         */
        private void update(ShipAPI motherShip, ShipAPI target, float predictionTime)
        {
            motherX = motherShip.getLocation().x
                    + motherShip.getVelocity().x * predictionTime;
            motherY = motherShip.getLocation().y
                    + motherShip.getVelocity().y * predictionTime;
            hasAttackTarget = target != null;

            if (target == null)
            {
                attackCenterX = motherX;
                attackCenterY = motherY;
                attackBasisX = 1f;
                attackBasisY = 0f;
                focusHalfDistance = 0f;
                attackClearance = 0f;
                return;
            }

            float targetX = target.getLocation().x + target.getVelocity().x * predictionTime;
            float targetY = target.getLocation().y + target.getVelocity().y * predictionTime;
            float focusX = targetX - motherX;
            float focusY = targetY - motherY;
            float focusDistanceSquared = focusX * focusX + focusY * focusY;

            attackCenterX = (motherX + targetX) * 0.5f;
            attackCenterY = (motherY + targetY) * 0.5f;
            if (focusDistanceSquared > 0.0001f)
            {
                float focusDistance = (float) Math.sqrt(focusDistanceSquared);
                attackBasisX = focusX / focusDistance;
                attackBasisY = focusY / focusDistance;
                focusHalfDistance = focusDistance * 0.5f;
            }
            else
            {
                attackBasisX = 1f;
                attackBasisY = 0f;
                focusHalfDistance = 0f;
            }
            attackClearance = Math.max(
                    motherShip.getCollisionRadius(),
                    target.getCollisionRadius());
        }
    }

    /**
     * 从指定范围获取均匀随机浮点数。
     *
     * @param random 随机数生成器
     * @param minimum 最小值
     * @param maximum 最大值
     * @return 范围内的随机值
     */
    private static float randomRange(Random random, float minimum, float maximum)
    {
        return minimum + (maximum - minimum) * random.nextFloat();
    }

    /**
     * 将数值限制在给定闭区间。
     *
     * @param value 原始值
     * @param minimum 最小值
     * @param maximum 最大值
     * @return 限制后的值
     */
    private static float clamp(float value, float minimum, float maximum)
    {
        return Math.max(minimum, Math.min(maximum, value));
    }

    /**
     * 把弧度限制在负一周到正一周之间。
     *
     * @param radians 原始弧度
     * @return 限制后的弧度
     */
    private static float wrapRadians(float radians)
    {
        if (radians > TWO_PI)
        {
            return radians - TWO_PI;
        }
        if (radians < -TWO_PI)
        {
            return radians + TWO_PI;
        }
        return radians;
    }
}
