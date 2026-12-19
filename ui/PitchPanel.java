package ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JPanel;

/**
 * Custom Java2D football pitch background with mowed two-tone turf stripes,
 * halfway line, center circle, penalty boxes, and subtle floodlight vignette.
 */
public class PitchPanel extends JPanel
{
    private static final Color TURF_LIGHT = new Color(34, 114, 62);
    private static final Color TURF_DARK = new Color(27, 96, 52);
    private static final Color LINE_WHITE = new Color(235, 248, 238, 170);

    @Override
    protected void paintComponent(Graphics g)
    {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();

        // Mowed horizontal turf stripes
        int stripes = 10;
        int stripeH = Math.max(1, h / stripes);
        for (int i = 0; i <= stripes; i++) {
            g2.setColor((i % 2 == 0) ? TURF_LIGHT : TURF_DARK);
            g2.fillRect(0, i * stripeH, w, stripeH + 1);
        }

        // Stadium floodlight subtle glow from top & bottom
        g2.setPaint(new GradientPaint(0, 0, new Color(255, 255, 240, 22), 0, h / 2f, new Color(0, 0, 0, 0)));
        g2.fillRect(0, 0, w, h / 2);

        // Crisp pitch markings
        g2.setColor(LINE_WHITE);
        g2.setStroke(new BasicStroke(2.2f));
        int pad = 10;
        g2.drawRect(pad, pad, w - pad * 2, h - pad * 2);

        // Halfway line & center circle
        int midY = h / 2;
        int midX = w / 2;
        g2.drawLine(pad, midY, w - pad, midY);

        int circleR = Math.min(w, h) / 6;
        g2.drawOval(midX - circleR, midY - circleR, circleR * 2, circleR * 2);
        g2.fillOval(midX - 4, midY - 4, 8, 8);

        // Top & bottom penalty boxes
        int boxW = w / 3;
        int boxH = Math.max(32, h / 8);
        g2.drawRect(midX - boxW / 2, pad, boxW, boxH);
        g2.drawRect(midX - boxW / 2, h - pad - boxH, boxW, boxH);

        g2.dispose();
    }
}
