package projekt.futarclient.model;

import java.time.LocalDateTime;

/**
 * Útvonal szegmens adatai
 */
public class RouteSegment {
    private String type;              // "WALK", "BUS", "METRO", stb.
    private String routeId;           // BKK járat ID vagy null gyaloglásnál
    private String routeName;         // "9", "M3", null gyaloglásnál
    private String startLocationName;
    private LocalDateTime startTime;
    private String endLocationName;
    private LocalDateTime endTime;
    private int durationMinutes;
    private int distanceMeters;       // Főként gyaloglásnál

    /**
     * Új útvonal szegmens létrehozása
     *
     * @param type Típus (WALK, BUS, SUBWAY, stb.)
     * @param routeId Járat azonosító
     * @param routeName Járat neve
     * @param startLocationName Indulási hely neve
     * @param startTime Indulási idő
     * @param endLocationName Érkezési hely neve
     * @param endTime Érkezési idő
     * @param durationMinutes Időtartam percben
     * @param distanceMeters Távolság méterben
     */
    public RouteSegment(String type, String routeId, String routeName,
                        String startLocationName, LocalDateTime startTime,
                        String endLocationName, LocalDateTime endTime,
                        int durationMinutes, int distanceMeters) {
        this.type = type;
        this.routeId = routeId;
        this.routeName = routeName;
        this.startLocationName = startLocationName;
        this.startTime = startTime;
        this.endLocationName = endLocationName;
        this.endTime = endTime;
        this.durationMinutes = durationMinutes;
        this.distanceMeters = distanceMeters;
    }

    /**
     * Szegmens típus lekérdezése
     */
    public String getType() {
        return type;
    }

    /**
     * Járat azonosító lekérdezése
     */
    public String getRouteId() {
        return routeId;
    }

    /**
     * Járat név lekérdezése
     */
    public String getRouteName() {
        return routeName;
    }

    /**
     * Indulási hely nevének lekérdezése
     */
    public String getStartLocationName() {
        return startLocationName;
    }

    /**
     * Indulási idő lekérdezése
     */
    public LocalDateTime getStartTime() {
        return startTime;
    }

    /**
     * Érkezési hely nevének lekérdezése
     */
    public String getEndLocationName() {
        return endLocationName;
    }

    /**
     * Érkezési idő lekérdezése
     */
    public LocalDateTime getEndTime() {
        return endTime;
    }

    /**
     * Időtartam percben lekérdezése
     */
    public int getDurationMinutes() {
        return durationMinutes;
    }

    /**
     * Távolság méterben lekérdezése
     */
    public int getDistanceMeters() {
        return distanceMeters;
    }

    /**
     * Formázott indulási idő lekérdezése (ÓÓ:PP)
     */
    public String getFormattedStartTime() {
        return startTime != null ?
                String.format("%02d:%02d", startTime.getHour(), startTime.getMinute()) : "";
    }

    /**
     * Formázott érkezési idő lekérdezése (ÓÓ:PP)
     */
    public String getFormattedEndTime() {
        return endTime != null ?
                String.format("%02d:%02d", endTime.getHour(), endTime.getMinute()) : "";
    }

    /**
     * Formázott távolság lekérdezése (pl. "200m" vagy "1.2km")
     */
    public String getFormattedDistance() {
        if (distanceMeters < 1000) {
            return distanceMeters + "m";
        } else {
            return String.format("%.1fkm", distanceMeters / 1000.0);
        }
    }

    @Override
    public String toString() {
        String transportType = getJaratTipus();

        if ("WALK".equals(type)) {
            int correctedDuration = Math.max(1, durationMinutes);
            return String.format("Séta %d perc (%s) - %s → %s",
                    correctedDuration, getFormattedDistance(), startLocationName, endLocationName);
        } else if ("WAIT".equals(type)) {
            return String.format("Várakozás %d perc - %s",
                    durationMinutes, startLocationName);
        } else {
            return String.format("%s %s - %s → %s",
                    transportType, routeName, startLocationName, endLocationName);
        }
    }

    /**
     * Járat típus nevének lekérdezése magyarul
     */
    private String getJaratTipus() {
        if ("SUBURBAN_RAILWAY".equals(type)) {
            return "HÉV";
        } else if ("BUS".equals(type)) {
            return "Busz";
        } else if ("SUBWAY".equals(type)) {
            return "Metró";
        } else if ("TRAM".equals(type)) {
            return "Villamos";
        } else if ("TROLLEYBUS".equals(type)) {
            return "Trolibusz";
        } else if ("FERRY".equals(type)) {
            return "Hajó";
        } else if ("RAIL".equals(type)) {
            return "Vonat";
        }
        return type;
    }
}