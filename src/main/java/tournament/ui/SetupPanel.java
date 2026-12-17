package tournament.ui;

import tournament.tiebreaker.BuchholzTieBreaker;
import tournament.tiebreaker.HeadToHeadTieBreaker;
import tournament.tiebreaker.PointsDiffTieBreaker;
import tournament.tiebreaker.SonnebornBergerTieBreaker;
import tournament.tiebreaker.TieBreaker;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Screen 1: create a tournament (name, format, tie-breakers, players)
 * or open / delete one saved in MySQL.
 */
public class SetupPanel extends JPanel {

    private static final String[] FORMATS = {"Swiss", "Round Robin", "Knockout"};
    private static final String[] TIE_BREAKERS = {"Buchholz", "Sonneborn-Berger", "Head-to-Head", "Points Diff", "(none)"};
    private static final String[][] SAMPLE = {
            {"Arjun Rao", "1850"}, {"Bella Kim", "1790"}, {"Chen Wei", "1790"},
            {"Diego Silva", "1720"}, {"Esha Patel", "1680"}, {"Farah Ali", "1655"},
            {"Gabe Ortiz", "1600"}, {"Hana Sato", "1580"}, {"Ivan Petrov", "1500"}};

    private final ArbiterApp app;
    private final ArbiterController controller;

    final JTextField nameField = Theme.field(new JTextField("College Open 2026"));
    final JComboBox<String> formatBox = Theme.field(new JComboBox<>(FORMATS));
    final JSpinner roundsSpinner = Theme.field(new JSpinner(new SpinnerNumberModel(4, 1, 20, 1)));
    final List<JComboBox<String>> tieBreakBoxes = new ArrayList<>();
    final DefaultTableModel players = new DefaultTableModel(new Object[] {"Player name", "Rating"}, 0) {
        @Override public Class<?> getColumnClass(int c) { return c == 1 ? Integer.class : String.class; }
    };
    private final JTable playerTable = new JTable(players);
    private final DefaultListModel<ArbiterController.SavedTournament> savedModel = new DefaultListModel<>();
    private final JList<ArbiterController.SavedTournament> savedList = new JList<>(savedModel);
    private final JLabel dbStatus = new JLabel();
    private final JLabel playerCount = Theme.caption("");

    public SetupPanel(ArbiterApp app, ArbiterController controller) {
        super(new BorderLayout());
        this.app = app;
        this.controller = controller;
        setBackground(Theme.PAPER);
        add(buildBanner(), BorderLayout.NORTH);

        JPanel columns = new JPanel(new GridBagLayout());
        columns.setOpaque(false);
        columns.setBorder(new EmptyBorder(22, 28, 22, 28));
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.BOTH;
        c.weighty = 1;
        c.insets = new Insets(0, 0, 0, 18);
        c.weightx = 0.32;
        columns.add(buildSettingsCard(), c);
        c.weightx = 0.38;
        columns.add(buildPlayersCard(), c);
        c.weightx = 0.30;
        c.insets = new Insets(0, 0, 0, 0);
        columns.add(buildSavedCard(), c);
        add(columns, BorderLayout.CENTER);

        loadSample();
    }

    // ------------------------------------------------------------- banner

    private JComponent buildBanner() {
        HeroBanner banner = new HeroBanner(new GridBagLayout(), 270, 0.55f);
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        text.add(Theme.text("TOURNAMENT BRACKET  &  SWISS-PAIRING", Theme.label(17f), Theme.RED));
        text.add(Theme.text("THE ARBITER", Theme.title(104f), Theme.WHITE));
        text.add(Theme.text("Knockout · Round Robin · Swiss.  Every pairing judged.",
                Theme.body(17f), new Color(0xCFCAC2)));
        text.add(Box.createVerticalStrut(14));
        dbStatus.setFont(Theme.label(14f));
        text.add(dbStatus);

        GridBagConstraints c = new GridBagConstraints();
        c.weightx = 1;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(0, 520, 0, 20);
        banner.add(text, c);
        return banner;
    }

    // ------------------------------------------------------------- settings

    private JComponent buildSettingsCard() {
        JPanel card = Theme.card(new BorderLayout(0, 14));
        card.add(Theme.heading("New tournament"), BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        int row = 0;

        c.gridy = row++; form.add(Theme.caption("Tournament name"), c);
        c.gridy = row++; form.add(nameField, c);
        c.gridy = row++; c.insets = new Insets(12, 0, 0, 0); form.add(Theme.caption("Format"), c);
        c.gridy = row++; c.insets = new Insets(0, 0, 0, 0); form.add(formatBox, c);
        c.gridy = row++; c.insets = new Insets(12, 0, 0, 0); form.add(Theme.caption("Swiss rounds"), c);
        c.gridy = row++; c.insets = new Insets(0, 0, 0, 0); form.add(roundsSpinner, c);
        c.gridy = row++; c.insets = new Insets(12, 0, 0, 0); form.add(Theme.caption("Tie-breakers, in order"), c);
        c.insets = new Insets(0, 0, 4, 0);
        String[] defaults = {"Buchholz", "Head-to-Head", "Points Diff"};
        for (int i = 0; i < 3; i++) {
            JComboBox<String> box = Theme.field(new JComboBox<>(TIE_BREAKERS));
            box.setSelectedItem(defaults[i]);
            tieBreakBoxes.add(box);
            JPanel line = new JPanel(new BorderLayout(8, 0));
            line.setOpaque(false);
            line.add(Theme.text((i + 1) + ".", Theme.title(22f), Theme.RED), BorderLayout.WEST);
            line.add(box, BorderLayout.CENTER);
            c.gridy = row++;
            form.add(line, c);
        }
        c.gridy = row++; c.weighty = 1; form.add(Box.createVerticalGlue(), c);

        JLabel rule = Theme.text("<html>Win " + Theme.num(tournament.model.Scoring.WIN) + " · Draw "
                + Theme.num(tournament.model.Scoring.DRAW) + " · Bye " + Theme.num(tournament.model.Scoring.WIN)
                + "<br>Seeds follow rating and lock at the start.</html>", Theme.body(13f), Theme.MUTED);
        c.gridy = row; c.weighty = 0; form.add(rule, c);

        formatBox.addActionListener(e -> {
            String fmt = (String) formatBox.getSelectedItem();
            roundsSpinner.setEnabled("Swiss".equals(fmt));
            if ("Round Robin".equals(fmt)) {
                tieBreakBoxes.get(0).setSelectedItem("Sonneborn-Berger");
            } else if ("Swiss".equals(fmt)) {
                tieBreakBoxes.get(0).setSelectedItem("Buchholz");
            }
        });
        card.add(form, BorderLayout.CENTER);
        return card;
    }

    // ------------------------------------------------------------- players

    private JComponent buildPlayersCard() {
        JPanel card = Theme.card(new BorderLayout(0, 12));
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(Theme.heading("Players"), BorderLayout.WEST);
        top.add(playerCount, BorderLayout.EAST);
        card.add(top, BorderLayout.NORTH);

        Theme.styleTable(playerTable);
        playerTable.getColumnModel().getColumn(1).setMaxWidth(90);
        playerTable.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        players.addTableModelListener(e -> playerCount.setText(players.getRowCount() + " ENTERED"));
        card.add(Theme.scroll(playerTable), BorderLayout.CENTER);

        JButton add = Theme.button("+ Add", false);
        JButton remove = Theme.button("Remove", false);
        JButton sample = Theme.button("Sample 9", false);
        add.addActionListener(e -> {
            players.addRow(new Object[] {"", 1500});
            int r = players.getRowCount() - 1;
            playerTable.editCellAt(r, 0);
            playerTable.changeSelection(r, 0, false, false);
            playerTable.getEditorComponent().requestFocusInWindow();
        });
        remove.addActionListener(e -> {
            int r = playerTable.getSelectedRow();
            if (r >= 0) players.removeRow(r);
        });
        sample.addActionListener(e -> loadSample());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        buttons.setOpaque(false);
        buttons.add(add);
        buttons.add(Box.createHorizontalStrut(8));
        buttons.add(remove);
        buttons.add(Box.createHorizontalStrut(8));
        buttons.add(sample);

        JButton start = Theme.button("Start tournament  ›", true);
        start.setFont(Theme.label(18f));
        start.addActionListener(e -> startTournament());

        JPanel bottom = new JPanel(new BorderLayout(0, 12));
        bottom.setOpaque(false);
        bottom.add(buttons, BorderLayout.NORTH);
        bottom.add(start, BorderLayout.SOUTH);
        card.add(bottom, BorderLayout.SOUTH);
        return card;
    }

    void loadSample() {
        if (playerTable.isEditing()) playerTable.getCellEditor().cancelCellEditing();
        players.setRowCount(0);
        for (String[] p : SAMPLE) players.addRow(new Object[] {p[0], Integer.parseInt(p[1])});
    }

    // ------------------------------------------------------------- saved

    private JComponent buildSavedCard() {
        JPanel card = Theme.card(new BorderLayout(0, 12));
        card.add(Theme.heading("Saved in MySQL"), BorderLayout.NORTH);

        savedList.setFont(Theme.body(14f));
        savedList.setFixedCellHeight(34);
        savedList.setSelectionBackground(Theme.BLACK);
        savedList.setSelectionForeground(Theme.WHITE);
        savedList.setBorder(new EmptyBorder(2, 6, 2, 6));
        card.add(Theme.scroll(savedList), BorderLayout.CENTER);

        JButton open = Theme.button("Open", true);
        JButton delete = Theme.button("Delete", false);
        open.addActionListener(e -> openSelected());
        delete.addActionListener(e -> deleteSelected());
        JPanel buttons = new JPanel(new GridLayout(1, 2, 8, 0));
        buttons.setOpaque(false);
        buttons.add(open);
        buttons.add(delete);
        card.add(buttons, BorderLayout.SOUTH);
        return card;
    }

    /** Called every time this screen is shown. */
    public void refresh() {
        if (controller.isOnline()) {
            dbStatus.setText("MYSQL CONNECTED  ·  TOURNAMENT_ARBITER");
            dbStatus.setForeground(new Color(0x7BD88F));
            savedModel.clear();
            try {
                controller.listSaved().forEach(savedModel::addElement);
            } catch (RuntimeException e) {
                Dialogs.showError(this, e);
            }
        } else {
            dbStatus.setText("OFFLINE  ·  RESULTS WILL NOT BE SAVED");
            dbStatus.setForeground(new Color(0xFFB4A8));
            savedModel.clear();
        }
    }

    // ------------------------------------------------------------- actions

    /** Reads the form, asks the controller to create + start, then shows the tournament screen. */
    void startTournament() {
        if (playerTable.isEditing()) playerTable.getCellEditor().stopCellEditing();
        List<String> names = new ArrayList<>();
        List<Integer> ratings = new ArrayList<>();
        for (int r = 0; r < players.getRowCount(); r++) {
            Object n = players.getValueAt(r, 0);
            Object rating = players.getValueAt(r, 1);
            names.add(n == null ? "" : n.toString());
            ratings.add(rating instanceof Integer i ? i : 1500);
        }
        try {
            controller.createTournament(nameField.getText(), (String) formatBox.getSelectedItem(),
                    (Integer) roundsSpinner.getValue(), chosenTieBreakers(), names, ratings);
            app.showTournament();
        } catch (tournament.db.PersistenceException e) {
            Dialogs.showError(this, e);
            controller.goOffline();      // the tournament exists in memory; keep playing without saving
            app.showTournament();
        } catch (RuntimeException e) {
            Dialogs.showError(this, e);  // nothing was created, stay on this screen
        }
    }

    private List<TieBreaker> chosenTieBreakers() {
        List<TieBreaker> list = new ArrayList<>();
        List<String> used = new ArrayList<>();
        for (JComboBox<String> box : tieBreakBoxes) {
            String s = (String) box.getSelectedItem();
            if (s == null || s.startsWith("(") || used.contains(s)) continue;
            used.add(s);
            switch (s) {
                case "Buchholz" -> list.add(new BuchholzTieBreaker());
                case "Sonneborn-Berger" -> list.add(new SonnebornBergerTieBreaker());
                case "Head-to-Head" -> list.add(new HeadToHeadTieBreaker());
                case "Points Diff" -> list.add(new PointsDiffTieBreaker());
            }
        }
        return list;
    }

    void openSelected() {
        ArbiterController.SavedTournament s = savedList.getSelectedValue();
        if (s == null) {
            Dialogs.info(this, "Pick a tournament", "Select a saved tournament in the list first.");
            return;
        }
        try {
            controller.open(s.id());
            app.showTournament();
        } catch (RuntimeException e) {
            Dialogs.showError(this, e);
        }
    }

    private void deleteSelected() {
        ArbiterController.SavedTournament s = savedList.getSelectedValue();
        if (s == null) return;
        if (!Dialogs.confirm(this, "Delete tournament", "Delete \"" + s.name() + "\" and all its rounds?")) return;
        try {
            controller.delete(s.id());
        } catch (RuntimeException e) {
            Dialogs.showError(this, e);
        }
        refresh();
    }

    void selectSaved(int id) {
        for (int i = 0; i < savedModel.size(); i++) {
            if (savedModel.get(i).id() == id) savedList.setSelectedIndex(i);
        }
    }
}
