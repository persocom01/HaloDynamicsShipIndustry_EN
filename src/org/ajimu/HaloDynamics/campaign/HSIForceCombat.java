package org.ajimu.HaloDynamics.campaign;

import com.fs.starfarer.api.impl.campaign.FleetInteractionDialogPluginImpl;
import com.fs.starfarer.api.impl.campaign.rulecmd.HSISAFID;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;

public class HSIForceCombat extends HSISAFID {
    protected boolean shownTooLargeToRetreatMessage;

    public HSIForceCombat() {
        this((FleetInteractionDialogPluginImpl.FIDConfig) null);
    }

    public HSIForceCombat(FleetInteractionDialogPluginImpl.FIDConfig params) {
        super(params);
        this.shownTooLargeToRetreatMessage = true;

    }
    protected void updatePreCombat() {                                                                     
        this.options.clearOptions();                                                                        
        this.options.addOption(HSII18nUtil.getCampaignString("HSITC0FightOption"), OptionId.CONTINUE_INTO_BATTLE, null);
    }


    protected void updateEngagementChoice(boolean withText) {
        this.options.addOption(HSII18nUtil.getCampaignString("HSITC0FightEngagement"), OptionId.CLEAN_DISENGAGE, null);
        //goToEncounterEndPath();               
    }

}



