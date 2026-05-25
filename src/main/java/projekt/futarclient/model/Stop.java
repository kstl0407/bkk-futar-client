package projekt.futarclient.model;

/**
 * Egy közlekedési megálló
 */
public class Stop {
    private final String id;
    private final String name;
    private final double lat;
    private final double lon;

    /**
     * Új megálló létrehozása
     *
     * @param id Megálló azonosító
     * @param name Megálló neve
     * @param lat Szélesség koordináta
     * @param lon Hosszúság koordináta
     */
    public Stop(String id, String name, double lat, double lon) {
        this.id = id;
        this.name = name;
        this.lat = lat;
        this.lon = lon;
    }

    /**
     * Azonosító lekérdezése
     */
    public String getId() {
        return id;
    }

    /**
     * Név lekérdezése
     */
    public String getName() {
        return name;
    }

    /**
     * Szélesség lekérdezése
     */
    public double getLat() {
        return lat;
    }

    /**
     * Hosszúság lekérdezése
     */
    public double getLon() {
        return lon;
    }

    @Override
    public String toString() {
        return name + " (" + id + ")";
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof Stop)) return false;
        Stop other = (Stop) obj;
        return name.equals(other.name);
    }

    @Override
    public int hashCode() {
        return name.hashCode();
    }
}