package org.ajimu.HaloDynamics.shipsystems.scripts;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipCommand;
import com.fs.starfarer.api.impl.combat.BaseShipSystemScript;
import com.fs.starfarer.api.util.Misc;
import org.lazywizard.lazylib.MathUtils;

public class HSIDreadnoughtCharge extends BaseShipSystemScript {
    private static float SPEED_BOOST = 300f;

    private ShipAPI ship;
    private static final float DAMAGE_PER_SIZE = 0.25f;

    @Override
    public void apply(MutableShipStatsAPI stats, String id, State state, float effectLevel) {
        if(stats.getEntity() instanceof ShipAPI){
            ship =(ShipAPI) stats.getEntity();
        }else{
            return;
        }

        if(ship.getShipTarget()!=null){
            float diff = MathUtils.getShortestRotation(ship.getFacing(), Misc.getAngleInDegrees(ship.getLocation(),ship.getShipTarget().getLocation()));
            if(Math.abs(diff)>5f){
                if(diff<0){
                    ship.giveCommand(ShipCommand.TURN_LEFT,null,0);
                }else{
                    ship.giveCommand(ShipCommand.TURN_RIGHT,null,0);
                }
            }
        }
        stats.getMaxSpeed().modifyFlat(id,SPEED_BOOST*effectLevel);
        stats.getAcceleration().modifyPercent(id,SPEED_BOOST*effectLevel);
        stats.getDamageToFrigates().modifyMult(id,1f+DAMAGE_PER_SIZE*1);
        stats.getDamageToDestroyers().modifyMult(id,1f+DAMAGE_PER_SIZE*2);
        stats.getDamageToCruisers().modifyMult(id,1f+DAMAGE_PER_SIZE*3);
        stats.getDamageToCapital().modifyMult(id,1f+DAMAGE_PER_SIZE*4);
        stats.getDamageToFighters().modifyMult(id,1f+DAMAGE_PER_SIZE*4);
    }

    @Override
    public void unapply(MutableShipStatsAPI stats, String id) {
        stats.getMaxSpeed().unmodify(id);
        stats.getAcceleration().unmodify(id);
        stats.getDamageToFighters().unmodify(id);
        stats.getDamageToFrigates().unmodify(id);
        stats.getDamageToDestroyers().unmodify(id);
        stats.getDamageToCruisers().unmodify(id);
        stats.getDamageToCapital().unmodify(id);
    }
}
