package model;


/**
 * Represents a football Manager with a tactical {@link ManagerArchetype} power
 * that can be activated once per turn for {@code powerCost} Energy.
 *
 * @author Modola Stefan
 * @version 1.0
 */
public class ManagerCard
{
    private final String id;
    private final String name;
    private final ManagerArchetype archetype;
    private final int powerCost;
    private boolean powerUsedThisTurn;

    /**
     * Creates a ManagerCard with the specified archetype and activation cost.
     */
    public ManagerCard(String id,String name,ManagerArchetype archetype,int powerCost)
    {
        if(id==null || id.isBlank() || name==null || name.isBlank() || archetype==null || powerCost<0)
        {
           throw new IllegalArgumentException("ID/name/archetype not registered correctly or power cost value is invalid(cannot be negative)"); 
        }
        this.id=id;
        this.name=name;
        this.archetype=archetype;
        this.powerCost=powerCost;
        this.powerUsedThisTurn=false;
    }
    public ManagerCard(ManagerCard other)
    {
        if(other==null)
        {
            throw new IllegalArgumentException("Cannot copy a null manager");
        }
        this.id=other.id;
        this.name=other.name;
        this.archetype=other.archetype;
        this.powerCost=other.powerCost;
        this.powerUsedThisTurn=false;
    }
    /** Returns {@code true} if the Manager Power was already activated this turn. */
    public boolean isPowerUsedThisTurn()
    {
        return powerUsedThisTurn;
    }
    public String getId()
    {
        return id;
    }
    public String getName()
    {
        return name;
    }
    public ManagerArchetype getArchetype()
    {
        return archetype;
    }
    public int getPowerCost()
    {
        return powerCost;
    }
    public boolean canUsePower(int availableEnergy)
    {
        return powerUsedThisTurn==false && availableEnergy>=powerCost;
    }
    public void resetTurnState()
    {
        powerUsedThisTurn=false;
    }
    public void markPowerUsed()
    {
        if(powerUsedThisTurn)
        {
            throw new IllegalStateException("Power has already been used");
        }
        powerUsedThisTurn=true;
    }
    public ManagerCard copy()
    {
        return new ManagerCard(this);
    }
}