package ui;

import engine.DraftSession;
import engine.GameConfig;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;
import model.AbstractCard;
import model.ManagerCard;
import model.PlayerState;
import model.PlayerUnitCard;
import model.Position;

/**
 * EA FC FUT Draft-style 1-of-3 squad drafting screen.
 * Displays 3 clickable FootballCardComponents per pick with live chemistry & squad tracking,
 * then launches MatchArenaFrame against an equally tiered auto-drafted Bot squad.
 */
public class DraftFrame extends JFrame
{
    private static final Color BG_DARK = new Color(16, 22, 30);
    private static final Color PANEL_BG = new Color(25, 34, 46);
    private static final Color GOLD = new Color(245, 197, 66);
    private static final Color CYAN = new Color(65, 225, 255);
    private static final Color TEXT_LIGHT = new Color(238, 242, 247);

    private final String playerName;
    private final ManagerCard playerManager;
    private final ManagerCard botManager;
    private final Map<String, AbstractCard> cardCatalog;
    private final DraftSession draftSession;
    private final boolean showTutorialOnKickoff;

    private JLabel pickHeaderLabel;
    private JLabel tierSubtitleLabel;
    private JProgressBar progressBar;
    private JPanel choicesPanel;
    private JPanel chemTrackerContent;
    private JLabel synergySummaryLabel;
    private JTextArea draftedRosterArea;

    public DraftFrame(
            String playerName,
            ManagerCard playerManager,
            ManagerCard botManager,
            Map<String, AbstractCard> cardCatalog,
            boolean showTutorialOnKickoff)
    {
        this.playerName = playerName;
        this.playerManager = playerManager;
        this.botManager = botManager;
        this.cardCatalog = cardCatalog;
        this.draftSession = new DraftSession(cardCatalog);
        this.showTutorialOnKickoff = showTutorialOnKickoff;

        ToolTipManager.sharedInstance().setInitialDelay(180);

        setTitle("Football Card Battler — FUT Draft (1-of-3)");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1120, 620));
        setPreferredSize(new Dimension(1200, 660));

        buildUi();
        refreshDraftUi();
        pack();
        setLocationRelativeTo(null);
    }

    private void buildUi()
    {
        JPanel root = new JPanel(new BorderLayout(14, 14));
        root.setBackground(BG_DARK);
        root.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));

        // Top progress header
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));

        pickHeaderLabel = new JLabel("PICK 1 / 20", SwingConstants.CENTER);
        pickHeaderLabel.setFont(new Font("SansSerif", Font.BOLD, 24));
        pickHeaderLabel.setForeground(GOLD);
        pickHeaderLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        tierSubtitleLabel = new JLabel("", SwingConstants.CENTER);
        tierSubtitleLabel.setFont(new Font("SansSerif", Font.BOLD, 14));
        tierSubtitleLabel.setForeground(CYAN);
        tierSubtitleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        progressBar = new JProgressBar(0, GameConfig.DECK_SIZE);
        progressBar.setStringPainted(true);
        progressBar.setForeground(new Color(46, 160, 96));
        progressBar.setBackground(PANEL_BG);
        progressBar.setMaximumSize(new Dimension(560, 22));

        top.add(pickHeaderLabel);
        top.add(Box.createVerticalStrut(4));
        top.add(tierSubtitleLabel);
        top.add(Box.createVerticalStrut(8));
        top.add(progressBar);
        root.add(top, BorderLayout.NORTH);

        // Left sidebar: Icon-only Chemistry Tracker (Leagues, Clubs, Nations sorted by count)
        JPanel chemPanel = new JPanel(new BorderLayout(0, 8));
        chemPanel.setBackground(PANEL_BG);
        chemPanel.setPreferredSize(new Dimension(196, 0));
        chemPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(62, 78, 102), 1),
                BorderFactory.createEmptyBorder(10, 10, 10, 10)));

        JLabel chemTitle = new JLabel("CHEMISTRY", SwingConstants.CENTER);
        chemTitle.setFont(new Font("SansSerif", Font.BOLD, 14));
        chemTitle.setForeground(CYAN);

        chemTrackerContent = new JPanel();
        chemTrackerContent.setLayout(new BoxLayout(chemTrackerContent, BoxLayout.Y_AXIS));
        chemTrackerContent.setBackground(new Color(14, 18, 26));
        chemTrackerContent.setBorder(BorderFactory.createEmptyBorder(8, 6, 8, 6));

        JScrollPane chemScroll = new JScrollPane(chemTrackerContent);
        chemScroll.setBorder(BorderFactory.createLineBorder(new Color(45, 58, 78)));
        chemScroll.getViewport().setBackground(new Color(14, 18, 26));
        chemScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);

        chemPanel.add(chemTitle, BorderLayout.NORTH);
        chemPanel.add(chemScroll, BorderLayout.CENTER);
        root.add(chemPanel, BorderLayout.WEST);

        // Center: 3 large card choices
        JPanel centerBox = new JPanel(new BorderLayout(0, 10));
        centerBox.setBackground(PANEL_BG);
        centerBox.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(62, 78, 102), 1),
                BorderFactory.createEmptyBorder(16, 16, 16, 16)));

        JLabel prompt = new JLabel("Click 1 of the 3 cards below to draft into your squad (hover for full abilities)", SwingConstants.CENTER);
        prompt.setFont(new Font("SansSerif", Font.PLAIN, 13));
        prompt.setForeground(TEXT_LIGHT);

        choicesPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 28, 26));
        choicesPanel.setOpaque(false);

        synergySummaryLabel = new JLabel("", SwingConstants.CENTER);
        synergySummaryLabel.setFont(new Font("SansSerif", Font.BOLD, 12));
        synergySummaryLabel.setForeground(GOLD);

        centerBox.add(prompt, BorderLayout.NORTH);
        centerBox.add(choicesPanel, BorderLayout.CENTER);
        centerBox.add(synergySummaryLabel, BorderLayout.SOUTH);
        root.add(centerBox, BorderLayout.CENTER);

        // Right sidebar: Drafted 20-card squad list
        JPanel rosterPanel = new JPanel(new BorderLayout(0, 6));
        rosterPanel.setBackground(PANEL_BG);
        rosterPanel.setPreferredSize(new Dimension(265, 0));
        rosterPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JLabel rosterTitle = new JLabel("Your Drafted Squad", SwingConstants.CENTER);
        rosterTitle.setFont(new Font("SansSerif", Font.BOLD, 14));
        rosterTitle.setForeground(GOLD);

        draftedRosterArea = new JTextArea();
        draftedRosterArea.setEditable(false);
        draftedRosterArea.setBackground(new Color(14, 18, 26));
        draftedRosterArea.setForeground(TEXT_LIGHT);
        draftedRosterArea.setFont(new Font("Monospaced", Font.PLAIN, 11));

        rosterPanel.add(rosterTitle, BorderLayout.NORTH);
        rosterPanel.add(new JScrollPane(draftedRosterArea), BorderLayout.CENTER);
        root.add(rosterPanel, BorderLayout.EAST);

        setContentPane(root);
    }

    private void refreshDraftUi()
    {
        if (draftSession.isComplete()) {
            launchDraftMatch();
            return;
        }

        int pickNum = draftSession.getCurrentPickNumber();
        DraftSession.PickTier tier = draftSession.getCurrentTier();

        pickHeaderLabel.setText("PICK " + pickNum + " / " + GameConfig.DECK_SIZE);
        tierSubtitleLabel.setText(tier.getLabel());
        tierSubtitleLabel.setForeground(
                tier == DraftSession.PickTier.WILDCARD_ODD_PICK || tier == DraftSession.PickTier.MARQUEE_SPECIAL
                        ? GOLD : CYAN);

        progressBar.setValue(pickNum - 1);
        progressBar.setString((pickNum - 1) + " / " + GameConfig.DECK_SIZE + " drafted");

        choicesPanel.removeAll();
        List<AbstractCard> choices = draftSession.getCurrentChoices();
        for (int i = 0; i < choices.size(); i++) {
            int choiceIdx = i;
            AbstractCard card = choices.get(i);
            FootballCardComponent cardView = new FootballCardComponent(
                    card, false, true, true, false, false,
                    () -> {
                        draftSession.pickCard(choiceIdx);
                        refreshDraftUi();
                    });
            cardView.setPreferredSize(new Dimension(176, 224));
            choicesPanel.add(cardView);
        }

        updateRosterAndSynergy();
        revalidate();
        repaint();
    }

    private void updateRosterAndSynergy()
    {
        int def = 0, mid = 0, fwd = 0, spells = 0;
        Map<String, Integer> leagues = new HashMap<>();
        Map<String, Integer> clubs = new HashMap<>();
        Map<String, Integer> nations = new HashMap<>();
        StringBuilder sb = new StringBuilder();
        int idx = 1;

        for (AbstractCard c : draftSession.getDraftedDeck()) {
            if (c instanceof PlayerUnitCard) {
                PlayerUnitCard u = (PlayerUnitCard) c;
                if (u.getPosition() == Position.DEF) def++;
                else if (u.getPosition() == Position.MID) mid++;
                else fwd++;
                if (!u.getLeague().isBlank()) {
                    leagues.put(u.getLeague(), leagues.getOrDefault(u.getLeague(), 0) + 1);
                }
                if (!u.getClub().isBlank()) {
                    clubs.put(u.getClub(), clubs.getOrDefault(u.getClub(), 0) + 1);
                }
                if (!u.getNationality().isBlank()) {
                    nations.put(u.getNationality(), nations.getOrDefault(u.getNationality(), 0) + 1);
                }
                sb.append(String.format("%2d. [%d] %s (%d %s) - %s%n",
                        idx++, u.getEnergyCost(), u.getName(), u.getOverallRating(), u.getPosition(), u.getClub()));
            } else {
                spells++;
                sb.append(String.format("%2d. [%d] %s (SPELL)%n", idx++, c.getEnergyCost(), c.getName()));
            }
        }
        draftedRosterArea.setText(sb.toString());

        synergySummaryLabel.setText("Squad: DEF " + def + "  |  MID " + mid + "  |  FWD " + fwd + "  |  Spells " + spells);
        updateChemistryTracker(leagues, clubs, nations);
    }

    private void updateChemistryTracker(
            Map<String, Integer> leagues,
            Map<String, Integer> clubs,
            Map<String, Integer> nations)
    {
        chemTrackerContent.removeAll();
        addChemistrySection("LEAGUES", BadgeKind.LEAGUE, leagues);
        chemTrackerContent.add(Box.createVerticalStrut(10));
        addChemistrySection("CLUBS", BadgeKind.CLUB, clubs);
        chemTrackerContent.add(Box.createVerticalStrut(10));
        addChemistrySection("NATIONS", BadgeKind.NATION, nations);
        chemTrackerContent.add(Box.createVerticalGlue());
        chemTrackerContent.revalidate();
        chemTrackerContent.repaint();
    }

    private void addChemistrySection(String heading, BadgeKind kind, Map<String, Integer> counts)
    {
        JLabel title = new JLabel(heading);
        title.setFont(new Font("SansSerif", Font.BOLD, 11));
        title.setForeground(GOLD);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        chemTrackerContent.add(title);
        chemTrackerContent.add(Box.createVerticalStrut(5));

        if (counts.isEmpty()) {
            JLabel empty = new JLabel("-");
            empty.setFont(new Font("SansSerif", Font.PLAIN, 11));
            empty.setForeground(new Color(120, 134, 152));
            empty.setAlignmentX(Component.LEFT_ALIGNMENT);
            chemTrackerContent.add(empty);
            return;
        }

        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(counts.entrySet());
        sorted.sort(Comparator.<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue).reversed()
                .thenComparing(Map.Entry::getKey));

        int cols = 2;
        int rows = (sorted.size() + cols - 1) / cols;
        JPanel grid = new JPanel(new GridLayout(rows, cols, 6, 6));
        grid.setOpaque(false);
        grid.setAlignmentX(Component.LEFT_ALIGNMENT);
        grid.setMaximumSize(new Dimension(170, rows * 40));

        for (Map.Entry<String, Integer> entry : sorted) {
            grid.add(new ChemCountPill(kind, entry.getKey(), entry.getValue()));
        }
        if (sorted.size() % cols != 0) {
            JPanel spacer = new JPanel();
            spacer.setOpaque(false);
            grid.add(spacer);
        }
        chemTrackerContent.add(grid);
    }

    private enum BadgeKind {
        LEAGUE, CLUB, NATION
    }

    /**
     * Compact icon-only pill displaying a League emblem, Club crest, or Nation flag
     * alongside its drafted player count (full name revealed on hover tooltip).
     */
    private static class ChemCountPill extends JComponent
    {
        private final BadgeKind kind;
        private final String key;
        private final int count;

        ChemCountPill(BadgeKind kind, String key, int count)
        {
            this.kind = kind;
            this.key = key;
            this.count = count;
            setPreferredSize(new Dimension(76, 34));
            setOpaque(false);
            setToolTipText(key + " (" + count + (count == 1 ? " player)" : " players)"));
        }

        @Override
        protected void paintComponent(Graphics g)
        {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();

            g2.setColor(count >= 2 ? new Color(24, 42, 60) : new Color(22, 28, 38));
            g2.fillRoundRect(1, 1, w - 2, h - 2, 10, 10);

            g2.setColor(count >= 3 ? CYAN : (count == 2 ? GOLD : new Color(62, 76, 98)));
            g2.setStroke(new BasicStroke(count >= 2 ? 1.6f : 1.0f));
            g2.drawRoundRect(1, 1, w - 2, h - 2, 10, 10);

            switch (kind) {
                case LEAGUE -> FootballCardComponent.drawLeagueBadge(g2, key, 8, (h - 24) / 2, 24);
                case CLUB -> FootballCardComponent.drawClubBadge(g2, key, 8, (h - 24) / 2, 24);
                case NATION -> FootballCardComponent.drawNationFlag(g2, key, 7, (h - 17) / 2, 26, 17);
            }

            g2.setColor(count >= 3 ? CYAN : (count == 2 ? GOLD : TEXT_LIGHT));
            g2.setFont(new Font("SansSerif", Font.BOLD, 15));
            g2.drawString(String.valueOf(count), w - 22, h / 2 + 5);

            g2.dispose();
        }
    }

    private void launchDraftMatch()
    {
        List<AbstractCard> humanDeck = draftSession.getDraftedDeck();
        List<AbstractCard> botDeck = DraftSession.autoDraftBotDeck(cardCatalog);

        PlayerState human = new PlayerState(playerName, playerManager, humanDeck);
        PlayerState bot = new PlayerState("Bot (Draft Squad)", botManager, botDeck);

        MatchArenaFrame arena = new MatchArenaFrame(human, bot);
        arena.setVisible(true);
        dispose();

        if (showTutorialOnKickoff) {
            SwingUtilities.invokeLater(() -> SetupFrame.showTutorialDialog(arena));
        }
    }
}
