package engine;


/**
 * Centralized immutable rule constants for Football Card Battler
 * (Goal HP, pitch capacity, hand/deck limits, energy curve, and chemistry bounds).
 *
 * @author Modola Stefan
 * @version 1.0
 */
public final class GameConfig
{
    public static final int MAX_GOAL_HP=30;
    public static final int MAX_PITCH_SLOTS=5;
    public static final int MAX_HAND_SIZE=7;
    public static final int START_ENERGY=1;
    public static final int MAX_ENERGY=10;
    public static final int DECK_SIZE=20;
    public static final int STARTING_HAND1_SIZE=3;
    public static final int STARTING_HAND2_SIZE=4;
    public static final int MIN_CHEMISTRY_DIAMONDS=0;
    public static final int MAX_CHEMISTRY_DIAMONDS=3;
    public static final int MANAGER_POWER_COST=2;
    public static final int MAX_BASE_CARDS=2;
    public static final int MAX_SPECIAL_CARDS=1;
    public static final int STAR_OVR_THRESHOLD=88;

    private GameConfig()
    {
        // Utility class; not instantiable
    }
}