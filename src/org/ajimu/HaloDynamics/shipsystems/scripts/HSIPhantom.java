package org.ajimu.HaloDynamics.shipsystems.scripts;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.impl.campaign.ids.Personalities;
import com.fs.starfarer.api.impl.combat.BaseShipSystemScript;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.hullmods.HSITurbulanceShieldListenerV2;
import org.boxutil.base.SimpleParticleControlData;
import org.boxutil.define.BoxEnum;
import org.boxutil.manager.CombatRenderingManager;
import org.boxutil.units.standard.attribute.Instance2Data;
import org.boxutil.units.standard.entity.SpriteEntity;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;

import static org.ajimu.HaloDynamics.shipsystems.scripts.HSIDeepDive.DEEP_DIVE;

public class HSIPhantom extends BaseShipSystemScript {
    protected static final float DAMAGE_TAKEN_DEBUFF = 2f;
    protected static final float DAMAGE_DEBUFF = 0.1f;

    public static final Color JITTER_COLOR = new Color(225, 171, 229, 125);

    private boolean once = true;
    private ShipAPI ship = null;
    private ShipAPI phantom = null;
    public static final float TIMER = 30f;
    private SimpleParticleControlData particle = null;

    @Override
    public void apply(MutableShipStatsAPI stats, String id, State state, float effectLevel) {
        if(stats.getEntity() instanceof ShipAPI){
            ship = (ShipAPI) stats.getEntity();
            if (particle == null) {
                particle = new SimpleParticleControlData(512, 3.0f, -5120.0f, false);
                SpriteEntity entity = new SpriteEntity("graphics/fx/nebula_colorless.png");
                //particleEntity.getMaterialData().setEmissive(Global.getSettings().getSprite("graphics/fx/fx_clouds01.png"));
                entity.getMaterialData().setColor(new Color(135,175,255,185));//为星云图上颜色
                //particleEntity.getMaterialData().setEmissiveColor(new Color(125,125,255,95));//暂时没用，因为我把上面那行Emissive注释掉了。原理上是再叠一张图
                entity.getMaterialData().setColorAlpha(0.4f);//核心颜色透明度
                //particleEntity.getMaterialData().setEmissiveColorAlpha(0.4f);
                entity.getMaterialData().setColorToEmissive(0.2f);//不知道
                entity.getMaterialData().setAlphaToEmissive(0.0f);//不知道
                entity.getMaterialData().setGlowPower(0.2f);//可能是亮度
                entity.setTileSize(4, 4);//取这种复数素材在一张图里用的
                entity.setBaseSizePerTiles(16.0f, 16.0f);//同上，每个单独素材的大小
                entity.setRandomTile(true);
                entity.setRandomTileEachInstance(true);
                entity.setAdditiveBlend();
                entity.setLayer(CombatEngineLayers.ABOVE_PARTICLES_LOWER);
                entity.setControlData(particle);
                CombatRenderingManager.addEntity(BoxEnum.ENTITY_SPRITE, entity);
            }
        }else{
            return;
        }
        if(effectLevel>=1&&once){
            once = false;
            phantom = spawnPhantom(ship,id);
            Vector2f location = new Vector2f(ship.getLocation());
            Vector2f sLoc = Misc.getPointAtRadius(location,ship.getCollisionRadius());
            ship.setCustomData(DEEP_DIVE,true);
            ship.getLocation().set(sLoc);
            Vector2f pLoc = Misc.getPointAtRadius(sLoc,ship.getCollisionRadius()*2f);
            Global.getCombatEngine().addEntity(phantom);
            phantom.getLocation().set(pLoc);
            spawnEffect(ship);
            spawnEffect(phantom);
        }

        float jitterLevel = (float) (Math.pow((1f-effectLevel), 2));
        ship.setJitter(this, JITTER_COLOR, jitterLevel, 2, 0, jitterLevel * 3f);
        ship.getMutableStats().getMaxSpeed().modifyMult(id,1f-effectLevel);
        ship.setExtraAlphaMult2(1f-effectLevel);

        if(phantom!=null){
            phantom.setJitter(this, JITTER_COLOR, jitterLevel, 2, 0, jitterLevel * 3f);
            phantom.getMutableStats().getMaxSpeed().modifyMult(id,1f-effectLevel);
            phantom.setExtraAlphaMult2(1f-effectLevel);
        }

    }

    protected void spawnEffect(ShipAPI ship){
        if(particle == null) return;
        int count = 120;
        for(int i = 0;i<count;i++) {
            Instance2Data addedParticle = particle.addParticle();
            if (addedParticle != null) {
                float radius = ship.getCollisionRadius()+100f+50f*(float) Math.random();
                addedParticle.setLocation(Misc.getPointAtRadius(ship.getLocation(), radius));
                addedParticle.setScaleAll(0.1f);
                addedParticle.setScaleRateAll(1.5f);
                addedParticle.setLowColor(new Color(135,175,255,185));
                addedParticle.setAlpha((float) Math.random() * 0.6f + 0.2f);
                addedParticle.setVelocity((Vector2f) Misc.getUnitVector(addedParticle.getLocation(),ship.getLocation()).scale(radius/1.5f));
                addedParticle.setTimer(0.2f, 1f, 0.3f);
            }
        }
    }

    @Override
    public void unapply(MutableShipStatsAPI stats, String id) {
        super.unapply(stats, id);
        once = true;
        if(stats.getEntity() instanceof ShipAPI) {
            ship = (ShipAPI) stats.getEntity();
        }else{
            return;
        }
        HSIDeepDiveEnginePlugin.getInstance(Global.getCombatEngine());
        ship.setCustomData(DEEP_DIVE,false);
        ship.getMutableStats().getMaxSpeed().unmodify(id);
        ship.setExtraAlphaMult2(1f);
        if(phantom!=null){
            phantom.setExtraAlphaMult2(1f);
        }
        phantom = null;
    }

    protected ShipAPI spawnPhantom(ShipAPI ship,String id){
        ShipAPI phantom = null;
        ShipVariantAPI variant = ship.getVariant().clone();
        phantom = Global.getCombatEngine().createFXDrone(variant);
        phantom.setOwner(ship.getOwner());
        phantom.setAlly(ship.isAlly());
        ShipAIConfig config = new ShipAIConfig();
        config.personalityOverride = Personalities.RECKLESS;
        config.alwaysStrafeOffensively = true;
        config.backingOffWhileNotVentingAllowed = false;
        config.turnToFaceWithUndamagedArmor = false;
        phantom.setShipAI(Global.getSettings().createDefaultShipAI(phantom,config));
        if(phantom.getAIFlags()!=null){
            ShipwideAIFlags AIFlags = phantom.getAIFlags();
            AIFlags.setFlag(ShipwideAIFlags.AIFlags.DO_NOT_BACK_OFF,9999f);
        }
        phantom.getMutableStats().getHullDamageTakenMult().modifyMult(id,DAMAGE_TAKEN_DEBUFF);
        phantom.getMutableStats().getArmorDamageTakenMult().modifyMult(id,DAMAGE_TAKEN_DEBUFF);
        phantom.getMutableStats().getShieldDamageTakenMult().modifyMult(id,DAMAGE_TAKEN_DEBUFF);
        phantom.getMutableStats().getDamageToCapital().modifyMult(id,DAMAGE_DEBUFF);
        phantom.getMutableStats().getDamageToCruisers().modifyMult(id,DAMAGE_DEBUFF);
        phantom.getMutableStats().getDamageToDestroyers().modifyMult(id,DAMAGE_DEBUFF);
        phantom.getMutableStats().getDamageToFrigates().modifyMult(id,DAMAGE_DEBUFF);
        phantom.getMutableStats().getDamageToFighters().modifyMult(id,DAMAGE_DEBUFF);
        phantom.getMutableStats().getDamageToMissiles().modifyMult(id,DAMAGE_DEBUFF);
        phantom.addListener(new HSIPhantomTimer(phantom,particle));
        phantom.setShipSystemDisabled(true);
        phantom.setFacing(ship.getFacing());
        phantom.setDrone(false);

        if(HSITurbulanceShieldListenerV2.hasShield(phantom)&&HSITurbulanceShieldListenerV2.hasShield(ship)){
            HSITurbulanceShieldListenerV2 shieldP = HSITurbulanceShieldListenerV2.getInstance(phantom);
            HSITurbulanceShieldListenerV2 shieldO = HSITurbulanceShieldListenerV2.getInstance(ship);
            shieldP.getShield().setCurrent(shieldO.getShield().getCurrent());
        }
        for(WeaponAPI weapon:phantom.getAllWeapons()){
            WeaponSlotAPI slot = weapon.getSlot();
            for(WeaponAPI sw:ship.getAllWeapons()){
                if(sw.getSlot().getId().equals(slot.getId())){
                    if(sw.usesAmmo()&&weapon.usesAmmo()){
                        weapon.setAmmo(sw.getAmmo());
                    }
                }
            }
        }
        return phantom;
    }

    public static class HSIPhantomTimer implements AdvanceableListener{
        private float timer = TIMER;
        private ShipAPI ship;
        private float fadeOut = 0.75f;
        private SimpleParticleControlData particle;

        public HSIPhantomTimer(ShipAPI ship,SimpleParticleControlData particle){
            this.particle = particle;
            this.ship = ship;
        }

        @Override
        public void advance(float amount) {
            if(ship.isHulk()||!ship.isAlive()){
                timer = 0;
            }
            timer -= amount;
            if(timer<=0){
                ship.setAlphaMult(fadeOut);
                fadeOut-=amount;
                float jitterLevel = (float) (Math.pow(fadeOut/0.75f, 2));
                ship.setJitter(this, JITTER_COLOR, jitterLevel, 2, 0, jitterLevel * 3f);
                if(fadeOut<=0){
                    ship.removeListener(this);
                    despawnEffect(ship);
                    Global.getCombatEngine().removeEntity(ship);
                }
            }
        }

        protected void despawnEffect(ShipAPI despawn){
            if(particle == null) return;
            int count = 120;
            for(int i = 0;i<count;i++) {
                Instance2Data addedParticle = particle.addParticle();
                if (addedParticle != null) {
                    float radius = ship.getCollisionRadius()+100f+50f*(float) Math.random();
                    addedParticle.setLocation(Misc.getPointAtRadius(ship.getLocation(), radius));
                    addedParticle.setScaleAll(0.1f);
                    addedParticle.setScaleRateAll(1.5f);
                    addedParticle.setLowColor(new Color(135,175,255,185));
                    addedParticle.setAlpha((float) Math.random() * 0.6f + 0.2f);
                    addedParticle.setVelocity((Vector2f) Misc.getUnitVector(addedParticle.getLocation(),ship.getLocation()).scale(radius/1.5f));
                    addedParticle.setTimer(0.2f, 1f, 0.3f);
                }
            }
        }
    }
}
