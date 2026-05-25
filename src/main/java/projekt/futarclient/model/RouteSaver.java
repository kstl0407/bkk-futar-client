package projekt.futarclient.model;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Útvonaltervek mentése fájlba
 */
public class RouteSaver {

    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /**
     * Útvonalterv mentése szöveges fájlba
     *
     * @param from Kiinduló megálló
     * @param to Célmegálló
     * @param routeLegs Útvonal szakaszok listája
     * @param planningDateTime Tervezés időpontja
     * @param isDeparture Igaz, ha indulási idő, hamis ha érkezési
     * @param filepath Fájl elérési útja, vagy null az alapértelmezett helyhez
     * @return Az elmentett fájl elérési útja
     * @throws IOException Ha a fájl mentése sikertelen
     */
    public static Path saveRouteToTextFile(
            Stop from,
            Stop to,
            List<String> routeLegs,
            LocalDateTime planningDateTime,
            boolean isDeparture,
            Path filepath) throws IOException {

        StringBuilder content = new StringBuilder();
        content.append("ÚTVONALTERV\n");
        content.append("==========\n\n");

        content.append(from.getName()).append(" -> ").append(to.getName()).append("\n\n");

        if (planningDateTime != null) {
            String timeType = isDeparture ? "Indulási" : "Érkezési";
            content.append(timeType).append(" idő: ")
                    .append(planningDateTime.format(DATE_TIME_FORMATTER))
                    .append("\n\n");
        } else {
            content.append("Idő: Most\n\n");
        }

        content.append("Útvonal:\n");
        content.append(String.join(" → ", routeLegs)).append("\n\n");

        content.append("Részletek:\n");
        for (int i = 0; i < routeLegs.size(); i++) {
            content.append(i+1).append(". ").append(routeLegs.get(i)).append("\n");
        }

        content.append("\nTervezés időpontja: ")
                .append(LocalDateTime.now().format(DATE_TIME_FORMATTER));

        if (filepath == null) {
            String filename = generateFilename(from, to, "txt");
            filepath = Paths.get(System.getProperty("user.home"), "Downloads", filename);
        }

        ensureDirectoryExists(filepath);
        Files.writeString(filepath, content.toString());

        return filepath;
    }

    /**
     * Részletes útvonalterv mentése szöveges fájlba
     *
     * @param from Kiinduló megálló
     * @param to Célmegálló
     * @param segments Részletes útvonal szegmensek
     * @param planningDateTime Tervezés időpontja
     * @param isDeparture Igaz, ha indulási idő, hamis ha érkezési
     * @param filepath Fájl elérési útja, vagy null az alapértelmezett helyhez
     * @return Az elmentett fájl elérési útja
     * @throws IOException Ha a fájl mentése sikertelen
     */
    public static Path saveDetailedRouteToTextFile(
            Stop from,
            Stop to,
            List<RouteSegment> segments,
            LocalDateTime planningDateTime,
            boolean isDeparture,
            Path filepath) throws IOException {

        StringBuilder content = new StringBuilder();
        content.append("ÚTVONALTERV\n");
        content.append("==========\n\n");

        content.append(from.getName()).append(" -> ").append(to.getName()).append("\n\n");

        if (!segments.isEmpty()) {
            RouteSegment firstSegment = segments.get(0);
            RouteSegment lastSegment = segments.get(segments.size() - 1);

            LocalDateTime tripStart = firstSegment.getStartTime();
            LocalDateTime tripEnd = lastSegment.getEndTime();

            if (tripStart != null && tripEnd != null) {
                content.append("Teljes utazási idő: ")
                        .append(firstSegment.getFormattedStartTime())
                        .append(" - ")
                        .append(lastSegment.getFormattedEndTime())
                        .append("\n\n");
            }
        }

        content.append("Útvonal:\n");

        for (int i = 0; i < segments.size(); i++) {
            RouteSegment segment = segments.get(i);

            if (i == 0) {
                content.append(segment.getStartLocationName())
                        .append(" (")
                        .append(segment.getFormattedStartTime())
                        .append(")\n");
            }

            formatSegment(content, segment);

            content.append(segment.getEndLocationName())
                    .append(" (")
                    .append(segment.getFormattedEndTime())
                    .append(")\n");

            if (i < segments.size() - 1) {
                content.append("\n");
            }
        }

        content.append("\nTervezés időpontja: ")
                .append(LocalDateTime.now().format(DATE_TIME_FORMATTER));

        if (filepath == null) {
            String filename = generateFilename(from, to, "txt");
            filepath = Paths.get(System.getProperty("user.home"), "Downloads", filename);
        }

        ensureDirectoryExists(filepath);
        Files.writeString(filepath, content.toString());

        return filepath;
    }

    /**
     * Szegmens típusának formázása
     */
    private static void formatSegment(StringBuilder content, RouteSegment segment) {
        if ("WALK".equals(segment.getType())) {
            int correctedDuration = Math.max(1, segment.getDurationMinutes());
            content.append("  Séta ")
                    .append(correctedDuration)
                    .append(" perc (")
                    .append(segment.getFormattedDistance())
                    .append(")\n");
        } else if ("WAIT".equals(segment.getType())) {
            content.append("  Várakozás ")
                    .append(segment.getDurationMinutes())
                    .append(" perc\n");
        } else if ("BUS".equals(segment.getType())) {
            content.append("  Busz ")
                    .append(segment.getRouteName())
                    .append("\n");
        } else if ("SUBWAY".equals(segment.getType())) {
            content.append("  Metró ")
                    .append(segment.getRouteName())
                    .append("\n");
        } else if ("TRAM".equals(segment.getType())) {
            content.append("  Villamos ")
                    .append(segment.getRouteName())
                    .append("\n");
        } else if ("TROLLEYBUS".equals(segment.getType())) {
            content.append("  Trolibusz ")
                    .append(segment.getRouteName())
                    .append("\n");
        } else if ("SUBURBAN_RAILWAY".equals(segment.getType())) {
            content.append("  HÉV ")
                    .append(segment.getRouteName())
                    .append("\n");
        } else if ("FERRY".equals(segment.getType())) {
            content.append("  Hajó ")
                    .append(segment.getRouteName())
                    .append("\n");
        } else if ("RAIL".equals(segment.getType())) {
            content.append("  Vonat ")
                    .append(segment.getRouteName())
                    .append("\n");
        } else {
            content.append("  ")
                    .append(segment.getType())
                    .append(" ")
                    .append(segment.getRouteName())
                    .append("\n");
        }
    }

    /**
     * Fájlnév generálása
     */
    private static String generateFilename(Stop from, Stop to, String extension) {
        return "utvonal_" +
                from.getName().replaceAll("\\s+", "_") +
                "_" +
                to.getName().replaceAll("\\s+", "_") +
                "_" +
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) +
                "." + extension;
    }

    /**
     * Könyvtár létezésének biztosítása
     */
    private static void ensureDirectoryExists(Path filepath) throws IOException {
        Path parent = filepath.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
    }


}