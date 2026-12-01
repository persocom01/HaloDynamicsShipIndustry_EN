package com.fs.starfarer.api.impl.campaign.rulecmd;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.scripts.HSICampaignScript;

import java.util.List;
import java.util.Map;

//不允许延时的指令有参数

public class HSIAddDelayedFire extends BaseCommandPlugin{
    public boolean execute(String ruleId, InteractionDialogAPI dialog, List<Misc.Token> params,
                           Map<String, MemoryAPI> memoryMap) {
        String nextRuleId = params.get(0).getString(memoryMap);
        float time = params.get(1).getFloat(memoryMap);
        HSICampaignScript.getInstance(Global.getSector()).addDelayFireRequest(nextRuleId,dialog, "\"\"",memoryMap,time);
        Global.getLogger(this.getClass()).info("Added Delayed Fire");
        dialog.getOptionPanel().clearOptions();
        return false;
    }
}
