package model;


/**
 * Represents a player's Goal on the pitch, implementing {@link Targetable}.
 * Tracks Goal HP and Keeper Shield (which absorbs incoming damage before Goal HP).
 *
 * @author Modola Stefan
 * @version 1.0
 */
public class GoalTarget implements Targetable
{
    private final String ownerName;
    private final int maxHp;
    private int currentHp;
    private int shield;

    /**
     * Creates a Goal with full HP and zero initial Keeper Shield.
     */
    public GoalTarget(String ownerName,int maxHp)
    {
        if(ownerName==null || ownerName.isBlank() || maxHp<=0)
        {
            throw new IllegalArgumentException("Owner name not registered correctly or max HP value is invalid");
        }
        this.ownerName=ownerName;
        this.maxHp=maxHp;
        this.currentHp=maxHp;
        this.shield=0;
    }

    /** Returns the maximum Goal HP configured for the match. */
    public int getMaxHp()
    {
        return maxHp;
    }

    /** Returns the current Keeper Shield absorbing incoming Goal damage. */
    public int getShield()
    {
        return shield;
    }

    /** Adds non-negative Keeper Shield points to this Goal. */
    public void addShield(int amount)
    {
        if(amount<0)
        {
            throw new IllegalArgumentException("Shield amount cannot be negative");
        }
        shield+=amount;
    }
    @Override
    public int getCurrentHp()
    {
        return currentHp;
    }
    @Override
    public String getDisplayName()
    {
        return ownerName;
    }
    @Override
    public boolean isDestroyed()
    {
        return currentHp<=0;
    }
    @Override
    public void heal(int amount)
    {
        if(amount<0)
        {
            throw new IllegalArgumentException("Heal amount cannot be negative");
        }
        currentHp=Math.min(maxHp,currentHp+amount);
    }
    @Override
    public void takeDamage(int amount)
    {
        if(amount<0)
        {
            throw new IllegalArgumentException("Damage amount cannot be negative");
        }  
                    int absorbed=Math.min(shield,amount);
                    shield-=absorbed;
                    amount-=absorbed;
                    currentHp-=amount;
                    currentHp=Math.max(0,currentHp);
    }
}