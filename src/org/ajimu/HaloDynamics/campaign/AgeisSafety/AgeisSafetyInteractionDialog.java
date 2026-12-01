package org.ajimu.HaloDynamics.campaign.AgeisSafety;

import java.util.Map;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CustomUIPanelPlugin;
import com.fs.starfarer.api.campaign.CustomVisualDialogDelegate;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.EngagementResultAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;

/**
 * 为“安全协议”主面板提供一个生涯交互对话框宿主。
 *
 * Starsector 0.98a 的自定义视觉面板必须由 InteractionDialogAPI 打开，因此该类先创建一个轻量交互
 * 对话框，再立即显示真正的自定义视觉面板。
 */
public final class AgeisSafetyInteractionDialog implements InteractionDialogPlugin
{
    /** 主面板配置。 */
    private final AgeisSafetyUI.Config config;

    /** 当前交互对话框。 */
    private InteractionDialogAPI dialog;

    /**
     * 创建主面板宿主。
     *
     * @param config 主面板配置
     */
    public AgeisSafetyInteractionDialog(AgeisSafetyUI.Config config)
    {
        this.config = config;
    }

    /**
     * 初始化交互并打开自定义视觉面板。
     *
     * @param dialog 当前交互对话框
     */
    @Override
    public void init(InteractionDialogAPI dialog)
    {
        this.dialog = dialog;
        dialog.getOptionPanel().clearOptions();
        dialog.hideTextPanel();

        float width = Math.max(720f, Math.min(1080f, Global.getSettings().getScreenWidth() - 80f));
        float height = Math.max(520f, Math.min(680f, Global.getSettings().getScreenHeight() - 80f));
        AgeisSafetyPanelPlugin panelPlugin = new AgeisSafetyPanelPlugin(config, dialog);
        dialog.showCustomVisualDialog(width, height,
                new PanelDelegate(panelPlugin, dialog));
    }

    /**
     * 处理宿主对话框选项；当前宿主不创建普通选项。
     *
     * @param optionText 选项文字
     * @param optionData 选项数据
     */
    @Override
    public void optionSelected(String optionText, Object optionData)
    {
        if (dialog != null)
        {
            dialog.dismiss();
        }
    }

    /**
     * 处理选项悬停；当前宿主不创建普通选项。
     *
     * @param optionText 选项文字
     * @param optionData 选项数据
     */
    @Override
    public void optionMousedOver(String optionText, Object optionData)
    {
    }

    /**
     * 宿主对话框没有逐帧逻辑。
     *
     * @param amount 本帧时间
     */
    @Override
    public void advance(float amount)
    {
    }

    /**
     * 主面板不进入战斗。
     *
     * @param battleResult 战斗结果
     */
    @Override
    public void backFromEngagement(EngagementResultAPI battleResult)
    {
    }

    /**
     * 获取交互上下文。
     *
     * @return 当前配置
     */
    @Override
    public Object getContext()
    {
        return config;
    }

    /**
     * 主面板不使用规则系统内存映射。
     *
     * @return null
     */
    @Override
    public Map<String, MemoryAPI> getMemoryMap()
    {
        return null;
    }

    /**
     * 把 Starsector 创建的面板和关闭回调传递给主面板插件。
     */
    private static final class PanelDelegate implements CustomVisualDialogDelegate
    {
        /** 主面板插件。 */
        private final AgeisSafetyPanelPlugin panelPlugin;

        /** 外层交互对话框。 */
        private final InteractionDialogAPI dialog;

        /**
         * 创建视觉面板委托。
         *
         * @param panelPlugin 主面板插件
         * @param dialog 外层交互对话框
         */
        private PanelDelegate(AgeisSafetyPanelPlugin panelPlugin, InteractionDialogAPI dialog)
        {
            this.panelPlugin = panelPlugin;
            this.dialog = dialog;
        }

        /**
         * 初始化实际面板内容。
         *
         * @param panel Starsector 创建的根面板
         * @param callbacks 自定义视觉面板回调
         */
        @Override
        public void init(CustomPanelAPI panel, DialogCallbacks callbacks)
        {
            panelPlugin.init(panel, callbacks);
        }

        /**
         * 获取主面板插件。
         *
         * @return 主面板插件
         */
        @Override
        public CustomUIPanelPlugin getCustomPanelPlugin()
        {
            return panelPlugin;
        }

        /**
         * 关闭背景噪点，保持贴图与文字清晰。
         *
         * @return 0
         */
        @Override
        public float getNoiseAlpha()
        {
            return 0f;
        }

        /**
         * 委托没有额外逐帧逻辑。
         *
         * @param amount 本帧时间
         */
        @Override
        public void advance(float amount)
        {
        }

        /**
         * 确保自定义视觉面板关闭后外层交互对话框也关闭。
         *
         * @param option 关闭选项编号
         */
        @Override
        public void reportDismissed(int option)
        {
            if (dialog != null)
            {
                dialog.dismiss();
            }
        }
    }
}
