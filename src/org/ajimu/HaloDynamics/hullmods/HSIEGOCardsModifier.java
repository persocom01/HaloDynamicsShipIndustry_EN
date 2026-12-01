package org.ajimu.HaloDynamics.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipEngineControllerAPI.ShipEngineAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import com.fs.starfarer.api.combat.listeners.DamageTakenModifier;
import com.fs.starfarer.api.util.WeightedRandomPicker;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class HSIEGOCardsModifier {
    private int currCards = 0;
    private List<HSIEGOCard> picked = new ArrayList<HSIEGOCard>();
    protected static List<HSIEGOCard> PositiveCards = new ArrayList<HSIEGOCard>();
    static {
        PositiveCards.add(new HSIEGOCard("Peaceful", 0, false, null));
        PositiveCards.add(new HSIEGOCard("Pleasure", 4, false, null));
        PositiveCards.add(new HSIEGOCard("Steady", 0, false, null));
        PositiveCards.add(new HSIEGOCard("RIP", 0, true, HSIEGO.HSI_EGO_BUTTERFLY));
        PositiveCards.add(new HSIEGOCard("Coffin", 0, true, HSIEGO.HSI_EGO_BUTTERFLY));
    }

    protected static List<HSIEGOCard> NegativeCards = new ArrayList<HSIEGOCard>();
    static {
        NegativeCards.add(new HSIEGOCard("Desire", 0, false, null));
        NegativeCards.add(new HSIEGOCard("Depression", 4, false, null));
        NegativeCards.add(new HSIEGOCard("Anger", 0, false, null));
        NegativeCards.add(new HSIEGOCard("Mourning", 0, true, HSIEGO.HSI_EGO_BUTTERFLY));
        NegativeCards.add(new HSIEGOCard("Grief", 0, true, HSIEGO.HSI_EGO_BUTTERFLY));
    }

    public static Map<HullSize, Float> Desire = new HashMap<>();
    static {
        // 原先缺少 FIGHTER 档位，一旦战斗机抽到 Desire 会在 stats.getMaxSpeed()
        // .modifyPercent("HSIEGODesire", Desire.get(ship.getHullSize())) 处触发 NPE（自动拆箱 null）
        Desire.put(HullSize.FIGHTER, 15f);
        Desire.put(HullSize.FRIGATE, 13f);
        Desire.put(HullSize.DESTROYER, 10f);
        Desire.put(HullSize.CRUISER, 8f);
        Desire.put(HullSize.CAPITAL_SHIP, 5f);
    }

    public static class HSIEGOCardModifierStatsListener implements AdvanceableListener{
        protected String content = "";
        protected int level = 0;
        private ShipAPI ship;

        public HSIEGOCardModifierStatsListener(int level,String content,ShipAPI ship){
            this.level = level;
            this.content = content;
            this.ship= ship;
        }

        @Override
        public void advance(float amount) {
            if(!ship.isAlive()){
                ship.removeListener(this);
                return;
            }
            if(ship.equals(Global.getCombatEngine().getPlayerShip())){
                Global.getCombatEngine().maintainStatusForPlayerShip("HSIEGOCARD"+level,
                        "graphics/icons/hullsys/fortress_shield.png", HSII18nUtil.getHullModString("HSIEGOCardsEffect")+level, content,
                        false);
            }
        }
    }

    public void apply(String id, ShipAPI ship,int level) {
        MutableShipStatsAPI stats = ship.getMutableStats();
        switch (id) {
            case "Peaceful":
                float toAdd = 5000f;
                float lost = ship.getMaxHitpoints()-ship.getHitpoints();
                if(lost>toAdd){
                    ship.setHitpoints(ship.getHitpoints()+toAdd);
                    toAdd = 0;
                }else{
                    ship.setHitpoints(ship.getHitpoints()+lost);
                    toAdd-=lost;
                }
                if(toAdd>0){
                    toAdd/=2;
                    ship.setMaxHitpoints(ship.getMaxHitpoints()+toAdd);
                    ship.setHitpoints(ship.getMaxHitpoints());
                }
                ship.addListener(new HSIEGOCardModifierStatsListener(level,HSII18nUtil.getHullModString("HSIEGOCardsEffectPleasure"),ship));
                break;
            case "Pleasure":
                ship.setCustomData("HSI_EGO_Pleasure",true);
                ship.addListener(new HSIEGOCardModifierStatsListener(level,HSII18nUtil.getHullModString("HSIEGOCardsEffectPleasure"),ship));
                break;
            case "Steady":
                stats.getBallisticWeaponRangeBonus().modifyMult("HSIEGOSteady", 1.15f);
                stats.getEnergyWeaponRangeBonus().modifyMult("HSIEGOSteady", 1.15f);
                stats.getMissileWeaponRangeBonus().modifyMult("HSIEGOSteady", 1.15f);
                ship.addListener(new HSIEGOCardModifierStatsListener(level,HSII18nUtil.getHullModString("HSIEGOCardsEffectSteady"),ship));
                break;
            case "RIP":
                ship.addListener(new DamageDealtModifier() {
                    public String modifyDamageDealt(Object param, CombatEntityAPI target,
                                                    DamageAPI damage, Vector2f point, boolean shieldHit) {
                        if (target.getHitpoints() < target.getMaxHitpoints() * 0.33f) {
                            damage.getModifier().modifyMult("HSIEGORIP", 1.15f);
                        }
                        return "HSIEGORIP";
                    }
                });
                ship.addListener(new HSIEGOCardModifierStatsListener(level,HSII18nUtil.getHullModString("HSIEGOCardsEffectRIP"),ship));
                break;
            case "Coffin":
                ship.addListener(new DamageDealtModifier() {
                    public String modifyDamageDealt(Object param, CombatEntityAPI target,
                                                    DamageAPI damage, Vector2f point, boolean shieldHit) {
                        float frac = Math.min(damage.getBaseDamage() * 0.005f, 0.85f);
                        if (Math.random() < frac) {
                            if (target instanceof ShipAPI) {
                                ShipAPI t = (ShipAPI) target;
                                List<ShipEngineAPI> engines = t.getEngineController().getShipEngines();
                                if(engines.isEmpty()) return "HSIEGOCoffin";
                                engines.get((int) (Math.max(0,Math.min(engines.size() - 1, Math.random() * engines.size()))))
                                        .disable();
                            }
                        }
                        return "HSIEGOCoffin";
                    }
                });
                ship.addListener(new HSIEGOCardModifierStatsListener(level,HSII18nUtil.getHullModString("HSIEGOCardsEffectCoffin"),ship));
                break;
            case "Desire":
                stats.getHullDamageTakenMult().modifyPercent("HSIEGODesire", 10f);
                stats.getMaxSpeed().modifyPercent("HSIEGODesire", Desire.get(ship.getHullSize()));
                stats.getMaxTurnRate().modifyPercent("HSIEGODesire", 10f);
                stats.getAcceleration().modifyPercent("HSIEGODesire", 10f);
                stats.getDeceleration().modifyPercent("HSIEGODesire", 10f);
                stats.getTurnAcceleration().modifyPercent("HSIEGODesire", 10f);
                ship.addListener(new HSIEGOCardModifierStatsListener(level,HSII18nUtil.getHullModString("HSIEGOCardsEffectDesire"),ship));
                break;
            case "Depression":
                stats.getBallisticWeaponRangeBonus().modifyMult("HSIEGODepression", 0.9f);
                stats.getEnergyWeaponRangeBonus().modifyMult("HSIEGODepression", 0.9f);
                stats.getMissileWeaponRangeBonus().modifyMult("HSIEGODepression", 0.9f);
                stats.getBallisticWeaponDamageMult().modifyPercent("HSIEGODepression", 10f);
                stats.getEnergyWeaponDamageMult().modifyPercent("HSIEGODepression", 10f);
                stats.getMissileWeaponDamageMult().modifyPercent("HSIEGODepression", 10f);
                ship.addListener(new HSIEGOCardModifierStatsListener(level,HSII18nUtil.getHullModString("HSIEGOCardsEffectDepression"),ship));
                break;
            case "Anger":
                stats.getBallisticRoFMult().modifyPercent("HSIEGOAnger", 10f);
                stats.getEnergyRoFMult().modifyPercent("HSIEGOAnger", 10f);
                stats.getMissileRoFMult().modifyPercent("HSIEGOAnger", 10f);
                stats.getHullDamageTakenMult().modifyPercent("HSIEGOAnger", 10f);
                ship.addListener(new HSIEGOCardModifierStatsListener(level,HSII18nUtil.getHullModString("HSIEGOCardsEffectAnger"),ship));
                break;
            case "Mourning":
                ship.addListener(new DamageDealtModifier() {
                    public String modifyDamageDealt(Object param, CombatEntityAPI target,
                                                    DamageAPI damage, Vector2f point, boolean shieldHit) {
                        if (target instanceof ShipAPI) {
                            ShipAPI t = (ShipAPI) target;
                            if (t.getFluxLevel() > 0.8f)
                                damage.getModifier().modifyPercent("HSIEGOMourning0", 10f);
                            if (t.getFluxTracker().isOverloaded())
                                damage.getModifier().modifyPercent("HSIEGOMourning1", 10f);
                            if (t.getFluxTracker().isVenting())
                                damage.getModifier().modifyPercent("HSIEGOMourning2", 10f);
                            if (t.getEngineController().isFlamedOut())
                                damage.getModifier().modifyPercent("HSIEGOMourning3", 10f);
                            if (t.getCurrentCR() < t.getCRAtDeployment())
                                damage.getModifier().modifyPercent("HSIEGOMourning4", 10f);
                        }
                        return "HSIEGOMourning";
                    }
                });
                //stats.getFluxDissipation().modifyPercent("HSIEGOMourning", -15f);
                ship.addListener(new HSIEGOCardModifierStatsListener(level,HSII18nUtil.getHullModString("HSIEGOCardsEffectMourning"),ship));
                break;
            case "Grief":
                ship.addListener(new DamageDealtModifier() {
                    public String modifyDamageDealt(Object param, CombatEntityAPI target,
                                                    DamageAPI damage, Vector2f point, boolean shieldHit) {
                        if (target instanceof ShipAPI) {
                            ShipAPI t = (ShipAPI) target;
                            if (t.getFluxTracker().isOverloadedOrVenting())
                                damage.getModifier().modifyPercent("HSIEGOGrief", 20f);
                        }
                        return "HSIEGOGrief";
                    }
                });
                ship.addListener(new DamageTakenModifier() {
                    public String modifyDamageTaken(Object param, CombatEntityAPI target,
                                                    DamageAPI damage, Vector2f point, boolean shieldHit) {
                        if (target instanceof ShipAPI) {
                            ShipAPI t = (ShipAPI) target;
                            if (t.getFluxTracker().isOverloadedOrVenting())
                                damage.getModifier().modifyMult("HSIEGOGrief", 0.8f);
                        }
                        return "HSIEGOGrief";
                    }
                });
                ship.addListener(new HSIEGOCardModifierStatsListener(level,HSII18nUtil.getHullModString("HSIEGOCardsEffectGrief"),ship));
                break;
        }
    }

    public static final int DRAW_CARD_NUM = 3;

    public void pickCardAndApply(int positive,int negative, int lv, String HullId, ShipAPI ship) {
        List<HSIEGOCard> deck = new ArrayList<HSIEGOCard>();
        int P = positive;
        int N = negative;
        // 原代码 (float)(P / (P + N)) 是先做整数除法再转 float，
        // 结果恒为 0 或 1（P<N为0，P>=N为1），"正面卡权重"这个设计完全没生效；
        // 同时 P+N==0 时会抛 ArithmeticException。这里改为先转 float 再除，并兜底 P+N==0 的情况。
        float PFrac = (P + N) > 0 ? (float) P / (float) (P + N) : 0.5f;
        WeightedRandomPicker<HSIEGOCard> card = new WeightedRandomPicker<>();
        for (HSIEGOCard p : PositiveCards) {
            if(picked.contains(p)) continue;
            if (p.isSpecific) {
                // 原代码写成 p.id.equals(HullId)，比较的是卡牌自身名字（如"RIP"），
                // 永远不可能等于船体id，导致这类专属卡永远抽不到。应比较 SpecificId。
                if (p.SpecificId.equals(HullId)) {
                    card.add(p,Math.max(0.1f,PFrac));
                }
            } else {
                if (p.lv <= lv) {
                    card.add(p,Math.max(0.1f,PFrac));
                }
            }
        }
        for (HSIEGOCard n : NegativeCards) {
            if(picked.contains(n)) continue;
            if (n.isSpecific) {
                if (n.SpecificId.equals(HullId)) {
                    card.add(n,Math.max(0.1f,1f-PFrac));
                }
            } else {
                if (n.lv <= lv) {
                    card.add(n,Math.max(0.1f,1f-PFrac));
                }
            }
        }
        if(card.isEmpty()){

        }else {
            HSIEGOCard pickedCard = card.pick();
            // 记录已抽取的卡，保证同一张卡不会被再次抽到，并让状态栏的持卡数量正确增长
            picked.add(pickedCard);
            currCards++;
            apply(pickedCard.id, ship, lv);
        }
    }

    public int getCurrCards() {
        return currCards;
    }
}