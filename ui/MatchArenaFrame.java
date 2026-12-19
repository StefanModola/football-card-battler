package ui;

import engine.BotOpponent;
import engine.GameConfig;
import engine.MatchEngine;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.ToolTipManager;
import model.AbstractCard;
import model.EffectType;
import model.GoalTarget;
import model.Keyword;
import model.ManagerArchetype;
import model.ManagerCard;
import model.PlayerState;
import model.PlayerUnitCard;
import model.Position;
import model.TacticSpellCard;
import model.Targetable;

/**
 * Interactive Swing Match Arena with custom Java2D stadium pitch, EA FC shield cards,
 * glowing Energy Crystal Gems, and 60fps GlassPane combat/effect animations.
 * Strictly decoupled from game rules: delegates all actions to MatchEngine.
 */
public class MatchArenaFrame extends JFrame
{
    private static final Color BG_DARK = new Color(15, 20, 28);
    private static final Color HUD_BG = new Color(24, 32, 44);
    private static final Color GOLD = new Color(245, 197, 66);
    private static final Color CYAN = new Color(65, 225, 255);
    private static final Color TEXT_LIGHT = new Color(238, 242, 247);

    private enum ActionMode {
        NONE,
        ATTACKING_WITH_UNIT,
        TARGETING_UNIT_DEPLOY,
        TARGETING_SPELL,
        TARGETING_MANAGER_POWER
    }

    private final MatchEngine engine;
    private final BotOpponent botOpponent;
    private final PlayerState humanPlayer;
    private final PlayerState botPlayer;
    private final boolean demoMode;

    private static final int[] DEMO_DELAYS = {1050, 550, 280};
    private static final String[] DEMO_SPEED_LABELS = {"Speed: 1x", "Speed: 2x", "Speed: 3x"};

    private final AnimationOverlay animationOverlay = new AnimationOverlay();
    private final Map<PlayerUnitCard, FootballCardComponent> pitchCardViews = new HashMap<>();

    private ActionMode mode = ActionMode.NONE;
    private PlayerUnitCard selectedAttacker = null;
    private PlayerUnitCard pendingDeployUnit = null;
    private TacticSpellCard pendingSpell = null;
    private boolean botThinking = false;
    private boolean matchOverAnnounced = false;
    private Timer demoTimer = null;
    private boolean demoPaused = false;
    private int demoSpeedIndex = 0;

    private JLabel turnBannerLabel;
    private JPanel statusBar;
    private JLabel statusLabel;
    private JPanel botHud;
    private GoalBannerButton botGoalButton;
    private JLabel botInfoLabel;
    private JPanel botPitchPanel;
    private JPanel humanPitchPanel;
    private JPanel handPanel;
    private GoalBannerButton humanGoalButton;
    private JLabel humanInfoLabel;
    private EnergyCrystalBar energyBar;
    private ManagerPowerButton managerPowerButton;
    private JButton endTurnButton;
    private JButton cancelActionButton;
    private JTextArea combatLogArea;

    public MatchArenaFrame(PlayerState humanPlayer, PlayerState botPlayer)
    {
        this(humanPlayer, botPlayer, false);
    }

    public MatchArenaFrame(PlayerState humanPlayer, PlayerState botPlayer, boolean demoMode)
    {
        this.humanPlayer = humanPlayer;
        this.botPlayer = botPlayer;
        this.demoMode = demoMode;
        this.engine = new MatchEngine(humanPlayer, botPlayer);
        this.botOpponent = new BotOpponent();

        setTitle(demoMode
                ? "Football Card Battler — Demo Mode (Bot vs Bot)"
                : "Football Card Battler — Match Arena");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1220, 820));
        setPreferredSize(new Dimension(1320, 880));

        setGlassPane(animationOverlay);
        animationOverlay.setVisible(false);

        ToolTipManager.sharedInstance().setInitialDelay(180);
        ToolTipManager.sharedInstance().setDismissDelay(12000);

        buildUi();
        registerShortcuts();
        refreshBoard();
        pack();
        setLocationRelativeTo(null);

        if (demoMode) {
            startDemoAutoPlay();
        }
    }

    private void registerShortcuts()
    {
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancelSelection");
        getRootPane().getActionMap().put("cancelSelection", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (mode != ActionMode.NONE && canHumanAct()) {
                    clearSelection("Selection cancelled.");
                }
            }
        });
    }

    private void buildUi()
    {
        JPanel root = new JPanel(new BorderLayout(10, 8));
        root.setBackground(BG_DARK);
        root.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));

        // Top: Turn Bar + Bot HUD
        JPanel topWrapper = new JPanel(new BorderLayout(8, 6));
        topWrapper.setOpaque(false);

        JPanel topBar = new JPanel(new BorderLayout(10, 0));
        topBar.setBackground(HUD_BG);
        topBar.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));

        turnBannerLabel = new JLabel("", SwingConstants.LEFT);
        turnBannerLabel.setFont(new Font("SansSerif", Font.BOLD, 16));
        turnBannerLabel.setForeground(GOLD);

        JPanel topRightButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        topRightButtons.setOpaque(false);
        if (demoMode) {
            JButton pauseBtn = SetupFrame.createStyledButton("Pause", new Color(185, 132, 22));
            pauseBtn.addActionListener(e -> {
                demoPaused = !demoPaused;
                pauseBtn.setText(demoPaused ? "Resume" : "Pause");
                statusLabel.setText(demoPaused
                        ? "DEMO PAUSED — Click Resume to continue watching."
                        : "DEMO RESUMED — Watching Bot vs Bot...");
            });
            JButton speedBtn = SetupFrame.createStyledButton(DEMO_SPEED_LABELS[demoSpeedIndex], new Color(108, 62, 168));
            speedBtn.addActionListener(e -> {
                demoSpeedIndex = (demoSpeedIndex + 1) % DEMO_DELAYS.length;
                speedBtn.setText(DEMO_SPEED_LABELS[demoSpeedIndex]);
                if (demoTimer != null) {
                    demoTimer.setDelay(DEMO_DELAYS[demoSpeedIndex]);
                }
            });
            topRightButtons.add(pauseBtn);
            topRightButtons.add(speedBtn);
        }
        JButton helpBtn = SetupFrame.createStyledButton("How to Play", new Color(58, 90, 140));
        helpBtn.addActionListener(e -> SetupFrame.showTutorialDialog(this));
        JButton newMatchBtn = SetupFrame.createStyledButton(demoMode ? "Main Menu" : "New Match", new Color(110, 56, 56));
        newMatchBtn.addActionListener(e -> openNewSetup());
        topRightButtons.add(helpBtn);
        topRightButtons.add(newMatchBtn);

        topBar.add(turnBannerLabel, BorderLayout.WEST);
        topBar.add(topRightButtons, BorderLayout.EAST);

        botHud = new JPanel(new BorderLayout(12, 0));
        botHud.setBackground(new Color(40, 26, 34));
        botHud.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(145, 62, 68), 1),
                BorderFactory.createEmptyBorder(6, 14, 6, 14)));

        botInfoLabel = new JLabel();
        botInfoLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        botInfoLabel.setForeground(TEXT_LIGHT);

        botGoalButton = new GoalBannerButton("ENEMY GOAL", new Color(165, 38, 42));
        botGoalButton.addActionListener(e -> onGoalClicked(botPlayer));

        botHud.add(botInfoLabel, BorderLayout.WEST);
        botHud.add(botGoalButton, BorderLayout.EAST);

        topWrapper.add(topBar, BorderLayout.NORTH);
        topWrapper.add(botHud, BorderLayout.SOUTH);
        root.add(topWrapper, BorderLayout.NORTH);

        // Center: Custom Java2D Mowed Stadium Pitch with 2x5 slots
        PitchPanel pitchBackground = new PitchPanel();
        pitchBackground.setLayout(new GridLayout(2, 1, 0, 8));
        pitchBackground.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        botPitchPanel = new JPanel(new GridLayout(1, GameConfig.MAX_PITCH_SLOTS, 12, 0));
        botPitchPanel.setOpaque(false);

        humanPitchPanel = new JPanel(new GridLayout(1, GameConfig.MAX_PITCH_SLOTS, 12, 0));
        humanPitchPanel.setOpaque(false);

        pitchBackground.add(botPitchPanel);
        pitchBackground.add(humanPitchPanel);
        root.add(pitchBackground, BorderLayout.CENTER);

        // Right sidebar: Match Commentary
        JPanel logPanel = new JPanel(new BorderLayout(0, 6));
        logPanel.setBackground(HUD_BG);
        logPanel.setPreferredSize(new Dimension(265, 0));
        logPanel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JLabel logTitle = new JLabel("Match Commentary", SwingConstants.CENTER);
        logTitle.setFont(new Font("SansSerif", Font.BOLD, 14));
        logTitle.setForeground(GOLD);

        combatLogArea = new JTextArea();
        combatLogArea.setEditable(false);
        combatLogArea.setLineWrap(true);
        combatLogArea.setWrapStyleWord(true);
        combatLogArea.setBackground(new Color(14, 18, 25));
        combatLogArea.setForeground(TEXT_LIGHT);
        combatLogArea.setFont(new Font("Monospaced", Font.PLAIN, 11));

        JScrollPane logScroll = new JScrollPane(combatLogArea);
        logScroll.setBorder(BorderFactory.createLineBorder(new Color(55, 68, 88)));

        logPanel.add(logTitle, BorderLayout.NORTH);
        logPanel.add(logScroll, BorderLayout.CENTER);
        root.add(logPanel, BorderLayout.EAST);

        // Bottom: Status Bar + Human HUD (with Energy Gem Bar) + Hand
        JPanel bottomPanel = new JPanel();
        bottomPanel.setOpaque(false);
        bottomPanel.setLayout(new BoxLayout(bottomPanel, BoxLayout.Y_AXIS));

        statusBar = new JPanel(new BorderLayout(8, 0));
        statusBar.setBackground(new Color(30, 40, 56));
        statusBar.setBorder(BorderFactory.createEmptyBorder(5, 12, 5, 12));

        statusLabel = new JLabel("Your turn! Click a card in your hand or a ready unit on your pitch.");
        statusLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        statusLabel.setForeground(GOLD);

        cancelActionButton = SetupFrame.createStyledButton("Cancel (ESC)", new Color(120, 60, 60));
        cancelActionButton.setVisible(false);
        cancelActionButton.addActionListener(e -> clearSelection("Selection cancelled."));

        statusBar.add(statusLabel, BorderLayout.CENTER);
        statusBar.add(cancelActionButton, BorderLayout.EAST);

        JPanel humanHud = new JPanel(new BorderLayout(10, 0));
        humanHud.setBackground(HUD_BG);
        humanHud.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));

        JPanel leftHud = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 2));
        leftHud.setOpaque(false);

        humanInfoLabel = new JLabel();
        humanInfoLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        humanInfoLabel.setForeground(TEXT_LIGHT);

        energyBar = new EnergyCrystalBar();
        leftHud.add(humanInfoLabel);
        leftHud.add(energyBar);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        controls.setOpaque(false);

        humanGoalButton = new GoalBannerButton("YOUR GOAL", new Color(34, 112, 162));
        humanGoalButton.addActionListener(e -> onGoalClicked(humanPlayer));

        managerPowerButton = new ManagerPowerButton(humanPlayer.getManager());
        managerPowerButton.addActionListener(e -> onManagerPowerClicked());

        endTurnButton = SetupFrame.createStyledButton("END TURN →", new Color(40, 148, 86));
        endTurnButton.addActionListener(e -> onEndTurnClicked());

        controls.add(humanGoalButton);
        controls.add(managerPowerButton);
        controls.add(endTurnButton);

        humanHud.add(leftHud, BorderLayout.WEST);
        humanHud.add(controls, BorderLayout.EAST);

        handPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 2));
        handPanel.setBackground(new Color(18, 24, 34));
        handPanel.setPreferredSize(new Dimension(0, 198));
        handPanel.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(62, 78, 102)),
                "Your Hand (Max " + GameConfig.MAX_HAND_SIZE + ")",
                0, 0, new Font("SansSerif", Font.BOLD, 12), GOLD));

        bottomPanel.add(statusBar);
        bottomPanel.add(humanHud);
        bottomPanel.add(handPanel);
        root.add(bottomPanel, BorderLayout.SOUTH);

        setContentPane(root);
    }

    private void refreshBoard()
    {
        boolean isHumanTurn = !demoMode
                && (engine.getMatchState().getActivePlayer() == humanPlayer)
                && !botThinking
                && !engine.isMatchOver();

        turnBannerLabel.setText((demoMode ? "[DEMO]  " : "")
                + "Turn " + engine.getMatchState().getTurnNumber()
                + "   •   " + engine.getMatchState().getActivePlayer().getPlayerName());

        botInfoLabel.setText(botPlayer.getPlayerName()
                + "   |   Hand: " + botPlayer.getHand().size()
                + "   |   Deck: " + botPlayer.getDeckSize()
                + "   |   Manager: " + botPlayer.getManager().getName());
        botGoalButton.updateGoal(botPlayer.getGoal());

        humanInfoLabel.setText(humanPlayer.getPlayerName()
                + "   |   Deck: " + humanPlayer.getDeckSize()
                + "   |   " + humanPlayer.getManager().getName());
        energyBar.updateEnergy(humanPlayer.getCurrentEnergy(), humanPlayer.getMaxEnergy());
        humanGoalButton.updateGoal(humanPlayer.getGoal());

        ManagerCard mgr = humanPlayer.getManager();
        managerPowerButton.setEnabled(isHumanTurn && mgr.canUsePower(humanPlayer.getCurrentEnergy()));
        managerPowerButton.repaint();
        endTurnButton.setEnabled(isHumanTurn);
        boolean targeting = (mode != ActionMode.NONE) && isHumanTurn;
        cancelActionButton.setVisible(targeting);
        statusBar.setBackground(targeting ? new Color(64, 34, 42) : new Color(30, 40, 56));

        Color targetColor = getTargetHighlightColor();
        botGoalButton.setTargetHighlight(targeting && isLegalTarget(botPlayer.getGoal()), targetColor);
        humanGoalButton.setTargetHighlight(targeting && isLegalTarget(humanPlayer.getGoal()), targetColor);

        pitchCardViews.clear();
        renderPitch(botPitchPanel, botPlayer, false);
        renderPitch(humanPitchPanel, humanPlayer, true);
        renderHand(isHumanTurn);
        renderCombatLog();

        if (engine.isMatchOver() && !matchOverAnnounced) {
            matchOverAnnounced = true;
            PlayerState winner = engine.getWinner();
            String msg = (winner != null)
                    ? winner.getPlayerName() + " wins the match!"
                    : "The match ended in a draw!";
            statusLabel.setText("FULL TIME - " + msg);
            SwingUtilities.invokeLater(() -> showFullTimeDialog(winner));
        }

        revalidate();
        repaint();
    }

    private void renderPitch(JPanel panel, PlayerState owner, boolean isHumanSide)
    {
        panel.removeAll();
        List<PlayerUnitCard> pitch = owner.getPitch();
        boolean isHumanTurn = engine.getMatchState().getActivePlayer() == humanPlayer && !botThinking && !engine.isMatchOver();

        for (int i = 0; i < GameConfig.MAX_PITCH_SLOTS; i++) {
            if (i < pitch.size()) {
                PlayerUnitCard unit = pitch.get(i);
                boolean ready = isHumanSide && isHumanTurn && unit.canAttackUnit();
                boolean isSelected = (unit == selectedAttacker);
                boolean enemyTaunt = !isHumanSide && unit.hasKeyword(Keyword.INTERCEPTOR);

                FootballCardComponent cardView = new FootballCardComponent(
                        unit, true, isHumanSide, ready, isSelected, enemyTaunt,
                        () -> onPitchUnitClicked(unit, isHumanSide));
                if (mode != ActionMode.NONE && isHumanTurn) {
                    if (isLegalTarget(unit)) {
                        cardView.setValidTarget(true, getTargetHighlightColor());
                    } else if (!isSelected) {
                        cardView.setDimmed(true);
                    }
                }
                pitchCardViews.put(unit, cardView);
                panel.add(cardView);
            } else {
                JLabel empty = new JLabel("EMPTY SLOT", SwingConstants.CENTER);
                empty.setFont(new Font("SansSerif", Font.BOLD, 11));
                empty.setForeground(new Color(220, 245, 225, 95));
                empty.setBorder(BorderFactory.createDashedBorder(new Color(220, 245, 225, 85), 2f, 6f, 4f, true));
                panel.add(empty);
            }
        }
    }

    private void renderHand(boolean isHumanTurn)
    {
        handPanel.removeAll();
        for (AbstractCard card : humanPlayer.getHand()) {
            boolean affordable = isHumanTurn && humanPlayer.getCurrentEnergy() >= card.getEnergyCost();
            boolean isSelected = (card == pendingDeployUnit || card == pendingSpell);

            FootballCardComponent cardView = new FootballCardComponent(
                    card, false, true, affordable, isSelected, false,
                    () -> onHandCardClicked(card));
            handPanel.add(cardView);
        }
    }

    private void renderCombatLog()
    {
        StringBuilder sb = new StringBuilder();
        for (String entry : engine.getCombatLog()) {
            sb.append("• ").append(entry).append("\n");
        }
        combatLogArea.setText(sb.toString());
        combatLogArea.setCaretPosition(combatLogArea.getDocument().getLength());
    }

    private void onHandCardClicked(AbstractCard card)
    {
        if (!canHumanAct()) return;
        if (humanPlayer.getCurrentEnergy() < card.getEnergyCost()) {
            statusLabel.setText("Not enough Energy for " + card.getName() + "!");
            return;
        }

        if (card instanceof PlayerUnitCard) {
            PlayerUnitCard unit = (PlayerUnitCard) card;
            if (!humanPlayer.canDeployUnit()) {
                statusLabel.setText("Your 5 pitch slots are full!");
                return;
            }
            if (unit.hasKeyword(Keyword.ON_DEPLOY) && requiresTarget(unit.getEffectType())) {
                if (isBuffEffect(unit.getEffectType()) && humanPlayer.getPitch().isEmpty()) {
                    executeSafely(() -> engine.playUnitCard(unit, unit),
                            unit.getName() + " deployed and buffed itself!");
                    animationOverlay.playBurst(centerInGlass(humanPitchPanel), GOLD);
                    return;
                }
                clearSelection("");
                mode = ActionMode.TARGETING_UNIT_DEPLOY;
                pendingDeployUnit = unit;
                statusLabel.setText("ON_DEPLOY (" + unit.getEffectType() + " " + unit.getEffectValue()
                        + "): Click a target on the pitch or Goal!");
                refreshBoard();
            } else {
                executeSafely(() -> engine.playUnitCard(unit, null), unit.getName() + " deployed!");
                animationOverlay.playBurst(centerInGlass(humanPitchPanel), GOLD);
            }
        } else if (card instanceof TacticSpellCard) {
            TacticSpellCard spell = (TacticSpellCard) card;
            if (requiresTarget(spell.getEffectType())) {
                clearSelection("");
                mode = ActionMode.TARGETING_SPELL;
                pendingSpell = spell;
                String hint = spell.hasPositionFilter()
                        ? "Click a " + spell.getTargetPositionFilter() + " unit!"
                        : "Click a target unit or Goal!";
                statusLabel.setText("Casting " + spell.getName() + ": " + hint);
                refreshBoard();
            } else {
                executeSafely(() -> engine.playSpellCard(spell, null), spell.getName() + " cast!");
                if (spell.getEffectType() == EffectType.GAIN_SHIELD) {
                    Point pt = centerInGlass(humanGoalButton);
                    animationOverlay.playBurst(pt, CYAN);
                    animationOverlay.showFloatingText(pt, "+" + spell.getEffectValue() + " SHIELD", CYAN);
                } else {
                    Point pt = centerInGlass(handPanel);
                    animationOverlay.showFloatingText(pt, "+" + spell.getEffectValue() + " CARDS", GOLD);
                }
            }
        }
    }

    private void onPitchUnitClicked(PlayerUnitCard clickedUnit, boolean isHumanSide)
    {
        if (!canHumanAct()) return;

        switch (mode) {
            case NONE -> {
                if (isHumanSide && clickedUnit.canAttackUnit()) {
                    selectedAttacker = clickedUnit;
                    mode = ActionMode.ATTACKING_WITH_UNIT;
                    statusLabel.setText(clickedUnit.getName()
                            + " selected! Click an enemy unit or the ENEMY GOAL to strike.");
                    refreshBoard();
                } else if (isHumanSide) {
                    statusLabel.setText(clickedUnit.getName() + " is resting this turn.");
                }
            }
            case ATTACKING_WITH_UNIT -> {
                if (isHumanSide) {
                    if (clickedUnit == selectedAttacker) {
                        clearSelection("Selection cancelled.");
                    } else if (clickedUnit.canAttackUnit()) {
                        selectedAttacker = clickedUnit;
                        statusLabel.setText("Switched attacker to " + clickedUnit.getName() + ".");
                        refreshBoard();
                    }
                } else {
                    PlayerUnitCard attacker = selectedAttacker;
                    Point from = centerInGlass(pitchCardViews.get(attacker));
                    Point to = centerInGlass(pitchCardViews.get(clickedUnit));
                    int atkDmg = attacker.getEffectiveAttack();
                    int defDmg = clickedUnit.getEffectiveAttack();
                    if (executeSafely(() -> engine.attackUnit(attacker, clickedUnit),
                            attacker.getName() + " clashed with " + clickedUnit.getName() + "!")) {
                        animationOverlay.playStrike(from, to, GOLD);
                        animationOverlay.showFloatingText(to, "-" + atkDmg, new Color(255, 82, 82));
                        animationOverlay.showFloatingText(from, "-" + defDmg, new Color(255, 145, 75));
                    }
                }
            }
            case TARGETING_UNIT_DEPLOY -> {
                PlayerUnitCard unitToPlay = pendingDeployUnit;
                Point to = centerInGlass(pitchCardViews.get(clickedUnit));
                if (executeSafely(() -> engine.playUnitCard(unitToPlay, clickedUnit),
                        unitToPlay.getName() + " deployed!")) {
                    playEffectVisual(centerInGlass(handPanel), to, unitToPlay.getEffectType(), unitToPlay.getEffectValue());
                }
            }
            case TARGETING_SPELL -> {
                TacticSpellCard spell = pendingSpell;
                Point to = centerInGlass(pitchCardViews.get(clickedUnit));
                if (executeSafely(() -> engine.playSpellCard(spell, clickedUnit),
                        spell.getName() + " resolved on " + clickedUnit.getName() + "!")) {
                    playEffectVisual(centerInGlass(handPanel), to, spell.getEffectType(), spell.getEffectValue());
                }
            }
            case TARGETING_MANAGER_POWER -> {
                Point from = centerInGlass(managerPowerButton);
                Point to = centerInGlass(pitchCardViews.get(clickedUnit));
                if (executeSafely(() -> engine.useManagerPower(clickedUnit),
                        "Manager power activated on " + clickedUnit.getName() + "!")) {
                    switch (humanPlayer.getManager().getArchetype()) {
                        case TIKI_TAKA -> {
                            animationOverlay.playStrike(from, to, GOLD);
                            animationOverlay.showFloatingText(to, "+1/+1", GOLD);
                        }
                        case GEGENPRESS -> {
                            animationOverlay.playStrike(from, to, new Color(255, 82, 82));
                            animationOverlay.showFloatingText(to, "-1", new Color(255, 82, 82));
                        }
                        case CATENACCIO -> {
                            animationOverlay.playStrike(from, to, new Color(90, 235, 130));
                            animationOverlay.showFloatingText(to, "+2 STA", new Color(90, 235, 130));
                        }
                    }
                }
            }
        }
    }

    private void onGoalClicked(PlayerState goalOwner)
    {
        if (!canHumanAct()) return;
        Targetable goalTarget = goalOwner.getGoal();
        Point goalPt = centerInGlass(goalOwner == botPlayer ? botGoalButton : humanGoalButton);

        switch (mode) {
            case ATTACKING_WITH_UNIT -> {
                if (goalOwner == botPlayer) {
                    PlayerUnitCard attacker = selectedAttacker;
                    Point from = centerInGlass(pitchCardViews.get(attacker));
                    int dmg = attacker.getGoalAttackDamage();
                    if (executeSafely(() -> engine.attackGoal(attacker),
                            attacker.getName() + " struck the Enemy Goal for " + dmg + "!")) {
                        animationOverlay.playStrike(from, goalPt, new Color(255, 196, 52));
                        animationOverlay.showFloatingText(goalPt, "-" + dmg + " GOAL!", new Color(255, 76, 76));
                    }
                } else {
                    statusLabel.setText("You cannot shoot at your own Goal!");
                }
            }
            case TARGETING_UNIT_DEPLOY -> {
                PlayerUnitCard unitToPlay = pendingDeployUnit;
                if (executeSafely(() -> engine.playUnitCard(unitToPlay, goalTarget),
                        unitToPlay.getName() + " deployed!")) {
                    playEffectVisual(centerInGlass(handPanel), goalPt, unitToPlay.getEffectType(), unitToPlay.getEffectValue());
                }
            }
            case TARGETING_SPELL -> {
                TacticSpellCard spell = pendingSpell;
                if (executeSafely(() -> engine.playSpellCard(spell, goalTarget),
                        spell.getName() + " cast on " + goalTarget.getDisplayName() + "!")) {
                    playEffectVisual(centerInGlass(handPanel), goalPt, spell.getEffectType(), spell.getEffectValue());
                }
            }
            case TARGETING_MANAGER_POWER -> {
                Point from = centerInGlass(managerPowerButton);
                if (executeSafely(() -> engine.useManagerPower(goalTarget),
                        "Manager power activated on " + goalTarget.getDisplayName() + "!")) {
                    if (goalOwner == botPlayer) {
                        animationOverlay.playStrike(from, goalPt, new Color(255, 82, 82));
                        animationOverlay.showFloatingText(goalPt, "-1", new Color(255, 82, 82));
                    } else {
                        animationOverlay.playBurst(goalPt, CYAN);
                        animationOverlay.showFloatingText(goalPt, "+2 SHIELD", CYAN);
                    }
                }
            }
            case NONE -> { }
        }
    }

    private void playEffectVisual(Point from, Point to, EffectType type, int val)
    {
        switch (type) {
            case DAMAGE -> {
                animationOverlay.playStrike(from, to, new Color(255, 82, 82));
                animationOverlay.showFloatingText(to, "-" + val, new Color(255, 82, 82));
            }
            case HEAL_STAMINA -> {
                animationOverlay.playBurst(to, new Color(90, 235, 130));
                animationOverlay.showFloatingText(to, "+" + val + " STA", new Color(90, 235, 130));
            }
            case BUFF_ATTACK -> {
                animationOverlay.playBurst(to, GOLD);
                animationOverlay.showFloatingText(to, "+" + val + " ATK", GOLD);
            }
            case BUFF_STAMINA -> {
                animationOverlay.playBurst(to, new Color(90, 235, 130));
                animationOverlay.showFloatingText(to, "+" + val + " STA", new Color(90, 235, 130));
            }
            case BUFF_BOTH -> {
                animationOverlay.playBurst(to, GOLD);
                animationOverlay.showFloatingText(to, "+" + val + "/+" + val, GOLD);
            }
            default -> animationOverlay.playBurst(to, CYAN);
        }
    }

    private void onManagerPowerClicked()
    {
        if (!canHumanAct()) return;
        ManagerCard mgr = humanPlayer.getManager();
        if (!mgr.canUsePower(humanPlayer.getCurrentEnergy())) {
            statusLabel.setText("Manager power unavailable right now.");
            return;
        }
        clearSelection("");
        mode = ActionMode.TARGETING_MANAGER_POWER;
        String prompt = switch (mgr.getArchetype()) {
            case TIKI_TAKA -> "Tiki-Taka: Click a friendly unit on your pitch for +1/+1!";
            case GEGENPRESS -> "Gegenpress: Click an enemy unit or ENEMY GOAL for 1 damage!";
            case CATENACCIO -> "Catenaccio: Click YOUR GOAL for +2 Shield, or a friendly DEF to heal +2!";
        };
        statusLabel.setText(prompt);
        refreshBoard();
    }

    private void onEndTurnClicked()
    {
        if (!canHumanAct()) return;
        clearSelection("");
        try {
            engine.endTurn();
        } catch (RuntimeException ex) {
            statusLabel.setText(ex.getMessage());
            refreshBoard();
            return;
        }
        if (engine.isMatchOver()) {
            refreshBoard();
            return;
        }

        botThinking = true;
        statusLabel.setText("Bot's turn...");
        refreshBoard();

        Timer stepTimer = new Timer(1050, null);
        stepTimer.addActionListener(e -> {
            // Snapshot exact unit centers BEFORE the Bot acts so strike/damage visuals land
            // accurately even if a unit is knocked off the pitch during this step.
            Map<PlayerUnitCard, Point> unitCentersBefore = new HashMap<>();
            for (Map.Entry<PlayerUnitCard, FootballCardComponent> entry : pitchCardViews.entrySet()) {
                unitCentersBefore.put(entry.getKey(), centerInGlass(entry.getValue()));
            }
            int logSizeBefore = engine.getCombatLog().size();

            boolean moreActions = false;
            try {
                moreActions = botOpponent.playNextAction(engine);
            } catch (RuntimeException ex) {
                statusLabel.setText("Bot error: " + ex.getMessage());
            }

            BotOpponent.BotAction action = botOpponent.getLastAction();
            if (action != null) {
                playBotActionVisual(action, botPlayer, unitCentersBefore);
            }

            if (engine.getCombatLog().size() > logSizeBefore) {
                String latest = engine.getCombatLog().get(engine.getCombatLog().size() - 1);
                statusLabel.setText("Bot: " + latest);
            }

            if (!moreActions || engine.isMatchOver() || engine.getMatchState().getActivePlayer() == humanPlayer) {
                stepTimer.stop();
                botThinking = false;
                if (!engine.isMatchOver()) {
                    statusLabel.setText("Your turn! (" + humanPlayer.getCurrentEnergy()
                            + "/" + humanPlayer.getMaxEnergy() + " Energy)");
                }
            }
            refreshBoard();
        });
        stepTimer.setInitialDelay(550);
        stepTimer.start();
    }

    private void startDemoAutoPlay()
    {
        statusLabel.setText("DEMO MODE: Watching " + humanPlayer.getPlayerName()
                + " vs " + botPlayer.getPlayerName() + " (hover any card to inspect abilities)");
        demoTimer = new Timer(DEMO_DELAYS[demoSpeedIndex], e -> {
            if (demoPaused) {
                return;
            }
            if (engine.isMatchOver()) {
                demoTimer.stop();
                refreshBoard();
                return;
            }

            Map<PlayerUnitCard, Point> unitCentersBefore = new HashMap<>();
            for (Map.Entry<PlayerUnitCard, FootballCardComponent> entry : pitchCardViews.entrySet()) {
                unitCentersBefore.put(entry.getKey(), centerInGlass(entry.getValue()));
            }
            PlayerState actorBefore = engine.getMatchState().getActivePlayer();
            int logSizeBefore = engine.getCombatLog().size();

            try {
                botOpponent.playNextAction(engine);
            } catch (RuntimeException ex) {
                statusLabel.setText("Demo error: " + ex.getMessage());
                demoTimer.stop();
            }

            BotOpponent.BotAction action = botOpponent.getLastAction();
            if (action != null) {
                playBotActionVisual(action, actorBefore, unitCentersBefore);
            }

            if (engine.getCombatLog().size() > logSizeBefore) {
                String latest = engine.getCombatLog().get(engine.getCombatLog().size() - 1);
                statusLabel.setText("DEMO (" + actorBefore.getPlayerName() + "): " + latest);
            }

            if (engine.isMatchOver()) {
                demoTimer.stop();
            }
            refreshBoard();
        });
        demoTimer.setInitialDelay(700);
        demoTimer.start();
    }

    private void playBotActionVisual(
            BotOpponent.BotAction action,
            PlayerState actor,
            Map<PlayerUnitCard, Point> unitCentersBefore)
    {
        boolean isTopActor = (actor == botPlayer);
        Color red = new Color(255, 86, 86);
        Color green = new Color(80, 235, 138);
        Point actorPitchPt = centerInGlass(isTopActor ? botPitchPanel : humanPitchPanel);
        Point actorOriginPt = centerInGlass(isTopActor ? botHud : handPanel);
        Point actorGoalPt = centerInGlass(isTopActor ? botGoalButton : humanGoalButton);
        Point enemyGoalPt = centerInGlass(isTopActor ? humanGoalButton : botGoalButton);
        String title = demoMode ? actor.getPlayerName().toUpperCase() : action.getTitle();

        switch (action.getKind()) {
            case DEPLOY_UNIT -> {
                animationOverlay.showActionBanner(title, action.getDetail(), GOLD);
                animationOverlay.playBurst(actorPitchPt, GOLD);
                if (action.getTarget() != null && action.getCardPlayed() instanceof PlayerUnitCard) {
                    PlayerUnitCard u = (PlayerUnitCard) action.getCardPlayed();
                    Point tgtPt = resolveTargetPoint(action.getTarget(), unitCentersBefore);
                    playEffectVisual(actorPitchPt, tgtPt, u.getEffectType(), u.getEffectValue());
                }
            }
            case CAST_SPELL -> {
                animationOverlay.showActionBanner(title, action.getDetail(), CYAN);
                if (action.getCardPlayed() instanceof TacticSpellCard) {
                    TacticSpellCard s = (TacticSpellCard) action.getCardPlayed();
                    if (action.getTarget() != null) {
                        Point tgtPt = resolveTargetPoint(action.getTarget(), unitCentersBefore);
                        playEffectVisual(actorOriginPt, tgtPt, s.getEffectType(), s.getEffectValue());
                    } else if (s.getEffectType() == EffectType.GAIN_SHIELD) {
                        animationOverlay.playBurst(actorGoalPt, CYAN);
                        animationOverlay.showFloatingText(actorGoalPt, "+" + s.getEffectValue() + " SHIELD", CYAN);
                    } else {
                        animationOverlay.playBurst(actorOriginPt, GOLD);
                        animationOverlay.showFloatingText(actorOriginPt, "+" + s.getEffectValue() + " CARDS", GOLD);
                    }
                }
            }
            case MANAGER_POWER -> {
                Point tgtPt = resolveTargetPoint(action.getTarget(), unitCentersBefore);
                ManagerArchetype arch = actor.getManager().getArchetype();
                Color accent = (arch == ManagerArchetype.GEGENPRESS) ? red
                        : (arch == ManagerArchetype.CATENACCIO ? CYAN : GOLD);
                animationOverlay.showActionBanner(title, action.getDetail(), accent);
                if (arch == ManagerArchetype.GEGENPRESS) {
                    animationOverlay.playStrike(actorOriginPt, tgtPt, red);
                    animationOverlay.showFloatingText(tgtPt, "-1", red);
                } else if (arch == ManagerArchetype.TIKI_TAKA) {
                    animationOverlay.playStrike(actorOriginPt, tgtPt, GOLD);
                    animationOverlay.showFloatingText(tgtPt, "+1/+1", GOLD);
                } else {
                    animationOverlay.playBurst(tgtPt, CYAN);
                    String txt = (action.getTarget() instanceof GoalTarget) ? "+2 SHIELD" : "+2 STA";
                    animationOverlay.showFloatingText(tgtPt, txt, CYAN);
                }
            }
            case ATTACK_UNIT -> {
                Point from = resolveTargetPoint(action.getAttacker(), unitCentersBefore);
                Point to = resolveTargetPoint(action.getTarget(), unitCentersBefore);
                animationOverlay.showActionBanner(title, action.getDetail(), red);
                animationOverlay.playStrike(from, to, isTopActor ? red : GOLD);
                animationOverlay.showFloatingText(to, "-" + action.getPrimaryValue(), red);
                if (action.getCounterValue() > 0) {
                    animationOverlay.showFloatingText(from, "-" + action.getCounterValue(), new Color(255, 165, 72));
                }
            }
            case ATTACK_GOAL -> {
                Point from = resolveTargetPoint(action.getAttacker(), unitCentersBefore);
                animationOverlay.showActionBanner(title, action.getDetail(), red);
                animationOverlay.playStrike(from, enemyGoalPt, isTopActor ? red : GOLD);
                animationOverlay.showFloatingText(enemyGoalPt, "-" + action.getPrimaryValue() + " GOAL!", red);
            }
            case END_TURN -> {
                if (!engine.isMatchOver() && !demoMode) {
                    animationOverlay.showActionBanner("YOUR TURN", "Energy refilled & card drawn", green);
                }
            }
        }
    }

    private Point resolveTargetPoint(Targetable target, Map<PlayerUnitCard, Point> unitCentersBefore)
    {
        if (target == humanPlayer.getGoal()) {
            return centerInGlass(humanGoalButton);
        }
        if (target == botPlayer.getGoal()) {
            return centerInGlass(botGoalButton);
        }
        if (target instanceof PlayerUnitCard) {
            Point cached = unitCentersBefore.get(target);
            if (cached != null) {
                return cached;
            }
            FootballCardComponent comp = pitchCardViews.get(target);
            if (comp != null) {
                return centerInGlass(comp);
            }
        }
        return centerInGlass(botPitchPanel);
    }

    private boolean isLegalTarget(Targetable target)
    {
        if (target == null) {
            return false;
        }
        return switch (mode) {
            case NONE -> false;
            case ATTACKING_WITH_UNIT -> {
                if (selectedAttacker == null) yield false;
                if (target == botPlayer.getGoal()) {
                    yield selectedAttacker.canAttackGoal() && !botPlayer.hasInterceptorOnPitch();
                }
                if (target instanceof PlayerUnitCard && botPlayer.getPitch().contains(target)) {
                    PlayerUnitCard enemy = (PlayerUnitCard) target;
                    if (botPlayer.hasInterceptorOnPitch()) {
                        yield enemy.hasKeyword(Keyword.INTERCEPTOR);
                    }
                    yield true;
                }
                yield false;
            }
            case TARGETING_UNIT_DEPLOY -> {
                if (pendingDeployUnit == null) yield false;
                yield isLegalEffectTarget(pendingDeployUnit.getEffectType(), null, target);
            }
            case TARGETING_SPELL -> {
                if (pendingSpell == null) yield false;
                yield isLegalEffectTarget(pendingSpell.getEffectType(), pendingSpell.getTargetPositionFilter(), target);
            }
            case TARGETING_MANAGER_POWER -> {
                ManagerArchetype arch = humanPlayer.getManager().getArchetype();
                yield switch (arch) {
                    case TIKI_TAKA -> target instanceof PlayerUnitCard && humanPlayer.getPitch().contains(target);
                    case GEGENPRESS -> target == botPlayer.getGoal()
                            || (target instanceof PlayerUnitCard && botPlayer.getPitch().contains(target));
                    case CATENACCIO -> target == humanPlayer.getGoal()
                            || (target instanceof PlayerUnitCard
                            && humanPlayer.getPitch().contains(target)
                            && ((PlayerUnitCard) target).getPosition() == Position.DEF);
                };
            }
        };
    }

    private boolean isLegalEffectTarget(EffectType type, Position posFilter, Targetable target)
    {
        return switch (type) {
            case DAMAGE -> {
                if (target == botPlayer.getGoal()) {
                    yield posFilter == null;
                }
                if (target instanceof PlayerUnitCard && botPlayer.getPitch().contains(target)) {
                    yield posFilter == null || ((PlayerUnitCard) target).getPosition() == posFilter;
                }
                yield false;
            }
            case HEAL_STAMINA, BUFF_ATTACK, BUFF_STAMINA, BUFF_BOTH -> {
                if (target instanceof PlayerUnitCard && humanPlayer.getPitch().contains(target)) {
                    yield posFilter == null || ((PlayerUnitCard) target).getPosition() == posFilter;
                }
                yield false;
            }
            default -> false;
        };
    }

    private Color getTargetHighlightColor()
    {
        return switch (mode) {
            case ATTACKING_WITH_UNIT -> new Color(255, 82, 82);
            case TARGETING_UNIT_DEPLOY -> (pendingDeployUnit != null && pendingDeployUnit.getEffectType() == EffectType.DAMAGE)
                    ? new Color(255, 82, 82) : new Color(72, 232, 148);
            case TARGETING_SPELL -> (pendingSpell != null && pendingSpell.getEffectType() == EffectType.DAMAGE)
                    ? new Color(255, 82, 82) : new Color(72, 232, 148);
            case TARGETING_MANAGER_POWER -> (humanPlayer.getManager().getArchetype() == ManagerArchetype.GEGENPRESS)
                    ? new Color(255, 82, 82) : new Color(72, 232, 148);
            case NONE -> CYAN;
        };
    }

    private Point centerInGlass(Component comp)
    {
        if (comp == null || !comp.isShowing()) {
            return new Point(getWidth() / 2, getHeight() / 2);
        }
        return SwingUtilities.convertPoint(comp, comp.getWidth() / 2, comp.getHeight() / 2, animationOverlay);
    }

    private boolean executeSafely(Runnable action, String successMessage)
    {
        try {
            action.run();
            clearSelection(successMessage);
            return true;
        } catch (RuntimeException ex) {
            statusLabel.setText("Invalid move: " + ex.getMessage());
            refreshBoard();
            return false;
        }
    }

    private void clearSelection(String message)
    {
        mode = ActionMode.NONE;
        selectedAttacker = null;
        pendingDeployUnit = null;
        pendingSpell = null;
        if (!message.isEmpty()) {
            statusLabel.setText(message);
        }
        refreshBoard();
    }

    private boolean canHumanAct()
    {
        return !demoMode
                && !botThinking
                && !engine.isMatchOver()
                && engine.getMatchState().getActivePlayer() == humanPlayer;
    }

    private boolean requiresTarget(EffectType type)
    {
        return type == EffectType.DAMAGE
                || type == EffectType.HEAL_STAMINA
                || type == EffectType.BUFF_ATTACK
                || type == EffectType.BUFF_STAMINA
                || type == EffectType.BUFF_BOTH;
    }

    private boolean isBuffEffect(EffectType type)
    {
        return type == EffectType.BUFF_ATTACK
                || type == EffectType.BUFF_STAMINA
                || type == EffectType.BUFF_BOTH;
    }

    private void showFullTimeDialog(PlayerState winner)
    {
        JDialog dialog = new JDialog(this, "Full Time — Match Summary", true);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(BG_DARK);
        root.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));

        // Top Result Banner
        boolean humanWon = (winner == humanPlayer);
        boolean isDraw = (winner == null);
        String headline = isDraw ? "FULL TIME — DRAW"
                : (demoMode ? "FULL TIME — DEMO COMPLETE" : (humanWon ? "VICTORY!" : "DEFEAT"));
        Color bannerColor = isDraw ? CYAN
                : (demoMode ? GOLD : (humanWon ? new Color(72, 224, 132) : new Color(245, 92, 92)));
        String subtitle = isDraw
                ? "Both Goals fell after " + engine.getMatchState().getTurnNumber() + " turns!"
                : winner.getPlayerName() + " won in " + engine.getMatchState().getTurnNumber() + " turns";

        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));

        JLabel titleLbl = new JLabel(headline, SwingConstants.CENTER);
        titleLbl.setFont(new Font("SansSerif", Font.BOLD, 28));
        titleLbl.setForeground(bannerColor);
        titleLbl.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel subLbl = new JLabel(subtitle, SwingConstants.CENTER);
        subLbl.setFont(new Font("SansSerif", Font.BOLD, 14));
        subLbl.setForeground(TEXT_LIGHT);
        subLbl.setAlignmentX(Component.CENTER_ALIGNMENT);

        header.add(titleLbl);
        header.add(Box.createVerticalStrut(4));
        header.add(subLbl);
        root.add(header, BorderLayout.NORTH);

        // Center Match Stats Table (You vs Bot)
        MatchEngine.MatchStats humanStats = engine.getMatchStats(humanPlayer);
        MatchEngine.MatchStats botStats = engine.getMatchStats(botPlayer);

        JPanel statsCard = new JPanel(new GridLayout(0, 3, 12, 8));
        statsCard.setBackground(HUD_BG);
        statsCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(62, 78, 102), 1),
                BorderFactory.createEmptyBorder(14, 18, 14, 18)));

        addStatHeader(statsCard, humanPlayer.getPlayerName(), GOLD);
        addStatHeader(statsCard, "MATCH STATS", CYAN);
        addStatHeader(statsCard, botPlayer.getPlayerName(), new Color(235, 118, 118));

        String humanGoalStr = humanPlayer.getGoal().getCurrentHp() + "/" + humanPlayer.getGoal().getMaxHp()
                + (humanPlayer.getGoal().getShield() > 0 ? " (+" + humanPlayer.getGoal().getShield() + ")" : "");
        String botGoalStr = botPlayer.getGoal().getCurrentHp() + "/" + botPlayer.getGoal().getMaxHp()
                + (botPlayer.getGoal().getShield() > 0 ? " (+" + botPlayer.getGoal().getShield() + ")" : "");

        addStatRow(statsCard, humanGoalStr, "Final Goal HP", botGoalStr);
        addStatRow(statsCard, String.valueOf(humanStats.getGoalDamageDealt()), "Goal Damage Dealt", String.valueOf(botStats.getGoalDamageDealt()));
        addStatRow(statsCard, String.valueOf(humanStats.getUnitsDeployed()), "Units Deployed", String.valueOf(botStats.getUnitsDeployed()));
        addStatRow(statsCard, String.valueOf(humanStats.getSpellsCast()), "Tactic Spells Cast", String.valueOf(botStats.getSpellsCast()));
        addStatRow(statsCard, String.valueOf(humanStats.getManagerPowersUsed()), "Manager Powers Used", String.valueOf(botStats.getManagerPowersUsed()));
        addStatRow(statsCard, String.valueOf(humanStats.getEnemyUnitsDefeated()), "Enemy Units Defeated", String.valueOf(botStats.getEnemyUnitsDefeated()));
        addStatRow(statsCard, String.valueOf(humanStats.getPeakChemistryDiamonds()), "Peak Pitch Chemistry", String.valueOf(botStats.getPeakChemistryDiamonds()));

        root.add(statsCard, BorderLayout.CENTER);

        // Bottom Buttons
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 14, 4));
        buttons.setOpaque(false);

        JButton mainMenuBtn = SetupFrame.createStyledButton("Back to Main Menu", new Color(40, 148, 86));
        mainMenuBtn.setPreferredSize(new Dimension(190, 38));
        mainMenuBtn.addActionListener(e -> {
            dialog.dispose();
            openNewSetup();
        });

        JButton inspectBtn = SetupFrame.createStyledButton("Inspect Board", new Color(62, 82, 114));
        inspectBtn.setPreferredSize(new Dimension(145, 38));
        inspectBtn.addActionListener(e -> dialog.dispose());

        buttons.add(mainMenuBtn);
        buttons.add(inspectBtn);
        root.add(buttons, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.pack();
        dialog.setMinimumSize(new Dimension(520, 390));
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private void addStatHeader(JPanel grid, String text, Color color)
    {
        JLabel lbl = new JLabel(text, SwingConstants.CENTER);
        lbl.setFont(new Font("SansSerif", Font.BOLD, 13));
        lbl.setForeground(color);
        grid.add(lbl);
    }

    private void addStatRow(JPanel grid, String leftVal, String label, String rightVal)
    {
        JLabel left = new JLabel(leftVal, SwingConstants.CENTER);
        left.setFont(new Font("SansSerif", Font.BOLD, 14));
        left.setForeground(TEXT_LIGHT);

        JLabel mid = new JLabel(label, SwingConstants.CENTER);
        mid.setFont(new Font("SansSerif", Font.PLAIN, 12));
        mid.setForeground(new Color(175, 190, 210));

        JLabel right = new JLabel(rightVal, SwingConstants.CENTER);
        right.setFont(new Font("SansSerif", Font.BOLD, 14));
        right.setForeground(TEXT_LIGHT);

        grid.add(left);
        grid.add(mid);
        grid.add(right);
    }

    private void openNewSetup()
    {
        if (demoTimer != null) {
            demoTimer.stop();
        }
        try {
            new SetupFrame().setVisible(true);
            dispose();
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Error reloading setup: " + ex.getMessage());
        }
    }

    /**
     * Custom Energy Crystal Bar displaying glowing cyan Elixir Drops for available Energy.
     */
    private static class EnergyCrystalBar extends JComponent
    {
        private int current = 1;
        private int max = 1;

        EnergyCrystalBar()
        {
            setPreferredSize(new Dimension(235, 32));
            setOpaque(false);
        }

        void updateEnergy(int current, int max)
        {
            this.current = current;
            this.max = max;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g)
        {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            FootballCardComponent.drawEnergyGem(g2, 16, 16, 11, current);

            g2.setColor(TEXT_LIGHT);
            g2.setFont(new Font("SansSerif", Font.BOLD, 12));
            g2.drawString("/" + max, 32, 21);

            int startX = 62;
            for (int i = 0; i < GameConfig.MAX_ENERGY; i++) {
                int cx = startX + i * 16;
                int cy = 16;
                if (i < current) {
                    g2.setColor(CYAN);
                    g2.fillOval(cx - 5, cy - 5, 10, 10);
                    g2.setColor(Color.WHITE);
                    g2.drawOval(cx - 5, cy - 5, 10, 10);
                } else if (i < max) {
                    g2.setColor(new Color(45, 70, 96));
                    g2.fillOval(cx - 5, cy - 5, 10, 10);
                    g2.setColor(new Color(100, 145, 185));
                    g2.drawOval(cx - 5, cy - 5, 10, 10);
                } else {
                    g2.setColor(new Color(32, 40, 52));
                    g2.drawOval(cx - 4, cy - 4, 8, 8);
                }
            }
            g2.dispose();
        }
    }

    /**
     * Custom Manager Power button with a painted Energy Crystal Gem badge (no "2E" text!).
     */
    private static class ManagerPowerButton extends JButton
    {
        private final ManagerCard manager;

        ManagerPowerButton(ManagerCard manager)
        {
            this.manager = manager;
            setPreferredSize(new Dimension(175, 38));
            setContentAreaFilled(false);
            setFocusPainted(false);
            setBorderPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            String desc = switch (manager.getArchetype()) {
                case TIKI_TAKA -> "Give any friendly unit on your pitch +1 Attack and +1 Stamina.";
                case GEGENPRESS -> "Deal 1 damage to any enemy unit or the enemy Goal.";
                case CATENACCIO -> "Add +2 Keeper Shield to your Goal, OR restore +2 Stamina to a friendly DEF.";
            };
            setToolTipText("<html><body style='width:230px; font-family:SansSerif; padding:4px;'>"
                    + "<b>" + manager.getName() + " — " + manager.getArchetype() + "</b><br>"
                    + "Cost: <b>" + manager.getPowerCost() + "</b> (once per turn)<hr>"
                    + desc + "</body></html>");
        }

        @Override
        protected void paintComponent(Graphics g)
        {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            boolean enabled = isEnabled();

            Color top = enabled ? new Color(214, 152, 34) : new Color(68, 72, 82);
            Color bot = enabled ? new Color(148, 92, 16) : new Color(46, 50, 58);
            g2.setPaint(new GradientPaint(0, 0, top, 0, h, bot));
            g2.fillRoundRect(2, 2, w - 4, h - 4, 14, 14);
            g2.setColor(enabled ? GOLD : new Color(105, 112, 124));
            g2.setStroke(new BasicStroke(2f));
            g2.drawRoundRect(2, 2, w - 4, h - 4, 14, 14);

            FootballCardComponent.drawEnergyGem(g2, 20, h / 2 + 1, 10, manager.getPowerCost());

            g2.setColor(enabled ? Color.WHITE : new Color(160, 166, 176));
            g2.setFont(new Font("SansSerif", Font.BOLD, 12));
            String label = manager.getArchetype().name().replace('_', ' ');
            g2.drawString(label, 38, h / 2 + 5);

            g2.dispose();
        }
    }

    /**
     * Custom Goal HP + Keeper Shield Banner button with live health bar.
     */
    private static class GoalBannerButton extends JButton
    {
        private final String label;
        private final Color accent;
        private int hp = GameConfig.MAX_GOAL_HP;
        private int maxHp = GameConfig.MAX_GOAL_HP;
        private int shield = 0;
        private boolean targetHighlight = false;
        private Color targetColor = new Color(255, 82, 82);

        GoalBannerButton(String label, Color accent)
        {
            this.label = label;
            this.accent = accent;
            setPreferredSize(new Dimension(240, 40));
            setContentAreaFilled(false);
            setFocusPainted(false);
            setBorderPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        void setTargetHighlight(boolean targetHighlight, Color targetColor)
        {
            this.targetHighlight = targetHighlight;
            if (targetColor != null) {
                this.targetColor = targetColor;
            }
            repaint();
        }

        void updateGoal(GoalTarget goal)
        {
            this.hp = goal.getCurrentHp();
            this.maxHp = goal.getMaxHp();
            this.shield = goal.getShield();
            setToolTipText("<html><body style='width:220px; font-family:SansSerif; padding:4px;'>"
                    + "<b>" + goal.getDisplayName() + "</b><br>"
                    + "Goal HP: <b>" + hp + "/" + maxHp + "</b><br>"
                    + "Keeper Shield: <b>" + shield + "</b><hr>"
                    + "Incoming damage reduces Keeper Shield before lowering Goal HP.</body></html>");
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g)
        {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();

            g2.setColor(new Color(22, 26, 34));
            g2.fillRoundRect(1, 1, w - 2, h - 2, 14, 14);

            // Health bar fill
            int barW = (int) ((w - 8) * (Math.max(0, hp) / (double) maxHp));
            g2.setPaint(new GradientPaint(4, 4, accent.brighter(), 4, h - 4, accent.darker()));
            g2.fillRoundRect(4, 4, Math.max(0, barW), h - 8, 10, 10);

            // Rim (glows brightly when legal target, cyan if shielded)
            if (targetHighlight) {
                g2.setColor(targetColor);
                g2.setStroke(new BasicStroke(3.5f));
                g2.drawRoundRect(2, 2, w - 4, h - 4, 14, 14);
            } else {
                g2.setColor(shield > 0 ? CYAN : new Color(220, 228, 238, 175));
                g2.setStroke(new BasicStroke(shield > 0 ? 2.5f : 1.5f));
                g2.drawRoundRect(2, 2, w - 4, h - 4, 14, 14);
            }

            g2.setColor(Color.WHITE);
            g2.setFont(new Font("SansSerif", Font.BOLD, 13));
            String text = targetHighlight
                    ? "[TARGET] " + label + " " + hp + "/" + maxHp
                    : label + "  " + hp + "/" + maxHp + (shield > 0 ? "  SHIELD +" + shield : "");
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(text, (w - fm.stringWidth(text)) / 2, h / 2 + 5);

            g2.dispose();
        }
    }
}
