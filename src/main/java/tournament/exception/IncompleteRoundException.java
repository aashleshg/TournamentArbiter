package tournament.exception;

/** Thrown when the next round is requested before the current one is finished. */
public class IncompleteRoundException extends RuntimeException {

    public IncompleteRoundException(int roundNumber) {
        super("Round " + roundNumber + " still has unfinished matches");
    }
}
