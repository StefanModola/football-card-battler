package engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import model.AbstractCard;
import model.PlayerUnitCard;
import model.TacticSpellCard;

/**
 * Manages a balanced 20-pick (1-of-3) Draft session for both human and Bot players.
 * Ensures fair tier distribution (low, medium, high, marquee specials, and tactic spells)
 * with occasional "odd/wildcard" picks (1 superstar among 2 lower-rated players) and
 * zero duplicate footballers.
 */
public class DraftSession
{
    public enum PickTier {
        TURN_ONE_STARTER("Turn-1 Starter (1 Energy)"),
        LOW_SQUAD("Squad Depth (Low OVR)"),
        WILDCARD_ODD_PICK("Wildcard Odd Pick! (1 Star vs 2 Low)"),
        MEDIUM_CORE("Core Squad (Medium OVR)"),
        HIGH_STARTER("Key Starter (High OVR)"),
        MARQUEE_SPECIAL("Marquee Superstar (Special 88+)"),
        BASE_SPELL("Tactic Spell (Base)"),
        SPECIAL_SPELL("Tactic Spell (Special)");

        private final String label;

        PickTier(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    private final List<PlayerUnitCard> allUnits = new ArrayList<>();
    private final List<TacticSpellCard> allSpells = new ArrayList<>();
    private final List<PickTier> schedule = new ArrayList<>();
    private final List<AbstractCard> draftedDeck = new ArrayList<>();
    private final Set<String> draftedUnitIds = new HashSet<>();
    private final Map<String, Integer> draftedSpellCounts = new HashMap<>();
    private final Random random = new Random();

    private List<AbstractCard> currentChoices = new ArrayList<>();

    public DraftSession(Map<String, AbstractCard> cardCatalog)
    {
        if (cardCatalog == null || cardCatalog.isEmpty()) {
            throw new IllegalArgumentException("Card catalog cannot be empty");
        }
        for (AbstractCard c : cardCatalog.values()) {
            if (c instanceof PlayerUnitCard) {
                allUnits.add((PlayerUnitCard) c);
            } else if (c instanceof TacticSpellCard) {
                allSpells.add((TacticSpellCard) c);
            }
        }
        buildBalancedSchedule();
        generateNextChoices();
    }

    private void buildBalancedSchedule()
    {
        // 15 Player Unit picks + 5 Tactic Spell picks = 20 cards
        // Guarantees at least 2 Turn-1 playable (1-Energy) units, balanced tiers,
        // and 2 thrilling "Odd/Wildcard" picks (1 superstar among 2 low-rated cards)!
        schedule.add(PickTier.TURN_ONE_STARTER);   // Pick 1
        schedule.add(PickTier.TURN_ONE_STARTER);   // Pick 2
        schedule.add(PickTier.LOW_SQUAD);          // Pick 3
        schedule.add(PickTier.LOW_SQUAD);          // Pick 4
        schedule.add(PickTier.WILDCARD_ODD_PICK);  // Pick 5 (Odd pick!)
        schedule.add(PickTier.MEDIUM_CORE);        // Pick 6
        schedule.add(PickTier.MEDIUM_CORE);        // Pick 7
        schedule.add(PickTier.MEDIUM_CORE);        // Pick 8
        schedule.add(PickTier.MEDIUM_CORE);        // Pick 9
        schedule.add(PickTier.WILDCARD_ODD_PICK);  // Pick 10 (Odd pick!)
        schedule.add(PickTier.HIGH_STARTER);       // Pick 11
        schedule.add(PickTier.HIGH_STARTER);       // Pick 12
        schedule.add(PickTier.HIGH_STARTER);       // Pick 13
        schedule.add(PickTier.MARQUEE_SPECIAL);    // Pick 14
        schedule.add(PickTier.MARQUEE_SPECIAL);    // Pick 15
        schedule.add(PickTier.BASE_SPELL);         // Pick 16
        schedule.add(PickTier.BASE_SPELL);         // Pick 17
        schedule.add(PickTier.BASE_SPELL);         // Pick 18
        schedule.add(PickTier.BASE_SPELL);         // Pick 19
        schedule.add(PickTier.SPECIAL_SPELL);      // Pick 20
    }

    public boolean isComplete()
    {
        return draftedDeck.size() >= GameConfig.DECK_SIZE;
    }

    public int getCurrentPickNumber()
    {
        return Math.min(draftedDeck.size() + 1, GameConfig.DECK_SIZE);
    }

    public PickTier getCurrentTier()
    {
        if (isComplete()) {
            return schedule.get(schedule.size() - 1);
        }
        return schedule.get(draftedDeck.size());
    }

    public List<AbstractCard> getCurrentChoices()
    {
        return Collections.unmodifiableList(currentChoices);
    }

    public List<AbstractCard> getDraftedDeck()
    {
        return Collections.unmodifiableList(draftedDeck);
    }

    public void pickCard(int choiceIndex)
    {
        if (isComplete()) {
            throw new IllegalStateException("Draft is already complete");
        }
        if (choiceIndex < 0 || choiceIndex >= currentChoices.size()) {
            throw new IllegalArgumentException("Invalid choice index: " + choiceIndex);
        }
        AbstractCard chosen = currentChoices.get(choiceIndex).copy();
        draftedDeck.add(chosen);

        if (chosen instanceof PlayerUnitCard) {
            draftedUnitIds.add(chosen.getId());
        } else {
            draftedSpellCounts.put(chosen.getId(), draftedSpellCounts.getOrDefault(chosen.getId(), 0) + 1);
        }

        if (!isComplete()) {
            generateNextChoices();
        } else {
            currentChoices = Collections.emptyList();
        }
    }

    /**
     * Auto-drafts a fair 20-card Bot deck using the exact same balanced tier schedule,
     * scoring each 1-of-3 choice by Club/League/Nation chemistry synergy + OVR.
     */
    public static List<AbstractCard> autoDraftBotDeck(Map<String, AbstractCard> cardCatalog)
    {
        DraftSession botDraft = new DraftSession(cardCatalog);
        while (!botDraft.isComplete()) {
            List<AbstractCard> choices = botDraft.getCurrentChoices();
            int bestIdx = 0;
            int bestScore = Integer.MIN_VALUE;
            for (int i = 0; i < choices.size(); i++) {
                int score = scoreChoiceForSynergy(choices.get(i), botDraft.getDraftedDeck());
                if (score > bestScore) {
                    bestScore = score;
                    bestIdx = i;
                }
            }
            botDraft.pickCard(bestIdx);
        }
        return new ArrayList<>(botDraft.getDraftedDeck());
    }

    private static int scoreChoiceForSynergy(AbstractCard candidate, List<AbstractCard> alreadyDrafted)
    {
        int score = 0;
        if (candidate instanceof PlayerUnitCard) {
            PlayerUnitCard u = (PlayerUnitCard) candidate;
            score += u.getOverallRating();
            for (AbstractCard existing : alreadyDrafted) {
                if (existing instanceof PlayerUnitCard) {
                    PlayerUnitCard mate = (PlayerUnitCard) existing;
                    if (!u.getClub().isBlank() && u.getClub().equalsIgnoreCase(mate.getClub())) {
                        score += 5;
                    }
                    if (!u.getLeague().isBlank() && u.getLeague().equalsIgnoreCase(mate.getLeague())) {
                        score += 3;
                    }
                    if (!u.getNationality().isBlank() && u.getNationality().equalsIgnoreCase(mate.getNationality())) {
                        score += 2;
                    }
                }
            }
        } else {
            score += 80 + candidate.getEnergyCost();
        }
        return score;
    }

    private void generateNextChoices()
    {
        PickTier tier = getCurrentTier();
        List<AbstractCard> picks = new ArrayList<>();

        switch (tier) {
            case TURN_ONE_STARTER -> picks.addAll(sampleUnits(u -> u.getEnergyCost() <= GameConfig.START_ENERGY, 3));
            case LOW_SQUAD -> picks.addAll(sampleUnits(u -> !u.getRarity().isSpecialRarity() && u.getOverallRating() <= 82, 3));
            case MEDIUM_CORE -> picks.addAll(sampleUnits(u -> !u.getRarity().isSpecialRarity() && u.getOverallRating() >= 81 && u.getOverallRating() <= 85, 3));
            case HIGH_STARTER -> picks.addAll(sampleUnits(u -> !u.getRarity().isSpecialRarity() && u.getOverallRating() >= 85, 3));
            case MARQUEE_SPECIAL -> picks.addAll(sampleUnits(u -> u.getRarity().isSpecialRarity() || u.getOverallRating() >= GameConfig.STAR_OVR_THRESHOLD, 3));
            case WILDCARD_ODD_PICK -> {
                // 1 high/special star mixed with 2 lower-rated players!
                List<AbstractCard> star = sampleUnits(
                        u -> u.getRarity().isSpecialRarity() || u.getOverallRating() >= 87, 1);
                Set<String> exclude = new HashSet<>();
                for (AbstractCard c : star) exclude.add(c.getId());
                List<AbstractCard> lows = sampleUnitsExcluding(
                        u -> !u.getRarity().isSpecialRarity() && u.getOverallRating() <= 83, 2, exclude);
                picks.addAll(star);
                picks.addAll(lows);
                Collections.shuffle(picks, random);
            }
            case BASE_SPELL -> picks.addAll(sampleSpells(s -> !s.getRarity().isSpecialRarity(), 3));
            case SPECIAL_SPELL -> picks.addAll(sampleSpells(s -> s.getRarity().isSpecialRarity(), 3));
        }

        // Fallback safety so we always present 3 unique choices if a narrow pool runs low
        if (picks.size() < 3) {
            boolean wantSpell = (tier == PickTier.BASE_SPELL || tier == PickTier.SPECIAL_SPELL);
            Set<String> alreadyInOffer = new HashSet<>();
            for (AbstractCard c : picks) alreadyInOffer.add(c.getId());
            if (wantSpell) {
                picks.addAll(sampleSpellsExcluding(s -> true, 3 - picks.size(), alreadyInOffer));
            } else {
                picks.addAll(sampleUnitsExcluding(u -> true, 3 - picks.size(), alreadyInOffer));
            }
        }

        currentChoices = picks;
    }

    private interface UnitFilter {
        boolean matches(PlayerUnitCard u);
    }

    private interface SpellFilter {
        boolean matches(TacticSpellCard s);
    }

    private List<AbstractCard> sampleUnits(UnitFilter filter, int count)
    {
        return sampleUnitsExcluding(filter, count, Collections.emptySet());
    }

    private List<AbstractCard> sampleUnitsExcluding(UnitFilter filter, int count, Set<String> excludedIds)
    {
        List<PlayerUnitCard> pool = new ArrayList<>();
        for (PlayerUnitCard u : allUnits) {
            if (!draftedUnitIds.contains(u.getId()) && !excludedIds.contains(u.getId()) && filter.matches(u)) {
                pool.add(u);
            }
        }
        Collections.shuffle(pool, random);
        List<AbstractCard> result = new ArrayList<>();
        for (int i = 0; i < Math.min(count, pool.size()); i++) {
            result.add(pool.get(i).copy());
        }
        return result;
    }

    private List<AbstractCard> sampleSpells(SpellFilter filter, int count)
    {
        return sampleSpellsExcluding(filter, count, Collections.emptySet());
    }

    private List<AbstractCard> sampleSpellsExcluding(SpellFilter filter, int count, Set<String> excludedIds)
    {
        List<TacticSpellCard> pool = new ArrayList<>();
        for (TacticSpellCard s : allSpells) {
            int maxCopies = s.getRarity().isSpecialRarity() ? GameConfig.MAX_SPECIAL_CARDS : GameConfig.MAX_BASE_CARDS;
            int owned = draftedSpellCounts.getOrDefault(s.getId(), 0);
            if (owned < maxCopies && !excludedIds.contains(s.getId()) && filter.matches(s)) {
                pool.add(s);
            }
        }
        Collections.shuffle(pool, random);
        List<AbstractCard> result = new ArrayList<>();
        for (int i = 0; i < Math.min(count, pool.size()); i++) {
            result.add(pool.get(i).copy());
        }
        return result;
    }
}
