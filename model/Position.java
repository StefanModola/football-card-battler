package model;


/**
 * Enumeration class Position - write a description of the enum class here
 *
 * @author (your name here)
 * @version (version number or date here)
 */
public enum Position
{
    DEF(-1),MID(0),FWD(1);
    private final int goalDamageModifier;
    Position(int goalDamageModifier)
    {
        this.goalDamageModifier=goalDamageModifier;
    }
    public int getGoalDamageModifier()
    {
        return goalDamageModifier;
    }
}