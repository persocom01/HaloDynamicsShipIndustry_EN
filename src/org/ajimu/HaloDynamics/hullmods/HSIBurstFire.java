package org.ajimu.HaloDynamics.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.IntervalUtil;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.kit.AjimusUtils;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;
import org.ajimu.HaloDynamics.scripts.HSIRenderer.HSIBurstFireBackgroundPanelPlugin;
import org.ajimu.HaloDynamics.scripts.HSIRenderer.HSICombatRendererV2;
import org.ajimu.HaloDynamics.scripts.HSIRenderer.HSIFlameRingObject;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.combat.AIUtils;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;
import java.util.HashMap;
import java.util.Map;

public class HSIBurstFire extends BaseHullMod {
    public static final float CHARGE_INTERVAL = 15f;

    protected static Map<ShipAPI.HullSize,Float> MAX_CHARGE = new HashMap<>();
    static {
        MAX_CHARGE.put(ShipAPI.HullSize.FIGHTER,1500f);
        MAX_CHARGE.put(ShipAPI.HullSize.FRIGATE,1500f);
        MAX_CHARGE.put(ShipAPI.HullSize.DESTROYER,2500f);
        MAX_CHARGE.put(ShipAPI.HullSize.CRUISER,3500f);
        MAX_CHARGE.put(ShipAPI.HullSize.CAPITAL_SHIP,4000f);
    }

    protected static Map<ShipAPI.HullSize,Float> DISPASS = new HashMap<>();
    static {
        DISPASS.put(ShipAPI.HullSize.FIGHTER,50f);
        DISPASS.put(ShipAPI.HullSize.FRIGATE,50f);
        DISPASS.put(ShipAPI.HullSize.DESTROYER,100f);
        DISPASS.put(ShipAPI.HullSize.CRUISER,120f);
        DISPASS.put(ShipAPI.HullSize.CAPITAL_SHIP,160f);
    }

    protected static final float COOLDOWN  = 20f;
    protected static final float ABSORB_LEVEL = 0.8f;
    protected static final float ABSORB_AMOUNT_MAX = 0.33f;

    protected static final float DAMAGE_BUFF = 0.35f;
    protected static final float DAMAGE_TAKEN_DEBUFF = 0.25f;
    protected static final float SPEED_BUFF = 1f;
    protected static final float MANUVER_BUFF = 2f;
    protected static final float WEAPON_REPAIR_BUFF = 1f;
    protected static final float WEAPON_DAMAGE_TAKEN_DEBUFF = 2f;

    protected static final float HITPOINT_LOSS_PER_SECOND = 0.01f;
    protected static final float DAMAGE_PER_SECOND = 2f;
    protected static final float RANGE = 600f;

    protected static final float SMOD_DIS_DEBUFF = 0.25f;
    protected static final float SMOD_WEAPON_FLUX_DEBUFF = 0.1f;

    private final static HSIBurstFireBackgroundPanelPlugin fxPlugin = new HSIBurstFireBackgroundPanelPlugin();
    private static CustomPanelAPI panel = null;

    @Override
    public void addPostDescriptionSection(TooltipMakerAPI tooltip, ShipAPI.HullSize hullSize, ShipAPI ship, float width,
                                          boolean isForModSpec) {
        // float pad = 3f;
        float opad = 10f;
        Color h = Misc.getHighlightColor();
        // Color bad = Misc.getNegativeHighlightColor();
        Color bg = new Color(75, 75, 175, 200);
        Color b = new Color(225, 225, 255, 225);
        Color c = new Color(175, 175, 225, 225);
        Color d = new Color(255,75,75,255);

        addBackgroundPanel(tooltip);
        tooltip.addSectionHeading(HSII18nUtil.getHullModString("HSIBurstFireTitle"), Alignment.MID, opad);
        {
            LabelAPI desc = tooltip.addPara(HSII18nUtil.getHullModString("HSIBurstFireDesc1"), opad, h, (int) (ABSORB_LEVEL * 100) + "%", (int) (ABSORB_AMOUNT_MAX* 100f) + "%", (int) (COOLDOWN)+"");
            desc.setColor(b);
            desc = tooltip.addPara(HSII18nUtil.getHullModString("HSIBurstFireDesc2"), opad, h, AjimusUtils.FormatMapOutPut(MAX_CHARGE),AjimusUtils.FormatMapOutPut(DISPASS));
            desc.setColor(b);
        }
        tooltip.addSectionHeading(HSII18nUtil.getHullModString("HSIBurstFireBuffTitle"), Alignment.MID,
                opad + 7f);
        LabelAPI desc2 = tooltip.addPara(HSII18nUtil.getHullModString("HSIBurstFireBuffDesc1"),opad);
        desc2.setColor(c);
        desc2 = tooltip.addPara(HSII18nUtil.getHullModString("HSIBurstFireBuffDesc2"), opad, h, String.format ("%.2f",DAMAGE_BUFF) + "%",String.format ("%.2f",DAMAGE_TAKEN_DEBUFF ) + "%");
        desc2.setColor(b);
        desc2 = tooltip.addPara(HSII18nUtil.getHullModString("HSIBurstFireBuffDesc3"), opad, h, (int) (SPEED_BUFF) + "%",(int) (MANUVER_BUFF) + "%");
        desc2.setColor(b);
        desc2 = tooltip.addPara(HSII18nUtil.getHullModString("HSIBurstFireBuffDesc4"), opad, h, (int) (WEAPON_DAMAGE_TAKEN_DEBUFF) + "%",(int) (WEAPON_REPAIR_BUFF) + "%");
        desc2.setColor(b);
        desc2 = tooltip.addPara(HSII18nUtil.getHullModString("HSIBurstFireBuffDesc5"),opad);
        desc2.setColor(c);
        desc2 = tooltip.addPara(HSII18nUtil.getHullModString("HSIBurstFireBuffDesc6"), opad, h, String.format ("%.2f",HITPOINT_LOSS_PER_SECOND) + "%");
        desc2.setColor(d);
        desc2 = tooltip.addPara(HSII18nUtil.getHullModString("HSIBurstFireBuffDesc7"), opad, h, (int)RANGE+"",(int) (DAMAGE_PER_SECOND) + "%");
        desc2.setColor(d);

    }

    public static void addBackgroundPanel(TooltipMakerAPI tooltip) {
        if (panel == null) {
            panel = Global.getSettings().createCustom(0.0f, 0.0f, fxPlugin);
        }

        tooltip.removeComponent(panel);
        fxPlugin.init(tooltip);
        tooltip.addComponent(panel);
    }

    @Override
    public boolean hasSModEffectSection(ShipAPI.HullSize hullSize, ShipAPI ship, boolean isForModSpec) {
        return true;
    }

    @Override
    public boolean hasSModEffect() {
        return true;
    }

    @Override
    public boolean isSModEffectAPenalty() {
        return true;
    }

    @Override
    public void applyEffectsBeforeShipCreation(ShipAPI.HullSize hullSize, MutableShipStatsAPI stats, String id) {
        if(isSMod(stats)){
            stats.getEnergyWeaponFluxCostMod().modifyPercent(id,SMOD_WEAPON_FLUX_DEBUFF*100f);
            stats.getBallisticWeaponFluxCostMod().modifyPercent(id,SMOD_WEAPON_FLUX_DEBUFF*100f);
            stats.getMissileWeaponFluxCostMod().modifyPercent(id,SMOD_WEAPON_FLUX_DEBUFF*100f);
        }
    }

    @Override
    public void applyEffectsAfterShipCreation(ShipAPI ship, String id) {
        super.applyEffectsAfterShipCreation(ship, id);
        float dis = DISPASS.get(ship.getHullSize());
        if(isSMod(ship)){
            dis*=(1f-SMOD_DIS_DEBUFF);
        }
        float mc = MAX_CHARGE.get(ship.getHullSize());
        ship.addListener(new HSIBurstFireListener(ship,mc,dis,id));
    }

    @Override
    public CargoStackAPI getRequiredItem() {
        return Global.getSettings().createCargoStack(CargoAPI.CargoItemType.SPECIAL,
                new SpecialItemData("HSI_FakeStar", null), null);
    }

    @Override
    public String getSModDescriptionParam(int index, ShipAPI.HullSize hullSize) {
        if(index == 0) return (int)(SMOD_DIS_DEBUFF*100f)+"%";
        if(index == 1) return (int)(SMOD_WEAPON_FLUX_DEBUFF*100f)+"%";
        return super.getSModDescriptionParam(index, hullSize);
    }

    public static class HSIBurstFireListener implements AdvanceableListener {

        private ShipAPI ship;

        private float currCharge = 0;
        private final float safeCharge,maxCharge,dispass;

        private float cooldown = 0f;
        private float prevLevel = 0f;
        private HSIFlameRingObject fxObject;
        private String id = "HSI_BurstFire";

        private IntervalUtil damageTimer = new IntervalUtil(0.1f,0.1f);


        public HSIBurstFireListener(ShipAPI ship,float maxCharge,float dispass,String id){
            this.ship = ship;
            this.safeCharge = maxCharge;
            this.maxCharge = 2f*maxCharge;
            this.dispass = dispass;
            this.fxObject = new HSIFlameRingObject(ship);
            HSICombatRendererV2.getInstance().addFxObject(fxObject);
            this.id = id;
        }

        @Override
        public void advance(float amount) {
            if(cooldown>0){
                cooldown -= amount;
                cooldown = Math.max(0,cooldown);
            }
            currCharge = Math.max(0,currCharge-dispass*amount);

            if(!ship.isAlive()||!Global.getCombatEngine().isEntityInPlay(ship)){
                ship.removeListener(this);
                return;
            }

            if(cooldown<=0){
                if(ship.getFluxLevel()>ABSORB_LEVEL){
                    float toReduce = Math.min(ship.getMaxFlux()*ABSORB_AMOUNT_MAX,maxCharge-currCharge);
                    ship.getFluxTracker().decreaseFlux(toReduce);
                    currCharge+=toReduce;
                    cooldown = COOLDOWN;
                }
            }

            float level = MathUtils.clamp((currCharge/maxCharge)*(currCharge<safeCharge?0.33f:1f),prevLevel-0.8f*amount,prevLevel+0.8f*amount);
            fxObject.setLevel(level);
            //fxObject.setLevel(1f);
            prevLevel = level;

            int chargeLevel = (int)Math.ceil(currCharge/100f);
            MutableShipStatsAPI stats = ship.getMutableStats();
            if(chargeLevel>0){

                stats.getEnergyWeaponDamageMult().modifyPercent(id,DAMAGE_BUFF*chargeLevel);
                stats.getBallisticWeaponDamageMult().modifyPercent(id,DAMAGE_BUFF*chargeLevel);
                stats.getMissileWeaponDamageMult().modifyPercent(id,DAMAGE_BUFF*chargeLevel);

                stats.getShieldDamageTakenMult().modifyPercent(id,DAMAGE_TAKEN_DEBUFF*chargeLevel);
                stats.getArmorDamageTakenMult().modifyPercent(id,DAMAGE_TAKEN_DEBUFF*chargeLevel);
                stats.getHullDamageTakenMult().modifyPercent(id,DAMAGE_TAKEN_DEBUFF*chargeLevel);

                stats.getMaxSpeed().modifyPercent(id,SPEED_BUFF*chargeLevel);
                stats.getAcceleration().modifyPercent(id,MANUVER_BUFF*chargeLevel);
                stats.getTurnAcceleration().modifyPercent(id,MANUVER_BUFF*chargeLevel);
                stats.getMaxTurnRate().modifyPercent(id,MANUVER_BUFF*chargeLevel);
                stats.getDeceleration().modifyPercent(id,MANUVER_BUFF*chargeLevel);

                stats.getWeaponDamageTakenMult().modifyPercent(id,WEAPON_DAMAGE_TAKEN_DEBUFF*chargeLevel);
                stats.getCombatWeaponRepairTimeMult().modifyMult(id,1f-WEAPON_REPAIR_BUFF*0.01f*chargeLevel);

                if(currCharge>safeCharge){
                    ship.setHitpoints(Math.max(1, ship.getHitpoints()-ship.getMaxHitpoints()*(HITPOINT_LOSS_PER_SECOND*chargeLevel*0.01f*amount)));
                    for(ShipAPI enemy: AIUtils.getNearbyEnemies(ship,RANGE)){
                        if(enemy.getExactBounds() == null) continue;
                        Vector2f point = AjimusUtils.getClosestPointOnBound(ship.getLocation(),RANGE,enemy.getExactBounds());
                        if(point!=null) {
                            Global.getCombatEngine().applyDamage(enemy, point, DAMAGE_PER_SECOND*chargeLevel*damageTimer.getIntervalDuration(), DamageType.ENERGY, 0f, false, false, ship, false);
                        }
                    }
                    for(MissileAPI missile:AIUtils.getNearbyEnemyMissiles(ship,RANGE)){
                        Global.getCombatEngine().applyDamage(missile, missile.getLocation(), DAMAGE_PER_SECOND*chargeLevel*damageTimer.getIntervalDuration(), DamageType.ENERGY, 0f, false, false, ship, false);
                    }
                    stats.getWeaponMalfunctionChance().modifyFlat(id,0.0025f);
                    stats.getEngineMalfunctionChance().modifyFlat(id,0.0025f);
                }else{
                    stats.getWeaponMalfunctionChance().unmodify(id);
                    stats.getEngineMalfunctionChance().unmodify(id);
                }
            }else{
                stats.getEnergyWeaponDamageMult().unmodify(id);
                stats.getBallisticWeaponDamageMult().unmodify(id);
                stats.getMissileWeaponDamageMult().unmodify(id);

                stats.getShieldDamageTakenMult().unmodify(id);
                stats.getArmorDamageTakenMult().unmodify(id);
                stats.getHullDamageTakenMult().unmodify(id);

                stats.getMaxSpeed().unmodify(id);
                stats.getAcceleration().unmodify(id);
                stats.getTurnAcceleration().unmodify(id);
                stats.getMaxTurnRate().unmodify(id);
                stats.getDeceleration().unmodify(id);

                stats.getWeaponDamageTakenMult().unmodify(id);
                stats.getCombatWeaponRepairTimeMult().unmodify(id);

            }
            if(Global.getCombatEngine().getPlayerShip() == ship){
                Global.getCombatEngine().maintainStatusForPlayerShip("HSI_BurstFire",Global.getSettings().getSpriteName("ui","HSI_BurstFire"),Global.getSettings().getHullModSpec("HSI_BurstFire").getDisplayName(),
                        HSII18nUtil.getHullModString("HSIBurstFireCharge")+(int)currCharge+"||"+HSII18nUtil.getHullModString("HSIBurstFireState")+
                                (cooldown>0?HSII18nUtil.getHullModString("HSIBurstFireCooldown"):HSII18nUtil.getHullModString("HSIBurstFireReady")),currCharge>safeCharge);
            }
        }
    }

}
