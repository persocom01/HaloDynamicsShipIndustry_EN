package org.ajimu.HaloDynamics.campaign.HSIExpectedReality;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.impl.campaign.missions.hub.HubMissionWithSearch;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.campaign.HSITTMission.HSITTMissionIntel;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;

import java.awt.*;

public class HSIExpectedRealityTravelMissionIntel extends HubMissionWithSearch {
    public static float MISSION_DAYS = 30f;

    public enum Stage {
        MISSION_START,
        OUT_TIME_END,
        SAVED_END,
        PERSEAN_CRISIS_END
    }
    protected SectorEntityToken kazeron;
    protected StarSystemAPI system = null;



    @Override
    protected boolean create(MarketAPI createdAt, boolean barEvent) {//当任务被创建时自动调用
        setStartingStage(Stage.MISSION_START);

        addSuccessStages(Stage.SAVED_END);

        addSuccessStages(Stage.PERSEAN_CRISIS_END);

        addFailureStages(Stage.OUT_TIME_END);

        if (!setGlobalReference("$HSIExpectedRealityTravel_ref")) {
            return false;
        }

        MarketAPI kazeron_market =  Global.getSector().getEconomy().getMarket("kazeron");
        //Global.getLogger(this.getClass()).info("kazeron is "+kazeron_market);

        if(kazeron_market == null) return false;

        kazeron = kazeron_market.getPrimaryEntity();

        system = kazeron.getStarSystem();

        makeImportant(kazeron, "$HSITC2Visit", HSITTMissionIntel.Stage.MISSION_START);

        setStageOnGlobalFlag(Stage.OUT_TIME_END, "$HSITC2FailedArriveOnTime");

        setStageOnGlobalFlag(Stage.SAVED_END, "$HSITC2Finished");

        setStageOnGlobalFlag(Stage.PERSEAN_CRISIS_END, "$HSITC2PerseanCrisisFinished");

        setTimeLimit(Stage.MISSION_START, MISSION_DAYS, system);

        return true;
    }



    protected void updateInteractionDataImpl() {//当任务被手动刷新时（例如在rules里使用Call XXXXX updateData）时调用
        if (getCurrentStage() != null) {

            set("$HSI_ExpectedRealityTravel_stage", ((Enum<?>)getCurrentStage()).name());

        }

        set("$HSI_ExpectedRealityTravel_starName", system.getNameWithNoType());

        set("$HSI_ExpectedRealityTravel_systemName", system.getNameWithLowercaseTypeShort());

        set("$HSI_ExpectedRealityTravel_dist", getDistanceLY(kazeron));
    }



    @Override
    public void addDescriptionForNonEndStage(TooltipMakerAPI info, float width, float height) {
        float opad = 10f;
        Color h = Misc.getHighlightColor();
        if (currentStage == Stage.MISSION_START) {
            info.addPara(HSII18nUtil.getCampaignString("HSI_ExpectedRealityTravelMission_NextStep"), opad);
        } else if (currentStage == Stage.SAVED_END) {
            info.addPara(HSII18nUtil.getCampaignString("HSI_ExpectedRealityTravelMission_NextStep2"), opad);
        }else if (currentStage == Stage.OUT_TIME_END) {
            info.addPara(HSII18nUtil.getCampaignString("HSI_ExpectedRealityTravelMission_NextStep3"), opad);
        }else if(currentStage == Stage.PERSEAN_CRISIS_END){
            info.addPara(HSII18nUtil.getCampaignString("HSI_ExpectedReality_PerseanCrisis_End"), opad);
        }
    }

    @Override
    public void createSmallDescription(TooltipMakerAPI info, float width, float height) {
        Color h = Misc.getHighlightColor();
        Color g = Misc.getGrayColor();
        float pad = 3f;
        float opad = 10f;

        addDescriptionForCurrentStage(info, width, height);

        addBulletPoints(info, ListInfoMode.IN_DESC);
    }

    @Override
    protected void advanceImpl(float amount) {
        super.advanceImpl(amount);
    }

    @Override
    public boolean addNextStepText(TooltipMakerAPI info, Color tc, float pad) {
        Color h = Misc.getHighlightColor();
        if (currentStage == Stage.MISSION_START) {
            if (system!=null&&system.isCurrentLocation()) {
                info.addPara(HSII18nUtil.getCampaignString("HSI_ExpectedRealityTravelMission_NextStep"), tc, pad);
            }
            return true;
        } else if (currentStage == Stage.SAVED_END) {
            info.addPara(HSII18nUtil.getCampaignString("HSI_ExpectedRealityTravelMission_NextStep2"), tc, pad);
            return true;
        } else if (currentStage == Stage.OUT_TIME_END) {
            info.addPara(HSII18nUtil.getCampaignString("HSI_ExpectedRealityTravelMission_NextStep3"), tc, pad);
            return true;
        }
        return false;
    }

    @Override
    public String getBaseName() {//在各处显示给玩家看的任务名称，可自定义
        if(currentStage.equals(Stage.SAVED_END)||currentStage.equals(Stage.PERSEAN_CRISIS_END)){
            return HSII18nUtil.getCampaignString("HSI_ExpectedRealityMission_Name");
        }
        return HSII18nUtil.getCampaignString("HSI_ExpectedRealityTravelMission_Name");
    }
    @Override
    public void addDescriptionForCurrentStage(TooltipMakerAPI info, float width, float height) {
        float opad = 10f;
        String text = getStageDescriptionText();
        if (text != null) {
            info.addPara(text, opad);
        } else {
            addDescriptionForNonEndStage(info,width,height);
        }
    }
    @Override
    public String getIcon() {
        return Global.getSector().getFaction("HSI").getCrest();
    }
}
