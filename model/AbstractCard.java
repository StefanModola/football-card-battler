package model;


/**
 * Base abstract class for all playable cards in Football Card Battler
 * ({@link PlayerUnitCard} and {@link TacticSpellCard}).
 * Stores immutable identity, energy cost, rarity, and football chemistry metadata.
 *
 * @author Modola Stefan
 * @version 1.0
 */
public abstract class AbstractCard
{
    private final String id;
    private final String name;
    private final int energyCost;
    private final String club,league,nationality;
    private final Rarity rarity;

    /**
     * Creates a new card with validated core metadata.
     */
    protected AbstractCard(String id,String name,int energyCost,String club,String league,String nationality,Rarity rarity)
    {
        if(id==null || id.isBlank() || name==null || name.isBlank() || energyCost<0 || rarity==null)
        {
            throw new IllegalArgumentException("Id/name/rarity not correctly registered or energy cost value is invalid(cannot be negative)");
        }
        this.id=id;
        this.name=name;
        this.energyCost=energyCost;
        this.rarity=rarity;
        if(club==null) this.club="";
        else this.club=club;
        if(nationality==null) this.nationality="";
        else this.nationality=nationality;
        if(league==null) this.league="";
        else this.league=league;
    }

    /**
     * Copy constructor used by subclasses to produce independent card instances per match.
     */
    protected AbstractCard(AbstractCard other)
    {
        if(other==null)
        {
            throw new IllegalArgumentException("Cannot copy a null card");
        }
        this.id=other.id;
        this.name=other.name;
        this.energyCost=other.energyCost;
        this.rarity=other.rarity;
        this.club=other.club;
        this.nationality=other.nationality;
        this.league=other.league;
    }
    
    /**
     * Returns an independent deep copy of this card for deck/match isolation.
     */
    public abstract AbstractCard copy();
    public String getId()
    {
        return id;
    }
    public String getName()
    {
        return name;
    }
    public String getClub()
    {
        return club;
    }
    public String getNationality()
    {
        return nationality;
    }
    public String getLeague()
    {
        return league;
    }
    public int getEnergyCost()
    {
        return energyCost;
    }
    public Rarity getRarity()
    {
        return rarity;
    }
}