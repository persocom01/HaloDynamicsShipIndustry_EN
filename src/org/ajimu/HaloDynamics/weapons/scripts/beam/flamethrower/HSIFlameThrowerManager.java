package org.ajimu.HaloDynamics.weapons.scripts.beam.flamethrower;

import org.boxutil.base.SimpleParticleControlData;
import org.boxutil.base.api.RenderDataAPI;
import org.jetbrains.annotations.NotNull;

public class HSIFlameThrowerManager extends SimpleParticleControlData {

    private boolean controlDone = false;

    public HSIFlameThrowerManager(int maxParticles, float maxDur, float dataDur, boolean ignorePaused){
        super(maxParticles, maxDur, dataDur, ignorePaused, false);
    }

    public boolean controlIsDone(@NotNull RenderDataAPI renderEntity) {
        return controlDone;
    }

    public void setControlDone(boolean controlDone) {
        this.controlDone = controlDone;
    }

}
