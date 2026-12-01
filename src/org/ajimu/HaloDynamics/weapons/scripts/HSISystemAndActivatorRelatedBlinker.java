package org.ajimu.HaloDynamics.weapons.scripts;

import java.awt.Color;
import java.util.List;

import org.magiclib.subsystems.MagicSubsystem;
import org.magiclib.subsystems.MagicSubsystemsManager;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.EveryFrameWeaponEffectPlugin;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.util.FaderUtil;

/**
 * Controls decorative lights related to a ship system or MagicLib subsystem.
 *
 * <p>The light breathes dimly during normal operation. Its breathing peak rises
 * with the ship's flux level. Activating either kind of system rapidly brings
 * the light to full brightness and holds it there until the system turns off.</p>
 */
public class HSISystemAndActivatorRelatedBlinker implements EveryFrameWeaponEffectPlugin
{
    /** Lowest alpha reached by the normal breathing effect. */
    private static final float MIN_BREATH_ALPHA = 0.08f;

    /** Normal breathing peak at zero flux. */
    private static final float LOW_FLUX_BREATH_PEAK = 0.22f;

    /** Normal breathing peak at maximum flux. */
    private static final float HIGH_FLUX_BREATH_PEAK = 0.70f;

    /** Duration of one complete normal breathing cycle, in seconds. */
    private static final float BREATH_CYCLE_DURATION = 4f;

    /** Time required to reach full brightness after activation. */
    private static final float ACTIVE_FADE_IN_DURATION = 0.20f;

    /** Time required to return to normal breathing after deactivation. */
    private static final float ACTIVE_FADE_OUT_DURATION = 0.45f;

    /** Blends the normal breathing alpha toward full brightness. */
    private final FaderUtil activeFader = new FaderUtil(
            0f, ACTIVE_FADE_IN_DURATION, ACTIVE_FADE_OUT_DURATION);

    /** Current position within the normal breathing cycle, in radians. */
    private float breathPhase = 0f;

    /**
     * Updates the decorative light for the current combat frame.
     *
     * @param amount elapsed combat time in seconds
     * @param engine current combat engine
     * @param weapon decorative weapon controlled by this script
     */
    @Override
    public void advance(float amount, CombatEngineAPI engine, WeaponAPI weapon)
    {
        ShipAPI ship = weapon.getShip();
        if (ship == null || weapon.getSprite() == null)
        {
            return;
        }

        boolean active = isFirstSubsystemOn(ship)
                || ship.getSystem() != null && ship.getSystem().isOn();
        updateActiveFader(active, amount);

        breathPhase += amount * (float) (Math.PI * 2f) / BREATH_CYCLE_DURATION;
        if (breathPhase >= Math.PI * 2f)
        {
            breathPhase %= (float) (Math.PI * 2f);
        }

        float fluxLevel = clamp(ship.getFluxLevel(), 0f, 1f);
        float breathPeak = LOW_FLUX_BREATH_PEAK
                + (HIGH_FLUX_BREATH_PEAK - LOW_FLUX_BREATH_PEAK) * fluxLevel;
        float breathLevel = 0.5f + 0.5f * (float) Math.sin(breathPhase);
        float breathAlpha = MIN_BREATH_ALPHA
                + (breathPeak - MIN_BREATH_ALPHA) * breathLevel;
        float alpha = breathAlpha + (1f - breathAlpha) * activeFader.getBrightness();

        Color color = weapon.getSprite().getColor();
        weapon.getSprite().setColor(new Color(
                color.getRed(), color.getGreen(), color.getBlue(),
                Math.round(clamp(alpha, 0f, 1f) * 255f)));
    }

    /**
     * Moves the activation blend rapidly toward its requested state.
     *
     * @param active whether a ship system or subsystem is currently on
     * @param amount elapsed combat time in seconds
     */
    private void updateActiveFader(boolean active, float amount)
    {
        if (active)
        {
            if (!activeFader.isFadedIn() && !activeFader.isFadingIn())
            {
                activeFader.fadeIn();
            }
        }
        else if (!activeFader.isFadedOut() && !activeFader.isFadingOut())
        {
            activeFader.fadeOut();
        }

        activeFader.advance(amount);
    }

    /**
     * Checks the first MagicLib subsystem installed on the ship.
     *
     * @param ship ship whose subsystem state is queried
     * @return true if the first installed MagicLib subsystem is on
     */
    private boolean isFirstSubsystemOn(ShipAPI ship)
    {
        List<MagicSubsystem> subsystems = MagicSubsystemsManager.getSubsystemsForShipCopy(ship);
        if (subsystems == null || subsystems.isEmpty())
        {
            return false;
        }

        MagicSubsystem subsystem = subsystems.get(0);
        return subsystem != null && subsystem.isOn();
    }

    /**
     * Restricts a value to a closed range.
     *
     * @param value value to restrict
     * @param minimum lowest permitted value
     * @param maximum highest permitted value
     * @return the restricted value
     */
    private float clamp(float value, float minimum, float maximum)
    {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
