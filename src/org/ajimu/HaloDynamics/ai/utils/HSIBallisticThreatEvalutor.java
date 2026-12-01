package org.ajimu.HaloDynamics.ai.utils;

import com.fs.starfarer.api.combat.ShipAPI;

import java.util.List;

public class HSIBallisticThreatEvalutor implements HSIThreatEvaluator{
    private ShipAPI ship;

    public HSIBallisticThreatEvalutor(ShipAPI ship){
        this.ship = ship;

    }
                                      @Override
    public List<Float> getThreatTimeStamp() {
        return List.of();
    }

    @Override
    public void advance(float amount) {

    }
}
