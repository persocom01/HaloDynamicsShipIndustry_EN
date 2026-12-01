package org.ajimu.HaloDynamics.weapons.scripts.beam;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.BeamEffectPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEngineLayers;
import com.fs.starfarer.api.util.IntervalUtil;
import com.fs.starfarer.api.util.Misc;
import org.boxutil.base.SimpleParticleControlData;
import org.boxutil.define.BoxEnum;
import org.boxutil.manager.CombatRenderingManager;
import org.boxutil.units.standard.attribute.Instance2Data;
import org.boxutil.units.standard.entity.DistortionEntity;
import org.boxutil.units.standard.entity.FlareEntity;
import org.boxutil.units.standard.entity.SpriteEntity;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;

public class HWIBeamRifleEffect implements BeamEffectPlugin {
    private IntervalUtil timer = new IntervalUtil(0.05f,0.1f);
    private SimpleParticleControlData particle = null;
    @Override
    public void advance(float amount, CombatEngineAPI engine, BeamAPI beam) {
        beam.getDamage().setForceHardFlux(true);
        beam.getDamage().getStats().getHitStrengthBonus().modifyMult("HWI_BeamRifle",1.25f);
        if(beam.getDamageTarget()!=null) timer.advance(amount);
        if(timer.intervalElapsed()&&beam.getDamageTarget()!=null) {
            if (particle == null) {
                particle = new SimpleParticleControlData(512, 3.0f, -5120.0f, false);
                SpriteEntity particleEntity = new SpriteEntity("graphics/fx/nebula_colorless.png");
                //particleEntity.getMaterialData().setEmissive(Global.getSettings().getSprite("graphics/fx/fx_clouds01.png"));
                particleEntity.getMaterialData().setColor(beam.getFringeColor());//为星云图上颜色
                //particleEntity.getMaterialData().setEmissiveColor(new Color(125,125,255,95));//暂时没用，因为我把上面那行Emissive注释掉了。原理上是再叠一张图
                particleEntity.getMaterialData().setColorAlpha(0.4f);//核心颜色透明度
                //particleEntity.getMaterialData().setEmissiveColorAlpha(0.4f);
                particleEntity.getMaterialData().setColorToEmissive(0.2f);//不知道
                particleEntity.getMaterialData().setAlphaToEmissive(0.0f);//不知道
                particleEntity.getMaterialData().setGlowPower(0.2f);//可能是亮度
                particleEntity.setTileSize(4, 4);//取这种复数素材在一张图里用的
                particleEntity.setBaseSizePerTiles(16.0f, 16.0f);//同上，每个单独素材的大小
                particleEntity.setRandomTile(true);
                particleEntity.setRandomTileEachInstance(true);
                particleEntity.setAdditiveBlend();
                particleEntity.setLayer(CombatEngineLayers.ABOVE_PARTICLES_LOWER);
                particleEntity.setControlData(particle);
                CombatRenderingManager.addEntity(BoxEnum.ENTITY_SPRITE, particleEntity);
            }
            if(particle == null) return;
            int count = 1;
            if(beam.getWidth()>60f){
                count = 4;
            }
            for(int i = 0;i<count;i++) {
                Instance2Data addedParticle = particle.addParticle();
                if (addedParticle != null) {
                    addedParticle.setLocation(Misc.getPointWithinRadius(beam.getRayEndPrevFrame(), 40f));//在命中点附加40px内随机取点
                    addedParticle.setScaleAll(3.0f + (float) Math.random() * 0.5f);
                    addedParticle.setScaleRateAll(2.5f);
                    addedParticle.setLowColor(beam.getFringeColor());
                    addedParticle.setAlpha((float) Math.random() * 0.2f + 0.2f);
                    addedParticle.setVelocity((float) Math.random() * 16f - 8f, (float) Math.random() * 16f - 8f);
                    addedParticle.setTimer(0.2f, 0.4f, 0.3f);
                }
            }
            if(beam.getWidth()>60f){
                //----------中心亮斑
                FlareEntity mainFlare = new FlareEntity();
                mainFlare.setLocation(beam.getRayEndPrevFrame());
                mainFlare.setCoreColor(new Color(255,255,255,180));//光斑中心颜色
                mainFlare.setSize(92f,14f);//光斑长宽
                mainFlare.setFlick(true);//是否闪烁
                mainFlare.setNoisePower(0.3f);//噪声强度，推测是闪烁/模糊之类的参数
                mainFlare.setGlobalTimer(0.4f,0.4f,0.5f);//渐入/完全亮起/渐出
                mainFlare.setLayer(CombatEngineLayers.ABOVE_SHIPS_LAYER);
                CombatRenderingManager.addEntity(BoxEnum.ENTITY_FLARE,mainFlare);

                //扭曲效果
                DistortionEntity distortion = new DistortionEntity();
                distortion.setGlobalTimer(0.4f, 0.4f, 0.4f);//渐入/完全亮起/渐出
                distortion.setInnerFull(0.8f, 0.8f);//内部半径（较为清晰的部分）
                distortion.setInnerHardness(0.8f);
                distortion.setSizeIn(16f, 16f);//初始尺寸
                distortion.setPowerIn(0f);//初始扭曲程度
                distortion.setPowerFull(0.4f);//完整扭曲程度
                distortion.setPowerOut(0f);//结束扭曲程度
                distortion.setSizeFull(72f, 72f);//完整尺寸
                distortion.setSizeOut(180f, 180f);//结束尺寸
                distortion.setLocation(new Vector2f(beam.getRayEndPrevFrame()));
                CombatRenderingManager.addEntity(BoxEnum.ENTITY_DISTORTION, distortion);
            }
        }
    }
}
