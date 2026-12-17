package tournament.ui;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;

/**
 * Colours, fonts and small styled widgets used by every screen.
 * Keeping them in one place means the rest of the UI code only says
 * "Theme.RED" or "Theme.title(28)" and never repeats styling.
 */
public final class Theme {

    // F1 / Ferrari palette: race red, carbon black, paper white
    public static final Color RED = new Color(0xE10600);
    public static final Color RED_DARK = new Color(0xA30400);
    public static final Color BLACK = new Color(0x0A0A0A);
    public static final Color CARBON = new Color(0x1A1A1A);
    public static final Color PAPER = new Color(0xF4F2EE);
    public static final Color WHITE = Color.WHITE;
    public static final Color LINE = new Color(0xDDD8D0);
    public static final Color MUTED = new Color(0x77716A);
    public static final Color GOLD = new Color(0xD4A017);

    private static Font display;   // Bebas Neue: big headings
    private static Font body;      // Barlow: normal text
    private static Font condensed; // Barlow Condensed: labels, buttons
    private static BufferedImage judge;

    private Theme() { }

    /** Loads fonts once. Falls back to system fonts if the files are missing. */
    public static void load() {
        display = loadFont("fonts/BebasNeue-Regular.ttf", new Font("SansSerif", Font.BOLD, 12));
        body = loadFont("fonts/Barlow-Medium.ttf", new Font("SansSerif", Font.PLAIN, 12));
        condensed = loadFont("fonts/BarlowCondensed-SemiBold.ttf", new Font("SansSerif", Font.BOLD, 12));
        judge = loadImage("images/judge.jpg");

        UIManager.put("OptionPane.messageFont", body(15f));
        UIManager.put("OptionPane.buttonFont", label(14f));
        UIManager.put("Panel.background", PAPER);
        UIManager.put("OptionPane.background", PAPER);
        UIManager.put("TabbedPane.font", label(15f));
        UIManager.put("ComboBox.font", body(14f));
        UIManager.put("Table.font", body(14f));
        UIManager.put("TableHeader.font", label(13f));
        UIManager.put("Label.font", body(14f));
        UIManager.put("TextField.font", body(15f));
        UIManager.put("ToolTip.font", body(13f));
    }

    public static Font title(float size) { return display.deriveFont(size); }
    public static Font body(float size) { return body.deriveFont(size); }
    public static Font label(float size) { return condensed.deriveFont(size); }
    public static BufferedImage judgeImage() { return judge; }

    /** Looks for a resource next to the working dir first, then on the classpath. */
    private static InputStream open(String path) throws Exception {
        for (String dir : new String[] {"tournament-part3/resources/", "resources/", ""}) {
            File f = new File(dir + path);
            if (f.isFile()) return new java.io.FileInputStream(f);
        }
        InputStream in = Theme.class.getResourceAsStream("/" + path);
        if (in == null) throw new java.io.FileNotFoundException(path);
        return in;
    }

    private static Font loadFont(String path, Font fallback) {
        try (InputStream in = open(path)) {
            Font f = Font.createFont(Font.TRUETYPE_FONT, in);
            GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(f);
            return f;
        } catch (Exception e) {
            return fallback;
        }
    }

    private static BufferedImage loadImage(String path) {
        try (InputStream in = open(path)) {
            return ImageIO.read(in);
        } catch (Exception e) {
            return null;
        }
    }

    // ---------- small widget factories ----------

    public static JLabel text(String s, Font font, Color color) {
        JLabel l = new JLabel(s);
        l.setFont(font);
        l.setForeground(color);
        return l;
    }

    /** Small all-caps label like "FORMAT" above a field. */
    public static JLabel caption(String s) {
        return text(s.toUpperCase(), label(13f), MUTED);
    }

    /** Coloured pill such as WINNER, BYE, OUT. */
    public static JLabel badge(String s, Color bg, Color fg) {
        JLabel l = new JLabel(s, SwingConstants.CENTER) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getBackground());
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        l.setOpaque(false);
        l.setBackground(bg);
        l.setForeground(fg);
        l.setFont(label(12f));
        l.setBorder(new EmptyBorder(2, 8, 2, 8));
        return l;
    }

    /** Flat button. primary = red, otherwise black outline. */
    public static JButton button(String s, boolean primary) {
        JButton b = new JButton(s.toUpperCase()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                boolean hover = getModel().isRollover() && isEnabled();
                Color fill;
                if (!isEnabled()) fill = new Color(0xC9C4BC);
                else if (primary) fill = hover ? RED_DARK : RED;
                else fill = hover ? BLACK : WHITE;
                g2.setColor(fill);
                g2.fillRect(0, 0, getWidth(), getHeight());
                if (!primary && isEnabled()) {
                    g2.setColor(BLACK);
                    g2.setStroke(new BasicStroke(2f));
                    g2.drawRect(1, 1, getWidth() - 2, getHeight() - 2);
                }
                g2.dispose();
                super.paintComponent(g);
            }
        };
        b.setFont(label(15f));
        b.setForeground(primary ? WHITE : BLACK);
        b.setContentAreaFilled(false);
        b.setFocusPainted(false);
        b.setBorderPainted(false);
        b.setRolloverEnabled(true);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(new EmptyBorder(10, 22, 10, 22));
        if (!primary) {
            b.addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { if (b.isEnabled()) b.setForeground(WHITE); }
                @Override public void mouseExited(MouseEvent e) { b.setForeground(BLACK); }
            });
        }
        return b;
    }

    /** White card with a thin border, used to group content. */
    public static JPanel card(LayoutManager layout) {
        JPanel p = new JPanel(layout);
        p.setBackground(WHITE);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 1, 1, 1, LINE),
                new EmptyBorder(16, 18, 16, 18)));
        return p;
    }

    /** Section heading: red bar + title, e.g. "▌ STANDINGS". */
    public static JComponent heading(String s) {
        JLabel l = text(s.toUpperCase(), title(26f), BLACK);
        l.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 5, 0, 0, RED),
                new EmptyBorder(0, 10, 0, 0)));
        return l;
    }

    /** Text field / spinner / combo with a plain line border. */
    public static <T extends JComponent> T field(T c) {
        c.setFont(body(15f));
        c.setBackground(WHITE);
        c.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 1, 2, 1, LINE),
                new EmptyBorder(4, 8, 4, 8)));
        return c;
    }

    /** Flat tabs: the selected tab is black with a red underline. */
    public static void flatTabs(JTabbedPane tabs) {
        tabs.setFont(label(15f));
        tabs.setBackground(PAPER);
        tabs.setUI(new javax.swing.plaf.basic.BasicTabbedPaneUI() {
            @Override protected void installDefaults() {
                super.installDefaults();
                tabInsets = new Insets(8, 18, 8, 18);
                contentBorderInsets = new Insets(2, 0, 0, 0);
                tabAreaInsets = new Insets(0, 0, 0, 0);
            }
            @Override protected void paintTabBackground(Graphics g, int place, int i, int x, int y, int w, int h, boolean sel) {
                g.setColor(sel ? BLACK : PAPER);
                g.fillRect(x, y, w, h);
                if (sel) {
                    g.setColor(RED);
                    g.fillRect(x, y + h - 3, w, 3);
                }
            }
            @Override protected void paintTabBorder(Graphics g, int place, int i, int x, int y, int w, int h, boolean sel) { }
            @Override protected void paintFocusIndicator(Graphics g, int place, Rectangle[] r, int i, Rectangle ir, Rectangle tr, boolean sel) { }
            @Override protected void paintContentBorder(Graphics g, int place, int sel) {
                g.setColor(BLACK);
                g.fillRect(0, calculateTabAreaHeight(place, runCount, maxTabHeight), tabPane.getWidth(), 2);
            }
            @Override protected void paintText(Graphics g, int place, Font font, FontMetrics fm, int i, String title, Rectangle tr, boolean sel) {
                Graphics2D g2 = (Graphics2D) g;
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setFont(font);
                g2.setColor(sel ? WHITE : BLACK);
                g2.drawString(title, tr.x, tr.y + fm.getAscent());
            }
        });
    }

    /** Clean table look: tall rows, no grid, black header. */
    public static void styleTable(JTable table) {
        table.setRowHeight(34);
        table.setShowVerticalLines(false);
        table.setGridColor(LINE);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setFont(body(14f));
        table.setSelectionBackground(new Color(0xFFE3E0));
        table.setSelectionForeground(BLACK);
        table.setFillsViewportHeight(true);
        table.setBackground(WHITE);
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setDefaultRenderer((t, value, sel, focus, row, col) -> {
            JLabel l = text(String.valueOf(value).toUpperCase(), label(13f), WHITE);
            l.setOpaque(true);
            l.setBackground(BLACK);
            l.setBorder(new EmptyBorder(8, 10, 8, 10));
            return l;
        });
    }

    public static JScrollPane scroll(Component c) {
        JScrollPane sp = new JScrollPane(c);
        sp.setBorder(BorderFactory.createMatteBorder(1, 1, 1, 1, LINE));
        sp.getViewport().setBackground(WHITE);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        return sp;
    }

    /** Formats 1.0 as "1", 1.5 as "1.5". */
    public static String num(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }
}
