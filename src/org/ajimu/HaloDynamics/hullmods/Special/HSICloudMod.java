package org.ajimu.HaloDynamics.hullmods.Special;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.VectorUtils;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class HSICloudMod extends BaseHullMod {

    public static class ParticleCloudManager implements AdvanceableListener {

        private ShipAPI motherShip;
        private List<ParticleDrone> drones = new ArrayList<>();


        private static class ParticleDrone {
            ShipAPI ship;
            float angle;
            float baseAngularVel;
            float baseRadius;
            float radiusVariance;
            float phase;
            float phaseSpeed;

            public ParticleDrone(ShipAPI ship) {
                this.ship = ship;
                this.angle = MathUtils.getRandomNumberInRange(0f, 360f);
                this.baseAngularVel = MathUtils.getRandomNumberInRange(30f, 90f) * (Math.random() > 0.5 ? 1 : -1);
                this.baseRadius = MathUtils.getRandomNumberInRange(150f, 300f);
                this.radiusVariance = MathUtils.getRandomNumberInRange(30f, 80f);
                this.phase = MathUtils.getRandomNumberInRange(0f, (float)Math.PI * 2f);
                this.phaseSpeed = MathUtils.getRandomNumberInRange(1f, 3f);

                this.ship.setCollisionClass(com.fs.starfarer.api.combat.CollisionClass.FIGHTER);
            }
        }

        public ParticleCloudManager(ShipAPI motherShip) {
            this.motherShip = motherShip;
        }

        public void addParticleShip(ShipAPI ship) {
            drones.add(new ParticleDrone(ship));
        }

        @Override
        public void advance(float amount) {
            CombatEngineAPI engine = Global.getCombatEngine();
            if (engine == null || engine.isPaused()) return;

            if (motherShip == null || !engine.isEntityInPlay(motherShip) || motherShip.isHulk()) {
                cleanupDrones();
                motherShip.removeListener(this);
                return;
            }

            Vector2f center = motherShip.getLocation();
            Iterator<ParticleDrone> iter = drones.iterator();

            while (iter.hasNext()) {
                ParticleDrone d = iter.next();

                if (d.ship == null || !engine.isEntityInPlay(d.ship) || d.ship.isHulk()) {
                    iter.remove();
                    continue;
                }

                d.phase += d.phaseSpeed * amount;

                float currentAngularVel = d.baseAngularVel + (d.baseAngularVel * 0.5f) * (float)Math.sin(d.phase * 1.3f);
                d.angle += currentAngularVel * amount;

                float currentRadius = d.baseRadius + d.radiusVariance *
                        (float)Math.sin(d.phase) * (float)Math.cos(d.phase * 0.618f);

                float targetX = center.x + currentRadius * (float)Math.cos(Math.toRadians(d.angle));
                float targetY = center.y + currentRadius * (float)Math.sin(Math.toRadians(d.angle));
                Vector2f targetLoc = new Vector2f(targetX, targetY);

                Vector2f oldLoc = d.ship.getLocation();
                Vector2f movement = Vector2f.sub(targetLoc, oldLoc, new Vector2f());

                d.ship.getLocation().set(targetLoc);

                if (amount > 0) {
                    Vector2f simulatedVelocity = new Vector2f(movement);
                    simulatedVelocity.scale(1f / amount);
                    d.ship.getVelocity().set(simulatedVelocity);

                    float baseFacing = VectorUtils.getFacing(simulatedVelocity);
                    float wobble = 15f * (float)Math.sin(d.phase * 2.7f);
                    d.ship.setFacing(baseFacing + wobble);
                }
            }
        }

        public void cleanupDrones(){
            for(ParticleDrone drone:drones){
                Global.getCombatEngine().removeEntity(drone.ship);
            }

            drones.clear();
        }
    }
}
