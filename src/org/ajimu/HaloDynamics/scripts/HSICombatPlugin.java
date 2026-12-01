package org.ajimu.HaloDynamics.scripts;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.mission.FleetSide;
import com.fs.starfarer.api.util.FaderUtil;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.hullmods.HSITurbulanceShieldListenerV2;
import org.ajimu.HaloDynamics.hullmods.HSITurbulanceShieldListenerV2.HSITurbulanceShieldStats;
import org.ajimu.HaloDynamics.kit.AjimusUtils;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;
import org.ajimu.HaloDynamics.shipsystems.scripts.HSIDeepDive;
import org.dark.shaders.util.ShaderLib;
import org.lazywizard.lazylib.MathUtils;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.util.MagicUI;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

import static org.magiclib.util.MagicUI.*;

public class HSICombatPlugin extends BaseEveryFrameCombatPlugin {
    private static final float UIscaling = Global.getSettings().getScreenScaleMult();

    private float ZOOM_SAVE = 1;
    private boolean isFocusing = false;
    private CombatEntityAPI focusEntity = null;

    private FaderUtil ZOOM_IN_FADER = new FaderUtil(0f,3f);
    private float FOCUS_TIME = 0f;
    private static final boolean test = false;


    private SpriteAPI sprite;
    private float textStart = 0;

    @Override
    public void init(CombatEngineAPI engine) {
        if(engine.getContext()!=null&&engine.getContext().getOtherFleet()!=null&& engine.getContext().getOtherFleet().getCommander()!=null
                &&engine.getContext().getOtherFleet().getCommander().getFaction()!=null
                &&engine.getContext().getOtherFleet().getCommander().getFaction().getId().equals("HSI")){
            forceFullAssault =  engine.getContext().getOtherFleet().getMemoryWithoutUpdate().contains("$HSI_FullAssault");
            bossProtection = engine.getContext().getOtherFleet().getMemoryWithoutUpdate().contains("$HSI_BossProtection");
            if(!bossProtection){
                for(FleetMemberAPI ship:engine.getContext().getOtherFleet().getFleetData().getMembersListCopy()){
                    if(ship.getVariant().hasHullMod("HSI_InfiniteSync")){
                        bossProtection =true;
                        break;
                    }
                }
            }
        }
        engine.getCustomData().put("HSI_CombatZoom",ZOOM_IN_FADER);
        sprite = Global.getSettings().getSprite("HSI_fx", "ContrailWeave");

    }
    private boolean forceFullAssault = false;
    private boolean bossProtection = false;
    private boolean LifeDeployedInEnemy = false;
    @Override
    public void advance(float amount, List<InputEventAPI> events) {
        if(!isFocusing) drawFullUI();
        if(forceFullAssault){
            CombatFleetManagerAPI cfM = Global.getCombatEngine().getFleetManager(FleetSide.ENEMY);
            //cfM.setAdmiralAI(new HSIAdmiralAIPlugin());
            cfM.setCanForceShipsToEngageWhenBattleClearlyLost(true);

            CombatTaskManagerAPI ctM =  Global.getCombatEngine().getFleetManager(FleetSide.ENEMY).getTaskManager(false);
            ctM.setFullAssault(true);
            ctM.setPreventFullRetreat(true);
        }

        if(!LifeDeployedInEnemy){
            CombatFleetManagerAPI cfM = Global.getCombatEngine().getFleetManager(FleetSide.ENEMY);
            for (FleetMemberAPI rfm:cfM.getReservesCopy()){
                if(rfm.getHullSpec().getBaseHullId().equals("HSI_Life")){
                    List<FleetMemberAPI> td =  new ArrayList<>(1);
                    td.add(rfm);
                    AjimusUtils.DeployEnemyShipsInLine(td,cfM,Global.getCombatEngine());
                    break;
                }
            }
            LifeDeployedInEnemy = true;
        }

        //Global.getCombatEngine().maintainStatusForPlayerShip("TEST",null,"MULT",(Global.getCombatEngine().getViewport()!=null? String.valueOf(Global.getCombatEngine().getViewport().getViewMult()) :0+""),false);
        //test only
//        for(InputEventAPI event:events){
//            if(!event.isConsumed()&&event.isKeyboardEvent()){
//                if(event.getEventValue()== Keyboard.KEY_L&&Global.getCombatEngine().getPlayerShip()!=null){
//                    if(!isFocusing){
//                        isFocusing =true;
//                        ZOOM_SAVE = Global.getCombatEngine().getViewport().getViewMult();
//                    }
//                    focusEntity = Global.getCombatEngine().getPlayerShip().getShipTarget();
//                    event.consume();
//                }
//            }
//        }
        if(!Global.getCombatEngine().isPaused()) {
            textStart = (textStart+30f/sprite.getWidth())%1;
        }

        if(bossProtection){
            if(Global.getCombatEngine().getFleetManager(FleetSide.ENEMY).getMaxStrength()<240){
                Global.getCombatEngine().getFleetManager(FleetSide.ENEMY).setMaxStrength(240);
            }
            Global.getCombatEngine().getContext().getPlayerFleet().getMemoryWithoutUpdate().set("$HSI_BlockRepair",true,1f);
        }

        if(test){
            List<ShipAPI> toRemove = new ArrayList<>();
            for (ShipAPI ship : Global.getCombatEngine().getShips()) {
                if (ship.isFighter() && ship.getWing() != null && !ship.getWing().isLeader(ship)) {
                    continue;
                }
                if (ship.isHulk() || !ship.isAlive() || !Global.getCombatEngine().isEntityInPlay(ship)) {
                    toRemove.add(ship);
                    continue;
                }
                if(ShaderLib.isOnScreen(ship.getLocation(),1000f)) {
                    if (ship.getAIFlags() != null) {
                        ShipwideAIFlags aiFlags = ship.getAIFlags();
                        StringBuilder text = new StringBuilder();
                        for (ShipwideAIFlags.AIFlags flag : ShipwideAIFlags.AIFlags.values()) {
                            if (aiFlags.hasFlag(flag)) {
                                text.append(flag.name()).append("||Custom:").append(aiFlags.getCustom(flag));
                                text.append("\n");
                            }
                        }
                        TODRAW10.setText(text.toString());
                        openGL11ForText();
                        TODRAW10.draw(Global.getCombatEngine().getViewport().convertWorldXtoScreenX(ship.getLocation().getX() + ship.getCollisionRadius()),Global.getCombatEngine().getViewport().convertWorldYtoScreenY(ship.getLocation().getY() + ship.getCollisionRadius()));
                        closeGL11ForText();
                    }
                }
            }
        }

        if(isFocusing){
            Global.getCombatEngine().getCombatUI().hideShipInfo();
            Global.getCombatEngine().getCombatUI().setDisablePlayerShipControlOneFrame(true);
            Global.getCombatEngine().getCombatUI().setShipInfoFanOutBrightness(0f);
            ZOOM_IN_FADER.advance(amount);
            Global.getCombatEngine().getViewport().setExternalControl(true);
            Global.getCombatEngine().getViewport().setCenter(focusEntity.getLocation());
            if(!ZOOM_IN_FADER.isFadedIn()&&!ZOOM_IN_FADER.isFadingOut()&&!ZOOM_IN_FADER.isFadingOut()){
                ZOOM_IN_FADER.fadeIn();
            }else{
                if(FOCUS_TIME>=9f){
                    ZOOM_IN_FADER.fadeOut();
                }else{
                    FOCUS_TIME+=amount;
                }
            }
            if(ZOOM_IN_FADER.isFadedOut()){
                isFocusing = false;
                FOCUS_TIME = 0f;
                if(Global.getCombatEngine().getViewport()!=null) Global.getCombatEngine().getViewport().setExternalControl(false);
                if(Global.getCombatEngine().getCombatUI()!=null) Global.getCombatEngine().getCombatUI().reFanOutShipInfo();
            }
            //Global.getCombatEngine().getViewport().setViewMult(ZOOM_SAVE-(ZOOM_SAVE-0.5f)*ZOOM_IN_FADER.getBrightness());

            //Global.getCombatEngine().getCustomData().put("HSI_FOCUS_SIZE",ZOOM_SAVE-(ZOOM_SAVE-0.5f)*ZOOM_IN_FADER.getBrightness());
        }
        //Global.getCombatEngine().getCustomData().put("HSI_FOCUS_STATUS",isFocusing);


    }
    public static final Color CONTRAIL = new Color(255, 100, 95, 255);

    private Vector2f mouseLoc = new Vector2f();
    private static final float boxWidth = 30f,boxHeight = 120f,offsetX = 80f,offsetY = -60f;
    private static final Color boxColor = Color.GREEN;
    private static final float marker = 2000;//需要额外标识线的位置
    @Override
    public void renderInUICoords(ViewportAPI viewport) {
        if(isFocusing){
            float width = Global.getSettings().getScreenWidth();
            float height = Global.getSettings().getScreenHeight();
            GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
            GL11.glPushMatrix();
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glTranslatef(0.01f, 0.01f, 0);
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glColor4f(Color.BLACK.getRed() / 255f, Color.BLACK.getGreen() / 255f, Color.BLACK.getBlue() / 255f,
                            1f);
            GL11.glVertex2f(0,ZOOM_IN_FADER.getBrightness()*(5f/42f)*height);
            GL11.glVertex2f(width,ZOOM_IN_FADER.getBrightness()*(5f/42f)*height);
            GL11.glVertex2f(width,0f);
            GL11.glVertex2f(0,0f);
            GL11.glColor4f(Color.BLACK.getRed() / 255f, Color.BLACK.getGreen() / 255f, Color.BLACK.getBlue() / 255f,
                    1f);
            GL11.glVertex2f(0,height);
            GL11.glVertex2f(width,height);
            GL11.glVertex2f(width,(1f-ZOOM_IN_FADER.getBrightness()*(5f/42f))*height);
            GL11.glVertex2f(0,(1f-ZOOM_IN_FADER.getBrightness()*(5f/42f))*height);
            GL11.glEnd();
            GL11.glPopMatrix();
            GL11.glPopAttrib();


            GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
            GL11.glPushMatrix();
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            sprite.bindTexture();
            GL11.glBegin(GL11.GL_QUADS);
            float textLength = sprite.getWidth();
            GL11.glColor4ub((byte)CONTRAIL.getRed(), (byte)CONTRAIL.getGreen(), (byte)CONTRAIL.getBlue(), (byte)MathUtils.clamp(ZOOM_IN_FADER.getBrightness()*0.5f+0.5f,0,1));
            GL11.glTexCoord2f(textStart,0f );
            GL11.glVertex2f(0, ZOOM_IN_FADER.getBrightness()*(5f/42f)*height);
            GL11.glTexCoord2f(textStart+(width/textLength), 1f);
            GL11.glVertex2f(width, ZOOM_IN_FADER.getBrightness()*(5f/42f)*height);
            GL11.glTexCoord2f(textStart+(width/textLength), 1f);
            GL11.glVertex2f(width, ZOOM_IN_FADER.getBrightness()*(5f/42f)*height-16);
            GL11.glTexCoord2f(textStart,0f );
            GL11.glVertex2f(0, ZOOM_IN_FADER.getBrightness()*(5f/42f)*height-16);

            GL11.glTexCoord2f(textStart,0f);
            GL11.glVertex2f(width,(1f-ZOOM_IN_FADER.getBrightness()*(5f/42f))*height);
            GL11.glTexCoord2f(textStart+(width/textLength), 1f);
            GL11.glVertex2f(0,(1f-ZOOM_IN_FADER.getBrightness()*(5f/42f))*height);
            GL11.glTexCoord2f(textStart+(width/textLength), 1f);
            GL11.glVertex2f(0,(1f-ZOOM_IN_FADER.getBrightness()*(5f/42f))*height+16);
            GL11.glTexCoord2f(textStart,0f );
            GL11.glVertex2f(width,(1f-ZOOM_IN_FADER.getBrightness()*(5f/42f))*height+16);
            GL11.glEnd();
            GL11.glPopMatrix();
            GL11.glPopAttrib();

            //viewport.setViewMult(ZOOM_SAVE-(ZOOM_SAVE-0.5f)*ZOOM_IN_FADER.getBrightness());
        }

    }

    protected static Color ENEMY = new Color(253,98,6);
    protected static Color NETURAL = new Color(85,145,255);

    protected void drawFullUI() {
        if(Global.getCurrentState().equals(GameState.TITLE)) return;
        if(Global.getCombatEngine()!=null&&Global.getCombatEngine().isUIShowingDialog()) return;
        if(Global.getCombatEngine().getPlayerShip() != null
                && HSITurbulanceShieldListenerV2.hasShield(Global.getCombatEngine().getPlayerShip())) {
            ShipAPI ship = Global.getCombatEngine().getPlayerShip();
            HSITurbulanceShieldListenerV2 s = HSITurbulanceShieldListenerV2.getInstance(ship);
            HSITurbulanceShieldStats shield = s.getShield();
            String up = HSII18nUtil.getHullModString("HSITurbulanceShieldSafe");
            /*if (shield.getShieldLevel() < 0.4)
                up = HSII18nUtil.getHullModString("HSITurbulanceShieldDanger");
            MagicUI.drawHUDStatusBar(ship, shield.getShieldLevel(), null, null, 0f,
                    HSII18nUtil.getHullModString("HSITurbulanceShield0"), up, false);*/
            MagicUI.drawInterfaceStatusBar(ship, shield.getShieldLevel(), null, null,
                    shield.getExtra() / (shield.getExtra() + shield.getShieldCap()),
                    HSII18nUtil.getHullModString("HSITurbulanceShield0"),
                    (int) (shield.getCurrent() + shield.getExtra()));
        }

        for(ShipAPI ss:Global.getCombatEngine().getShips()){
            if(ss.isFighter()) continue;
            if(!ss.isAlive()) continue;
            if(ss.isPhased()||ss.getCollisionClass().equals(CollisionClass.NONE)||ss.getCustomData()!=null&&ss.getCustomData().containsKey(HSIDeepDive.DEEP_DIVE)) continue;
            if(HSITurbulanceShieldListenerV2.hasShield(ss)) {
                if (ShaderLib.isOnScreen(ss.getLocation(), 3000f)) {
                    HSITurbulanceShieldListenerV2 ssShield = HSITurbulanceShieldListenerV2.getInstance(ss);
                    HSITurbulanceShieldStats shield = ssShield.getShield();
                    String ssup = HSII18nUtil.getHullModString("HSITurbulanceShieldSafe");
                    if (ssShield.getShield().getShieldLevel() < 0.4)
                        ssup = HSII18nUtil.getHullModString("HSITurbulanceShieldDanger");

                    if(!ssShield.isShieldActive()){
                        ssup = HSII18nUtil.getHullModString("HSIShieldControlOff");
                    }
                    if (ss.getOwner() == 0) {
                        if (ss.isAlly()) {
                            drawHUDStatusBar(ss,ssShield.getShield().getShieldLevel(), (ssShield.isShieldActive())?Misc.getHighlightColor():NETURAL, (ssShield.isShieldActive())?Misc.getHighlightColor():NETURAL,shield.getExtra() / (shield.getExtra() + shield.getShieldCap()),HSII18nUtil.getHullModString("HSITurbulanceShield0"),ssup,false);
                        } else {
                            drawHUDStatusBar(ss,ssShield.getShield().getShieldLevel(), (ssShield.isShieldActive())?null:NETURAL,(ssShield.isShieldActive())?null:NETURAL,shield.getExtra() / (shield.getExtra() + shield.getShieldCap()),HSII18nUtil.getHullModString("HSITurbulanceShield0"),ssup,false);
                        }
                    } else {
                        drawHUDStatusBar(ss,ssShield.getShield().getShieldLevel(), (ssShield.isShieldActive())?ENEMY:NETURAL,(ssShield.isShieldActive())?ENEMY:NETURAL,shield.getExtra() / (shield.getExtra() + shield.getShieldCap()),HSII18nUtil.getHullModString("HSITurbulanceShield0"),ssup,false);
                    }
                }
            }
        }

    }

    public static void drawHUDStatusBar(ShipAPI ship, float fill, Color innerColor, Color borderColor, float secondfill, String bottext, String toptext, boolean offset) {
        Vector2f pos = ship.getLocation();
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null || engine.getViewport() == null) {
            return;
        }

        if (Global.getCombatEngine().getCombatUI() == null || Global.getCombatEngine().getCombatUI().isShowingCommandUI() || !Global.getCombatEngine().isUIShowingHUD()) {
            return;
        }

        Vector2f pos2 = new Vector2f((int) Global.getCombatEngine().getViewport().convertWorldXtoScreenX(pos.getX()), (int) Global.getCombatEngine().getViewport().convertWorldYtoScreenY(pos.getY()));
        if (offset) {
            pos2.translate(0f, 16f);
        }
        addHUDStatusBar(ship, fill, innerColor, borderColor, secondfill, pos2);
        if (TODRAW10 != null) {
            if (bottext != null && !bottext.isEmpty()) {
                TODRAW10.setText(bottext);
                int pixelleft = (int) TODRAW10.getWidth();
                pos2.translate(-pixelleft - 5f, 8f);
                addHUDStatusText(ship, innerColor, pos2);
            }
            if (toptext != null && !toptext.isEmpty()) {
                pos2.translate(0, 8f);
                TODRAW10.setText(toptext);
                addHUDStatusText(ship, innerColor, pos2);
            }
        }
    }

    private static void addHUDStatusBar(ShipAPI ship, float fill, Color innerColor, Color borderColor, float secondfill, Vector2f screenPos) {

        final float boxWidth = 59 * UIscaling;
        final float boxHeight = 5 * UIscaling;

        final Vector2f element = getHUDOffset(ship);
        final Vector2f boxLoc = Vector2f.add(new Vector2f(screenPos.getX(), screenPos.getY()), element, null);
        final Vector2f shadowLoc = Vector2f.add(new Vector2f(screenPos.getX() + 1f, screenPos.getY() - 1f), element, null);
        boxLoc.scale(UIscaling);
        shadowLoc.scale(UIscaling);

        // Used to properly interpolate between colors
        float alpha = 1f;
        if (Global.getCombatEngine().isUIShowingDialog()) {
            return;
        }

        Color innerCol = innerColor == null ? GREENCOLOR : innerColor;
        Color borderCol = borderColor == null ? GREENCOLOR : borderColor;
        if (!ship.isAlive()) {
            innerCol = BLUCOLOR;
            borderCol = BLUCOLOR;
        }
        int pixelHardfill = 0;
        float hardfill = secondfill < 0 ? 0 : secondfill;
        hardfill = hardfill > 1 ? 1 : hardfill;
        if (hardfill >= fill) {
            hardfill = fill;
        }
        pixelHardfill = (int) (boxWidth * hardfill);
        pixelHardfill = pixelHardfill <= 3 ? -pixelHardfill : -3;

        int hfboxWidth = (int) (boxWidth * hardfill);
        int fboxWidth = (int) (boxWidth * fill);

        OpenGLBar(ship, alpha, borderCol, innerCol, fboxWidth, hfboxWidth, boxHeight, boxWidth, pixelHardfill, shadowLoc, boxLoc);

    }

    /**
     * Draw text with the font victor10 where you want on the screen.
     *
     * @param ship      The player ship.
     * @param textColor The color of the text
     * @param screenPos The position on the Screen.
     */
    private static void addHUDStatusText(ShipAPI ship, Color textColor, Vector2f screenPos) {
        Color borderCol = textColor == null ? GREENCOLOR : textColor;
        if (!ship.isAlive()) {
            borderCol = BLUCOLOR;
        }
        float alpha = 1f;
        if (Global.getCombatEngine().isUIShowingDialog()) {
            return;
        }
        Color shadowcolor = new Color(Color.BLACK.getRed() / 255f, Color.BLACK.getGreen() / 255f, Color.BLACK.getBlue() / 255f,
                1f - Global.getCombatEngine().getCombatUI().getCommandUIOpacity());
        Color color = new Color(borderCol.getRed() / 255f, borderCol.getGreen() / 255f, borderCol.getBlue() / 255f,
                alpha * (borderCol.getAlpha() / 255f)
                        * (1f - Global.getCombatEngine().getCombatUI().getCommandUIOpacity()));

        final Vector2f boxLoc = Vector2f.add(new Vector2f(screenPos.getX(), screenPos.getY()),
                getHUDOffset(ship), null);
        final Vector2f shadowLoc = Vector2f.add(new Vector2f(screenPos.getX() + 1f, screenPos.getY() - 1f),
                getHUDOffset(ship), null);
        if (UIscaling != 1) {
            boxLoc.scale(UIscaling);
            shadowLoc.scale(UIscaling);
            TODRAW10.setFontSize(10 * UIscaling);
        }

        // Global.getCombatEngine().getViewport().
        openGL11ForText();
        // TODRAW10.setText(text);
        // TODRAW10.setMaxHeight(26);
        TODRAW10.setBaseColor(shadowcolor);
        TODRAW10.draw(shadowLoc);
        TODRAW10.setBaseColor(color);
        TODRAW10.draw(boxLoc);
        closeGL11ForText();
    }

    private static void OpenGLBar(ShipAPI ship, float alpha, Color borderCol, Color innerCol, int fboxWidth, int hfboxWidth, float boxHeight, float boxWidth, int pixelHardfill, Vector2f shadowLoc, Vector2f boxLoc) {
        final int width = (int) (Display.getWidth() * Display.getPixelScaleFactor());
        final int height = (int) (Display.getHeight() * Display.getPixelScaleFactor());

        // Set OpenGL flags
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glViewport(0, 0, width, height);
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glOrtho(0, width, 0, height, -1, 1);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glTranslatef(0.01f, 0.01f, 0);

        if (ship.isAlive()) {
            // Render the drop shadow
            if (fboxWidth != 0) {
                GL11.glBegin(GL11.GL_TRIANGLE_STRIP);
                GL11.glColor4f(Color.BLACK.getRed() / 255f, Color.BLACK.getGreen() / 255f, Color.BLACK.getBlue() / 255f,
                        1f - Global.getCombatEngine().getCombatUI().getCommandUIOpacity());
                GL11.glVertex2f(shadowLoc.x - 1, shadowLoc.y);
                GL11.glVertex2f(shadowLoc.x + fboxWidth, shadowLoc.y);
                GL11.glVertex2f(shadowLoc.x - 1, shadowLoc.y + boxHeight + 1);
                GL11.glVertex2f(shadowLoc.x + fboxWidth, shadowLoc.y + boxHeight + 1);
                GL11.glEnd();
            }
        }

        // Render the drop shadow of border.
        GL11.glBegin(GL11.GL_LINES);
        GL11.glColor4f(Color.BLACK.getRed() / 255f, Color.BLACK.getGreen() / 255f, Color.BLACK.getBlue() / 255f,
                1f - Global.getCombatEngine().getCombatUI().getCommandUIOpacity());
        GL11.glVertex2f(shadowLoc.x + hfboxWidth + pixelHardfill, shadowLoc.y - 1);
        GL11.glVertex2f(shadowLoc.x + 3 + hfboxWidth + pixelHardfill, shadowLoc.y - 1);
        GL11.glVertex2f(shadowLoc.x + hfboxWidth + pixelHardfill, shadowLoc.y + boxHeight);
        GL11.glVertex2f(shadowLoc.x + 3 + hfboxWidth + pixelHardfill, shadowLoc.y + boxHeight);
        GL11.glVertex2f(shadowLoc.x + boxWidth, shadowLoc.y);
        GL11.glVertex2f(shadowLoc.x + boxWidth, shadowLoc.y + boxHeight);

        // Render the border transparency fix
        GL11.glColor4f(Color.BLACK.getRed() / 255f, Color.BLACK.getGreen() / 255f, Color.BLACK.getBlue() / 255f,
                1f - Global.getCombatEngine().getCombatUI().getCommandUIOpacity());
        GL11.glVertex2f(boxLoc.x + hfboxWidth + pixelHardfill, boxLoc.y - 1);
        GL11.glVertex2f(boxLoc.x + 3 + hfboxWidth + pixelHardfill, boxLoc.y - 1);
        GL11.glVertex2f(boxLoc.x + hfboxWidth + pixelHardfill, boxLoc.y + boxHeight);
        GL11.glVertex2f(boxLoc.x + 3 + hfboxWidth + pixelHardfill, boxLoc.y + boxHeight);
        GL11.glVertex2f(boxLoc.x + boxWidth, boxLoc.y);
        GL11.glVertex2f(boxLoc.x + boxWidth, boxLoc.y + boxHeight);

        // Render the border
        GL11.glColor4f(borderCol.getRed() / 255f, borderCol.getGreen() / 255f, borderCol.getBlue() / 255f,
                alpha * (1 - Global.getCombatEngine().getCombatUI().getCommandUIOpacity()));
        GL11.glVertex2f(boxLoc.x + hfboxWidth + pixelHardfill, boxLoc.y - 1);
        GL11.glVertex2f(boxLoc.x + 3 + hfboxWidth + pixelHardfill, boxLoc.y - 1);
        GL11.glVertex2f(boxLoc.x + hfboxWidth + pixelHardfill, boxLoc.y + boxHeight);
        GL11.glVertex2f(boxLoc.x + 3 + hfboxWidth + pixelHardfill, boxLoc.y + boxHeight);
        GL11.glVertex2f(boxLoc.x + boxWidth, boxLoc.y);
        GL11.glVertex2f(boxLoc.x + boxWidth, boxLoc.y + boxHeight);
        GL11.glEnd();

        // Render the fill element
        if (ship.isAlive()) {
            GL11.glBegin(GL11.GL_TRIANGLE_STRIP);
            GL11.glColor4f(innerCol.getRed() / 255f, innerCol.getGreen() / 255f, innerCol.getBlue() / 255f,
                    alpha * (innerCol.getAlpha() / 255f)
                            * (1f - Global.getCombatEngine().getCombatUI().getCommandUIOpacity()));
            GL11.glVertex2f(boxLoc.x, boxLoc.y);
            GL11.glVertex2f(boxLoc.x + fboxWidth, boxLoc.y);
            GL11.glVertex2f(boxLoc.x, boxLoc.y + boxHeight);
            GL11.glVertex2f(boxLoc.x + fboxWidth, boxLoc.y + boxHeight);
            GL11.glEnd();
        }
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPopMatrix();
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPopMatrix();
        GL11.glPopAttrib();

    }

    /**
     * Get the UI Element Offset for the player on the center. (Depends of the
     * collision radius and the zoom)
     *
     * @param ship The player ship.
     * @return The offset.
     */
    private static Vector2f getHUDOffset(ShipAPI ship) {
        ViewportAPI viewport = Global.getCombatEngine().getViewport();
        float mult = viewport.getViewMult();

        return new Vector2f((int) (-ship.getCollisionRadius() / mult),
                (int) (ship.getCollisionRadius() / mult));
    }

    public static float getShieldLevel(ShipAPI ship){
        if(HSITurbulanceShieldListenerV2.hasShield(ship)){
            return HSITurbulanceShieldListenerV2.getInstance(ship).getShield().getShieldLevel();
        }else{
            return -1;
        }
    }
}
