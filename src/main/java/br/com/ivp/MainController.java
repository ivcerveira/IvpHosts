package br.com.ivp;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.application.Platform;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.beans.property.ReadOnlyStringWrapper;
import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.scene.control.SelectionMode;

import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import java.util.List;

public class MainController {
    private static final Logger LOGGER = Logger.getLogger(MainController.class.getName());

    @FXML private TableView<Host> hostsTable;
    @FXML private TableColumn<Host, String> hostnameColumn;
    @FXML private TableColumn<Host, String> ipColumn;
    @FXML private TableColumn<Host, String> locationColumn;
    @FXML private Label statusLabel;
    @FXML private CheckBox chkPingContinuous;
    @FXML private TextField searchField;
    @FXML private Button clearSearchButton;

    private final ObservableList<Host> allHosts = FXCollections.observableArrayList();
    private FilteredList<Host> filteredHosts;

    private final Path excelPath = Path.of(System.getenv().getOrDefault("APPDATA",
                    Path.of(System.getProperty("user.home"), "AppData", "Roaming").toString()),
            "Ivp_data", "data_hosts.xlsx");

    @FXML
    private void initialize() {
        hostsTable.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);

        hostsTable.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ENTER) {
                onPingClicked();
                event.consume();
            }
        });

        hostnameColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(cell.getValue().hostname()));
        ipColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(cell.getValue().ipAddress()));
        locationColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(cell.getValue().location()));

        filteredHosts = new FilteredList<>(allHosts);
        hostsTable.setItems(filteredHosts);
        searchField.textProperty().addListener(
                (observable, oldValue, newValue) -> updateSearchFilter(newValue));
        clearSearchButton.visibleProperty().bind(searchField.textProperty().isNotEmpty());
        clearSearchButton.managedProperty().bind(clearSearchButton.visibleProperty());
        reload();
    }


    private void updateSearchFilter(String searchText) {
        String query = searchText.toLowerCase(Locale.ROOT);
        filteredHosts.setPredicate(host ->
                host.hostname().toLowerCase(Locale.ROOT).contains(query)
                        || host.ipAddress().toLowerCase(Locale.ROOT).contains(query)
                        || host.location().toLowerCase(Locale.ROOT).contains(query));
    }

    @FXML
    private void clearSearch() {
        searchField.clear();
    }

    @FXML
    private void exit() {
        Platform.exit();
    }

    @FXML
    private void onPingClicked() {
        List<Host> selectedHosts =
                List.copyOf(hostsTable.getSelectionModel().getSelectedItems());

        if (selectedHosts.isEmpty()) {
            showMessage(Alert.AlertType.WARNING, "Ping",
                    "Selecione um ou mais hosts para executar o Ping.");
            return;
        }

        try {
            PingUtils.runPing(selectedHosts, chkPingContinuous.isSelected());
        } catch (IllegalArgumentException ex) {
            showMessage(Alert.AlertType.WARNING, "Ping", ex.getMessage());
        }
    }


//    @FXML
//    private void onPingClicked() {
//        Host selected = hostsTable.getSelectionModel().getSelectedItem();
//        if (selected == null) {
//            showMessage(Alert.AlertType.WARNING, "Ping", "Selecione um host para executar o Ping.");
//            return;
//        }
//
//        try {
//            PingUtils.runPing(selected, chkPingContinuous.isSelected(), hostsTable);
//        } catch (IllegalArgumentException ex) {
//            showMessage(Alert.AlertType.WARNING, "Ping", ex.getMessage());
//        }
//    }

    @FXML
    private void openDataFolder() {
        try {
            Desktop.getDesktop().open(excelPath.getParent().toFile());
        } catch (IOException | UnsupportedOperationException | IllegalArgumentException | SecurityException ex) {
            showMessage(Alert.AlertType.ERROR, "Abrir pasta", "Não foi possível abrir a pasta "
                    + excelPath.getParent() + ": " + ex.getMessage());
        }
    }

//    @FXML
//    private void showAbout() {
//        showMessage(Alert.AlertType.INFORMATION, "Sobre", "IVP Hosts\nInventário de hosts a partir da planilha data_hosts.xlsx.");
//    }
    @FXML
    private void showAbout() {
        showMessage(
                Alert.AlertType.INFORMATION,
                "Sobre",
                "Ivping\n\nAplicativo para execução de testes de Ping (ICMP) em hosts."
        );
    }

    private void showMessage(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.initOwner(hostsTable.getScene().getWindow());
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    @FXML
    private void reload() {
        try {
            var hosts = new ExcelService().readHosts(excelPath);
            allHosts.setAll(hosts);
            if (!hosts.isEmpty()) {
                hostsTable.getSelectionModel().select(0);
            }
            statusLabel.setText(hosts.size() + " registro(s) carregado(s) — " + excelPath);
        } catch (Exception ex) {
            allHosts.clear();
            statusLabel.setText("Erro: " + ex.getMessage());
            LOGGER.log(Level.SEVERE, "Falha ao ler a planilha: " + excelPath, ex);
        }
    }
}
