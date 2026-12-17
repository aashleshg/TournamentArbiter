package tournament.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

/**
 * Black banner with the judge artwork on the left that fades into black,
 * and a thin red racing stripe along the bottom. Child components (titles)
 * are laid out on top of it like on any JPanel.
 */
public class HeroBanner extends JPanel {

    private final float imageShare; // how much of the width the picture may use (0..1)

    public HeroBanner(LayoutManager layout, int height, float imageShare) {
        super(layout);
        this.imageShare = imageShare;
        setBackground(Theme.BLACK);
        setPreferredSize(new Dimension(100, height));
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        int w = getWidth();
        int h = getHeight();

        BufferedImage img = Theme.judgeImage();
        if (img != null) {
            // Scale so the picture fills the banner height, crop to the left part (the judge)
            int areaW = (int) (w * imageShare);
            double scale = Math.max((double) h / img.getHeight(), (double) areaW / (img.getWidth() * 0.62));
            int drawW = (int) (img.getWidth() * scale);
            int drawH = (int) (img.getHeight() * scale);
            int y = (h - drawH) / 3; // keep the hood and sword in view
            g2.setClip(0, 0, areaW, h);
            g2.drawImage(img, 0, y, drawW, drawH, null);
            g2.setClip(null);

            // fade the picture into the black background
            int fadeStart = (int) (areaW * 0.45);
            g2.setPaint(new GradientPaint(fadeStart, 0, new Color(10, 10, 10, 0), areaW, 0, Theme.BLACK));
            g2.fillRect(fadeStart, 0, areaW - fadeStart + 1, h);
        }

        // red stripe + thin white pinstripe, like a livery
        g2.setColor(Theme.RED);
        g2.fillRect(0, h - 6, w, 6);
        g2.setColor(new Color(255, 255, 255, 60));
        g2.fillRect(0, h - 9, w, 1);
        g2.dispose();
    }
}
