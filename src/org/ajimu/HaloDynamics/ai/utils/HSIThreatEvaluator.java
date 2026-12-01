package org.ajimu.HaloDynamics.ai.utils;

import java.util.List;

public interface HSIThreatEvaluator {
    //返回每 0.05秒 的累计伤害
    public List<Float> getThreatTimeStamp();

    public void advance(float amount);
}
