package tournament.model;

import java.util.Objects;

/** A player. Rating and seed can change only until the tournament starts. */
public class Participant {

    private final String id;
    private final String name;
    private int rating;
    private int seed;
    private boolean locked;

    public Participant(String id, String name, int rating, int seed) {
        this.id = Objects.requireNonNull(id);
        this.name = Objects.requireNonNull(name);
        this.rating = rating;
        this.seed = seed;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public int getRating() { return rating; }
    public int getSeed() { return seed; }

    public void setRating(int rating) {
        checkUnlocked();
        this.rating = rating;
    }

    public void setSeed(int seed) {
        checkUnlocked();
        this.seed = seed;
    }

    /** Called by Tournament.start(). */
    public void lock() {
        locked = true;
    }

    public boolean isLocked() {
        return locked;
    }

    private void checkUnlocked() {
        if (locked) {
            throw new IllegalStateException(name + " is locked: the tournament has started");
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Participant)) return false;
        return id.equals(((Participant) o).id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return name;
    }
}
