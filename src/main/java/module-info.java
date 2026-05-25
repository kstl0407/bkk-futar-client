module projekt.futarclient {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.net.http;
    requires org.json;
    requires java.desktop;
    requires java.prefs;

    exports projekt.futarclient;
    exports projekt.futarclient.api;
    exports projekt.futarclient.model;
    exports projekt.futarclient.controller;


    opens projekt.futarclient to javafx.graphics;
    opens projekt.futarclient.controller to javafx.fxml;
}