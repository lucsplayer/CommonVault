package com.commonvault.commonvault;

import com.commonvault.commonvault.persistencia.ConexaoBD;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;


public class CommonVaultApp extends Application {
    // inicializa o banco, verifica se há sessão salva e abre a tela de home ou login
    @Override
    public void start(Stage stage) throws IOException {
        try {
            ConexaoBD.inicializarBanco();
            boolean sessaoAtiva = SessaoUsuario.recuperarSessaoSalva();

            Parent raiz;
            Scene cena;

            if (sessaoAtiva) {
                FXMLLoader carregadorHome = new FXMLLoader(
                        getClass().getResource("/com/commonvault/commonvault/dashboard/home-view.fxml")
                );
                raiz = carregadorHome.load();
                cena = new Scene(raiz, 1280, 720);
                cena.getStylesheets().addAll(
                        getClass().getResource("/com/commonvault/commonvault/dashboard/css/dashboard.css").toExternalForm(),
                        getClass().getResource("/com/commonvault/commonvault/dashboard/css/popups.css").toExternalForm(),
                        getClass().getResource("/com/commonvault/commonvault/dashboard/css/telas.css").toExternalForm()
                );
                stage.setTitle("CommonVault - Home");
            } else {
                FXMLLoader carregadorLogin = new FXMLLoader(
                        getClass().getResource("/com/commonvault/commonvault/acesso/login-view.fxml")
                );
                raiz = carregadorLogin.load();
                cena = new Scene(raiz, 1280, 720);
                cena.getStylesheets().add(
                        getClass().getResource("/com/commonvault/commonvault/acesso/acesso.css").toExternalForm()
                );
                stage.setTitle("CommonVault - Login");
            }

            stage.setScene(cena);
            stage.show();
            stage.setMaximized(true);
        } catch (SQLException | IOException excecao) {
            Alert alerta = new Alert(Alert.AlertType.ERROR);
            alerta.setTitle("Erro ao Iniciar");
            alerta.setHeaderText("Não foi possível carregar o CommonVault.");
            alerta.setContentText(excecao.getMessage());
            alerta.showAndWait();
        }
    }

    // ponto de entrada que inicia a aplicação JavaFX
    public static void main(String[] args) {
        launch();
    }
}