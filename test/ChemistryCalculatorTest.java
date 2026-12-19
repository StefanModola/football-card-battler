package test;

import static org.junit.Assert.*;

import engine.ChemistryCalculator;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import model.EffectType;
import model.Keyword;
import model.PlayerUnitCard;
import model.Position;
import model.Rarity;
import org.junit.Before;
import org.junit.Test;

/**
 * JUnit 4 unit tests for {@link ChemistryCalculator} and live Chemistry Diamond
 * stat/stamina adjustments on {@link PlayerUnitCard}.
 *
 * @author Modola Stefan
 * @version 1.0
 */
public class ChemistryCalculatorTest
{
    private ChemistryCalculator calculator;

    @Before
    public void setUp()
    {
        calculator = new ChemistryCalculator();
    }

    private PlayerUnitCard makeUnit(String id, String name, String club, String league, String nation, int atk, int sta)
    {
        return new PlayerUnitCard(
                id, name, 2, club, league, nation, Rarity.BASE,
                82, atk, sta, Position.MID, EnumSet.noneOf(Keyword.class), EffectType.NONE, 0);
    }

    @Test
    public void testSoloUnitHasZeroDiamonds()
    {
        PlayerUnitCard pedri = makeUnit("U01", "Pedri", "Barcelona", "La Liga", "Spain", 3, 4);
        List<PlayerUnitCard> pitch = List.of(pedri);

        assertEquals(0, calculator.calculateDiamondsForUnit(pedri, pitch));
        calculator.updatePitchChemistry(pitch);
        assertEquals(0, pedri.getChemistryDiamonds());
        assertEquals(3, pedri.getEffectiveAttack());
        assertEquals(4, pedri.getEffectiveMaxStamina());
    }

    @Test
    public void testSameClubSameLeagueSameNationCapsAtThreeDiamonds()
    {
        PlayerUnitCard pedri = makeUnit("U01", "Pedri", "Barcelona", "La Liga", "Spain", 3, 4);
        PlayerUnitCard yamal = makeUnit("U02", "Lamine Yamal", "Barcelona", "La Liga", "Spain", 4, 4);
        List<PlayerUnitCard> pitch = List.of(pedri, yamal);

        calculator.updatePitchChemistry(pitch);
        assertEquals(3, pedri.getChemistryDiamonds());
        assertEquals(3, yamal.getChemistryDiamonds());
        assertEquals(6, pedri.getEffectiveAttack());
        assertEquals(7, pedri.getEffectiveMaxStamina());
        assertEquals(7, pedri.getCurrentStamina());
    }

    @Test
    public void testSameLeagueDifferentClubGivesOneDiamond()
    {
        PlayerUnitCard pedri = makeUnit("U01", "Pedri", "Barcelona", "La Liga", "Spain", 3, 4);
        PlayerUnitCard valverde = makeUnit("U02", "Valverde", "Real Madrid", "La Liga", "Uruguay", 4, 5);
        List<PlayerUnitCard> pitch = List.of(pedri, valverde);

        calculator.updatePitchChemistry(pitch);
        assertEquals(1, pedri.getChemistryDiamonds());
        assertEquals(1, valverde.getChemistryDiamonds());
        assertEquals(4, pedri.getEffectiveAttack());
        assertEquals(5, pedri.getCurrentStamina());
    }

    @Test
    public void testLosingChemistryClampsStaminaWithoutDirectlySubtracting()
    {
        PlayerUnitCard pedri = makeUnit("U01", "Pedri", "Barcelona", "La Liga", "Spain", 3, 4);
        PlayerUnitCard araujo = makeUnit("U02", "Araujo", "Barcelona", "La Liga", "Uruguay", 3, 5);
        List<PlayerUnitCard> pitch = new ArrayList<>();
        pitch.add(pedri);
        pitch.add(araujo);

        // Club + League = 2 diamonds -> max stamina becomes 6, current becomes 6
        calculator.updatePitchChemistry(pitch);
        assertEquals(2, pedri.getChemistryDiamonds());
        assertEquals(6, pedri.getCurrentStamina());

        // Pedri takes 3 damage -> current stamina becomes 3
        pedri.takeDamage(3);
        assertEquals(3, pedri.getCurrentStamina());

        // Araujo leaves pitch -> Pedri drops to 0 diamonds (max stamina = 4), current stamina stays 3 (not 1!)
        pitch.remove(araujo);
        calculator.updatePitchChemistry(pitch);
        assertEquals(0, pedri.getChemistryDiamonds());
        assertEquals(4, pedri.getEffectiveMaxStamina());
        assertEquals(3, pedri.getCurrentStamina());
    }

    @Test
    public void testBlankMetadataDoesNotMatch()
    {
        PlayerUnitCard u1 = makeUnit("U01", "Free Agent 1", "", "", "", 2, 3);
        PlayerUnitCard u2 = makeUnit("U02", "Free Agent 2", "", "", "", 2, 3);
        assertEquals(0, calculator.calculateDiamondsForUnit(u1, List.of(u1, u2)));
    }

    @Test(expected = IllegalArgumentException.class)
    public void testNullPitchThrowsException()
    {
        calculator.updatePitchChemistry(null);
    }
}
