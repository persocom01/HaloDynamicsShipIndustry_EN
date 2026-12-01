package org.ajimu.HaloDynamics.ai.HSISystemAI;

import com.fs.starfarer.api.combat.*;
import org.ajimu.HaloDynamics.hullmods.HSITurbulanceShieldListenerV2;
import org.lwjgl.util.vector.Vector2f;

public class HSISuperShieldChargeAI implements ShipSystemAIScript {

	private ShipAPI ship;
	private CombatEngineAPI engine;
	private float fraction;
	private ShipSystemAPI system;
	private ShipwideAIFlags flags;
	private HSITurbulanceShieldListenerV2 shield = null;

	public void init(ShipAPI ship, ShipSystemAPI system, ShipwideAIFlags flags, CombatEngineAPI engine) {
		this.ship = ship;
		this.flags = flags;
		this.engine = engine;
		this.system = system;
        if (ship.hasListenerOfClass(HSITurbulanceShieldListenerV2.class)) {
            shield = ship.getListeners(HSITurbulanceShieldListenerV2.class).get(0);
        }
	}

	@SuppressWarnings("unchecked")
	public void advance(float amount, Vector2f missileDangerDir, Vector2f collisionDangerDir, ShipAPI target) {
        if (shield == null&& ship.hasListenerOfClass(HSITurbulanceShieldListenerV2.class)) {
            shield = ship.getListeners(HSITurbulanceShieldListenerV2.class).get(0);
        }
		if (shield == null)
			return;
		float frac = shield.getShield().getShieldLevel();
		if (ship.getPhaseCloak() != null && ship.getPhaseCloak().getSpecAPI().getId().equals("HSI_ShieldSuperCharge")) {
			if (frac < 0.5f&& !ship.getPhaseCloak().isActive() &&ship.getFluxLevel()<0.6f) {
				ship.giveCommand(ShipCommand.TOGGLE_SHIELD_OR_PHASE_CLOAK, ship.getMouseTarget(), 0);
			} else if (target != null && (frac > 0.8f || ship.getFluxTracker().getFluxLevel() > 0.8f || ((target.getFluxTracker().isOverloadedOrVenting()) || target.getFluxLevel() > 0.9f)) && ship.getPhaseCloak().isActive()) {
                ship.giveCommand(ShipCommand.TOGGLE_SHIELD_OR_PHASE_CLOAK, ship.getMouseTarget(), 0);
            }
        }else if(ship.getSystem()!=null&&ship.getSystem().getSpecAPI().getId().equals("HSI_ShieldSuperCharge")){
            if (frac < 0.5f&& !ship.getSystem().isActive() &&ship.getFluxLevel()<0.6f) {
                ship.giveCommand(ShipCommand.TOGGLE_SHIELD_OR_PHASE_CLOAK, ship.getMouseTarget(), 0);
            } else if (target != null && (frac > 0.8f || ship.getFluxTracker().getFluxLevel() > 0.8f || ((target.getFluxTracker().isOverloadedOrVenting()) || target.getFluxLevel() > 0.9f)) && ship.getSystem().isActive()) {
                ship.giveCommand(ShipCommand.TOGGLE_SHIELD_OR_PHASE_CLOAK, ship.getMouseTarget(), 0);
            }
		}
	}
}
