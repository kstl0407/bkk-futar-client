package projekt.futarclient.model;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.prefs.Preferences;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Kedvencek kezelése és perzisztenciája
 */
public class FavoritesManager {
    private static final Preferences prefs = Preferences.userNodeForPackage(FavoritesManager.class);
    private static final String FAVORITES_FILE_KEY = "favoritesFilePath";
    private static final String DEFAULT_FAVORITES_FILENAME = "bkk_futar_favorites.json";

    private List<FavoriteStop> favoriteStops;
    private List<FavoriteRoute> favoriteRoutes;
    private static FavoritesManager instance;

    /**
     * Singleton példány lekérdezése
     */
    public static synchronized FavoritesManager getInstance() {
        if (instance == null) {
            instance = new FavoritesManager();
        }
        return instance;
    }

    /**
     * Privát konstruktor (singleton minta)
     */
    private FavoritesManager() {
        favoriteStops = new ArrayList<>();
        favoriteRoutes = new ArrayList<>();
        loadFavorites();
    }

    /**
     * Kedvenc megállók lekérdezése
     */
    public List<FavoriteStop> getFavoriteStops() {
        return new ArrayList<>(favoriteStops);
    }

    /**
     * Kedvenc útvonalak lekérdezése
     */
    public List<FavoriteRoute> getFavoriteRoutes() {
        return new ArrayList<>(favoriteRoutes);
    }

    /**
     * Megálló hozzáadása a kedvencekhez
     *
     * @param stop Hozzáadandó megálló
     * @return true ha hozzáadva, false ha már létezik
     */
    public boolean addFavoriteStop(Stop stop) {
        for (FavoriteStop favStop : favoriteStops) {
            if (favStop.getStop().getId().equals(stop.getId())) {
                return false;
            }
        }

        FavoriteStop favoriteStop = new FavoriteStop(stop);
        favoriteStops.add(favoriteStop);
        saveFavorites();
        return true;
    }

    /**
     * Megálló eltávolítása a kedvencekből
     *
     * @param stopId Az eltávolítandó megálló azonosítója
     * @return true ha eltávolítva, false ha nem található
     */
    public boolean removeFavoriteStop(String stopId) {
        boolean removed = favoriteStops.removeIf(fs -> fs.getStop().getId().equals(stopId));
        if (removed) {
            saveFavorites();
        }
        return removed;
    }

    /**
     * Ellenőrzi, hogy egy megálló a kedvencekben van-e
     *
     * @param stopId Az ellenőrizendő megálló azonosítója
     * @return true ha kedvenc, false egyébként
     */
    public boolean isStopFavorite(String stopId) {
        return favoriteStops.stream()
                .anyMatch(fs -> fs.getStop().getId().equals(stopId));
    }

    /**
     * Kedvenc megálló keresése azonosító alapján
     *
     * @param stopId A keresett azonosító
     * @return Optional a megállóval, ha megtalálható
     */
    public Optional<FavoriteStop> findFavoriteStop(String stopId) {
        return favoriteStops.stream()
                .filter(fs -> fs.getStop().getId().equals(stopId))
                .findFirst();
    }

    /**
     * Útvonal hozzáadása a kedvencekhez
     *
     * @param fromStop Kezdő megálló
     * @param toStop Cél megálló
     * @param name Egyedi név (lehet null)
     * @return true ha hozzáadva, false ha már létezik
     */
    public boolean addFavoriteRoute(Stop fromStop, Stop toStop, String name) {
        for (FavoriteRoute route : favoriteRoutes) {
            if (route.getFromStop().getId().equals(fromStop.getId()) &&
                    route.getToStop().getId().equals(toStop.getId())) {
                return false;
            }
        }

        if (name == null || name.trim().isEmpty()) {
            name = fromStop.getName() + " → " + toStop.getName();
        }

        FavoriteRoute favoriteRoute = new FavoriteRoute(fromStop, toStop, name);
        favoriteRoutes.add(favoriteRoute);
        saveFavorites();
        return true;
    }

    /**
     * Útvonal eltávolítása a kedvencekből
     *
     * @param index Az eltávolítandó útvonal indexe
     * @return true ha eltávolítva, false ha hibás index
     */
    public boolean removeFavoriteRoute(int index) {
        if (index >= 0 && index < favoriteRoutes.size()) {
            favoriteRoutes.remove(index);
            saveFavorites();
            return true;
        }
        return false;
    }

    /**
     * Kedvencek betöltése fájlból
     */
    private void loadFavorites() {
        Path path = getFavoritesFilePath();

        try {
            if (Files.exists(path)) {
                String content = Files.readString(path);
                parseFromJson(content);
            }
        } catch (IOException e) {
            System.err.println("Error loading favorites: " + e.getMessage());
        }
    }

    /**
     * Kedvencek mentése fájlba
     */
    private void saveFavorites() {
        Path path = getFavoritesFilePath();

        try {
            Path parent = path.getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
            }

            String json = convertToJson();
            Files.writeString(path, json);
        } catch (IOException e) {
            System.err.println("Error saving favorites: " + e.getMessage());
        }
    }

    /**
     * Kedvencek fájl elérési útvonalának lekérdezése
     */
    private Path getFavoritesFilePath() {
        String savedPath = prefs.get(FAVORITES_FILE_KEY, null);
        if (savedPath != null && !savedPath.isEmpty()) {
            return Paths.get(savedPath);
        }

        Path defaultPath = Paths.get(System.getProperty("user.home"), ".bkk_futar", DEFAULT_FAVORITES_FILENAME);
        prefs.put(FAVORITES_FILE_KEY, defaultPath.toString());

        return defaultPath;
    }

    /**
     * Kedvencek konvertálása JSON formátumba
     */
    private String convertToJson() {
        JSONObject root = new JSONObject();

        JSONArray stopsArray = new JSONArray();
        for (FavoriteStop stop : favoriteStops) {
            JSONObject stopObj = new JSONObject();
            stopObj.put("id", stop.getStop().getId());
            stopObj.put("name", stop.getStop().getName());
            stopObj.put("lat", stop.getStop().getLat());
            stopObj.put("lon", stop.getStop().getLon());
            stopObj.put("addedOn", stop.getAddedOn().toString());

            stopsArray.put(stopObj);
        }
        root.put("favoriteStops", stopsArray);

        JSONArray routesArray = new JSONArray();
        for (FavoriteRoute route : favoriteRoutes) {
            JSONObject routeObj = new JSONObject();
            routeObj.put("name", route.getName());
            routeObj.put("addedOn", route.getAddedOn().toString());

            JSONObject fromObj = new JSONObject();
            fromObj.put("id", route.getFromStop().getId());
            fromObj.put("name", route.getFromStop().getName());
            fromObj.put("lat", route.getFromStop().getLat());
            fromObj.put("lon", route.getFromStop().getLon());
            routeObj.put("fromStop", fromObj);

            JSONObject toObj = new JSONObject();
            toObj.put("id", route.getToStop().getId());
            toObj.put("name", route.getToStop().getName());
            toObj.put("lat", route.getToStop().getLat());
            toObj.put("lon", route.getToStop().getLon());
            routeObj.put("toStop", toObj);

            routesArray.put(routeObj);
        }
        root.put("favoriteRoutes", routesArray);

        return root.toString(2);
    }

    /**
     * Kedvencek elemzése JSON formátumból
     */
    private void parseFromJson(String json) {
        try {
            JSONObject root = new JSONObject(json);

            favoriteStops.clear();
            favoriteRoutes.clear();

            JSONArray stopsArray = root.optJSONArray("favoriteStops");
            if (stopsArray != null) {
                parseStops(stopsArray);
            }

            JSONArray routesArray = root.optJSONArray("favoriteRoutes");
            if (routesArray != null) {
                parseRoutes(routesArray);
            }
        } catch (Exception e) {
            System.err.println("Error parsing favorites JSON: " + e.getMessage());
        }
    }

    /**
     * Megállók elemzése JSON-ből
     */
    private void parseStops(JSONArray stopsArray) {
        for (int i = 0; i < stopsArray.length(); i++) {
            JSONObject stopObj = stopsArray.getJSONObject(i);

            String id = stopObj.getString("id");
            String name = stopObj.getString("name");
            double lat = stopObj.getDouble("lat");
            double lon = stopObj.getDouble("lon");

            Stop stop = new Stop(id, name, lat, lon);
            FavoriteStop favStop = new FavoriteStop(stop);

            String addedOnStr = stopObj.optString("addedOn", null);
            if (addedOnStr != null && !addedOnStr.isEmpty()) {
                try {
                    java.time.LocalDate addedOn = java.time.LocalDate.parse(addedOnStr);
                    favStop.setAddedOn(addedOn);
                } catch (Exception e) {
                    // Ignore date parsing errors
                }
            }

            favoriteStops.add(favStop);
        }
    }

    /**
     * Útvonalak elemzése JSON-ből
     */
    private void parseRoutes(JSONArray routesArray) {
        for (int i = 0; i < routesArray.length(); i++) {
            JSONObject routeObj = routesArray.getJSONObject(i);

            String name = routeObj.getString("name");

            JSONObject fromObj = routeObj.getJSONObject("fromStop");
            String fromId = fromObj.getString("id");
            String fromName = fromObj.getString("name");
            double fromLat = fromObj.getDouble("lat");
            double fromLon = fromObj.getDouble("lon");
            Stop fromStop = new Stop(fromId, fromName, fromLat, fromLon);

            JSONObject toObj = routeObj.getJSONObject("toStop");
            String toId = toObj.getString("id");
            String toName = toObj.getString("name");
            double toLat = toObj.getDouble("lat");
            double toLon = toObj.getDouble("lon");
            Stop toStop = new Stop(toId, toName, toLat, toLon);

            FavoriteRoute favRoute = new FavoriteRoute(fromStop, toStop, name);

            String addedOnStr = routeObj.optString("addedOn", null);
            if (addedOnStr != null && !addedOnStr.isEmpty()) {
                try {
                    java.time.LocalDate addedOn = java.time.LocalDate.parse(addedOnStr);
                    favRoute.setAddedOn(addedOn);
                } catch (Exception e) {
                    // Ignore date parsing errors
                }
            }

            favoriteRoutes.add(favRoute);
        }
    }
}