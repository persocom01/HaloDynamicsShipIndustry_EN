package org.ajimu.HaloDynamics.shipsystems.activators;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatFleetManagerAPI;
import com.fs.starfarer.api.combat.FighterWingAPI;
import com.fs.starfarer.api.combat.HullModEffect;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.util.IntervalUtil;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;
import org.ajimu.HaloDynamics.shipsystems.scripts.HSIDeckLoadStrike;
import org.lazywizard.lazylib.combat.AIUtils;
import org.magiclib.subsystems.MagicSubsystem;

import java.util.ArrayList;
import java.util.List;

public class HSIDeckLoadStrikeActivator extends MagicSubsystem {

    public HSIDeckLoadStrikeActivator(ShipAPI ship) {
        super(ship);
    }

    private boolean once = true;

    @Override
    public int getOrder() {
        return 1000;
    }


    @Override
    public float getBaseActiveDuration() {
        return 0.5f;
    }

    @Override
    public float getBaseCooldownDuration() {
        return 360f;
    }

    @Override
    protected int getMaxCharges() {
        return 0;
    }

    @Override
    public float getOutDuration() {
        return 0.1f;
    }

    @Override
    public float getInDuration() {
        return 0.1f;
    }

    @Override
    public float getBaseChargeRechargeDuration() {
        return 1f;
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
            for(ShipAPI s:allies){
                if(s.isFighter()) continue;
                if(s.isStationModule()) continue;

                float DP = (s.getFleetMember()!=null)?s.getFleetMember().getDeploymentPointsCost():0;
                totalDP+=DP;

                if(s.hasListenerOfClass(HSIDeckLoadStrike.HSIDLSTimer.class)) continue;

                if(s.areAnyEnemiesInRange()){
                    engagingDP+=0.33f*DP;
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
        if(!isPaused&&isOn()&&getEffectLevel()>=1){
            if(!once) return;
            List<ShipAPI> allies = AIUtils.getAlliesOnMap(ship);
            allies.add(ship);
            CombatFleetManagerAPI manager = Global.getCombatEngine().getFleetManager(ship.getOwner());
            manager.setSuppressDeploymentMessages(true);
            for(ShipAPI s: allies){
                if(s.isFighter()) continue;
                if(s.getHullSpec().getFighterBays()<=0) continue;
                if(!s.getHullSpec().getBaseHullId().startsWith("HSI_")) continue;
                if(ship.getOwner()==0&&s.isAlly()&&!ship.isAlly()) continue;
                if(ship.getOwner()==0&&!s.isAlly()&&ship.isAlly()) continue;
                if(ship.hasListenerOfClass(HSIDeckLoadStrike.HSIDLSTimer.class)) continue;

                List<HullModEffect> mods = new ArrayList<>();
                for(String mod:ship.getVariant().getHullMods()){
                    if(Global.getSettings().getHullModSpec(mod)!=null&&Global.getSettings().getHullModSpec(mod).getEffect()!=null){
                        mods.add(Global.getSettings().getHullModSpec(mod).getEffect());
                    }
                }
                for(FighterWingAPI wing:s.getAllWings()){
                    if(wing.getSource()!=null){
                        FighterWingSpecAPI spec = wing.getSpec();
                        if(!spec.getId().endsWith("_wing")){
                            continue;
                        }
                        float facing = wing.getSource().getWeaponSlot().computeMidArcAngle(s);

                        ShipAPI f = manager.spawnShipOrWing(spec.getId(),wing.getSource().getWeaponSlot().computePosition(s),facing);
                        if(!f.isFighter()){
                            Global.getCombatEngine().removeEntity(f);
                        }
                        if(f.isFighter()&&f.getWing()!=null){
                            for(ShipAPI fighter:f.getWing().getWingMembers()){
                                fighter.setAlly(s.isAlly());
                                fighter.setOwner(s.getOwner());
                                fighter.setFacing(facing);
                                fighter.turnOnTravelDrive(2f);
                                for(HullModEffect effects:mods){
                                    effects.applyEffectsToFighterSpawnedByShip(fighter,s,"HSIDLS_SystemTrigger");
                                }
                            }
                        }
                    }
                }
                s.addListener(new HSIDeckLoadStrike.HSIDLSTimer(s));
            }
            manager.setSuppressDeploymentMessages(false);
            once = false;
        }
    }

    @Override
    public void onFinished() {
        super.onFinished();
        once = true;
    }

    @Override
    public String getDisplayText() {
        return HSII18nUtil.getShipSystemString("HSIDLSAName");
    }
}
