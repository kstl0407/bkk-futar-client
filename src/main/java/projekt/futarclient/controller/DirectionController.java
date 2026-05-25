package projekt.futarclient.controller;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.stage.Stage;
import org.json.JSONArray;
import org.json.JSONObject;
import projekt.futarclient.api.FutarApiClient;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Járat irányválasztó vezérlő
 */
public class DirectionController {

    @FXML private Label routeNameLabel;
    @FXML private ListView<RouteDirection> directionsListView;
    @FXML private Button selectButton;

    private FutarApiClient apiClient;
    private String routeId;
    private String routeShortName;
    private CompletableFuture<RouteDirection> selectionFuture = new CompletableFuture<>();

    /**
     * Inicializálja a vezérlőt
     */
    @FXML
    public void initialize() {
        String apiKey = System.getProperty("futar.apiKey", "web-54feeb28-a942-48ae-89a5-9955879ebb2c");
        apiClient = new FutarApiClient(apiKey);

        setupListView();
    }

    /**
     * Lista nézet beállítása
     */
    private void setupListView() {
        directionsListView.setCellFactory(param -> new ListCell<RouteDirection>() {
            @Override
            public void updateItem(RouteDirection item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(item.toString());
                }
            }
        });

        directionsListView.getSelectionModel().selectedItemProperty().addListener(
                (observable, oldValue, newValue) -> selectButton.setDisable(newValue == null));

        directionsListView.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) {
                RouteDirection selectedDirection = directionsListView.getSelectionModel().getSelectedItem();
                if (selectedDirection != null) {
                    completeSelection(selectedDirection);
                }
            }
        });
    }

    /**
     * Járat irányok betöltése
     *
     * @param routeId A BKK járat azonosító
     * @param routeShortName A járat rövid neve
     * @return Future ami visszaadja a kiválasztott irányt
     */
    public CompletableFuture<RouteDirection> loadRouteDirections(String routeId, String routeShortName) {
        this.routeId = routeId;
        this.routeShortName = routeShortName;
        routeNameLabel.setText(routeShortName);
        this.selectionFuture = new CompletableFuture<>();
        loadDirectionsFromApi();
        return selectionFuture;
    }

    /**
     * Irányok betöltése az API-ból
     */
    private void loadDirectionsFromApi() {
        directionsListView.getItems().clear();
        directionsListView.getItems().add(new RouteDirection(null, "Betöltés..."));

        apiClient.getRouteDetails(routeId)
                .thenAccept(json -> {
                    try {
                        List<RouteDirection> directions = new ArrayList<>();
                        JSONObject data = json.getJSONObject("data");
                        JSONObject entry = data.getJSONObject("entry");

                        if (entry.has("variants")) {
                            processVariants(entry, data, directions);
                        } else if (entry.has("patterns")) {
                            processPatterns(entry, data, directions);
                        } else {
                            processFromDescription(entry, directions);
                        }

                        Platform.runLater(() -> {
                            directionsListView.getItems().clear();

                            if (directions.isEmpty()) {
                                directionsListView.getItems().add(new RouteDirection(null, "Nem találhatók irányok ehhez a járathoz"));
                            } else {
                                directionsListView.getItems().addAll(directions);

                                if (directions.size() == 1 && directions.get(0).getPatternId() != null) {
                                    directionsListView.getSelectionModel().select(0);
                                    selectButton.setDisable(false);
                                }
                            }
                        });
                    } catch (Exception e) {
                        System.err.println("[ERROR] Failed to parse directions: " + e.getMessage());

                        Platform.runLater(() -> {
                            directionsListView.getItems().clear();
                            directionsListView.getItems().add(new RouteDirection(null, "Hiba: " + e.getMessage()));
                        });
                    }
                })
                .exceptionally(ex -> {
                    System.err.println("[ERROR] Failed to get directions: " + ex.getMessage());

                    Platform.runLater(() -> {
                        directionsListView.getItems().clear();
                        directionsListView.getItems().add(new RouteDirection(null, "Hiba: " + ex.getMessage()));
                    });
                    return null;
                });
    }

    /**
     * Variánsok feldolgozása
     */
    private void processVariants(JSONObject entry, JSONObject data, List<RouteDirection> directions) {
        JSONArray variants = entry.getJSONArray("variants");
        JSONObject references = data.getJSONObject("references");
        JSONObject stops = references.optJSONObject("stops");

        if (stops == null) {
            stops = new JSONObject();
        }

        for (int i = 0; i < variants.length(); i++) {
            JSONObject variant = variants.getJSONObject(i);
            String variantId = variant.optString("id", "variant_" + i);
            String headsign = variant.optString("headsign", "Unknown");
            JSONArray stopIds = variant.optJSONArray("stopIds");

            if (stopIds == null || stopIds.length() == 0) {
                if (!headsign.equals("Unknown")) {
                    RouteDirection direction = new RouteDirection(variantId, headsign);
                    direction.setStopCount(0);
                    direction.setPatternData(variant);
                    directions.add(direction);
                }
                continue;
            }

            String firstStopId = stopIds.getString(0);
            String lastStopId = stopIds.getString(stopIds.length() - 1);
            String firstStopName = "Unknown";
            String lastStopName = "Unknown";

            if (stops.has(firstStopId)) {
                firstStopName = stops.getJSONObject(firstStopId).optString("name", "Unknown");
            }

            if (stops.has(lastStopId)) {
                lastStopName = stops.getJSONObject(lastStopId).optString("name", "Unknown");
            }

            String description;
            if (!headsign.equals("Unknown")) {
                description = headsign;
            } else if (!firstStopName.equals("Unknown") && !lastStopName.equals("Unknown")) {
                description = firstStopName + " → " + lastStopName;
            } else {
                description = "Irány " + (i + 1);
            }

            RouteDirection direction = new RouteDirection(variantId, description);
            direction.setStopCount(stopIds.length());
            direction.setPatternData(variant);
            directions.add(direction);
        }
    }

    /**
     * Minták feldolgozása
     */
    private void processPatterns(JSONObject entry, JSONObject data, List<RouteDirection> directions) {
        // Implement if needed
    }

    /**
     * Feldolgozás leírás alapján
     */
    private void processFromDescription(JSONObject entry, List<RouteDirection> directions) {
        String description = entry.optString("description", "");

        if (description.contains("|")) {
            String[] parts = description.split("\\|");
            if (parts.length == 2) {
                String dir1 = parts[0].trim();
                String dir2 = parts[1].trim();

                RouteDirection direction1 = new RouteDirection("dir1", dir1);
                RouteDirection direction2 = new RouteDirection("dir2", dir2);

                JSONObject dummyPattern1 = new JSONObject();
                dummyPattern1.put("id", "dir1");
                dummyPattern1.put("direction", dir1);

                JSONObject dummyPattern2 = new JSONObject();
                dummyPattern2.put("id", "dir2");
                dummyPattern2.put("direction", dir2);

                direction1.setPatternData(dummyPattern1);
                direction2.setPatternData(dummyPattern2);

                directions.add(direction1);
                directions.add(direction2);
            }
        }
    }

    /**
     * Kiválasztás gomb eseménykezelő
     */
    @FXML
    private void onSelect() {
        RouteDirection selectedDirection = directionsListView.getSelectionModel().getSelectedItem();
        if (selectedDirection != null && selectedDirection.getPatternId() != null) {
            completeSelection(selectedDirection);
        }
    }

    /**
     * Kiválasztás befejezése
     */
    private void completeSelection(RouteDirection direction) {
        selectionFuture.complete(direction);
        closeDialog();
    }

    /**
     * Mégsem gomb eseménykezelő
     */
    @FXML
    private void onCancel() {
        selectionFuture.complete(null);
        closeDialog();
    }

    /**
     * Ablak bezárása
     */
    private void closeDialog() {
        Stage stage = (Stage) routeNameLabel.getScene().getWindow();
        stage.close();
    }

    /**
     * Járat irány osztály
     */
    public static class RouteDirection {
        private final String patternId;
        private final String description;
        private int stopCount;
        private JSONObject patternData;

        /**
         * Létrehoz egy új járat irányt
         *
         * @param patternId Minta azonosító
         * @param description Leírás
         */
        public RouteDirection(String patternId, String description) {
            this.patternId = patternId;
            this.description = description;
        }

        /**
         * Visszaadja a minta azonosítót
         */
        public String getPatternId() {
            return patternId;
        }

        /**
         * Visszaadja a leírást
         */
        public String getDescription() {
            return description;
        }

        /**
         * Visszaadja a megállók számát
         */
        public int getStopCount() {
            return stopCount;
        }

        /**
         * Beállítja a megállók számát
         */
        public void setStopCount(int stopCount) {
            this.stopCount = stopCount;
        }

        /**
         * Visszaadja a minta adatokat
         */
        public JSONObject getPatternData() {
            return patternData;
        }

        /**
         * Beállítja a minta adatokat
         */
        public void setPatternData(JSONObject patternData) {
            this.patternData = patternData;
        }

        @Override
        public String toString() {
            if (stopCount > 0) {
                return description + " (" + stopCount + " megálló)";
            } else {
                return description;
            }
        }
    }
}