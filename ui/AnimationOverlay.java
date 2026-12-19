package ui;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.Timer;

/**
 * 60fps GlassPane animation overlay for strike projectiles, impact burst rings,
 * and floating combat text (-6, +2, +1/+1, +2 SHIELD).
 */
public class AnimationOverlay extends JComponent
{
    private static class ProjectileEffect {
        final Point start;
        final Point end;
        final Color color;
        float progress = 0f;

        ProjectileEffect(Point start, Point end, Color color) {
            this.start = start;
            this.end = end;
            this.color = color;
        }
    }

    private static class RingEffect {
        final Point center;
        final Color color;
        float progress = 0f;

        RingEffect(Point center, Color color) {
            this.center = center;
            this.color = color;
        }
    }

    private static class FloatingText {
        final String text;
        final int x;
        final int startY;
        final Color color;
        float progress = 0f;

        FloatingText(String text, int x, int startY, Color color) {
            this.text = text;
            this.x = x;
            this.startY = startY;
            this.color = color;
        }
    }

    private static class BannerEffect {
        final String title;
        final String detail;
        final Color accent;
        float progress = 0f;

        BannerEffect(String title, String detail, Color accent) {
            this.title = title;
            this.detail = detail;
            this.accent = accent;
        }
    }

    private final List<ProjectileEffect> projectiles = new ArrayList<>();
    private final List<RingEffect> rings = new ArrayList<>();
    private final List<FloatingText> texts = new ArrayList<>();
    private BannerEffect activeBanner = null;
    private final Timer timer;

    public AnimationOverlay()
    {
        setOpaque(false);
        this.timer = new Timer(16, e -> tick());
    }

    public void playStrike(Point from, Point to, Color color)
    {
        if (from != null && to != null) {
            projectiles.add(new ProjectileEffect(from, to, color));
            rings.add(new RingEffect(to, color));
            ensureRunning();
        }
    }

    public void playBurst(Point center, Color color)
    {
        if (center != null) {
            rings.add(new RingEffect(center, color));
            ensureRunning();
        }
    }

    public void showFloatingText(Point at, String text, Color color)
    {
        if (at != null && text != null && !text.isBlank()) {
            texts.add(new FloatingText(text, at.x, at.y, color));
            ensureRunning();
        }
    }

    public void showActionBanner(String title, String detail, Color accent)
    {
        if (title != null && !title.isBlank()) {
            activeBanner = new BannerEffect(title, detail != null ? detail : "", accent != null ? accent : Color.WHITE);
            ensureRunning();
        }
    }

    private void ensureRunning()
    {
        if (!isVisible()) {
            setVisible(true);
        }
        if (!timer.isRunning()) {
            timer.start();
        }
    }

    private void tick()
    {
        Iterator<ProjectileEffect> pIt = projectiles.iterator();
        while (pIt.hasNext()) {
            ProjectileEffect p = pIt.next();
            p.progress += 0.085f;
            if (p.progress >= 1f) pIt.remove();
        }

        Iterator<RingEffect> rIt = rings.iterator();
        while (rIt.hasNext()) {
            RingEffect r = rIt.next();
            r.progress += 0.055f;
            if (r.progress >= 1f) rIt.remove();
        }

        Iterator<FloatingText> tIt = texts.iterator();
        while (tIt.hasNext()) {
            FloatingText t = tIt.next();
            t.progress += 0.025f;
            if (t.progress >= 1f) tIt.remove();
        }

        if (activeBanner != null) {
            activeBanner.progress += 0.016f;
            if (activeBanner.progress >= 1f) {
                activeBanner = null;
            }
        }

        repaint();
        if (projectiles.isEmpty() && rings.isEmpty() && texts.isEmpty() && activeBanner == null) {
            timer.stop();
            setVisible(false);
        }
    }

    @Override
    protected void paintComponent(Graphics g)
    {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        // Strike streaks
        for (ProjectileEffect p : projectiles) {
            float t = Math.min(1f, p.progress);
            float tailT = Math.max(0f, t - 0.35f);
            int curX = (int) (p.start.x + (p.end.x - p.start.x) * t);
            int curY = (int) (p.start.y + (p.end.y - p.start.y) * t);
            int tailX = (int) (p.start.x + (p.end.x - p.start.x) * tailT);
            int tailY = (int) (p.start.y + (p.end.y - p.start.y) * tailT);

            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, 1f - t * 0.4f)));
            g2.setColor(p.color);
            g2.setStroke(new BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawLine(tailX, tailY, curX, curY);

            g2.setColor(Color.WHITE);
            g2.fillOval(curX - 7, curY - 7, 14, 14);
        }

        // Expanding impact rings
        for (RingEffect r : rings) {
            float alpha = Math.max(0f, 1f - r.progress);
            int radius = (int) (14 + r.progress * 58);
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
            g2.setColor(r.color);
            g2.setStroke(new BasicStroke(4f * alpha + 1f));
            g2.drawOval(r.center.x - radius, r.center.y - radius, radius * 2, radius * 2);
        }

        // Floating combat numbers
        g2.setFont(new Font("SansSerif", Font.BOLD, 24));
        for (FloatingText ft : texts) {
            float alpha = Math.max(0f, 1f - ft.progress * ft.progress);
            int curY = (int) (ft.startY - ft.progress * 54);
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));

            FontMetrics fm = g2.getFontMetrics();
            int tx = ft.x - fm.stringWidth(ft.text) / 2;

            // Crisp dark outline
            g2.setColor(Color.BLACK);
            g2.drawString(ft.text, tx - 1, curY - 1);
            g2.drawString(ft.text, tx + 2, curY + 2);

            g2.setColor(ft.color);
            g2.drawString(ft.text, tx, curY);
        }

        // Broadcast-style action callout banner (top-center of pitch)
        if (activeBanner != null) {
            float p = activeBanner.progress;
            float alpha;
            if (p < 0.12f) {
                alpha = p / 0.12f;
            } else if (p > 0.80f) {
                alpha = Math.max(0f, (1f - p) / 0.20f);
            } else {
                alpha = 1f;
            }

            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
            Font titleFont = new Font("SansSerif", Font.BOLD, 13);
            Font detailFont = new Font("SansSerif", Font.BOLD, 17);
            FontMetrics tfm = g2.getFontMetrics(titleFont);
            FontMetrics dfm = g2.getFontMetrics(detailFont);

            int textW = Math.max(tfm.stringWidth(activeBanner.title), dfm.stringWidth(activeBanner.detail));
            int boxW = Math.max(290, textW + 46);
            int boxH = 56;
            int bx = (getWidth() - boxW) / 2 - 110; // Centered over pitch (accounting for right log sidebar)
            bx = Math.max(24, bx);
            int by = 112;

            g2.setColor(new Color(14, 20, 30, 232));
            g2.fillRoundRect(bx, by, boxW, boxH, 14, 14);

            // Colored left accent stripe + crisp border
            g2.setColor(activeBanner.accent);
            g2.fillRoundRect(bx, by, 7, boxH, 6, 6);
            g2.setStroke(new BasicStroke(2f));
            g2.drawRoundRect(bx, by, boxW, boxH, 14, 14);

            g2.setFont(titleFont);
            g2.setColor(activeBanner.accent);
            g2.drawString(activeBanner.title, bx + 20, by + 21);

            g2.setFont(detailFont);
            g2.setColor(Color.WHITE);
            g2.drawString(activeBanner.detail, bx + 20, by + 44);
        }

        g2.dispose();
    }
}
