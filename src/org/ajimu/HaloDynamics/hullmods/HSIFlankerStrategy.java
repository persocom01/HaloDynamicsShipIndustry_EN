package org.ajimu.HaloDynamics.hullmods;

import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipCommand;
import com.fs.starfarer.api.util.Misc;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.combat.AIUtils;

import java.util.List;

public class HSIFlankerStrategy extends BaseHullMod{

    @Override
    public void advanceInCombat(ShipAPI ship, float amount) {
        if(Math.random()>=0.95f){
            List<MissileAPI> mList = AIUtils.getNearbyEnemyMissiles(ship,700f);
            for(MissileAPI m:mList){
                if(m.isFlare()) continue;
                if(m.isDecoyFlare())continue;
                if(Math.abs(MathUtils.getShortestRotation(Misc.getAngleInDegrees(ship.getLocation(),m.getLocation()),ship.getFacing()))<=60f){
                    ship.giveCommand(ShipCommand.FIRE,mList.get(0).getLocation(),0);
                }
            }

        }
    }
}
