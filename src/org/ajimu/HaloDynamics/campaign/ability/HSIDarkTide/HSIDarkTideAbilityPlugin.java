package org.ajimu.HaloDynamics.campaign.ability.HSIDarkTide;

import com.fs.starfarer.api.impl.campaign.abilities.BaseDurationAbility;

public class HSIDarkTideAbilityPlugin extends BaseDurationAbility{

    @Override
    protected void activateImpl() {
    
    }

    @Override
    protected void applyEffect(float amount, float level) {
        
    }

    @Override
    protected void cleanupImpl() {

    }

    @Override
    protected void deactivateImpl() {
        cleanupImpl();
    }

}
