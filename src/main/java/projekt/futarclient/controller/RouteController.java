package projekt.futarclient.controller;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.json.JSONArray;
import org.json.JSONObject;
import projekt.futarclient.api.FutarApiClient;
import projekt.futarclient.model.Stop;
import projekt.futarclient.model.RouteStop;
import projekt.futarclient.model.FavoritesManager;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Járat részletek nézet vezérlője
 */
public class RouteController {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter TIME_ONLY_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    @FXML private Label routeNameLabel;
    @FXML private Label routeDestinationLabel;
    @FXML private Label lastUpdateLabel;
    @FXML private Label routeTypeLabel;
    @FXML private Label routeNumberLabel;
    @FXML private Label routePathLabel;
    @FXML private Label statusLabel;

    @FXML private TableView<RouteStop> stopsTableView;
    @FXML private TableColumn<RouteStop, String> stopNameColumn;
    @FXML private TableColumn<RouteStop, String> arrivalTimeColumn;
    @FXML private TableColumn<RouteStop, String> departureTimeColumn;
    @FXML private TableColumn<RouteStop, String> timeLeftColumn;

    private String routeId;
    private String routeShortName;
    private List<RouteStop> stops = new ArrayList<>();
    private LocalDateTime lastUpdateTime;

    private Timeline refreshTimeline;
    private Timeline dataRefreshTimeline;
    private FutarApiClient apiClient;
    private FavoritesManager favoritesManager;
    private JSONObject currentPatternData;

    /**
     * Inicializálja a vezérlőt
     */
    @FXML
    public void initialize() {
        String apiKey = System.getProperty("futar.apiKey", "94043e23-16db-457c-9cee-fd8fc1ae28fb");
        apiClient = new FutarApiClient(apiKey);
        favoritesManager = FavoritesManager.getInstance();

        setupTableColumns();
        setupTimers();
    }

    /**
     * Oszlopok beállítása a táblázatban
     */
    private void setupTableColumns() {
        stopNameColumn.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getStop().getName()));

        arrivalTimeColumn.setCellValueFactory(cellData -> {
            LocalTime arrivalTime = cellData.getValue().getArrivalTime();
            return new SimpleStringProperty(arrivalTime != null ?
                    arrivalTime.format(TIME_ONLY_FORMATTER) : "-");
        });

        departureTimeColumn.setCellValueFactory(cellData -> {
            LocalTime departureTime = cellData.getValue().getDepartureTime();
            return new SimpleStringProperty(departureTime != null ?
                    departureTime.format(TIME_ONLY_FORMATTER) : "-");
        });

        timeLeftColumn.setCellValueFactory(cellData -> {
            LocalTime departureTime = cellData.getValue().getDepartureTime();
            if (departureTime == null) {
                return new SimpleStringProperty("-");
            }

            LocalTime now = LocalTime.now();
            if (departureTime.isBefore(now)) {
                return new SimpleStringProperty("Elindult");
            }

            long minutes = ChronoUnit.MINUTES.between(now, departureTime);
            if (minutes < 1) {
                return new SimpleStringProperty("Most indul");
            } else {
                return new SimpleStringProperty(minutes + " perc múlva");
            }
        });

        stopsTableView.setRowFactory(tv -> {
            TableRow<RouteStop> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    openStopDetails(row.getItem().getStop());
                }
            });
            return row;
        });
    }

    /**
     * Időzítők beállítása
     */
    private void setupTimers() {
        refreshTimeline = new Timeline(
                new KeyFrame(Duration.seconds(10), e -> refreshUI())
        );
        refreshTimeline.setCycleCount(Animation.INDEFINITE);
        refreshTimeline.play();

        dataRefreshTimeline = new Timeline(
                new KeyFrame(Duration.seconds(60), e -> refreshData())
        );
        dataRefreshTimeline.setCycleCount(Animation.INDEFINITE);
        dataRefreshTimeline.play();
    }

    /**
     * Járat adatok betöltése
     *
     * @param routeId Járat azonosító
     * @param routeShortName Járat rövid neve
     */
    public void loadRoute(String routeId, String routeShortName) {
        this.routeId = routeId;
        this.routeShortName = routeShortName;
        routeNameLabel.setText(routeShortName);
        statusLabel.setText("Betöltés...");
        loadRouteDetails();
    }

    /**
     * Járat betöltése specifikus minta adatokkal
     *
     * @param routeId Járat azonosító
     * @param routeShortName Járat rövid neve
     * @param patternData Minta adat JSON objektum
     */
    public void loadRouteWithPattern(String routeId, String routeShortName, JSONObject patternData) {
        this.routeId = routeId;
        this.routeShortName = routeShortName;
        routeNameLabel.setText(routeShortName);
        statusLabel.setText("Betöltés...");

        boolean isVariant = patternData.has("headsign") && patternData.has("stopIds");
        if (isVariant) {
            processVariant(patternData);
        } else {
            processPattern(patternData, patternData);
        }
    }

    /**
     * Minta feldolgozása és megállók megjelenítése
     */
    private void processPattern(JSONObject pattern, JSONObject stopsObj) {
        try {
            List<RouteStop> routeStops = new ArrayList<>();
            JSONArray patternStops = pattern.getJSONArray("patternStops");
            LocalTime now = LocalTime.now();
            LocalTime baseTime = now.plusMinutes(2);

            for (int i = 0; i < patternStops.length(); i++) {
                JSONObject patternStop = patternStops.getJSONObject(i);
                String stopId = patternStop.getString("stopId");
                JSONObject stopObj = stopsObj.optJSONObject(stopId);

                if (stopObj != null) {
                    String name = stopObj.getString("name");
                    double lat = stopObj.getDouble("lat");
                    double lon = stopObj.getDouble("lon");

                    Stop stop = new Stop(stopId, name, lat, lon);
                    LocalTime arrivalTime = i == 0 ? null : baseTime.plusMinutes(i * 3);
                    LocalTime departureTime = i == patternStops.length() - 1 ? null : baseTime.plusMinutes(i * 3 + 1);

                    RouteStop routeStop = new RouteStop(stop, arrivalTime, departureTime);
                    routeStops.add(routeStop);
                }
            }

            Platform.runLater(() -> {
                stops = routeStops;
                updateRouteInfo();
                refreshUI();
                lastUpdateTime = LocalDateTime.now();
                lastUpdateLabel.setText(lastUpdateTime.format(TIME_FORMATTER));
                statusLabel.setText("Kész");

                if (!stops.isEmpty() && stops.size() > 1) {
                    String firstStop = stops.get(0).getStop().getName();
                    String lastStop = stops.get(stops.size() - 1).getStop().getName();

                    Stage stage = (Stage) routeNameLabel.getScene().getWindow();
                    stage.setTitle("Járat részletei: " + routeShortName + " - " + firstStop + " → " + lastStop);
                }
            });
        } catch (Exception e) {
            System.err.println("[ERROR] Failed to process pattern: " + e.getMessage());

            final List<RouteStop> sampleStops = createSampleStops();
            Platform.runLater(() -> {
                statusLabel.setText("Adatok hibásak, minta adatok megjelenítése");
                stops = sampleStops;
                updateRouteInfo();
                refreshUI();
                lastUpdateTime = LocalDateTime.now();
                lastUpdateLabel.setText(lastUpdateTime.format(TIME_FORMATTER));
            });
        }
    }

    /**
     * Útvonal információk frissítése a felhasználói felületen
     */
    private void updateRouteInfo() {
        String routeType = getRouteType(routeShortName, routeId);
        routeTypeLabel.setText(routeType);
        routeNumberLabel.setVisible(false);

        if (!stops.isEmpty()) {
            RouteStop lastStop = stops.get(stops.size() - 1);
            routeDestinationLabel.setText(lastStop.getStop().getName());
        }

        if (stops.size() >= 2) {
            String firstStop = stops.get(0).getStop().getName();
            String lastStop = stops.get(stops.size() - 1).getStop().getName();
            routePathLabel.setText(firstStop + " → " + lastStop);
        }
    }

    /**
     * Járat típusának meghatározása neve és azonosítója alapján
     */
    private String getRouteType(String routeName, String routeId) {
        if (routeId != null) {
            if (routeId.startsWith("BKK_5")) return "Metró";
            else if (routeId.startsWith("BKK_3")) return "Villamos";
            else if (routeId.startsWith("BKK_2")) return "Trolibusz";
            else if (routeId.startsWith("BKK_9")) return "Éjszakai busz";
        }

        if (routeName.startsWith("M")) return "Metró";
        else if (routeName.startsWith("H")) return "HÉV";
        else if (routeName.startsWith("D")) return "Hajó";
        else if (routeName.matches("\\d{1,2}") && Integer.parseInt(routeName) < 100) return "Villamos";
        else if (routeName.matches("\\d+") &&
                (routeName.startsWith("7") && routeName.length() == 2) ||
                routeName.equals("70") || routeName.equals("72") ||
                routeName.equals("74") || routeName.equals("75") ||
                routeName.equals("77") || routeName.equals("79")) return "Trolibusz";
        else if (routeName.matches("\\d+") && Integer.parseInt(routeName) >= 900) return "Éjszakai busz";
        else return "Busz";
    }

    /**
     * Felhasználói felület frissítése
     */
    private void refreshUI() {
        ObservableList<RouteStop> stopsData = FXCollections.observableArrayList(stops);
        stopsTableView.setItems(stopsData);
        stopsTableView.refresh();
    }

    /**
     * Adatok frissítése az API-ról
     */
    private void refreshData() {
        statusLabel.setText("Frissítés...");

        if (currentPatternData != null) {
            boolean isVariant = currentPatternData.has("headsign") && currentPatternData.has("stopIds");

            if (isVariant) {
                processVariant(currentPatternData);
            } else {
                processPattern(currentPatternData,currentPatternData);
            }
        } else {
            loadRouteDetails();
        }
    }

    /**
     * Járat részletek betöltése
     */
    private void loadRouteDetails() {
        Platform.runLater(() -> {
            statusLabel.setText("Adatok betöltése...");
            stopsTableView.getItems().clear();
        });

        apiClient.getRouteDetails(routeId)
                .thenAccept(json -> {
                    try {
                        JSONObject data = json.getJSONObject("data");
                        JSONObject entry = data.getJSONObject("entry");

                        if (entry.has("variants") && entry.getJSONArray("variants").length() > 0) {
                            JSONArray variants = entry.getJSONArray("variants");
                            JSONObject firstVariant = variants.getJSONObject(0);
                            currentPatternData = firstVariant;
                            processVariant(firstVariant);
                            return;
                        }

                        if (entry.has("patterns") && entry.getJSONArray("patterns").length() > 0) {
                            JSONArray patterns = entry.getJSONArray("patterns");
                            JSONObject firstPattern = patterns.getJSONObject(0);
                            currentPatternData = firstPattern;
                            processPattern(firstPattern,currentPatternData);
                            return;
                        }

                        Platform.runLater(() -> {
                            stops = createSampleStops();
                            updateRouteInfo();
                            refreshUI();
                            lastUpdateTime = LocalDateTime.now();
                            lastUpdateLabel.setText(lastUpdateTime.format(TIME_FORMATTER));
                            statusLabel.setText("Kész (minta adatok)");
                        });
                    } catch (Exception e) {
                        System.err.println("[ERROR] Failed to parse route details: " + e.getMessage());

                        final List<RouteStop> sampleStops = createSampleStops();
                        Platform.runLater(() -> {
                            statusLabel.setText("Adatok hibásak, minta adatok megjelenítése");
                            stops = sampleStops;
                            updateRouteInfo();
                            refreshUI();
                            lastUpdateTime = LocalDateTime.now();
                            lastUpdateLabel.setText(lastUpdateTime.format(TIME_FORMATTER));
                        });
                    }
                })
                .exceptionally(ex -> {
                    System.err.println("[ERROR] Failed to get route details: " + ex.getMessage());

                    final List<RouteStop> sampleStops = createSampleStops();
                    Platform.runLater(() -> {
                        statusLabel.setText("Hiba: " + ex.getMessage());
                        stops = sampleStops;
                        updateRouteInfo();
                        refreshUI();
                        lastUpdateTime = LocalDateTime.now();
                        lastUpdateLabel.setText(lastUpdateTime.format(TIME_FORMATTER));
                    });
                    return null;
                });
    }

    /**
     * Frissítés gomb eseménykezelő
     */
    @FXML
    private void onRefresh() {
        statusLabel.setText("Frissítés...");
        refreshData();
    }

    /**
     * Bezárás gomb eseménykezelő
     */
    @FXML
    private void onClose() {
        if (refreshTimeline != null) {
            refreshTimeline.stop();
        }

        if (dataRefreshTimeline != null) {
            dataRefreshTimeline.stop();
        }

        Stage stage = (Stage) routeNameLabel.getScene().getWindow();
        stage.close();
    }

    /**
     * Megálló részletek ablak megnyitása
     *
     * @param stop A megjelenítendő megálló
     */
    private void openStopDetails(Stop stop) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/projekt/futarclient/stop-details-view.fxml"));
            Parent root = loader.load();
            StopController controller = loader.getController();
            controller.loadStop(stop);

            Stage stage = new Stage();
            stage.setTitle("Megálló részletei: " + stop.getName());
            stage.setScene(new Scene(root, 600, 450));
            stage.show();
        } catch (IOException e) {
            e.printStackTrace();
            showError("Hiba történt a megálló részletek megnyitásakor: " + e.getMessage());
        }
    }

    /**
     * Hiba üzenet megjelenítése
     *
     * @param message Hiba üzenet
     */
    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Hiba");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    /**
     * Variáns feldolgozása és megállók megjelenítése
     */
    private void processVariant(JSONObject variantData) {
        apiClient.getRouteDetails(routeId)
                .thenAccept(json -> {
                    try {
                        JSONObject data = json.getJSONObject("data");
                        JSONObject references = data.getJSONObject("references");
                        JSONObject stopsObj = references.getJSONObject("stops");
                        JSONArray stopIds = variantData.getJSONArray("stopIds");

                        List<RouteStop> routeStops = new ArrayList<>();
                        JSONArray patternStops = null;
                        boolean hasPatternTimes = false;

                        if (variantData.has("patternStops")) {
                            patternStops = variantData.getJSONArray("patternStops");

                            if (patternStops.length() > 0) {
                                JSONObject firstStop = patternStops.getJSONObject(0);
                                hasPatternTimes = firstStop.has("defaultTravelTime") ||
                                        firstStop.has("defaultDwellTime");
                            }
                        }

                        if (hasPatternTimes && patternStops != null) {
                            processStopsWithAPITiming(patternStops, stopsObj, routeStops);
                        } else {
                            processStopsWithCalculatedTiming(stopIds, stopsObj, routeStops);
                        }

                        Platform.runLater(() -> {
                            stops = routeStops;
                            updateRouteInfo();
                            refreshUI();
                            lastUpdateTime = LocalDateTime.now();
                            lastUpdateLabel.setText(lastUpdateTime.format(TIME_FORMATTER));
                            statusLabel.setText("Kész");
                        });
                    } catch (Exception e) {
                        System.err.println("[ERROR] Failed to process variant: " + e.getMessage());

                        Platform.runLater(() -> {
                            statusLabel.setText("Adatok hibásak, minta adatok megjelenítése");
                            stops = createSampleStops();
                            updateRouteInfo();
                            refreshUI();
                            lastUpdateTime = LocalDateTime.now();
                            lastUpdateLabel.setText(lastUpdateTime.format(TIME_FORMATTER));
                        });
                    }
                })
                .exceptionally(ex -> {
                    System.err.println("[ERROR] Failed to get route details: " + ex.getMessage());

                    Platform.runLater(() -> {
                        statusLabel.setText("Hiba: " + ex.getMessage());
                        stops = createSampleStops();
                        updateRouteInfo();
                        refreshUI();
                        lastUpdateTime = LocalDateTime.now();
                        lastUpdateLabel.setText(lastUpdateTime.format(TIME_FORMATTER));
                    });
                    return null;
                });
    }

    /**
     * Megállók feldolgozása az API időzítés adatokkal
     */
    private void processStopsWithAPITiming(JSONArray patternStops, JSONObject stopsObj, List<RouteStop> routeStops) {
        LocalTime baseTime = LocalTime.now();
        LocalTime currentTime = baseTime.plusMinutes(2);

        for (int i = 0; i < patternStops.length(); i++) {
            JSONObject patternStop = patternStops.getJSONObject(i);
            String stopId = patternStop.getString("stopId");
            JSONObject stopObj = stopsObj.optJSONObject(stopId);
            if (stopObj == null) continue;

            String name = stopObj.getString("name");
            double lat = stopObj.getDouble("lat");
            double lon = stopObj.getDouble("lon");
            Stop stop = new Stop(stopId, name, lat, lon);

            int travelTime = patternStop.optInt("defaultTravelTime", 60);
            int dwellTime = patternStop.optInt("defaultDwellTime", 20);

            LocalTime arrivalTime, departureTime;

            if (i == 0) {
                arrivalTime = null;
                departureTime = currentTime;
            } else if (i == patternStops.length() - 1) {
                arrivalTime = currentTime;
                departureTime = null;
            } else {
                arrivalTime = currentTime;
                departureTime = currentTime.plusSeconds(dwellTime);
                currentTime = departureTime;
            }

            if (i < patternStops.length() - 1) {
                JSONObject nextStop = patternStops.getJSONObject(i + 1);
                int nextTravelTime = nextStop.optInt("defaultTravelTime", 60);
                currentTime = currentTime.plusSeconds(nextTravelTime);
            }

            RouteStop routeStop = new RouteStop(stop, arrivalTime, departureTime);
            routeStops.add(routeStop);
        }
    }

    /**
     * Megállók feldolgozása számított időzítés adatokkal
     */
    private void processStopsWithCalculatedTiming(JSONArray stopIds, JSONObject stopsObj, List<RouteStop> routeStops) {
        LocalTime baseTime = LocalTime.now();
        int randomOffset = 1 + new Random().nextInt(5);
        LocalTime firstDepartureTime = baseTime.plusMinutes(randomOffset);

        List<double[]> coordinates = new ArrayList<>();
        double totalDistance = 0;

        for (int i = 0; i < stopIds.length(); i++) {
            try {
                String stopId = stopIds.getString(i);
                JSONObject stopObj = stopsObj.optJSONObject(stopId);

                if (stopObj != null) {
                    double lat = stopObj.getDouble("lat");
                    double lon = stopObj.getDouble("lon");
                    coordinates.add(new double[]{lat, lon});

                    if (i > 0) {
                        double[] prev = coordinates.get(i-1);
                        double distance = calculateDistance(prev[0], prev[1], lat, lon);
                        totalDistance += distance;
                    }
                } else {
                    coordinates.add(new double[]{0, 0});
                }
            } catch (Exception e) {
                coordinates.add(new double[]{0, 0});
            }
        }

        double speedKmh = 18.0;

        if (routeId.startsWith("BKK_5")) {
            speedKmh = 35.0;
        } else if (routeId.startsWith("BKK_3")) {
            speedKmh = 20.0;
        } else if (routeId.startsWith("BKK_2")) {
            speedKmh = 16.0;
        }

        double speedMps = speedKmh * 1000 / 3600;
        double totalJourneySeconds = totalDistance > 0 ?
                (totalDistance * 1000) / speedMps : stopIds.length() * 60;
        totalJourneySeconds = Math.max(totalJourneySeconds, stopIds.length() * 30);

        for (int i = 0; i < stopIds.length(); i++) {
            try {
                String stopId = stopIds.getString(i);
                JSONObject stopObj = stopsObj.optJSONObject(stopId);

                if (stopObj != null) {
                    String name = stopObj.getString("name");
                    double lat = coordinates.get(i)[0];
                    double lon = coordinates.get(i)[1];

                    Stop stop = new Stop(stopId, name, lat, lon);

                    double proportion = (double) i / (stopIds.length() - 1);
                    long secondsFromStart = (long) (proportion * totalJourneySeconds);

                    LocalTime arrivalTime = null;
                    LocalTime departureTime = null;

                    if (i == 0) {
                        departureTime = firstDepartureTime;
                    } else if (i == stopIds.length() - 1) {
                        arrivalTime = firstDepartureTime.plusSeconds(secondsFromStart);
                    } else {
                        arrivalTime = firstDepartureTime.plusSeconds(secondsFromStart);
                        departureTime = arrivalTime.plusSeconds(20);
                    }

                    RouteStop routeStop = new RouteStop(stop, arrivalTime, departureTime);
                    routeStops.add(routeStop);
                }
            } catch (Exception e) {
                System.out.println("[ERROR] Error creating RouteStop for stop " + i + ": " + e.getMessage());
            }
        }
    }

    /**
     * Távolság számítása két koordináta között kilométerben
     */
    private double calculateDistance(double lat1, double lon1, double lat2, double lon2) {
        if (lat1 == 0 || lon1 == 0 || lat2 == 0 || lon2 == 0) {
            return 0.5;
        }

        final int R = 6371;

        double latDistance = Math.toRadians(lat2 - lat1);
        double lonDistance = Math.toRadians(lon2 - lon1);

        double a = Math.sin(latDistance / 2) * Math.sin(latDistance / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(lonDistance / 2) * Math.sin(lonDistance / 2);

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

        return R * c;
    }

    /**
     * Példa megállók létrehozása
     */
    private List<RouteStop> createSampleStops() {
        List<RouteStop> sampleStops = new ArrayList<>();
        LocalTime baseTime = LocalTime.now().minusMinutes(5);

        if (routeShortName.startsWith("M")) {
            addSampleStop(sampleStops, "Keleti pályaudvar", baseTime, baseTime.plusMinutes(1));
            addSampleStop(sampleStops, "Blaha Lujza tér", baseTime.plusMinutes(2), baseTime.plusMinutes(3));
            addSampleStop(sampleStops, "Astoria", baseTime.plusMinutes(4), baseTime.plusMinutes(5));
            addSampleStop(sampleStops, "Kálvin tér", baseTime.plusMinutes(6), baseTime.plusMinutes(7));
            addSampleStop(sampleStops, "Fővám tér", baseTime.plusMinutes(8), baseTime.plusMinutes(9));
            addSampleStop(sampleStops, "Szent Gellért tér", baseTime.plusMinutes(10), baseTime.plusMinutes(11));
            addSampleStop(sampleStops, "Móricz Zsigmond körtér", baseTime.plusMinutes(12), baseTime.plusMinutes(13));
            addSampleStop(sampleStops, "Újbuda-központ", baseTime.plusMinutes(14), baseTime.plusMinutes(15));
            addSampleStop(sampleStops, "Kelenföld vasútállomás", baseTime.plusMinutes(16), null);
        } else if (routeShortName.equals("4") || routeShortName.equals("6")) {
            addSampleStop(sampleStops, "Széll Kálmán tér", baseTime, baseTime.plusMinutes(1));
            addSampleStop(sampleStops, "Mechwart liget", baseTime.plusMinutes(3), baseTime.plusMinutes(4));
            addSampleStop(sampleStops, "Margit híd, budai hídfő", baseTime.plusMinutes(6), baseTime.plusMinutes(7));
            addSampleStop(sampleStops, "Jászai Mari tér", baseTime.plusMinutes(10), baseTime.plusMinutes(11));
            addSampleStop(sampleStops, "Nyugati pályaudvar", baseTime.plusMinutes(13), baseTime.plusMinutes(14));
            addSampleStop(sampleStops, "Oktogon", baseTime.plusMinutes(17), baseTime.plusMinutes(18));
            addSampleStop(sampleStops, "Blaha Lujza tér", baseTime.plusMinutes(21), baseTime.plusMinutes(22));
            addSampleStop(sampleStops, "Corvin-negyed", baseTime.plusMinutes(26), baseTime.plusMinutes(27));
            addSampleStop(sampleStops, "Móricz Zsigmond körtér", baseTime.plusMinutes(30), baseTime.plusMinutes(31));
            addSampleStop(sampleStops, "Újbuda-központ", baseTime.plusMinutes(33), null);
        } else {
            addSampleStop(sampleStops, "Keleti pályaudvar", baseTime, baseTime.plusMinutes(1));
            addSampleStop(sampleStops, "Blaha Lujza tér", baseTime.plusMinutes(4), baseTime.plusMinutes(5));
            addSampleStop(sampleStops, "Astoria", baseTime.plusMinutes(7), baseTime.plusMinutes(8));
            addSampleStop(sampleStops, "Ferenciek tere", baseTime.plusMinutes(10), baseTime.plusMinutes(11));
            addSampleStop(sampleStops, "Fővám tér", baseTime.plusMinutes(13), baseTime.plusMinutes(14));
            addSampleStop(sampleStops, "Szent Gellért tér", baseTime.plusMinutes(16), baseTime.plusMinutes(17));
            addSampleStop(sampleStops, "Móricz Zsigmond körtér", baseTime.plusMinutes(20), null);
        }

        return sampleStops;
    }

    /**
     * Példa megálló hozzáadása
     */
    private void addSampleStop(List<RouteStop> stops, String name, LocalTime arrival, LocalTime departure) {
        Stop stop = new Stop("STOP_" + stops.size(), name, 47.5 + stops.size() * 0.01, 19.0 + stops.size() * 0.01);
        RouteStop routeStop = new RouteStop(stop, arrival, departure);
        stops.add(routeStop);
    }
}