package engine;
import java.util.List;
import model.PlayerUnitCard;
/**
 * Calculates live Squad Chemistry Diamonds (0-3) for active units on a player's 5-slot pitch
 * by counting matching non-blank Nationality, League, and Club links across teammates.
 *
 * @author Modola Stefan
 * @version 1.0
 */
public class ChemistryCalculator
{
    /**
     * Counts matching Nationality, League, and Club links between {@code unit} and all
     * other teammates currently on {@code pitch}, capped at {@link GameConfig#MAX_CHEMISTRY_DIAMONDS}.
     *
     * @param unit  the unit being evaluated
     * @param pitch the active units on the same side of the pitch
     * @return chemistry diamonds in {@code [0, 3]}
     */
    public int calculateDiamondsForUnit(PlayerUnitCard unit,List<PlayerUnitCard>pitch)
    {
        int link=0;
        if(unit ==null || pitch==null) throw new IllegalArgumentException("unit and pitch cannot be null");
        for(PlayerUnitCard teammate : pitch)
        {
            if(unit!=teammate && teammate!=null)
            {
                if(unit.getNationality().equalsIgnoreCase(teammate.getNationality()) && !unit.getNationality().isBlank())
                {
                    link++;
                }
                if(unit.getLeague().equalsIgnoreCase(teammate.getLeague()) && !unit.getLeague().isBlank())
                {
                    link++;
                }
                if(unit.getClub().equalsIgnoreCase(teammate.getClub()) && !unit.getClub().isBlank())
                {
                    link++;
                }
            }
        }
        return Math.min(link,GameConfig.MAX_CHEMISTRY_DIAMONDS);
    }

    /**
     * Recalculates and applies Chemistry Diamonds to every active unit on {@code pitch}.
     *
     * @param pitch the list of active units whose chemistry should be synchronized
     */
    public void updatePitchChemistry(List<PlayerUnitCard>pitch)
    {
        if(pitch==null) throw new IllegalArgumentException("Pitch cards not registered correctly");
        for(PlayerUnitCard card:pitch)
        {
            int chem=calculateDiamondsForUnit(card,pitch);
            card.setChemistryDiamonds(chem);
        }
    }
}