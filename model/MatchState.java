package model;


/**
 * Encapsulates match-level state for a 1v1 game, including both {@link PlayerState}
 * participants, the current turn counter, active player index, and victory detection.
 *
 * @author Modola Stefan
 * @version 1.0
 */
public class MatchState
{
    private final PlayerState playerOne;
    private final PlayerState playerTwo;
    private int turnNumber;
    private int activePlayerIndex;

    /**
     * Initializes a new match starting on Turn 1 with {@code playerOne} active.
     */
    public MatchState(PlayerState playerOne,PlayerState playerTwo)
    {
        if(playerOne==null || playerTwo==null || playerOne==playerTwo)
        {
            throw new IllegalArgumentException("Players not registered correctly");
        }
        this.playerOne=playerOne;
        this.playerTwo=playerTwo;
        this.turnNumber=1;
        this.activePlayerIndex=0;
    }

    /** Returns Player 1's state. */
    public PlayerState getPlayerOne()
    {
        return playerOne;
    }

    /** Returns Player 2's state. */
    public PlayerState getPlayerTwo()
    {
        return playerTwo;
    }

    /** Returns the current turn number (increments after both players complete a turn). */
    public int getTurnNumber() 
    {
        return turnNumber;
    }

    /** Returns 0 when Player 1 is active, or 1 when Player 2 is active. */
    public int getActivePlayerIndex()
    {
        return activePlayerIndex;
    }

    /** Returns the currently active {@link PlayerState}. */
    public PlayerState getActivePlayer()
    {
        if(activePlayerIndex==0) return playerOne;
        return playerTwo;
    }

    /** Returns the opposing (inactive) {@link PlayerState}. */
    public PlayerState getInactivePlayer()
    {
        if(activePlayerIndex==1) return playerOne;
        return playerTwo;
    }

    /** Switches control to the other player and increments the turn number after Player 2. */
    public void switchActivePlayer()
    {
        if(activePlayerIndex==0) activePlayerIndex=1;
        else {
        if(activePlayerIndex==1) activePlayerIndex=0;
        turnNumber++;
    }
    }

    /** Returns {@code true} when either player's Goal HP has reached zero. */
    public boolean isMatchOver()
    {
        return playerOne.getGoal().isDestroyed()||playerTwo.getGoal().isDestroyed() ;
    }

    /** Returns the winning {@link PlayerState}, or {@code null} in case of a draw or ongoing match. */
    public PlayerState getWinner()
    {
        if(playerOne.getGoal().isDestroyed() && !playerTwo.getGoal().isDestroyed())
        {
            return playerTwo;
        }
        if(!playerOne.getGoal().isDestroyed() && playerTwo.getGoal().isDestroyed())
        {
            return playerOne;
        }
        return null;
    }
}