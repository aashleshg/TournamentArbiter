package tournament.ui;

import tournament.db.PersistenceException;
import tournament.exception.DuplicatePairingException;
import tournament.exception.IncompleteRoundException;

import javax.swing.*;
import java.awt.*;
import java.util.function.BiConsumer;

/**
 * Turns every exception into a friendly message box.
 * Each exception type gets its own title and advice, so the user knows what to do next.
 */
public final class Dialogs {

    /**
     * Used only by UiCheckpoint: when set, messages are handed to it
     * instead of opening a modal box, so the automated run does not block.
     */
    static BiConsumer<String, String> testHook;

    private Dialogs() { }

    public static void showError(Component parent, Exception e) {
        String title;
        String message;
        if (e instanceof IncompleteRoundException) {
            title = "Round not finished";
            message = e.getMessage() + ".\nEnter every result in the Current Round tab, then generate the next round.";
        } else if (e instanceof DuplicatePairingException) {
            title = "Rematch blocked";
            message = e.getMessage() + ".\nEvery player has already met every possible opponent, "
                    + "so no new round can be paired without a rematch.";
        } else if (e instanceof PersistenceException) {
            title = "Database problem";
            message = "The change could not be saved to MySQL:\n" + ArbiterController.rootMessage(e)
                    + "\n\nCheck that MySQL is running and db.properties is correct.";
        } else if (e instanceof IllegalArgumentException) {
            title = "Check your input";
            message = e.getMessage();
        } else if (e instanceof IllegalStateException) {
            title = "Not allowed right now";
            message = e.getMessage();
        } else {
            title = "Something went wrong";
            message = e.toString();
        }
        show(parent, title, message, JOptionPane.WARNING_MESSAGE);
    }

    public static void info(Component parent, String title, String message) {
        show(parent, title, message, JOptionPane.INFORMATION_MESSAGE);
    }

    public static boolean confirm(Component parent, String title, String message) {
        if (testHook != null) {
            testHook.accept(title, message);
            return true;
        }
        return JOptionPane.showConfirmDialog(parent, message, title,
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }

    private static void show(Component parent, String title, String message, int type) {
        if (testHook != null) {
            testHook.accept(title, message);
            return;
        }
        JOptionPane.showMessageDialog(parent, message, title, type);
    }
}
