package tournament.ui;

import tournament.db.PersistenceException;
import tournament.format.KnockoutFormat;
import tournament.format.RoundRobinFormat;
import tournament.format.SwissFormat;
import tournament.model.Match;
import tournament.model.Participant;
import tournament.model.Round;
import tournament.model.Tournament;
import tournament.tiebreaker.BuchholzTieBreaker;
import tournament.tiebreaker.HeadToHeadTieBreaker;
import tournament.tiebreaker.SonnebornBergerTieBreaker;
import tournament.tiebreaker.TieBreaker;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Screen 2: the running tournament.
 *  - header:   name, format, round progress
 *  - left:     live standings table with WINNER / BYE / OUT badges
 *  - right:    tabs "Current round" (result dropdowns) and "Round history" (one tab per round)
 *  - bottom:   "Generate next round" button
 * Every change goes through ArbiterController, then refresh() redraws everything from the Tournament.
 */
public class TournamentPanel extends JPanel {

    private final ArbiterApp app;
    private final ArbiterController controller;

    // header
    private final JLabel formatLabel = Theme.text("", Theme.label(16f), Theme.RED);
    private final JLabel nameLabel = Theme.text("", Theme.title(64f), Theme.WHITE);
    private final JLabel infoLabel = Theme.text("", Theme.label(15f), new Color(0xCFCAC2));
    private final RoundProgress progress = new RoundProgress();

    // body
    private final StandingsModel standingsModel = new StandingsModel();
    private final JTable standingsTable = new JTable(standingsModel);
    private final JLabel tieBreakNote = Theme.text("", Theme.body(13f), Theme.MUTED);
    private final JTabbedPane tabs = new JTabbedPane();
    private final JPanel matchList = new JPanel();
    private final JLabel roundTitle = Theme.text("", Theme.title(30f), Theme.BLACK);
    private final JLabel roundHint = Theme.text("", Theme.body(14f), Theme.MUTED);
    private final JTabbedPane historyTabs = new JTabbedPane(JTabbedPane.TOP, JTabbedPane.SCROLL_TAB_LAYOUT);

    // footer
    private final JLabel statusLabel = Theme.text("", Theme.label(16f), Theme.BLACK);
    private final JButton nextButton = Theme.button("Generate next round", true);

    public TournamentPanel(ArbiterApp app, ArbiterController controller) {
        super(new BorderLayout());
        this.app = app;
        this.controller = controller;
        setBackground(Theme.PAPER);
        add(buildHeader(), BorderLayout.NORTH);
        add(buildBody(), BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);
    }

    // =================================================================== layout

    private JComponent buildHeader() {
        HeroBanner banner = new HeroBanner(new GridBagLayout(), 196, 0.40f);
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        text.add(formatLabel);
        text.add(nameLabel);
        text.add(infoLabel);
        text.add(Box.createVerticalStrut(10));
        progress.setAlignmentX(LEFT_ALIGNMENT);
        text.add(progress);

        GridBagConstraints c = new GridBagConstraints();
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(0, 420, 0, 30);
        banner.add(text, c);
        return banner;
    }

    private JComponent buildBody() {
        JPanel body = new JPanel(new BorderLayout(18, 0));
        body.setOpaque(false);
        body.setBorder(new EmptyBorder(18, 24, 12, 24));

        // ---- standings (left)
        JPanel standings = Theme.card(new BorderLayout(0, 10));
        standings.setPreferredSize(new Dimension(590, 100));
        standings.add(Theme.heading("Live standings"), BorderLayout.NORTH);
        Theme.styleTable(standingsTable);
        standingsTable.setRowSelectionAllowed(false);
        standingsTable.setDefaultRenderer(Object.class, new StandingsRenderer());
        int[] widths = {44, 170, 44, 58, 50, 64, 54, 50, 82};
        for (int i = 0; i < widths.length; i++) {
            standingsTable.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        standings.add(Theme.scroll(standingsTable), BorderLayout.CENTER);
        standings.add(tieBreakNote, BorderLayout.SOUTH);
        body.add(standings, BorderLayout.WEST);

        // ---- tabs (right)
        Theme.flatTabs(tabs);
        Theme.flatTabs(historyTabs);

        JPanel current = new JPanel(new BorderLayout(0, 10));
        current.setBackground(Theme.PAPER);
        current.setBorder(new EmptyBorder(14, 0, 0, 0));
        JPanel titleRow = new JPanel(new BorderLayout());
        titleRow.setOpaque(false);
        titleRow.add(roundTitle, BorderLayout.WEST);
        titleRow.add(roundHint, BorderLayout.EAST);
        current.add(titleRow, BorderLayout.NORTH);
        matchList.setLayout(new BoxLayout(matchList, BoxLayout.Y_AXIS));
        matchList.setBackground(Theme.PAPER);
        JScrollPane sp = new JScrollPane(matchList);
        sp.setBorder(null);
        sp.getViewport().setBackground(Theme.PAPER);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        current.add(sp, BorderLayout.CENTER);

        JPanel history = new JPanel(new BorderLayout());
        history.setBackground(Theme.PAPER);
        history.setBorder(new EmptyBorder(12, 0, 0, 0));
        history.add(historyTabs, BorderLayout.CENTER);

        tabs.addTab("CURRENT ROUND", current);
        tabs.addTab("ROUND HISTORY", history);
        body.add(tabs, BorderLayout.CENTER);
        return body;
    }

    private JComponent buildFooter() {
        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(Theme.WHITE);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.LINE),
                new EmptyBorder(12, 24, 12, 24)));
        footer.add(statusLabel, BorderLayout.WEST);

        JButton back = Theme.button("‹  Menu", false);
        back.addActionListener(e -> app.showSetup());
        nextButton.setFont(Theme.label(18f));
        nextButton.addActionListener(e -> generateNextRound());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.setOpaque(false);
        buttons.add(back);
        buttons.add(nextButton);
        footer.add(buttons, BorderLayout.EAST);
        return footer;
    }

    JTabbedPane tabs() { return tabs; }

    // =================================================================== actions

    /** Button handler. On any exception the tournament is unchanged, so we only show the dialog. */
    void generateNextRound() {
        try {
            controller.generateNextRound();
            tabs.setSelectedIndex(0);
        } catch (PersistenceException e) {
            databaseFailed(e);
        } catch (RuntimeException e) {
            Dialogs.showError(this, e);  // IncompleteRound / DuplicatePairing / IllegalState
        }
        refresh();
    }

    /** Dropdown handler: records a result, then redraws standings + rounds. */
    void recordResult(Match match, ArbiterController.Result result) {
        try {
            controller.recordResult(match, result);
        } catch (PersistenceException e) {
            databaseFailed(e);
        } catch (RuntimeException e) {
            Dialogs.showError(this, e);
        }
        refresh();
        Participant champion = controller.winner();
        if (champion != null) {
            Dialogs.info(this, "Champion", champion.getName() + " wins " + controller.getTournament().getName()
                    + " with " + Theme.num(controller.getTournament().pointsOf(champion)) + " points.");
        }
    }

    /** The change is already in memory: keep playing, but stop saving. */
    private void databaseFailed(PersistenceException e) {
        Dialogs.showError(this, e);
        controller.goOffline();
    }

    // =================================================================== refresh

    /** Redraws the whole screen from the Tournament object. */
    public void refresh() {
        Tournament t = controller.getTournament();
        if (t == null) return;
        Round current = controller.currentRound();
        Participant champion = controller.winner();
        int total = totalRounds(t);

        // header
        formatLabel.setText(ArbiterController.formatName(t.getFormat()).toUpperCase()
                + "   ·   " + tieBreakText(t));
        nameLabel.setText(champion == null ? t.getName().toUpperCase() : champion.getName().toUpperCase() + " WINS");
        nameLabel.setForeground(champion == null ? Theme.WHITE : Theme.GOLD);
        String round = t.roundCount() == 0 ? "NOT STARTED" : "ROUND " + t.roundCount() + " OF " + total;
        String saved = controller.isOnline() ? "SAVED TO MYSQL  #" + controller.getTournamentDbId() : "OFFLINE — NOT SAVED";
        infoLabel.setText(round + "   ·   " + t.getParticipants().size() + " PLAYERS   ·   SEEDS LOCKED   ·   " + saved);
        progress.update(total, t.roundCount(), current != null && current.isComplete());

        // standings
        standingsModel.reload();
        boolean useSb = useSonnebornBerger(t);
        tieBreakNote.setText("Points first, then " + tieBreakText(t).toLowerCase() + ".  SD = seed, "
                + (useSb ? "SB = Sonneborn-Berger." : "BUCH = Buchholz."));

        // current round + history
        buildCurrentRound(current);
        buildHistory(t);

        // footer
        if (champion != null) {
            statusLabel.setText("FINISHED  ·  CHAMPION: " + champion.getName().toUpperCase());
            nextButton.setText("TOURNAMENT FINISHED");
            nextButton.setEnabled(false);
        } else if (current == null) {
            statusLabel.setText("Players are seeded and locked. Pair round 1 when ready.");
            nextButton.setText("GENERATE ROUND 1  ›");
            nextButton.setEnabled(true);
        } else {
            long open = current.getMatches().stream().filter(m -> !m.isCompleted()).count();
            statusLabel.setText(open == 0 ? "ROUND " + current.getNumber() + " COMPLETE"
                    : open + " RESULT" + (open == 1 ? "" : "S") + " STILL OPEN IN ROUND " + current.getNumber());
            nextButton.setText("GENERATE NEXT ROUND  ›");
            nextButton.setEnabled(true);
        }
        revalidate();
        repaint();
    }

    private int totalRounds(Tournament t) {
        int n = t.getParticipants().size();
        if (t.getFormat() instanceof SwissFormat s) return s.getTotalRounds();
        if (t.getFormat() instanceof RoundRobinFormat) return n % 2 == 0 ? n - 1 : n;
        int rounds = 0;
        for (int size = 1; size < n; size *= 2) rounds++; // knockout: log2(n), rounded up
        return rounds;
    }

    private String tieBreakText(Tournament t) {
        if (t.getTieBreakers().isEmpty()) return "NO TIE-BREAKERS";
        return t.getTieBreakers().stream().map(this::tieBreakName).collect(Collectors.joining(" › "));
    }

    private String tieBreakName(TieBreaker tb) {
        if (tb instanceof BuchholzTieBreaker) return "BUCHHOLZ";
        if (tb instanceof SonnebornBergerTieBreaker) return "SONNEBORN-BERGER";
        if (tb instanceof HeadToHeadTieBreaker) return "HEAD-TO-HEAD";
        return "POINTS DIFF";
    }

    private boolean useSonnebornBerger(Tournament t) {
        return t.getFormat() instanceof RoundRobinFormat
                || t.getTieBreakers().stream().anyMatch(tb -> tb instanceof SonnebornBergerTieBreaker);
    }

    // ----------------------------------------------------------- current round

    private void buildCurrentRound(Round round) {
        matchList.removeAll();
        if (round == null) {
            roundTitle.setText("NO ROUND YET");
            roundHint.setText("Press “Generate round 1” below.");
        } else {
            roundTitle.setText("ROUND " + round.getNumber() + " PAIRINGS");
            roundHint.setText("Pick a result. Once entered, a result is locked.");
            int board = 1;
            for (Match m : round.getMatches()) {
                matchList.add(new MatchRow(board++, m));
                matchList.add(Box.createVerticalStrut(8));
            }
        }
        matchList.add(Box.createVerticalGlue());
    }

    /** One pairing: board number, both players, and the result dropdown (or a BYE badge). */
    private class MatchRow extends JPanel {
        MatchRow(int board, Match m) {
            super(new GridBagLayout());
            setBackground(Theme.WHITE);
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(1, m.isCompleted() ? 1 : 5, 1, 1,
                            m.isCompleted() ? Theme.LINE : Theme.RED),
                    new EmptyBorder(10, 14, 10, 14)));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 74));
            setAlignmentX(LEFT_ALIGNMENT);

            GridBagConstraints c = new GridBagConstraints();
            c.gridy = 0;
            c.anchor = GridBagConstraints.WEST;
            c.insets = new Insets(0, 0, 0, 14);

            JPanel boardBox = new JPanel(new BorderLayout());
            boardBox.setOpaque(false);
            boardBox.add(Theme.text("BOARD", Theme.label(11f), Theme.MUTED), BorderLayout.NORTH);
            boardBox.add(Theme.text(String.format("%02d", board), Theme.title(34f), Theme.BLACK), BorderLayout.CENTER);
            c.gridx = 0;
            add(boardBox, c);

            if (m.isBye()) {
                c.gridx = 1; c.weightx = 1;
                add(player(m.getFirst(), null, SwingConstants.LEFT), c);
                c.gridx = 2; c.weightx = 0;
                add(Theme.badge("BYE", Theme.RED, Theme.WHITE), c);
                c.gridx = 3; c.insets = new Insets(0, 0, 0, 0);
                add(Theme.text("free point  +" + Theme.num(tournament.model.Scoring.WIN), Theme.label(14f), Theme.MUTED), c);
                return;
            }

            c.gridx = 1; c.weightx = 1; c.fill = GridBagConstraints.HORIZONTAL;
            add(player(m.getFirst(), m, SwingConstants.RIGHT), c);
            c.gridx = 2; c.weightx = 0; c.fill = GridBagConstraints.NONE;
            add(Theme.text("VS", Theme.title(24f), Theme.RED), c);
            c.gridx = 3; c.weightx = 1; c.fill = GridBagConstraints.HORIZONTAL;
            add(player(m.getSecond(), m, SwingConstants.LEFT), c);
            c.gridx = 4; c.weightx = 0; c.fill = GridBagConstraints.NONE; c.insets = new Insets(0, 0, 0, 0);
            add(resultBox(m), c);
        }

        /** Name + "seed 1 · 1850", red with a WIN badge if this player won. */
        private JComponent player(Participant p, Match m, int align) {
            boolean done = m != null && m.isCompleted();
            double score = done ? m.scoreFor(p) : -1;
            boolean won = score == tournament.model.Scoring.WIN;
            boolean drew = score == tournament.model.Scoring.DRAW;

            JLabel name = Theme.text(p.getName(), Theme.body(18f),
                    won ? Theme.RED : (done && !drew ? Theme.MUTED : Theme.BLACK));
            JLabel meta = Theme.text("SEED " + p.getSeed() + "  ·  " + p.getRating(), Theme.label(12f), Theme.MUTED);
            name.setHorizontalAlignment(align);
            meta.setHorizontalAlignment(align);
            name.setBorder(new EmptyBorder(0, 2, 0, 4));
            meta.setBorder(new EmptyBorder(0, 2, 0, 4));

            JPanel text = new JPanel(new GridLayout(2, 1));
            text.setOpaque(false);
            text.add(name);
            text.add(meta);

            JPanel box = new JPanel(new FlowLayout(align == SwingConstants.RIGHT ? FlowLayout.RIGHT : FlowLayout.LEFT, 8, 0));
            box.setOpaque(false);
            JLabel badge = won ? Theme.badge("WIN", Theme.RED, Theme.WHITE)
                    : drew ? Theme.badge("½", Theme.BLACK, Theme.WHITE) : null;
            if (align == SwingConstants.RIGHT && badge != null) box.add(badge);
            box.add(text);
            if (align == SwingConstants.LEFT && badge != null) box.add(badge);
            return box;
        }

        private JComponent resultBox(Match m) {
            if (m.isCompleted()) {
                String score = Theme.num(m.scoreFor(m.getFirst())).replace("0.5", "½")
                        + " – " + Theme.num(m.scoreFor(m.getSecond())).replace("0.5", "½");
                JPanel locked = new JPanel(new BorderLayout());
                locked.setOpaque(false);
                locked.setPreferredSize(new Dimension(190, 44));
                locked.add(Theme.text("RESULT LOCKED", Theme.label(11f), Theme.MUTED), BorderLayout.NORTH);
                locked.add(Theme.text(score, Theme.title(28f), Theme.BLACK), BorderLayout.CENTER);
                locked.setToolTipText("A recorded result cannot be changed");
                return locked;
            }
            return resultCombo(m);
        }

        private JComboBox<String> resultCombo(Match m) {
            boolean knockout = controller.getTournament().getFormat() instanceof KnockoutFormat;
            List<String> options = new ArrayList<>();
            options.add("— enter result —");
            options.add(m.getFirst().getName() + " wins");
            if (!knockout) options.add("Draw");   // knockout games need a winner
            options.add(m.getSecond().getName() + " wins");

            JComboBox<String> box = Theme.field(new JComboBox<>(options.toArray(new String[0])));
            box.setPreferredSize(new Dimension(190, 36));
            {
                box.addActionListener(e -> {
                    int i = box.getSelectedIndex();
                    if (i <= 0) return;
                    ArbiterController.Result r = i == 1 ? ArbiterController.Result.FIRST_WINS
                            : i == options.size() - 1 ? ArbiterController.Result.SECOND_WINS
                            : ArbiterController.Result.DRAW;
                    // let the dropdown close before the screen is rebuilt
                    SwingUtilities.invokeLater(() -> recordResult(m, r));
                });
            }
            return box;
        }
    }

    // ----------------------------------------------------------- history

    private void buildHistory(Tournament t) {
        int keep = historyTabs.getSelectedIndex();
        historyTabs.removeAll();
        for (Round r : t.getRounds()) {
            historyTabs.addTab("ROUND " + r.getNumber() + (r.isComplete() ? "" : " •"), roundTable(r));
        }
        if (historyTabs.getTabCount() == 0) {
            JLabel empty = Theme.text("Rounds appear here once they are paired.", Theme.body(15f), Theme.MUTED);
            empty.setBorder(new EmptyBorder(20, 4, 0, 0));
            empty.setVerticalAlignment(SwingConstants.TOP);
            historyTabs.addTab("—", empty);
        } else {
            historyTabs.setSelectedIndex(keep >= 0 && keep < historyTabs.getTabCount() - 1
                    ? keep : historyTabs.getTabCount() - 1);
        }
    }

    private JComponent roundTable(Round r) {
        String[] cols = {"Board", "Player 1", "Result", "Player 2"};
        Object[][] rows = new Object[r.getMatches().size()][];
        int i = 0;
        for (Match m : r.getMatches()) {
            String result;
            if (m.isBye()) result = "BYE";
            else if (!m.isCompleted()) result = "pending";
            else result = Theme.num(m.scoreFor(m.getFirst())).replace("0.5", "½")
                    + "  –  " + Theme.num(m.scoreFor(m.getSecond())).replace("0.5", "½");
            rows[i] = new Object[] {i + 1, m.getFirst().getName(), result,
                    m.isBye() ? "—" : m.getSecond().getName()};
            i++;
        }
        JTable table = new JTable(rows, cols) {
            @Override public boolean isCellEditable(int row, int col) { return false; }
        };
        Theme.styleTable(table);
        table.setRowSelectionAllowed(false);
        table.getColumnModel().getColumn(0).setMaxWidth(70);
        table.getColumnModel().getColumn(2).setMaxWidth(120);
        DefaultTableCellRenderer center = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean s, boolean f, int row, int col) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, false, false, row, col);
                l.setHorizontalAlignment(col == 1 || col == 3 ? LEFT : CENTER);
                l.setBorder(new EmptyBorder(0, 10, 0, 10));
                boolean bye = "BYE".equals(t.getValueAt(row, 2));
                l.setFont(col == 2 ? Theme.label(15f) : Theme.body(14f));
                l.setForeground(col == 2 && bye ? Theme.RED : Theme.BLACK);
                return l;
            }
        };
        table.setDefaultRenderer(Object.class, center);
        JScrollPane sp = Theme.scroll(table);
        sp.setBorder(new EmptyBorder(10, 0, 0, 0));
        sp.setBackground(Theme.PAPER);
        return sp;
    }

    // =================================================================== standings

    /** Table model that reads straight from tournament.standings() (the chained comparator). */
    private class StandingsModel extends AbstractTableModel {
        private final String[] cols = {"Pos", "Player", "Sd", "Rtg", "Pts", "W-D-L", "Buch", "Diff", "Status"};
        private List<Participant> rows = new ArrayList<>();
        private boolean showSb;

        void reload() {
            Tournament t = controller.getTournament();
            boolean nextSb = useSonnebornBerger(t);
            rows = t.standings();
            if (nextSb != showSb) {
                showSb = nextSb;
                cols[6] = showSb ? "SB" : "Buch";
                standingsTable.getColumnModel().getColumn(6).setHeaderValue(cols[6]);
                standingsTable.getTableHeader().repaint();
            }
            fireTableDataChanged();
        }

        Participant at(int row) { return rows.get(row); }

        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return cols.length; }
        @Override public String getColumnName(int c) { return cols[c]; }

        @Override
        public Object getValueAt(int row, int col) {
            Tournament t = controller.getTournament();
            Participant p = rows.get(row);
            switch (col) {
                case 0: return row + 1;
                case 1: return p.getName();
                case 2: return p.getSeed();
                case 3: return p.getRating();
                case 4: return Theme.num(t.pointsOf(p));
                case 5: return controller.record(p);
                case 6: return Theme.num(showSb ? controller.sonnebornBerger(p) : controller.buchholz(p));
                case 7: double d = controller.pointsDiff(p); return (d > 0 ? "+" : "") + Theme.num(d);
                default: return status(p);
            }
        }

        /** WINNER when finished, OUT in knockout, BYE if sitting out this round. */
        String status(Participant p) {
            Tournament t = controller.getTournament();
            if (p.equals(controller.winner())) return "WINNER";
            if (t.getFormat() instanceof KnockoutFormat && t.hasLost(p)) return "OUT";
            Round r = controller.currentRound();
            if (r != null && r.getMatches().stream().anyMatch(m -> m.isBye() && m.getFirst().equals(p))) return "BYE";
            return "";
        }
    }

    /** Leader row in black, points in bold, status as a coloured badge. */
    private class StandingsRenderer implements TableCellRenderer {
        private final DefaultTableCellRenderer plain = new DefaultTableCellRenderer();

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean sel, boolean focus, int row, int col) {
            Tournament t = controller.getTournament();
            Participant p = standingsModel.at(row);
            boolean leader = row == 0 && t.roundCount() > 0;
            boolean out = "OUT".equals(standingsModel.status(p));
            Color bg = leader ? Theme.BLACK : Theme.WHITE;
            Color fg = leader ? Theme.WHITE : (out ? new Color(0xA8A29A) : Theme.BLACK);

            if (col == 8) {
                JPanel cell = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 6));
                cell.setBackground(bg);
                String s = String.valueOf(value);
                if (s.equals("WINNER")) cell.add(Theme.badge("WINNER", Theme.GOLD, Theme.BLACK));
                else if (s.equals("BYE")) cell.add(Theme.badge("BYE", Theme.RED, Theme.WHITE));
                else if (s.equals("OUT")) cell.add(Theme.badge("OUT", new Color(0xE4E0DA), Theme.MUTED));
                return cell;
            }

            JLabel l = (JLabel) plain.getTableCellRendererComponent(table, value, false, false, row, col);
            l.setBackground(bg);
            l.setForeground(fg);
            l.setBorder(new EmptyBorder(0, 10, 0, 6));
            l.setHorizontalAlignment(col == 1 ? SwingConstants.LEFT : SwingConstants.CENTER);
            if (col == 0) {
                l.setFont(Theme.title(22f));
                if (!leader) l.setForeground(row < 3 && t.roundCount() > 0 ? Theme.RED : Theme.BLACK);
            } else if (col == 4) {
                l.setFont(Theme.title(22f));
            } else if (col == 1) {
                l.setFont(Theme.body(15f));
            } else {
                l.setFont(Theme.label(14f));
            }
            return l;
        }
    }

    // =================================================================== progress bar

    /** Row of segments: red = completed round, outlined = current, grey = still to come. */
    private static class RoundProgress extends JComponent {
        private int total;
        private int paired;
        private boolean currentDone;

        RoundProgress() {
            setPreferredSize(new Dimension(520, 14));
            setMaximumSize(new Dimension(520, 14));
        }

        void update(int total, int paired, boolean currentDone) {
            this.total = Math.max(total, paired);
            this.paired = paired;
            this.currentDone = currentDone;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (total == 0) return;
            Graphics2D g2 = (Graphics2D) g;
            int gap = 6;
            int w = (getWidth() - gap * (total - 1)) / total;
            for (int i = 0; i < total; i++) {
                int x = i * (w + gap);
                boolean done = i < paired - 1 || (i == paired - 1 && currentDone);
                boolean live = i == paired - 1 && !currentDone;
                if (done) {
                    g2.setColor(Theme.RED);
                    g2.fillRect(x, 3, w, 8);
                } else if (live) {
                    g2.setColor(Theme.WHITE);
                    g2.fillRect(x, 3, w, 8);
                } else {
                    g2.setColor(new Color(255, 255, 255, 50));
                    g2.fillRect(x, 3, w, 8);
                }
            }
        }
    }
}
