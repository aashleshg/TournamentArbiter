package tournament.ui;

import tournament.db.DatabaseConnection;
import tournament.model.Match;
import tournament.model.Participant;
import tournament.model.Round;
import tournament.model.Tournament;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

/**
 * Part 3 checkpoint: drives the real Swing screens end to end.
 *   1. invalid setup (duplicate name) is refused with a dialog
 *   2. 9-player Swiss (odd count -> a bye every round) with draws so ties appear
 *   3. "generate next round" too early -> IncompleteRoundException dialog, nothing changes
 *   4. every result is checked against MySQL, then the tournament is reopened from MySQL
 *   5. 4-player Swiss with 4 rounds -> DuplicatePairingException dialog in round 4
 *   6. 5-player knockout: no Draw option, byes, OUT badges, single winner
 * Run:  java -cp ... tournament.ui.UiCheckpoint [screenshot-folder]
 */
public class UiCheckpoint {

    private static final List<String> dialogs = new ArrayList<>();
    private static ArbiterApp app;
    private static File shots;
    private static int failures;

    public static void main(String[] args) throws Exception {
        shots = args.length > 0 ? new File(args[0]) : null;
        if (shots != null) shots.mkdirs();
        Dialogs.testHook = (title, msg) -> dialogs.add(title + ": " + msg.replace('\n', ' '));

        onEdt(() -> {
            Theme.load();
            app = new ArbiterApp();
            app.frame().setSize(1366, 860);
            app.start();
        });
        ArbiterController c = app.controller();
        check(c.isOnline(), "MySQL reachable");
        List<Integer> created = new ArrayList<>();

        // ---------------------------------------------------------- 1. bad setup
        onEdt(() -> {
            app.setup.loadSample();
            app.setup.players.setValueAt("bella kim", 4, 0);   // same as "Bella Kim"
            app.setup.startTournament();
        });
        check(lastDialog().startsWith("Check your input"), "duplicate name refused: " + lastDialog());
        check(c.getTournament() == null, "no tournament created after invalid setup");

        // ---------------------------------------------------------- 2. 9-player Swiss
        onEdt(() -> {
            app.setup.loadSample();
            app.setup.nameField.setText("College Open 2026");
            app.setup.formatBox.setSelectedItem("Swiss");
            app.setup.roundsSpinner.setValue(4);
        });
        shot("01-setup");
        onEdt(() -> app.setup.startTournament());
        Tournament t = c.getTournament();
        created.add(c.getTournamentDbId());
        check(t != null && t.isStarted(), "Swiss tournament started");
        check(t.getParticipants().stream().allMatch(Participant::isLocked), "all seeds locked");
        check(t.getParticipants().get(0).getName().equals("Arjun Rao") && t.getParticipants().get(0).getSeed() == 1,
                "highest rating gets seed 1");
        shot("02-before-round-1");

        onEdt(() -> app.tournament.generateNextRound());
        check(t.roundCount() == 1, "round 1 paired");
        check(t.getRounds().get(0).getMatches().stream().filter(Match::isBye).count() == 1, "9 players -> exactly 1 bye");

        // 3. too early
        int before = dialogs.size();
        onEdt(() -> app.tournament.generateNextRound());
        check(dialogs.size() == before + 1 && lastDialog().startsWith("Round not finished"),
                "IncompleteRoundException shown: " + lastDialog());
        check(t.roundCount() == 1, "round count unchanged after refused action");
        if (shots != null) dialogShot("03-dialog-incomplete-round", lastDialog());

        // Round 1 results entered through the real dropdowns: board 1 draw, rest first player wins
        enterThroughDropdowns(new int[] {2, 1, 1, 1});
        shot("04-round-1-results");

        // Rounds 2..4 through the same handler the dropdowns call; mix of wins and draws
        ArbiterController.Result[] pattern = {
                ArbiterController.Result.FIRST_WINS, ArbiterController.Result.DRAW,
                ArbiterController.Result.SECOND_WINS, ArbiterController.Result.FIRST_WINS};
        for (int r = 2; r <= 4; r++) {
            onEdt(() -> app.tournament.generateNextRound());
            check(t.roundCount() == r, "round " + r + " paired");
            Round round = c.currentRound();
            int i = r;
            for (Match m : round.getMatches()) {
                if (m.isBye()) continue;
                ArbiterController.Result res = pattern[i++ % pattern.length];
                onEdt(() -> app.tournament.recordResult(m, res));
            }
            if (r == 3) shot("05-round-3-standings");
        }
        check(c.isFinished(), "Swiss finished after 4 rounds");
        Participant champ = c.winner();
        check(champ != null && champ.equals(t.standings().get(0)), "winner = top of standings: " + champ);
        check(lastDialog().startsWith("Champion"), "champion announced");
        check(byes(t) == 4, "4 different byes in 4 rounds: " + byes(t));
        check(hasTie(t), "at least two players tied on points (tie-breakers used)");
        shot("06-swiss-finished");
        onEdt(() -> app.tournament.tabs().setSelectedIndex(1));
        shot("07-round-history");
        onEdt(() -> app.tournament.tabs().setSelectedIndex(0));

        // 4. compare with MySQL
        verifyDatabase(c, t);

        // reopen from MySQL into a fresh Tournament
        int swissId = c.getTournamentDbId();
        List<String> expected = summary(t);
        onEdt(() -> app.showSetup());
        onEdt(() -> { app.setup.refresh(); app.setup.selectSaved(swissId); });
        shot("08-saved-list");
        onEdt(() -> app.setup.openSelected());
        Tournament reloaded = c.getTournament();
        check(reloaded != t, "reloaded into a new object");
        check(summary(reloaded).equals(expected), "reloaded standings identical");
        check(c.isFinished() && c.winner().getName().equals(champ.getName()), "reloaded winner identical");

        // ---------------------------------------------------------- 5. rematch blocked
        onEdt(() -> {
            app.showSetup();
            app.setup.nameField.setText("Rematch Test");
            app.setup.players.setRowCount(0);
            for (String n : new String[] {"Ana", "Ben", "Cid", "Dee"}) app.setup.players.addRow(new Object[] {n, 1500});
            app.setup.formatBox.setSelectedItem("Swiss");
            app.setup.roundsSpinner.setValue(4);
            app.setup.startTournament();
        });
        Tournament small = c.getTournament();
        created.add(c.getTournamentDbId());
        for (int r = 1; r <= 3; r++) {
            onEdt(() -> app.tournament.generateNextRound());
            for (Match m : c.currentRound().getMatches()) {
                onEdt(() -> app.tournament.recordResult(m, ArbiterController.Result.FIRST_WINS));
            }
        }
        before = dialogs.size();
        onEdt(() -> app.tournament.generateNextRound());
        check(dialogs.size() == before + 1 && lastDialog().startsWith("Rematch blocked"),
                "DuplicatePairingException shown: " + lastDialog());
        check(small.roundCount() == 3, "no round 4 added after the refusal");
        if (shots != null) dialogShot("09-dialog-rematch", lastDialog());

        // ---------------------------------------------------------- 6. knockout
        onEdt(() -> {
            app.showSetup();
            app.setup.nameField.setText("Sudden Death Cup");
            app.setup.loadSample();
            app.setup.players.setRowCount(5);
            app.setup.formatBox.setSelectedItem("Knockout");
            app.setup.startTournament();
        });
        Tournament ko = c.getTournament();
        created.add(c.getTournamentDbId());
        onEdt(() -> app.tournament.generateNextRound());
        List<JComboBox<?>> boxes = new ArrayList<>();
        onEdt(() -> collect(app.tournament, boxes));
        check(!boxes.isEmpty() && boxes.stream().noneMatch(b -> hasItem(b, "Draw")), "knockout dropdowns have no Draw");
        check(c.currentRound().getMatches().get(0).isBye(), "top seed gets the knockout bye");
        enterThroughDropdowns(new int[] {2, 1});   // board 2 upset: lower seed wins
        shot("10-knockout-round-1");
        while (!c.isFinished()) {
            onEdt(() -> app.tournament.generateNextRound());
            for (Match m : c.currentRound().getMatches()) {
                if (!m.isBye()) onEdt(() -> app.tournament.recordResult(m, ArbiterController.Result.FIRST_WINS));
            }
        }
        long alive = ko.getParticipants().stream().filter(p -> !ko.hasLost(p)).count();
        check(alive == 1 && c.winner() != null, "knockout ends with one winner: " + c.winner());
        shot("11-knockout-finished");

        // database status of the finished tournaments
        check("COMPLETED".equals(status(swissId)), "Swiss marked COMPLETED in MySQL");
        check("COMPLETED".equals(status(c.getTournamentDbId())), "Knockout marked COMPLETED in MySQL");

        // keep the Swiss demo tournament, remove the two test ones
        for (int id : created.subList(1, created.size())) c.delete(id);

        System.out.println();
        dialogs.forEach(d -> System.out.println("  dialog  " + d));
        System.out.println(failures == 0 ? "\nALL UI CHECKPOINTS PASSED" : "\n" + failures + " CHECK(S) FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    // ------------------------------------------------------------------ helpers

    /** Selects the given dropdown index on each open board, like a user would. */
    private static void enterThroughDropdowns(int[] choices) throws Exception {
        for (int choice : choices) {
            List<JComboBox<?>> boxes = new ArrayList<>();
            onEdt(() -> collect(app.tournament, boxes));
            JComboBox<?> open = boxes.stream().filter(Component::isEnabled).findFirst().orElse(null);
            if (open == null) return;
            onEdt(() -> open.setSelectedIndex(Math.min(choice, open.getItemCount() - 1)));
            onEdt(() -> { });   // let the invokeLater inside the listener run
        }
    }

    private static void collect(Container c, List<JComboBox<?>> out) {
        for (Component k : c.getComponents()) {
            if (k instanceof JComboBox<?> b && k.isShowing()) out.add(b);
            else if (k instanceof Container ch) collect(ch, out);
        }
    }

    private static boolean hasItem(JComboBox<?> b, String s) {
        for (int i = 0; i < b.getItemCount(); i++) if (s.equals(b.getItemAt(i))) return true;
        return false;
    }

    private static void verifyDatabase(ArbiterController c, Tournament t) throws Exception {
        try (Connection conn = DatabaseConnection.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                    "SELECT player_key, score, tie_break FROM participants WHERE tournament_id = ?");
            ps.setInt(1, c.getTournamentDbId());
            ResultSet rs = ps.executeQuery();
            int rows = 0;
            boolean ok = true;
            while (rs.next()) {
                rows++;
                String key = rs.getString(1);
                Participant p = t.getParticipants().stream()
                        .filter(x -> x.getId().equals(key)).findFirst().orElseThrow();
                ok &= Math.abs(rs.getDouble(2) - t.pointsOf(p)) < 1e-9;
                ok &= Math.abs(rs.getDouble(3) - c.tieBreakValue(p)) < 1e-9;
            }
            check(rows == 9 && ok, "MySQL scores + tie-breaks match the live standings");

            ps = conn.prepareStatement("SELECT COUNT(*), SUM(is_bye), SUM(result='PENDING'), SUM(result='BYE' AND player2_id IS NULL) "
                    + "FROM matches m JOIN rounds r ON m.round_id = r.id WHERE r.tournament_id = ?");
            ps.setInt(1, c.getTournamentDbId());
            ResultSet m = ps.executeQuery();
            m.next();
            check(m.getInt(1) == 20 && m.getInt(2) == 4 && m.getInt(3) == 0 && m.getInt(4) == 4,
                    "MySQL has 20 matches, 4 byes stored as player2 NULL + 'BYE', none pending");

            ps = conn.prepareStatement("SELECT COUNT(*) FROM rounds WHERE tournament_id = ? AND status = 'COMPLETED'");
            ps.setInt(1, c.getTournamentDbId());
            ResultSet r = ps.executeQuery();
            r.next();
            check(r.getInt(1) == 4, "MySQL has 4 COMPLETED rounds");
        }
    }

    private static String status(int id) throws Exception {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT status FROM tournaments WHERE id = ?")) {
            ps.setInt(1, id);
            ResultSet rs = ps.executeQuery();
            return rs.next() ? rs.getString(1) : "MISSING";
        }
    }

    private static List<String> summary(Tournament t) {
        List<String> out = new ArrayList<>();
        for (Participant p : t.standings()) out.add(p.getName() + "=" + t.pointsOf(p));
        return out;
    }

    private static long byes(Tournament t) {
        return t.getParticipants().stream().filter(t::hadBye).count();
    }

    private static boolean hasTie(Tournament t) {
        List<Participant> s = t.standings();
        for (int i = 1; i < s.size(); i++) if (t.pointsOf(s.get(i)) == t.pointsOf(s.get(i - 1))) return true;
        return false;
    }

    private static String lastDialog() {
        return dialogs.isEmpty() ? "" : dialogs.get(dialogs.size() - 1);
    }

    private static void check(boolean ok, String what) {
        System.out.println((ok ? "  PASS  " : "  FAIL  ") + what);
        if (!ok) failures++;
    }

    private static void onEdt(Runnable r) throws Exception {
        SwingUtilities.invokeAndWait(r);
    }

    /** Paints the window into a PNG at 2x, without needing a screen grab. */
    private static void shot(String name) throws Exception {
        if (shots == null) return;
        onEdt(() -> {
            JComponent root = (JComponent) app.frame().getContentPane();
            root.revalidate();
            root.validate();
            save(root, name);
        });
    }

    /** Renders what the warning dialog looks like, without opening a modal window. */
    private static void dialogShot(String name, String text) throws Exception {
        onEdt(() -> {
            String title = text.substring(0, text.indexOf(':'));
            String body = text.substring(text.indexOf(':') + 2).replace(". ", ".\n");
            JOptionPane pane = new JOptionPane(body, JOptionPane.WARNING_MESSAGE);
            JDialog d = pane.createDialog(app.frame(), title);
            d.pack();
            JComponent content = (JComponent) d.getContentPane();
            content.setSize(content.getPreferredSize());
            layoutAll(content);
            BufferedImage img = new BufferedImage(content.getWidth() * 2, content.getHeight() * 2 + 60, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            g.scale(2, 2);
            g.setColor(Theme.BLACK);
            g.fillRect(0, 0, content.getWidth(), 30);
            g.setColor(Color.WHITE);
            g.setFont(Theme.label(14f));
            g.drawString(title, 10, 20);
            g.translate(0, 30);
            content.printAll(g);
            g.dispose();
            d.dispose();
            write(img, name);
        });
    }

    private static void layoutAll(Container c) {
        c.doLayout();
        for (Component k : c.getComponents()) if (k instanceof Container ch) layoutAll(ch);
    }

    private static void save(JComponent c, String name) {
        BufferedImage img = new BufferedImage(c.getWidth() * 2, c.getHeight() * 2, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.scale(2, 2);
        c.printAll(g);
        g.dispose();
        write(img, name);
    }

    private static void write(BufferedImage img, String name) {
        try {
            ImageIO.write(img, "png", new File(shots, name + ".png"));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
