package org.ajimu.HaloDynamics.scripts.HSIRenderer;

import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.util.vector.Vector2f;

public class HSIBurstFireBackgroundPanelPlugin extends BaseCustomUIPanelPlugin {
    private Vector2f centerPos = new Vector2f(),panelSize = new Vector2f();
    private float time;
    private TooltipMakerAPI tooltip = null;
    private int shader;
    private int[] uniform;

    public void init(TooltipMakerAPI tooltip) {
        this.tooltip = tooltip;
        HSIInitPlugin.loadShadersIfNeeded();
        shader = HSIInitPlugin.ShaderManager.getShader(HSIInitPlugin.flameRingKey);
        int u1 = GL20.glGetUniformLocation(shader, "u_time");
        int u2 = GL20.glGetUniformLocation(shader, "level");
        uniform = new int[]{u1, u2};
        this.refresh();
    }

    public void refresh() {
        if (tooltip == null || tooltip.getPosition() == null) return;

        centerPos.setX(tooltip.getPosition().getCenterX());
        centerPos.setY(tooltip.getPosition().getCenterY());

        panelSize.setX(tooltip.getPosition().getWidth());
        panelSize.setY(tooltip.getPosition().getHeight());

        GL20.glUseProgram(shader);

        GL20.glUniform1f(uniform[0], time);
        GL20.glUniform1f(uniform[1], 0.2f);

        GL20.glUseProgram(0);
    }

    @Override
    public void renderBelow(float alphaMult) {

        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);

        GL20.glUseProgram(shader);

        GL20.glUniform1f(uniform[0], time);
        GL20.glUniform1f(uniform[1], 1.0f);

        GL11.glDisable(GL11.GL_TEXTURE_2D);

        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);


        float size = Math.min(panelSize.x, panelSize.y) * 0.8f;

        GL11.glBegin(GL11.GL_QUADS);

        GL11.glTexCoord2f(0.0f, 1.0f);
        GL11.glVertex2f(centerPos.getX() - size / 2f, centerPos.getY() + size / 2f);

        GL11.glTexCoord2f(0.0f, 0.0f);
        GL11.glVertex2f(centerPos.getX() - size / 2f, centerPos.getY() - size / 2f);

        GL11.glTexCoord2f(1.0f, 0.0f);
        GL11.glVertex2f(centerPos.getX() + size / 2f, centerPos.getY() - size / 2f);

        GL11.glTexCoord2f(1.0f, 1.0f);
        GL11.glVertex2f(centerPos.getX() + size / 2f, centerPos.getY() + size / 2f);

        GL11.glEnd();

        GL20.glUseProgram(0);
        GL11.glPopAttrib();
    }

    @Override
    public void advance(float amount) {
        if (this.tooltip == null || tooltip.getPosition() == null) return;

        time += amount;

        if (centerPos.getX() != this.tooltip.getPosition().getCenterX()||centerPos.getY() != this.tooltip.getPosition().getCenterY() ||
                panelSize.getY()!=this.tooltip.getPosition().getHeight()) {
            this.refresh();
        }
    }
}
