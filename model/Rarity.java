package model;


/**
 * Enumeration class Rarity - write a description of the enum class here
 *
 * @author (your name here)
 * @version (version number or date here)
 */
public enum Rarity
{
    BASE,FANS_FAVOURITE,TOP_MASTER,INVINCIBLE;
    public boolean isSpecialRarity()
    {
        return this!=BASE;
    }
}