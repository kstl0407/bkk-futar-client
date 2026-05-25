package projekt.futarclient.controller;

import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import projekt.futarclient.api.FutarApiClient;
import projekt.futarclient.model.*;

import java.net.URL;
import java.time.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Modality;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

import projekt.futarclient.controller.DirectionController.RouteDirection;

/**
 * Fő alkalmazás vezérlő
 */
public class MainController {
    @FXML private TextField fromSearchField;
    @FXML private ListView<Stop> fromStopsListView;
    @FXML private ListView<String> fromArrivalsList;

    @FXML private TextField toSearchField;
    @FXML private ListView<Stop> toStopsListView;
    @FXML private ListView<String> toArrivalsList;

    @FXML private TextField planResultField;

    @FXML private ToggleGroup timeTypeToggle;
    @FXML private RadioButton departureTimeRadio;
    @FXML private RadioButton arrivalTimeRadio;
    @FXML private DatePicker travelDatePicker;
    @FXML private ComboBox<String> hourComboBox;
    @FXML private ComboBox<String> minuteComboBox;
    @FXML private CheckBox useCurrentTimeCheckbox;

    @FXML private Button saveRouteButton;

    @FXML private ComboBox<FavoriteStop> favoriteStopsComboBox;
    @FXML private ComboBox<FavoriteRoute> favoriteRoutesComboBox;
    @FXML private ToggleButton fromFavoriteToggle;
    @FXML private ToggleButton toFavoriteToggle;
    @FXML private ToggleButton routeFavoriteToggle;

    private FavoritesManager favoritesManager;

    private Stop lastFromStop;
    private Stop lastToStop;
    private List<String> lastRouteLegs;
    private List<RouteSegment> lastDetailedSegments;
    private LocalDateTime lastPlanningTime;
    private boolean lastIsDeparture;

    private FutarApiClient apiClient;

    /**
     * Inicializálja a vezérlőt
     */
    @FXML
    public void initialize() {
        apiClient = new FutarApiClient("94043e23-16db-457c-9cee-fd8fc1ae28fb");
        setupEventHandlers();
        setupTimeControls();
        setupFavorites();
    }

    /**
     * Eseménykezelők beállítása
     */
    private void setupEventHandlers() {
        fromStopsListView.getSelectionModel().selectedItemProperty()
                .addListener((obs, oldS, newS) -> {
                    if (newS != null) loadArrivals(newS.getId(), fromArrivalsList);
                });

        toStopsListView.getSelectionModel().selectedItemProperty()
                .addListener((obs, oldS, newS) -> {
                    if (newS != null) loadArrivals(newS.getId(), toArrivalsList);
                });

        fromArrivalsList.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) {
                String selectedRoute = fromArrivalsList.getSelectionModel().getSelectedItem();
                if (isValidRouteSelection(selectedRoute)) {
                    String routeId = getRouteIdFromList(fromArrivalsList, selectedRoute);
                    openRouteDetails(selectedRoute, routeId);
                }
            }
        });

        toArrivalsList.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) {
                String selectedRoute = toArrivalsList.getSelectionModel().getSelectedItem();
                if (isValidRouteSelection(selectedRoute)) {
                    String routeId = getRouteIdFromList(toArrivalsList, selectedRoute);
                    openRouteDetails(selectedRoute, routeId);
                }
            }
        });
    }

    /**
     * Érvényes-e a kiválasztott járat
     */
    private boolean isValidRouteSelection(String selectedRoute) {
        return selectedRoute != null && !selectedRoute.isEmpty() &&
                !selectedRoute.equals("Loading...") &&
                !selectedRoute.equals("No routes available") &&
                !selectedRoute.startsWith("Error");
    }

    /**
     * Járat azonosító lekérése a listából
     */
    private String getRouteIdFromList(ListView<String> listView, String routeName) {
        @SuppressWarnings("unchecked")
        Map<String, String> routeIdMap = (Map<String, String>) listView.getProperties().get("routeIdMap");

        if (routeIdMap != null) {
            return routeIdMap.get(routeName);
        }
        return null;
    }

    /**
     * Időválasztó vezérlők beállítása
     */
    private void setupTimeControls() {
        travelDatePicker.setValue(LocalDate.now());

        List<String> hours = new ArrayList<>();
        for (int i = 0; i < 24; i++) {
            hours.add(String.format("%02d", i));
        }
        hourComboBox.getItems().clear();
        hourComboBox.getItems().addAll(hours);

        List<String> minutes = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            minutes.add(String.format("%02d", i));
        }
        minuteComboBox.getItems().clear();
        minuteComboBox.getItems().addAll(minutes);

        LocalTime now = LocalTime.now();
        String currentHour = String.format("%02d", now.getHour());
        String currentMinute = String.format("%02d", now.getMinute());

        hourComboBox.setValue(currentHour);
        minuteComboBox.setValue(currentMinute);

        useCurrentTimeCheckbox.selectedProperty().addListener((obs, oldVal, newVal) -> {
            boolean useCustomTime = !newVal;

            travelDatePicker.setDisable(!useCustomTime);
            hourComboBox.setDisable(!useCustomTime);
            minuteComboBox.setDisable(!useCustomTime);
            departureTimeRadio.setDisable(!useCustomTime);
            arrivalTimeRadio.setDisable(!useCustomTime);
        });

        boolean useCustomTime = !useCurrentTimeCheckbox.isSelected();
        travelDatePicker.setDisable(!useCustomTime);
        hourComboBox.setDisable(!useCustomTime);
        minuteComboBox.setDisable(!useCustomTime);
        departureTimeRadio.setDisable(!useCustomTime);
        arrivalTimeRadio.setDisable(!useCustomTime);
    }

    /**
     * Kedvencek kezelő beállítása
     */
    private void setupFavorites() {
        favoritesManager = FavoritesManager.getInstance();
        refreshFavoriteStopsComboBox();
        refreshFavoriteRoutesComboBox();
        setupFavoriteToggleListeners();
    }

    /**
     * Kedvenc gomb eseménykezelők beállítása
     */
    private void setupFavoriteToggleListeners() {
        fromStopsListView.getSelectionModel().selectedItemProperty()
                .addListener((obs, oldS, newS) -> {
                    if (newS != null) {
                        updateFromFavoriteToggle(newS);
                    }
                });

        toStopsListView.getSelectionModel().selectedItemProperty()
                .addListener((obs, oldS, newS) -> {
                    if (newS != null) {
                        updateToFavoriteToggle(newS);
                    }
                });
    }

    /**
     * Honnan megálló keresése
     */
    @FXML
    private void searchFrom(ActionEvent e) {
        String query = fromSearchField.getText().trim();
        if (query.isEmpty()) return;

        if (isCoordinateFormat(query)) {
            try {
                double[] coords = parseCoordinates(query);
                if (coords != null) {
                    searchByCoordinates(coords[0], coords[1], fromStopsListView, fromArrivalsList);
                    return;
                }
            } catch (Exception ex) {
                // Nem érvényes koordináta, folytassuk névvel
            }
        }

        apiClient.searchStops(query)
                .thenApply(this::filterDirectionalStops)
                .thenAccept(list -> Platform.runLater(() -> {
                    fromStopsListView.getItems().setAll(list);
                    fromArrivalsList.getItems().clear();

                    if (!list.isEmpty()) {
                        fromStopsListView.getSelectionModel().select(0);
                    }
                }))
                .exceptionally(ex -> { ex.printStackTrace(); return null; });
    }

    /**
     * Hova megálló keresése
     */
    @FXML
    private void searchTo(ActionEvent e) {
        String query = toSearchField.getText().trim();
        if (query.isEmpty()) return;

        if (isCoordinateFormat(query)) {
            try {
                double[] coords = parseCoordinates(query);
                if (coords != null) {
                    searchByCoordinates(coords[0], coords[1], toStopsListView, toArrivalsList);
                    return;
                }
            } catch (Exception ex) {
                // Nem érvényes koordináta, folytassuk névvel
            }
        }

        apiClient.searchStops(query)
                .thenApply(this::filterDirectionalStops)
                .thenAccept(list -> Platform.runLater(() -> {
                    toStopsListView.getItems().setAll(list);
                    toArrivalsList.getItems().clear();

                    if (!list.isEmpty()) {
                        toStopsListView.getSelectionModel().select(0);
                    }
                }))
                .exceptionally(ex -> { ex.printStackTrace(); return null; });
    }

    /**
     * Ellenőrzi, hogy a szöveg koordináta formátumú-e
     */
    private boolean isCoordinateFormat(String input) {
        return input.matches(".*\\d+(\\.\\d+)?[,\\s]+\\d+(\\.\\d+)?.*");
    }

    /**
     * Koordináták kinyerése szövegből
     *
     * @return [szélességi, hosszúsági] koordináták vagy null ha érvénytelen
     */
    private double[] parseCoordinates(String input) {
        String cleaned = input.replaceAll("[^0-9.,\\s-]", "").trim();

        if (cleaned.matches(".*\\d+,[0-9]+,.*")) {
            cleaned = cleaned.replaceAll("(\\d+),(\\d+)", "$1#$2");
            cleaned = cleaned.replace(",", " ");
            cleaned = cleaned.replace("#", ".");
        } else {
            cleaned = cleaned.replace(",", " ");
        }

        cleaned = cleaned.replaceAll("\\s+", " ");
        String[] parts = cleaned.split(" ");

        if (parts.length == 1 && parts[0].contains(".")) {
            String[] dots = parts[0].split("\\.");
            if (dots.length >= 4) {
                String lat = dots[0] + "." + dots[1];
                String lon = dots[2] + "." + dots[3];
                parts = new String[] { lat, lon };
            }
        }

        if (parts.length != 2) {
            return null;
        }

        try {
            double lat = Double.parseDouble(parts[0].trim());
            double lon = Double.parseDouble(parts[1].trim());

            boolean inBudapestRange = (lat >= 47.0 && lat <= 48.0 && lon >= 18.5 && lon <= 20.0);

            if (!inBudapestRange) {
                if (lon >= 47.0 && lon <= 48.0 && lat >= 18.5 && lat <= 20.0) {
                    return new double[] { lon, lat };
                }

                if (lat >= -90 && lat <= 90 && lon >= -180 && lon <= 180) {
                    return new double[] { lat, lon };
                } else {
                    return null;
                }
            }

            return new double[] { lat, lon };
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Megállók keresése koordináták alapján
     */
    private void searchByCoordinates(double lat, double lon, ListView<Stop> targetListView, ListView<String> arrivalsListView) {
        Platform.runLater(() -> {
            targetListView.getItems().clear();
            targetListView.getItems().add(new Stop("searching", "Keresés koordináták alapján...", 0, 0));
        });

        int radius = 500;

        apiClient.searchByCoordinates(lat, lon, radius)
                .thenAccept(stopsResult -> Platform.runLater(() -> {
                    if (stopsResult.isEmpty()) {
                        // ...
                    } else {
                        @SuppressWarnings("unchecked")
                        List<Stop> typedStops = (List<Stop>) stopsResult;

                        typedStops.sort((a, b) -> {
                            double distA = calculateDistance(lat, lon, a.getLat(), a.getLon());
                            double distB = calculateDistance(lat, lon, b.getLat(), b.getLon());
                            return Double.compare(distA, distB);
                        });

                        targetListView.getItems().clear();
                        targetListView.getItems().addAll(typedStops);
                        arrivalsListView.getItems().clear();
                        targetListView.getSelectionModel().select(0);
                    }
                }))
                .exceptionally(ex -> {
                    ex.printStackTrace();
                    Platform.runLater(() -> {
                        targetListView.getItems().clear();
                        targetListView.getItems().add(new Stop("error",
                                "Hiba történt a keresés során: " + ex.getMessage(), 0, 0));
                    });
                    return null;
                });
    }

    /**
     * Távolság számítása két koordináta között kilométerben
     */
    private double calculateDistance(double lat1, double lon1, double lat2, double lon2) {
        double dx = (lat2 - lat1) * 111.0;
        double dy = (lon2 - lon1) * Math.cos(Math.toRadians(lat1)) * 111.0;
        return Math.sqrt(dx * dx + dy * dy);
    }

    /**
     * Járatok betöltése egy megállóhoz
     */
    private void loadArrivals(String stopId, ListView<String> target) {
        Platform.runLater(() -> target.getItems().clear());
        Platform.runLater(() -> target.getItems().add("Loading..."));

        List<String> variantsToCheck = new ArrayList<>();
        variantsToCheck.add(stopId);

        if (stopId.startsWith("BKK_CS")) {
            String baseId = stopId;
            if (baseId.contains("F")) {
                baseId = baseId.substring(0, baseId.indexOf("F"));
            }

            String variant1 = baseId + "F01";
            String variant2 = baseId + "F02";

            if (!variant1.equals(stopId)) {
                variantsToCheck.add(variant1);
            }
            if (!variant2.equals(stopId)) {
                variantsToCheck.add(variant2);
            }
        }

        Set<String> allRouteIds = new HashSet<>();
        List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (String variantId : variantsToCheck) {
            CompletableFuture<Void> future = apiClient.getArrivalsForStop(variantId)
                    .thenAccept(routeIds -> {
                        synchronized (allRouteIds) {
                            for (Object routeId : routeIds) {
                                allRouteIds.add((String) routeId);
                            }
                        }
                    })
                    .exceptionally(ex -> {
                        return null;
                    });

            futures.add(future);
        }

        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                .thenCompose(v -> {
                    List<String> routeIdsList = new ArrayList<>(allRouteIds);

                    Map<String, String> routeIdMap = new HashMap<>();

                    return apiClient.getRouteNames(routeIdsList)
                            .thenApply(routeNames -> {
                                for (int i = 0; i < routeNames.size(); i++) {
                                    if (i < routeIdsList.size()) {
                                        routeIdMap.put(routeNames.get(i), routeIdsList.get(i));
                                    }
                                }

                                List<String> sortedRoutes = new ArrayList<>(routeNames);
                                Collections.sort(sortedRoutes, (a, b) -> {
                                    if (a.startsWith("M") && !b.startsWith("M")) return -1;
                                    if (!a.startsWith("M") && b.startsWith("M")) return 1;

                                    try {
                                        String numA = a.replaceAll("[^0-9]", "");
                                        String numB = b.replaceAll("[^0-9]", "");

                                        if (!numA.isEmpty() && !numB.isEmpty()) {
                                            int intA = Integer.parseInt(numA);
                                            int intB = Integer.parseInt(numB);
                                            return Integer.compare(intA, intB);
                                        }
                                    } catch (NumberFormatException e) {
                                        // Ignore
                                    }

                                    return a.compareTo(b);
                                });

                                return new Object[] { sortedRoutes, routeIdMap };
                            });
                })
                .thenAccept(result -> {
                    @SuppressWarnings("unchecked")
                    List<String> sortedRoutes = (List<String>) ((Object[]) result)[0];

                    @SuppressWarnings("unchecked")
                    Map<String, String> routeIdMap = (Map<String, String>) ((Object[]) result)[1];

                    Platform.runLater(() -> {
                        target.getProperties().put("routeIdMap", routeIdMap);

                        target.getItems().clear();
                        if (sortedRoutes.isEmpty()) {
                            target.getItems().add("No routes available");
                        } else {
                            target.getItems().addAll(sortedRoutes);
                        }
                    });
                })
                .exceptionally(ex -> {
                    ex.printStackTrace();
                    Platform.runLater(() -> {
                        target.getItems().clear();
                        target.getItems().add("Error loading arrivals: " + ex.getMessage());
                    });
                    return null;
                });
    }

    /**
     * Megállók szűrése irány szerint
     */
    private List<Stop> filterDirectionalStops(List<Stop> allStops) {
        List<Stop> csStops = new ArrayList<>();
        List<Stop> areaStops = new ArrayList<>();

        for (Stop stop : allStops) {
            String id = stop.getId();
            if (id != null) {
                if (id.startsWith("BKK_CS")) {
                    csStops.add(stop);
                } else if (id.startsWith("AREA_")) {
                    areaStops.add(stop);
                }
            }
        }

        Map<String, List<Stop>> csStopsByName = new HashMap<>();
        for (Stop stop : csStops) {
            String name = stop.getName();
            if (!csStopsByName.containsKey(name)) {
                csStopsByName.put(name, new ArrayList<>());
            }
            csStopsByName.get(name).add(stop);
        }

        List<Stop> dedupedCsStops = new ArrayList<>();
        for (Map.Entry<String, List<Stop>> entry : csStopsByName.entrySet()) {
            List<Stop> stopsForName = entry.getValue();

            if (stopsForName.size() > 1) {
                dedupedCsStops.add(stopsForName.get(0));
            } else {
                dedupedCsStops.add(stopsForName.get(0));
            }
        }

        List<Stop> result = new ArrayList<>();
        result.addAll(dedupedCsStops);
        result.addAll(areaStops);

        if (result.isEmpty()) {
            return allStops;
        }

        return result;
    }

    /**
     * Kiválasztott dátum és idő lekérdezése az utazástervezéshez
     */
    private LocalDateTime getSelectedDateTime() {
        if (useCurrentTimeCheckbox.isSelected()) {
            return null;
        }

        LocalDate date = travelDatePicker.getValue();
        if (date == null) {
            date = LocalDate.now();
        }

        int hour = 0;
        int minute = 0;

        try {
            hour = Integer.parseInt(hourComboBox.getValue());
        } catch (NumberFormatException e) {
            hour = LocalTime.now().getHour();
        }

        try {
            minute = Integer.parseInt(minuteComboBox.getValue());
        } catch (NumberFormatException e) {
            minute = LocalTime.now().getMinute();
        }

        return LocalDateTime.of(date, LocalTime.of(hour, minute));
    }

    /**
     * Ellenőrzi, hogy indulási idő van-e kiválasztva
     */
    private boolean isDepartureTime() {
        return departureTimeRadio.isSelected();
    }

    /**
     * Útvonal tervezése
     */
    @FXML
    private void planRoute() {
        Stop from = fromStopsListView.getSelectionModel().getSelectedItem();
        Stop to = toStopsListView.getSelectionModel().getSelectedItem();
        if (from == null || to == null) {
            planResultField.setText("Válasszon ki két megállót!");
            saveRouteButton.setDisable(true);
            return;
        }

        updateRouteFavoriteToggle(from, to);

        LocalDateTime dateTime = getSelectedDateTime();
        boolean isDeparture = isDepartureTime();

        apiClient.planTrip(from, to, dateTime, isDeparture)
                .thenAccept(result -> {
                    List<String> simpleRoutes = result.getKey();
                    List<RouteSegment> detailedSegments = result.getValue();

                    List<String> bkkCodes = new ArrayList<>();
                    for (String leg : simpleRoutes) {
                        if (leg.startsWith("BKK_")) {
                            bkkCodes.add(leg);
                        }
                    }

                    if (!bkkCodes.isEmpty()) {
                        apiClient.getRouteNames(bkkCodes)
                                .thenAccept(routeNames -> {
                                    Map<String, String> nameMap = new HashMap<>();
                                    for (int i = 0; i < bkkCodes.size(); i++) {
                                        nameMap.put(bkkCodes.get(i), routeNames.get(i));
                                    }

                                    List<String> namedLegs = new ArrayList<>();
                                    for (String leg : simpleRoutes) {
                                        if (nameMap.containsKey(leg)) {
                                            namedLegs.add(nameMap.get(leg));
                                        } else {
                                            namedLegs.add(leg);
                                        }
                                    }

                                    finalizeRoutePlan(namedLegs, detailedSegments, from, to, dateTime, isDeparture);
                                })
                                .exceptionally(ex -> {
                                    finalizeRoutePlan(simpleRoutes, detailedSegments, from, to, dateTime, isDeparture);
                                    return null;
                                });
                    } else {
                        finalizeRoutePlan(simpleRoutes, detailedSegments, from, to, dateTime, isDeparture);
                    }
                })
                .exceptionally(ex -> {
                    ex.printStackTrace();
                    Platform.runLater(() -> {
                        planResultField.setText("Hiba: " + ex.getMessage());
                        saveRouteButton.setDisable(true);
                    });
                    return null;
                });
    }

    /**
     * Útvonalterv véglegesítése
     */
    private void finalizeRoutePlan(List<String> legs, List<RouteSegment> segments,
                                   Stop from, Stop to,
                                   LocalDateTime dateTime, boolean isDeparture) {
        Platform.runLater(() -> {
            if (legs.isEmpty()) {
                planResultField.setText("Nem talált útvonal");
                saveRouteButton.setDisable(true);
                lastFromStop = null;
                lastToStop = null;
                lastRouteLegs = null;
                lastDetailedSegments = null;
                lastPlanningTime = null;
                lastIsDeparture = false;
                return;
            }

            List<String> mergedLegs = mergeConsecutiveWalks(legs);
            planResultField.setText(String.join(" → ", mergedLegs));

            lastFromStop = from;
            lastToStop = to;
            lastRouteLegs = mergedLegs;
            lastDetailedSegments = segments;
            lastPlanningTime = dateTime;
            lastIsDeparture = isDeparture;

            saveRouteButton.setDisable(false);
        });
    }

    /**
     * Egymást követő séta szakaszok összevonása
     */
    private List<String> mergeConsecutiveWalks(List<String> legs) {
        if (legs == null || legs.isEmpty()) {
            return new ArrayList<>();
        }

        if (legs.size() == 1) {
            return new ArrayList<>(legs);
        }

        List<String> result = new ArrayList<>();
        boolean previousWasWalk = false;

        for (String leg : legs) {
            if ("Walk".equals(leg)) {
                if (!previousWasWalk) {
                    result.add(leg);
                    previousWasWalk = true;
                }
            } else {
                result.add(leg);
                previousWasWalk = false;
            }
        }

        return result;
    }

    /**
     * Útvonal mentése
     */
    @FXML
    private void saveRoute() {
        if (lastFromStop == null || lastToStop == null || lastRouteLegs == null || lastRouteLegs.isEmpty()) {
            showError("Nincs menthető útvonal");
            return;
        }

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Útvonal mentése");

        String filename = "utvonal_" +
                lastFromStop.getName().replaceAll("\\s+", "_") +
                "_" +
                lastToStop.getName().replaceAll("\\s+", "_") +
                ".txt";

        fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Text Files", "*.txt"));
        fileChooser.setInitialFileName(filename);

        Stage stage = (Stage) saveRouteButton.getScene().getWindow();
        File file = fileChooser.showSaveDialog(stage);

        if (file != null) {
            try {
                Path filepath = file.toPath();
                Path savedPath;

                if (lastDetailedSegments != null && !lastDetailedSegments.isEmpty()) {
                    savedPath = RouteSaver.saveDetailedRouteToTextFile(
                            lastFromStop, lastToStop, lastDetailedSegments,
                            lastPlanningTime, lastIsDeparture, filepath);
                } else {
                    savedPath = RouteSaver.saveRouteToTextFile(
                            lastFromStop, lastToStop, lastRouteLegs,
                            lastPlanningTime, lastIsDeparture, filepath);
                }

                showInfo("Útvonal mentve: " + savedPath.toString());
            } catch (IOException e) {
                showError("Hiba történt a mentés során: " + e.getMessage());
                e.printStackTrace();
            }
        }
    }

    /**
     * Hiba üzenet megjelenítése
     */
    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Hiba");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    /**
     * Információs üzenet megjelenítése
     */
    private void showInfo(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Információ");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    /**
     * Kedvenc megállók frissítése a legördülő listában
     */
    private void refreshFavoriteStopsComboBox() {
        ObservableList<FavoriteStop> favoriteStops =
                FXCollections.observableArrayList(favoritesManager.getFavoriteStops());
        favoriteStopsComboBox.setItems(favoriteStops);
    }

    /**
     * Kedvenc útvonalak frissítése a legördülő listában
     */
    private void refreshFavoriteRoutesComboBox() {
        ObservableList<FavoriteRoute> favoriteRoutes =
                FXCollections.observableArrayList(favoritesManager.getFavoriteRoutes());
        favoriteRoutesComboBox.setItems(favoriteRoutes);
    }

    /**
     * Kedvenc gombok állapotának frissítése
     */
    private void updateFavoriteToggleButtons() {
        fromFavoriteToggle.setDisable(true);
        toFavoriteToggle.setDisable(true);
        routeFavoriteToggle.setDisable(true);

        Stop fromStop = fromStopsListView.getSelectionModel().getSelectedItem();
        if (fromStop != null) {
            updateFromFavoriteToggle(fromStop);
        }

        Stop toStop = toStopsListView.getSelectionModel().getSelectedItem();
        if (toStop != null) {
            updateToFavoriteToggle(toStop);
        }

        if (fromStop != null && toStop != null) {
            routeFavoriteToggle.setDisable(false);
            updateRouteFavoriteToggle(fromStop, toStop);
        }
    }

    /**
     * "Honnan" kedvenc gomb frissítése
     */
    private void updateFromFavoriteToggle(Stop stop) {
        fromFavoriteToggle.setDisable(false);
        boolean isFavorite = favoritesManager.isStopFavorite(stop.getId());
        fromFavoriteToggle.setSelected(isFavorite);
    }

    /**
     * "Hova" kedvenc gomb frissítése
     */
    private void updateToFavoriteToggle(Stop stop) {
        toFavoriteToggle.setDisable(false);
        boolean isFavorite = favoritesManager.isStopFavorite(stop.getId());
        toFavoriteToggle.setSelected(isFavorite);
    }

    /**
     * Útvonal kedvenc gomb frissítése
     */
    private void updateRouteFavoriteToggle(Stop fromStop, Stop toStop) {
        routeFavoriteToggle.setDisable(false);

        boolean isFavorite = favoritesManager.getFavoriteRoutes().stream()
                .anyMatch(fr ->
                        fr.getFromStop().getId().equals(fromStop.getId()) &&
                                fr.getToStop().getId().equals(toStop.getId()));

        routeFavoriteToggle.setSelected(isFavorite);
    }

    /**
     * "Honnan" megálló kedvenc állapot váltása
     */
    @FXML
    private void toggleFromFavorite() {
        Stop selectedStop = fromStopsListView.getSelectionModel().getSelectedItem();
        if (selectedStop == null) {
            return;
        }

        boolean isNowFavorite = fromFavoriteToggle.isSelected();

        if (isNowFavorite) {
            boolean added = favoritesManager.addFavoriteStop(selectedStop);
            if (!added) {
                fromFavoriteToggle.setSelected(true);
            }
        } else {
            favoritesManager.removeFavoriteStop(selectedStop.getId());
        }

        refreshFavoriteStopsComboBox();
    }

    /**
     * "Hova" megálló kedvenc állapot váltása
     */
    @FXML
    private void toggleToFavorite() {
        Stop selectedStop = toStopsListView.getSelectionModel().getSelectedItem();
        if (selectedStop == null) {
            return;
        }

        boolean isNowFavorite = toFavoriteToggle.isSelected();

        if (isNowFavorite) {
            boolean added = favoritesManager.addFavoriteStop(selectedStop);
            if (!added) {
                toFavoriteToggle.setSelected(true);
            }
        } else {
            favoritesManager.removeFavoriteStop(selectedStop.getId());
        }

        refreshFavoriteStopsComboBox();
    }

    /**
     * Útvonal kedvenc állapot váltása
     */
    @FXML
    private void toggleRouteFavorite() {
        Stop fromStop = fromStopsListView.getSelectionModel().getSelectedItem();
        Stop toStop = toStopsListView.getSelectionModel().getSelectedItem();

        if (fromStop == null || toStop == null) {
            return;
        }

        boolean isNowFavorite = routeFavoriteToggle.isSelected();

        if (isNowFavorite) {
            TextInputDialog dialog = new TextInputDialog(fromStop.getName() + " → " + toStop.getName());
            dialog.setTitle("Kedvenc útvonal");
            dialog.setHeaderText("Adjon nevet a kedvenc útvonalnak");
            dialog.setContentText("Név:");

            Optional<String> result = dialog.showAndWait();
            if (result.isPresent()) {
                String name = result.get().trim();
                if (name.isEmpty()) {
                    name = fromStop.getName() + " → " + toStop.getName();
                }

                boolean added = favoritesManager.addFavoriteRoute(fromStop, toStop, name);
                if (!added) {
                    routeFavoriteToggle.setSelected(true);
                }
            } else {
                routeFavoriteToggle.setSelected(false);
                return;
            }
        } else {
            List<FavoriteRoute> routes = favoritesManager.getFavoriteRoutes();
            for (int i = 0; i < routes.size(); i++) {
                FavoriteRoute route = routes.get(i);
                if (route.getFromStop().getId().equals(fromStop.getId()) &&
                        route.getToStop().getId().equals(toStop.getId())) {
                    favoritesManager.removeFavoriteRoute(i);
                    break;
                }
            }
        }

        refreshFavoriteRoutesComboBox();
    }

    /**
     * Kedvenc megálló betöltése
     */
    @FXML
    private void loadFavoriteStop() {
        FavoriteStop selectedFavorite = favoriteStopsComboBox.getValue();
        if (selectedFavorite == null) {
            return;
        }

        Stop stop = selectedFavorite.getStop();

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Kedvenc betöltése");
        alert.setHeaderText("Hova szeretné betölteni a megállót?");
        alert.setContentText("Válasszon célt:");

        ButtonType fromButton = new ButtonType("Honnan");
        ButtonType toButton = new ButtonType("Hova");
        ButtonType cancelButton = ButtonType.CANCEL;

        alert.getButtonTypes().setAll(fromButton, toButton, cancelButton);

        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent()) {
            if (result.get() == fromButton) {
                loadStopToFromSide(stop);
            } else if (result.get() == toButton) {
                loadStopToToSide(stop);
            }
        }
    }

    /**
     * Kedvenc útvonal betöltése
     */
    @FXML
    private void loadFavoriteRoute() {
        FavoriteRoute selectedRoute = favoriteRoutesComboBox.getValue();
        if (selectedRoute == null) {
            return;
        }

        loadFavoriteRoute(selectedRoute);
    }

    /**
     * Kedvenc útvonal betöltése (FavoritesManagerController által hívva)
     */
    public void loadFavoriteRoute(FavoriteRoute route) {
        loadStopToFromSide(route.getFromStop());
        loadStopToToSide(route.getToStop());
        updateRouteFavoriteToggle(route.getFromStop(), route.getToStop());
        planRoute();
    }

    /**
     * Megálló betöltése a "Honnan" oldalra
     */
    public void loadStopToFromSide(Stop stop) {
        fromSearchField.clear();
        fromStopsListView.getItems().clear();
        fromArrivalsList.getItems().clear();

        fromStopsListView.getItems().add(stop);
        fromStopsListView.getSelectionModel().select(0);

        loadArrivals(stop.getId(), fromArrivalsList);
        updateFromFavoriteToggle(stop);
    }

    /**
     * Megálló betöltése a "Hova" oldalra
     */
    public void loadStopToToSide(Stop stop) {
        toSearchField.clear();
        toStopsListView.getItems().clear();
        toArrivalsList.getItems().clear();

        toStopsListView.getItems().add(stop);
        toStopsListView.getSelectionModel().select(0);

        loadArrivals(stop.getId(), toArrivalsList);
        updateToFavoriteToggle(stop);
    }

    /**
     * Kedvencek kezelő megnyitása
     */
    @FXML
    private void openFavoritesManager() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/projekt/futarclient/favorites-manager.fxml"));
            Parent root = loader.load();

            FavoritesController controller = loader.getController();
            controller.setMainController(this);
            controller.initialize(); // Make sure tables are populated

            Stage stage = new Stage();
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setTitle("Kedvencek kezelése");
            stage.setScene(new Scene(root));
            stage.setMinWidth(600);
            stage.setMinHeight(400);
            stage.show();
        } catch (IOException e) {
            e.printStackTrace();
            showError("Hiba történt a Kedvencek kezelése ablak megnyitásakor: " + e.getMessage());
        }
    }

    /**
     * Kedvencek frissítése
     * FavoritesManagerController által hívva
     */
    public void refreshFavorites() {
        refreshFavoriteStopsComboBox();
        refreshFavoriteRoutesComboBox();
        updateFavoriteToggleButtons();
    }

    /**
     * Járat részletek megnyitása
     */
    private void openRouteDetails(String routeShortName, String routeId) {
        try {
            String cleanRouteShortName = routeShortName.trim();

            String actualRouteId = "";
            if (routeId == null) {
                actualRouteId = convertShortNameToBkkId(cleanRouteShortName);
            } else {
                actualRouteId = routeId;
            }

            String fxmlPath = "/projekt/futarclient/direction-dialog.fxml";
            URL directionFxmlUrl = getClass().getResource(fxmlPath);

            if (directionFxmlUrl == null) {
                throw new IOException("Cannot find FXML at path: " + fxmlPath);
            }

            FXMLLoader dirLoader = new FXMLLoader(directionFxmlUrl);
            Parent dirRoot = dirLoader.load();

            DirectionController dirController = dirLoader.getController();

            Stage dirStage = new Stage();
            dirStage.setTitle("Válassz irányt: " + cleanRouteShortName);
            dirStage.initModality(Modality.APPLICATION_MODAL);
            dirStage.setScene(new Scene(dirRoot));

            CompletableFuture<RouteDirection> selectionFuture =
                    dirController.loadRouteDirections(actualRouteId, cleanRouteShortName);

            String finalActualRouteId = actualRouteId;
            selectionFuture.thenAccept(selectedDirection -> {
                if (selectedDirection != null) {
                    Platform.runLater(() -> {
                        try {
                            String detailsFxmlPath = "/projekt/futarclient/route-details-view.fxml";
                            URL detailsFxmlUrl = getClass().getResource(detailsFxmlPath);

                            if (detailsFxmlUrl == null) {
                                throw new IOException("Cannot find FXML at path: " + detailsFxmlPath);
                            }

                            FXMLLoader detailLoader = new FXMLLoader(detailsFxmlUrl);
                            Parent detailRoot = detailLoader.load();

                            RouteController detailController = detailLoader.getController();

                            if (selectedDirection.getPatternData() != null) {
                                detailController.loadRouteWithPattern(
                                        finalActualRouteId,
                                        cleanRouteShortName,
                                        selectedDirection.getPatternData()
                                );
                            } else {
                                detailController.loadRoute(finalActualRouteId, cleanRouteShortName);
                            }

                            Stage detailStage = new Stage();
                            detailStage.setTitle("Járat részletei: " + cleanRouteShortName +
                                    " - " + selectedDirection.getDescription());
                            detailStage.setScene(new Scene(detailRoot, 700, 500));
                            detailStage.show();

                        } catch (IOException e) {
                            e.printStackTrace();
                            showError("Hiba történt a járat részletek megnyitásakor: " + e.getMessage());
                        }
                    });
                }
            });

            dirStage.showAndWait();

        } catch (IOException e) {
            e.printStackTrace();
            showError("Hiba történt az irányválasztó megnyitásakor: " + e.getMessage());
        }
    }

    /**
     * Járat rövid név konvertálása BKK azonosítóra
     */
    private String convertShortNameToBkkId(String shortName) {
        if (shortName.startsWith("BKK_")) {
            return shortName;
        }

        try {
            if (shortName.startsWith("M")) {
                String metroNumber = shortName.substring(1);
                return "BKK_5" + metroNumber + "00";
            }

            if (shortName.matches("\\d+")) {
                int number = Integer.parseInt(shortName);

                if (number >= 900 && number <= 999) {
                    String lastTwoDigits = String.format("%02d", number % 100);
                    return "BKK_9" + lastTwoDigits;
                }

                if (number < 100) {
                    return "BKK_3" + String.format("%03d", number * 10);
                }

                return "BKK_" + number + "0";
            }
        } catch (NumberFormatException e) {
            // Not a number
        }

        return "BKK_" + shortName;
    }
}