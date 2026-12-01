package org.ajimu.HaloDynamics.weapons.scripts;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.EveryFrameWeaponEffectPlugin;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import org.ajimu.HaloDynamics.kit.HSIIds;
import org.dark.shaders.light.LightShader;
import org.dark.shaders.light.StandardLight;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;

/**
 * Controls point blinkers and large decorative LED panels.
 *
 * <p>Point blinkers retain their configured dark interval. Decorative weapons
 * tagged with {@code HSI_WithLight} instead breathe continuously, while keeping
 * a dim visible sprite at the bottom of the cycle. Both types hold maximum
 * brightness for a short period so their flashes remain readable in combat.</p>
 */
public class HSIBlinkerEffect implements EveryFrameWeaponEffectPlugin
{
    /** Default dark interval for point blinkers, in seconds. */
    private static final float DEFAULT_INTERVAL_DURATION = 4f;

    /** Dark interval for short-interval point blinkers, in seconds. */
    private static final float SHORT_INTERVAL_DURATION = 2f;

    /** Dark interval for long-interval point blinkers, in seconds. */
    private static final float LONG_INTERVAL_DURATION = 8f;

    /** Default duration of one complete fade-in/fade-out pair, in seconds. */
    private static final float DEFAULT_BLINK_DURATION = 2f;

    /** Duration of one rapid fade-in/fade-out pair, in seconds. */
    private static final float RAPID_BLINK_DURATION = 0.8f;

    /** Time spent at maximum brightness, in seconds. */
    private static final float MAX_BRIGHTNESS_HOLD_DURATION = 0.6f;

    /** Minimum sprite alpha used by large LED panels while breathing. */
    private static final float PANEL_MINIMUM_ALPHA = 0.12f;

    /** Maximum GraphicsLib light intensity at full brightness. */
    private static final float LIGHT_MAXIMUM_INTENSITY = 1.6f;

    /** Maximum GraphicsLib light size at full brightness. */
    private static final float LIGHT_MAXIMUM_SIZE = 100f;

    /** Reusable zero vector used when constructing an unattached light. */
    private static final Vector2f ZERO = new Vector2f();

    /** Current phase of the blink or breathing cycle. */
    private BlinkPhase phase = BlinkPhase.FADE_IN;

    /** Elapsed time within the current phase, in seconds. */
    private float phaseElapsed = 0f;

    /** Duration of the fade-in phase, in seconds. */
    private float fadeInDuration = DEFAULT_BLINK_DURATION * 0.5f;

    /** Duration of the fade-out phase, in seconds. */
    private float fadeOutDuration = DEFAULT_BLINK_DURATION * 0.5f;

    /** Duration of the dark interval used by point blinkers, in seconds. */
    private float intervalDuration = DEFAULT_INTERVAL_DURATION;

    /** Current normalized pulse brightness. */
    private float brightness = 0f;

    /** Whether this effect instance has read its weapon configuration. */
    private boolean initialized = false;

    /** Whether the weapon is a continuously breathing LED panel with a light. */
    private boolean withLight = false;

    /** GraphicsLib light used by a large LED panel. */
    private StandardLight light;

    /** Whether the GraphicsLib light is currently registered for rendering. */
    private boolean lightAdded = false;

    /** Configured color of the GraphicsLib light. */
    private Color lightColor;

    /**
     * Updates the decorative light for the current combat frame.
     *
     * @param amount elapsed combat time in seconds
     * @param engine current combat engine
     * @param weapon decorative weapon controlled by this effect
     */
    @Override
    public void advance(float amount, CombatEngineAPI engine, WeaponAPI weapon)
    {
        if (weapon == null || weapon.getShip() == null || weapon.getSprite() == null)
        {
            removeLight();
            return;
        }

        if (!initialized)
        {
            initialize(weapon);
        }

        ShipAPI ship = weapon.getShip();
        if (!ship.isAlive())
        {
            removeLight();
            return;
        }

        if (engine != null && engine.isPaused())
        {
            applySpriteBrightness(weapon);
            updateLight(weapon);
            return;
        }

        float adjustedAmount = amount;
        if (ship.getFluxTracker().isOverloadedOrVenting())
        {
            adjustedAmount *= 2f;
        }

        advanceCycle(adjustedAmount);
        applySpriteBrightness(weapon);
        updateLight(weapon);
    }

    /**
     * Reads timing and light settings from the weapon specification.
     *
     * @param weapon decorative weapon being initialized
     */
    private void initialize(WeaponAPI weapon)
    {
        if (weapon.getSpec().getTags().contains(HSIIds.SPECIAL_TAG.SHORT_INTERVAL_BLINKER))
        {
            intervalDuration = SHORT_INTERVAL_DURATION;
        }
        else if (weapon.getSpec().getTags().contains(HSIIds.SPECIAL_TAG.LONG_INTERVAL_BLINKER))
        {
            intervalDuration = LONG_INTERVAL_DURATION;
        }

        float blinkDuration = DEFAULT_BLINK_DURATION;
        if (weapon.getSpec().getTags().contains(HSIIds.SPECIAL_TAG.RAPID_BLINKER))
        {
            blinkDuration = RAPID_BLINK_DURATION;
        }
        fadeInDuration = blinkDuration * 0.5f;
        fadeOutDuration = blinkDuration * 0.5f;

        withLight = weapon.getSpec().getTags().contains(HSIIds.SPECIAL_TAG.WITH_LIGHT);
        lightColor = weapon.getSpec().getGlowColor();
        if (withLight)
        {
            light = new StandardLight(weapon.getLocation(), ZERO, ZERO, null);
            light.makePermanent();
        }

        initialized = true;
    }

    /**
     * Advances the blink state machine, including large frame-time overshoot.
     *
     * @param amount elapsed adjusted combat time in seconds
     */
    private void advanceCycle(float amount)
    {
        float remaining = Math.max(0f, amount);
        while (remaining > 0f)
        {
            float duration = getPhaseDuration();
            float step = Math.min(remaining, duration - phaseElapsed);
            phaseElapsed += step;
            remaining -= step;
            updateBrightnessForPhase(duration);

            if (phaseElapsed >= duration)
            {
                advancePhase();
            }
        }
    }

    /**
     * Returns the duration of the current cycle phase.
     *
     * @return current phase duration in seconds
     */
    private float getPhaseDuration()
    {
        switch (phase)
        {
            case FADE_IN:
                return fadeInDuration;
            case MAXIMUM_HOLD:
                return MAX_BRIGHTNESS_HOLD_DURATION;
            case FADE_OUT:
                return fadeOutDuration;
            case INTERVAL:
            default:
                return intervalDuration;
        }
    }

    /**
     * Calculates normalized brightness for the current phase.
     *
     * @param duration current phase duration in seconds
     */
    private void updateBrightnessForPhase(float duration)
    {
        switch (phase)
        {
            case FADE_IN:
                brightness = clamp(phaseElapsed / duration, 0f, 1f);
                break;
            case MAXIMUM_HOLD:
                brightness = 1f;
                break;
            case FADE_OUT:
                brightness = 1f - clamp(phaseElapsed / duration, 0f, 1f);
                break;
            case INTERVAL:
            default:
                brightness = 0f;
                break;
        }
    }

    /**
     * Moves to the next blink phase.
     *
     * <p>Large LED panels immediately begin another fade-in after fading out,
     * producing a breathing cycle. Point blinkers enter their configured dark
     * interval instead.</p>
     */
    private void advancePhase()
    {
        switch (phase)
        {
            case FADE_IN:
                phase = BlinkPhase.MAXIMUM_HOLD;
                break;
            case MAXIMUM_HOLD:
                phase = BlinkPhase.FADE_OUT;
                break;
            case FADE_OUT:
                phase = withLight ? BlinkPhase.FADE_IN : BlinkPhase.INTERVAL;
                break;
            case INTERVAL:
            default:
                phase = BlinkPhase.FADE_IN;
                break;
        }
        phaseElapsed = 0f;
    }

    /**
     * Applies the current pulse brightness to the weapon sprite.
     *
     * @param weapon decorative weapon whose sprite is updated
     */
    private void applySpriteBrightness(WeaponAPI weapon)
    {
        float spriteBrightness = brightness;
        if (withLight)
        {
            spriteBrightness = PANEL_MINIMUM_ALPHA
                    + (1f - PANEL_MINIMUM_ALPHA) * brightness;
        }

        Color color = weapon.getSprite().getColor();
        weapon.getSprite().setColor(new Color(
                color.getRed(), color.getGreen(), color.getBlue(),
                Math.round(clamp(spriteBrightness, 0f, 1f) * 255f)));
    }

    /**
     * Updates the GraphicsLib light at the decorative weapon's world position.
     *
     * <p>The light is deliberately unattached so that {@link StandardLight#setLocation(Vector2f)}
     * controls its actual position. It is removed at zero brightness because
     * GraphicsLib treats zero-sized or zero-intensity lights as expired.</p>
     *
     * @param weapon decorative weapon whose light is updated
     */
    private void updateLight(WeaponAPI weapon)
    {
        if (!withLight || light == null)
        {
            return;
        }

        if (brightness <= 0f)
        {
            light.setIntensity(0f);
            light.setSize(0f);
            if (lightAdded)
            {
                LightShader.removeLight(light);
                lightAdded = false;
            }
            return;
        }

        light.setLocation(weapon.getLocation());
        if (lightColor != null)
        {
            light.setColor(lightColor);
        }
        light.setIntensity(LIGHT_MAXIMUM_INTENSITY * brightness);
        light.setSize(LIGHT_MAXIMUM_SIZE * brightness);

        if (!lightAdded)
        {
            LightShader.addLight(light);
            lightAdded = true;
        }
    }

    /**
     * Removes the GraphicsLib light if it is currently registered.
     */
    private void removeLight()
    {
        if (light != null && lightAdded)
        {
            LightShader.removeLight(light);
            lightAdded = false;
        }
    }

    /**
     * Restricts a value to a closed range.
     *
     * @param value value to restrict
     * @param minimum lowest permitted value
     * @param maximum highest permitted value
     * @return restricted value
     */
    private float clamp(float value, float minimum, float maximum)
    {
        return Math.max(minimum, Math.min(maximum, value));
    }

    /**
     * Phases used by both point blinkers and large LED panels.
     */
    private enum BlinkPhase
    {
        /** Brightness rises from zero to one. */
        FADE_IN,

        /** Brightness remains at one for the configured peak duration. */
        MAXIMUM_HOLD,

        /** Brightness falls from one to zero. */
        FADE_OUT,

        /** Point blinkers remain dark before beginning another pulse. */
        INTERVAL
    }
}
