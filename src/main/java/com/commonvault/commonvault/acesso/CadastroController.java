package com.commonvault.commonvault.acesso;

import com.commonvault.commonvault.FotoPerfilUtil;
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
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.sql.SQLException;

public class CadastroController {

    private static final double RENDA_INICIAL_PADRAO = 0.0;

    @FXML
    private TextField campoLogin;

    @FXML
    private PasswordField campoSenhaOculta;

    @FXML
    private TextField campoNome;

    @FXML
    private TextField campoTelefone;

    @FXML
    private ImageView previewFoto;

    @FXML
    private TextField campoSenhaVisivel;

    @FXML
    private Button botaoVerSenha;

    @FXML
    private Label labelMensagem;

    private File arquivoFoto;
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

    // abre o explorador de arquivos para escolher e mostrar a foto de perfil
    @FXML
    protected void selecionarFoto() {
        FileChooser seletor = new FileChooser();
        seletor.setTitle("Escolher foto de perfil");
        seletor.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Imagens", "*.png", "*.jpg", "*.jpeg", "*.gif")
        );

        File arquivo = seletor.showOpenDialog(previewFoto.getScene().getWindow());

        if (arquivo != null) {
            arquivoFoto = arquivo;
            Image imagemSelecionada = new Image(arquivo.toURI().toString());
            FotoPerfilUtil.aplicarAvatarArredondado(previewFoto, imagemSelecionada, 12);
        }
    }

    // valida os dados, salva o novo Usuario no SQLite e abre a tela principal
    @FXML
    protected void criarConta() {
        String nome = campoNome.getText().trim();
        String telefone = campoTelefone.getText().trim();
        String loginDigitado = campoLogin.getText().trim();
        String senha = campoSenhaOculta.isVisible()
                ? campoSenhaOculta.getText()
                : campoSenhaVisivel.getText();

        if (!validarCamposFormulario(nome, telefone, loginDigitado, senha)) {
            return;
        }

        String tagFormatada = loginDigitado.startsWith("@") ? loginDigitado : "@" + loginDigitado;
        Usuario novoUsuario = new Usuario(tagFormatada, nome, senha, RENDA_INICIAL_PADRAO, "");
        novoUsuario.setTelefone(telefone);

        try {
            String caminhoFotoSalva = FotoPerfilUtil.salvarFotoLocal(arquivoFoto);
            novoUsuario.setFotoCaminho(caminhoFotoSalva);
        } catch (IOException excecao) {
            mostrarAviso("Não foi possível salvar a foto de perfil selecionada.");
            return;
        }

        try {
            usuarioDAO.salvar(novoUsuario);
            SessaoUsuario.setUsuarioLogado(novoUsuario);
            abrirTelaPrincipal();
        } catch (SQLException excecao) {
            if (excecao.getMessage() != null && excecao.getMessage().contains("UNIQUE")) {
                mostrarAviso("Este nickname já está em uso. Escolha outro identificador (@).");
            } else {
                mostrarAviso("Erro ao salvar o cadastro no banco de dados.");
            }
        }
    }

    // volta da tela de cadastro para a tela de login
    @FXML
    protected void irParaLogin() {
        try {
            FXMLLoader carregador = new FXMLLoader(getClass().getResource("login-view.fxml"));
            Stage palco = (Stage) campoLogin.getScene().getWindow();
            palco.setTitle("CommonVault - Login");
            palco.getScene().setRoot(carregador.load());
        } catch (IOException excecao) {
            mostrarAviso("Não foi possível abrir a tela de login.");
        }
    }

    // confere se nome, telefone, loginDigitado e senha estão certos e retorna true ou false
    private boolean validarCamposFormulario(String nome, String telefone, String loginDigitado, String senha) {
        if (nome.isEmpty() && telefone.isEmpty() && loginDigitado.isEmpty() && senha.isEmpty()) {
            mostrarAviso("Preencha todos os campos para criar a conta.");
            return false;
        }
        if (nome.isEmpty()) {
            mostrarAviso("Preencha o nome para criar a conta.");
            return false;
        }
        if (telefone.isEmpty()) {
            mostrarAviso("Preencha o telefone para criar a conta.");
            return false;
        }
        if (!telefone.matches("[0-9()\\-\\s]+")) {
            mostrarAviso("O telefone deve conter apenas números e símbolos válidos (ex: (01) 99999-9999).");
            return false;
        }

        String apenasNumeros = telefone.replaceAll("[^0-9]", "");
        if (apenasNumeros.length() != 10 && apenasNumeros.length() != 11) {
            mostrarAviso("O telefone deve conter 10 ou 11 dígitos (ex: (01) 99999-9999).");
            return false;
        }
        if (loginDigitado.isEmpty()) {
            mostrarAviso("Preencha o login para criar a conta.");
            return false;
        }
        if (loginDigitado.contains(" ")) {
            mostrarAviso("O nickname não pode conter espaços.");
            return false;
        }

        String nicknameSemArroba = loginDigitado.startsWith("@") ? loginDigitado.substring(1) : loginDigitado;
        if (nicknameSemArroba.length() < 2) {
            mostrarAviso("O nickname deve ter pelo menos 2 caracteres.");
            return false;
        }
        if (senha.isEmpty()) {
            mostrarAviso("Preencha a senha para criar a conta.");
            return false;
        }
        return true;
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
            mostrarAviso("Conta criada, mas não foi possível abrir a tela inicial.");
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