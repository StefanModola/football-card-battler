package model;


/**
 * Represents a single-use Tactic Spell card that triggers a unified {@link EffectType}
 * (optionally restricted to a specific {@link Position} target).
 *
 * @author Modola Stefan
 * @version 1.0
 */
public class TacticSpellCard extends AbstractCard
{
    private final EffectType effectType;
    private final int effectValue;
    private final Position targetPositionFilter;

    /**
     * Creates a new TacticSpellCard with the specified effect and optional position filter.
     */
    public TacticSpellCard(String id,String name,int energyCost,String club,String league,String nationality,Rarity rarity,EffectType effectType, int effectValue,Position targetPositionFilter)
    {
        super(id,name,energyCost,club,league,nationality,rarity);
        if(effectType == null || effectType==EffectType.NONE || effectValue<0)
        {
            throw new IllegalArgumentException("Effect type not registered correctly or effect value is invalid(cannot be negative)");
        }
        this.effectType=effectType;
        this.effectValue=effectValue;
        this.targetPositionFilter=targetPositionFilter;
    }

    public TacticSpellCard(TacticSpellCard other)
    {
        super(other);
        this.effectType=other.effectType;
        this.effectValue=other.effectValue;
        this.targetPositionFilter=other.targetPositionFilter;
        
    }
    
    /** Returns the required target {@link Position}, or {@code null} if unrestricted. */
    public Position getTargetPositionFilter()
    {
        return targetPositionFilter;
    }

    /** Returns {@code true} if this spell can only target units of a specific position. */
    public boolean hasPositionFilter()
    {
        return targetPositionFilter!=null;
    }

    /** Returns the numeric magnitude of this spell's effect. */
    public int getEffectValue()
    {
        return effectValue;
    }

    /** Returns the {@link EffectType} triggered when this spell is cast. */
    public EffectType getEffectType()
    {
        return effectType;
    }
    @Override
    public TacticSpellCard copy()
    {
        return new TacticSpellCard(this);
    }
}