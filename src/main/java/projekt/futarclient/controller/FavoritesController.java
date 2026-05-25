package projekt.futarclient.controller;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Stage;
import projekt.futarclient.model.FavoriteRoute;
import projekt.futarclient.model.FavoriteStop;
import projekt.futarclient.model.FavoritesManager;

import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * Kedvencek kezelő ablak vezérlője
 */
public class FavoritesController {

    @FXML private TableView<FavoriteStop> stopsTableView;
    @FXML private TableColumn<FavoriteStop, String> stopNameColumn;
    @FXML private TableColumn<FavoriteStop, String> stopIdColumn;
    @FXML private TableColumn<FavoriteStop, String> stopAddedColumn;

    @FXML private TableView<FavoriteRoute> routesTableView;
    @FXML private TableColumn<FavoriteRoute, String> routeNameColumn;
    @FXML private TableColumn<FavoriteRoute, String> routeFromColumn;
    @FXML private TableColumn<FavoriteRoute, String> routeToColumn;
    @FXML private TableColumn<FavoriteRoute, String> routeAddedColumn;

    private FavoritesManager favoritesManager;
    private MainController mainController;

    /**
     * Inicializálja a vezérlőt
     */
    @FXML
    public void initialize() {
        favoritesManager = FavoritesManager.getInstance();

        setupStopsTable();
        setupRoutesTable();
        setupEventHandlers();

        refreshStopsTable();
        refreshRoutesTable();
    }

    /**
     * Beállítja a megállók táblázatot
     */
    private void setupStopsTable() {
        stopNameColumn.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getStop().getName()));

        stopIdColumn.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getStop().getId()));

        stopAddedColumn.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getAddedOn().format(
                        DateTimeFormatter.ofPattern("yyyy-MM-dd"))));
    }

    /**
     * Beállítja az útvonalak táblázatot
     */
    private void setupRoutesTable() {
        routeNameColumn.setCellValueFactory(new PropertyValueFactory<>("name"));

        routeFromColumn.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getFromStop().getName()));

        routeToColumn.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getToStop().getName()));

        routeAddedColumn.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getAddedOn().format(
                        DateTimeFormatter.ofPattern("yyyy-MM-dd"))));
    }

    /**
     * Beállítja az eseménykezelőket
     */
    private void setupEventHandlers() {
        stopsTableView.setRowFactory(tv -> {
            TableRow<FavoriteStop> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    promptLoadStop(row.getItem());
                }
            });
            return row;
        });

        routesTableView.setRowFactory(tv -> {
            TableRow<FavoriteRoute> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    onLoadRoute();
                }
            });
            return row;
        });
    }

    /**
     * Beállítja a fő vezérlő referenciát a visszahívásokhoz
     *
     * @param mainController A fő vezérlő
     */
    public void setMainController(MainController mainController) {
        this.mainController = mainController;
    }

    /**
     * Frissíti a megállók táblázatot
     */
    private void refreshStopsTable() {
        ObservableList<FavoriteStop> favorites =
                FXCollections.observableArrayList(favoritesManager.getFavoriteStops());
        stopsTableView.setItems(favorites);
    }

    /**
     * Frissíti az útvonalak táblázatot
     */
    private void refreshRoutesTable() {
        ObservableList<FavoriteRoute> favorites =
                FXCollections.observableArrayList(favoritesManager.getFavoriteRoutes());
        routesTableView.setItems(favorites);
    }

    /**
     * Megálló eltávolítása a kedvencek közül
     */
    @FXML
    private void onRemoveStop() {
        FavoriteStop selected = stopsTableView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert("Nincs kiválasztva megálló", "Kérem válasszon ki egy megállót a listából.", Alert.AlertType.WARNING);
            return;
        }

        boolean confirmed = showConfirmDialog(
                "Megálló eltávolítása",
                "Biztosan el szeretné távolítani ezt a megállót a kedvencek közül?",
                selected.getStop().getName());

        if (confirmed) {
            favoritesManager.removeFavoriteStop(selected.getStop().getId());
            refreshStopsTable();

            if (mainController != null) {
                mainController.refreshFavorites();
            }
        }
    }

    /**
     * Kérdezi a felhasználót, hogy hová szeretné betölteni a megállót
     *
     * @param favorite A betöltendő kedvenc megálló
     */
    private void promptLoadStop(FavoriteStop favorite) {
        if (favorite == null || mainController == null) {
            return;
        }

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
                mainController.loadStopToFromSide(favorite.getStop());
                closeWindow();
            } else if (result.get() == toButton) {
                mainController.loadStopToToSide(favorite.getStop());
                closeWindow();
            }
        }
    }

    /**
     * Megálló betöltése a "Honnan" mezőbe
     */
    @FXML
    private void onLoadStopFrom() {
        FavoriteStop selected = stopsTableView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert("Nincs kiválasztva megálló", "Kérem válasszon ki egy megállót a listából.", Alert.AlertType.WARNING);
            return;
        }

        if (mainController != null) {
            mainController.loadStopToFromSide(selected.getStop());
            closeWindow();
        }
    }

    /**
     * Megálló betöltése a "Hova" mezőbe
     */
    @FXML
    private void onLoadStopTo() {
        FavoriteStop selected = stopsTableView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert("Nincs kiválasztva megálló", "Kérem válasszon ki egy megállót a listából.", Alert.AlertType.WARNING);
            return;
        }

        if (mainController != null) {
            mainController.loadStopToToSide(selected.getStop());
            closeWindow();
        }
    }

    /**
     * Útvonal eltávolítása a kedvencek közül
     */
    @FXML
    private void onRemoveRoute() {
        FavoriteRoute selected = routesTableView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert("Nincs kiválasztva útvonal", "Kérem válasszon ki egy útvonalat a listából.", Alert.AlertType.WARNING);
            return;
        }

        boolean confirmed = showConfirmDialog(
                "Útvonal eltávolítása",
                "Biztosan el szeretné távolítani ezt az útvonalat a kedvencek közül?",
                selected.getName());

        if (confirmed) {
            int index = favoritesManager.getFavoriteRoutes().indexOf(selected);
            if (index >= 0) {
                favoritesManager.removeFavoriteRoute(index);
                refreshRoutesTable();

                if (mainController != null) {
                    mainController.refreshFavorites();
                }
            }
        }
    }

    /**
     * Kedvenc útvonal átnevezése
     */
    @FXML
    private void onRenameRoute() {
        FavoriteRoute selected = routesTableView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert("Nincs kiválasztva útvonal", "Kérem válasszon ki egy útvonalat a listából.", Alert.AlertType.WARNING);
            return;
        }

        TextInputDialog dialog = new TextInputDialog(selected.getName());
        dialog.setTitle("Útvonal átnevezése");
        dialog.setHeaderText("Adja meg az útvonal új nevét");
        dialog.setContentText("Új név:");

        Optional<String> result = dialog.showAndWait();
        if (result.isPresent()) {
            String newName = result.get().trim();
            if (!newName.isEmpty()) {
                selected.setName(newName);
                refreshRoutesTable();

                if (mainController != null) {
                    mainController.refreshFavorites();
                }
            }
        }
    }

    /**
     * Kiválasztott útvonal betöltése
     */
    @FXML
    private void onLoadRoute() {
        FavoriteRoute selected = routesTableView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert("Nincs kiválasztva útvonal", "Kérem válasszon ki egy útvonalat a listából.", Alert.AlertType.WARNING);
            return;
        }

        if (mainController != null) {
            mainController.loadFavoriteRoute(selected);
            closeWindow();
        }
    }

    /**
     * Ablak bezárása
     */
    @FXML
    private void onClose() {
        closeWindow();
    }

    /**
     * Ablak bezárása
     */
    private void closeWindow() {
        Stage stage = (Stage) stopsTableView.getScene().getWindow();
        stage.close();
    }

    /**
     * Figyelmeztető üzenet megjelenítése
     *
     * @param title Cím
     * @param content Üzenet
     * @param type Üzenet típusa
     */
    private void showAlert(String title, String content, Alert.AlertType type) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }

    /**
     * Megerősítő ablak megjelenítése
     *
     * @param title Cím
     * @param content Üzenet
     * @param itemName Elem neve
     * @return true ha megerősítve, false egyébként
     */
    private boolean showConfirmDialog(String title, String content, String itemName) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(title);
        alert.setHeaderText(itemName);
        alert.setContentText(content);

        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == ButtonType.OK;
    }
}