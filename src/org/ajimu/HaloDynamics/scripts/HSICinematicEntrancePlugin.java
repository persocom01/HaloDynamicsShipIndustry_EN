package org.ajimu.HaloDynamics.scripts;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.Fonts;
import com.fs.starfarer.api.util.FaderUtil;
import org.boxutil.define.BoxEnum;
import org.boxutil.manager.ShaderCore;
import org.boxutil.units.standard.attribute.FontMapData;
import org.boxutil.units.standard.entity.TextFieldEntity;
import org.boxutil.util.TransformUtil;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * 独立执行舰船电影化入场演出。
 *
 * 演出期间只降低目标以外舰船的时流，避免修改战斗引擎时流并与其他入场演出发生冲突。目标舰船及其模块保持原有
 * 时流。插件同时接管镜头、绘制上下黑边与舰船标题，并在结束、目标失效或战斗结束时恢复所有修改。
 */
public class HSICinematicEntrancePlugin extends BaseEveryFrameCombatPlugin
{
    /** 战斗引擎中用于阻止多个演出重叠播放的键。 */
    public static final String ACTIVE_PLUGIN_KEY = "HSI_CINEMATIC_ENTRANCE_ACTIVE_PLUGIN";

    /** 其他舰船时缓使用的唯一修改键。 */
    private static final String TIME_MOD_ID = "HSI_CINEMATIC_ENTRANCE_TIME";

    /** 演出完全展开时其他舰船的时流倍率。 */
    private static final float OTHER_SHIP_TIME_MULT = 0.15f;

    /** 黑边完全展开所需的现实时间。 */
    private static final float FADE_IN_DURATION = 0.65f;

    /** 黑边完全展开后的现实时间。 */
    private static final float HOLD_DURATION = 5.4f;

    /** 黑边完全收回所需的现实时间。 */
    private static final float FADE_OUT_DURATION = 0.8f;

    /** 单侧黑边占屏幕高度的比例，取自已验证的 HSICombatPlugin 演出代码。 */
    private static final float BAR_HEIGHT_RATIO = 5f / 42f;

    /** BoxUtil 标题相对原始字体尺寸的放大倍率。 */
    private static final float TITLE_SCALE = 3f;

    /** 标题右边缘与屏幕右边缘之间的距离。 */
    private static final float TITLE_RIGHT_MARGIN = 24f;

    /** 标题底边与下方黑条顶边之间的距离。 */
    private static final float TITLE_BAR_GAP = 20f;

    /** 防止时流倍率过低导致现实时间换算除零的下限。 */
    private static final float MIN_TIME_MULT = 0.0001f;

    /** 标题主色。 */
    private static final Color TITLE_COLOR = new Color(255, 100, 95);

    /** 级别名颜色。 */
    private static final Color CLASS_COLOR = new Color(220, 225, 230);

    /** 被镜头聚焦且保持正常时流的舰船。 */
    private final ShipAPI target;

    /** 当前已被施加时缓的其他舰船。 */
    private final Set<ShipAPI> slowedShips = Collections.newSetFromMap(new IdentityHashMap<ShipAPI, Boolean>());

    /** 当前帧需要保持原有时流的目标舰船及其模块。 */
    private final Set<ShipAPI> targetShips = Collections.newSetFromMap(new IdentityHashMap<ShipAPI, Boolean>());

    /** 控制黑边和标题淡入淡出的亮度。 */
    private final FaderUtil presentationFader = new FaderUtil(0f, FADE_IN_DURATION, FADE_OUT_DURATION);

    /** 战斗引擎实例。 */
    private CombatEngineAPI engine;

    /** 镜头接管前的缩放倍率。 */
    private float savedViewMult = 1f;

    /** 镜头接管前是否已被其他逻辑外部控制。 */
    private boolean savedExternalControl = false;

    /** 镜头接管前的中心位置。 */
    private Vector2f savedCenter = new Vector2f();

    /** 目标失效后淡出期间继续使用的最后位置。 */
    private Vector2f lastTargetLocation = new Vector2f();

    /** 黑边完全展开后已经保持的现实时间。 */
    private float holdElapsed = 0f;

    /** 是否已经开始强制结束演出。 */
    private boolean ending = false;

    /** 是否已经完成状态清理。 */
    private boolean cleanedUp = false;

    /** 使用两个字体图集绘制船名与级别名的 BoxUtil 文本实体。 */
    private TextFieldEntity titleText;

    /**
     * 创建一个聚焦指定舰船的入场演出。
     *
     * @param target 要聚焦并保持正常时流的舰船
     */
    public HSICinematicEntrancePlugin(ShipAPI target)
    {
        this.target = target;
    }

    /**
     * 保存原镜头状态、初始化 BoxUtil 标题实体并立即施加首帧舰船时缓。
     *
     * @param engine 当前战斗引擎
     */
    @Override
    public void init(CombatEngineAPI engine)
    {
        this.engine = engine;
        ViewportAPI viewport = engine.getViewport();
        if (viewport != null)
        {
            savedViewMult = viewport.getViewMult();
            savedExternalControl = viewport.isExternalControl();
            savedCenter = new Vector2f(viewport.getCenter());
        }
        if (target != null)
        {
            lastTargetLocation = new Vector2f(target.getLocation());
        }

        initialiseTitleText();
        applyTimeDilation();
        presentationFader.fadeIn();
    }

    /**
     * 推进演出、维持时流和镜头接管，并在结束时恢复状态。
     *
     * @param amount 已经过战斗引擎时流缩放的本帧时间
     * @param events 本帧输入事件
     */
    @Override
    public void advance(float amount, List<InputEventAPI> events)
    {
        if (cleanedUp || engine == null)
        {
            return;
        }
        if (engine.isCombatOver())
        {
            cleanup();
            return;
        }

        applyTimeDilation();
        maintainCameraAndUI();
        if (engine.isPaused())
        {
            return;
        }

        float realAmount = amount / Math.max(MIN_TIME_MULT, engine.getTimeMult().getModifiedValue());
        presentationFader.advance(realAmount);

        if (!isTargetValid())
        {
            beginEnding();
        }
        else if (presentationFader.isFadedIn() && !ending)
        {
            holdElapsed += realAmount;
            if (holdElapsed >= HOLD_DURATION)
            {
                beginEnding();
            }
        }

        if (ending && presentationFader.isFadedOut())
        {
            cleanup();
        }
    }

    /**
     * 在 UI 坐标中绘制上下电影黑边、边缘线和舰船标题。
     *
     * @param viewport 当前战斗视口
     */
    @Override
    public void renderInUICoords(ViewportAPI viewport)
    {
        if (cleanedUp)
        {
            return;
        }

        float brightness = presentationFader.getBrightness();
        if (brightness <= 0f)
        {
            return;
        }

        float width = Global.getSettings().getScreenWidth();
        float height = Global.getSettings().getScreenHeight();
        float barHeight = brightness * BAR_HEIGHT_RATIO * height;
        renderLetterbox(width, height, barHeight, brightness);
        renderTitle(brightness);
    }

    /** 初始化独立使用窗口正交矩阵绘制的 BoxUtil 文本实体。 */
    private void initialiseTitleText()
    {
        if (target == null)
        {
            return;
        }

        FontMapData shipNameFont = new FontMapData(Fonts.ORBITRON_24AABOLD);
        FontMapData hullClassFont = new FontMapData(Fonts.ORBITRON_20AA);
        if (shipNameFont == null || !shipNameFont.isValid() || hullClassFont == null || !hullClassFont.isValid())
        {
            Global.getLogger(HSICinematicEntrancePlugin.class).warn(
                    "Unable to load BoxUtil font maps for the cinematic entrance title");
            return;
        }

        TextFieldEntity text = new TextFieldEntity(shipNameFont);
        if (text.getFontFieldID() <= 0)
        {
            text.delete();
            Global.getLogger(HSICinematicEntrancePlugin.class).warn(
                    "Unable to create the BoxUtil cinematic entrance text entity");
            return;
        }

        text.setFontMap(hullClassFont, (byte) 1);
        text.setAlignment(TextFieldEntity.Alignment.RIGHT);
        text.setFontSpace(0f, 2f);
        text.setFieldSize(ShaderCore.getScreenWidth() / TITLE_SCALE, Math.max(128f,
                BAR_HEIGHT_RATIO * ShaderCore.getScreenHeight()));
        text.addText(getShipName() + TextFieldEntity.LINE_FEED_SYMBOL, 0f, TITLE_COLOR,
                false, false, false, false, 0);
        text.addText(target.getHullSpec().getHullNameWithDashClass(), 0f, CLASS_COLOR,
                false, false, false, false, 1);
        text.setTextDataRefreshAllFromCurrentIndex();
        if (text.submitText() != BoxEnum.STATE_SUCCESS)
        {
            text.delete();
            Global.getLogger(HSICinematicEntrancePlugin.class).warn(
                    "Unable to submit the BoxUtil cinematic entrance title");
            return;
        }

        text.setCustomPrimeMatrix();
        text.setPrimeMatrix(TransformUtil.createWindowOrthoMatrix(null));
        text.setFacingScale(0f, TITLE_SCALE, TITLE_SCALE);
        text.setNormalBlend();
        titleText = text;
    }

    /** 依据黑边展开程度降低其他舰船的时流，并保证目标舰船及其现有模块不受影响。 */
    private void applyTimeDilation()
    {
        if (engine == null)
        {
            return;
        }

        float effectLevel = presentationFader.getBrightness();
        float currentTimeMult = 1f - (1f - OTHER_SHIP_TIME_MULT) * effectLevel;

        targetShips.clear();
        collectShipAndModules(target, targetShips);
        for (ShipAPI targetShip : targetShips)
        {
            if (slowedShips.remove(targetShip))
            {
                targetShip.getMutableStats().getTimeMult().unmodify(TIME_MOD_ID);
            }
        }

        for (ShipAPI ship : engine.getShips())
        {
            if (ship == null || targetShips.contains(ship))
            {
                continue;
            }

            ship.getMutableStats().getTimeMult().modifyMult(TIME_MOD_ID, currentTimeMult);
            slowedShips.add(ship);
        }
    }

    /**
     * 将一艘舰船及其所有子模块加入目标时流排除集合。
     *
     * @param ship 要维持原有时流的根舰船
     * @param result 接收舰船与模块的集合
     */
    private void collectShipAndModules(ShipAPI ship, Set<ShipAPI> result)
    {
        if (ship == null || !result.add(ship))
        {
            return;
        }

        for (ShipAPI module : ship.getChildModulesCopy())
        {
            collectShipAndModules(module, result);
        }
    }

    /** 每帧将镜头固定到目标位置并隐藏会破坏演出观感的战斗 UI。 */
    private void maintainCameraAndUI()
    {
        ViewportAPI viewport = engine.getViewport();
        if (isTargetValid())
        {
            lastTargetLocation.set(target.getLocation());
        }
        if (viewport != null)
        {
            viewport.setExternalControl(true);
            viewport.setCenter(lastTargetLocation);
        }

        CombatUIAPI combatUI = engine.getCombatUI();
        if (combatUI != null)
        {
            combatUI.hideShipInfo();
            combatUI.setDisablePlayerShipControlOneFrame(true);
            combatUI.setShipInfoFanOutBrightness(0f);
        }
    }

    /**
     * 判断目标是否仍可作为演出镜头目标。
     *
     * @return 目标存活且仍在战斗实体列表中时返回 true
     */
    private boolean isTargetValid()
    {
        return target != null && target.isAlive() && !target.isHulk() && engine.isEntityInPlay(target);
    }

    /** 开始收回黑边；重复调用不会重置淡出。 */
    private void beginEnding()
    {
        if (!ending)
        {
            ending = true;
            presentationFader.fadeOut();
        }
    }

    /**
     * 绘制上下黑边以及两条 HSI 主题色边缘线。
     *
     * @param width 屏幕宽度
     * @param height 屏幕高度
     * @param barHeight 当前单侧黑边高度
     * @param brightness 当前演出亮度
     */
    private void renderLetterbox(float width, float height, float barHeight, float brightness)
    {
        float lineHeight = Math.max(1f, 2f * brightness);
        float red = TITLE_COLOR.getRed() / 255f;
        float green = TITLE_COLOR.getGreen() / 255f;
        float blue = TITLE_COLOR.getBlue() / 255f;

        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glTranslatef(0.01f, 0.01f, 0f);
        GL11.glBegin(GL11.GL_QUADS);

        GL11.glColor4f(0f, 0f, 0f, 1f);
        addQuad(0f, 0f, width, barHeight);
        addQuad(0f, height - barHeight, width, height);

//        GL11.glColor4f(red, green, blue, 0.85f * brightness);
//        addQuad(0f, barHeight - lineHeight, width, barHeight);
//        addQuad(0f, height - barHeight, width, height - barHeight + lineHeight);

        GL11.glEnd();
        GL11.glPopMatrix();
        GL11.glPopAttrib();
    }

    /**
     * 向当前 GL_QUADS 批次添加一个矩形。
     *
     * @param left 左边界
     * @param bottom 下边界
     * @param right 右边界
     * @param top 上边界
     */
    private void addQuad(float left, float bottom, float right, float top)
    {
        GL11.glVertex2f(left, top);
        GL11.glVertex2f(right, top);
        GL11.glVertex2f(right, bottom);
        GL11.glVertex2f(left, bottom);
    }

    /**
     * 在下方黑边上方通过 BoxUtil 绘制船名与舰船级别名。
     *
     * @param brightness 当前演出亮度
     */
    private void renderTitle(float brightness)
    {
        if (titleText == null || titleText.hasDelete())
        {
            return;
        }

        float titleAlpha = clamp((brightness - 0.3f) / 0.7f, 0f, 1f);
        if (titleAlpha <= 0f)
        {
            return;
        }

        float barHeight = brightness * BAR_HEIGHT_RATIO * ShaderCore.getScreenHeight();
        float titleTop = barHeight + TITLE_BAR_GAP
                + titleText.getCurrentVisualHeight() * TITLE_SCALE;
        titleText.setLocation(-TITLE_RIGHT_MARGIN, titleTop);
        titleText.setGlobalColor(1f, 1f, 1f, titleAlpha);
        titleText.directDraw(false);
    }

    /**
     * 获取演出显示用船名，优先采用舰队成员上的正式船名。
     *
     * @return 非空的船名文本
     */
    private String getShipName()
    {
        if (target.getFleetMember() != null && target.getFleetMember().getShipName() != null
                && !target.getFleetMember().getShipName().isEmpty())
        {
            return target.getFleetMember().getShipName();
        }
        if (target.getName() != null && !target.getName().isEmpty())
        {
            return target.getName();
        }
        return target.getHullSpec().getHullName();
    }

    /**
     * 将数值限制在指定区间内。
     *
     * @param value 原数值
     * @param min 最小值
     * @param max 最大值
     * @return 限制后的数值
     */
    private float clamp(float value, float min, float max)
    {
        return Math.max(min, Math.min(max, value));
    }

    /** 恢复时流、镜头和战斗 UI，并从战斗引擎移除此插件。 */
    private void cleanup()
    {
        if (cleanedUp)
        {
            return;
        }
        cleanedUp = true;

        for (ShipAPI ship : slowedShips)
        {
            ship.getMutableStats().getTimeMult().unmodify(TIME_MOD_ID);
        }
        slowedShips.clear();
        targetShips.clear();

        if (titleText != null && !titleText.hasDelete())
        {
            titleText.delete();
        }
        titleText = null;

        ViewportAPI viewport = engine.getViewport();
        if (viewport != null)
        {
            viewport.setViewMult(savedViewMult);
            if (savedExternalControl)
            {
                viewport.setCenter(savedCenter);
            }
            viewport.setExternalControl(savedExternalControl);
        }

        CombatUIAPI combatUI = engine.getCombatUI();
        if (combatUI != null)
        {
            combatUI.reFanOutShipInfo();
        }

        if (engine.getCustomData().get(ACTIVE_PLUGIN_KEY) == this)
        {
            engine.getCustomData().remove(ACTIVE_PLUGIN_KEY);
        }
        engine.removePlugin(this);
    }

}
