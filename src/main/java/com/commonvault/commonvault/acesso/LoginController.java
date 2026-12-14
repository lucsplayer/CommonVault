package com.commonvault.commonvault.acesso;

import com.commonvault.commonvault.SessaoUsuario;
import com.commonvault.commonvault.model.Usuario;
import com.commonvault.commonvault.persistencia.UsuarioDAO;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;
import java.sql.SQLException;

public class LoginController {

    @FXML
    private TextField campoLogin;

    @FXML
    private PasswordField campoSenhaOculta;

    @FXML
    private TextField campoSenhaVisivel;

    @FXML
    private Button botaoVerSenha;

    @FXML
    private Label labelMensagem;

    private final UsuarioDAO usuarioDAO = new UsuarioDAO();

    // alterna a senha entre o campo oculto e o campo visível
    @FXML
    protected void alternarSenha() {
        if (campoSenhaOculta.isVisible()) {
            campoSenhaVisivel.setText(campoSenhaOculta.getText());
            campoSenhaOculta.setVisible(false);
            campoSenhaOculta.setManaged(false);
            campoSenhaVisivel.setVisible(true);
            campoSenhaVisivel.setManaged(true);
            botaoVerSenha.setText("Ocultar");
        } else {
            campoSenhaOculta.setText(campoSenhaVisivel.getText());
            campoSenhaVisivel.setVisible(false);
            campoSenhaVisivel.setManaged(false);
            campoSenhaOculta.setVisible(true);
            campoSenhaOculta.setManaged(true);
            botaoVerSenha.setText("Ver");
        }
    }

    // valida login e senha, autentica o Usuario no SQLite e abre a tela principal
    @FXML
    protected void fazerLogin() {
        String login = campoLogin.getText().trim();
        String senha = campoSenhaOculta.isVisible()
                ? campoSenhaOculta.getText()
                : campoSenhaVisivel.getText();

        if (login.isEmpty() && senha.isEmpty()) {
            mostrarAviso("Preencha todos os campos para entrar.");
            return;
        }
        if (login.isEmpty()) {
            mostrarAviso("Preencha o login para entrar.");
            return;
        }
        if (senha.isEmpty()) {
            mostrarAviso("Preencha a senha para entrar.");
            return;
        }

        try {
            Usuario usuarioAutenticado = usuarioDAO.autenticar(login, senha);
            if (usuarioAutenticado == null) {
                mostrarAviso("Login ou senha incorretos.");
                return;
            }

            SessaoUsuario.setUsuarioLogado(usuarioAutenticado);
            abrirTelaPrincipal();
        } catch (SQLException excecao) {
            mostrarAviso("Erro ao consultar o banco de dados. Tente novamente.");
        }
    }

    // troca da tela de login para a cadastro-view.fxml
    @FXML
    protected void irParaCadastro() {
        try {
            FXMLLoader carregador = new FXMLLoader(getClass().getResource("cadastro-view.fxml"));
            Stage palco = (Stage) campoLogin.getScene().getWindow();
            palco.setTitle("CommonVault - Cadastro");
            palco.getScene().setRoot(carregador.load());
        } catch (IOException excecao) {
            mostrarAviso("Não foi possível abrir a tela de cadastro.");
        }
    }

    // carrega a home-view.fxml e aplica os arquivos css do dashboard
    private void abrirTelaPrincipal() {
        try {
            FXMLLoader carregador = new FXMLLoader(
                    getClass().getResource("/com/commonvault/commonvault/dashboard/home-view.fxml")
            );
            Parent raiz = carregador.load();

            String cssDashboard = obterUrlRecurso("/com/commonvault/commonvault/dashboard/css/dashboard.css");
            String cssPopups = obterUrlRecurso("/com/commonvault/commonvault/dashboard/css/popups.css");
            String cssTelas = obterUrlRecurso("/com/commonvault/commonvault/dashboard/css/telas.css");

            Stage palco = (Stage) campoLogin.getScene().getWindow();
            palco.getScene().getStylesheets().clear();
            palco.getScene().getStylesheets().addAll(cssDashboard, cssPopups, cssTelas);
            palco.setTitle("CommonVault - Home");
            palco.getScene().setRoot(raiz);
        } catch (IOException | IllegalStateException excecao) {
            mostrarAviso("Não foi possível abrir a tela inicial.");
        }
    }

    // procura o recurso pelo caminho e retorna a URL formatada
    private String obterUrlRecurso(String caminho) {
        URL url = getClass().getResource(caminho);
        if (url == null) {
            throw new IllegalStateException("Recurso não encontrado: " + caminho);
        }
        return url.toExternalForm();
    }

    // exibe o texto de aviso na labelMensagem
    private void mostrarAviso(String texto) {
        labelMensagem.setText(texto);
        labelMensagem.setVisible(true);
        labelMensagem.setManaged(true);
    }
}