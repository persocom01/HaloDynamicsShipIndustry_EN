package org.ajimu.HaloDynamics.scripts.HSIRenderer;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineLayers;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.util.IntervalUtil;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.api.util.TimeoutTracker;
import org.boxutil.base.SimpleParticleControlData;
import org.boxutil.define.BoxEnum;
import org.boxutil.manager.CombatRenderingManager;
import org.boxutil.units.standard.entity.SpriteEntity;
import org.lazywizard.lazylib.MathUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class HSIKnightLinesObject extends HSIBaseCombatRendererObject{

    public static class HSIKnightLine{
        private TimeoutTracker<HSIKnightLineNode> nodes = new TimeoutTracker<>();
        private IntervalUtil timer = new IntervalUtil(0.6f,0.9f);
        private Random r = new Random();
        private SpriteEntity flare = null;
        private int ToGenerate = r.nextInt(7,12);
        private SimpleParticleControlData controlData;
        public HSIKnightLine(Vector2f start,Vector2f startVel,SpriteEntity flare,SimpleParticleControlData controlData){
            this.controlData = controlData;
            this.flare = flare;
            float life = r.nextFloat(3f,4f);
            nodes.add(new HSIKnightLineNode(start,startVel),life);
            controlData.addParticle(start,90f,0f,startVel,new Vector2f(1f,1f),new Vector2f(0f,0f),_CORE,_FRINGE,life*0.15f, life*0.7f, life*0.25f);
            ToGenerate--;

            life = r.nextFloat(2.8f,3.9f);
            Vector2f loc = Misc.getPointWithinRadiusUniform(start,45f,90f,r);
            Vector2f vel = Misc.getPointWithinRadiusUniform(new Vector2f(),25f,40f,r);
            nodes.add(new HSIKnightLineNode(loc,vel),life);
            controlData.addParticle(loc,90f,0f,vel,new Vector2f(1f,1f),new Vector2f(0f,0f),_CORE,_FRINGE,life*0.15f, life*0.7f, life*0.25f);
            ToGenerate--;
        }


        public void advance(float amount){
            nodes.advance(amount);
            for(HSIKnightLineNode n:nodes.getItems()){
                n.advance(amount);
            }
            timer.advance(amount);
            if(nodes.getItems().size()<=1){
                timer.forceIntervalElapsed();
            }
            if((nodes.getItems().size()==1||timer.intervalElapsed())&&ToGenerate>0){
                Vector2f loc = Misc.getPointWithinRadiusUniform(nodes.getItems().get(nodes.getItems().size()-1).getLocation(),45f,90f,r);
                Vector2f vel = Misc.getPointWithinRadiusUniform(new Vector2f(),25f,40f,r);
                float life = r.nextFloat(2.4f,3.5f);
                nodes.add(new HSIKnightLineNode(loc,vel),life);
                controlData.addParticle(loc,90f,0f,vel,new Vector2f(1f,1f),new Vector2f(0f,0f),_CORE,_FRINGE,life*0.15f, life*0.7f, life*0.25f);
                ToGenerate--;
            }
        }

        public boolean shouldExpire(){
            return ToGenerate<=0;
        }
    }

    public static class HSIKnightLineNode{
        private Vector2f location;
        private Vector2f velocity;

        public HSIKnightLineNode(Vector2f loc,Vector2f vel){
            this.location = loc;
            this.velocity = vel;
        }

        public void advance(float amount){
            Vector2f.add(location,(Vector2f) new Vector2f(velocity).scale(amount),location);
        }

        public Vector2f getVelocity() {
            return new Vector2f(velocity);
        }

        public Vector2f getLocation() {
            return new Vector2f(location);
        }
    }

    public static final Color _CORE =  new Color(117,196,255,255);
    public static final Color _FRINGE =  new Color(98,136,255,255);
    private SpriteEntity flare = null;
    private List<HSIKnightLine> lines = new ArrayList<>();
    private ShipAPI ship;
    private IntervalUtil lineTimer = new IntervalUtil(1.5f,2.5f);
    private Random random = new Random();
    private SimpleParticleControlData controlData = new SimpleParticleControlData(10000,8192F,-4000f,false);

    public HSIKnightLinesObject(ShipAPI ship){
        this.ship = ship;
        if(!Global.getCombatEngine().getCustomData().containsKey("HSI_Knight_Lines_Flare")){
            flare = new SpriteEntity("graphics/fx/starburst_glow1.png");
            flare.getMaterialData().setColor(_CORE.getRed()/255f, _CORE.getBlue()/255f, _CORE.getBlue()/255f,_CORE.getAlpha()/255f);
            flare.setBaseSizePerTiles(40f,40f);
            flare.setGlobalTimer(0.0f, 8192.0f, 2.0f);
            flare.setLayer(CombatEngineLayers.ABOVE_PARTICLES);
            flare.setAdditiveBlend();
            Global.getCombatEngine().getCustomData().put("HSI_Knight_Lines_Flare",flare);
            CombatRenderingManager.addEntity(BoxEnum.ENTITY_SPRITE,flare);
            flare.setControlData(controlData);
        }else{
            flare = (SpriteEntity) Global.getCombatEngine().getCustomData().get("HSI_Knight_Lines_Flare");
        }
        setLayer(CombatEngineLayers.ABOVE_PARTICLES);
        lineTimer.setElapsed(2f);
        lines.add(new HSIKnightLine(Misc.getPointWithinRadiusUniform(ship.getLocation(),ship.getCollisionRadius()*0.2f,
                ship.getCollisionRadius()*1.1f,random),Misc.getPointWithinRadiusUniform(new Vector2f(),25f,50f,random),flare,controlData));
    }

    @Override
    public void advance(float amount) {
        Iterator<HSIKnightLine> iter = lines.iterator();
        while(iter.hasNext()){
            HSIKnightLine line  = iter.next();
            line.advance(amount);
            if(line.shouldExpire()&&line.nodes.getItems().size()<=1){
                iter.remove();
            }
        }
        lineTimer.advance(amount);
        if(lineTimer.intervalElapsed()){
            lines.add(new HSIKnightLine(Misc.getPointWithinRadiusUniform(ship.getLocation(),ship.getCollisionRadius()*0.2f,
                    ship.getCollisionRadius()*0.4f,random),Misc.getPointWithinRadiusUniform(new Vector2f(),25f,50f,random),flare,controlData));
        }
    }

    @Override
    public void render() {
        for (HSIKnightLine line : lines) {
            if (line.nodes.getItems().size() <= 1) continue;
            GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
            GL11.glPushMatrix();
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glBegin(GL11.GL_LINE_STRIP);
            GL11.glLineWidth(8f);
            for(HSIKnightLineNode n:line.nodes.getItems()){
                float alpha = MathUtils.clamp(line.nodes.getRemaining(n)/0.5f,0,1)*0.8f;
                GL11.glColor4ub((byte)_CORE.getRed(), (byte)_CORE.getGreen(), (byte)_CORE.getBlue(), (byte)(_CORE.getAlpha()*alpha));
                GL11.glVertex2f(n.getLocation().getX(),n.getLocation().getY());
            }
            GL11.glEnd();
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    @Override
    public boolean isExpired() {
        return !ship.isAlive();
    }

    @Override
    public boolean shouldRender() {
        return true;
    }
}
