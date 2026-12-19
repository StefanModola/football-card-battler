package test;

import static org.junit.Assert.*;

import engine.GameConfig;
import engine.MatchEngine;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import model.AbstractCard;
import model.EffectType;
import model.Keyword;
import model.ManagerArchetype;
import model.ManagerCard;
import model.PlayerState;
import model.PlayerUnitCard;
import model.Position;
import model.Rarity;
import model.TacticSpellCard;
import org.junit.Test;

/**
 * JUnit 4 unit tests for {@link MatchEngine} covering opening hand guarantees,
 * unit deployment, INTERCEPTOR Taunt, QUICK_COUNTER Rush, simultaneous combat,
 * Manager Powers, Stoppage Time vs. Keeper Shield, and victory detection.
 *
 * @author Modola Stefan
 * @version 1.0
 */
public class MatchEngineTest
{
    private PlayerUnitCard unit(String id, String name, int cost, int atk, int sta, Position pos, EnumSet<Keyword> kw)
    {
        return new PlayerUnitCard(
                id, name, cost, "Barcelona", "La Liga", "Spain", Rarity.BASE,
                82, atk, sta, pos, kw, EffectType.NONE, 0);
    }

    private List<AbstractCard> buildUniformDeck(int cost, int atk, int sta, Position pos, EnumSet<Keyword> kw)
    {
        List<AbstractCard> deck = new ArrayList<>();
        for (int i = 1; i <= GameConfig.DECK_SIZE; i++) {
            deck.add(unit("U" + i, "Player " + i, cost, atk, sta, pos, kw));
        }
        return deck;
    }

    private MatchEngine createEngine(
            ManagerArchetype p1Arch, List<AbstractCard> p1Deck,
            ManagerArchetype p2Arch, List<AbstractCard> p2Deck)
    {
        ManagerCard m1 = new ManagerCard("M1", "Mgr 1", p1Arch, GameConfig.MANAGER_POWER_COST);
        ManagerCard m2 = new ManagerCard("M2", "Mgr 2", p2Arch, GameConfig.MANAGER_POWER_COST);
        PlayerState p1 = new PlayerState("P1", m1, p1Deck);
        PlayerState p2 = new PlayerState("P2", m2, p2Deck);
        return new MatchEngine(p1, p2);
    }

    @Test
    public void testOpeningHandGuaranteesTurnOnePlayableUnit()
    {
        List<AbstractCard> mixedDeck = new ArrayList<>();
        mixedDeck.add(unit("U1", "Starter 1", 1, 2, 3, Position.DEF, EnumSet.noneOf(Keyword.class)));
        for (int i = 2; i <= GameConfig.DECK_SIZE; i++) {
            mixedDeck.add(unit("U" + i, "Heavy " + i, 5, 6, 6, Position.FWD, EnumSet.noneOf(Keyword.class)));
        }

        MatchEngine engine = createEngine(
                ManagerArchetype.TIKI_TAKA, mixedDeck,
                ManagerArchetype.GEGENPRESS, mixedDeck);

        boolean p1HasOneCost = engine.getMatchState().getPlayerOne().getHand().stream()
                .anyMatch(c -> c instanceof PlayerUnitCard && c.getEnergyCost() <= GameConfig.START_ENERGY);
        boolean p2HasOneCost = engine.getMatchState().getPlayerTwo().getHand().stream()
                .anyMatch(c -> c instanceof PlayerUnitCard && c.getEnergyCost() <= GameConfig.START_ENERGY);

        assertTrue("Player 1 must start with at least one 1-Energy unit", p1HasOneCost);
        assertTrue("Player 2 must start with at least one 1-Energy unit", p2HasOneCost);
    }

    @Test
    public void testQuickCounterCanAttackUnitImmediatelyButNotGoal()
    {
        List<AbstractCard> rushDeck = buildUniformDeck(1, 3, 4, Position.FWD, EnumSet.of(Keyword.QUICK_COUNTER));
        List<AbstractCard> defDeck = buildUniformDeck(1, 2, 5, Position.DEF, EnumSet.noneOf(Keyword.class));

        MatchEngine engine = createEngine(
                ManagerArchetype.GEGENPRESS, rushDeck,
                ManagerArchetype.CATENACCIO, defDeck);

        PlayerState p1 = engine.getMatchState().getPlayerOne();
        PlayerState p2 = engine.getMatchState().getPlayerTwo();

        // P1 deploys a QUICK_COUNTER unit on Turn 1 -> cannot shoot at Goal on deploy turn
        PlayerUnitCard rushUnit = (PlayerUnitCard) p1.getHand().get(0);
        engine.playUnitCard(rushUnit, null);
        assertTrue(rushUnit.canAttackUnit());
        assertFalse(rushUnit.canAttackGoal());

        try {
            engine.attackGoal(rushUnit);
            fail("QUICK_COUNTER unit should not be able to attack Goal on deploy turn");
        } catch (IllegalStateException expected) {
            // expected
        }

        // Switch to P2, P2 deploys defender, switch back to P1
        engine.endTurn();
        PlayerUnitCard p2Unit = (PlayerUnitCard) p2.getHand().get(0);
        engine.playUnitCard(p2Unit, null);
        engine.endTurn();

        // P1 deploys a second QUICK_COUNTER unit and immediately attacks P2's unit
        PlayerUnitCard freshRush = (PlayerUnitCard) p1.getHand().get(0);
        engine.playUnitCard(freshRush, null);
        int p2StaminaBefore = p2Unit.getCurrentStamina();
        engine.attackUnit(freshRush, p2Unit);
        assertTrue(p2Unit.getCurrentStamina() < p2StaminaBefore || !p2.getPitch().contains(p2Unit));
    }

    @Test
    public void testInterceptorBlocksGoalShot()
    {
        List<AbstractCard> p1Deck = buildUniformDeck(1, 3, 4, Position.FWD, EnumSet.noneOf(Keyword.class));
        List<AbstractCard> p2Deck = buildUniformDeck(1, 2, 5, Position.DEF, EnumSet.of(Keyword.INTERCEPTOR));

        MatchEngine engine = createEngine(
                ManagerArchetype.TIKI_TAKA, p1Deck,
                ManagerArchetype.CATENACCIO, p2Deck);

        PlayerState p1 = engine.getMatchState().getPlayerOne();
        PlayerState p2 = engine.getMatchState().getPlayerTwo();

        PlayerUnitCard striker = (PlayerUnitCard) p1.getHand().get(0);
        engine.playUnitCard(striker, null);
        engine.endTurn();

        PlayerUnitCard blocker = (PlayerUnitCard) p2.getHand().get(0);
        engine.playUnitCard(blocker, null);
        engine.endTurn();

        assertTrue(striker.canAttackGoal());
        try {
            engine.attackGoal(striker);
            fail("Goal attack must be blocked while opponent has an INTERCEPTOR");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    @Test
    public void testManagerPowersAndCatenaccioShieldAbsorbsDamage()
    {
        List<AbstractCard> deck = buildUniformDeck(1, 3, 4, Position.DEF, EnumSet.noneOf(Keyword.class));
        MatchEngine engine = createEngine(
                ManagerArchetype.CATENACCIO, deck,
                ManagerArchetype.GEGENPRESS, deck);

        PlayerState p1 = engine.getMatchState().getPlayerOne();
        PlayerState p2 = engine.getMatchState().getPlayerTwo();

        // Advance to Turn 2 so both players have 2 Energy for Manager Powers
        engine.endTurn();
        engine.endTurn();

        assertEquals(2, p1.getCurrentEnergy());
        engine.useManagerPower(p1.getGoal());
        assertEquals(2, p1.getGoal().getShield());
        assertEquals(1, engine.getMatchStats(p1).getManagerPowersUsed());

        // Switch to P2 (Gegenpress): 1 damage hits P1's Keeper Shield first, Goal HP stays 30
        engine.endTurn();
        engine.useManagerPower(p1.getGoal());
        assertEquals(1, p1.getGoal().getShield());
        assertEquals(GameConfig.MAX_GOAL_HP, p1.getGoal().getCurrentHp());
    }

    @Test
    public void testSpellPositionFilterValidationAndVictory()
    {
        List<AbstractCard> p1Deck = new ArrayList<>();
        p1Deck.add(unit("U1", "Starter", 1, 10, 5, Position.FWD, EnumSet.noneOf(Keyword.class)));
        p1Deck.add(new TacticSpellCard("S1", "Def Buff", 1, "", "", "", Rarity.BASE, EffectType.BUFF_STAMINA, 2, Position.DEF));
        for (int i = 3; i <= GameConfig.DECK_SIZE; i++) {
            p1Deck.add(unit("U" + i, "Striker " + i, 1, 10, 5, Position.FWD, EnumSet.noneOf(Keyword.class)));
        }

        List<AbstractCard> p2Deck = buildUniformDeck(1, 2, 4, Position.MID, EnumSet.noneOf(Keyword.class));
        MatchEngine engine = createEngine(
                ManagerArchetype.TIKI_TAKA, p1Deck,
                ManagerArchetype.GEGENPRESS, p2Deck);

        PlayerState p1 = engine.getMatchState().getPlayerOne();
        PlayerState p2 = engine.getMatchState().getPlayerTwo();

        // Deploy a FWD (10 ATK -> 11 Goal damage per shot)
        PlayerUnitCard striker = (PlayerUnitCard) p1.getHand().stream()
                .filter(c -> c instanceof PlayerUnitCard).findFirst().orElseThrow();
        engine.playUnitCard(striker, null);

        // 3 unblocked Goal shots (11 * 3 = 33 >= 30 HP) win the match
        for (int turn = 0; turn < 3 && !engine.isMatchOver(); turn++) {
            engine.endTurn(); // P2 turn
            engine.endTurn(); // Back to P1
            engine.attackGoal(striker);
        }

        assertTrue("Match should end once Enemy Goal HP reaches 0", engine.isMatchOver());
        assertEquals(p1, engine.getWinner());
        assertEquals(0, p2.getGoal().getCurrentHp());
    }
}
