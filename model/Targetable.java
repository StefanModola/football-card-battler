package model;


/**
 * Common contract for any entity on the pitch that can receive damage, be healed,
 * and be defeated/destroyed (both {@link PlayerUnitCard} and {@link GoalTarget}).
 *
 * @author Modola Stefan
 * @version 1.0
 */
public interface Targetable
{
    /** Returns the current health or stamina value of this target. */
    int getCurrentHp();

    /** Applies non-negative damage to this target. */
    void takeDamage(int amount);

    /** Restores health or stamina up to this target's effective maximum. */
    void heal(int amount);

    /** Returns {@code true} when this target's HP/Stamina has reached zero. */
    boolean isDestroyed();

    /** Returns the human-readable name shown in combat logs and UI banners. */
    String getDisplayName();
}