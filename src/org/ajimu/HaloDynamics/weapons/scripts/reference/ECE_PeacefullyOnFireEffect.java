package data.weapons;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.loading.DamagingExplosionSpec;
import com.fs.starfarer.api.util.IntervalUtil;
import com.fs.starfarer.api.util.Misc;
import org.boxutil.define.BoxEnum;
import org.boxutil.manager.CombatRenderingManager;
import org.boxutil.units.standard.entity.DistortionEntity;
import org.boxutil.util.RenderingUtil;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.VectorUtils;
import org.lazywizard.lazylib.combat.AIUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Vector2f;
import org.lwjgl.util.vector.Vector4f;
import org.magiclib.util.MagicTargeting;

import java.awt.*;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.List;

public class ECE_PeacefullyOnFireEffect implements OnFireEffectPlugin {

    @Override
    public void onFire(DamagingProjectileAPI projectile, WeaponAPI weapon, CombatEngineAPI engine) {
        Global.getCombatEngine().addLayeredRenderingPlugin(new ECE_PeacefullyEveryFrameCombatRenderPlugin(projectile,engine));
    }


    public static class ECE_PeacefullyEveryFrameCombatRenderPlugin extends BaseCombatLayeredRenderingPlugin{

        protected static final String bulletId = "whitetowerL";//填入射弹的武器id
        protected static final float EXP_RANGE = 600f;//爆炸半径
        protected static final float EXP_DAMAGE = 6000f;//爆炸伤害

        protected static final int FLARE_COUNT = 25;

        private IntervalUtil bulletTrigger = new IntervalUtil(0.5f,0.5f);//小射弹的发射间隔
        private IntervalUtil ringTrigger = new IntervalUtil(0.05f,0.05f);//开火后产生环的时间间隔
        private final DamagingProjectileAPI projectile;
        private boolean expired = false;
        private final CombatEngineAPI engine;
        private static final int RING_LIM = 3;//环的最大数量
        private int ringCount = 0;


        public ECE_PeacefullyEveryFrameCombatRenderPlugin(DamagingProjectileAPI projectile,CombatEngineAPI engine){
            this.engine = engine;
            this.projectile = projectile;
        }

        public static class MachRingEffect {
            public float x, y;
            public float angle;
            public float progress = 0;
            public float maxLife = 0.4f;
            public float scale = 1;

            public MachRingEffect(float x, float y, float angle,float scale) {
                this.x = x;
                this.y = y;
                this.angle = angle;
                this.scale = scale;
            }

            public boolean isExpired() {
                return progress >= 1.0f;
            }
        }

        private List<MachRingEffect> activeEffects = new ArrayList<>();

        @Override
        public void advance(float amount) {
            if(ringCount<RING_LIM){
                ringTrigger.advance(amount);
                if(ringTrigger.intervalElapsed()){
                    activeEffects.add(new MachRingEffect(projectile.getLocation().getX(),projectile.getLocation().getY(),projectile.getFacing(),1-0.1f*ringCount));
                    ringCount++;
                    DamagingProjectileAPI explosion = engine.spawnDamagingExplosion(createExplosionSpec(EXP_DAMAGE, EXP_RANGE),
                            projectile.getSource(), projectile.getLocation());
                }
            }

            Iterator<MachRingEffect> it = activeEffects.iterator();
            while (it.hasNext()) {
                MachRingEffect effect = it.next();

                effect.progress += amount / effect.maxLife;
                if (effect.isExpired()) it.remove();
            }

            bulletTrigger.advance(amount);
            if(bulletTrigger.intervalElapsed()){
                CombatEntityAPI p1 = engine.spawnProjectile(projectile.getSource(),projectile.getWeapon(),bulletId,projectile.getLocation(), Misc.normalizeAngle(projectile.getFacing()-90f),null);
                CombatEntityAPI p2 = engine.spawnProjectile(projectile.getSource(),projectile.getWeapon(),bulletId,projectile.getLocation(), Misc.normalizeAngle(projectile.getFacing()+90f),null);
                if(p1 instanceof DamagingProjectileAPI){
                    engine.addPlugin(new ECE_PeacefullyGuidingProjectile((DamagingProjectileAPI) p1));
                }
                if(p2 instanceof DamagingProjectileAPI){
                    engine.addPlugin(new ECE_PeacefullyGuidingProjectile((DamagingProjectileAPI) p2));
                }
            }

            if(!expired&&(!engine.isEntityInPlay(projectile)||projectile.didDamage())){
                expired = true;
                DamagingProjectileAPI explosion = engine.spawnDamagingExplosion(createExplosionSpec(EXP_DAMAGE, EXP_RANGE),
                        projectile.getSource(), projectile.getLocation());
                RenderingUtil.addCombatFlareField(projectile.getLocation(),FLARE_COUNT,projectile.getFacing(),360f,EXP_RANGE,new Vector4f(15f,10f,28f,15f),STANDARD_RIFT_COLOR,Color.white,1.3f,1.2f,CombatEngineLayers.ABOVE_PARTICLES);
                DistortionEntity distortion = new DistortionEntity();
                distortion.setGlobalTimer(0.4f, 0.4f, 0.4f);
                distortion.setInnerFull(0.7f, 0.2f);
                distortion.setInnerHardness(0.8f);
                distortion.setSizeIn(EXP_RANGE/4f, EXP_RANGE/4f);
                distortion.setPowerIn(0);
                distortion.setPowerFull(1);
                distortion.setPowerOut(0.2f);
                distortion.setSizeFull(EXP_RANGE/0.5f, EXP_RANGE/0.5f);
                distortion.setSizeOut(EXP_RANGE/0.66f, EXP_RANGE/0.66f);
                distortion.setLocation(new Vector2f(projectile.getLocation()));
                CombatRenderingManager.addEntity(BoxEnum.ENTITY_DISTORTION, distortion);
            }
        }


        @Override
        public EnumSet<CombatEngineLayers> getActiveLayers() {
            return EnumSet.of(CombatEngineLayers.ABOVE_SHIPS_AND_MISSILES_LAYER);
        }

        @Override
        public float getRenderRadius() {
            return 100000f;
        }

        public void render(CombatEngineLayers layer, ViewportAPI viewport) {
            if (activeEffects.isEmpty()) return;

            Iterator<MachRingEffect> it = activeEffects.iterator();
            Global.getLogger(this.getClass()).info("ActiveEffects:"+activeEffects.size());
            while (it.hasNext()) {
                MachRingEffect e = it.next();

                float alpha = 1.0f - e.progress;
                float shift = e.progress * +30f;

                SpriteAPI sprite = Global.getSettings().getSprite("fx","ECE_Peacefully_fx");

                sprite.setAngle(e.angle);
                sprite.setSize(shift,shift);
                sprite.setAlphaMult(alpha);
                sprite.setColor(STANDARD_RIFT_COLOR);

                sprite.renderAtCenter(e.x,e.y);


                if (e.progress >= 1.0f) it.remove();
            }
        }


        public static Color STANDARD_RIFT_COLOR = new Color(100, 60, 255, 255);
        public static Color EXPLOSION_UNDERCOLOR = new Color(50, 50, 225, 100);

        public static DamagingExplosionSpec createExplosionSpec(float damage, float radius) {
            DamagingExplosionSpec spec = new DamagingExplosionSpec(
                    0.15f, // duration
                    radius, // radius
                    radius, // coreRadius
                    damage, // maxDamage
                    damage / 2f, // minDamage
                    CollisionClass.PROJECTILE_FF, // collisionClass
                    CollisionClass.PROJECTILE_FIGHTER, // collisionClassByFighter
                    3f, // particleSizeMin
                    5f, // particleSizeRange
                    1f, // particleDuration
                    200, // particleCount
                    STANDARD_RIFT_COLOR, // particleColor
                    EXPLOSION_UNDERCOLOR // explosionColor
            );
            spec.setDamageType(DamageType.ENERGY);
            spec.setUseDetailedExplosion(true);
            spec.setSoundSetId("explosion_guardian");
            return spec;
        }

        @Override
        public boolean isExpired() {
            return expired;
        }
    }

    public static class ECE_PeacefullyGuidingProjectile extends BaseEveryFrameCombatPlugin{

        protected DamagingProjectileAPI proj;
        protected CombatEntityAPI target = null;
        protected float elapsed = 0;
        protected float speed = 0;

        public ECE_PeacefullyGuidingProjectile(DamagingProjectileAPI projectile){
            this.proj = projectile;
        }

        public void advance(float amount, List<InputEventAPI> events) {
            if (Global.getCombatEngine().isPaused())
                return;
            elapsed += amount;
            if (target == null) {
                target = repickTarget();
                if (target == null) {
                    Global.getCombatEngine().removePlugin(this);
                    return;
                }
            }
            if (target instanceof ShipAPI && !((ShipAPI) target).isAlive()
                    || !Global.getCombatEngine().isEntityInPlay(target)) {
                proj.setAngularVelocity(0f);
                Global.getCombatEngine().removePlugin(this);
                return;
            }
            if (proj.isExpired() || !Global.getCombatEngine().isEntityInPlay(proj)) {
                Global.getCombatEngine().removePlugin(this);
                return;
            }
            if (elapsed < 0.2f)
                return;
            float length = proj.getVelocity().length();
            Vector2f tloc = AIUtils.getBestInterceptPoint(proj.getLocation(), length, target.getLocation(),
                    target.getVelocity());
            if (tloc == null)
                return;
            float rotation = MathUtils.getShortestRotation(VectorUtils.getFacingStrict(proj.getVelocity()),
                    VectorUtils.getAngleStrict(proj.getLocation(), tloc));
            float facing = proj.getFacing();
            if (rotation > 5)
                rotation = 5;
            if (rotation < -5)
                rotation = -5;
            facing += rotation;
            if (Math.abs(rotation) > 1f) {
                proj.setFacing(facing);
                proj.getVelocity().set(MathUtils.getPoint(null, length, facing));
            }
        }

        public CombatEntityAPI repickTarget() {
            return MagicTargeting.pickShipTarget(proj.getSource(), MagicTargeting.targetSeeking.LOCAL_RANDOM,
                    (int) (2000 - proj.getElapsed() * 1200), 360, 0, 1, 1, 10, 8);
        }

    }
}
