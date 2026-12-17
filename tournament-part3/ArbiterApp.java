package tournament.ui;

import javax.swing.*;
import java.awt.*;

/**
 * Entry point of the desktop app: one JFrame with two screens swapped by a CardLayout.
 *   SETUP      -> create a tournament or open a saved one
 *   TOURNAMENT -> standings, pairings with result dropdowns, round history
 */
public class ArbiterApp {

    private final JFrame frame = new JFrame("The Arbiter — Tournament Bracket & Swiss-Pairing");
    private final CardLayout cards = new CardLayout();
    private final JPanel root = new JPanel(cards);
    private final ArbiterController controller = new ArbiterController();
    final SetupPanel setup;
    final TournamentPanel tournament;

    public ArbiterApp() {
        setup = new SetupPanel(this, controller);
        tournament = new TournamentPanel(this, controller);
        root.add(setup, "SETUP");
        root.add(tournament, "TOURNAMENT");

        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setContentPane(root);
        frame.setMinimumSize(new Dimension(1200, 760));
        frame.setSize(1366, 860);
        frame.setLocationRelativeTo(null);
    }

    /** Checks MySQL once at start-up. Without it the app still works, it just does not save. */
    void start() {
        String problem = controller.connect();
        showSetup();
        frame.setVisible(true);
        if (problem != null) {
            Dialogs.info(frame, "Running offline",
                    "Could not reach MySQL:\n" + problem
                            + "\n\nYou can still run tournaments, but nothing will be saved.\n"
                            + "To save: start MySQL, run sql/schema.sql and fill in db.properties.");
            setup.refresh();
        }
    }

    public void showSetup() {
        setup.refresh();
        cards.show(root, "SETUP");
    }

    public void showTournament() {
        tournament.refresh();
        cards.show(root, "TOURNAMENT");
    }

    ArbiterController controller() { return controller; }
    JFrame frame() { return frame; }

    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        SwingUtilities.invokeLater(() -> {
            Theme.load();
            new ArbiterApp().start();
        });
    }
}
