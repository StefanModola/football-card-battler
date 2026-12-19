package io;

import engine.GameConfig;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import model.AbstractCard;
import model.EffectType;
import model.Keyword;
import model.ManagerArchetype;
import model.ManagerCard;
import model.PlayerUnitCard;
import model.Position;
import model.Rarity;
import model.TacticSpellCard;

/**
 * Loads managers, cards, and validated 20-card starter decks from CSV resources.
 */
public class CsvDataLoader
{
    public Map<String, ManagerCard> loadManagers(String resourcePath) throws IOException
    {
        Map<String, ManagerCard> managers = new LinkedHashMap<>();
        try (BufferedReader reader = openResource(resourcePath)) {
            reader.readLine(); // skip header
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                String[] parts = line.split(",", -1);
                if (parts.length != 4) {
                    throw new IllegalArgumentException("Invalid manager row: " + line);
                }
                String id = parts[0].trim();
                String name = parts[1].trim();
                ManagerArchetype archetype = ManagerArchetype.valueOf(parts[2].trim());
                int powerCost = Integer.parseInt(parts[3].trim());

                managers.put(id, new ManagerCard(id, name, archetype, powerCost));
            }
        }
        return managers;
    }

    public Map<String, AbstractCard> loadCards(String resourcePath) throws IOException
    {
        Map<String, AbstractCard> cards = new LinkedHashMap<>();
        try (BufferedReader reader = openResource(resourcePath)) {
            reader.readLine(); // skip header
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                String[] parts = line.split(",", -1);
                if (parts.length != 16) {
                    throw new IllegalArgumentException("Invalid card row (expected 16 columns): " + line);
                }

                String type = parts[0].trim();
                String id = parts[1].trim();
                String name = parts[2].trim();
                int energyCost = Integer.parseInt(parts[3].trim());
                String club = parts[4].trim();
                String league = parts[5].trim();
                String nationality = parts[6].trim();
                Rarity rarity = Rarity.valueOf(parts[7].trim());
                EffectType effectType = EffectType.valueOf(parts[13].trim());
                int effectValue = Integer.parseInt(parts[14].trim());

                if (type.equalsIgnoreCase("UNIT")) {
                    int overallRating = Integer.parseInt(parts[8].trim());
                    int baseAttack = Integer.parseInt(parts[9].trim());
                    int baseStamina = Integer.parseInt(parts[10].trim());
                    Position position = Position.valueOf(parts[11].trim());
                    Set<Keyword> keywords = parseKeywords(parts[12].trim());

                    cards.put(id, new PlayerUnitCard(
                            id, name, energyCost, club, league, nationality, rarity,
                            overallRating, baseAttack, baseStamina, position,
                            keywords, effectType, effectValue));
                } else if (type.equalsIgnoreCase("SPELL")) {
                    String filterText = parts[15].trim();
                    Position targetPositionFilter = (filterText.isEmpty() || filterText.equalsIgnoreCase("NONE"))
                            ? null
                            : Position.valueOf(filterText);

                    cards.put(id, new TacticSpellCard(
                            id, name, energyCost, club, league, nationality, rarity,
                            effectType, effectValue, targetPositionFilter));
                } else {
                    throw new IllegalArgumentException("Unknown card type '" + type + "' in row: " + line);
                }
            }
        }
        return cards;
    }

    public Map<String, List<AbstractCard>> loadStarterDecks(
            String resourcePath,
            Map<String, AbstractCard> cardCatalog) throws IOException
    {
        if (cardCatalog == null) {
            throw new IllegalArgumentException("Card catalog cannot be null");
        }
        Map<String, List<AbstractCard>> decks = new LinkedHashMap<>();
        try (BufferedReader reader = openResource(resourcePath)) {
            reader.readLine(); // skip header
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                String[] parts = line.split(",", -1);
                if (parts.length != 3) {
                    throw new IllegalArgumentException("Invalid starter deck row: " + line);
                }
                String deckName = parts[0].trim();
                String[] cardIds = parts[2].trim().split("\\|");
                if (cardIds.length != GameConfig.DECK_SIZE) {
                    throw new IllegalArgumentException(
                            "Deck '" + deckName + "' must have " + GameConfig.DECK_SIZE + " cards, found " + cardIds.length);
                }

                List<AbstractCard> deck = new ArrayList<>();
                Map<String, Integer> copyCounts = new HashMap<>();
                for (String rawId : cardIds) {
                    String cardId = rawId.trim();
                    AbstractCard template = cardCatalog.get(cardId);
                    if (template == null) {
                        throw new IllegalArgumentException("Unknown card ID '" + cardId + "' in deck '" + deckName + "'");
                    }

                    int newCount = copyCounts.getOrDefault(cardId, 0) + 1;
                    int maxAllowed = getMaxCopiesAllowed(template);
                    if (newCount > maxAllowed) {
                        throw new IllegalArgumentException(
                                "Deck '" + deckName + "' exceeds copy limit (" + maxAllowed + ") for card " + cardId);
                    }
                    copyCounts.put(cardId, newCount);
                    deck.add(template.copy());
                }
                decks.put(deckName, deck);
            }
        }
        return decks;
    }

    public Map<String, String> loadStarterDeckManagers(String resourcePath) throws IOException
    {
        Map<String, String> deckManagers = new LinkedHashMap<>();
        try (BufferedReader reader = openResource(resourcePath)) {
            reader.readLine(); // skip header
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                String[] parts = line.split(",", -1);
                if (parts.length != 3) {
                    throw new IllegalArgumentException("Invalid starter deck row: " + line);
                }
                deckManagers.put(parts[0].trim(), parts[1].trim());
            }
        }
        return deckManagers;
    }

    private BufferedReader openResource(String resourcePath)
    {
        if (resourcePath == null || resourcePath.isBlank()) {
            throw new IllegalArgumentException("Resource path cannot be blank");
        }
        InputStream is = CsvDataLoader.class.getResourceAsStream(resourcePath);
        if (is == null) {
            throw new IllegalArgumentException("Resource not found: " + resourcePath);
        }
        return new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
    }

    private Set<Keyword> parseKeywords(String raw)
    {
        Set<Keyword> result = EnumSet.noneOf(Keyword.class);
        if (raw.isEmpty() || raw.equalsIgnoreCase("NONE")) {
            return result;
        }
        for (String token : raw.split("\\|")) {
            String trimmed = token.trim();
            if (!trimmed.isEmpty() && !trimmed.equalsIgnoreCase("NONE")) {
                result.add(Keyword.valueOf(trimmed));
            }
        }
        return result;
    }

    private int getMaxCopiesAllowed(AbstractCard card)
    {
        if (card instanceof PlayerUnitCard) {
            return GameConfig.MAX_SPECIAL_CARDS; // No duplicate footballers in a squad
        }
        if (card.getRarity().isSpecialRarity()) {
            return GameConfig.MAX_SPECIAL_CARDS;
        }
        return GameConfig.MAX_BASE_CARDS;
    }
}
