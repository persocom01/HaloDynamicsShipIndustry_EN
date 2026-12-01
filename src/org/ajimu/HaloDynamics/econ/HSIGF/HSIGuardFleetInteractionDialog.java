package org.ajimu.HaloDynamics.econ.HSIGF;

import com.fs.starfarer.api.impl.campaign.FleetInteractionDialogPluginImpl;

public class HSIGuardFleetInteractionDialog extends FleetInteractionDialogPluginImpl {

    public HSIGuardFleetInteractionDialog() {
        super(null);
        context = new HSIGuardFleetContext();
    }

}
