package ui;

import io.CsvDataLoader;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import model.AbstractCard;
import model.ManagerCard;
import model.PlayerState;

/**
 * Kickoff setup screen: choose player name, starter deck, Manager, and Bot opponent.
 * Also serves as the main entry point for the Football Card Battler.
 */
public class SetupFrame extends JFrame
{
    private static final Color BG_DARK = new Color(22, 28, 36);
    private static final Color CARD_BG = new Color(34, 43, 56);
    private static final Color PITCH_GREEN = new Color(46, 139, 87);
    private static final Color GOLD = new Color(245, 197, 66);
    private static final Color TEXT_LIGHT = new Color(238, 242, 247);
    private static final Color TEXT_MUTED = new Color(170, 182, 198);

    private static boolean tutorialShownOnce = false;

    private final Map<String, ManagerCard> managers;
    private final Map<String, AbstractCard> cardCatalog;
    private final Map<String, List<AbstractCard>> starterDecks;
    private final Map<String, String> deckDefaultManagers;

    private JTextField playerNameField;
    private JComboBox<String> playerDeckBox;
    private JComboBox<String> playerManagerBox;
    private JComboBox<String> botDeckBox;
    private JLabel managerInfoLabel;

    public SetupFrame() throws IOException
    {
        CsvDataLoader loader = new CsvDataLoader();
        this.managers = loader.loadManagers("/resources/managers.csv");
        this.cardCatalog = loader.loadCards("/resources/cards.csv");
        this.starterDecks = loader.loadStarterDecks("/resources/starter_decks.csv", this.cardCatalog);
        this.deckDefaultManagers = loader.loadStarterDeckManagers("/resources/starter_decks.csv");

        setTitle("Football Card Battler — Match Setup");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(760, 480));
        setLocationRelativeTo(null);

        buildUi();
        pack();
        setLocationRelativeTo(null);
    }

    private void buildUi()
    {
        JPanel root = new JPanel(new BorderLayout(16, 16));
        root.setBackground(BG_DARK);
        root.setBorder(BorderFactory.createEmptyBorder(24, 28, 24, 28));

        // Header
        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));

        JLabel title = new JLabel("FOOTBALL CARD BATTLER");
        title.setFont(new Font("SansSerif", Font.BOLD, 28));
        title.setForeground(GOLD);
        title.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel subtitle = new JLabel("1v1 Tactical Football Card Game — Build Chemistry, Break Interceptors, Score Goals");
        subtitle.setFont(new Font("SansSerif", Font.PLAIN, 13));
        subtitle.setForeground(TEXT_MUTED);
        subtitle.setAlignmentX(Component.CENTER_ALIGNMENT);

        header.add(title);
        header.add(Box.createVerticalStrut(6));
        header.add(subtitle);
        root.add(header, BorderLayout.NORTH);

        // Center form card
        JPanel formCard = new JPanel(new GridBagLayout());
        formCard.setBackground(CARD_BG);
        formCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(62, 76, 96), 1),
                BorderFactory.createEmptyBorder(20, 24, 20, 24)));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 8, 8, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        String[] deckNames = starterDecks.keySet().toArray(new String[0]);
        String[] managerLabels = managers.values().stream()
                .map(m -> m.getId() + " - " + m.getName() + " (" + m.getArchetype() + ")")
                .toArray(String[]::new);

        playerNameField = new JTextField("Manager Stefan", 18);
        playerDeckBox = new JComboBox<>(deckNames);
        playerManagerBox = new JComboBox<>(managerLabels);
        botDeckBox = new JComboBox<>(deckNames);
        if (deckNames.length > 1) {
            botDeckBox.setSelectedIndex(1);
        }

        managerInfoLabel = new JLabel("", SwingConstants.LEFT);
        managerInfoLabel.setFont(new Font("SansSerif", Font.ITALIC, 12));
        managerInfoLabel.setForeground(GOLD);

        playerDeckBox.addActionListener(e -> syncDefaultManagerForSelectedDeck());
        playerManagerBox.addActionListener(e -> updateManagerDescription());
        syncDefaultManagerForSelectedDeck();

        addFormRow(formCard, gbc, 0, "Your Club / Name:", playerNameField);
        addFormRow(formCard, gbc, 1, "Your 20-Card Squad:", playerDeckBox);
        addFormRow(formCard, gbc, 2, "Your Manager:", playerManagerBox);

        gbc.gridx = 1;
        gbc.gridy = 3;
        gbc.weightx = 1.0;
        formCard.add(managerInfoLabel, gbc);

        addFormRow(formCard, gbc, 4, "Bot Opponent Squad:", botDeckBox);

        root.add(formCard, BorderLayout.CENTER);

        // Bottom buttons
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 6));
        buttons.setOpaque(false);

        JButton tutorialBtn = createStyledButton("How to Play", new Color(58, 90, 140));
        tutorialBtn.addActionListener(e -> showTutorialDialog(this));

        JButton demoBtn = createStyledButton("Watch Demo (Bot vs Bot)", new Color(108, 62, 168));
        demoBtn.addActionListener(e -> startDemoMatch());

        JButton draftBtn = createStyledButton("FUT DRAFT (1-of-3)!", new Color(185, 132, 22));
        draftBtn.setFont(new Font("SansSerif", Font.BOLD, 14));
        draftBtn.addActionListener(e -> startDraft());

        JButton kickoffBtn = createStyledButton("QUICK MATCH!", PITCH_GREEN);
        kickoffBtn.setFont(new Font("SansSerif", Font.BOLD, 14));
        kickoffBtn.addActionListener(e -> startMatch());

        buttons.add(tutorialBtn);
        buttons.add(demoBtn);
        buttons.add(draftBtn);
        buttons.add(kickoffBtn);
        root.add(buttons, BorderLayout.SOUTH);

        setContentPane(root);
    }

    private void addFormRow(JPanel panel, GridBagConstraints gbc, int row, String labelText, Component field)
    {
        JLabel label = new JLabel(labelText);
        label.setFont(new Font("SansSerif", Font.BOLD, 13));
        label.setForeground(TEXT_LIGHT);

        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.0;
        panel.add(label, gbc);

        gbc.gridx = 1;
        gbc.gridy = row;
        gbc.weightx = 1.0;
        panel.add(field, gbc);
    }

    private void syncDefaultManagerForSelectedDeck()
    {
        String deckName = (String) playerDeckBox.getSelectedItem();
        if (deckName == null) {
            return;
        }
        String defaultManagerId = deckDefaultManagers.get(deckName);
        if (defaultManagerId != null) {
            for (int i = 0; i < playerManagerBox.getItemCount(); i++) {
                if (playerManagerBox.getItemAt(i).startsWith(defaultManagerId + " -")) {
                    playerManagerBox.setSelectedIndex(i);
                    break;
                }
            }
        }
        updateManagerDescription();
    }

    private void updateManagerDescription()
    {
        ManagerCard manager = getSelectedPlayerManager();
        if (manager == null) {
            managerInfoLabel.setText("");
            return;
        }
        String desc = switch (manager.getArchetype()) {
            case TIKI_TAKA -> "2 Energy Power: Give a friendly unit +1/+1.";
            case GEGENPRESS -> "2 Energy Power: Deal 1 damage to any enemy unit or Goal.";
            case CATENACCIO -> "2 Energy Power: +2 Keeper Shield to your Goal OR heal a friendly DEF +2.";
        };
        managerInfoLabel.setText(desc);
    }

    private ManagerCard getSelectedPlayerManager()
    {
        String selected = (String) playerManagerBox.getSelectedItem();
        if (selected == null) {
            return null;
        }
        String managerId = selected.split(" - ")[0].trim();
        return managers.get(managerId);
    }

    private void startMatch()
    {
        String playerName = playerNameField.getText().trim();
        if (playerName.isBlank()) {
            playerName = "Player 1";
        }

        String playerDeckName = (String) playerDeckBox.getSelectedItem();
        String botDeckName = (String) botDeckBox.getSelectedItem();
        ManagerCard playerManager = getSelectedPlayerManager();
        String botManagerId = deckDefaultManagers.get(botDeckName);
        ManagerCard botManager = managers.get(botManagerId);

        PlayerState human = new PlayerState(playerName, playerManager, starterDecks.get(playerDeckName));
        PlayerState bot = new PlayerState("Bot (" + botDeckName + ")", botManager, starterDecks.get(botDeckName));

        MatchArenaFrame arena = new MatchArenaFrame(human, bot);
        arena.setVisible(true);
        dispose();

        if (!tutorialShownOnce) {
            tutorialShownOnce = true;
            SwingUtilities.invokeLater(() -> showTutorialDialog(arena));
        }
    }

    private void startDemoMatch()
    {
        String deck1Name = (String) playerDeckBox.getSelectedItem();
        String deck2Name = (String) botDeckBox.getSelectedItem();
        ManagerCard mgr1 = getSelectedPlayerManager();
        ManagerCard mgr2 = managers.get(deckDefaultManagers.get(deck2Name));

        PlayerState bot1 = new PlayerState("Bot 1 (" + deck1Name + ")", mgr1.copy(), starterDecks.get(deck1Name));
        PlayerState bot2 = new PlayerState("Bot 2 (" + deck2Name + ")", mgr2.copy(), starterDecks.get(deck2Name));

        MatchArenaFrame arena = new MatchArenaFrame(bot1, bot2, true);
        arena.setVisible(true);
        dispose();
    }

    private void startDraft()
    {
        String playerName = playerNameField.getText().trim();
        if (playerName.isBlank()) {
            playerName = "Player 1";
        }
        ManagerCard playerManager = getSelectedPlayerManager();
        String botDeckName = (String) botDeckBox.getSelectedItem();
        ManagerCard botManager = managers.get(deckDefaultManagers.get(botDeckName));

        boolean showTut = !tutorialShownOnce;
        tutorialShownOnce = true;

        DraftFrame draft = new DraftFrame(playerName, playerManager, botManager, cardCatalog, showTut);
        draft.setVisible(true);
        dispose();
    }

    public static JButton createStyledButton(String text, Color bg)
    {
        JButton btn = new JButton(text);
        btn.setBackground(bg);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setFont(new Font("SansSerif", Font.BOLD, 13));
        btn.setBorder(BorderFactory.createEmptyBorder(10, 18, 10, 18));
        return btn;
    }

    /**
     * Multi-step game-style tutorial popup for first-time players.
     */
    public static void showTutorialDialog(JFrame parent)
    {
        String[] titles = {
            "1 / 4 — Objective & Energy Curve",
            "2 / 4 — Positions & Chemistry Diamonds",
            "3 / 4 — Keywords & Combat Rules",
            "4 / 4 — Manager Powers & Controls"
        };

        String[] pages = {
            "<html><body style='width:420px; font-family:SansSerif; color:#EEF2F7;'>"
                + "<h3 style='color:#F5C542;'>Score Goals to Win!</h3>"
                + "<p>Reduce the opponent's <b>Goal HP from 30 to 0</b> to win the match.</p><br>"
                + "<ul>"
                + "<li><b>Keeper Shield:</b> Absorbs incoming Goal damage before HP drops.</li>"
                + "<li><b>Energy Curve:</b> Starts at <b>1 Energy</b> on Turn 1 and grows +1 each turn (up to 10).</li>"
                + "<li><b>20-Card Squad:</b> 15 unique real footballers + 5 tactic spells (max hand size 7).</li>"
                + "<li><b>Stoppage Time:</b> Drawing from an empty deck deals 1, 2, 3... damage to your Goal!</li>"
                + "</ul></body></html>",

            "<html><body style='width:420px; font-family:SansSerif; color:#EEF2F7;'>"
                + "<h3 style='color:#F5C542;'>Football Positions & Live Chemistry</h3>"
                + "<ul>"
                + "<li><b style='color:#64B5F6;'>DEF (Defender):</b> High Stamina wall; deals <b>-1 damage</b> (min 1) when shooting at the Goal.</li>"
                + "<li><b style='color:#81C784;'>MID (Midfielder):</b> Balanced stats; <b>+0</b> Goal modifier; playmaking & card draw.</li>"
                + "<li><b style='color:#E57373;'>FWD (Forward):</b> High Attack finisher; deals <b>+1 bonus damage</b> to the Goal!</li>"
                + "</ul><br>"
                + "<p><b style='color:#F5C542;'>Chemistry Diamonds (◆ 0 to 3):</b><br>"
                + "Teammates on your 5-slot pitch earn <b>+1 Attack & +1 Stamina per Diamond</b> for matching "
                + "<b>Club, League, and Nationality</b> links across your pitch!</p></body></html>",

            "<html><body style='width:420px; font-family:SansSerif; color:#EEF2F7;'>"
                + "<h3 style='color:#F5C542;'>4 Core Keywords & Combat</h3>"
                + "<ul>"
                + "<li><b>INTERCEPTOR (Taunt):</b> Enemies MUST eliminate all your INTERCEPTORs before attacking other units or your Goal.</li>"
                + "<li><b>QUICK_COUNTER (Rush):</b> Can attack enemy <i>units</i> immediately on the turn deployed (cannot shoot at the Goal until next turn).</li>"
                + "<li><b>ON_DEPLOY:</b> Triggers automatically when played onto the pitch.</li>"
                + "<li><b>ON_EXHAUST:</b> Triggers when a unit's Stamina drops to 0.</li>"
                + "</ul><br>"
                + "<p><b>Simultaneous Combat:</b> Units deal their effective Attack to each other at the same time. Direct Goal shots take no return damage!</p></body></html>",

            "<html><body style='width:420px; font-family:SansSerif; color:#EEF2F7;'>"
                + "<h3 style='color:#F5C542;'>How to Play on This Board</h3>"
                + "<ol>"
                + "<li><b>Play a Card:</b> Click any card in your Hand. If it needs a target, click the highlighted target (unit or Goal) next!</li>"
                + "<li><b>Attack:</b> Units with a <b style='color:#66BB6A;'>green border</b> are ready! Click your unit, then click an enemy unit OR the <b>Enemy Goal</b> button.</li>"
                + "<li><b>Manager Power (2 Energy, once/turn):</b> Click your Manager button, then click a valid target (for Catenaccio, click your Goal for +2 Shield or a friendly DEF to heal +2).</li>"
                + "<li><b>End Turn:</b> Click <b>End Turn</b> to let the Bot take its turn!</li>"
                + "</ol></body></html>"
        };

        JDialog dialog = new JDialog(parent, "How to Play — Football Card Battler", true);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

        JPanel container = new JPanel(new BorderLayout(12, 12));
        container.setBackground(BG_DARK);
        container.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));

        JLabel stepTitle = new JLabel(titles[0], SwingConstants.CENTER);
        stepTitle.setFont(new Font("SansSerif", Font.BOLD, 17));
        stepTitle.setForeground(GOLD);

        JLabel bodyLabel = new JLabel(pages[0]);
        bodyLabel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(62, 76, 96), 1),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)));
        bodyLabel.setOpaque(true);
        bodyLabel.setBackground(CARD_BG);

        int[] index = {0};

        JButton prevBtn = createStyledButton("← Back", new Color(75, 85, 99));
        JButton nextBtn = createStyledButton("Next →", PITCH_GREEN);
        JButton skipBtn = createStyledButton("Skip", new Color(90, 60, 60));

        prevBtn.setEnabled(false);

        Runnable refresh = () -> {
            stepTitle.setText(titles[index[0]]);
            bodyLabel.setText(pages[index[0]]);
            prevBtn.setEnabled(index[0] > 0);
            nextBtn.setText(index[0] == pages.length - 1 ? "Let's Play!" : "Next →");
            dialog.pack();
        };

        prevBtn.addActionListener(e -> {
            if (index[0] > 0) {
                index[0]--;
                refresh.run();
            }
        });
        nextBtn.addActionListener(e -> {
            if (index[0] < pages.length - 1) {
                index[0]++;
                refresh.run();
            } else {
                dialog.dispose();
            }
        });
        skipBtn.addActionListener(e -> dialog.dispose());

        JPanel nav = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        nav.setOpaque(false);
        nav.add(skipBtn);
        nav.add(prevBtn);
        nav.add(nextBtn);

        container.add(stepTitle, BorderLayout.NORTH);
        container.add(bodyLabel, BorderLayout.CENTER);
        container.add(nav, BorderLayout.SOUTH);

        dialog.setContentPane(container);
        dialog.pack();
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }

    public static void main(String[] args)
    {
        SwingUtilities.invokeLater(() -> {
            try {
                new SetupFrame().setVisible(true);
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(null,
                        "Failed to load CSV game resources: " + ex.getMessage(),
                        "Startup Error",
                        JOptionPane.ERROR_MESSAGE);
            }
        });
    }
}
