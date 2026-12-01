package org.ajimu.HaloDynamics.scripts.HSIRenderer;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineLayers;
import com.fs.starfarer.api.combat.ShipAPI;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.util.vector.Vector2f;

public class HSIFlameRingObject extends HSIBaseCombatRendererObject{

    private ShipAPI ship;

    private float elapsed = 0f;
    private float level = 0;
    private final int shader;
    private final int[] uniform;


    public HSIFlameRingObject(ShipAPI ship){
        this.ship = ship;
        HSIInitPlugin.loadShadersIfNeeded();
        shader = HSIInitPlugin.ShaderManager.getShader(HSIInitPlugin.flameRingKey);
        int u1 = GL20.glGetUniformLocation(shader, "u_time");
        int u2 = GL20.glGetUniformLocation(shader, "level");
        uniform = new int[]{u1, u2};
        setLayer(CombatEngineLayers.ABOVE_SHIPS_LAYER);
    }

    @Override
    public void advance(float amount) {
        elapsed = ship.getFullTimeDeployed();
    }

    @Override
    public void render() {
        GL20.glUseProgram(shader);
        GL20.glUniform1f(uniform[0], elapsed);
        GL20.glUniform1f(uniform[1], level);

        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);

        GL11.glDisable(GL11.GL_TEXTURE_2D);

        Vector2f size = new Vector2f(ship.getCollisionRadius()+100f,ship.getCollisionRadius()+100f);
        Vector2f uv = new Vector2f(1.0f, 1.0f);
        GL11.glPushMatrix();
        GL11.glTranslatef(ship.getLocation().x, ship.getLocation().y, 0.0f);
        GL11.glRotatef(ship.getFacing() - 90f, 0.0f, 0.0f, 1.0f);

        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);

        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0.0f, 0.0f);
        GL11.glVertex2f(-size.x, -size.y);
        GL11.glTexCoord2f(0.0f, uv.y);
        GL11.glVertex2f(-size.x, size.y);
        GL11.glTexCoord2f(uv.x, uv.y);
        GL11.glVertex2f(size.x, size.y);
        GL11.glTexCoord2f(uv.x, 0.0f);
        GL11.glVertex2f(size.x, -size.y);
        GL11.glEnd();

        GL11.glPopMatrix();
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glPopAttrib();
        GL20.glUseProgram(0);
    }

    @Override
    public boolean isExpired() {
        return !ship.isAlive()||!Global.getCombatEngine().isEntityInPlay(ship);
    }

    @Override
    public boolean shouldRender() {
        return true;
    }

    public void setLevel(float level){
        this.level = level;
    }
}
