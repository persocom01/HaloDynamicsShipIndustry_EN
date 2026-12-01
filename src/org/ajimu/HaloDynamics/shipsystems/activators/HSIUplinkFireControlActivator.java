package org.ajimu.HaloDynamics.shipsystems.activators;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.util.IntervalUtil;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;
import org.ajimu.HaloDynamics.shipsystems.scripts.HSIUplikeFireControl;
import org.lazywizard.lazylib.combat.AIUtils;
import org.magiclib.subsystems.MagicSubsystem;

import java.util.List;

public class HSIUplinkFireControlActivator extends MagicSubsystem {

    public HSIUplinkFireControlActivator(ShipAPI ship) {
        super(ship);
    }

    protected static final float RANGE_BONUS = 30f;

    protected static final float DAMAGE_BONUS = 25f;

    public static final String KEY = "HSI_UplinkControl";

    @Override
    public int getOrder() {
        return 1000;
    }

    @Override
    public float getBaseActiveDuration() {
        return 20f;
    }

    @Override
    public float getBaseCooldownDuration() {
        return 15f;
    }

    @Override
    protected int getMaxCharges() {
        return 1;
    }

    @Override
    public float getOutDuration() {
        return 1f;
    }

    @Override
    public float getInDuration() {
        return 1f;
    }

    @Override
    public float getBaseChargeRechargeDuration() {
        return 30f;
    }

    private IntervalUtil threatChecker = new IntervalUtil(0.05f, 0.1f);

    @Override
    public boolean shouldActivateAI(float amount) {
        boolean shouldDo = false;
        if(!canActivate()) return false;
        threatChecker.advance(amount);
        if(threatChecker.intervalElapsed()&&ship.areAnyEnemiesInRange()){
            float totalDP = 0;
            float engagingDP = 0;
            int num = 0;
            List<ShipAPI> allies = AIUtils.getAlliesOnMap(ship);
            allies.add(ship);
            String key = HSIUplikeFireControl.KEY;
            for(ShipAPI s:allies){
                if(s.isFighter()) continue;
                if(s.isStationModule()) continue;

                float DP = (s.getFleetMember()!=null)?s.getFleetMember().getDeploymentPointsCost():0;
                totalDP+=DP;

                if(s.getCustomData()!=null&&s.getCustomData().containsKey(key)){
                    if(s.getCustomData().get(key) instanceof ShipAPI){
                        if(!((ShipAPI)s.getCustomData().get(key)).equals(ship)){
                            continue;
                        }
                    }
                }
                if(s.areAnyEnemiesInRange()){
                    engagingDP+=0.33f*DP;
                    if(s.equals(ship)){
                        engagingDP+=0.33f*DP;
                    }
                }
                if(s.areSignificantEnemiesInRange()){
                    engagingDP+=0.67f*DP;
                }
                num++;
            }
            if(totalDP == 0) totalDP = 1f;
            shouldDo = num==1||(engagingDP/totalDP)>0.6f;
        }

        return shouldDo;
    }

    @Override
    public void advance(float amount, boolean isPaused) {
        if(!isPaused&&isOn()){
            List<ShipAPI> allies = AIUtils.getAlliesOnMap(ship);
            allies.add(ship);
            String id = KEY+ship.getId();
            float effectLevel = getEffectLevel();
            for(ShipAPI s: allies){
                if(s.isFighter()) continue;
                if(ship.getOwner()==0&&s.isAlly()&&!ship.isAlly()) continue;
                if(ship.getOwner()==0&&!s.isAlly()&&ship.isAlly()) continue;
                if(s.getCustomData()!=null&&s.getCustomData().containsKey(KEY)){
                    if(s.getCustomData().get(KEY) instanceof ShipAPI){
                        if(!((ShipAPI)s.getCustomData().get(KEY)).equals(ship)){
                            continue;
                        }
                    }
                }
                MutableShipStatsAPI Sstats = s.getMutableStats();
                Sstats.getDynamic().getMod(Stats.ELECTRONIC_WARFARE_PENALTY_MOD).modifyMult(id, 0f);
                Sstats.getBallisticWeaponRangeBonus().modifyPercent(id+ship.getName(),RANGE_BONUS*effectLevel);
                Sstats.getEnergyWeaponRangeBonus().modifyPercent(id+ship.getName(),RANGE_BONUS*effectLevel);
                Sstats.getBallisticWeaponDamageMult().modifyPercent(id+ship.getName(),DAMAGE_BONUS*effectLevel);
                Sstats.getEnergyWeaponDamageMult().modifyPercent(id+ship.getName(),DAMAGE_BONUS*effectLevel);
                float accuracy = Sstats.getAutofireAimAccuracy().getModifiedValue();
                float flat = 1f-accuracy;
                Sstats.getAutofireAimAccuracy().modifyFlat(id,flat);
                if(s == Global.getCombatEngine().getPlayerShip()){
                    addStatus();
                }
            }
        }
    }

    protected void addStatus() {
        String content = HSII18nUtil.getShipSystemString("HSIUplinkFireControlContent0");
        Global.getCombatEngine().maintainStatusForPlayerShip("HSIUplinkFireControl0",
                "graphics/icons/hullsys/ammo_feeder.png", HSII18nUtil.getShipSystemString("HSIUplinkFireControlTitle"), content,
                false);
        content = HSII18nUtil.getShipSystemString("HSIUplinkFireControlContent1")+(int)RANGE_BONUS+"%"+"/"+(int)DAMAGE_BONUS+"%";
        Global.getCombatEngine().maintainStatusForPlayerShip("HSIUplinkFireControl1",
                "graphics/icons/hullsys/ammo_feeder.png", HSII18nUtil.getShipSystemString("HSIUplinkFireControlTitle"), content,
                false);
        content = HSII18nUtil.getShipSystemString("HSIUplinkFireControlContent2");
        Global.getCombatEngine().maintainStatusForPlayerShip("HSIUplinkFireControl2",
                "graphics/icons/hullsys/ammo_feeder.png", HSII18nUtil.getShipSystemString("HSIUplinkFireControlTitle"), content,
                false);
    }

    @Override
    public void onFinished() {
        List<ShipAPI> allies = AIUtils.getAlliesOnMap(ship);
        allies.add(ship);
        String id = KEY+ship.getId();
        for(ShipAPI s: allies){
            if(s.isFighter()) continue;
            if(ship.getOwner()==0&&s.isAlly()&&!ship.isAlly()) continue;
            if(ship.getOwner()==0&&!s.isAlly()&&ship.isAlly()) continue;
            MutableShipStatsAPI Sstats = s.getMutableStats();
            Sstats.getDynamic().getMod(Stats.ELECTRONIC_WARFARE_PENALTY_MOD).unmodify(id);
            Sstats.getBallisticWeaponRangeBonus().unmodify(id+ship.getName());
            Sstats.getEnergyWeaponRangeBonus().unmodify(id+ship.getName());
            Sstats.getBallisticWeaponDamageMult().unmodify(id+ship.getName());
            Sstats.getEnergyWeaponDamageMult().unmodify(id+ship.getName());
            Sstats.getAutofireAimAccuracy().unmodify(id);
            if(s.getCustomData()!=null&&s.getCustomData().containsKey(KEY)){
                if(s.getCustomData().get(KEY) instanceof ShipAPI){
                    if(((ShipAPI)s.getCustomData().get(KEY)).equals(ship)){
                        s.setCustomData(KEY,null);
                    }
                }
            }
            if(s == Global.getCombatEngine().getPlayerShip()){
                addStatus();
            }
        }
    }

    @Override
    public String getDisplayText() {
        return HSII18nUtil.getShipSystemString("HSIUFCAName");
    }
}
