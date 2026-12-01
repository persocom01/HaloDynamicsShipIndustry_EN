package org.ajimu.HaloDynamics.campaign.AgeisSafety;

import java.awt.Color;
import java.util.List;

import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.listeners.CampaignInputListener;
import com.fs.starfarer.api.campaign.listeners.CampaignUIRenderingListener;
import com.fs.starfarer.api.combat.ViewportAPI;
import com.fs.starfarer.api.input.InputEventAPI;

/**
 * 在生涯主界面绘制并控制“安全协议”悬浮球。
 *
 * 短按左键打开主面板；按住超过阈值后移动鼠标会拖动悬浮球，并在松开时把位置保存到当前存档。
 */
public final class AgeisSafetyCampaignWidget implements EveryFrameScript,
        CampaignUIRenderingListener, CampaignInputListener
{
    /** 当前存档内保存悬浮球坐标的键。 */
    private static final String POSITION_KEY = "$HSI_AgeisSafety_WidgetPosition";

    /** 悬浮球交互矩形的边长。 */
    private static final float WIDGET_SIZE = 72f;

    /** 启动拖动所需的最短按住时间，单位为秒。 */
    private static final float LONG_PRESS_SECONDS = 0.22f;

    /** 启动拖动前要求的最小位移，避免手抖被当作拖动。 */
    private static final float DRAG_DISTANCE = 4f;

    /** 悬浮球距离屏幕边缘的最小留白。 */
    private static final float SCREEN_PADDING = 8f;

    /** 输入监听优先级，先于常规舰队控制处理鼠标事件。 */
    private static final int INPUT_PRIORITY = 1000;

    /** 悬浮球左下角横坐标。 */
    private float x;

    /** 悬浮球左下角纵坐标。 */
    private float y;

    /** 左键是否从悬浮球内部按下且尚未释放。 */
    private boolean pressed;

    /** 当前按压是否已经进入拖动状态。 */
    private boolean dragging;

    /** 按下时的鼠标横坐标。 */
    private float pressMouseX;

    /** 按下时的鼠标纵坐标。 */
    private float pressMouseY;

    /** 按下时鼠标相对悬浮球左下角的横向偏移。 */
    private float dragOffsetX;

    /** 按下时鼠标相对悬浮球左下角的纵向偏移。 */
    private float dragOffsetY;

    /** 左键按下时的单调时钟时间。 */
    private long pressStartedNanos;

    /** 用于悬浮球呼吸效果的累计时间。 */
    private float elapsed;

    /**
     * 创建悬浮球并注册瞬态战役监听器。
     */
    public AgeisSafetyCampaignWidget()
    {
        loadPosition();
        Global.getSector().getListenerManager().addListener(this, true);
    }

    /**
     * 悬浮球在当前存档期间持续运行。
     *
     * @return 始终为 false
     */
    @Override
    public boolean isDone()
    {
        return false;
    }

    /**
     * 允许在暂停的生涯界面继续处理长按与拖动。
     *
     * @return 始终为 true
     */
    @Override
    public boolean runWhilePaused()
    {
        return true;
    }

    /**
     * 更新呼吸动画和长按拖动。
     *
     * @param amount 本帧时间
     */
    @Override
    public void advance(float amount)
    {
        elapsed += amount;
        if (!isWidgetVisible())
        {
            resetPressState();
            return;
        }

        if (!pressed || !Mouse.isButtonDown(0))
        {
            return;
        }

        float mouseX = Mouse.getX();
        float mouseY = Mouse.getY();
        float dx = mouseX - pressMouseX;
        float dy = mouseY - pressMouseY;
        float heldSeconds = (System.nanoTime() - pressStartedNanos) / 1000000000f;
        if (!dragging && heldSeconds >= LONG_PRESS_SECONDS
                && dx * dx + dy * dy >= DRAG_DISTANCE * DRAG_DISTANCE)
        {
            dragging = true;
        }

        if (dragging)
        {
            setPositionClamped(mouseX - dragOffsetX, mouseY - dragOffsetY);
        }
    }

    /**
     * 获取输入监听优先级。
     *
     * @return 高于常规舰队控制的优先级
     */
    @Override
    public int getListenerInputPriority()
    {
        return INPUT_PRIORITY;
    }

    /**
     * 核心 UI 处理前不拦截输入。
     *
     * @param events 本帧输入事件
     */
    @Override
    public void processCampaignInputPreCore(List<InputEventAPI> events)
    {
    }

    /**
     * 在舰队控制前处理悬浮球按下、拖动和释放。
     *
     * @param events 本帧输入事件
     */
    @Override
    public void processCampaignInputPreFleetControl(List<InputEventAPI> events)
    {
        if (!isWidgetVisible())
        {
            resetPressState();
            return;
        }

        for (InputEventAPI event : events)
        {
            if (event.isConsumed())
            {
                continue;
            }

            if (event.isLMBDownEvent() && contains(event.getX(), event.getY()))
            {
                beginPress(event.getX(), event.getY());
                event.consume();
                continue;
            }

            if (pressed && event.isMouseMoveEvent())
            {
                event.consume();
                continue;
            }

            if (pressed && event.isLMBUpEvent())
            {
                boolean wasDragging = dragging;
                if (wasDragging)
                {
                    setPositionClamped(event.getX() - dragOffsetX, event.getY() - dragOffsetY);
                    savePosition();
                    Global.getSoundPlayer().playUISound("ui_button_pressed", 0.9f, 0.7f);
                }
                else if (contains(event.getX(), event.getY()))
                {
                    Global.getSoundPlayer().playUISound("ui_button_pressed", 1f, 1f);
                    AgeisSafetyUI.show();
                }
                resetPressState();
                event.consume();
            }
        }
    }

    /**
     * 核心 UI 处理后不拦截输入。
     *
     * @param events 本帧输入事件
     */
    @Override
    public void processCampaignInputPostCore(List<InputEventAPI> events)
    {
    }

    /**
     * UI 下层不绘制内容。
     *
     * @param viewport 当前视口
     */
    @Override
    public void renderInUICoordsBelowUI(ViewportAPI viewport)
    {
    }

    /**
     * UI 与提示之间不绘制内容。
     *
     * @param viewport 当前视口
     */
    @Override
    public void renderInUICoordsAboveUIBelowTooltips(ViewportAPI viewport)
    {
    }

    /**
     * 在 UI 坐标中绘制悬浮球。
     *
     * @param viewport 当前视口
     */
    @Override
    public void renderInUICoordsAboveUIAndTooltips(ViewportAPI viewport)
    {
        if (!isWidgetVisible())
        {
            return;
        }

        float centerX = x + WIDGET_SIZE * 0.5f;
        float centerY = y + WIDGET_SIZE * 0.5f;
        boolean hovered = contains(Mouse.getX(), Mouse.getY());
        float pulse = 1f + 0.04f * (float) Math.sin(elapsed * 3f);
        float alpha = viewport.getAlphaMult() * (hovered || pressed ? 0.95f : 0.7f);

        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        drawFilledCircle(centerX, centerY, WIDGET_SIZE * 0.42f * pulse,
                new Color(12, 34, 48), alpha);
        drawCircleOutline(centerX, centerY, WIDGET_SIZE * 0.45f * pulse,
                new Color(76, 210, 255), alpha, 2f);
        drawCircleOutline(centerX, centerY, WIDGET_SIZE * 0.31f,
                new Color(180, 240, 255), alpha * 0.8f, 1f);
        GL11.glPopAttrib();
    }

    /**
     * 记录一次从悬浮球内部开始的左键按压。
     *
     * @param mouseX 鼠标横坐标
     * @param mouseY 鼠标纵坐标
     */
    private void beginPress(float mouseX, float mouseY)
    {
        pressed = true;
        dragging = false;
        pressMouseX = mouseX;
        pressMouseY = mouseY;
        dragOffsetX = mouseX - x;
        dragOffsetY = mouseY - y;
        pressStartedNanos = System.nanoTime();
    }

    /**
     * 清理当前按压状态。
     */
    private void resetPressState()
    {
        pressed = false;
        dragging = false;
    }

    /**
     * 判断给定屏幕坐标是否位于悬浮球交互矩形内。
     *
     * @param testX 屏幕横坐标
     * @param testY 屏幕纵坐标
     * @return 是否命中悬浮球
     */
    private boolean contains(float testX, float testY)
    {
        return testX >= x && testX <= x + WIDGET_SIZE
                && testY >= y && testY <= y + WIDGET_SIZE;
    }

    /**
     * 判断悬浮球当前是否应显示和接收输入。
     *
     * @return 生涯主界面空闲时为 true
     */
    private boolean isWidgetVisible()
    {
        if (Global.getSector() == null || Global.getSector().getCampaignUI() == null)
        {
            return false;
        }
        CampaignUIAPI ui = Global.getSector().getCampaignUI();
        return !ui.isShowingDialog() && !ui.isShowingMenu() && ui.getCurrentCoreTab() == null;
    }

    /**
     * 从当前存档读取悬浮球位置，没有有效数据时使用右上角默认位置。
     */
    private void loadPosition()
    {
        Object stored = Global.getSector().getPersistentData().get(POSITION_KEY);
        if (stored instanceof float[] && ((float[]) stored).length >= 2)
        {
            float[] values = (float[]) stored;
            setPositionClamped(values[0], values[1]);
            return;
        }

        float defaultX = Global.getSettings().getScreenWidthPixels() - WIDGET_SIZE - 24f;
        float defaultY = Global.getSettings().getScreenHeightPixels() - WIDGET_SIZE - 56f;
        setPositionClamped(defaultX, defaultY);
    }

    /**
     * 把悬浮球位置写入当前存档。
     */
    private void savePosition()
    {
        Global.getSector().getPersistentData().put(POSITION_KEY, new float[] { x, y });
    }

    /**
     * 设置悬浮球坐标，并保证完整交互矩形位于屏幕内。
     *
     * @param newX 期望横坐标
     * @param newY 期望纵坐标
     */
    private void setPositionClamped(float newX, float newY)
    {
        float maxX = Math.max(SCREEN_PADDING,
                Global.getSettings().getScreenWidthPixels() - WIDGET_SIZE - SCREEN_PADDING);
        float maxY = Math.max(SCREEN_PADDING,
                Global.getSettings().getScreenHeightPixels() - WIDGET_SIZE - SCREEN_PADDING);
        x = Math.max(SCREEN_PADDING, Math.min(maxX, newX));
        y = Math.max(SCREEN_PADDING, Math.min(maxY, newY));
    }

    /**
     * 使用 LWJGL 2 即时模式绘制填充圆。
     *
     * @param centerX 圆心横坐标
     * @param centerY 圆心纵坐标
     * @param radius 半径
     * @param color 颜色
     * @param alpha 透明度
     */
    private static void drawFilledCircle(float centerX, float centerY, float radius, Color color, float alpha)
    {
        GL11.glColor4f(color.getRed() / 255f, color.getGreen() / 255f,
                color.getBlue() / 255f, alpha);
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glVertex2f(centerX, centerY);
        for (int i = 0; i <= 48; i++)
        {
            double angle = Math.PI * 2d * i / 48d;
            GL11.glVertex2f(centerX + (float) Math.cos(angle) * radius,
                    centerY + (float) Math.sin(angle) * radius);
        }
        GL11.glEnd();
    }

    /**
     * 使用 LWJGL 2 即时模式绘制圆形轮廓。
     *
     * @param centerX 圆心横坐标
     * @param centerY 圆心纵坐标
     * @param radius 半径
     * @param color 颜色
     * @param alpha 透明度
     * @param width 线宽
     */
    private static void drawCircleOutline(float centerX, float centerY, float radius, Color color,
            float alpha, float width)
    {
        GL11.glLineWidth(width);
        GL11.glColor4f(color.getRed() / 255f, color.getGreen() / 255f,
                color.getBlue() / 255f, alpha);
        GL11.glBegin(GL11.GL_LINE_LOOP);
        for (int i = 0; i < 48; i++)
        {
            double angle = Math.PI * 2d * i / 48d;
            GL11.glVertex2f(centerX + (float) Math.cos(angle) * radius,
                    centerY + (float) Math.sin(angle) * radius);
        }
        GL11.glEnd();
    }
}
