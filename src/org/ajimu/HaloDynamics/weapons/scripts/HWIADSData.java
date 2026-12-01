package org.ajimu.HaloDynamics.weapons.scripts;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import org.boxutil.util.CalculateUtil;
import org.lazywizard.lazylib.MathUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class HWIADSData{
    protected final float _TIMESTAMP;
    public static final String KEY = "HWI_ADS_DATA";

    public static class HWIADSDataUnit{
        public DamagingProjectileAPI proj;
        public float threat;

        public HWIADSDataUnit(DamagingProjectileAPI proj,float threat){
            this.proj = proj;
            this.threat = threat;
        }
    }

    public HWIADSData(float engineTime){
        _TIMESTAMP = engineTime;
    }

    public List<HWIADSDataUnit> dataUnits = new ArrayList<>();

    public static HWIADSData generateADSData(ShipAPI ship, CombatEngineAPI engine){
        if(ship.getCustomData()!=null&&ship.getCustomData().containsKey(KEY)){
            if(((HWIADSData)ship.getCustomData().get(KEY)).getTimestamp()==getTime(engine)){
                return (HWIADSData)ship.getCustomData().get(KEY);
            }else{
                ship.removeCustomData(KEY);
                HWIADSData data = scanADSData(ship,engine);
                ship.setCustomData(KEY,data);
                return data;
            }
        }else{
            HWIADSData data = scanADSData(ship,engine);
            ship.setCustomData(KEY,data);
            return data;
        }
    }

    public static HWIADSData scanADSData(ShipAPI ship,CombatEngineAPI engine){
        HWIADSData data = new HWIADSData(getTime(engine));
        int owner = ship.getOwner();
        for(DamagingProjectileAPI proj:engine.getProjectiles()){
            if(proj.getOwner() == owner) continue;
            float disSq = MathUtils.getDistanceSquared(proj.getLocation(),ship.getLocation());
            if(disSq>=(ship.getCollisionRadius()+1000f)*(ship.getCollisionRadius()+1000f)) continue;
            if(CalculateUtil.checkIntersectionRayCircle(proj.getLocation(),proj.getFacing(),ship.getLocation(),ship.getCollisionRadius()+100f)){
                data.dataUnits.add(new HWIADSDataUnit(proj,(float) (Math.sqrt(disSq)*proj.getDamage().getDamage())));
            }
        }
        data.dataUnits.sort(new Comparator<HWIADSDataUnit>() {
            @Override
            public int compare(HWIADSDataUnit o1, HWIADSDataUnit o2) {
                return (int)Math.signum(o1.threat-o2.threat);
            }
        });
        return null;
    }

    public static float getTime(CombatEngineAPI engine){
        return engine.getTotalElapsedTime(false);
    }

    public float getTimestamp(){
        return _TIMESTAMP;
    }


}
