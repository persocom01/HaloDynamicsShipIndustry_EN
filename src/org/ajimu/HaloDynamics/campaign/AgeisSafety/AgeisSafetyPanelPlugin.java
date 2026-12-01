package org.ajimu.HaloDynamics.campaign.AgeisSafety;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.campaign.CustomVisualDialogDelegate.DialogCallbacks;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.ButtonAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;

/**
 * 按参考图布局构建“安全协议”主面板。
 *
 * 左侧包含贴图和说明文字，右侧依次包含分类按钮、可滚动选项区以及金额与提交/取消按钮。
 */
public final class AgeisSafetyPanelPlugin extends BaseCustomUIPanelPlugin
{
    /** 面板外边距。 */
    private static final float PAD = 18f;

    /** 各区块之间的间距。 */
    private static final float GAP = 12f;

    /** 右上分类按钮区域高度。 */
    private static final float CATEGORY_HEIGHT = 48f;

    /** 右下操作区域高度。 */
    private static final float ACTION_HEIGHT = 72f;

    /** 左下说明文字区域高度。 */
    private static final float LEFT_TEXT_HEIGHT = 112f;

    /** 单个选项按钮高度。 */
    private static final float OPTION_BUTTON_HEIGHT = 40f;

    /** 主面板配置。 */
    private final AgeisSafetyUI.Config config;

    /** 外层交互对话框，用于关闭兜底。 */
    private final InteractionDialogAPI dialog;

    /** 当前根面板。 */
    private CustomPanelAPI panel;

    /** 自定义视觉面板的关闭回调。 */
    private DialogCallbacks callbacks;

    /** 根面板的当前位置。 */
    private PositionAPI position;

    /** 当前功能分类。 */
    private AgeisSafetyUI.Category currentCategory;

    /** 当前会话中已经选择的选项。 */
    private final Set<AgeisSafetyUI.Option> selectedOptions = new LinkedHashSet<AgeisSafetyUI.Option>();

    /** 分类与按钮的映射。 */
    private final Map<AgeisSafetyUI.Category, ButtonAPI> categoryButtons =
            new LinkedHashMap<AgeisSafetyUI.Category, ButtonAPI>();

    /** 当前分类选项与按钮的映射。 */
    private final Map<AgeisSafetyUI.Option, ButtonAPI> optionButtons =
            new LinkedHashMap<AgeisSafetyUI.Option, ButtonAPI>();

    /** 当前右中滚动组件。 */
    private TooltipMakerAPI optionScroller;

    /** 右下金额标签。 */
    private LabelAPI amountLabel;

    /** 根面板宽度。 */
    private float panelWidth;

    /** 根面板高度。 */
    private float panelHeight;

    /** 左栏宽度。 */
    private float leftWidth;

    /** 右栏左侧横向偏移。 */
    private float rightX;

    /** 右栏宽度。 */
    private float rightWidth;

    /** 右中滚动区域顶部偏移。 */
    private float optionTop;

    /** 右中滚动区域高度。 */
    private float optionHeight;

    /**
     * 创建主面板插件。
     *
     * @param config 主面板配置
     * @param dialog 外层交互对话框
     */
    public AgeisSafetyPanelPlugin(AgeisSafetyUI.Config config, InteractionDialogAPI dialog)
    {
        this.config = config;
        this.dialog = dialog;
    }

    /**
     * 使用 Starsector 创建的根面板构建全部 UI 组件。
     *
     * @param panel 根面板
     * @param callbacks 自定义视觉面板回调
     */
    public void init(CustomPanelAPI panel, DialogCallbacks callbacks)
    {
        this.panel = panel;
        this.callbacks = callbacks;
        this.position = panel.getPosition();
        panelWidth = position.getWidth();
        panelHeight = position.getHeight();
        calculateLayout();
        createLeftColumn();
        createCategoryButtons();
        createActionBar();

        if (!config.getCategories().isEmpty())
        {
            switchCategory(config.getCategories().get(0));
        }
        else
        {
            rebuildOptionScroller();
        }
        updateAmountLabel();
    }

    /**
     * 记录根面板位置，供背景和分区边框绘制使用。
     *
     * @param position 根面板位置
     */
    @Override
    public void positionChanged(PositionAPI position)
    {
        this.position = position;
    }

    /**
     * 在所有原生组件下方绘制半透明背景与分区边框。
     *
     * @param alphaMult 全局透明度倍率
     */
    @Override
    public void renderBelow(float alphaMult)
    {
        if (position == null)
        {
            return;
        }

        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        drawPanelBox(0f, 0f, panelWidth, panelHeight, new Color(3, 12, 18), alphaMult * 0.94f);
        drawPanelBox(PAD, PAD, leftWidth, panelHeight - PAD * 2f - LEFT_TEXT_HEIGHT - GAP,
                new Color(9, 26, 36), alphaMult * 0.82f);
        drawPanelBox(PAD, panelHeight - PAD - LEFT_TEXT_HEIGHT, leftWidth, LEFT_TEXT_HEIGHT,
                new Color(9, 26, 36), alphaMult * 0.82f);
        drawPanelBox(rightX, PAD, rightWidth, CATEGORY_HEIGHT,
                new Color(9, 26, 36), alphaMult * 0.82f);
        drawPanelBox(rightX, optionTop, rightWidth, optionHeight,
                new Color(7, 20, 29), alphaMult * 0.82f);
        drawPanelBox(rightX, panelHeight - PAD - ACTION_HEIGHT, rightWidth, ACTION_HEIGHT,
                new Color(9, 26, 36), alphaMult * 0.82f);
        GL11.glPopAttrib();
    }

    /**
     * 响应分类、选项、提交和取消按钮。
     *
     * @param buttonId 按钮创建时绑定的数据
     */
    @Override
    public void buttonPressed(Object buttonId)
    {
        if (buttonId instanceof AgeisSafetyUI.Category)
        {
            switchCategory((AgeisSafetyUI.Category) buttonId);
            return;
        }

        if (buttonId instanceof AgeisSafetyUI.Option)
        {
            AgeisSafetyUI.Option option = (AgeisSafetyUI.Option) buttonId;
            ButtonAPI button = optionButtons.get(option);
            if (button != null && button.isChecked())
            {
                selectedOptions.add(option);
            }
            else
            {
                selectedOptions.remove(option);
            }
            updateAmountLabel();
            return;
        }

        if ("submit".equals(buttonId))
        {
            submit();
        }
        else if ("cancel".equals(buttonId))
        {
            close();
        }
    }

    /**
     * 根据根面板尺寸计算与参考图一致的左右栏布局。
     */
    private void calculateLayout()
    {
        leftWidth = Math.max(230f, panelWidth * 0.29f);
        rightX = PAD + leftWidth + GAP * 2f;
        rightWidth = panelWidth - rightX - PAD;
        optionTop = PAD + CATEGORY_HEIGHT + GAP;
        optionHeight = panelHeight - optionTop - ACTION_HEIGHT - PAD - GAP;
    }

    /**
     * 创建左上贴图与左下说明文字。
     */
    private void createLeftColumn()
    {
        float portraitHeight = panelHeight - PAD * 2f - LEFT_TEXT_HEIGHT - GAP;
        PortraitPlugin portraitPlugin = new PortraitPlugin(config.getPortraitSpritePath());
        CustomPanelAPI portraitPanel = panel.createCustomPanel(leftWidth, portraitHeight, portraitPlugin);
        portraitPlugin.init(portraitPanel);
        panel.addComponent(portraitPanel).inTL(PAD, PAD);

        TooltipMakerAPI text = panel.createUIElement(leftWidth - 16f, LEFT_TEXT_HEIGHT - 12f, false);
        text.setParaFontDefault();
        String[] lines = config.getLeftText().split("\\n", -1);
        for (int i = 0; i < lines.length; i++)
        {
            text.addPara(lines[i].length() == 0 ? " " : lines[i],
                    i == 0 ? Misc.getBasePlayerColor() : Color.lightGray, i == 0 ? 0f : 4f);
        }
        panel.addUIElement(text).inTL(PAD + 8f, panelHeight - PAD - LEFT_TEXT_HEIGHT + 6f);
    }

    /**
     * 创建右上横向分类按钮。
     */
    private void createCategoryButtons()
    {
        List<AgeisSafetyUI.Category> categories = config.getCategories();
        if (categories.isEmpty())
        {
            TooltipMakerAPI empty = panel.createUIElement(rightWidth - 16f, CATEGORY_HEIGHT - 8f, false);
            empty.addPara("尚未配置功能分类", Misc.getGrayColor(), 0f);
            panel.addUIElement(empty).inTL(rightX + 8f, PAD + 8f);
            return;
        }

        float buttonGap = 6f;
        float availableWidth = rightWidth - 16f - buttonGap * (categories.size() - 1);
        float buttonWidth = availableWidth / categories.size();
        for (int i = 0; i < categories.size(); i++)
        {
            AgeisSafetyUI.Category category = categories.get(i);
            TooltipMakerAPI holder = panel.createUIElement(buttonWidth, CATEGORY_HEIGHT - 8f, false);
            ButtonAPI button = holder.addButton(category.getName(), category,
                    Misc.getBasePlayerColor(), Misc.getDarkPlayerColor(),
                    buttonWidth, CATEGORY_HEIGHT - 10f, 0f);
            categoryButtons.put(category, button);
            panel.addUIElement(holder).inTL(rightX + 8f + i * (buttonWidth + buttonGap), PAD + 5f);
        }
    }

    /**
     * 创建右下金额、提交和取消控件。
     */
    private void createActionBar()
    {
        float top = panelHeight - PAD - ACTION_HEIGHT;
        float buttonWidth = 122f;
        float buttonHeight = 40f;
        float amountWidth = Math.max(180f, rightWidth - buttonWidth * 2f - GAP * 3f);

        TooltipMakerAPI amount = panel.createUIElement(amountWidth, ACTION_HEIGHT - 12f, false);
        amount.setParaOrbitronLarge();
        amountLabel = amount.addPara("", Misc.getHighlightColor(), 0f);
        amountLabel.setAlignment(Alignment.LMID);
        panel.addUIElement(amount).inTL(rightX + 12f, top + 16f);

        TooltipMakerAPI submitHolder = panel.createUIElement(buttonWidth, buttonHeight, false);
        submitHolder.setButtonFontOrbitron20Bold();
        submitHolder.addButton("提交", "submit", Misc.getPositiveHighlightColor(),
                Misc.getDarkPlayerColor(), buttonWidth, buttonHeight, 0f);
        panel.addUIElement(submitHolder).inTL(
                rightX + rightWidth - buttonWidth * 2f - GAP - 12f, top + 16f);

        TooltipMakerAPI cancelHolder = panel.createUIElement(buttonWidth, buttonHeight, false);
        cancelHolder.setButtonFontOrbitron20Bold();
        ButtonAPI cancel = cancelHolder.addButton("取消", "cancel", Misc.getBasePlayerColor(),
                Misc.getDarkPlayerColor(), buttonWidth, buttonHeight, 0f);
        cancel.setShortcut(Keyboard.KEY_ESCAPE, true);
        panel.addUIElement(cancelHolder).inTL(rightX + rightWidth - buttonWidth - 12f, top + 16f);
    }

    /**
     * 切换当前功能分类并重建右中滚动内容。
     *
     * @param category 新分类
     */
    private void switchCategory(AgeisSafetyUI.Category category)
    {
        currentCategory = category;
        for (Map.Entry<AgeisSafetyUI.Category, ButtonAPI> entry : categoryButtons.entrySet())
        {
            entry.getValue().setEnabled(entry.getKey() != currentCategory);
        }
        rebuildOptionScroller();
        Global.getSoundPlayer().playUISound("ui_button_pressed", 1f, 0.8f);
    }

    /**
     * 依据当前分类重建右中可滚动选项组件。
     */
    private void rebuildOptionScroller()
    {
        if (optionScroller != null)
        {
            panel.removeComponent(optionScroller);
        }
        optionButtons.clear();

        optionScroller = panel.createUIElement(rightWidth - 16f, optionHeight - 12f, true);
        optionScroller.setParaFontDefault();
        if (currentCategory == null || currentCategory.getOptions().isEmpty())
        {
            optionScroller.addPara("当前分类没有可用选项。", Misc.getGrayColor(), 8f);
        }
        else
        {
            for (AgeisSafetyUI.Option option : currentCategory.getOptions())
            {
                ButtonAPI button = optionScroller.addAreaCheckbox(option.getName(), option,
                        Misc.getBasePlayerColor(), Misc.getDarkPlayerColor(), Misc.getBrightPlayerColor(),
                        rightWidth - 34f, OPTION_BUTTON_HEIGHT, 8f, true);
                button.setChecked(selectedOptions.contains(option));
                optionButtons.put(option, button);

                String amountText = String.format("%,d", option.getAmount());
                optionScroller.addPara(option.getDescription() + "    金额: " + amountText,
                        Color.lightGray, 2f);
                optionScroller.addSpacer(6f);
            }
        }
        panel.addUIElement(optionScroller).inTL(rightX + 8f, optionTop + 6f);
    }

    /**
     * 更新右下金额合计。
     */
    private void updateAmountLabel()
    {
        if (amountLabel == null)
        {
            return;
        }
        long total = getTotalAmount();
        String totalText = String.format("%,d", total);
        amountLabel.setText("金额合计: " + totalText);
        amountLabel.setHighlight(totalText);
        amountLabel.setHighlightColor(total >= 0L
                ? Misc.getHighlightColor() : Misc.getNegativeHighlightColor());
    }

    /**
     * 计算所有已选择选项的金额合计。
     *
     * @return 金额合计
     */
    private long getTotalAmount()
    {
        long total = 0L;
        for (AgeisSafetyUI.Option option : selectedOptions)
        {
            total += option.getAmount();
        }
        return total;
    }

    /**
     * 调用业务提交处理器，并在成功时关闭面板。
     */
    private void submit()
    {
        AgeisSafetyUI.SubmitHandler handler = config.getSubmitHandler();
        boolean accepted = handler == null || handler.submit(
                Collections.unmodifiableList(new ArrayList<AgeisSafetyUI.Option>(selectedOptions)),
                getTotalAmount());
        if (accepted)
        {
            close();
        }
    }

    /**
     * 关闭自定义视觉面板和外层交互对话框。
     */
    private void close()
    {
        if (callbacks != null)
        {
            callbacks.dismissDialog();
        }
        else if (dialog != null)
        {
            dialog.dismiss();
        }
    }

    /**
     * 在根面板局部坐标中绘制带青色边框的矩形区块。
     *
     * @param topLeftX 左侧偏移
     * @param topLeftY 顶部偏移
     * @param width 宽度
     * @param height 高度
     * @param fillColor 填充色
     * @param alpha 透明度
     */
    private void drawPanelBox(float topLeftX, float topLeftY, float width, float height,
            Color fillColor, float alpha)
    {
        float left = position.getX() + topLeftX;
        float bottom = position.getY() + panelHeight - topLeftY - height;
        GL11.glColor4f(fillColor.getRed() / 255f, fillColor.getGreen() / 255f,
                fillColor.getBlue() / 255f, alpha);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(left, bottom);
        GL11.glVertex2f(left + width, bottom);
        GL11.glVertex2f(left + width, bottom + height);
        GL11.glVertex2f(left, bottom + height);
        GL11.glEnd();

        Color border = new Color(55, 150, 180);
        GL11.glLineWidth(1.5f);
        GL11.glColor4f(border.getRed() / 255f, border.getGreen() / 255f,
                border.getBlue() / 255f, alpha * 0.9f);
        GL11.glBegin(GL11.GL_LINE_LOOP);
        GL11.glVertex2f(left, bottom);
        GL11.glVertex2f(left + width, bottom);
        GL11.glVertex2f(left + width, bottom + height);
        GL11.glVertex2f(left, bottom + height);
        GL11.glEnd();
    }

    /**
     * 负责在左上图片区绘制指定贴图。
     */
    private static final class PortraitPlugin extends BaseCustomUIPanelPlugin
    {
        /** 要绘制的贴图；加载失败时为 null。 */
        private final SpriteAPI sprite;

        /** 贴图原始宽度。 */
        private final float spriteWidth;

        /** 贴图原始高度。 */
        private final float spriteHeight;

        /** 图片区当前位置。 */
        private PositionAPI position;

        /**
         * 创建贴图绘制插件。
         *
         * @param spritePath 可被 SettingsAPI 读取的贴图路径
         */
        private PortraitPlugin(String spritePath)
        {
            SpriteAPI loaded = null;
            if (spritePath != null && spritePath.length() > 0)
            {
                try
                {
                    loaded = Global.getSettings().getSprite(spritePath);
                }
                catch (RuntimeException ex)
                {
                    Global.getLogger(PortraitPlugin.class).warn(
                            "Unable to load AgeisSafety portrait: " + spritePath, ex);
                }
            }
            sprite = loaded;
            spriteWidth = sprite == null ? 1f : Math.max(1f, sprite.getWidth());
            spriteHeight = sprite == null ? 1f : Math.max(1f, sprite.getHeight());
        }

        /**
         * 记录 Starsector 创建的图片区面板。
         *
         * @param panel 图片区面板
         */
        private void init(CustomPanelAPI panel)
        {
            position = panel.getPosition();
        }

        /**
         * 更新图片区位置。
         *
         * @param position 图片区位置
         */
        @Override
        public void positionChanged(PositionAPI position)
        {
            this.position = position;
        }

        /**
         * 在图片区绘制等比缩放贴图，或在缺少资源时绘制占位框。
         *
         * @param alphaMult 全局透明度倍率
         */
        @Override
        public void render(float alphaMult)
        {
            if (position == null)
            {
                return;
            }

            if (sprite != null)
            {
                float scale = Math.min(position.getWidth() / spriteWidth,
                        position.getHeight() / spriteHeight);
                sprite.setSize(spriteWidth * scale, spriteHeight * scale);
                sprite.setAlphaMult(alphaMult);
                sprite.renderAtCenter(position.getCenterX(), position.getCenterY());
                return;
            }

            GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glColor4f(0.25f, 0.7f, 0.85f, alphaMult * 0.7f);
            GL11.glLineWidth(2f);
            GL11.glBegin(GL11.GL_LINE_LOOP);
            GL11.glVertex2f(position.getX() + 8f, position.getY() + 8f);
            GL11.glVertex2f(position.getX() + position.getWidth() - 8f, position.getY() + 8f);
            GL11.glVertex2f(position.getX() + position.getWidth() - 8f,
                    position.getY() + position.getHeight() - 8f);
            GL11.glVertex2f(position.getX() + 8f, position.getY() + position.getHeight() - 8f);
            GL11.glEnd();
            GL11.glBegin(GL11.GL_LINES);
            GL11.glVertex2f(position.getX() + 8f, position.getY() + 8f);
            GL11.glVertex2f(position.getX() + position.getWidth() - 8f,
                    position.getY() + position.getHeight() - 8f);
            GL11.glVertex2f(position.getX() + position.getWidth() - 8f, position.getY() + 8f);
            GL11.glVertex2f(position.getX() + 8f, position.getY() + position.getHeight() - 8f);
            GL11.glEnd();
            GL11.glPopAttrib();
        }
    }
}
