package com.commonvault.commonvault.dashboard;

import com.commonvault.commonvault.FotoPerfilUtil;
import com.commonvault.commonvault.SessaoUsuario;
import com.commonvault.commonvault.model.Grupo;
import com.commonvault.commonvault.model.Usuario;
import com.commonvault.commonvault.persistencia.GrupoDAO;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class HomeController {

    private static final int COLUNAS_GRADE = 5;

    @FXML
    private VBox boxSemGrupos;

    @FXML
    private ScrollPane scrollGrupos;

    @FXML
    private GridPane gradeGrupos;

    @FXML
    private StackPane overlayPopup;

    @FXML
    private TextField campoNome;

    @FXML
    private TextField campoDescricao;

    @FXML
    private Label labelMensagem;

    @FXML
    private TextField campoCodigo;

    @FXML
    private ImageView fotoPerfil;

    private final GrupoDAO grupoDAO = new GrupoDAO();
    private final Set<Integer> idsExibidos = new HashSet<>();

    // carrega os Grupo do Usuario logado e monta os cards na grade
    @FXML
    public void initialize() {
        Usuario usuarioLogado = SessaoUsuario.getUsuarioLogado();
        if (usuarioLogado == null || usuarioLogado.getId() == null) {
            return;
        }
        FotoPerfilUtil.aplicarAvatarCircular(fotoPerfil, usuarioLogado.getFotoCaminho());

        try {
            List<Grupo> gruposDoUsuario = grupoDAO.listarPorUsuario(usuarioLogado.getId());
            for (Grupo grupo : gruposDoUsuario) {
                adicionarCardGrupo(grupo);
            }
        } catch (SQLException excecao) {
            exibirAlertaErro("Erro ao carregar grupos", "Não foi possível consultar seus grupos no banco de dados.");
        }
    }

    // abre ou fecha o popup de criar ou entrar em um grupo
    @FXML
    protected void abrirPopup() {
        boolean vaiAbrir = !overlayPopup.isVisible();
        overlayPopup.setVisible(vaiAbrir);
        overlayPopup.setManaged(vaiAbrir);

        if (!vaiAbrir) {
            limparPopup();
        }
    }

    // fecha o popup ao clicar fora do card
    @FXML
    protected void fecharPopup(MouseEvent event) {
        if (event.getTarget() == overlayPopup) {
            overlayPopup.setVisible(false);
            overlayPopup.setManaged(false);
            limparPopup();
        }
    }

    // valida os dados, salva o novo Grupo no banco e adiciona o card na tela
    @FXML
    protected void criarGrupo() {
        String nome = campoNome.getText().trim();
        String descricao = campoDescricao.getText().trim();

        if (nome.isEmpty() && descricao.isEmpty()) {
            mostrarAviso("Preencha todos os dados.");
            return;
        }
        if (nome.isEmpty()) {
            mostrarAviso("Preencha o nome.");
            return;
        }
        if (descricao.isEmpty()) {
            mostrarAviso("Preencha a descrição.");
            return;
        }

        Usuario usuarioLogado = SessaoUsuario.getUsuarioLogado();
        if (usuarioLogado == null) {
            mostrarAviso("Sessão expirada. Faça login novamente.");
            return;
        }

        Grupo novoGrupo = new Grupo(nome, descricao);

        try {
            grupoDAO.salvar(novoGrupo, usuarioLogado);
            adicionarCardGrupo(novoGrupo);
            limparPopup();
            overlayPopup.setVisible(false);
            overlayPopup.setManaged(false);
        } catch (SQLException excecao) {
            mostrarAviso("Erro ao salvar o grupo no banco de dados.");
        }
    }

    // busca o Grupo pelo código de 10 caracteres e vincula o Usuario logado
    @FXML
    protected void entrarGrupo() {
        String codigoTexto = campoCodigo.getText().trim().replace("#", "").toUpperCase(Locale.ROOT);

        if (codigoTexto.isEmpty()) {
            mostrarAviso("Preencha o código.");
            return;
        }

        if (!codigoTexto.matches("[A-Z0-9]{10}")) {
            mostrarAviso("O código deve ter exatamente 10 caracteres (letras maiúsculas e números).");
            return;
        }

        Usuario usuarioLogado = SessaoUsuario.getUsuarioLogado();
        if (usuarioLogado == null) {
            mostrarAviso("Sessão expirada. Faça login novamente.");
            return;
        }

        try {
            Grupo grupoEncontrado = grupoDAO.buscarPorCodigo(codigoTexto);
            if (grupoEncontrado == null) {
                mostrarAviso("Nenhum grupo encontrado com esse código.");
                return;
            }

            if (idsExibidos.contains(grupoEncontrado.getId())) {
                mostrarAviso("Você já participa deste grupo.");
                return;
            }

            grupoDAO.adicionarMembro(grupoEncontrado.getId(), usuarioLogado.getId());
            grupoEncontrado.adicionarMembro(usuarioLogado);

            adicionarCardGrupo(grupoEncontrado);
            limparPopup();
            overlayPopup.setVisible(false);
            overlayPopup.setManaged(false);
        } catch (SQLException excecao) {
            mostrarAviso("Erro ao ingressar no grupo.");
        }
    }

    // cria o card visual do Grupo e posiciona na próxima célula da grade
    private void adicionarCardGrupo(Grupo grupo) {
        if (grupo.getId() == null || idsExibidos.contains(grupo.getId())) {
            return;
        }
        idsExibidos.add(grupo.getId());

        VBox card = new VBox(10);
        card.getStyleClass().add("card-grupo");
        card.setAlignment(Pos.TOP_CENTER);
        card.setMaxWidth(Double.MAX_VALUE);

        Label titulo = new Label(grupo.getNome());
        titulo.getStyleClass().add("card-titulo");
        titulo.setMaxWidth(Double.MAX_VALUE);

        Label descricaoLabel = new Label(grupo.getDescricao());
        descricaoLabel.getStyleClass().add("card-descricao");
        descricaoLabel.setWrapText(true);
        descricaoLabel.setMaxWidth(Double.MAX_VALUE);

        Region espacador = new Region();
        VBox.setVgrow(espacador, Priority.ALWAYS);

        Button botaoEntrar = new Button("Entrar");
        botaoEntrar.getStyleClass().add("botao-entrar-grupo");
        botaoEntrar.setOnAction(event -> abrirTelaGrupo(grupo));

        card.getChildren().addAll(titulo, descricaoLabel, espacador, botaoEntrar);

        int indice = gradeGrupos.getChildren().size();
        int coluna = indice % COLUNAS_GRADE;
        int linha = indice / COLUNAS_GRADE;
        gradeGrupos.add(card, coluna, linha);

        boxSemGrupos.setVisible(false);
        boxSemGrupos.setManaged(false);
        scrollGrupos.setVisible(true);
        scrollGrupos.setManaged(true);
    }

    // salva o Grupo na SessaoUsuario e abre a tela interna do grupo
    private void abrirTelaGrupo(Grupo grupo) {
        SessaoUsuario.setGrupoAtual(grupo);

        try {
            FXMLLoader carregador = new FXMLLoader(getClass().getResource("membros-view.fxml"));
            Parent raiz = carregador.load();

            MembrosController controller = carregador.getController();
            controller.carregarDadosGrupo(String.valueOf(grupo.getId()));

            gradeGrupos.getScene().setRoot(raiz);
        } catch (IOException excecao) {
            exibirAlertaErro("Erro de Navegação", "Não foi possível abrir o painel do grupo.");
        }
    }

    @FXML
    protected void irParaPerfil() {
        try {
            Parent raiz = FXMLLoader.load(getClass().getResource("perfil-view.fxml"));
            gradeGrupos.getScene().setRoot(raiz);
        } catch (IOException excecao) {
            exibirAlertaErro("Erro de Navegação", "Não foi possível abrir a tela de perfil.");
        }
    }

    // limpa os inputs e esconde o aviso do popup
    private void limparPopup() {
        campoNome.clear();
        campoDescricao.clear();
        campoCodigo.clear();
        labelMensagem.setVisible(false);
        labelMensagem.setManaged(false);
    }

    private void mostrarAviso(String texto) {
        labelMensagem.setText(texto);
        labelMensagem.setVisible(true);
        labelMensagem.setManaged(true);
    }

    private void exibirAlertaErro(String titulo, String mensagem) {
        Alert alerta = new Alert(Alert.AlertType.ERROR);
        alerta.setTitle(titulo);
        alerta.setHeaderText(null);
        alerta.setContentText(mensagem);
        alerta.showAndWait();
    }
}