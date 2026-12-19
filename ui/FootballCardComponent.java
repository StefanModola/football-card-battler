package ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.swing.JComponent;
import model.AbstractCard;
import model.EffectType;
import model.Keyword;
import model.PlayerUnitCard;
import model.Rarity;
import model.TacticSpellCard;

/**
 * Custom Java2D EA FC-style shield card component with metallic rarity gradients,
 * glowing Energy Gem cost badge, club-accurate jersey & portrait rendering
 * (plus drop-in PNG portrait support from /resources/portraits/<id>.png),
 * Chemistry Diamonds, keyword emblems, and circular ATK / STA orbs.
 */
public class FootballCardComponent extends JComponent
{
    private static final Map<String, BufferedImage> PORTRAIT_CACHE = new HashMap<>();

    private final AbstractCard card;
    private final boolean onPitch;
    private final boolean isHumanSide;
    private final boolean playableOrReady;
    private final boolean selected;
    private final boolean enemyInterceptor;

    private boolean hovered = false;
    private boolean validTarget = false;
    private Color validTargetColor = new Color(255, 76, 76);
    private boolean dimmed = false;
    private Runnable onClick;

    public FootballCardComponent(
            AbstractCard card,
            boolean onPitch,
            boolean isHumanSide,
            boolean playableOrReady,
            boolean selected,
            boolean enemyInterceptor,
            Runnable onClick)
    {
        this.card = card;
        this.onPitch = onPitch;
        this.isHumanSide = isHumanSide;
        this.playableOrReady = playableOrReady;
        this.selected = selected;
        this.enemyInterceptor = enemyInterceptor;
        this.onClick = onClick;

        setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        if (onPitch) {
            setPreferredSize(new Dimension(148, 198));
        } else {
            setPreferredSize(new Dimension(138, 178));
        }
        setToolTipText(buildTooltipHtml());

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                hovered = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hovered = false;
                repaint();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (FootballCardComponent.this.onClick != null) {
                    FootballCardComponent.this.onClick.run();
                }
            }
        });
    }

    public AbstractCard getCard()
    {
        return card;
    }

    public void setValidTarget(boolean validTarget, Color targetColor)
    {
        this.validTarget = validTarget;
        if (targetColor != null) {
            this.validTargetColor = targetColor;
        }
        repaint();
    }

    public void setDimmed(boolean dimmed)
    {
        this.dimmed = dimmed;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g)
    {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();
        int yOffset = (hovered && !onPitch) ? 2 : 6;
        int cardX = 6;
        int cardY = yOffset;
        int cardW = w - 12;
        int cardH = h - 12;

        // Drop shadow
        Shape shadow = createShieldShape(cardX + 3, cardY + 5, cardW, cardH);
        g2.setColor(new Color(0, 0, 0, 115));
        g2.fill(shadow);

        // Outer glow for selected / valid target / ready / enemy interceptor / hover
        Shape shield = createShieldShape(cardX, cardY, cardW, cardH);
        if (validTarget) {
            g2.setColor(new Color(validTargetColor.getRed(), validTargetColor.getGreen(), validTargetColor.getBlue(), hovered ? 245 : 210));
            g2.setStroke(new BasicStroke(hovered ? 7.5f : 6f));
            g2.draw(shield);
        } else if (selected) {
            g2.setColor(new Color(255, 215, 64, 220));
            g2.setStroke(new BasicStroke(6f));
            g2.draw(shield);
        } else if (playableOrReady && (onPitch || hovered)) {
            g2.setColor(new Color(80, 240, 130, 195));
            g2.setStroke(new BasicStroke(5f));
            g2.draw(shield);
        } else if (enemyInterceptor) {
            g2.setColor(new Color(255, 196, 40, 190));
            g2.setStroke(new BasicStroke(4.5f));
            g2.draw(shield);
        } else if (hovered) {
            g2.setColor(new Color(255, 255, 255, 140));
            g2.setStroke(new BasicStroke(3.5f));
            g2.draw(shield);
        }

        // Card metallic gradient fill
        Color[] grad = getCardGradientColors();
        g2.setPaint(new GradientPaint(cardX, cardY, grad[0], cardX + cardW, cardY + cardH, grad[1]));
        g2.fill(shield);

        // Subtle diagonal foil sheen
        Shape oldClip = g2.getClip();
        g2.setClip(shield);
        g2.setColor(new Color(255, 255, 255, 28));
        Polygon sheen = new Polygon(
                new int[]{cardX - 10, cardX + cardW / 2, cardX + cardW / 2 - 26, cardX - 36},
                new int[]{cardY + cardH, cardY, cardY, cardY + cardH}, 4);
        g2.fill(sheen);

        if (card instanceof PlayerUnitCard) {
            paintUnitContent(g2, (PlayerUnitCard) card, cardX, cardY, cardW, cardH);
        } else if (card instanceof TacticSpellCard) {
            paintSpellContent(g2, (TacticSpellCard) card, cardX, cardY, cardW, cardH);
        }

        // Dim unaffordable hand cards or non-target pitch cards during targeting mode
        if ((!onPitch && !playableOrReady) || dimmed) {
            g2.setColor(new Color(10, 14, 22, dimmed ? 135 : 105));
            g2.fill(shield);
        }

        // Crisp "TARGET" badge on valid targets during targeting mode
        if (validTarget) {
            int badgeW = 66;
            int badgeH = 18;
            int bx = cardX + (cardW - badgeW) / 2;
            int by = cardY + 2;
            g2.setColor(new Color(12, 16, 24, 220));
            g2.fillRoundRect(bx, by, badgeW, badgeH, 8, 8);
            g2.setColor(validTargetColor);
            g2.setStroke(new BasicStroke(1.5f));
            g2.drawRoundRect(bx, by, badgeW, badgeH, 8, 8);
            g2.setFont(new Font("SansSerif", Font.BOLD, 10));
            drawCenteredString(g2, "TARGET", bx + badgeW / 2, by + 13);
        }

        g2.setClip(oldClip);

        // Crisp metallic rim
        g2.setColor(grad[2]);
        g2.setStroke(new BasicStroke(2.2f));
        g2.draw(shield);

        // Energy Crystal Gem badge (top-right corner, on hand cards or always visible)
        if (!onPitch) {
            drawEnergyGem(g2, cardX + cardW - 14, cardY + 15, 13, card.getEnergyCost());
        }

        g2.dispose();
    }

    private void paintUnitContent(Graphics2D g2, PlayerUnitCard u, int x, int y, int w, int h)
    {
        boolean darkText = (u.getRarity() == Rarity.BASE);
        Color primaryText = darkText ? new Color(36, 26, 12) : new Color(246, 248, 252);
        Color accentGold = new Color(250, 210, 75);

        // Top-left OVR & Position
        g2.setColor(primaryText);
        g2.setFont(new Font("SansSerif", Font.BOLD, onPitch ? 21 : 19));
        g2.drawString(String.valueOf(u.getOverallRating()), x + 11, y + 25);

        g2.setFont(new Font("SansSerif", Font.BOLD, 11));
        g2.drawString(u.getPosition().name(), x + 12, y + 38);

        // Nation mini-flag under position
        drawNationFlag(g2, u.getNationality(), x + 12, y + 43, 22, 13);

        // Club crest dot/stripe under flag
        drawClubBadge(g2, u.getClub(), x + 14, y + 60, 18);

        // Portrait area (center-right upper half)
        int portraitCx = x + (int) (w * 0.60);
        int portraitCy = y + (int) (h * 0.34);
        int portraitR = onPitch ? 30 : 26;
        drawPlayerPortrait(g2, u, portraitCx, portraitCy, portraitR);

        // Nameplate banner
        int bannerY = y + (int) (h * 0.56);
        g2.setColor(new Color(14, 20, 30, 195));
        g2.fillRect(x + 4, bannerY, w - 8, 22);
        g2.setColor(accentGold);
        g2.fillRect(x + 4, bannerY, w - 8, 2);

        g2.setColor(Color.WHITE);
        String displayName = shortenName(u.getName(), 15);
        g2.setFont(new Font("SansSerif", Font.BOLD, onPitch ? 11 : 10));
        drawCenteredString(g2, displayName.toUpperCase(), x + w / 2, bannerY + 15);

        // Chemistry Diamonds row (on pitch) OR Club/Effect subtitle (in hand)
        int midY = bannerY + 34;
        if (onPitch) {
            drawChemistryDiamonds(g2, u.getChemistryDiamonds(), x + w / 2, midY - 4);
        } else {
            g2.setColor(primaryText);
            g2.setFont(new Font("SansSerif", Font.PLAIN, 9));
            drawCenteredString(g2, u.getClub(), x + w / 2, midY - 2);
        }

        // Keyword badges row
        int kwY = midY + 10;
        String kwText = buildKeywordLine(u);
        if (!kwText.isEmpty()) {
            g2.setColor(new Color(20, 26, 36, 175));
            g2.fillRoundRect(x + 12, kwY - 9, w - 24, 14, 8, 8);
            g2.setColor(accentGold);
            g2.setFont(new Font("SansSerif", Font.BOLD, 9));
            drawCenteredString(g2, kwText, x + w / 2, kwY + 1);
        }

        // Bottom circular ATK & STA orbs
        int orbY = y + h - 22;
        int atkVal = onPitch ? u.getEffectiveAttack() : u.getBaseAttack();
        int staVal = onPitch ? u.getCurrentStamina() : u.getBaseStamina();
        int maxSta = onPitch ? u.getEffectiveMaxStamina() : u.getBaseStamina();

        Color atkOrbColor = (onPitch && atkVal > u.getBaseAttack())
                ? new Color(46, 180, 96) : new Color(214, 118, 24);
        Color staOrbColor;
        if (onPitch && staVal < maxSta) {
            staOrbColor = new Color(200, 42, 48);
        } else if (onPitch && maxSta > u.getBaseStamina()) {
            staOrbColor = new Color(36, 165, 110);
        } else {
            staOrbColor = new Color(175, 42, 52);
        }

        drawStatOrb(g2, x + 22, orbY, 15, String.valueOf(atkVal), "ATK", atkOrbColor);
        drawStatOrb(g2, x + w - 22, orbY, 15, String.valueOf(staVal), "STA", staOrbColor);

        // Ready status pill at very bottom center on pitch
        if (onPitch && isHumanSide) {
            String stateTag = u.canAttackGoal() ? "READY" : (u.canAttackUnit() ? "RUSH" : "ZZZ");
            Color tagColor = u.canAttackGoal() ? new Color(40, 175, 90)
                    : (u.canAttackUnit() ? new Color(215, 155, 25) : new Color(90, 102, 118));
            g2.setColor(tagColor);
            g2.fillRoundRect(x + w / 2 - 20, orbY - 7, 40, 14, 8, 8);
            g2.setColor(Color.WHITE);
            g2.setFont(new Font("SansSerif", Font.BOLD, 8));
            drawCenteredString(g2, stateTag, x + w / 2, orbY + 3);
        }
    }

    private void paintSpellContent(Graphics2D g2, TacticSpellCard s, int x, int y, int w, int h)
    {
        Color gold = new Color(250, 212, 82);

        // Top badge
        g2.setColor(new Color(255, 255, 255, 215));
        g2.setFont(new Font("SansSerif", Font.BOLD, 10));
        g2.drawString("TACTIC", x + 12, y + 20);

        // Center tactical emblem circle
        int cx = x + w / 2;
        int cy = y + 60;
        g2.setColor(new Color(22, 16, 40, 165));
        g2.fillOval(cx - 26, cy - 26, 52, 52);
        g2.setColor(gold);
        g2.setStroke(new BasicStroke(2.2f));
        g2.drawOval(cx - 26, cy - 26, 52, 52);

        // Icon symbol per effect type
        g2.setFont(new Font("SansSerif", Font.BOLD, 20));
        String icon = switch (s.getEffectType()) {
            case DAMAGE -> "⚡";
            case GAIN_SHIELD -> "🛡";
            case HEAL_STAMINA -> "+♥";
            case DRAW_CARD -> "✦";
            case BUFF_ATTACK, BUFF_STAMINA, BUFF_BOTH -> "▲";
            case NONE -> "•";
        };
        drawCenteredString(g2, icon, cx, cy + 7);

        // Spell name banner
        int bannerY = y + 96;
        g2.setColor(new Color(14, 18, 28, 205));
        g2.fillRect(x + 4, bannerY, w - 8, 22);
        g2.setColor(gold);
        g2.fillRect(x + 4, bannerY, w - 8, 2);
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("SansSerif", Font.BOLD, 10));
        drawCenteredString(g2, shortenName(s.getName(), 16).toUpperCase(), cx, bannerY + 15);

        // Effect description
        g2.setColor(new Color(235, 240, 250));
        g2.setFont(new Font("SansSerif", Font.BOLD, 10));
        String effectDesc = switch (s.getEffectType()) {
            case DAMAGE -> "Deal " + s.getEffectValue() + " DMG";
            case HEAL_STAMINA -> "Heal +" + s.getEffectValue() + " STA";
            case BUFF_ATTACK -> "Give +" + s.getEffectValue() + " ATK";
            case BUFF_STAMINA -> "Give +" + s.getEffectValue() + " STA";
            case BUFF_BOTH -> "Give +" + s.getEffectValue() + "/+" + s.getEffectValue();
            case GAIN_SHIELD -> "Goal Shield +" + s.getEffectValue();
            case DRAW_CARD -> "Draw " + s.getEffectValue() + " Cards";
            case NONE -> "";
        };
        drawCenteredString(g2, effectDesc, cx, bannerY + 38);

        if (s.hasPositionFilter()) {
            g2.setColor(gold);
            g2.setFont(new Font("SansSerif", Font.BOLD, 9));
            drawCenteredString(g2, s.getTargetPositionFilter() + " ONLY", cx, bannerY + 52);
        }
    }

    /**
     * Draws a glowing cyan Elixir/Energy Crystal Drop with the cost number inside.
     */
    public static void drawEnergyGem(Graphics2D g2, int cx, int cy, int r, int cost)
    {
        Path2D drop = new Path2D.Double();
        drop.moveTo(cx, cy - r - 3);
        drop.curveTo(cx + r + 2, cy - 1, cx + r, cy + r, cx, cy + r);
        drop.curveTo(cx - r, cy + r, cx - r - 2, cy - 1, cx, cy - r - 3);
        drop.closePath();

        // Outer cyan glow
        g2.setColor(new Color(40, 210, 255, 110));
        g2.setStroke(new BasicStroke(4f));
        g2.draw(drop);

        // Gem gradient
        g2.setPaint(new GradientPaint(cx - r, cy - r, new Color(75, 225, 255),
                cx + r, cy + r, new Color(18, 92, 210)));
        g2.fill(drop);

        // White gem highlight
        g2.setColor(new Color(255, 255, 255, 150));
        g2.fillOval(cx - r / 2, cy - r / 2, 5, 7);

        g2.setColor(new Color(210, 245, 255));
        g2.setStroke(new BasicStroke(1.6f));
        g2.draw(drop);

        g2.setColor(Color.WHITE);
        g2.setFont(new Font("SansSerif", Font.BOLD, 13));
        FontMetrics fm = g2.getFontMetrics();
        String txt = String.valueOf(cost);
        g2.drawString(txt, cx - fm.stringWidth(txt) / 2, cy + fm.getAscent() / 2 - 1);
    }

    private void drawPlayerPortrait(Graphics2D g2, PlayerUnitCard u, int cx, int cy, int r)
    {
        Shape circle = new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2);

        // Portrait backdrop
        g2.setPaint(new GradientPaint(cx, cy - r, new Color(25, 36, 52), cx, cy + r, new Color(12, 18, 28)));
        g2.fill(circle);

        Shape prevClip = g2.getClip();
        g2.setClip(circle);

        BufferedImage img = loadPortraitImage(u.getId());
        if (img != null) {
            g2.drawImage(img, cx - r, cy - r, r * 2, r * 2, null);
        } else {
            drawStylizedFootballer(g2, u, cx, cy, r);
        }

        g2.setClip(prevClip);
        g2.setColor(new Color(245, 210, 90, 200));
        g2.setStroke(new BasicStroke(1.8f));
        g2.draw(circle);
    }

    private enum HairStyle { SHORT_FADE, WAVY_TOP, CURLY_AFRO, DREADS_BRAIDS, LONG_PONYTAIL }

    private static class PlayerLook {
        final Color skin;
        final Color hair;
        final HairStyle style;
        final boolean beard;

        PlayerLook(Color skin, Color hair, HairStyle style, boolean beard) {
            this.skin = skin;
            this.hair = hair;
            this.style = style;
            this.beard = beard;
        }
    }

    private static final Color SKIN_FAIR = new Color(246, 214, 190);
    private static final Color SKIN_LIGHT = new Color(235, 196, 166);
    private static final Color SKIN_OLIVE = new Color(212, 168, 132);
    private static final Color SKIN_TAN = new Color(176, 126, 88);
    private static final Color SKIN_DARK = new Color(118, 76, 48);

    private static final Color HAIR_BLACK = new Color(22, 20, 22);
    private static final Color HAIR_DARK_BROWN = new Color(52, 36, 24);
    private static final Color HAIR_BROWN = new Color(96, 68, 42);
    private static final Color HAIR_BLONDE = new Color(216, 182, 92);
    private static final Color HAIR_PLATINUM = new Color(232, 232, 236);

    private static final Map<String, PlayerLook> PLAYER_LOOKS = buildPlayerLooks();

    private static Map<String, PlayerLook> buildPlayerLooks()
    {
        Map<String, PlayerLook> m = new HashMap<>();
        // La Liga
        m.put("U01", new PlayerLook(SKIN_LIGHT, HAIR_BROWN, HairStyle.SHORT_FADE, false));       // Pau Cubarsi
        m.put("U02", new PlayerLook(SKIN_LIGHT, HAIR_DARK_BROWN, HairStyle.SHORT_FADE, true));   // Dani Carvajal
        m.put("U03", new PlayerLook(SKIN_LIGHT, HAIR_DARK_BROWN, HairStyle.WAVY_TOP, false));    // Gavi
        m.put("U04", new PlayerLook(SKIN_DARK, HAIR_BLACK, HairStyle.DREADS_BRAIDS, false));     // Eduardo Camavinga
        m.put("U05", new PlayerLook(SKIN_LIGHT, HAIR_DARK_BROWN, HairStyle.SHORT_FADE, false));  // Ferran Torres
        m.put("U06", new PlayerLook(SKIN_LIGHT, HAIR_DARK_BROWN, HairStyle.SHORT_FADE, false));  // Federico Valverde
        m.put("U07", new PlayerLook(SKIN_OLIVE, HAIR_BLACK, HairStyle.SHORT_FADE, true));        // Ronald Araujo
        m.put("U08", new PlayerLook(SKIN_LIGHT, HAIR_DARK_BROWN, HairStyle.WAVY_TOP, false));    // Pedri
        m.put("U09", new PlayerLook(SKIN_TAN, HAIR_BLACK, HairStyle.SHORT_FADE, false));         // Jude Bellingham
        m.put("U10", new PlayerLook(SKIN_TAN, HAIR_BLACK, HairStyle.CURLY_AFRO, false));         // Lamine Yamal
        m.put("U31", new PlayerLook(SKIN_DARK, HAIR_BLACK, HairStyle.SHORT_FADE, false));        // Alejandro Balde
        m.put("U32", new PlayerLook(SKIN_LIGHT, HAIR_BROWN, HairStyle.SHORT_FADE, false));       // Fran Garcia
        m.put("U33", new PlayerLook(SKIN_LIGHT, HAIR_DARK_BROWN, HairStyle.SHORT_FADE, false));  // Fermin Lopez
        m.put("U34", new PlayerLook(SKIN_DARK, HAIR_BLACK, HairStyle.SHORT_FADE, false));        // Aurelien Tchouameni
        m.put("U35", new PlayerLook(SKIN_TAN, HAIR_BLACK, HairStyle.CURLY_AFRO, false));         // Rodrygo
        // Premier League
        m.put("U11", new PlayerLook(SKIN_TAN, HAIR_BLACK, HairStyle.CURLY_AFRO, false));         // Rico Lewis
        m.put("U12", new PlayerLook(SKIN_OLIVE, HAIR_DARK_BROWN, HairStyle.SHORT_FADE, true));   // Ben White
        m.put("U13", new PlayerLook(SKIN_TAN, HAIR_BLACK, HairStyle.CURLY_AFRO, false));         // Curtis Jones
        m.put("U14", new PlayerLook(SKIN_LIGHT, HAIR_DARK_BROWN, HairStyle.SHORT_FADE, true));   // Alexis Mac Allister
        m.put("U15", new PlayerLook(SKIN_LIGHT, HAIR_DARK_BROWN, HairStyle.SHORT_FADE, false));  // Gabriel Martinelli
        m.put("U16", new PlayerLook(SKIN_DARK, HAIR_BLACK, HairStyle.SHORT_FADE, false));        // William Saliba
        m.put("U17", new PlayerLook(SKIN_FAIR, HAIR_DARK_BROWN, HairStyle.SHORT_FADE, false));   // Phil Foden
        m.put("U18", new PlayerLook(SKIN_DARK, HAIR_BLACK, HairStyle.SHORT_FADE, false));        // Bukayo Saka
        m.put("U19", new PlayerLook(SKIN_OLIVE, HAIR_BLACK, HairStyle.CURLY_AFRO, true));        // Mohamed Salah
        m.put("U20", new PlayerLook(SKIN_FAIR, HAIR_BLONDE, HairStyle.LONG_PONYTAIL, false));    // Erling Haaland
        m.put("U36", new PlayerLook(SKIN_FAIR, HAIR_BLONDE, HairStyle.WAVY_TOP, false));         // Harvey Elliott
        m.put("U37", new PlayerLook(SKIN_LIGHT, HAIR_DARK_BROWN, HairStyle.SHORT_FADE, true));   // Josko Gvardiol
        m.put("U38", new PlayerLook(SKIN_FAIR, HAIR_BROWN, HairStyle.SHORT_FADE, false));        // Declan Rice
        m.put("U39", new PlayerLook(SKIN_LIGHT, HAIR_BROWN, HairStyle.WAVY_TOP, true));          // Dominik Szoboszlai
        m.put("U40", new PlayerLook(SKIN_DARK, HAIR_BLACK, HairStyle.DREADS_BRAIDS, false));     // Jeremy Doku
        // Serie A
        m.put("U21", new PlayerLook(SKIN_LIGHT, HAIR_DARK_BROWN, HairStyle.SHORT_FADE, true));   // Matteo Darmian
        m.put("U22", new PlayerLook(SKIN_LIGHT, HAIR_DARK_BROWN, HairStyle.SHORT_FADE, true));   // Davide Calabria
        m.put("U23", new PlayerLook(SKIN_LIGHT, HAIR_DARK_BROWN, HairStyle.SHORT_FADE, false));  // Manuel Locatelli
        m.put("U24", new PlayerLook(SKIN_LIGHT, HAIR_DARK_BROWN, HairStyle.SHORT_FADE, false));  // Nicolo Barella
        m.put("U25", new PlayerLook(SKIN_LIGHT, HAIR_DARK_BROWN, HairStyle.SHORT_FADE, false));  // Federico Chiesa
        m.put("U26", new PlayerLook(SKIN_DARK, HAIR_BLACK, HairStyle.SHORT_FADE, true));         // Bremer
        m.put("U27", new PlayerLook(SKIN_LIGHT, HAIR_PLATINUM, HairStyle.SHORT_FADE, false));    // Theo Hernandez
        m.put("U28", new PlayerLook(SKIN_FAIR, HAIR_BROWN, HairStyle.WAVY_TOP, false));          // Alessandro Bastoni
        m.put("U29", new PlayerLook(SKIN_DARK, HAIR_BLACK, HairStyle.DREADS_BRAIDS, false));     // Rafael Leao
        m.put("U30", new PlayerLook(SKIN_LIGHT, HAIR_DARK_BROWN, HairStyle.SHORT_FADE, false));  // Lautaro Martinez
        m.put("U41", new PlayerLook(SKIN_FAIR, HAIR_BLONDE, HairStyle.SHORT_FADE, false));       // Federico Dimarco
        m.put("U42", new PlayerLook(SKIN_LIGHT, HAIR_DARK_BROWN, HairStyle.WAVY_TOP, false));    // Andrea Cambiaso
        m.put("U43", new PlayerLook(SKIN_OLIVE, HAIR_BLACK, HairStyle.SHORT_FADE, false));       // Tijjani Reijnders
        m.put("U44", new PlayerLook(SKIN_LIGHT, HAIR_DARK_BROWN, HairStyle.SHORT_FADE, true));   // Hakan Calhanoglu
        m.put("U45", new PlayerLook(SKIN_LIGHT, HAIR_DARK_BROWN, HairStyle.WAVY_TOP, false));    // Dusan Vlahovic
        return m;
    }

    /**
     * Draws a crisp illustrated footballer portrait with real-life matched skin tone,
     * hair color/style, beard, and authentic club kit stripes.
     */
    private void drawStylizedFootballer(Graphics2D g2, PlayerUnitCard u, int cx, int cy, int r)
    {
        PlayerLook look = PLAYER_LOOKS.getOrDefault(
                u.getId(), new PlayerLook(SKIN_LIGHT, HAIR_DARK_BROWN, HairStyle.SHORT_FADE, false));
        Color skin = look.skin;
        Color hair = look.hair;
        Color[] kit = getClubKitColors(u.getClub());

        // Shoulders & club jersey
        int jerseyY = cy + (int) (r * 0.28);
        g2.setColor(kit[0]);
        g2.fillOval(cx - r, jerseyY, r * 2, r * 2);

        if (!kit[0].equals(kit[1])) {
            g2.setColor(kit[1]);
            for (int sx = cx - r; sx < cx + r; sx += 10) {
                g2.fillRect(sx, jerseyY, 5, r * 2);
            }
        }

        // Collar V-neck
        g2.setColor(kit[2]);
        Polygon collar = new Polygon(
                new int[]{cx - 8, cx + 8, cx},
                new int[]{jerseyY + 2, jerseyY + 2, jerseyY + 11}, 3);
        g2.fill(collar);

        // Neck
        g2.setColor(skin.darker());
        g2.fillRect(cx - 5, cy + 4, 10, 10);

        int headW = (int) (r * 0.80);
        int headH = (int) (r * 0.90);
        int headX = cx - headW / 2;
        int headY = cy - (int) (r * 0.56);

        // Back hair for long ponytail (Haaland) or braids (Camavinga/Leao/Doku)
        g2.setColor(hair);
        if (look.style == HairStyle.LONG_PONYTAIL) {
            g2.fillRoundRect(headX - 3, headY + 4, headW + 6, headH + 4, 12, 12);
        } else if (look.style == HairStyle.DREADS_BRAIDS) {
            for (int bx = headX - 3; bx <= headX + headW - 1; bx += 5) {
                g2.fillRoundRect(bx, headY + 2, 4, headH + 4, 3, 3);
            }
        }

        // Head
        g2.setColor(skin);
        g2.fillOval(headX, headY, headW, headH);

        // Top hairstyle
        g2.setColor(hair);
        switch (look.style) {
            case SHORT_FADE -> g2.fillArc(headX - 1, headY - 2, headW + 2, (int) (headH * 0.52), 0, 180);
            case WAVY_TOP -> {
                g2.fillArc(headX - 2, headY - 4, headW + 4, (int) (headH * 0.58), 0, 180);
                g2.fillOval(cx - 8, headY - 4, 10, 7);
                g2.fillOval(cx - 1, headY - 5, 10, 7);
            }
            case CURLY_AFRO -> {
                for (int angle = 0; angle < 7; angle++) {
                    int ox = headX - 2 + (angle * (headW + 2)) / 6;
                    g2.fillOval(ox - 4, headY - 5 + (angle % 2) * 2, 10, 10);
                }
            }
            case DREADS_BRAIDS -> g2.fillArc(headX - 2, headY - 3, headW + 4, (int) (headH * 0.55), 0, 180);
            case LONG_PONYTAIL -> g2.fillArc(headX - 2, headY - 3, headW + 4, (int) (headH * 0.56), 0, 180);
        }

        // Beard if applicable
        if (look.beard) {
            g2.setColor(new Color(hair.getRed(), hair.getGreen(), hair.getBlue(), 205));
            g2.fillArc(headX + 1, headY + (int) (headH * 0.42), headW - 2, (int) (headH * 0.60), 195, 150);
        }

        // Eyes & determined brow
        g2.setColor(new Color(28, 24, 22));
        int eyeY = headY + (int) (headH * 0.48);
        g2.fillOval(cx - 6, eyeY, 3, 3);
        g2.fillOval(cx + 3, eyeY, 3, 3);

        // Mouth
        g2.setStroke(new BasicStroke(1.3f));
        g2.drawArc(cx - 4, headY + (int) (headH * 0.66), 8, 4, 190, 160);
    }

    private BufferedImage loadPortraitImage(String cardId)
    {
        if (PORTRAIT_CACHE.containsKey(cardId)) {
            return PORTRAIT_CACHE.get(cardId);
        }
        try (InputStream is = FootballCardComponent.class.getResourceAsStream("/resources/portraits/" + cardId + ".png")) {
            BufferedImage img = (is != null) ? ImageIO.read(is) : null;
            PORTRAIT_CACHE.put(cardId, img);
            return img;
        } catch (IOException ex) {
            PORTRAIT_CACHE.put(cardId, null);
            return null;
        }
    }

    private void drawChemistryDiamonds(Graphics2D g2, int diamonds, int cx, int cy)
    {
        int spacing = 16;
        int startX = cx - spacing;
        for (int i = 0; i < 3; i++) {
            int dx = startX + i * spacing;
            Polygon d = new Polygon(
                    new int[]{dx, dx + 6, dx, dx - 6},
                    new int[]{cy - 6, cy, cy + 6, cy}, 4);
            if (i < diamonds) {
                g2.setColor(new Color(65, 225, 255));
                g2.fill(d);
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(1.2f));
                g2.draw(d);
            } else {
                g2.setColor(new Color(30, 38, 48, 160));
                g2.fill(d);
                g2.setColor(new Color(140, 155, 170, 140));
                g2.setStroke(new BasicStroke(1f));
                g2.draw(d);
            }
        }
    }

    private void drawStatOrb(Graphics2D g2, int cx, int cy, int r, String value, String label, Color bg)
    {
        g2.setColor(new Color(0, 0, 0, 100));
        g2.fillOval(cx - r + 1, cy - r + 2, r * 2, r * 2);

        g2.setPaint(new GradientPaint(cx - r, cy - r, bg.brighter(), cx + r, cy + r, bg.darker()));
        g2.fillOval(cx - r, cy - r, r * 2, r * 2);
        g2.setColor(new Color(245, 225, 160));
        g2.setStroke(new BasicStroke(1.6f));
        g2.drawOval(cx - r, cy - r, r * 2, r * 2);

        g2.setColor(Color.WHITE);
        g2.setFont(new Font("SansSerif", Font.BOLD, 13));
        drawCenteredString(g2, value, cx, cy + 3);

        g2.setFont(new Font("SansSerif", Font.BOLD, 7));
        g2.setColor(new Color(240, 240, 240, 210));
        drawCenteredString(g2, label, cx, cy + 12);
    }

    public static void drawNationFlag(Graphics2D g2, String nation, int x, int y, int w, int h)
    {
        if (nation == null) {
            nation = "";
        }
        if (nation.equals("England")) {
            g2.setColor(Color.WHITE);
            g2.fillRect(x, y, w, h);
            g2.setColor(new Color(205, 30, 42));
            int barH = Math.max(2, h / 4);
            int barW = Math.max(2, w / 5);
            g2.fillRect(x, y + (h - barH) / 2, w, barH);
            g2.fillRect(x + (w - barW) / 2, y, barW, h);
            g2.setColor(new Color(0, 0, 0, 110));
            g2.drawRect(x, y, w, h);
            return;
        }
        if (nation.equals("Norway")) {
            g2.setColor(new Color(196, 26, 42));
            g2.fillRect(x, y, w, h);
            g2.setColor(Color.WHITE);
            int barH = Math.max(3, h / 3);
            int barW = Math.max(3, w / 4);
            g2.fillRect(x, y + (h - barH) / 2, w, barH);
            g2.fillRect(x + w / 4, y, barW, h);
            g2.setColor(new Color(20, 52, 135));
            int inH = Math.max(2, barH - 2);
            int inW = Math.max(2, barW - 2);
            g2.fillRect(x, y + (h - inH) / 2, w, inH);
            g2.fillRect(x + w / 4 + 1, y, inW, h);
            g2.setColor(new Color(0, 0, 0, 110));
            g2.drawRect(x, y, w, h);
            return;
        }
        if (nation.equals("Turkey")) {
            g2.setColor(new Color(214, 24, 38));
            g2.fillRect(x, y, w, h);
            g2.setColor(Color.WHITE);
            int r = Math.max(3, h / 3);
            g2.fillOval(x + w / 3 - r / 2, y + h / 2 - r / 2, r, r);
            g2.setColor(new Color(214, 24, 38));
            g2.fillOval(x + w / 3 - r / 2 + 2, y + h / 2 - r / 2 + 1, Math.max(2, r - 2), Math.max(2, r - 2));
            g2.setColor(Color.WHITE);
            g2.fillOval(x + w / 3 + r / 2 + 1, y + h / 2 - 1, 3, 3);
            g2.setColor(new Color(0, 0, 0, 110));
            g2.drawRect(x, y, w, h);
            return;
        }

        Color[] c = switch (nation) {
            case "Spain" -> new Color[]{new Color(198, 25, 35), new Color(245, 200, 35), new Color(198, 25, 35)};
            case "France" -> new Color[]{new Color(20, 62, 160), Color.WHITE, new Color(210, 38, 48)};
            case "Italy" -> new Color[]{new Color(24, 145, 72), Color.WHITE, new Color(210, 38, 48)};
            case "Belgium" -> new Color[]{new Color(22, 24, 28), new Color(245, 208, 42), new Color(210, 38, 48)};
            case "Brazil" -> new Color[]{new Color(22, 148, 68), new Color(245, 208, 40), new Color(22, 148, 68)};
            case "Argentina" -> new Color[]{new Color(116, 180, 236), Color.WHITE, new Color(116, 180, 236)};
            case "Uruguay" -> new Color[]{new Color(40, 120, 215), Color.WHITE, new Color(40, 120, 215)};
            case "Portugal" -> new Color[]{new Color(20, 125, 58), new Color(205, 32, 42), new Color(205, 32, 42)};
            case "Netherlands" -> new Color[]{new Color(195, 32, 44), Color.WHITE, new Color(32, 74, 165)};
            case "Croatia" -> new Color[]{new Color(215, 28, 38), Color.WHITE, new Color(24, 66, 162)};
            case "Egypt" -> new Color[]{new Color(206, 24, 38), Color.WHITE, new Color(22, 24, 28)};
            case "Hungary" -> new Color[]{new Color(205, 42, 62), Color.WHITE, new Color(67, 134, 77)};
            case "Serbia" -> new Color[]{new Color(198, 54, 60), new Color(18, 64, 136), Color.WHITE};
            default -> new Color[]{new Color(70, 90, 120), new Color(230, 230, 230), new Color(70, 90, 120)};
        };

        boolean vertical = nation.equals("France") || nation.equals("Italy")
                || nation.equals("Portugal") || nation.equals("Belgium");
        if (vertical) {
            int sw = w / 3;
            g2.setColor(c[0]); g2.fillRect(x, y, sw, h);
            g2.setColor(c[1]); g2.fillRect(x + sw, y, sw, h);
            g2.setColor(c[2]); g2.fillRect(x + sw * 2, y, w - sw * 2, h);
        } else {
            int sh = h / 3;
            g2.setColor(c[0]); g2.fillRect(x, y, w, sh);
            g2.setColor(c[1]); g2.fillRect(x, y + sh, w, sh);
            g2.setColor(c[2]); g2.fillRect(x, y + sh * 2, w, h - sh * 2);
        }
        g2.setColor(new Color(0, 0, 0, 110));
        g2.drawRect(x, y, w, h);
    }

    public static void drawClubBadge(Graphics2D g2, String club, int x, int y, int size)
    {
        Color[] kit = getClubKitColors(club != null ? club : "");
        g2.setColor(kit[0]);
        g2.fillOval(x, y, size, size);
        g2.setColor(kit[1]);
        g2.fillArc(x, y, size, size, 90, 180);
        g2.setColor(kit[2]);
        g2.setStroke(new BasicStroke(size >= 20 ? 1.8f : 1.3f));
        g2.drawOval(x, y, size, size);

        if (size >= 20 && club != null && !club.isBlank()) {
            String abbr = switch (club) {
                case "Barcelona" -> "FCB";
                case "Real Madrid" -> "RM";
                case "Man City" -> "MC";
                case "Arsenal" -> "ARS";
                case "Liverpool" -> "LFC";
                case "Inter" -> "INT";
                case "AC Milan" -> "ACM";
                case "Juventus" -> "JUV";
                default -> club.substring(0, Math.min(2, club.length())).toUpperCase();
            };
            g2.setFont(new Font("SansSerif", Font.BOLD, abbr.length() >= 3 ? 8 : 9));
            FontMetrics fm = g2.getFontMetrics();
            int tx = x + (size - fm.stringWidth(abbr)) / 2;
            int ty = y + (size + fm.getAscent()) / 2 - 1;
            g2.setColor(new Color(0, 0, 0, 180));
            g2.drawString(abbr, tx + 1, ty + 1);
            g2.setColor(kit[0].getRed() > 210 && kit[1].getRed() > 210 ? new Color(28, 36, 56) : Color.WHITE);
            g2.drawString(abbr, tx, ty);
        }
    }

    public static void drawLeagueBadge(Graphics2D g2, String league, int x, int y, int size)
    {
        Color bg;
        Color rim;
        String code;
        if ("La Liga".equalsIgnoreCase(league)) {
            bg = new Color(224, 58, 62);
            rim = new Color(255, 212, 102);
            code = "LL";
        } else if ("Premier League".equalsIgnoreCase(league)) {
            bg = new Color(68, 22, 118);
            rim = new Color(72, 238, 196);
            code = "PL";
        } else if ("Serie A".equalsIgnoreCase(league)) {
            bg = new Color(22, 106, 198);
            rim = new Color(116, 224, 255);
            code = "SA";
        } else {
            bg = new Color(64, 80, 104);
            rim = Color.WHITE;
            code = "LG";
        }

        // Hexagonal/shield emblem
        Polygon shield = new Polygon(
                new int[]{x + size / 2, x + size, x + size - 2, x + size / 2, x + 2, x},
                new int[]{y, y + size / 4, y + (size * 3) / 4, y + size, y + (size * 3) / 4, y + size / 4},
                6);
        g2.setColor(bg);
        g2.fill(shield);
        g2.setColor(rim);
        g2.setStroke(new BasicStroke(1.8f));
        g2.draw(shield);

        g2.setColor(Color.WHITE);
        g2.setFont(new Font("SansSerif", Font.BOLD, 10));
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(code, x + (size - fm.stringWidth(code)) / 2, y + (size + fm.getAscent()) / 2 - 1);
    }

    private static Color[] getClubKitColors(String club)
    {
        return switch (club) {
            case "Barcelona" -> new Color[]{new Color(165, 22, 62), new Color(18, 66, 148), new Color(245, 200, 66)};
            case "Real Madrid" -> new Color[]{new Color(244, 246, 250), new Color(244, 246, 250), new Color(224, 185, 62)};
            case "Man City" -> new Color[]{new Color(108, 178, 232), new Color(108, 178, 232), Color.WHITE};
            case "Arsenal" -> new Color[]{new Color(214, 34, 42), new Color(245, 245, 245), new Color(245, 200, 66)};
            case "Liverpool" -> new Color[]{new Color(192, 24, 36), new Color(192, 24, 36), new Color(245, 200, 66)};
            case "Inter" -> new Color[]{new Color(18, 82, 182), new Color(20, 24, 30), new Color(245, 200, 66)};
            case "AC Milan" -> new Color[]{new Color(202, 28, 36), new Color(20, 22, 28), new Color(245, 200, 66)};
            case "Juventus" -> new Color[]{new Color(242, 244, 246), new Color(22, 24, 28), new Color(245, 200, 66)};
            default -> new Color[]{new Color(55, 85, 130), new Color(55, 85, 130), Color.WHITE};
        };
    }

    private Color[] getCardGradientColors()
    {
        if (card instanceof TacticSpellCard) {
            return new Color[]{new Color(88, 52, 152), new Color(34, 24, 72), new Color(210, 175, 255)};
        }
        return switch (card.getRarity()) {
            case BASE -> new Color[]{new Color(240, 208, 122), new Color(172, 132, 54), new Color(255, 234, 165)};
            case FANS_FAVOURITE -> new Color[]{new Color(26, 156, 198), new Color(14, 62, 114), new Color(130, 235, 255)};
            case TOP_MASTER -> new Color[]{new Color(128, 48, 182), new Color(46, 18, 86), new Color(250, 212, 88)};
            case INVINCIBLE -> new Color[]{new Color(42, 46, 58), new Color(14, 16, 22), new Color(255, 212, 72)};
        };
    }

    private Shape createShieldShape(int x, int y, int w, int h)
    {
        Path2D p = new Path2D.Double();
        int notch = 10;
        p.moveTo(x + notch, y);
        p.lineTo(x + w - notch, y);
        p.quadTo(x + w, y, x + w, y + notch);
        p.lineTo(x + w, y + h - 22);
        p.quadTo(x + w, y + h - 8, x + w / 2.0, y + h);
        p.quadTo(x, y + h - 8, x, y + h - 22);
        p.lineTo(x, y + notch);
        p.quadTo(x, y, x + notch, y);
        p.closePath();
        return p;
    }

    private String buildKeywordLine(PlayerUnitCard u)
    {
        StringBuilder sb = new StringBuilder();
        if (u.hasKeyword(Keyword.INTERCEPTOR)) sb.append("🛡TAUNT ");
        if (u.hasKeyword(Keyword.QUICK_COUNTER)) sb.append("⚡RUSH ");
        if (u.hasKeyword(Keyword.ON_DEPLOY)) sb.append("★DEPLOY ");
        if (u.hasKeyword(Keyword.ON_EXHAUST)) sb.append("✦EXHAUST");
        return sb.toString().trim();
    }

    private String shortenName(String name, int maxLen)
    {
        if (name.length() <= maxLen) return name;
        String[] parts = name.split(" ");
        if (parts.length > 1) {
            String compact = parts[0].charAt(0) + ". " + parts[parts.length - 1];
            if (compact.length() <= maxLen) return compact;
        }
        return name.substring(0, maxLen - 1) + ".";
    }

    private void drawCenteredString(Graphics2D g2, String text, int cx, int baselineY)
    {
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(text, cx - fm.stringWidth(text) / 2, baselineY);
    }

    private String buildTooltipHtml()
    {
        StringBuilder sb = new StringBuilder("<html><body style='width:255px; font-family:SansSerif; padding:4px;'>");
        if (card instanceof PlayerUnitCard) {
            PlayerUnitCard u = (PlayerUnitCard) card;
            int goalMod = u.getPosition().getGoalDamageModifier();
            String modStr = goalMod > 0 ? ("+" + goalMod) : String.valueOf(goalMod);

            sb.append("<b>").append(u.getName()).append("</b> (").append(u.getOverallRating()).append(" OVR • ")
              .append(u.getPosition()).append(" • ").append(u.getRarity()).append(")<br>");
            sb.append("<i>").append(u.getClub()).append(" | ").append(u.getLeague()).append(" | ")
              .append(u.getNationality()).append("</i><br>");
            sb.append("Cost: <b>").append(u.getEnergyCost()).append("</b> | ")
              .append("ATK: <b>").append(onPitch ? u.getEffectiveAttack() : u.getBaseAttack()).append("</b> | ")
              .append("STA: <b>").append(onPitch ? u.getCurrentStamina() + "/" + u.getEffectiveMaxStamina() : u.getBaseStamina()).append("</b><br>");
            sb.append("Goal Shot Modifier: <b>").append(modStr).append("</b> (min 1 dmg)");
            if (onPitch) {
                sb.append("<br>Chemistry: <b>").append(u.getChemistryDiamonds())
                  .append("/3 Diamonds</b> (+").append(u.getChemistryDiamonds()).append("/+")
                  .append(u.getChemistryDiamonds()).append(")");
            }

            if (!u.getKeywords().isEmpty()) {
                sb.append("<hr>");
                if (u.hasKeyword(Keyword.INTERCEPTOR)) {
                    sb.append("<b>INTERCEPTOR (Taunt):</b> Enemies must defeat this unit before targeting other units or your Goal.<br>");
                }
                if (u.hasKeyword(Keyword.QUICK_COUNTER)) {
                    sb.append("<b>QUICK_COUNTER (Rush):</b> Can attack enemy units immediately on the turn deployed (Goal next turn).<br>");
                }
                if (u.hasKeyword(Keyword.ON_DEPLOY)) {
                    sb.append("<b>ON_DEPLOY:</b> ").append(describeEffect(u.getEffectType(), u.getEffectValue())).append("<br>");
                }
                if (u.hasKeyword(Keyword.ON_EXHAUST)) {
                    sb.append("<b>ON_EXHAUST:</b> When defeated, ").append(describeEffect(u.getEffectType(), u.getEffectValue())).append("<br>");
                }
            }
        } else if (card instanceof TacticSpellCard) {
            TacticSpellCard s = (TacticSpellCard) card;
            sb.append("<b>").append(s.getName()).append("</b> (Tactic Spell • ").append(s.getRarity()).append(")<br>");
            sb.append("Cost: <b>").append(s.getEnergyCost()).append("</b><hr>");
            sb.append("<b>Effect:</b> ").append(describeEffect(s.getEffectType(), s.getEffectValue()));
            if (s.hasPositionFilter()) {
                sb.append("<br><i>Target restriction: ").append(s.getTargetPositionFilter()).append(" units only.</i>");
            }
        }
        sb.append("</body></html>");
        return sb.toString();
    }

    private String describeEffect(EffectType type, int value)
    {
        return switch (type) {
            case DAMAGE -> "Deal " + value + " damage to a chosen enemy unit or Goal.";
            case HEAL_STAMINA -> "Restore " + value + " Stamina to a target unit.";
            case BUFF_ATTACK -> "Permanently grant +" + value + " Attack to a target unit.";
            case BUFF_STAMINA -> "Permanently grant +" + value + " Max & Current Stamina to a target unit.";
            case BUFF_BOTH -> "Permanently grant +" + value + " Attack and +" + value + " Stamina to a target unit.";
            case GAIN_SHIELD -> "Add +" + value + " Keeper Shield to your Goal.";
            case DRAW_CARD -> "Draw " + value + " card(s) from your squad deck.";
            case NONE -> "No triggered effect.";
        };
    }
}
