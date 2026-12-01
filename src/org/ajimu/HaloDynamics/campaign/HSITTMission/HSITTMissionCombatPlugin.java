package org.ajimu.HaloDynamics.campaign.HSITTMission;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.combat.listeners.HullDamageAboutToBeTakenListener;
import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.mission.FleetSide;
import com.fs.starfarer.api.util.IntervalUtil;
import org.ajimu.HaloDynamics.scripts.HSIRenderer.HSICombatRendererV2;
import org.ajimu.HaloDynamics.scripts.HSIRenderer.HSIInitPlugin;
import org.lwjgl.opengl.GL20;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL20.*;

public class HSITTMissionCombatPlugin extends BaseCombatLayeredRenderingPlugin {
    private CombatEngineAPI engine ;
    public enum BATTLE_STAGE{
        STAGE_1,//战机，黄蜂x1 钩爪x1 利爪x3 雷霆x1 野狼x1
        STAGE_2,//战机+护卫舰 钩爪x1 长弓x2 匕首x1 野狼x3
        STAGE_3,//护卫舰小组 预兆x3 野狼x2 斗士ttx1
        STAGE_4,//高难度波次 亥博龙x1 长弓x1 利爪x4 斗士ttx2
        STAGE_5//撤离波次（待议
    }

    private BATTLE_STAGE currStage = BATTLE_STAGE.STAGE_1;

    private float width,height;
    private float timer = 0,max_time = 1;

    private List<ShipAPI> deployed = new ArrayList<>();

    private IntervalUtil switchTimer = new IntervalUtil(10f,10f);

    private boolean isSwitching = false;


    private int shader;
    private HSICombatRendererV2.HSICombatRendererV2ShaderManager ShaderManager = HSIInitPlugin.ShaderManager;
    private int[] uniform;

    public HSITTMissionCombatPlugin(CombatEngineAPI engine){
        this.engine = engine;
        width = engine.getMapWidth();
        height = engine.getMapHeight();
        setStage(BATTLE_STAGE.STAGE_1);

        // 主动确保 shader 已经编译好,不依赖插件加载顺序
        HSIInitPlugin.loadShadersIfNeeded();
        refreshShader();
    }

    private void refreshShader() {
        int s = ShaderManager.getShader(HSIInitPlugin.terrainKey);
        // 只有拿到了合法的 program 才更新，避免用 0 覆盖
        if (s != 0 && GL20.glIsProgram(s)) {
            shader = s;
            GL20.glUseProgram(shader);
            uniform = new int[]{glGetUniformLocation(shader, "u_resolution"),glGetUniformLocation(shader, "u_camPos"), glGetUniformLocation(shader, "u_zoom")};
            GL20.glUseProgram(0);
        }
    }

    private float cameraX = 0.0f;
    private float cameraY = 0.0f;
    private float zoomLevel = getTargetZoomForStage(BATTLE_STAGE.STAGE_1);
    private int spawned = 0;
    private float lastShipX = 0;
    private float lastShipY = 0;

    private final float parallaxFactor = 0.1f;
    @Override
    public void advance(float amount) {
        if(this.engine == null){
            this.engine = Global.getCombatEngine();
        }
        if(currStage!=BATTLE_STAGE.STAGE_5){
            engine.setDoNotEndCombat(true);
            engine.setCombatNotOverFor(1f);
        }

        if(engine.getPlayerShip()!=null){
            if(!engine.getPlayerShip().getCustomData().containsKey("HSI_NoDeath")){
                engine.getPlayerShip().setCustomData("HSI_NoDeath",true);
                engine.getPlayerShip().addListener(new HSINoDeathListener(engine.getPlayerShip()));
                engine.getPlayerShip().getMutableStats().getCRLossPerSecondPercent().modifyMult("HSI_NoDeath",0f);
            }
        }
        if(engine.getPlayerShip()!=null){
            float shipX = engine.getPlayerShip().getLocation().getX();
            float shipY = engine.getPlayerShip().getLocation().getY();

            float dx = shipX - lastShipX;
            float dy = shipY - lastShipY;
            cameraX += dx * parallaxFactor;
            cameraY += dy * parallaxFactor;
            lastShipX = shipX;
            lastShipY = shipY;
        }
        if(!engine.isPaused())timer = Math.max(0,timer-amount);
        float size = Math.max(0,(1f-timer/max_time));
        SpriteAPI sprite = null;
        CombatEngineLayers layer = CombatEngineLayers.PLANET_LAYER;
        CombatFleetManagerAPI manager = engine.getFleetManager(FleetSide.ENEMY);
        if(engine.getFleetManager(FleetSide.ENEMY).getCurrStrength()<=0&&!isSwitching){
            deployed.clear();
            if(spawned == 4) setStage(BATTLE_STAGE.STAGE_5);
            if(spawned == 3){
                setStage(BATTLE_STAGE.STAGE_4);
                isSwitching = true;
            }
            if(spawned == 2){
                setStage(BATTLE_STAGE.STAGE_3);
                isSwitching = true;
            }
            if(spawned == 1){
                setStage(BATTLE_STAGE.STAGE_2);
                isSwitching = true;
            }

        }
        if(timer <=0&&!isSwitching&&currStage != BATTLE_STAGE.STAGE_4&&currStage!=BATTLE_STAGE.STAGE_5){
            if(spawned == 3) setStage(BATTLE_STAGE.STAGE_4);
            if(spawned == 2) setStage(BATTLE_STAGE.STAGE_3);
            if(spawned == 1) setStage(BATTLE_STAGE.STAGE_2);
            isSwitching = true;
        }

        if(isSwitching){
            if(!engine.isPaused()) switchTimer.advance(amount);


            float t = Math.min(1f, switchTimer.getElapsed() / switchTimer.getIntervalDuration());
            if(engine.getPlayerShip()!=null){
                float l = (float)Math.sin(t*Math.PI);
                engine.getPlayerShip().setJitter(this,new Color(255,175,45,235),0.5f+0.5f*l,(int)(1+12*l),(25f+40*l));
            }
            t = t * t * (3f - 2f * t);
            zoomLevel = zoomStart + (zoomTarget - zoomStart) * t;

            if(switchTimer.intervalElapsed()){
                isSwitching = false;
                zoomLevel = zoomTarget;
            }
        }

        if(!isSwitching){
            switch (currStage) {
                case STAGE_1:
                    if (spawned < 1) {
                        manager.spawnShipOrWing("wasp_wing", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f);
                        manager.spawnShipOrWing("claw_wing", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f);
                        manager.spawnShipOrWing("talon_wing", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f);
                        manager.spawnShipOrWing("talon_wing", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f);
                        manager.spawnShipOrWing("talon_wing", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f);
                        manager.spawnShipOrWing("thunder_wing", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f);
                        deployed.add(manager.spawnShipOrWing("wolf_Assault", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f));
                        timer = 120f;
                        max_time = 120f;
                        spawned++;
                        //zoomLevel = 150;
                    }
                    //sprite = Global.getSettings().getSprite("HSI_BG","bg1");
                    break;
                case STAGE_2:
                    if (spawned < 2) {
                        manager.spawnShipOrWing("claw_wing", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f);
                        manager.spawnShipOrWing("longbow_wing", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f);
                        manager.spawnShipOrWing("dagger_wing", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f);
                        manager.spawnShipOrWing("dagger_wing", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f);
                        manager.spawnShipOrWing("thunder_wing", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f);
                        deployed.add(manager.spawnShipOrWing("wolf_Assault", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f));
                        deployed.add(manager.spawnShipOrWing("wolf_Assault", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f));
                        deployed.add(manager.spawnShipOrWing("wolf_Assault", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f));
                        timer = 180f;
                        max_time = 180f;
                        spawned++;
                        //zoomLevel = 600;
                    }
                    //sprite = Global.getSettings().getSprite("HSI_BG","bg2");
                    break;
                case STAGE_3:
                    if (spawned < 3) {
                        deployed.add(manager.spawnShipOrWing("omen_HSISS_HVB2", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f));
                        deployed.add(manager.spawnShipOrWing("omen_HSISS_HVB2", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f));
                        deployed.add(manager.spawnShipOrWing("omen_HSISS_HVB2", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f));
                        deployed.add(manager.spawnShipOrWing("wolf_Assault", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f));
                        deployed.add(manager.spawnShipOrWing("wolf_Assault", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f));
                        deployed.add(manager.spawnShipOrWing("brawler_tritachyon_HSISS_HVB2", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f));
                        timer = 220f;
                        max_time = 220f;
                        spawned++;
                        //zoomLevel = 2000;
                    }
                    //sprite = Global.getSettings().getSprite("HSI_BG","bg3");
                    break;
                case STAGE_4:
                    if (spawned < 4) {
                        manager.spawnShipOrWing("claw_wing", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f);
                        manager.spawnShipOrWing("longbow_wing", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f);
                        manager.spawnShipOrWing("dagger_wing", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f);
                        manager.spawnShipOrWing("dagger_wing", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f);
                        manager.spawnShipOrWing("thunder_wing", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f);
                        deployed.add(manager.spawnShipOrWing("brawler_tritachyon_HSISS_HVB2", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f));
                        deployed.add(manager.spawnShipOrWing("brawler_tritachyon_HSISS_HVB2", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f));
                        deployed.add(manager.spawnShipOrWing("brawler_tritachyon_HSISS_HVB2", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f));
                        deployed.add(manager.spawnShipOrWing("HSITT_hyperion_Strike", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f));
                        deployed.add(manager.spawnShipOrWing("HSITT_hyperion_Strike", new Vector2f(width / 4f + ((float) Math.random() - 0.5f) * 900f, height/2f), 2f));
                        timer = 300f;
                        max_time = 300f;
                        spawned++;
                        //zoomLevel = 9000;
                    }
                    //sprite = Global.getSettings().getSprite("HSI_BG","bg4");
                    break;
                case STAGE_5:
                    //sprite = Global.getSettings().getSprite("HSI_BG","bg4");
                    break;
            }
        }
    }

    private float zoomStart = 15.0f;   // 新增：本次过渡开始时的缩放值
    private float zoomTarget = 15.0f;  // 新增：本次过渡要到达的目标缩放值

    // 新增：每个阶段对应的目标缩放值，集中管理，方便调参
    private float getTargetZoomForStage(BATTLE_STAGE stage) {
        switch (stage) {
            case STAGE_1: return 150f;
            case STAGE_2: return 600f;
            case STAGE_3: return 2000f;
            case STAGE_4: return 7500f;
            default: return zoomLevel; // STAGE_5 等未定义的阶段，保持当前值不变
        }
    }

    @Override
    public EnumSet<CombatEngineLayers> getActiveLayers() {
        return EnumSet.of(CombatEngineLayers.ABOVE_PLANETS);
    }

    @Override
    public float getRenderRadius() {
        return 1000000000f;
    }

    @Override
    public void render(CombatEngineLayers layer, ViewportAPI viewport)
    {
        if (shader == 0 || !GL20.glIsProgram(shader)) {
            return;
        }
        glPushAttrib(GL_ENABLE_BIT | GL_DEPTH_BUFFER_BIT | GL_COLOR_BUFFER_BIT | GL_TEXTURE_BIT);
            glUseProgram(shader);
            glUniform2f(uniform[0], Global.getSettings().getScreenWidth(), Global.getSettings().getScreenHeight());
            glUniform2f(uniform[1], cameraX, cameraY);
            glUniform1f(uniform[2], zoomLevel);

            glDisable(GL_DEPTH_TEST);
            glDepthMask(false);
            glDisable(GL_TEXTURE_2D);
            glDisable(GL_BLEND);

            glBegin(GL_TRIANGLES);
            glVertex2f(-1f,  1f);
            glVertex2f(-1f, -1f);
            glVertex2f( 1f, -1f);
            glVertex2f(-1f,  1f);
            glVertex2f( 1f, -1f);
            glVertex2f( 1f,  1f);
            glEnd();
            glPopAttrib();   // 一次性精确恢复 push 之前的所有相关状态，不用手动一条条记
            glUseProgram(0);
    }

    protected void setStage(BATTLE_STAGE stage){
        currStage = stage;
        switch (currStage) {
            case STAGE_1:
                timer = 120f;
                max_time = 120f;
                break;
            case STAGE_2:
                timer = 180f;
                max_time = 180f;
                break;
            case STAGE_3:
                timer = 220f;
                max_time = 220f;
                break;
            case STAGE_4:
                timer = 300f;
                max_time = 300f;
                break;
            case STAGE_5:
                break;
        }
        zoomStart = zoomLevel;
        zoomTarget = getTargetZoomForStage(stage);
    }

    public static class HSINoDeathListener implements HullDamageAboutToBeTakenListener{

        private ShipAPI ship;

        public HSINoDeathListener(ShipAPI ship){
            this.ship = ship;
        }
        @Override
        public boolean notifyAboutToTakeHullDamage(Object o, ShipAPI target, Vector2f point, float amount) {
            return ship.getHitpoints() <= amount + 10f;
        }
    }
}
