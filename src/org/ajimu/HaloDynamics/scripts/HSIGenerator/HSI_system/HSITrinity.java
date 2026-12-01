package org.ajimu.HaloDynamics.scripts.HSIGenerator.HSI_system;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.impl.campaign.ids.Conditions;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.Planets;
import com.fs.starfarer.api.util.Misc;
import org.lwjgl.util.vector.Vector2f;

import java.util.Random;

public class HSITrinity implements SectorGeneratorPlugin {
    @Override
    public void generate(SectorAPI sector) {
        StarSystemAPI system = sector.createStarSystem("HSI_FF_Trinity");
        system.getLocation().set(Misc.getPointWithinRadiusUniform(new Vector2f(),55000f,70000f,new Random()));
        LocationAPI hyper = Global.getSector().getHyperspace();
        system.setBackgroundTextureFilename("graphics/backgrounds/hyperspace1.jpg");
        SectorEntityToken center = system.initNonStarCenter();
        system.setCenter(center);
        PlanetAPI trinity1 = system.addPlanet("Trinity1",null,"Trinity I", "star_blue_giant",30,375,12000,120);
        system.addCorona(trinity1,500f,1f,0.2f,1f);
        trinity1.setLocation(500f,1000f);
        trinity1.getCustomData().put("HSI_Trinity_Velocity",new Vector2f(0f,500f));
        trinity1.setOrbit(null);

        PlanetAPI trinity2 = system.addPlanet("Trinity2",null,"Trinity II", "star_blue_giant",30,300,10000,95);
        system.addCorona(trinity2,450f,1f,0.2f,1f);
        trinity2.setLocation(7700f,-7700f);
        trinity2.getCustomData().put("HSI_Trinity_Velocity",new Vector2f(500f,-500f));
        trinity2.setOrbit(null);

        PlanetAPI trinity3 = system.addPlanet("Trinity3",null,"Trinity III", "star_blue_giant",30,340,18000,175);
        system.addCorona(trinity3,325f,1f,0.2f,1f);
        trinity3.setLocation(-14250f,1756f);
        trinity3.getCustomData().put("HSI_Trinity_Velocity",new Vector2f(800f,765f));
        trinity3.setOrbit(null);

        sector.addScript(new HSITrinitySystemScript(system,sector));

        PlanetAPI trinity_p_1 = system.addPlanet("Trinity_P_1",null,"Trinity Pearl", Planets.PLANET_WATER,15,300,4000,360);
        MarketAPI market = trinity_p_1.getMarket();
        if (market == null) {
            market = Global.getFactory().createMarket("market_" + trinity_p_1.getId(),trinity_p_1.getName(), 1);
            //market = Global.getFactory().createConditionMarket("market_" + planet.getId(), planet.getName(), 1);
            market.setPlanetConditionMarketOnly(true);
            market.setPrimaryEntity(trinity_p_1);
            market.setFactionId(Factions.NEUTRAL);
            trinity_p_1.setMarket(market);
        }
        market.addCondition(Conditions.WATER);
        market.addCondition(Conditions.NO_ATMOSPHERE);
        market.addCondition(Conditions.ORE_ULTRARICH);
        trinity_p_1.setLocation(6250f,8820f);
        trinity_p_1.setOrbit(null);

        system.autogenerateHyperspaceJumpPoints();
    }

    public static class HSITrinitySystemScript implements EveryFrameScript{

        private StarSystemAPI system;
        private SectorAPI sector;
        private static  final float G = 6.67430e-3f;
        private static final float albedo = 0.3f;
        private static final float emissivity = 1f;
        private static final float SIGMA = 5.670374419e-8f;

        public HSITrinitySystemScript(StarSystemAPI system,SectorAPI sector){
            this.system = system;
            this.sector = sector;
        }


        @Override
        public boolean isDone() {
            return false;
        }

        @Override
        public boolean runWhilePaused() {
            return false;
        }

        @Override
        public void advance(float amount) {
            for(PlanetAPI p:system.getPlanets()){
                Vector2f accumulatedDir = new Vector2f();
                float accumlatedRadiationHeat = 0f;
                for(PlanetAPI o:system.getPlanets()){
                    if(p.equals(o)) continue;
                    Vector2f dir = Misc.getUnitVector(o.getLocation(),p.getLocation());
                    float distSq = Math.max(dir.lengthSquared(), 1e-4f);
                    float forceMag = (G * getMass(o)) / distSq;
                    dir.scale(forceMag);
                    Vector2f.add(accumulatedDir,dir,accumulatedDir);
                    if(p.getId().equals("Trinity_P_1")){
                        accumlatedRadiationHeat+= (float) (getMass(o)*1000f / (4.0 * Math.PI * distSq));
                    }
                }
                if(p.getId().equals("Trinity_P_1")){
                    float absorbedAvg = (1.0f - albedo) * accumlatedRadiationHeat / 4.0f;
                    float T4 = absorbedAvg / (emissivity * SIGMA);
                    float T = (float) Math.pow(T4, 0.25);
                    if(p.hasCondition(Conditions.COLD)){
                        p.getMarket().removeCondition(Conditions.COLD);
                    }
                    if(p.hasCondition(Conditions.VERY_COLD)){
                        p.getMarket().removeCondition(Conditions.VERY_COLD);
                    }
                    if(p.getMarket().hasCondition(Conditions.HOT)){
                        p.getMarket().removeCondition(Conditions.HOT);
                    }
                    if(p.getMarket().hasCondition(Conditions.VERY_HOT)){
                        p.getMarket().removeCondition(Conditions.VERY_HOT);
                    }
                    if(T<200f){
                        p.getMarket().addCondition(Conditions.VERY_COLD);
                    }else if(T<273.15f){
                        p.getMarket().addCondition(Conditions.COLD);
                    }else if(T>300f&&T<=500f){
                        p.getMarket().addCondition(Conditions.HOT);
                    }else if(T>500f){
                        p.getMarket().addCondition(Conditions.VERY_HOT);
                    }
                }
                if(!p.getCustomData().containsKey("HSI_Trinity_Velocity")){
                    Vector2f velocity = new Vector2f((float) Math.random()*50f,(float) Math.random()*500f);
                    Vector2f.add(velocity,(Vector2f) accumulatedDir.scale(amount),velocity);
                    p.setLocation(p.getLocation().getX()+velocity.getX(),p.getLocation().getY()+ velocity.getY());
                    p.getCustomData().put("HSI_Trinity_Velocity",velocity);
                }else{
                    Vector2f velocity = (Vector2f) p.getCustomData().get("HSI_Trinity_Velocity");
                    Vector2f.add(velocity,(Vector2f) accumulatedDir.scale(amount),velocity);
                    p.setLocation(p.getLocation().getX()+velocity.getX(),p.getLocation().getY()+ velocity.getY());
                    p.getCustomData().put("HSI_Trinity_Velocity",velocity);
                }
                Global.getLogger(this.getClass()).info(p.getId()+" "+p.getLocation());
            }

        }

        protected static float getMass(PlanetAPI planet){
            return 12f*planet.getRadius()*planet.getRadius()*planet.getRadius();
        }

    }
}
