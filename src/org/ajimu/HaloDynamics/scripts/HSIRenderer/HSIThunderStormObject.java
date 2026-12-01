package org.ajimu.HaloDynamics.scripts.HSIRenderer;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.impl.combat.threat.RoilingSwarmEffect;
import com.fs.starfarer.api.loading.DamagingExplosionSpec;
import com.fs.starfarer.api.util.IntervalUtil;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.weapons.scripts.beam.flamethrower.HSIFlameThrowerManager;
import org.boxutil.define.BoxEnum;
import org.boxutil.manager.CombatRenderingManager;
import org.boxutil.units.standard.entity.SpriteEntity;
import org.lazywizard.lazylib.combat.AIUtils;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;
import java.util.HashSet;
import java.util.Set;

public class HSIThunderStormObject extends HSIBaseCombatRendererObject{

    private ShipAPI source;
    private float range = 0;

    private float damage = 0;

    private float empDamage = 0;
    private DamageType damageType;

    private float elapsed = 0;

    private final float maxElapsed;
    private IntervalUtil damageInterval;

    private Vector2f location;

    private CombatEngineAPI engine;

    protected IntervalUtil particleInteval = new IntervalUtil(0.006f,0.012f);



    public HSIThunderStormObject(ShipAPI source, Vector2f location,float range,float dps, float eDps,DamageType damageType,float in,float out,float dur,float facing) {
        this.source = source;
        this.range = range;
        this.damage = dps*0.1f;
        this.empDamage = eDps*0.1f;
        this.damageType = damageType;
        this.location = new Vector2f(location);
        damageInterval = new IntervalUtil(0.1f,0.1f);
        this.maxElapsed = dur+in+out;
        this.engine = Global.getCombatEngine();
        setLayer(CombatEngineLayers.ABOVE_SHIPS_AND_MISSILES_LAYER);
        createThunderStormDamage();

        if(engine.getCustomData().containsKey("HSIThunderEntity")){
            entity = (SpriteEntity)engine.getCustomData().get("HSIThunderEntity");
            manager = (HSIFlameThrowerManager)entity.getControlData();
        }else{
            this.entity = new SpriteEntity("graphics/fx/explosion0.png");
            this.entity.setEmissiveSprite("graphics/fx/nebula_colorless.png");
            this.entity.setAdditiveBlend();
//            this.entity.setTileSize(4, 4);
//            this.entity.setStartingFormIndex(4);
//            this.entity.setRandomTile(true);
//            this.entity.setBaseSizePerTiles(8, 8);
            this.entity.getMaterialData().setColor(1.0f, 1.0f, 1.0f, 1.0f);
            this.entity.getMaterialData().setEmissiveColor(1.0f, 1.0f, 1.0f, 1.0f);
            this.entity.setLayer(CombatEngineLayers.ABOVE_PARTICLES_LOWER);
            this.entity.setGlobalTimer(1.0f, 8192.0f, 0.0f);
            this.manager = new HSIFlameThrowerManager(10000,8192F,3F,false);
            this.entity.setControlData(manager);
            CombatRenderingManager.addEntity(BoxEnum.ENTITY_SPRITE, this.entity);
            Global.getCombatEngine().getCustomData().put("HSIThunderEntity",entity);
        }
    }

    protected SpriteEntity entity = null;
    protected HSIFlameThrowerManager manager = null;//SimpleParticleControlData
    protected static final Color c1 = new Color(135,195,255,185);
    protected static final Color c3 = new Color(195,175,225,155);

    @Override
    public void advance(float amount) {
        damageInterval.advance(amount);
        elapsed+=amount;
        Global.getSoundPlayer().playLoop("disintegrator_loop",this,1.5f,1.2f,location,new Vector2f());
        if(damageInterval.intervalElapsed()&&elapsed<=maxElapsed){
            createThunderStormDamage();
        }
        particleInteval.advance(amount);
        if(particleInteval.intervalElapsed()&&maxElapsed>elapsed+0.1f){
                //Global.getLogger(this.getClass()).info("ParticleCreated.");
                float angle = 360f*((float)Math.random());
                manager.addParticle(Misc.getPointWithinRadius(location,range-32f),angle,0.2f+(float) (0.5f*Math.random()),
                        new Vector2f(),new Vector2f(64f,64f),new Vector2f(72f,72f),
                        c1,c3,0.1f,0.12f,0.1f);
                angle = 360f*((float)Math.random());
                manager.addParticle(Misc.getPointWithinRadius(location,range-32f),angle,0.2f+(float) (0.5f*Math.random()),
                    new Vector2f(),new Vector2f(64f,64f),new Vector2f(72f,72f),
                    c1,c3,0.1f,0.12f,0.1f);
        }
    }

    private void createThunderStormDamage(){
        DamagingProjectileAPI explosion = Global.getCombatEngine().spawnDamagingExplosion(createExplosionSpec(),source,location);
        explosion.getDamage().getStats().getHitStrengthBonus().modifyMult("HSITunderStorm",5f);
        if(explosion.getProjectileSpec()!=null){
            explosion.getProjectileSpec().setNoImpactSounds(true);
        }
        for(ShipAPI enemy: AIUtils.getNearbyEnemies(explosion,range+600f)){
            if(RoilingSwarmEffect.getSwarmFor(enemy)!=null){
                Set<RoilingSwarmEffect.SwarmMember> tr= new HashSet<>();
                for(RoilingSwarmEffect.SwarmMember sm:RoilingSwarmEffect.getSwarmFor(enemy).getMembers()){
                    if(Misc.getDistance(sm.loc,explosion.getLocation())<=range){
                        tr.add(sm);
                    }
                }
                for(RoilingSwarmEffect.SwarmMember sm:tr){
                    RoilingSwarmEffect.getSwarmFor(enemy).removeMember(sm);
                }
            }
        }
    }

    public DamagingExplosionSpec createExplosionSpec() {
        DamagingExplosionSpec spec = new DamagingExplosionSpec(
                0.1f, // duration
                range*1.1f, // radius
                range, // coreRadius
                damage, // maxDamage
                damage / 2f, // minDamage
                CollisionClass.PROJECTILE_NO_FF, // collisionClass
                CollisionClass.PROJECTILE_FIGHTER, // collisionClassByFighter
                0f, // particleSizeMin
                0f, // particleSizeRange
                0f, // particleDuration
                0, // particleCount
                new Color(255, 255, 255, 0), // particleColor
                new Color(107, 148, 196, 0) // explosionColor
        );

        spec.setDamageType(damageType);
        spec.setMaxEMPDamage(empDamage);
        spec.setMinEMPDamage(empDamage);
        spec.setUseDetailedExplosion(false);
        spec.setSoundVolume(0f);

        return spec;
    }

    @Override
    public void render() {
    }

    @Override
    public boolean isExpired() {
        return elapsed>maxElapsed;
    }

    @Override
    public CombatEntityAPI getAnchor() {
        return source;
    }

    @Override
    public float getRadius() {
        return 10000f;
    }
}
