package projekt.futarclient.model;

import java.time.LocalTime;
import java.util.Objects;

/**
 * Egy útvonal megállója érkezési és indulási idővel
 */
public class RouteStop {
    private final Stop stop;
    private LocalTime arrivalTime;
    private LocalTime departureTime;

    /**
     * Új RouteStop létrehozása
     *
     * @param stop A megálló
     * @param arrivalTime Érkezési idő (első megállónál lehet null)
     * @param departureTime Indulási idő (utolsó megállónál lehet null)
     */
    public RouteStop(Stop stop, LocalTime arrivalTime, LocalTime departureTime) {
        this.stop = Objects.requireNonNull(stop, "Stop cannot be null");
        this.arrivalTime = arrivalTime;
        this.departureTime = departureTime;
    }

    /**
     * Megálló lekérdezése
     */
    public Stop getStop() {
        return stop;
    }

    /**
     * Érkezési idő lekérdezése
     */
    public LocalTime getArrivalTime() {
        return arrivalTime;
    }

    /**
     * Érkezési idő beállítása
     */
    public void setArrivalTime(LocalTime arrivalTime) {
        this.arrivalTime = arrivalTime;
    }

    /**
     * Indulási idő lekérdezése
     */
    public LocalTime getDepartureTime() {
        return departureTime;
    }

    /**
     * Indulási idő beállítása
     */
    public void setDepartureTime(LocalTime departureTime) {
        this.departureTime = departureTime;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RouteStop routeStop = (RouteStop) o;
        return Objects.equals(stop.getId(), routeStop.stop.getId());
    }

    @Override
    public int hashCode() {
        return Objects.hash(stop.getId());
    }

    @Override
    public String toString() {
        return stop.getName() + " (" +
                (arrivalTime != null ? arrivalTime.toString() : "--") + " - " +
                (departureTime != null ? departureTime.toString() : "--") + ")";
    }
}