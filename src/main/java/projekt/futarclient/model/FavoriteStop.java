package projekt.futarclient.model;

import java.time.LocalDate;

/**
 * Kedvencként elmentett megálló
 */
public class FavoriteStop {
    private final Stop stop;
    private LocalDate addedOn;

    /**
     * Új kedvenc megálló létrehozása
     *
     * @param stop Az elmentendő megálló
     */
    public FavoriteStop(Stop stop) {
        this.stop = stop;
        this.addedOn = LocalDate.now();
    }

    /**
     * Megálló lekérdezése
     */
    public Stop getStop() {
        return stop;
    }

    /**
     * Hozzáadás dátumának lekérdezése
     */
    public LocalDate getAddedOn() {
        return addedOn;
    }

    /**
     * Hozzáadás dátumának beállítása
     */
    public void setAddedOn(LocalDate addedOn) {
        this.addedOn = addedOn;
    }

    @Override
    public String toString() {
        return stop.getName();
    }
}