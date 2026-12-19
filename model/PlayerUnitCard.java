package model;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
/**
 * Represents a deployable footballer card on the 5-slot pitch, extending {@link AbstractCard}
 * and implementing {@link Targetable}. Tracks OVR, base/bonus stats, {@link Position},
 * {@link Keyword}s, live Chemistry Diamonds (0-3), stamina, and per-turn attack readiness.
 *
 * @author Modola Stefan
 * @version 1.0
 */
public class PlayerUnitCard extends AbstractCard implements Targetable
{
    private final int overallRating;
    private final int baseAttack;
    private final int baseStamina;
    private final Position position;
    private final Set <Keyword> keywords;
    private final EffectType effectType;
    private final int effectValue;
    private int bonusAttack;
    private int bonusStamina;
    private int chemistryDiamonds;
    private int currentStamina;
    private boolean deployedThisTurn;
    private boolean canAttackThisTurn;

    /**
     * Creates a new PlayerUnitCard with validated rating, base combat stats, position, keywords, and optional triggered effect.
     */
    public PlayerUnitCard(String id,String name,int energyCost,String club,String league,String nationality,Rarity rarity,int overallRating, int baseAttack, int baseStamina, Position position, Set <Keyword> keywords, EffectType effectType,int effectValue)
    {
        super(id,name,energyCost,club,league,nationality,rarity);
        if(overallRating <75 || overallRating>91)
        {
            throw new IllegalArgumentException("Invalid overall rating(must be between 75 and 91)");
        }
        if(baseAttack <1)
        {
            throw new IllegalArgumentException("Invalid base attack value (must be at least 1)");
        }
        if(baseStamina <1)
        {
            throw new IllegalArgumentException("Invalid base stamina value (must be at least 1)");
        }
        if(position==null)
        {
            throw new IllegalArgumentException("Position not registered correctly");
        }
        if(effectValue <0)
        {
            throw new IllegalArgumentException("Invalid effect value (cannot be negative)");
        }
        if(effectType==null)
        {
            effectType=EffectType.NONE;
        }
        if(keywords==null || keywords.isEmpty())
        {
            this.keywords=EnumSet.noneOf(Keyword.class);
        }   else
                {
                    this.keywords=EnumSet.copyOf(keywords);            
                }
        this.canAttackThisTurn = this.keywords.contains(Keyword.QUICK_COUNTER);
        this.bonusAttack=0;
        this.bonusStamina=0;
        this.chemistryDiamonds=0;
        this.currentStamina=baseStamina;
        this.deployedThisTurn=true;
        this.overallRating=overallRating;
        this.baseAttack=baseAttack;
        this.baseStamina=baseStamina;
        this.position=position;
        this.effectType=effectType;
        this.effectValue=effectValue;
        
    }

    public PlayerUnitCard(PlayerUnitCard other)
    {
        super(other);
        this.overallRating=other.overallRating;
        this.baseAttack=other.baseAttack;
        this.baseStamina=other.baseStamina;
        this.position=other.position;
    if(other.keywords==null || other.keywords.isEmpty())
        {
            this.keywords=EnumSet.noneOf(Keyword.class);
        }   else
                {
                    this.keywords=EnumSet.copyOf(other.keywords);            
                }
        this.effectType=other.effectType;
        this.effectValue=other.effectValue;
        this.canAttackThisTurn = other.keywords.contains(Keyword.QUICK_COUNTER);
        this.bonusAttack=0;
        this.bonusStamina=0;
        this.chemistryDiamonds=0;
        this.currentStamina=other.baseStamina;
        this.deployedThisTurn=true;
    }

    public int getOverallRating()
    {
        // put your code here
       return overallRating;
    }
    public int getBaseAttack()
    {
        // put your code here
       return baseAttack;
    }
    public int getBaseStamina()
    {
        // put your code here
       return baseStamina;
    }
    public Position getPosition()
    {
        // put your code here
       return position;
    }
    public Set<Keyword> getKeywords()
    {
        // put your code here
       return Collections.unmodifiableSet(keywords);
    }
    public EffectType getEffectType()
    {
        // put your code here
       return effectType;
    }
    public int getEffectValue()
    {
        // put your code here
       return effectValue;
    }
    public int getEffectiveAttack()
    {
        // put your code here
       return  baseAttack+bonusAttack+chemistryDiamonds;
    }
    public int getEffectiveMaxStamina()
    {
        // put your code here
       return baseStamina+bonusStamina+chemistryDiamonds;
    }
    public int getGoalAttackDamage()
    {
        
       return Math.max(1,getEffectiveAttack()+position.getGoalDamageModifier());
    }
    public int getChemistryDiamonds()
    {
        return chemistryDiamonds;
    }
    public int getCurrentStamina()
    {
        return currentStamina;
    }
    public boolean hasKeyword(Keyword keyword)
    {
        return keyword!=null && keywords.contains(keyword);
    }
    public void setChemistryDiamonds(int diamonds)
    {
        if(diamonds<0 || diamonds>3)
        {
            throw new IllegalArgumentException("Diamonds are only in range 0-3.");
            
        }
        int diff=diamonds-chemistryDiamonds;
        chemistryDiamonds=diamonds;
        if(diff>0) currentStamina+=diff;
        if(diff<0)currentStamina=Math.min(currentStamina,getEffectiveMaxStamina());
    }
    public void applyStatBuff(int attackD,int staminaD)
    {
        if(attackD<0 || staminaD<0) throw new IllegalArgumentException("Stat buffs cannot be negative");
        bonusAttack+=attackD;
        bonusStamina+=staminaD;
        currentStamina+=staminaD;
    }
    public boolean canAttackUnit()
    {
        return canAttackThisTurn;
    }
    public boolean canAttackGoal()
    {
        return canAttackThisTurn && !deployedThisTurn;
    }
    public void markAttacked()
    {
        canAttackThisTurn=false;
    }
    public void resetForNewTurn()
    {
        canAttackThisTurn=true;
        deployedThisTurn=false;
    }
    @Override
    public int getCurrentHp()
    {
        return currentStamina;
    }
    @Override
    public void takeDamage(int amount)
    {
        if(amount<0) throw new IllegalArgumentException("Damage amount cannot be negative");
        currentStamina-=amount;
        currentStamina=Math.max(0,currentStamina);
    }
    @Override
    public void heal(int amount)
    {
        if(amount<0) throw new IllegalArgumentException("Heal amount cannot be negative");
        currentStamina+=amount;
        currentStamina=Math.min(getEffectiveMaxStamina(),currentStamina);
    }
    @Override
    public boolean isDestroyed()
    {
        return currentStamina<=0;
    }
    @Override
    public String getDisplayName()
    {
        return getName();
    }
    @Override
    public PlayerUnitCard copy()
    {
        return new PlayerUnitCard(this);
    }
}