package org.ajimu.HaloDynamics.kit;

import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.loading.WingRole;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.ai.HSIThreatSharedData;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.VectorUtils;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;
import java.util.Set;

public class HSIAIUtils {
    public static final String DATA_KEY = "HSIThreatSharedData";
    public static boolean isAcceptableAimLocation(Vector2f location, WeaponAPI weapon) {
        if (Math.abs(weapon.distanceFromArc(location)) > 0) {
            return false;
        }
        float computeRange = weapon.getRange();
        return !(MathUtils.getDistanceSquared(location, weapon.getLocation()) > computeRange * computeRange);
    }

    public static boolean isOverKilled(CombatEntityAPI target){
        if(target.getCustomData().containsKey(DATA_KEY)){
            HSIThreatSharedData data = (HSIThreatSharedData) target.getCustomData().get(DATA_KEY);
            if(target instanceof ShipAPI){
                return data.getDMGToThis()>((ShipAPI) target).getArmorGrid().getArmorRating()*2f+target.getHitpoints();
            }else{
                return data.getDMGToThis()>target.getHitpoints()*1.1f;
            }
        }
        return false;
    }


    public static Vector2f getAimPointSimple(WeaponAPI weapon,CombatEntityAPI target){
        Vector2f l1 = new Vector2f(target.getLocation());
        Vector2f v1 = new Vector2f(target.getVelocity());
        float dist = Misc.getDistance(weapon.getLocation(),target.getLocation());
        float t1 = dist/weapon.getProjectileSpeed();
        return Vector2f.add(l1,(Vector2f) v1.scale(t1),null);
    }

    public static float evaluateShipScore(ShipAPI target,ShipAPI self){
        return 0;
    }

    public static Vector2f getBestFireTargetLocation(CombatEntityAPI target,WeaponAPI source){
        return  new Vector2f();
    }

    public static void setShipFacingSmooth(float expectedFacing,ShipAPI ship){
        float diff = MathUtils.getShortestRotation(ship.getFacing(),expectedFacing);
        float toTurnDec = ship.getAngularVelocity()*ship.getAngularVelocity()/(0.5f*ship.getTurnDeceleration())+1f;
        if(Math.abs(diff)>toTurnDec){
            if(diff>0) ship.giveCommand(ShipCommand.TURN_LEFT,null,0);
            else ship.giveCommand(ShipCommand.TURN_RIGHT,null,0);
        }else if(Math.abs(diff)>1){
            if(diff>0) ship.giveCommand(ShipCommand.TURN_RIGHT,null,0);
            else ship.giveCommand(ShipCommand.TURN_LEFT,null,0);
        }else{
            ship.setAngularVelocity(ship.getAngularVelocity()*0.01f);
        }
    }

    public static void moveShipSmooth(Vector2f target,float expectedSpeed,ShipAPI ship){
        Vector2f expectVel = Vector2f.sub(target,ship.getLocation(),null);
        expectVel = (Vector2f) expectVel.scale(Math.min(ship.getMaxSpeed(),expectedSpeed)/expectVel.length());
        Vector2f currVel = new Vector2f(ship.getVelocity());


        float eTheta = Math.abs(MathUtils.getShortestRotation(VectorUtils.getFacing(expectVel),ship.getFacing()));
        float cTheta = Math.abs(MathUtils.getShortestRotation(VectorUtils.getFacing(currVel),ship.getFacing()));

        float ex = (float)Math.cos(Math.toRadians(eTheta))*expectVel.length();
        float cx = (float)Math.cos(Math.toRadians(cTheta))*currVel.length();
        float deltax = Math.abs(cx-ex);

        float ey = (float)Math.sin(Math.toRadians(eTheta))*expectVel.length();
        float cy = (float)Math.sin(Math.toRadians(cTheta))*currVel.length();
        float deltay = Math.abs(cy-ey);

        float toStopRange = Math.max(cx*cx/(2*ship.getDeceleration()),cy*cy/(2*ship.getAcceleration()))+10;
        if(MathUtils.getDistance(ship.getLocation(),target)<toStopRange){
            if(deltax>=deltay){
                if(cx-ex>0.01){
                    ship.giveCommand(ShipCommand.ACCELERATE,null,0);
                }else if(cx-ex<-0.01){
                    ship.giveCommand(ShipCommand.ACCELERATE_BACKWARDS,null,0);
                }
            }else{
                if(cy-ey>0.01){
                    ship.giveCommand(ShipCommand.STRAFE_LEFT,null,0);
                }else if(cy-ey<-0.01){
                    ship.giveCommand(ShipCommand.STRAFE_RIGHT,null,0);
                }
            }
        }else{
            if(deltax>=deltay){
                if(cx-ex>0.01){
                    ship.giveCommand(ShipCommand.ACCELERATE_BACKWARDS,null,0);
                }else if(cx-ex<-0.01){
                    ship.giveCommand(ShipCommand.ACCELERATE,null,0);
                }
            }else{
                if(cy-ey>0.01){
                    ship.giveCommand(ShipCommand.STRAFE_RIGHT,null,0);
                }else if(cy-ey<-0.01){
                    ship.giveCommand(ShipCommand.STRAFE_LEFT,null,0);
                }
            }
        }
    }

    public static Vector2f getAimPoint(Vector2f from, CombatEntityAPI target,float speed,int forceOff,float error){
        if(speed <= 0) return from;
        float e = error;
        Vector2f aimpoint = new Vector2f(target.getLocation());
        float prevTime = 0;
        for(int i = 0;i<forceOff;i++){
            float dist = Misc.getDistance(from,aimpoint);
            float time = dist/speed;
            aimpoint = Vector2f.add(target.getLocation(),(Vector2f) new Vector2f(target.getVelocity()).scale(time),null);
            if((time-prevTime)/time<=e){
                break;
            }
            prevTime = time;
        }
        return aimpoint;
    }

    public static Vector2f getAimPoint(Vector2f from, CombatEntityAPI target,float speed,int forceOff){
        return getAimPoint(from,target,speed,forceOff,0.001f);
    }

    public static Vector2f getAimPoint(Vector2f from, CombatEntityAPI target,float speed){
        return getAimPoint(from,target,speed,3,0.001f);
    }



    public static void moveShiptoLocationWithFacing(float expectedFacing,Vector2f target,float expectedSpeed,ShipAPI ship){
        //转向
        setShipFacingSmooth(expectedFacing,ship);
        //移动
        moveShipSmooth(target,expectedSpeed,ship);
    }

    /**
     * 阵型类型枚举，对应游戏中的阵型设置
     */
    public enum FormationType {
        DIAMOND,   // 菱形阵
        BOX,       // 方形阵
        V,         // V形阵
        CLAW,      // 爪形阵
        LINE       // 线性阵（默认）
    }

    /**
     * 根据阵型类型和成员索引计算编队位置偏移
     * @param leader 长机（编队领队）
     * @param memberIndex 成员在编队中的索引（0-based）
     * @param formation 阵型类型
     * @param spacing 间距系数（通常为碰撞半径的倍数）
     * @return 编队中的目标位置
     */
    public static Vector2f getFormationOffset(ShipAPI leader, int memberIndex, FormationType formation, float spacing) {
        Vector2f leaderLoc = leader.getLocation();
        float facing = leader.getVelocity().length() > 1f ? 
            VectorUtils.getFacing(leader.getVelocity()) : leader.getFacing();
        
        float offset = leader.getCollisionRadius() * spacing;
        
        switch (formation) {
            case DIAMOND:
                return getDiamondOffset(leaderLoc, facing, offset, memberIndex);
            case BOX:
                return getBoxOffset(leaderLoc, facing, offset, memberIndex);
            case V:
                return getVOffset(leaderLoc, facing, offset, memberIndex);
            case CLAW:
                return getClawOffset(leaderLoc, facing, offset, memberIndex);
            default:
                return getLineOffset(leaderLoc, facing, offset, memberIndex);
        }
    }

    /**
     * 菱形阵位置计算
     * 位置分布：长机在前，后面依次是左右、后翼
     */
    private static Vector2f getDiamondOffset(Vector2f center, float facing, float offset, int index) {
        float diagOffset = offset / 1.41f;
        switch (index) {
            case 0: return new Vector2f(center); // 长机
            case 1: return getOffsetLoc(center, facing, -diagOffset, diagOffset);
            case 2: return getOffsetLoc(center, facing, -diagOffset, -diagOffset);
            case 3: return getOffsetLoc(center, facing, -diagOffset * 2f, 0f);
            default: return getLineOffset(center, facing, offset, index);
        }
    }

    /**
     * 方形阵位置计算
     */
    private static Vector2f getBoxOffset(Vector2f center, float facing, float offset, int index) {
        switch (index) {
            case 0: return new Vector2f(center);
            case 1: return getOffsetLoc(center, facing, 0f, -offset);
            case 2: return getOffsetLoc(center, facing, -offset, 0f);
            case 3: return getOffsetLoc(center, facing, -offset, -offset);
            default: return getLineOffset(center, facing, offset, index);
        }
    }

    /**
     * V形阵位置计算
     */
    private static Vector2f getVOffset(Vector2f center, float facing, float offset, int index) {
        if (index == 0) return new Vector2f(center);
        
        int side = (index % 2 == 1) ? 1 : -1;
        int row = (index + 1) / 2;
        float angle = facing + side * (130f - row * 15f);
        float distance = offset * row;
        
        Vector2f result = new Vector2f(center);
        result.x += Math.cos(Math.toRadians(angle)) * distance;
        result.y += Math.sin(Math.toRadians(angle)) * distance;
        return result;
    }

    /**
     * 爪形阵位置计算
     */
    private static Vector2f getClawOffset(Vector2f center, float facing, float offset, int index) {
        if (index == 0) return new Vector2f(center);
        
        int side = (index % 2 == 1) ? 1 : -1;
        int row = (index + 1) / 2;
        float angle = facing + (90f * side) - (row * 15f * side);
        float distance = offset * row;
        
        Vector2f result = new Vector2f(center);
        result.x += Math.cos(Math.toRadians(angle)) * distance;
        result.y += Math.sin(Math.toRadians(angle)) * distance;
        return result;
    }

    /**
     * 线性阵位置计算（默认）
     */
    private static Vector2f getLineOffset(Vector2f center, float facing, float offset, int index) {
        return getOffsetLoc(center, facing, -offset * index, 0f);
    }

    /**
     * 通用偏移计算工具方法
     */
    private static Vector2f getOffsetLoc(Vector2f center, float facing, float xOffset, float yOffset) {
        Vector2f result = new Vector2f(center);
        float radians = (float) Math.toRadians(facing);
        result.x += (xOffset * Math.cos(radians)) - (yOffset * Math.sin(radians));
        result.y += (xOffset * Math.sin(radians)) + (yOffset * Math.cos(radians));
        return result;
    }

    /**
     * 检查战机组是否具有特定的 tag
     * @param wing 战机组
     * @param tag 要检查的 tag 名称
     * @return 是否存在该 tag
     */
    public static boolean hasWingTag(FighterWingAPI wing, String tag) {
        if (wing == null || wing.getSpec() == null) return false;
        
        Set<String> tags = wing.getSpec().getTags();
        return tags != null && tags.contains(tag);
    }

    /**
     * 计算侧舷攻击角度
     * 用于 attack_at_an_angle tag 的行为
     * @param fighter 攻击机
     * @param target 目标
     * @param maxWeaponArc 最大武器倾角
     * @return 攻击角度（相对于目标的方向）
     */
    public static float calculateAttackAngle(ShipAPI fighter, ShipAPI target, float maxWeaponArc) {
        if (fighter == null || target == null) return 0f;
        
        // 计算目标当前朝向
        float targetFacing = target.getFacing();
        
        // 选择攻击角度：左舷或右舷，选择威胁较小的一侧
        float leftAngle = targetFacing + 90f;
        float rightAngle = targetFacing - 90f;
        
        // 可以进一步根据敌方武器覆盖范围选择更安全的攻击角度
        // 这里简单返回右舷（游戏惯例）
        return rightAngle;
    }

    /**
     * 检查轰炸机是否已投掷完所有弹药
     * 用于判断轰炸机是否需要返航
     * @param bomber 轰炸机
     * @return 是否已耗尽所有对舰武器弹药
     */
    public static boolean hasExpendedAllAmmo(ShipAPI bomber) {
        if (bomber == null) return true;
        
        List<WeaponAPI> weapons = bomber.getUsableWeapons();
        for (WeaponAPI weapon : weapons) {
            // 检查是否是对舰武器（STRIKE 类型）
            if (weapon.getSpec().getAIHints().contains(AIHints.STRIKE)) {
                // 如果还有备弹或正在冷却中，则未耗尽
                if (weapon.usesAmmo()) {
                    if (weapon.getAmmo() > 0 || weapon.getCooldownRemaining() > 0) {
                        return false;
                    }
                } else {
                    // 如果不是弹药武器，检查是否冷却完毕
                    if (weapon.getCooldownRemaining() > 0) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /**
     * 检查战机是否需要返回母舰
     * 判断条件：受伤严重、母舰召回、弹药耗尽（轰炸机）
     * @param fighter 战机
     * @return 是否需要返航
     */
    public static boolean needsReturnToCarrier(ShipAPI fighter) {
        if (fighter == null || fighter.getWing() == null) return true;
        
        FighterWingAPI wing = fighter.getWing();
        ShipAPI carrier = wing.getSourceShip();
        
        // 无母舰则需要返航
        if (carrier == null) return true;
        
        // 母舰召回
        if (carrier.isPullBackFighters()) return true;
        
        // 受伤严重（低于 25% 生命值）
        if (fighter.getHullLevel() < 0.25f) return true;
        
        // 轰炸机弹药耗尽
        if (wing.getRole() == WingRole.BOMBER && hasExpendedAllAmmo(fighter)) {
            return true;
        }
        
        return false;
    }

    /**
     * 获取战机组对应的 FormationType
     * @param wing 战机组
     * @return 对应的阵型类型
     */
    public static FormationType getFormationType(FighterWingAPI wing) {
        if (wing == null || wing.getSpec() == null) return FormationType.LINE;
        
        // 从 spec 中获取 formation 设置
        // 这里需要根据实际的 API 来获取，目前使用默认判断
        // 实际应该读取 wing.getSpec().getFormation()
        String formationName = wing.getSpec().getFormation().toString();
        
        try {
            return FormationType.valueOf(formationName.toUpperCase());
        } catch (IllegalArgumentException e) {
            return FormationType.LINE;
        }
    }

}
