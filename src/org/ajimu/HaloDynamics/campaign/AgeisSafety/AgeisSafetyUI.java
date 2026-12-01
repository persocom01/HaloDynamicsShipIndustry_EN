package org.ajimu.HaloDynamics.campaign.AgeisSafety;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;

/**
 * “安全协议”生涯界面的公开入口。
 *
 * 该类只负责保存运行时配置、安装悬浮球脚本以及主动打开主面板。调用方应在每次载入存档时
 * 调用 {@link #install()}；安装过程会检查重复实例，不会在同一存档中重复添加监听器。
 */
public final class AgeisSafetyUI
{
    /** 默认左上贴图，可通过 {@link Config#setPortraitSpritePath(String)} 替换。 */
    public static final String DEFAULT_PORTRAIT = "graphics/portraits/portraits_HSI_01.png";

    /** 当前运行时配置。配置本身不写入存档，具体选择由业务回调处理。 */
    private static Config config = createDefaultConfig();

    /** 工具类不允许实例化。 */
    private AgeisSafetyUI()
    {
    }

    /**
     * 设置主面板配置。
     *
     * @param newConfig 非空配置；通常应在 {@link #install()} 之前设置
     */
    public static void configure(Config newConfig)
    {
        if (newConfig == null)
        {
            throw new IllegalArgumentException("AgeisSafety UI config must not be null");
        }
        config = newConfig;
    }

    /**
     * 获取当前主面板配置。
     *
     * @return 当前配置
     */
    public static Config getConfig()
    {
        return config;
    }

    /**
     * 在当前生涯中安装悬浮球。
     *
     * 悬浮球和监听器均为瞬态对象，因此调用方需要在每次 onGameLoad 时调用本方法。位置数据
     * 则保存在 SectorAPI.persistentData 中，会随当前存档保存。
     */
    public static void install()
    {
        if (Global.getSector() == null)
        {
            Global.getLogger(AgeisSafetyUI.class).warn("Cannot install AgeisSafety UI before the sector exists");
            return;
        }

        for (EveryFrameScript script : Global.getSector().getTransientScripts())
        {
            if (script instanceof AgeisSafetyCampaignWidget)
            {
                return;
            }
        }

        Global.getSector().addTransientScript(new AgeisSafetyCampaignWidget());
    }

    /**
     * 尝试立即打开主面板。
     *
     * @return 面板是否成功打开
     */
    public static boolean show()
    {
        if (Global.getSector() == null || Global.getSector().getCampaignUI() == null)
        {
            return false;
        }
        if (Global.getSector().getCampaignUI().isShowingDialog())
        {
            return false;
        }
        return Global.getSector().getCampaignUI().showInteractionDialog(
                new AgeisSafetyInteractionDialog(config), Global.getSector().getPlayerFleet());
    }

    /**
     * 创建不产生玩法效果的示例配置。
     *
     * 示例条目仅用于验证分类切换、滚动、金额统计和提交按钮。正式使用时应由调用方替换。
     *
     * @return 示例配置
     */
    public static Config createDefaultConfig()
    {
        Config result = new Config();
        result.setPortraitSpritePath(DEFAULT_PORTRAIT);
        result.setLeftText("安全协议终端\n\n请选择右侧的功能分类与服务项目。当前内容为 UI 示例，不会修改存档玩法数据。");

        List<Option> basicOptions = new ArrayList<Option>();
        for (int i = 1; i <= 12; i++)
        {
            basicOptions.add(new Option("demo_basic_" + i, "示例选项 " + i,
                    "用于验证可滚动选项区域的占位说明。", i * 1000L));
        }
        result.addCategory(new Category("demo_basic", "基础分类", basicOptions));

        List<Option> advancedOptions = new ArrayList<Option>();
        for (int i = 1; i <= 6; i++)
        {
            advancedOptions.add(new Option("demo_advanced_" + i, "进阶选项 " + i,
                    "用于验证分类切换与选择状态隔离的占位说明。", i * 2500L));
        }
        result.addCategory(new Category("demo_advanced", "进阶分类", advancedOptions));
        return result;
    }

    /**
     * 提交主面板选择时的业务回调。
     */
    public interface SubmitHandler
    {
        /**
         * 处理玩家提交的选项。
         *
         * @param selectedOptions 已选择选项的只读快照
         * @param totalAmount 所有已选择选项的金额合计
         * @return true 表示提交成功并关闭面板，false 表示保留面板
         */
        boolean submit(List<Option> selectedOptions, long totalAmount);
    }

    /**
     * 主面板配置。
     */
    public static final class Config
    {
        /** 左上贴图的资源路径。 */
        private String portraitSpritePath = DEFAULT_PORTRAIT;

        /** 左下说明文字。 */
        private String leftText = "";

        /** 右上功能分类。 */
        private final List<Category> categories = new ArrayList<Category>();

        /** 提交选择时调用的业务处理器。 */
        private SubmitHandler submitHandler;

        /**
         * 获取左上贴图路径。
         *
         * @return 贴图路径；null 或空字符串表示绘制占位框
         */
        public String getPortraitSpritePath()
        {
            return portraitSpritePath;
        }

        /**
         * 设置左上贴图路径。
         *
         * @param portraitSpritePath 可被 SettingsAPI.getSprite(String) 读取的资源路径
         * @return 当前配置，便于链式调用
         */
        public Config setPortraitSpritePath(String portraitSpritePath)
        {
            this.portraitSpritePath = portraitSpritePath;
            return this;
        }

        /**
         * 获取左下说明文字。
         *
         * @return 说明文字
         */
        public String getLeftText()
        {
            return leftText;
        }

        /**
         * 设置左下说明文字。
         *
         * @param leftText 说明文字
         * @return 当前配置，便于链式调用
         */
        public Config setLeftText(String leftText)
        {
            this.leftText = leftText == null ? "" : leftText;
            return this;
        }

        /**
         * 添加一个功能分类。
         *
         * @param category 非空分类
         * @return 当前配置，便于链式调用
         */
        public Config addCategory(Category category)
        {
            if (category == null)
            {
                throw new IllegalArgumentException("AgeisSafety category must not be null");
            }
            categories.add(category);
            return this;
        }

        /**
         * 获取功能分类的只读视图。
         *
         * @return 分类列表
         */
        public List<Category> getCategories()
        {
            return Collections.unmodifiableList(categories);
        }

        /**
         * 设置提交业务处理器。
         *
         * @param submitHandler 提交回调；null 表示仅关闭面板
         * @return 当前配置，便于链式调用
         */
        public Config setSubmitHandler(SubmitHandler submitHandler)
        {
            this.submitHandler = submitHandler;
            return this;
        }

        /**
         * 获取提交业务处理器。
         *
         * @return 提交回调，可能为 null
         */
        public SubmitHandler getSubmitHandler()
        {
            return submitHandler;
        }
    }

    /**
     * 一个右上功能分类。
     */
    public static final class Category
    {
        /** 分类稳定标识符。 */
        private final String id;

        /** 分类按钮文字。 */
        private final String name;

        /** 分类内的选项。 */
        private final List<Option> options;

        /**
         * 创建功能分类。
         *
         * @param id 稳定且非空的分类标识符
         * @param name 分类按钮文字
         * @param options 分类内选项
         */
        public Category(String id, String name, List<Option> options)
        {
            if (id == null || id.length() == 0)
            {
                throw new IllegalArgumentException("AgeisSafety category id must not be empty");
            }
            this.id = id;
            this.name = name == null ? id : name;
            this.options = options == null
                    ? new ArrayList<Option>() : new ArrayList<Option>(options);
        }

        /**
         * 获取分类标识符。
         *
         * @return 分类标识符
         */
        public String getId()
        {
            return id;
        }

        /**
         * 获取分类按钮文字。
         *
         * @return 分类名称
         */
        public String getName()
        {
            return name;
        }

        /**
         * 获取选项的只读视图。
         *
         * @return 分类选项
         */
        public List<Option> getOptions()
        {
            return Collections.unmodifiableList(options);
        }
    }

    /**
     * 右中滚动列表内的一个可选项目。
     */
    public static final class Option
    {
        /** 选项稳定标识符。 */
        private final String id;

        /** 选项标题。 */
        private final String name;

        /** 选项说明。 */
        private final String description;

        /** 选项金额。 */
        private final long amount;

        /**
         * 创建可选项目。
         *
         * @param id 稳定且非空的选项标识符
         * @param name 显示标题
         * @param description 显示说明
         * @param amount 金额，可为负数
         */
        public Option(String id, String name, String description, long amount)
        {
            if (id == null || id.length() == 0)
            {
                throw new IllegalArgumentException("AgeisSafety option id must not be empty");
            }
            this.id = id;
            this.name = name == null ? id : name;
            this.description = description == null ? "" : description;
            this.amount = amount;
        }

        /**
         * 获取选项标识符。
         *
         * @return 选项标识符
         */
        public String getId()
        {
            return id;
        }

        /**
         * 获取显示标题。
         *
         * @return 标题
         */
        public String getName()
        {
            return name;
        }

        /**
         * 获取显示说明。
         *
         * @return 说明
         */
        public String getDescription()
        {
            return description;
        }

        /**
         * 获取选项金额。
         *
         * @return 金额
         */
        public long getAmount()
        {
            return amount;
        }
    }
}
