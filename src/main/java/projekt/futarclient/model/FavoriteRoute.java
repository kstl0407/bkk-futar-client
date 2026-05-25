package projekt.futarclient.model;

import java.time.LocalDate;

/**
 * Kedvenc útvonal (megállópártól megállóig)
 */
public class FavoriteRoute {
    private final Stop fromStop;
    private final Stop toStop;
    private String name;
    private LocalDate addedOn;

    /**
     * Új kedvenc útvonal létrehozása
     *
     * @param fromStop Kiinduló megálló
     * @param toStop Célmegálló
     * @param name Egyedi név az útvonalnak
     */
    public FavoriteRoute(Stop fromStop, Stop toStop, String name) {
        this.fromStop = fromStop;
        this.toStop = toStop;
        this.name = name;
        this.addedOn = LocalDate.now();
    }

    /**
     * Kiinduló megálló lekérdezése
     */
    public Stop getFromStop() {
        return fromStop;
    }

    /**
     * Célmegálló lekérdezése
     */
    public Stop getToStop() {
        return toStop;
    }

    /**
     * Útvonal név lekérdezése
     */
    public String getName() {
        return name;
    }

    /**
     * Útvonal név beállítása
     */
    public void setName(String name) {
        this.name = name;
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
        return name;
    }
}