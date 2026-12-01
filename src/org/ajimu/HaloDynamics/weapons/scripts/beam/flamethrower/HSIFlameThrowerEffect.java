package org.ajimu.HaloDynamics.weapons.scripts.beam.flamethrower;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEngineLayers;
import com.fs.starfarer.api.combat.EveryFrameWeaponEffectPlugin;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.util.IntervalUtil;
import com.fs.starfarer.api.util.Misc;
import org.boxutil.define.BoxEnum;
import org.boxutil.manager.CombatRenderingManager;
import org.boxutil.units.standard.entity.SpriteEntity;
import org.lazywizard.lazylib.MathUtils;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;

public class HSIFlameThrowerEffect implements EveryFrameWeaponEffectPlugin {

    protected SpriteEntity entity = null;
    protected HSIFlameThrowerManager manager = null;//SimpleParticleControlData
    //protected boolean once = false;
    //protected Map<InstanceDataAPI,Float> particleTimer = new HashMap<>();
    protected static final float DUR = 1f;

    protected static final Color c1 = new Color(255,255,205,255);
    protected static final Color c2 = new Color(255,155,45,255);
    protected static final Color c3 = new Color(225,105,45,205);
    protected static final Color c4 = new Color(0,0,0,200);

    protected static final float VEL = 600;

    protected float dist = 0;

    protected IntervalUtil particleInteval = new IntervalUtil(0.02f,0.04f);

    public void advance(float amount, CombatEngineAPI engine, WeaponAPI weapon) {
        if(engine.getCustomData().containsKey("HSIFlameThrowerEntity")){
            entity = (SpriteEntity)engine.getCustomData().get("HSIFlameThrowerEntity");
            manager = (HSIFlameThrowerManager)entity.getControlData();
        }else{
            this.entity = new SpriteEntity("graphics/fx/dust_clouds_colorless.png");
            this.entity.setEmissiveSprite("graphics/fx/fx_clouds01.png");
            this.entity.setAdditiveBlend();
            this.entity.setTileSize(4, 4);
            this.entity.setStartingFormIndex(4);
            this.entity.setRandomTile(true);
            this.entity.setBaseSizePerTiles(8, 8);
            this.entity.getMaterialData().setColor(1.0f, 1.0f, 1.0f, 1.0f);
            this.entity.getMaterialData().setEmissiveColor(1.0f, 1.0f, 1.0f, 1.0f);
            this.entity.setLayer(CombatEngineLayers.ABOVE_PARTICLES_LOWER);
            this.entity.setGlobalTimer(1.0f, 8192.0f, 0.0f);
            this.manager = new HSIFlameThrowerManager(10000,8192F,3F,false);
            this.entity.setControlData(manager);
            CombatRenderingManager.addEntity(BoxEnum.ENTITY_SPRITE, this.entity);
            Global.getCombatEngine().getCustomData().put("HSIFlameThrowerEntity",entity);
        }

        if(entity==null||manager == null) return;

        float vel = VEL*weapon.getRange()/600f;
        boolean shouldTriggerParticle = !weapon.getBeams().isEmpty();
        if(shouldTriggerParticle){
            dist = MathUtils.getDistance(weapon.getBeams().get(0).getFrom(),weapon.getBeams().get(0).getRayEndPrevFrame());
            float acutalTime = dist/vel;
            particleInteval.advance(amount);
            if(particleInteval.intervalElapsed()){
                //Global.getLogger(this.getClass()).info("ParticleCreated.");
                float angle = (float) (weapon.getCurrAngle()+(Math.random()-0.5f)*6f);
                Vector2f velocity = (Vector2f) Misc.getUnitVectorAtDegreeAngle(angle).scale(vel);
                manager.addParticle(weapon.getFirePoint(0),angle,0,
                        (Vector2f) Misc.getUnitVectorAtDegreeAngle(angle).scale(vel+Vector2f.dot(weapon.getShip().getVelocity(),velocity)/velocity.length()),new Vector2f(4f,4f),new Vector2f(4f,4f),
                        c1,c3,Math.min(acutalTime,DUR)-0.1f,0.05f,0.1f);
            }
        }

    }
}
