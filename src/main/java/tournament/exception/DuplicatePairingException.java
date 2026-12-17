package tournament.exception;

import tournament.model.Participant;

/** Thrown when a round would pair two players who have already met. */
public class DuplicatePairingException extends RuntimeException {

    public DuplicatePairingException(Participant a, Participant b) {
        super(a + " and " + b + " have already played each other");
    }

    public DuplicatePairingException(String message) {
        super(message);
    }
}
