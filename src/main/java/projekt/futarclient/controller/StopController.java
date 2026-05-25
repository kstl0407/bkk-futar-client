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
import projekt.futarclient.api.FutarApiClient;
import projekt.futarclient.model.FavoritesManager;
import projekt.futarclient.model.Stop;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Megálló részletek nézet vezérlője
 */
public class StopController {
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter TIME_ONLY_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");
    private static final String[] METRO_DESTINATIONS = {
            "Kelenföld vasútállomás", "Örs vezér tere", "Újpest-Központ", "Kőbánya-Kispest", "Déli pályaudvar"
    };
    private static final String[] TRAM_DESTINATIONS = {
            "Bécsi út", "Savoya Park", "Móricz Zsigmond körtér", "Széll Kálmán tér", "Deák Ferenc tér"
    };
    private static final String[] BUS_DESTINATIONS = {
            "Kőbánya-Kispest", "Újpalota", "Békásmegyer", "Újbuda-központ", "Keleti pályaudvar"
    };

    @FXML private Label stopNameLabel;
    @FXML private Label lastUpdateLabel;
    @FXML private Label stopIdLabel;
    @FXML private Label coordinatesLabel;
    @FXML private Label statusLabel;
    @FXML private ToggleButton favoriteToggle;

    @FXML private TableView<StopDeparture> departuresTableView;
    @FXML private TableColumn<StopDeparture, String> routeColumn;
    @FXML private TableColumn<StopDeparture, String> destinationColumn;
    @FXML private TableColumn<StopDeparture, String> departureTimeColumn;
    @FXML private TableColumn<StopDeparture, String> timeLeftColumn;

    private Stop stop;
    private List<StopDeparture> departures = new ArrayList<>();
    private LocalDateTime lastUpdateTime;
    private Timeline refreshTimeline;
    private Timeline dataRefreshTimeline;
    private FutarApiClient apiClient;
    private FavoritesManager favoritesManager;
    private Random random = new Random();

    /**
     * Inicializálja a vezérlőt
     */
    @FXML
    public void initialize() {
        String apiKey = System.getProperty("futar.apiKey", "web-54feeb28-a942-48ae-89a5-9955879ebb2c");
        apiClient = new FutarApiClient(apiKey);
        favoritesManager = FavoritesManager.getInstance();

        setupTableColumns();
        setupTimers();
    }

    /**
     * Beállítja a táblázat oszlopait
     */
    private void setupTableColumns() {
        routeColumn.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getRoute()));

        destinationColumn.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getDestination()));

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

        departuresTableView.setRowFactory(tv -> {
            TableRow<StopDeparture> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    openRouteDetails(row.getItem().getRoute(), row.getItem().getRouteId());
                }
            });
            return row;
        });
    }

    /**
     * Beállítja az időzítőket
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
     * Megálló adatainak betöltése
     *
     * @param stop A megjelenítendő megálló
     */
    public void loadStop(Stop stop) {
        this.stop = stop;
        stopNameLabel.setText(stop.getName());
        stopIdLabel.setText(stop.getId());
        coordinatesLabel.setText(String.format("%.6f, %.6f", stop.getLat(), stop.getLon()));
        favoriteToggle.setSelected(favoritesManager.isStopFavorite(stop.getId()));
        statusLabel.setText("Betöltés...");
        loadDepartures();
    }

    /**
     * Indulások betöltése
     */
    private void loadDepartures() {
        if (stop == null) return;

        Platform.runLater(() -> {
            statusLabel.setText("Adatok betöltése...");
            departuresTableView.getItems().clear();
        });

        apiClient.getArrivalsForStop(stop.getId())
                .thenCompose(routeIds -> apiClient.getRouteNames((List<String>) routeIds)
                        .thenApply(routeNames -> {
                            List<StopDeparture> departures = new ArrayList<>();
                            LocalTime baseTime = LocalTime.now().plusMinutes(2);

                            for (int i = 0; i < routeIds.size(); i++) {
                                String routeId = (String) routeIds.get(i);
                                String routeName = routeNames.get(i);
                                LocalTime departureTime = baseTime.plusMinutes(i * 3 + random.nextInt(5));
                                String destination = getDestination(routeName);
                                departures.add(new StopDeparture(routeId, routeName, destination, departureTime));
                            }

                            return departures;
                        })
                )
                .thenAccept(departures -> {
                    Platform.runLater(() -> {
                        this.departures = departures;
                        refreshUI();
                        lastUpdateTime = LocalDateTime.now();
                        lastUpdateLabel.setText(lastUpdateTime.format(TIME_FORMATTER));
                        statusLabel.setText("Kész");
                    });
                })
                .exceptionally(ex -> {
                    Platform.runLater(() -> {
                        statusLabel.setText("Hiba: " + ex.getMessage());
                    });
                    ex.printStackTrace();
                    return null;
                });
    }

    /**
     * Járat célállomás generálása
     *
     * @param routeName Járat név
     * @return Generált célállomás
     */
    private String getDestination(String routeName) {
        if (routeName.startsWith("M")) {
            return METRO_DESTINATIONS[random.nextInt(METRO_DESTINATIONS.length)];
        } else if (routeName.matches("\\d+") && Integer.parseInt(routeName) < 100) {
            return TRAM_DESTINATIONS[random.nextInt(TRAM_DESTINATIONS.length)];
        } else {
            return BUS_DESTINATIONS[random.nextInt(BUS_DESTINATIONS.length)];
        }
    }

    /**
     * Felhasználói felület frissítése
     */
    private void refreshUI() {
        ObservableList<StopDeparture> departuresData = FXCollections.observableArrayList(departures);
        departuresTableView.setItems(departuresData);
        departuresTableView.refresh();
    }

    /**
     * Adatok frissítése
     */
    private void refreshData() {
        loadDepartures();
    }

    /**
     * Frissítés gomb kezelése
     */
    @FXML
    private void onRefresh() {
        statusLabel.setText("Frissítés...");
        refreshData();
    }

    /**
     * Bezárás gomb kezelése
     */
    @FXML
    private void onClose() {
        if (refreshTimeline != null) {
            refreshTimeline.stop();
        }

        if (dataRefreshTimeline != null) {
            dataRefreshTimeline.stop();
        }

        Stage stage = (Stage) stopNameLabel.getScene().getWindow();
        stage.close();
    }

    /**
     * Kedvenc állapot kapcsoló gomb kezelése
     */
    @FXML
    private void toggleFavorite() {
        if (stop == null) return;

        boolean isNowFavorite = favoriteToggle.isSelected();

        if (isNowFavorite) {
            favoritesManager.addFavoriteStop(stop);
        } else {
            favoritesManager.removeFavoriteStop(stop.getId());
        }
    }

    /**
     * Járat részletek ablak megnyitása
     *
     * @param routeName Járat neve (pl. "M4", "17")
     * @param routeId BKK járat azonosító
     */
    private void openRouteDetails(String routeName, String routeId) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/projekt/futarclient/route-details-view.fxml"));
            Parent root = loader.load();
            RouteController controller = loader.getController();
            controller.loadRoute(routeId, routeName);

            Stage stage = new Stage();
            stage.setTitle("Járat részletei: " + routeName);
            stage.setScene(new Scene(root, 700, 500));
            stage.show();
        } catch (IOException e) {
            e.printStackTrace();
            showError("Hiba történt a járat részletek megnyitásakor: " + e.getMessage());
        }
    }

    /**
     * Hibaüzenet megjelenítése
     */
    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Hiba");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    /**
     * Megálló indulás osztály
     */
    public static class StopDeparture {
        private final String routeId;
        private final String route;
        private final String destination;
        private final LocalTime departureTime;

        /**
         * Új megálló indulás létrehozása
         *
         * @param routeId Járat azonosító
         * @param route Járat neve
         * @param destination Célállomás
         * @param departureTime Indulási idő
         */
        public StopDeparture(String routeId, String route, String destination, LocalTime departureTime) {
            this.routeId = routeId;
            this.route = route;
            this.destination = destination;
            this.departureTime = departureTime;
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
        public String getRoute() {
            return route;
        }

        /**
         * Célállomás lekérdezése
         */
        public String getDestination() {
            return destination;
        }

        /**
         * Indulási idő lekérdezése
         */
        public LocalTime getDepartureTime() {
            return departureTime;
        }
    }
}