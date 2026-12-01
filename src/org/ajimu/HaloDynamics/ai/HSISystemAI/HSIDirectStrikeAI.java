package org.ajimu.HaloDynamics.ai.HSISystemAI;

import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.impl.campaign.ids.Personalities;
import com.fs.starfarer.api.util.IntervalUtil;
import org.ajimu.HaloDynamics.hullmods.HSITurbulanceShieldListenerV2;
import org.lazywizard.lazylib.combat.AIUtils;
import org.lwjgl.util.vector.Vector2f;

public class HSIDirectStrikeAI implements ShipSystemAIScript {

    private ShipAPI ship;
    private CombatEngineAPI engine;
    private ShipSystemAPI system;
    private ShipwideAIFlags flags;

    private float COMBAT_RANGE;

    private String personality;

    private IntervalUtil thinkInterval = new IntervalUtil(0.1f,0.1f);

    private boolean hasShield = false;

    private HSITurbulanceShieldListenerV2 shield = null;

    public void init(ShipAPI ship, ShipSystemAPI system, ShipwideAIFlags flags, CombatEngineAPI engine) {
        this.ship = ship;
        this.engine = engine;
        this.flags = flags;
        this.system = system;

        if(ship.getCaptain() == null){
            personality = Personalities.STEADY;
        }else{
            personality = ship.getCaptain().getPersonalityAPI().getId();
        }
        float shortest = 0,longest = 0;
        for(WeaponAPI weapon:ship.getAllWeapons()){
            if(weapon.isDecorative()) continue;
            if(weapon.isDisabled()) continue;
            if(weapon.getSpec().getType().equals(WeaponAPI.WeaponType.MISSILE)) continue;
            if(weapon.getRange()<shortest){
                shortest = weapon.getRange();
            }
            if(weapon.getRange()>longest){
                longest = weapon.getRange();
            }
        }
        switch (personality){
            case Personalities.RECKLESS -> {
                COMBAT_RANGE = shortest;
            }
            case Personalities.AGGRESSIVE -> {
                COMBAT_RANGE = shortest*0.9f+longest*0.1f;
            }
            case Personalities.TIMID -> {
                COMBAT_RANGE = longest*0.95f;
            }
            default -> {
                COMBAT_RANGE = shortest*0.5f+longest*0.5f;
            }
        }
        hasShield = HSITurbulanceShieldListenerV2.hasShield(ship);
        if(hasShield){
            shield = HSITurbulanceShieldListenerV2.getInstance(ship);
        }
    }

    public void advance(float amount, Vector2f missileDangerDir, Vector2f collisionDangerDir, ShipAPI target) {
        if(!ship.getSystem().canBeActivated()) return;
        thinkInterval.advance(amount);
        if(thinkInterval.intervalElapsed()){
            for(ShipAPI e: AIUtils.getEnemiesOnMap(ship)){




            }
            //防御时，考虑撤退位置：长距离无人区>局部优势友军>局部均势友军
            if(hasShield&&shield.getShield().getCurrent()+shield.getShield().getExtra()<1500f){

            }
            //进攻时，对场上的目标进行评估，陷入幅能危机的目标>局部存在优势的目标>局部均势的友军
        }
    }
}
