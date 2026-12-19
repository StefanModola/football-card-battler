package test;

import static org.junit.Assert.*;

import engine.DraftSession;
import engine.GameConfig;
import io.CsvDataLoader;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import model.AbstractCard;
import model.PlayerUnitCard;
import model.TacticSpellCard;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * JUnit 4 unit tests for {@link DraftSession} and {@link CsvDataLoader}
 * verifying the 20-pick balanced schedule, duplicate-footballer prevention,
 * Turn-1 starter guarantee, and chemistry-aware Bot auto-drafting.
 *
 * @author Modola Stefan
 * @version 1.0
 */
public class DraftSessionTest
{
    private static Map<String, AbstractCard> catalog;

    @BeforeClass
    public static void loadCatalog() throws IOException
    {
        CsvDataLoader loader = new CsvDataLoader();
        catalog = loader.loadCards("/resources/cards.csv");
        assertFalse("Card catalog should load from classpath CSV", catalog.isEmpty());
    }

    @Test
    public void testHumanDraftProducesBalancedTwentyCardDeckWithoutDuplicateUnits()
    {
        DraftSession session = new DraftSession(catalog);
        int picks = 0;
        while (!session.isComplete()) {
            List<AbstractCard> choices = session.getCurrentChoices();
            assertEquals("Each draft pick should offer 3 choices", 3, choices.size());
            session.pickCard(0);
            picks++;
        }

        assertEquals(GameConfig.DECK_SIZE, picks);
        List<AbstractCard> deck = session.getDraftedDeck();
        assertEquals(GameConfig.DECK_SIZE, deck.size());

        Set<String> seenUnits = new HashSet<>();
        int unitCount = 0;
        int spellCount = 0;
        int turnOneUnits = 0;

        for (AbstractCard c : deck) {
            if (c instanceof PlayerUnitCard) {
                unitCount++;
                assertTrue("Duplicate footballer detected: " + c.getId(), seenUnits.add(c.getId()));
                if (c.getEnergyCost() <= GameConfig.START_ENERGY) {
                    turnOneUnits++;
                }
            } else if (c instanceof TacticSpellCard) {
                spellCount++;
            }
        }

        assertEquals("Draft should contain 15 player units", 15, unitCount);
        assertEquals("Draft should contain 5 tactic spells", 5, spellCount);
        assertTrue("Draft must guarantee at least 2 Turn-1 playable units", turnOneUnits >= 2);
    }

    @Test
    public void testBotAutoDraftDeckIsValidAndUnique()
    {
        List<AbstractCard> botDeck = DraftSession.autoDraftBotDeck(catalog);
        assertEquals(GameConfig.DECK_SIZE, botDeck.size());

        Set<String> unitIds = new HashSet<>();
        for (AbstractCard c : botDeck) {
            if (c instanceof PlayerUnitCard) {
                assertTrue("Bot draft must not contain duplicate footballers", unitIds.add(c.getId()));
            }
        }
        assertEquals(15, unitIds.size());
    }
}
