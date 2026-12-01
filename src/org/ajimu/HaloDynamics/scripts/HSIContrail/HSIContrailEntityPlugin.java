package org.ajimu.HaloDynamics.scripts.HSIContrail;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.util.FaderUtil;

import java.util.ArrayList;
import java.util.List;

public class HSIContrailEntityPlugin extends BaseCombatLayeredRenderingPlugin {
    private ShipAPI ship;
    private List<HSIContrail> contrails = new ArrayList<>();
    public static final String Prefix = "HSI_ContrailDeco";
    private FaderUtil expireTimer = new FaderUtil(1f, 2f);
    public static final String RENDER_KEY = "HSIContrailPlugin";

    private int code = 0;

    private float width = 12f;

    public HSIContrailEntityPlugin(ShipAPI ship,int code) {
        this.ship = ship;
        if(code == 0) {
            for (WeaponAPI w : ship.getAllWeapons()) {
                if (w.isDecorative() && w.getId().startsWith(Prefix)) {
                    contrails.add(new HSIContrail(ship, w, width));
                }
            }
        }
        if(code == 1){
            for(ShipEngineControllerAPI.ShipEngineAPI e:ship.getEngineController().getShipEngines()){
                contrails.add(new HSIContrail(ship, e, width));
            }
        }
    }

    public HSIContrailEntityPlugin(ShipAPI ship,float width,int code) {
        this(ship,code);
        this.width = width;

    }

    public void advance(float amount) {
        if (shouldExpire() && !expireTimer.isFadingOut())
            expireTimer.fadeOut();
        if (shouldExpire())
            expireTimer.advance(amount);
        for (HSIContrail c : contrails) {
            c.advance(amount);
        }
    }


    public float getRenderRadius() {
        return 10000f;
    }

    public void render(CombatEngineLayers layer, ViewportAPI viewport) {
        if (this.layer == layer) {
            for (HSIContrail c : contrails) {
                c.render();
            }
        }
    }

    public List<HSIContrail> getContrails() {
        return contrails;
    }

    public ShipAPI getShip() {
        return ship;
    }

    public boolean isExpired() {
        return contrails.isEmpty()||(shouldExpire() && expireTimer.isFadedOut());
    }

    public boolean shouldExpire() {
        return !ship.isAlive();
    }

    public static HSIContrailEntityPlugin getInstance(ShipAPI source,int code) {
        if (source.getCustomData().containsKey(RENDER_KEY)) {
            return (HSIContrailEntityPlugin) source.getCustomData().get(RENDER_KEY);
        } else {
            HSIContrailEntityPlugin renderer = new HSIContrailEntityPlugin(source,code);
            Global.getCombatEngine().addLayeredRenderingPlugin(renderer);
            source.setCustomData(RENDER_KEY, renderer);
            return renderer;
        }
    }

    public static HSIContrailEntityPlugin getInstance(ShipAPI source,float width,int code) {
        if (source.getCustomData().containsKey(RENDER_KEY)) {
            return (HSIContrailEntityPlugin) source.getCustomData().get(RENDER_KEY);
        } else {
            HSIContrailEntityPlugin renderer = new HSIContrailEntityPlugin(source,width,code);
            Global.getCombatEngine().addLayeredRenderingPlugin(renderer);
            source.setCustomData(RENDER_KEY, renderer);
            return renderer;
        }
    }
}
