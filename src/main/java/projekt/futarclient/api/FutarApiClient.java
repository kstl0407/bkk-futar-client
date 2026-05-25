package projekt.futarclient.api;

import org.json.JSONArray;
import org.json.JSONObject;
import projekt.futarclient.model.RouteSegment;
import projekt.futarclient.model.Stop;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import javafx.util.Pair;

/**
 * HTTP kliens a BKK FUTÁR API végpontokhoz.
 * Megállók keresésére és útvonaltervezésre szolgáló metódusokat biztosít.
 */
public class FutarApiClient {
    private static final String BASE_URL = "https://futar.bkk.hu/api/query/v1/ws/otp";
    private static final String SEARCH_PATH = "/api/where/search";
    private static final String ARRIVALS_PATH = "/api/where/arrivals-and-departures-for-stop";
    private static final String MULTI_ROUTE_PATH = "/api/where/multi-route-details";
    private static final String VERSION = "4";
    private static final String APP_VERSION = "3.18.0-223814-1863290-759c5c1e";
    private static final int DEFAULT_ARRIVALS_MINUTES_BEFORE = 0;
    private static final int DEFAULT_ARRIVALS_MINUTES_AFTER = 30;
    private static final String LOCALE = "en";
    private static final String DEFAULT_VERSION     = "4";
    private static final String DEFAULT_APP_VERSION = "1.0.0";

    private final HttpClient httpClient;
    private final String apiKey;

    /**
     * Új FUTÁR API klienst hoz létre a megadott API kulccsal
     *
     * @param apiKey Az API kulcs a kérések hitelesítéséhez
     */
    public FutarApiClient(String apiKey) {
        this.apiKey = Objects.requireNonNull(apiKey, "API key must not be null");
        this.httpClient = HttpClient.newHttpClient();
    }

    /**
     * Megállókat keres név alapján
     *
     * @param query A keresendő megállónév
     * @return Future, amely a találati megállók listáját tartalmazza
     */
    public CompletableFuture<List<Stop>> searchStops(String query) {
        String encodedQuery = URLEncoder.encode(query, StandardCharsets.UTF_8);
        String url = String.format("%s%s?query=%s&key=%s&version=%s&appVersion=%s"
                        + "&includeReferences=stops,stations",
                BASE_URL, SEARCH_PATH,
                encodedQuery, apiKey, DEFAULT_VERSION, DEFAULT_APP_VERSION
        );
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .GET()
                .build();
        return httpClient.sendAsync(req, HttpResponse.BodyHandlers.ofString())
                .thenApply(resp -> {
                    if (resp.statusCode() != 200) {
                        // Return empty string for error cases
                        return "";
                    }
                    return resp.body();
                })
                .thenApply(this::parseStops);
    }




    /**
     * Megállóba érkező járatokat kérdez le az alapértelmezett időablakkal (30 perc előre)
     *
     * @param stopId A megálló azonosítója
     * @return Future, amely a megállót kiszolgáló útvonalak azonosítóinak listáját tartalmazza
     */
    public CompletableFuture<List<?>> getArrivalsForStop(String stopId) {
        return getArrivalsForStop(stopId, DEFAULT_ARRIVALS_MINUTES_BEFORE, DEFAULT_ARRIVALS_MINUTES_AFTER);
    }

    /**
     * Megállóba érkező járatokat kérdez le egyéni időablakkal
     *
     * @param stopId A megálló azonosítója
     * @param minutesBefore A jelenlegi időpont előtti percek száma
     * @param minutesAfter A jelenlegi időpont utáni percek száma
     * @return Future, amely a megállót kiszolgáló útvonalak azonosítóinak listáját tartalmazza
     */
    public CompletableFuture<List<?>> getArrivalsForStop(String stopId, int minutesBefore, int minutesAfter) {
        String encodedStop = URLEncoder.encode(stopId, StandardCharsets.UTF_8);
        String url = String.format("%s%s?stopId=%s&minutesBefore=%d&minutesAfter=%d&key=%s&version=%s&appVersion=%s",
                BASE_URL, ARRIVALS_PATH, encodedStop, minutesBefore, minutesAfter, apiKey, VERSION, APP_VERSION);

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .GET()
                .build();

        return httpClient.sendAsync(req, HttpResponse.BodyHandlers.ofString())
                .thenApply(resp -> {
                    if (resp.statusCode() != 200) {
                        return Collections.emptyList();
                    }
                    return parseRouteIds(resp.body());
                })
                .exceptionally(ex -> {
                    System.err.println("[ERROR] Failed to get arrivals: " + ex.getMessage());
                    return Collections.emptyList();
                });
    }

    private List<Stop> parseStops(String body) {
        JSONObject root = new JSONObject(body);
        JSONObject data = root.getJSONObject("data");
        JSONObject entry = data.getJSONObject("entry");
        JSONArray stopIds = entry.optJSONArray("stopIds");
        if (stopIds == null) return Collections.emptyList();

        JSONObject refs = data.optJSONObject("references");
        JSONObject stops = refs != null ? refs.optJSONObject("stops") : null;
        JSONObject stations = refs != null ? refs.optJSONObject("stations") : null;

        List<Stop> result = new ArrayList<>();
        for (int i = 0; i < stopIds.length(); i++) {
            String id = stopIds.getString(i);
            JSONObject obj = null;
            if (stops != null && stops.has(id)) {
                obj = stops.getJSONObject(id);
            } else if (stations != null && stations.has(id)) {
                obj = stations.getJSONObject(id);
            }
            if (obj != null) {
                result.add(new Stop(
                        obj.getString("id"),
                        obj.getString("name"),
                        obj.getDouble("lat"),
                        obj.getDouble("lon")
                ));
            }
        }
        return result;
    }

    private List<String> parseRouteIds(String body) {
        JSONObject root = new JSONObject(body);
        JSONObject data = root.getJSONObject("data");
        JSONObject entry = data.getJSONObject("entry");
        JSONArray arr = entry.optJSONArray("routeIds");
        if (arr == null) return Collections.emptyList();

        List<String> routes = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            routes.add(arr.getString(i));
        }
        return routes;
    }

    /**
     * Útvonal azonosítókhoz tartozó neveket kérdez le
     *
     * @param routeIds BKK útvonal azonosítók listája
     * @return Future, amely az útvonalnevek listáját tartalmazza azonos sorrendben
     */
    public CompletableFuture<List<String>> getRouteNames(List<String> routeIds) {
        if (routeIds.isEmpty()) {
            return CompletableFuture.completedFuture(Collections.emptyList());
        }

        if (routeIds.size() > 10) {
            List<List<String>> batches = new ArrayList<>();
            for (int i = 0; i < routeIds.size(); i += 10) {
                int end = Math.min(i + 10, routeIds.size());
                batches.add(routeIds.subList(i, end));
            }

            List<CompletableFuture<List<String>>> batchFutures = new ArrayList<>();
            for (List<String> batch : batches) {
                batchFutures.add(getRouteNamesForBatch(batch));
            }

            return CompletableFuture.allOf(batchFutures.toArray(new CompletableFuture[0]))
                    .thenApply(v -> {
                        List<String> allNames = new ArrayList<>();
                        for (CompletableFuture<List<String>> future : batchFutures) {
                            allNames.addAll(future.join());
                        }
                        return allNames;
                    });
        } else {
            return getRouteNamesForBatch(routeIds);
        }
    }

    private CompletableFuture<List<String>> getRouteNamesForBatch(List<String> routeIds) {
        StringBuilder urlBuilder = new StringBuilder(BASE_URL)
                .append(MULTI_ROUTE_PATH)
                .append("?");

        for (String id : routeIds) {
            urlBuilder.append("routeId=").append(id).append("&");
        }

        urlBuilder.append("key=").append(apiKey)
                .append("&version=").append(VERSION)
                .append("&appVersion=").append(APP_VERSION)
                .append("&includeReferences=routes");

        String url = urlBuilder.toString();

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .GET()
                .build();

        return httpClient.sendAsync(req, HttpResponse.BodyHandlers.ofString())
                .thenApply(HttpResponse::body)
                .thenApply(body -> {
                    JSONObject root = new JSONObject(body);

                    if (root.has("status") && !"OK".equals(root.getString("status"))) {
                        String status = root.getString("status");
                        System.err.println("[WARNING] API returned non-OK status: " + status);

                        List<String> fallbackNames = new ArrayList<>();
                        for (String id : routeIds) {
                            fallbackNames.add(id.replace("BKK_", ""));
                        }
                        return fallbackNames;
                    }

                    if (!root.has("data")) {
                        System.err.println("[ERROR] No data field in response");
                        throw new RuntimeException("Invalid API response: no data field");
                    }

                    JSONObject data = root.getJSONObject("data");
                    JSONObject refs = data.getJSONObject("references");
                    JSONObject routesRef = refs.optJSONObject("routes");

                    if (routesRef == null) {
                        throw new RuntimeException("No routes in API response");
                    }

                    List<String> names = new ArrayList<>();
                    for (String id : routeIds) {
                        JSONObject r = routesRef.optJSONObject(id);
                        if (r != null && r.has("shortName")) {
                            String shortName = r.getString("shortName");
                            names.add(shortName);
                        } else {
                            String simpleName = id.replace("BKK_", "");
                            names.add(simpleName);
                        }
                    }

                    return names;
                })
                .exceptionally(ex -> {
                    System.err.println("[ERROR] Failed to get route names from API: " + ex.getMessage());
                    List<String> fallbackNames = new ArrayList<>();
                    for (String id : routeIds) {
                        fallbackNames.add(id.replace("BKK_", ""));
                    }
                    return fallbackNames;
                });
    }

    /**
     * Részletes információkat kérdez le egy adott útvonalról
     *
     * @param routeId BKK útvonal azonosító (pl. "BKK_3170" a 17-es villamoshoz)
     * @return Future, amely az útvonal részleteit tartalmazza JSON formátumban
     */
    public CompletableFuture<JSONObject> getRouteDetails(String routeId) {
        String encodedId = URLEncoder.encode(routeId, StandardCharsets.UTF_8);
        String url = String.format("%s/api/where/route-details.json?routeId=%s&related=true&operative=true&key=%s&version=%s&appVersion=%s&locale=%s",
                BASE_URL, encodedId, apiKey, VERSION, APP_VERSION, LOCALE);

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .GET()
                .build();

        return httpClient.sendAsync(req, HttpResponse.BodyHandlers.ofString())
                .thenCompose(resp -> {
                    if (resp.statusCode() != 200) {
                        return CompletableFuture.failedFuture(
                                new RuntimeException("API request failed with status: " + resp.statusCode()));
                    }
                    return CompletableFuture.completedFuture(resp.body());
                })
                .thenApply(body -> {
                    JSONObject json = new JSONObject(body);

                    if (json.has("error")) {
                        JSONObject error = json.getJSONObject("error");
                        System.err.println("[ERROR] API returned error: " + error.toString());
                    }

                    return json;
                })
                .exceptionally(ex -> {
                    System.err.println("[ERROR] Failed to get route details: " + ex.getMessage());
                    throw new CompletionException(ex);
                });
    }

    /**
     * Lekérdezi az útvonalon közlekedő járművek aktuális pozícióit
     *
     * @param routeId BKK útvonal azonosító (pl. "BKK_3170" a 17-es villamoshoz)
     * @return Future, amely a járművek pozícióit tartalmazza
     */
    public CompletableFuture<JSONObject> getVehiclePositions(String routeId) {
        String encodedId = URLEncoder.encode(routeId, StandardCharsets.UTF_8);
        long currentTime = System.currentTimeMillis() / 1000;

        String url = String.format("%s/api/where/vehicles-for-route.json?ifModifiedSince=%d&related=false&routeId=%s&key=%s&version=%s&appVersion=%s&locale=%s",
                BASE_URL, currentTime, encodedId, apiKey, VERSION, APP_VERSION, LOCALE);

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .GET()
                .build();

        return httpClient.sendAsync(req, HttpResponse.BodyHandlers.ofString())
                .thenCompose(resp -> {
                    if (resp.statusCode() == 304) {
                        return CompletableFuture.completedFuture("{ \"data\": { \"entry\": { \"vehicles\": [] } } }");
                    }

                    if (resp.statusCode() != 200) {
                        return CompletableFuture.failedFuture(
                                new RuntimeException("API request failed with status: " + resp.statusCode()));
                    }
                    return CompletableFuture.completedFuture(resp.body());
                })
                .thenApply(body -> new JSONObject(body))
                .exceptionally(ex -> {
                    System.err.println("[ERROR] Failed to get vehicles for route: " + ex.getMessage());
                    throw new CompletionException(ex);
                });
    }

    /**
     * Útvonalat tervez két megálló között részletes útszakaszokkal
     *
     * @param from Kiinduló megálló
     * @param to Célmegálló
     * @param dateTime Opcionális indulási/érkezési idő (null az aktuális időhöz)
     * @param isDeparture Igaz, ha a dateTime indulási idő, hamis, ha érkezési
     * @return Future, amely tartalmazza az egyszerű útvonal összefoglalót és a részletes szakaszokat
     */
    public CompletableFuture<Pair<List<String>, List<RouteSegment>>> planTrip(Stop from, Stop to,
                                                                              LocalDateTime dateTime,
                                                                              boolean isDeparture) {
        try {
            StringBuilder urlBuilder = new StringBuilder(BASE_URL)
                    .append("/api/where/plan-trip.json?showIntermediateStops=true&maxTransfers=5");

            if (dateTime != null) {
                String dateStr = dateTime.toLocalDate().toString();
                String timeStr = String.format("%02d%%3A%02d", dateTime.getHour(), dateTime.getMinute());
                urlBuilder.append("&date=").append(dateStr);
                urlBuilder.append("&time=").append(timeStr);
                urlBuilder.append("&arriveBy=").append(isDeparture ? "false" : "true");
            }

            String fromCoord = from.getLat() + "," + from.getLon();
            String fromVertex = from.getId();
            if (!fromVertex.startsWith("BKK:")) {
                fromVertex = "BKK:" + fromVertex;
            }

            urlBuilder.append("&fromCoord=").append(URLEncoder.encode(fromCoord, StandardCharsets.UTF_8));
            urlBuilder.append("&fromName=").append(URLEncoder.encode(from.getName(), StandardCharsets.UTF_8));
            urlBuilder.append("&fromSubName=").append(URLEncoder.encode("1023", StandardCharsets.UTF_8));
            urlBuilder.append("&fromDisplayName=").append(URLEncoder.encode(from.getName(), StandardCharsets.UTF_8));
            urlBuilder.append("&fromVertex=").append(URLEncoder.encode(fromVertex, StandardCharsets.UTF_8));

            String toCoord = to.getLat() + "," + to.getLon();
            String toVertex = to.getId();
            if (!toVertex.startsWith("BKK:")) {
                toVertex = "BKK:" + toVertex;
            }

            urlBuilder.append("&toCoord=").append(URLEncoder.encode(toCoord, StandardCharsets.UTF_8));
            urlBuilder.append("&toName=").append(URLEncoder.encode(to.getName(), StandardCharsets.UTF_8));
            urlBuilder.append("&toSubName=").append(URLEncoder.encode("1116", StandardCharsets.UTF_8));
            urlBuilder.append("&toDisplayName=").append(URLEncoder.encode(to.getName(), StandardCharsets.UTF_8));
            urlBuilder.append("&toVertex=").append(URLEncoder.encode(toVertex, StandardCharsets.UTF_8));

            double midLat = (from.getLat() + to.getLat()) / 2;
            double midLon = (from.getLon() + to.getLon()) / 2;
            urlBuilder.append("&map=").append(URLEncoder.encode("11/" + midLat + "/" + midLon, StandardCharsets.UTF_8));
            urlBuilder.append("&fromPlace=").append(URLEncoder.encode(
                    from.getName() + "::" + fromVertex, StandardCharsets.UTF_8));
            urlBuilder.append("&toPlace=").append(URLEncoder.encode(
                    to.getName() + "::" + toVertex, StandardCharsets.UTF_8));

            urlBuilder.append("&mode=").append(URLEncoder.encode(
                    "SUBWAY,SUBURBAN_RAILWAY,FERRY,TRAM,TROLLEYBUS,BUS,RAIL,COACH,WALK", StandardCharsets.UTF_8));

            String apiKeyToUse = "web-54feeb28-a942-48ae-89a5-9955879ebb2c";
            urlBuilder.append("&key=").append(apiKeyToUse);
            urlBuilder.append("&version=").append(VERSION);
            urlBuilder.append("&appVersion=").append(APP_VERSION);
            urlBuilder.append("&locale=").append(LOCALE);

            String url = urlBuilder.toString();

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Accept", "application/json")
                    .GET()
                    .build();

            return httpClient.sendAsync(req, HttpResponse.BodyHandlers.ofString())
                    .thenApply(response -> {
                        if (response.statusCode() != 200) {
                            throw new RuntimeException("API request failed with status: " + response.statusCode());
                        }
                        return response.body();
                    })
                    .thenApply(this::extractDetailedRouteFromResponse)
                    .exceptionally(ex -> {
                        System.err.println("[ERROR] Exception in planTrip: " + ex.getMessage());
                        return new Pair<>(List.of(), List.of());
                    });
        } catch (Exception e) {
            System.err.println("[ERROR] Failed to build URL: " + e.getMessage());
            return CompletableFuture.completedFuture(new Pair<>(List.of(), List.of()));
        }
    }

    /**
     * Egyszerűsített útvonalat tervez két megálló között
     *
     * @param from Kiinduló megálló
     * @param to Célmegálló
     * @return Future, amely az útszakaszok egyszerű listáját tartalmazza
     */
    public CompletableFuture<List<String>> getSimpleTrip(Stop from, Stop to) {
        return planTrip(from, to, null, true)
                .thenApply(Pair::getKey);
    }

    /**
     * Egyszerűsített útvonalat tervez két megálló között időparaméterekkel
     *
     * @param from Kiinduló megálló
     * @param to Célmegálló
     * @param dateTime Indulási/érkezési idő
     * @param isDeparture Igaz, ha a dateTime indulási idő, hamis, ha érkezési
     * @return Future, amely az útszakaszok egyszerű listáját tartalmazza
     */
    public CompletableFuture<List<String>> getSimpleTrip(Stop from, Stop to, LocalDateTime dateTime, boolean isDeparture) {
        return planTrip(from, to, dateTime, isDeparture)
                .thenApply(Pair::getKey);
    }

    private Pair<List<String>, List<RouteSegment>> extractDetailedRouteFromResponse(String json) {
        try {
            JSONObject root = new JSONObject(json);

            if (root.has("error")) {
                System.out.println("[ERROR] API error: " + root.getJSONObject("error").toString());
                return new Pair<>(List.of(), List.of());
            }

            JSONObject data = root.optJSONObject("data");
            if (data == null) return new Pair<>(List.of(), List.of());

            JSONObject entry = data.optJSONObject("entry");
            if (entry == null) return new Pair<>(List.of(), List.of());

            JSONObject plan = entry.optJSONObject("plan");
            if (plan == null) return new Pair<>(List.of(), List.of());

            JSONArray itineraries = plan.optJSONArray("itineraries");
            if (itineraries == null || itineraries.length() == 0) {
                return new Pair<>(List.of(), List.of());
            }

            JSONObject bestItinerary = findBestItinerary(itineraries);

            JSONArray legs = bestItinerary.optJSONArray("legs");
            if (legs == null || legs.length() == 0) {
                return new Pair<>(List.of(), List.of());
            }

            List<String> simpleRoutes = new ArrayList<>();
            List<RouteSegment> detailedSegments = new ArrayList<>();

            for (int i = 0; i < legs.length(); i++) {
                JSONObject leg = legs.getJSONObject(i);
                String mode = leg.optString("mode", "");
                String routeId = leg.optString("routeId", "");
                String routeShortName = leg.optString("routeShortName", "");

                JSONObject route = leg.optJSONObject("route");
                if (route != null && routeShortName.isEmpty()) {
                    routeShortName = route.optString("shortName", "");
                }

                if ("WALK".equals(mode)) {
                    simpleRoutes.add("Walk");
                } else if (!routeShortName.isEmpty()) {
                    simpleRoutes.add(routeShortName);
                } else if (!routeId.isEmpty()) {
                    String[] parts = routeId.split("_");
                    simpleRoutes.add(parts.length > 1 ? parts[parts.length - 1] : routeId);
                } else {
                    simpleRoutes.add(mode);
                }

                try {
                    JSONObject from = leg.getJSONObject("from");
                    String fromName = from.optString("name", "Unknown");

                    JSONObject to = leg.getJSONObject("to");
                    String toName = to.optString("name", "Unknown");

                    long startTimeMillis = leg.optLong("startTime", 0);
                    long endTimeMillis = leg.optLong("endTime", 0);

                    LocalDateTime startTime = LocalDateTime.ofInstant(
                            Instant.ofEpochMilli(startTimeMillis),
                            ZoneId.systemDefault());

                    LocalDateTime endTime = LocalDateTime.ofInstant(
                            Instant.ofEpochMilli(endTimeMillis),
                            ZoneId.systemDefault());

                    int distanceMeters = (int) leg.optDouble("distance", 0);

                    int durationMinutes;
                    if ("WALK".equals(mode)) {
                        durationMinutes = Math.max(1, (int) Math.ceil(distanceMeters / 83.0));
                    } else {
                        double durationSeconds = leg.optDouble("duration", 0);
                        durationMinutes = (int) Math.ceil(durationSeconds / 60.0);
                    }

                    RouteSegment segment = new RouteSegment(
                            mode, routeId, routeShortName,
                            fromName, startTime,
                            toName, endTime,
                            durationMinutes, distanceMeters
                    );

                    detailedSegments.add(segment);
                } catch (Exception e) {
                    System.err.println("[ERROR] Failed to extract segment details: " + e.getMessage());
                }
            }

            return new Pair<>(simpleRoutes, detailedSegments);

        } catch (Exception e) {
            System.err.println("[ERROR] Failed to parse trip response: " + e.getMessage());
            return new Pair<>(List.of(), List.of());
        }
    }

    private JSONObject findBestItinerary(JSONArray itineraries) {
        JSONObject bestItinerary = itineraries.getJSONObject(0);
        int bestScore = scoreItinerary(bestItinerary);

        for (int i = 1; i < itineraries.length(); i++) {
            JSONObject itinerary = itineraries.getJSONObject(i);
            int score = scoreItinerary(itinerary);
            if (score > bestScore) {
                bestScore = score;
                bestItinerary = itinerary;
            }
        }

        return bestItinerary;
    }

    private int scoreItinerary(JSONObject itinerary) {
        int score = 0;

        int transfers = itinerary.optInt("transfers", 0);
        score += (5 - transfers) * 10;

        double durationSec = itinerary.optDouble("duration", 0);
        double durationMin = durationSec / 60.0;
        score += Math.max(0, 100 - (int)(durationMin / 2));

        double walkDistance = itinerary.optDouble("walkDistance", 0);
        score += Math.max(0, 50 - (int)(walkDistance / 100));

        JSONArray legs = itinerary.optJSONArray("legs");
        if (legs != null) {
            for (int i = 0; i < legs.length(); i++) {
                JSONObject leg = legs.getJSONObject(i);
                String routeId = leg.optString("routeId", "");
                if (routeId.contains("BKK_5") || routeId.contains("M")) {
                    score += 10;
                    break;
                }
            }
        }

        return score;
    }

    /**
     * Megállókat keres a megadott koordináták közelében
     *
     * @param lat    Szélesség
     * @param lon    Hosszúság
     * @param radius Keresési sugár méterben
     * @return Future, amely a közeli megállók listáját tartalmazza
     */
    public CompletableFuture<List<?>> searchByCoordinates(double lat, double lon, int radius) {
        String latStr = String.format(Locale.US, "%.6f", lat);
        String lonStr = String.format(Locale.US, "%.6f", lon);

        String url = String.format("%s/api/where/stops-for-location.json?lat=%s&lon=%s&radius=%d&key=%s&version=%s&appVersion=%s",
                BASE_URL, latStr, lonStr, radius, apiKey, VERSION, APP_VERSION);

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .GET()
                .build();

        return httpClient.sendAsync(req, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    if (response.statusCode() != 200) {
                        return Collections.emptyList();
                    }
                    return parseLocationSearch(response.body(), lat, lon);
                })
                .exceptionally(ex -> {
                    System.err.println("[ERROR] Coordinate search failed: " + ex.getMessage());
                    return Collections.emptyList();
                });
    }

    private List<Stop> parseLocationSearch(String body, double searchLat, double searchLon) {
        try {
            JSONObject root = new JSONObject(body);

            if (root.has("error")) {
                return Collections.emptyList();
            }

            if (!root.has("data")) {
                return Collections.emptyList();
            }

            JSONObject data = root.getJSONObject("data");
            JSONArray stopsArray = null;

            if (data.has("list")) {
                stopsArray = data.getJSONArray("list");
            } else if (data.has("entry") && data.getJSONObject("entry").has("stops")) {
                stopsArray = data.getJSONObject("entry").getJSONArray("stops");
            } else {
                return Collections.emptyList();
            }

            Stop closestCSStop = null;
            double minCSDistance = Double.MAX_VALUE;
            Stop closestNonCSStop = null;
            double minNonCSDistance = Double.MAX_VALUE;

            for (int i = 0; i < stopsArray.length(); i++) {
                JSONObject stopObj = stopsArray.getJSONObject(i);
                String id = stopObj.getString("id");
                String name = stopObj.getString("name");
                double lat = stopObj.getDouble("lat");
                double lon = stopObj.getDouble("lon");

                double distance = calculateDistance(searchLat, searchLon, lat, lon);

                if (id.contains("_CS")) {
                    if (distance < minCSDistance) {
                        minCSDistance = distance;
                        closestCSStop = new Stop(id, name, lat, lon);
                    }
                } else {
                    if (distance < minNonCSDistance) {
                        minNonCSDistance = distance;
                        closestNonCSStop = new Stop(id, name, lat, lon);
                    }
                }
            }

            if (closestCSStop != null && minCSDistance <= 1.0) {
                return Collections.singletonList(closestCSStop);
            } else if (closestNonCSStop != null && minNonCSDistance <= 1.0) {
                return Collections.singletonList(closestNonCSStop);
            } else {
                return Collections.emptyList();
            }
        } catch (Exception e) {
            System.err.println("[ERROR] Failed to parse location search: " + e.getMessage());
            return Collections.emptyList();
        }
    }

    private double calculateDistance(double lat1, double lon1, double lat2, double lon2) {
        final int R = 6371;

        double latDistance = Math.toRadians(lat2 - lat1);
        double lonDistance = Math.toRadians(lon2 - lon1);

        double a = Math.sin(latDistance / 2) * Math.sin(latDistance / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(lonDistance / 2) * Math.sin(lonDistance / 2);

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

        return R * c;
    }
}