package model;
import engine.GameConfig;
import java.util.*;

/**
 * Holds all per-player runtime state during a match: shuffled 20-card deck, hand (max 7),
 * active 5-slot pitch, {@link GoalTarget}, {@link ManagerCard}, Energy curve, and Stoppage Time counter.
 *
 * @author Modola Stefan
 * @version 1.0
 */
public class PlayerState
{
    private final String playerName;
    private final GoalTarget goal;
    private final ManagerCard manager;
    private final Deque<AbstractCard> deck;
    private final List<AbstractCard> hand;
    private final List<PlayerUnitCard> pitch;
    private int currentEnergy;
    private int maxEnergy;
    private int stoppageTimeCounter;

    /**
     * Creates a new PlayerState by deep-copying and shuffling the provided 20-card deck.
     */
    public PlayerState(String playerName,ManagerCard manager,List<AbstractCard> startingDeck)
    {
        if(playerName==null || playerName.isBlank())
        {
            throw new IllegalArgumentException("Player name cannot be left blank");
        }
        if(manager==null)
        {
            throw new IllegalArgumentException("Manager cannot be null");
        }
        if(startingDeck==null)
        {
            throw new IllegalArgumentException("Starting deck cannot be null");
        }
        if(startingDeck.size()!=GameConfig.DECK_SIZE)
        {
            throw new IllegalArgumentException("Deck size incorrect");
        }
        List <AbstractCard>temp=new ArrayList<>();
        for(AbstractCard card :startingDeck)
        {
            if(card==null) throw new IllegalArgumentException("Card cannot be null");
            temp.add(card.copy());
        }
        Collections.shuffle(temp);
        this.deck=new ArrayDeque<>(temp);
        this.playerName=playerName;
        this.manager=manager.copy();
        this.goal=new GoalTarget(playerName,GameConfig.MAX_GOAL_HP);
        this.hand=new ArrayList<AbstractCard>();
        this.pitch=new ArrayList<PlayerUnitCard>();
        this.currentEnergy=0;
        this.maxEnergy=0;
        this.stoppageTimeCounter=0;
    }

    /** Returns the player's display name. */
    public String getPlayerName()
    {
        return playerName;
    }

    /** Returns this player's {@link GoalTarget}. */
    public GoalTarget getGoal()
    {
        return goal;
    }
    public int getDeckSize()
    {
        return deck.size();
    }
    public int getCurrentEnergy()
    {
        return currentEnergy;
    }
    public int getMaxEnergy()
    {
        return maxEnergy;
    }
    public int getStoppageTimeCounter()
    {
        return stoppageTimeCounter;
    }
    public List<AbstractCard> getHand()
    {
        return Collections.unmodifiableList(hand);
    }
    public List<PlayerUnitCard> getPitch()
    {
        return Collections.unmodifiableList(pitch);
    }
    public ManagerCard getManager()
    {
        return manager;
    }
    public void startNewTurn()
    {
        maxEnergy++;
        maxEnergy=Math.min(maxEnergy,GameConfig.MAX_ENERGY);
        manager.resetTurnState();
        currentEnergy=maxEnergy;
        for( PlayerUnitCard card:pitch)
        {
            card.resetForNewTurn();
        }
    }
    public void spendEnergy(int amount)
    {
        if(amount<0) throw new IllegalArgumentException("Spent energy amount cannot be negative");
        if(amount>currentEnergy) throw new IllegalArgumentException("Not enough energy");
        currentEnergy-=amount;
    }
    public AbstractCard drawCard()
    {
        AbstractCard temp=deck.pollFirst();
        if(temp==null){
        stoppageTimeCounter++;
        goal.takeDamage(stoppageTimeCounter);
        return null;
    }
    else
    {
        if(hand.size()<GameConfig.MAX_HAND_SIZE)
        {
            hand.add(temp);
        }
    }
    return temp;
    }

    /**
     * Deals the opening hand, guaranteeing at least one PlayerUnitCard affordable on Turn 1
     * (cost <= GameConfig.START_ENERGY) so both players can always deploy on Turn 1.
     */
    public void drawOpeningHand(int handSize)
    {
        if (handSize <= 0) {
            return;
        }
        AbstractCard guaranteedUnit = null;
        for (AbstractCard c : deck) {
            if (c instanceof PlayerUnitCard && c.getEnergyCost() <= GameConfig.START_ENERGY) {
                guaranteedUnit = c;
                break;
            }
        }
        if (guaranteedUnit == null) {
            for (AbstractCard c : deck) {
                if (c instanceof PlayerUnitCard) {
                    guaranteedUnit = c;
                    break;
                }
            }
        }
        int remaining = handSize;
        if (guaranteedUnit != null && deck.remove(guaranteedUnit)) {
            if (hand.size() < GameConfig.MAX_HAND_SIZE) {
                hand.add(guaranteedUnit);
            }
            remaining--;
        }
        for (int i = 0; i < remaining; i++) {
            drawCard();
        }
    }
    public boolean canDeployUnit()
    {

        return pitch.size()<GameConfig.MAX_PITCH_SLOTS;
    }
    public void addUnitToPitch(PlayerUnitCard unit)
    {
        if(unit==null) throw new IllegalArgumentException("Player not registered correctly");
        if(pitch.size()+1>GameConfig.MAX_PITCH_SLOTS) throw new IllegalStateException("Pitch full");
        pitch.add(unit);
    }
    public boolean removeUnitFromPitch(PlayerUnitCard unit)
    {

        return pitch.remove(unit);
    }
    public boolean removeCardFromHand(AbstractCard card)
    {

        return hand.remove(card);
    }
    public boolean hasInterceptorOnPitch()
    {
        for(PlayerUnitCard card:pitch)
        {
            if(card.hasKeyword(Keyword.INTERCEPTOR)==true)
            {
                return true;
            }
        }
        return false;
    }
}