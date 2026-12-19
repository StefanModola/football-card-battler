package engine;

import model.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Core rules engine for a 1v1 Football Card Battler match.
 * Enforces all turn transitions, card deployments, unified spell/trigger effects,
 * unit & Goal combat, {@link Keyword#INTERCEPTOR} Taunt blocking, Manager Powers,
 * live Chemistry recalculation, Stoppage Time, and per-player {@link MatchStats}.
 * Strictly decoupled from Swing UI.
 *
 * @author Modola Stefan
 * @version 1.0
 */
public class MatchEngine {
    /** Per-player match telemetry displayed on the Full-Time Match Summary screen. */
    public static class MatchStats {
        private int unitsDeployed;
        private int spellsCast;
        private int managerPowersUsed;
        private int goalDamageDealt;
        private int enemyUnitsDefeated;
        private int peakChemistryDiamonds;

        public int getUnitsDeployed() { return unitsDeployed; }
        public int getSpellsCast() { return spellsCast; }
        public int getManagerPowersUsed() { return managerPowersUsed; }
        public int getGoalDamageDealt() { return goalDamageDealt; }
        public int getEnemyUnitsDefeated() { return enemyUnitsDefeated; }
        public int getPeakChemistryDiamonds() { return peakChemistryDiamonds; }
    }

    private final MatchState matchState;
    private final ChemistryCalculator chemistryCalculator;
    private final List<String> combatLog;
    private final Map<PlayerState, MatchStats> statsByPlayer;

    /**
     * Creates a new match between {@code playerOne} and {@code playerTwo}, dealing guaranteed
     * Turn-1 playable opening hands and starting Player 1's first turn.
     */
    public MatchEngine(PlayerState playerOne, PlayerState playerTwo)
    {
        this.matchState= new MatchState(playerOne,playerTwo);
        this.chemistryCalculator=new ChemistryCalculator();
        this.combatLog=new ArrayList<>();
        this.statsByPlayer=new HashMap<>();
        this.statsByPlayer.put(playerOne, new MatchStats());
        this.statsByPlayer.put(playerTwo, new MatchStats());
        playerOne.drawOpeningHand(GameConfig.STARTING_HAND1_SIZE);
        playerTwo.drawOpeningHand(GameConfig.STARTING_HAND2_SIZE);
        playerOne.startNewTurn();
        playerOne.drawCard();
        combatLog.add("Kick off!");
    }

    public MatchStats getMatchStats(PlayerState player)
    {
        return statsByPlayer.computeIfAbsent(player, p -> new MatchStats());
    }

    private void recordPeakChemistry(PlayerState owner)
    {
        int totalDiamonds = 0;
        for (PlayerUnitCard u : owner.getPitch()) {
            totalDiamonds += u.getChemistryDiamonds();
        }
        MatchStats stats = getMatchStats(owner);
        if (totalDiamonds > stats.peakChemistryDiamonds) {
            stats.peakChemistryDiamonds = totalDiamonds;
        }
    }

    public MatchState getMatchState()
    {
        return matchState;
    }
    public List<String> getCombatLog()
    {
        return Collections.unmodifiableList(combatLog);
    }
    public boolean isMatchOver()
    {
        return matchState.isMatchOver();
    }
    public PlayerState getWinner()
    {
        return matchState.getWinner();
    }
    /**
     * Ends the active player's turn, switches control, refills energy, draws a card
     * (applying Stoppage Time damage if the deck is empty), and checks for victory.
     */
    public void endTurn()
    {
        if(isMatchOver()) throw new IllegalStateException("Match already over");
        matchState.switchActivePlayer();
        PlayerState player=matchState.getActivePlayer();
        player.startNewTurn();
        combatLog.add("new turn started");
        AbstractCard draw=player.drawCard();
        int stoppageTimeDamage=player.getStoppageTimeCounter();
        if(draw==null)
        {
            combatLog.add(stoppageTimeDamage + " damage dealt in stoppage time");
        }
        if(matchState.isMatchOver()==true)
        {
            if(getWinner()!=null)
            {
                combatLog.add(getWinner().getPlayerName()+ " won!");
            }
        }
    }

    /**
     * Deploys a {@link PlayerUnitCard} from the active player's hand onto the pitch,
     * recalculates live Squad Chemistry, and triggers any {@link Keyword#ON_DEPLOY} effect.
     */
    public void playUnitCard(PlayerUnitCard card, Targetable optionalTarget)
    {
        PlayerState active=matchState.getActivePlayer();
        PlayerState inactive=matchState.getInactivePlayer();
        List <AbstractCard>hand=active.getHand();

        int energy=active.getCurrentEnergy();
        if(matchState.isMatchOver())
        {
            throw new IllegalStateException("Match is over");
        }
        if(card==null)
        {
            throw new IllegalArgumentException("Card cannot be null");
        }
        if(!hand.contains(card))
        {
            throw new IllegalArgumentException("Card not in hand");
        }
        if(energy<card.getEnergyCost())
        {
            throw new IllegalArgumentException("Not enough energy");
        }
        if(!active.canDeployUnit())
        {
            throw new IllegalArgumentException("Cannot deploy unit on pitch");
        }
        if(card.hasKeyword(Keyword.ON_DEPLOY))
        {
            validateEffectTarget(card.getEffectType(),optionalTarget);
        }
        active.removeCardFromHand(card);
        active.spendEnergy(card.getEnergyCost());
        active.addUnitToPitch(card);
        getMatchStats(active).unitsDeployed++;
        chemistryCalculator.updatePitchChemistry(active.getPitch());
        recordPeakChemistry(active);
        if(card.hasKeyword(Keyword.ON_DEPLOY))
        {
            resolveEffect(active,inactive,card.getEffectType(), card.getEffectValue(),optionalTarget);
            if(card.getEffectType()==EffectType.DAMAGE)
            {
                cleanupExhaustedUnits(active,inactive);
                cleanupExhaustedUnits(inactive,active);
            }
        }
        combatLog.add(card.getName()+" deployed");

    }
    private void validateEffectTarget(EffectType type, Targetable target)
    {
        if(type==EffectType.DAMAGE || type==EffectType.HEAL_STAMINA)
                if(target==null)
                    throw new IllegalArgumentException("Target cannot be null");

        if(type==EffectType.BUFF_ATTACK || type==EffectType.BUFF_STAMINA || type==EffectType.BUFF_BOTH)
        {
            if(!(target instanceof PlayerUnitCard))
            {
                throw new IllegalArgumentException("target not an instance");
            }
        }
    }
    private void resolveEffect(PlayerState caster, PlayerState opponent, EffectType type, int value, Targetable target)
    {


        switch (type)
        {
            case NONE ->
                    {
                        combatLog.add("no effect applied");
                    }
            case DAMAGE ->
                    {
                        combatLog.add(value+" damage dealt");
                        target.takeDamage(value);
                        if (target == opponent.getGoal()) {
                            getMatchStats(caster).goalDamageDealt += value;
                        }
                    }
            case BUFF_BOTH ->
                    {
                        PlayerUnitCard unit=(PlayerUnitCard) target;
                        unit.applyStatBuff(value,value);
                        combatLog.add("Stamina and attack of "+unit.getDisplayName()+ " buffed with "+value+" points");
                    }
            case DRAW_CARD ->
            {
                for(int i=0;i<value;i++)
                    caster.drawCard();
                combatLog.add(caster.getPlayerName()+" has drawn "+value+" cards");
            }
            case BUFF_ATTACK ->
            {
                PlayerUnitCard unit=(PlayerUnitCard) target;
                unit.applyStatBuff(value,0);
                combatLog.add("attack of "+unit.getDisplayName()+" has been buffed with "+value+" points");
            }
            case GAIN_SHIELD ->
            {
                caster.getGoal().addShield(value);
                combatLog.add(value+" shield added to "+caster.getPlayerName()+"'s goal");
            }
            case BUFF_STAMINA ->
            {
                PlayerUnitCard unit=(PlayerUnitCard) target;
                unit.applyStatBuff(0,value);
                combatLog.add("stamina of "+unit.getDisplayName()+" has been buffed with "+value+" points");
            }
            case HEAL_STAMINA ->
            {
                target.heal(value);
                combatLog.add(target.getDisplayName()+" has been healed with "+value+" points");
            }
        }
    }

    private void cleanupExhaustedUnits(PlayerState owner, PlayerState opponent)
    {
        List<PlayerUnitCard> temp=new ArrayList<>(owner.getPitch());
        for(PlayerUnitCard card: temp)
        {
            if(card.isDestroyed())
            {
                owner.removeUnitFromPitch(card);
                getMatchStats(opponent).enemyUnitsDefeated++;
                combatLog.add(card.getDisplayName()+" is exhausted");
                chemistryCalculator.updatePitchChemistry(owner.getPitch());
                if(card.hasKeyword(Keyword.ON_EXHAUST) && card.getEffectType()!=EffectType.NONE)
                {
                    if(card.getEffectType()==EffectType.DAMAGE)
                    {
                        resolveEffect(owner,opponent,card.getEffectType(),card.getEffectValue(),opponent.getGoal());
                    }
                    else resolveEffect(owner,opponent,card.getEffectType(), card.getEffectValue(),null);
                }
            }
        }
    }
    /**
     * Casts a {@link TacticSpellCard} from the active player's hand on {@code target},
     * validating optional position restrictions and cleaning up exhausted units.
     */
    public void playSpellCard(TacticSpellCard card, Targetable target)
    {
        PlayerState active=matchState.getActivePlayer();
        PlayerState inactive=matchState.getInactivePlayer();

        if(isMatchOver()==true)
        {
            throw new IllegalArgumentException("match already over");
        }
        if(card==null)
        {
            throw new IllegalArgumentException("card cannot be null");
        }
        if(!active.getHand().contains(card))
        {
            throw new IllegalArgumentException("Spell not in active player's hand");
        }
        if(active.getCurrentEnergy()< card.getEnergyCost())
        {
            throw new IllegalArgumentException("Not enough energy");
        }
        if(card.hasPositionFilter())
        {
            if(!(target instanceof PlayerUnitCard))
            {
                throw new IllegalArgumentException("target not a player card");
            }
            PlayerUnitCard unit=(PlayerUnitCard) target;
            if(unit.getPosition()!=card.getTargetPositionFilter())
            {
                throw new IllegalArgumentException("Incorrect target position");
            }
        }
        validateEffectTarget(card.getEffectType(),target);
        active.spendEnergy(card.getEnergyCost());
        active.removeCardFromHand(card);
        getMatchStats(active).spellsCast++;
        if(target!=null)
        {
            combatLog.add(card.getName()+" played on "+target.getDisplayName());
        }
        else combatLog.add(card.getName()+" played");
        resolveEffect(active,inactive,card.getEffectType(), card.getEffectValue(),target);
        cleanupExhaustedUnits(active,inactive);
        cleanupExhaustedUnits(inactive,active);
    }
    /**
     * Resolves simultaneous combat between an active friendly {@code attacker} and an enemy {@code defender},
     * enforcing {@link Keyword#INTERCEPTOR} Taunt rules and cleaning up defeated units.
     */
    public void attackUnit(PlayerUnitCard attacker, PlayerUnitCard defender)
    {
        PlayerState active=matchState.getActivePlayer();
        PlayerState inactive=matchState.getInactivePlayer();
        if(isMatchOver())
        {
            throw new IllegalArgumentException("match already over");
        }
        if (attacker == null || defender == null) {
            throw new IllegalArgumentException("Attacker and defender cannot be null");
        }
        if(!active.getPitch().contains(attacker))
        {
            throw new IllegalArgumentException("Card not on pitch");
        }
        if(!inactive.getPitch().contains(defender))
        {
            throw new IllegalArgumentException("Card not on pitch");
        }
        if(inactive.hasInterceptorOnPitch() && !defender.hasKeyword(Keyword.INTERCEPTOR))
        {
            throw new IllegalArgumentException("Must attack the INTERCEPTOR FIRST");
        }
        if (!attacker.canAttackUnit()) {
            throw new IllegalStateException(attacker.getDisplayName() + " cannot attack right now");
        }
        int attackerDamage = attacker.getEffectiveAttack();
        int defenderDamage = defender.getEffectiveAttack();

        defender.takeDamage(attackerDamage);
        attacker.takeDamage(defenderDamage);
        attacker.markAttacked();
        combatLog.add(attacker.getDisplayName() + " attacked " + defender.getDisplayName() + " (" + attackerDamage + " vs " + defenderDamage + ")");
        cleanupExhaustedUnits(active, inactive);
        cleanupExhaustedUnits(inactive, active);
    }

    /**
     * Executes a direct shot at the opposing player's Goal using the unit's position-modified
     * Goal damage, blocked if the opponent controls any {@link Keyword#INTERCEPTOR}.
     */
    public void attackGoal(PlayerUnitCard attacker)
    {
        if (isMatchOver()) {
            throw new IllegalStateException("Match is already over");
        }
        if (attacker == null) {
            throw new IllegalArgumentException("Attacker cannot be null");
        }

        PlayerState active = matchState.getActivePlayer();
        PlayerState inactive = matchState.getInactivePlayer();

        if (!active.getPitch().contains(attacker)) {
            throw new IllegalArgumentException("Attacker is not on active player's pitch");
        }
        if (!attacker.canAttackGoal()) {
            throw new IllegalStateException(attacker.getDisplayName() + " cannot shoot at the Goal this turn");
        }
        if (inactive.hasInterceptorOnPitch()) {
            throw new IllegalArgumentException("Cannot shoot at Goal while opponent has an INTERCEPTOR");
        }

        int damage = attacker.getGoalAttackDamage();
        inactive.getGoal().takeDamage(damage);
        getMatchStats(active).goalDamageDealt += damage;
        attacker.markAttacked();

        combatLog.add(attacker.getDisplayName() + " shot at " + inactive.getGoal().getDisplayName()
                + " for " + damage + " damage");

        if (isMatchOver() && getWinner() != null) {
            combatLog.add(getWinner().getPlayerName() + " won!");
        }
    }

    /**
     * Activates the active player's once-per-turn {@link ManagerCard} power
     * ({@code TIKI_TAKA}, {@code GEGENPRESS}, or {@code CATENACCIO}).
     */
    public void useManagerPower(Targetable optionalTarget)
    {
        if (isMatchOver()) {
            throw new IllegalStateException("Match is already over");
        }

        PlayerState active = matchState.getActivePlayer();
        PlayerState inactive = matchState.getInactivePlayer();
        ManagerCard manager = active.getManager();

        if (!manager.canUsePower(active.getCurrentEnergy())) {
            throw new IllegalStateException("Manager power cannot be used right now");
        }

        switch (manager.getArchetype()) {
            case TIKI_TAKA -> {
                if (!(optionalTarget instanceof PlayerUnitCard) || !active.getPitch().contains(optionalTarget)) {
                    throw new IllegalArgumentException("Tiki-Taka requires a friendly unit on the pitch");
                }
                PlayerUnitCard unit = (PlayerUnitCard) optionalTarget;
                active.spendEnergy(manager.getPowerCost());
                manager.markPowerUsed();
                getMatchStats(active).managerPowersUsed++;
                unit.applyStatBuff(1, 1);
                combatLog.add(manager.getName() + " used Tiki-Taka on " + unit.getDisplayName() + " (+1/+1)");
            }
            case GEGENPRESS -> {
                boolean validEnemy = (optionalTarget == inactive.getGoal())
                        || (optionalTarget instanceof PlayerUnitCard && inactive.getPitch().contains(optionalTarget));
                if (!validEnemy) {
                    throw new IllegalArgumentException("Gegenpress requires an enemy unit or the enemy Goal");
                }
                active.spendEnergy(manager.getPowerCost());
                manager.markPowerUsed();
                getMatchStats(active).managerPowersUsed++;
                optionalTarget.takeDamage(1);
                if (optionalTarget == inactive.getGoal()) {
                    getMatchStats(active).goalDamageDealt += 1;
                }
                combatLog.add(manager.getName() + " used Gegenpress on " + optionalTarget.getDisplayName() + " (1 damage)");
                cleanupExhaustedUnits(inactive, active);
                if (isMatchOver() && getWinner() != null) {
                    combatLog.add(getWinner().getPlayerName() + " won!");
                }
            }
            case CATENACCIO -> {
                if (optionalTarget instanceof PlayerUnitCard) {
                    PlayerUnitCard unit = (PlayerUnitCard) optionalTarget;
                    if (!active.getPitch().contains(unit) || unit.getPosition() != Position.DEF) {
                        throw new IllegalArgumentException("Catenaccio heal requires a friendly DEF on the pitch");
                    }
                    active.spendEnergy(manager.getPowerCost());
                    manager.markPowerUsed();
                    getMatchStats(active).managerPowersUsed++;
                    unit.heal(2);
                    combatLog.add(manager.getName() + " used Catenaccio to heal " + unit.getDisplayName() + " (+2 Stamina)");
                } else if (optionalTarget == null || optionalTarget == active.getGoal()) {
                    active.spendEnergy(manager.getPowerCost());
                    manager.markPowerUsed();
                    getMatchStats(active).managerPowersUsed++;
                    active.getGoal().addShield(2);
                    combatLog.add(manager.getName() + " used Catenaccio (+2 Keeper Shield)");
                } else {
                    throw new IllegalArgumentException("Invalid target for Catenaccio");
                }
            }
        }
    }
}
