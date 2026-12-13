package com.commonvault.commonvault.dashboard;

import com.commonvault.commonvault.FotoPerfilUtil;
import com.commonvault.commonvault.SessaoUsuario;
import com.commonvault.commonvault.model.Usuario;
import com.commonvault.commonvault.persistencia.UsuarioDAO;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.sql.SQLException;
import java.util.Locale;

// controla a edição dos dados, foto, saída e exclusão da conta do Usuario logado
public class PerfilController {

    @FXML
    private ImageView fotoPerfil;

    @FXML
    private TextField txtNome;

    @FXML
    private TextField txtTelefone;

    @FXML
    private TextField txtNickname;

    @FXML
    private PasswordField txtSenha;

    @FXML
    private ImageView previewFoto;

    @FXML
    private Button btnAlterarFoto;

    @FXML
    private TextField txtRenda;

    @FXML
    private Label lblMensagemPerfil;

    @FXML
    private StackPane overlayConfirmacao;

    @FXML
    private Label lblTextoConfirmacao;

    @FXML
    private VBox boxSenhaAntiga;

    @FXML
    private PasswordField txtSenhaAntiga;

    @FXML
    private Label lblErroConfirmacao;

    private enum TipoAcaoPerfil {
        SALVAR_PERFIL,
        SAIR_CONTA,
        EXCLUIR_CONTA
    }

    private final UsuarioDAO usuarioDAO = new UsuarioDAO();
    private Usuario usuarioLogado;
    private File arquivoFotoSelecionado;
    private TipoAcaoPerfil acaoPendente;

    // carrega os dados e a foto do Usuario logado nos campos da tela
    @FXML
    public void initialize() {
        this.usuarioLogado = SessaoUsuario.getUsuarioLogado();
        if (usuarioLogado == null) {
            return;
        }

        FotoPerfilUtil.aplicarAvatarCircular(fotoPerfil, usuarioLogado.getFotoCaminho());

        Image imagemAtual = FotoPerfilUtil.carregarImagem(usuarioLogado.getFotoCaminho());
        if (imagemAtual != null) {
            FotoPerfilUtil.aplicarAvatarArredondado(previewFoto, imagemAtual, 14);
        }

        txtNome.setText(usuarioLogado.getNome() != null ? usuarioLogado.getNome() : "");
        txtTelefone.setText(usuarioLogado.getTelefone() != null ? usuarioLogado.getTelefone() : "");
        txtNickname.setText(usuarioLogado.getTag() != null ? usuarioLogado.getTag() : "");
        txtSenha.setText(usuarioLogado.getSenha() != null ? usuarioLogado.getSenha() : "");
        txtRenda.setText(String.format(Locale.of("pt", "BR"), "%.2f", usuarioLogado.getRenda()));
    }

    // abre o explorador de arquivos para escolher uma nova foto e atualiza o preview
    @FXML
    private void selecionarFoto() {
        FileChooser seletor = new FileChooser();
        seletor.setTitle("Escolher nova foto de perfil");
        seletor.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Imagens", "*.png", "*.jpg", "*.jpeg", "*.webp", "*.gif")
        );

        File arquivo = seletor.showOpenDialog(previewFoto.getScene().getWindow());
        if (arquivo != null) {
            this.arquivoFotoSelecionado = arquivo;
            btnAlterarFoto.setText(arquivo.getName());
            FotoPerfilUtil.aplicarAvatarArredondado(previewFoto, new Image(arquivo.toURI().toString()), 14);
        }
    }

    // valida os campos obrigatórios e abre o popup de confirmação para salvar
    @FXML
    private void solicitarSalvar() {
        ocultarFeedbackTela();

        String nome = txtNome.getText().trim();
        String telefone = txtTelefone.getText().trim();
        String nickname = txtNickname.getText().trim();
        String senha = txtSenha.getText();

        if (nome.isEmpty()) {
            mostrarFeedbackTela("O nome não pode ficar vazio.");
            return;
        }
        if (telefone.isEmpty()) {
            mostrarFeedbackTela("O telefone não pode ficar vazio.");
            return;
        }
        if (nickname.isEmpty()) {
            mostrarFeedbackTela("O nickname não pode ficar vazio.");
            return;
        }
        if (senha == null || senha.isEmpty()) {
            mostrarFeedbackTela("A senha não pode ficar vazia.");
            return;
        }
        if (parsearRenda() == null) {
            mostrarFeedbackTela("Informe um valor numérico válido para a renda.");
            return;
        }

        String senhaAtual = (usuarioLogado != null && usuarioLogado.getSenha() != null)
                ? usuarioLogado.getSenha()
                : "";
        boolean senhaAlterada = !senha.equals(senhaAtual);

        acaoPendente = TipoAcaoPerfil.SALVAR_PERFIL;
        abrirPopup("Certeza que deseja salvar as alterações do perfil?", senhaAlterada);
    }

    @FXML
    private void solicitarSairConta() {
        ocultarFeedbackTela();
        acaoPendente = TipoAcaoPerfil.SAIR_CONTA;
        abrirPopup("Certeza que deseja sair da sua conta?", false);
    }

    @FXML
    private void solicitarExcluirConta() {
        ocultarFeedbackTela();
        acaoPendente = TipoAcaoPerfil.EXCLUIR_CONTA;
        abrirPopup("Certeza que deseja excluir sua conta permanentemente?", false);
    }

    // executa a ação confirmada no popup (salvar perfil, sair ou excluir conta)
    @FXML
    private void confirmarAcao() {
        if (usuarioLogado == null || usuarioLogado.getId() == null) {
            fecharPopup();
            return;
        }

        if (acaoPendente == TipoAcaoPerfil.SALVAR_PERFIL) {
            executarSalvarPerfil();
        } else if (acaoPendente == TipoAcaoPerfil.SAIR_CONTA) {
            SessaoUsuario.encerrarSessao();
            fecharPopup();
            irParaLogin();
        } else if (acaoPendente == TipoAcaoPerfil.EXCLUIR_CONTA) {
            executarExcluirConta();
        }
    }

    // confere a senha antiga se houve troca, salva a foto e atualiza o Usuario no banco
    private void executarSalvarPerfil() {
        String senhaAnterior = usuarioLogado.getSenha();
        boolean senhaAlterada = !txtSenha.getText().equals(senhaAnterior);

        if (senhaAlterada) {
            String senhaAntigaDigitada = txtSenhaAntiga.getText();
            if (senhaAntigaDigitada == null || senhaAntigaDigitada.isEmpty()) {
                mostrarErroPopup("Digite sua senha antiga para confirmar.");
                return;
            }

            if (!senhaAntigaDigitada.equals(senhaAnterior)) {
                mostrarErroPopup("Senha antiga incorreta.");
                return;
            }
        }

        Double rendaValidada = parsearRenda();
        if (rendaValidada == null) {
            fecharPopup();
            mostrarFeedbackTela("Informe um valor numérico válido para a renda.");
            return;
        }

        String tagAnterior = usuarioLogado.getTag();
        String nomeAnterior = usuarioLogado.getNome();
        String telefoneAnterior = usuarioLogado.getTelefone();
        double rendaAnterior = usuarioLogado.getRenda();
        String fotoAnterior = usuarioLogado.getFotoCaminho();

        try {
            String novoCaminhoFoto = fotoAnterior;
            if (arquivoFotoSelecionado != null) {
                novoCaminhoFoto = FotoPerfilUtil.salvarFotoLocal(arquivoFotoSelecionado);
            }

            usuarioLogado.setNome(txtNome.getText().trim());
            usuarioLogado.setTelefone(txtTelefone.getText().trim());
            usuarioLogado.setTag(txtNickname.getText().trim());
            usuarioLogado.setSenha(txtSenha.getText());
            usuarioLogado.setRenda(rendaValidada);
            usuarioLogado.setFotoCaminho(novoCaminhoFoto);

            usuarioDAO.atualizarPerfil(usuarioLogado);
            SessaoUsuario.setUsuarioLogado(usuarioLogado);

            fecharPopup();
            irParaHome();
        } catch (IOException excecao) {
            restaurarDadosUsuario(tagAnterior, nomeAnterior, senhaAnterior, telefoneAnterior, rendaAnterior, fotoAnterior);
            mostrarErroPopup("Não foi possível salvar a nova foto de perfil.");
        } catch (SQLException excecao) {
            restaurarDadosUsuario(tagAnterior, nomeAnterior, senhaAnterior, telefoneAnterior, rendaAnterior, fotoAnterior);
            if (excecao.getMessage() != null && excecao.getMessage().contains("UNIQUE")) {
                mostrarErroPopup("Este nickname já está em uso por outra conta.");
            } else {
                mostrarErroPopup("Erro ao atualizar o perfil no banco de dados.");
            }
        }
    }

    // exclui a conta do Usuario no banco, limpa a sessão e volta para o login
    private void executarExcluirConta() {
        try {
            usuarioDAO.excluirConta(usuarioLogado.getId());
            SessaoUsuario.encerrarSessao();
            fecharPopup();
            irParaLogin();
        } catch (SQLException excecao) {
            fecharPopup();
            exibirAlertaErro("Erro ao excluir conta", "Não foi possível excluir sua conta no banco de dados.");
        }
    }

    // restaura os valores anteriores do Usuario caso ocorra erro ao salvar
    private void restaurarDadosUsuario(
            String tag,
            String nome,
            String senha,
            String telefone,
            double renda,
            String fotoCaminho
    ) {
        usuarioLogado.setTag(tag);
        usuarioLogado.setNome(nome);
        usuarioLogado.setSenha(senha);
        usuarioLogado.setTelefone(telefone);
        usuarioLogado.setRenda(renda);
        usuarioLogado.setFotoCaminho(fotoCaminho);
    }

    // converte o texto de txtRenda para Double ou retorna null se for inválido
    private Double parsearRenda() {
        String texto = txtRenda.getText().trim()
                .replace("R$", "")
                .replace(" ", "")
                .replace(",", ".");
        if (texto.isEmpty()) {
            return 0.0;
        }
        try {
            double valor = Double.parseDouble(texto);
            return valor >= 0.0 ? valor : null;
        } catch (NumberFormatException excecao) {
            return null;
        }
    }

    // abre o popup de confirmação e exibe o campo de senha antiga quando necessário
    private void abrirPopup(String mensagem, boolean exigirSenhaAntiga) {
        lblTextoConfirmacao.setText(mensagem);
        txtSenhaAntiga.clear();

        boxSenhaAntiga.setVisible(exigirSenhaAntiga);
        boxSenhaAntiga.setManaged(exigirSenhaAntiga);

        lblErroConfirmacao.setVisible(false);
        lblErroConfirmacao.setManaged(false);

        overlayConfirmacao.setVisible(true);
        overlayConfirmacao.setManaged(true);

        if (exigirSenhaAntiga) {
            txtSenhaAntiga.requestFocus();
        }
    }

    @FXML
    private void fecharPopup() {
        overlayConfirmacao.setVisible(false);
        overlayConfirmacao.setManaged(false);
        txtSenhaAntiga.clear();
        lblErroConfirmacao.setVisible(false);
        lblErroConfirmacao.setManaged(false);
        acaoPendente = null;
    }

    @FXML
    private void consumirClique(MouseEvent event) {
        event.consume();
    }

    private void mostrarFeedbackTela(String texto) {
        lblMensagemPerfil.setText(texto);
        lblMensagemPerfil.setVisible(true);
        lblMensagemPerfil.setManaged(true);
    }

    private void ocultarFeedbackTela() {
        lblMensagemPerfil.setVisible(false);
        lblMensagemPerfil.setManaged(false);
    }

    private void mostrarErroPopup(String texto) {
        lblErroConfirmacao.setText(texto);
        lblErroConfirmacao.setVisible(true);
        lblErroConfirmacao.setManaged(true);
    }

    // limpa o grupo selecionado e volta para a tela inicial
    @FXML
    protected void irParaHome() {
        SessaoUsuario.setGrupoAtual(null);
        try {
            Parent raiz = FXMLLoader.load(getClass().getResource("home-view.fxml"));
            txtNome.getScene().setRoot(raiz);
        } catch (IOException excecao) {
            exibirAlertaErro("Erro de Navegação", "Não foi possível voltar para a tela inicial.");
        }
    }

    // carrega a tela de login e restaura a folha de estilos de acesso
    private void irParaLogin() {
        try {
            FXMLLoader carregador = new FXMLLoader(
                    getClass().getResource("/com/commonvault/commonvault/acesso/login-view.fxml")
            );
            Parent raiz = carregador.load();

            URL urlCssAcesso = getClass().getResource("/com/commonvault/commonvault/acesso/acesso.css");
            Stage palco = (Stage) txtNome.getScene().getWindow();
            palco.getScene().getStylesheets().clear();
            if (urlCssAcesso != null) {
                palco.getScene().getStylesheets().add(urlCssAcesso.toExternalForm());
            }
            palco.setTitle("CommonVault - Login");
            palco.getScene().setRoot(raiz);
        } catch (IOException excecao) {
            exibirAlertaErro("Erro de Navegação", "Não foi possível retornar para a tela de login.");
        }
    }

    private void exibirAlertaErro(String titulo, String mensagem) {
        Alert alerta = new Alert(Alert.AlertType.ERROR);
        alerta.setTitle(titulo);
        alerta.setHeaderText(null);
        alerta.setContentText(mensagem);
        alerta.showAndWait();
    }
}