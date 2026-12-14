package com.commonvault.commonvault.dashboard;

import com.commonvault.commonvault.FotoPerfilUtil;
import com.commonvault.commonvault.SessaoUsuario;
import com.commonvault.commonvault.model.Grupo;
import com.commonvault.commonvault.model.Usuario;
import com.commonvault.commonvault.persistencia.GrupoDAO;
import com.commonvault.commonvault.persistencia.UsuarioDAO;
import javafx.animation.PauseTransition;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.io.IOException;
import java.io.InputStream;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// controla a listagem, hierarquia de cargos, contato e chaves Pix dos membros do grupo
public class MembrosController {

    private static final String CARGO_CRIADOR = "Criador";
    private static final String CARGO_ADMIN = "Administrador";
    private static final String CARGO_MEMBRO = "Membro";

    @FXML
    private Label lblNomeGrupo;

    @FXML
    private ImageView fotoPerfil;

    @FXML
    private VBox listaMembros;

    @FXML
    private StackPane overlayEditarCargo;

    @FXML
    private Label lblMembroCargo;

    @FXML
    private ComboBox<String> comboNovoCargo;

    @FXML
    private StackPane overlayEditarPix;

    @FXML
    private Label lblMembroPix;

    @FXML
    private TextField txtNovoPix;

    @FXML
    private StackPane overlayConfirmarExpulsao;

    @FXML
    private Label lblConfirmarExpulsao;

    private Usuario usuarioParaExpulsar;
    private HBox linhaParaExpulsar;

    private final GrupoDAO grupoDAO = new GrupoDAO();
    private final UsuarioDAO usuarioDAO = new UsuarioDAO();
    private final Map<Integer, String> cargosPorUsuarioId = new HashMap<>();

    private Grupo grupoAtual;
    private Usuario usuarioEmEdicao;
    private Label labelEmEdicao;

    // preenche o combo de cargos, carrega a foto do Usuario logado e exibe o Grupo da SessaoUsuario
    @FXML
    public void initialize() {
        comboNovoCargo.getItems().setAll(CARGO_ADMIN, CARGO_MEMBRO);

        Usuario usuarioLogado = SessaoUsuario.getUsuarioLogado();
        if (usuarioLogado != null) {
            FotoPerfilUtil.aplicarAvatarCircular(fotoPerfil, usuarioLogado.getFotoCaminho());
        }

        Grupo grupoSessao = SessaoUsuario.getGrupoAtual();
        if (grupoSessao != null) {
            exibirGrupo(grupoSessao);
        }
    }

    // puxa os dados do Grupo da SessaoUsuario ou consulta no banco pelo codigoGrupo
    public void carregarDadosGrupo(String codigoGrupo) {
        if (codigoGrupo == null || codigoGrupo.isBlank()) {
            return;
        }

        Grupo grupoSessao = SessaoUsuario.getGrupoAtual();
        if (grupoSessao != null && String.valueOf(grupoSessao.getId()).equals(codigoGrupo)) {
            exibirGrupo(grupoSessao);
            return;
        }

        try {
            int grupoId = Integer.parseInt(codigoGrupo);
            Grupo grupoBanco = grupoDAO.buscarPorId(grupoId);
            if (grupoBanco != null) {
                SessaoUsuario.setGrupoAtual(grupoBanco);
                exibirGrupo(grupoBanco);
            }
        } catch (NumberFormatException | SQLException excecao) {
            exibirAlertaErro("Erro ao carregar grupo", "Não foi possível carregar os membros do grupo.");
        }
    }

    private void exibirGrupo(Grupo grupo) {
        this.grupoAtual = grupo;
        lblNomeGrupo.setText(grupo.getNome());
        carregarMembros(grupo.getMembros());
    }

    // ordena os membros por prioridade (logado, criador, admin e membro) e monta a lista na tela
    public void carregarMembros(List<Usuario> membros) {
        listaMembros.getChildren().clear();
        cargosPorUsuarioId.clear();

        if (membros == null || membros.isEmpty()) {
            return;
        }

        mapearCargosDoGrupo(membros);

        String cargoUsuarioLogado = obterCargoUsuarioLogado(membros);
        boolean usuarioPodeGerenciarCargos =
                CARGO_CRIADOR.equalsIgnoreCase(cargoUsuarioLogado)
                        || CARGO_ADMIN.equalsIgnoreCase(cargoUsuarioLogado);

        List<Usuario> membrosOrdenados = new ArrayList<>(membros);
        membrosOrdenados.sort(Comparator.comparingInt(this::obterPrioridadeOrdem));

        for (Usuario membro : membrosOrdenados) {
            adicionarLinhaMembro(membro, usuarioPodeGerenciarCargos);
        }
    }

    // busca o cargo de cada membro no GrupoDAO e guarda em cargosPorUsuarioId
    private void mapearCargosDoGrupo(List<Usuario> membros) {
        boolean encontrouCriadorNoBanco = false;

        for (Usuario membro : membros) {
            if (membro.getId() == null) {
                continue;
            }

            String cargoBanco = CARGO_MEMBRO;
            if (grupoAtual != null && grupoAtual.getId() != null) {
                try {
                    cargoBanco = grupoDAO.obterCargoMembro(grupoAtual.getId(), membro.getId());
                } catch (SQLException excecao) {
                    cargoBanco = CARGO_MEMBRO;
                }
            }

            if (CARGO_CRIADOR.equalsIgnoreCase(cargoBanco)) {
                encontrouCriadorNoBanco = true;
            }
            cargosPorUsuarioId.put(membro.getId(), cargoBanco);
        }

        // garante compatibilidade com grupos criados antes da coluna cargo existir
        if (!encontrouCriadorNoBanco && !membros.isEmpty() && membros.get(0).getId() != null) {
            cargosPorUsuarioId.put(membros.get(0).getId(), CARGO_CRIADOR);
        }
    }

    private String obterCargoMembro(Usuario usuario) {
        if (usuario == null || usuario.getId() == null) {
            return CARGO_MEMBRO;
        }
        return cargosPorUsuarioId.getOrDefault(usuario.getId(), CARGO_MEMBRO);
    }

    private boolean isUsuarioLogado(Usuario membro) {
        Usuario logado = SessaoUsuario.getUsuarioLogado();
        if (logado == null || membro == null) {
            return false;
        }

        if (logado.getId() != null && membro.getId() != null) {
            return logado.getId().equals(membro.getId());
        }

        return logado.getTag() != null
                && membro.getTag() != null
                && logado.getTag().equalsIgnoreCase(membro.getTag());
    }

    private String obterCargoUsuarioLogado(List<Usuario> membros) {
        for (Usuario membro : membros) {
            if (isUsuarioLogado(membro)) {
                return obterCargoMembro(membro);
            }
        }
        return CARGO_MEMBRO;
    }

    private int obterPrioridadeOrdem(Usuario membro) {
        if (isUsuarioLogado(membro)) {
            return 0;
        }
        String cargo = obterCargoMembro(membro);
        if (CARGO_CRIADOR.equalsIgnoreCase(cargo)) {
            return 1;
        }
        if (CARGO_ADMIN.equalsIgnoreCase(cargo)) {
            return 2;
        }
        return 3;
    }

    // monta a linha visual de um membro com foto, nome, cargo, contato, chave Pix e botão de expulsar
    private void adicionarLinhaMembro(Usuario usuario, boolean usuarioPodeGerenciarCargos) {
        boolean isProprioUsuario = isUsuarioLogado(usuario);
        String cargoAtual = obterCargoMembro(usuario);
        boolean isCriador = CARGO_CRIADOR.equalsIgnoreCase(cargoAtual);

        HBox linha = new HBox(22);
        linha.getStyleClass().add("linha-membro");
        linha.setAlignment(Pos.CENTER_LEFT);
        linha.setMaxWidth(Double.MAX_VALUE);

        StackPane containerFoto = new StackPane();
        containerFoto.getStyleClass().add("foto-membro");

        ImageView imgMembro = new ImageView();
        imgMembro.setFitWidth(68);
        imgMembro.setFitHeight(68);
        FotoPerfilUtil.aplicarAvatarCircular(imgMembro, usuario.getFotoCaminho());
        containerFoto.getChildren().add(imgMembro);

        // coluna de nome e tag
        VBox colNome = criarColunaDados(190);
        Label lblTituloNome = new Label("Nome:");
        lblTituloNome.getStyleClass().add("label-lista-titulo");

        Label lblValorNome = new Label(usuario.getNome());
        lblValorNome.getStyleClass().add("label-lista-valor");
        lblValorNome.setWrapText(true);

        colNome.getChildren().addAll(lblTituloNome, lblValorNome);

        if (usuario.getTag() != null && !usuario.getTag().isBlank()) {
            Label lblNickname = new Label(usuario.getTag());
            lblNickname.getStyleClass().add("label-nickname-membro");
            colNome.getChildren().add(lblNickname);
        }

        // coluna de cargo
        VBox colCargo = criarColunaDados(145);
        Label lblTituloCargo = new Label("Cargo:");
        lblTituloCargo.getStyleClass().add("label-lista-titulo");

        Label lblValorCargo = new Label(cargoAtual);
        lblValorCargo.getStyleClass().add("label-lista-valor");

        HBox topoCargo = new HBox(8, lblTituloCargo);
        topoCargo.setAlignment(Pos.CENTER_LEFT);

        if (usuarioPodeGerenciarCargos && !isCriador && !isProprioUsuario) {
            Button btnEditarCargo = criarBotaoEditar();
            btnEditarCargo.setOnAction(evento -> abrirPopupCargo(usuario, cargoAtual, lblValorCargo));
            topoCargo.getChildren().add(btnEditarCargo);
        }
        colCargo.getChildren().addAll(topoCargo, lblValorCargo);

        // coluna de contato (telefone)
        VBox colContato = criarColunaDados(175);
        Label lblTituloContato = new Label("Contato:");
        lblTituloContato.getStyleClass().add("label-lista-titulo");

        boolean temTelefone = usuario.getTelefone() != null && !usuario.getTelefone().isBlank();
        String textoTelefone = temTelefone ? usuario.getTelefone() : "Não informado";
        Label lblValorContato = new Label(textoTelefone);
        lblValorContato.getStyleClass().add("label-lista-valor");
        lblValorContato.setWrapText(true);

        HBox topoContato = new HBox(8, lblTituloContato);
        topoContato.setAlignment(Pos.CENTER_LEFT);

        if (temTelefone && !isProprioUsuario) {
            Button btnCopiarContato = criarBotaoCopiar(usuario.getTelefone());
            topoContato.getChildren().add(btnCopiarContato);
        }

        colContato.getChildren().addAll(topoContato, lblValorContato);

        // coluna de chave Pix
        VBox colPix = criarColunaDados(190);
        Label lblTituloPix = new Label("Pix:");
        lblTituloPix.getStyleClass().add("label-lista-titulo");

        boolean temPix = usuario.getPix() != null && !usuario.getPix().isBlank();
        String textoPix = temPix ? usuario.getPix() : "Não informado";
        Label lblValorPix = new Label(textoPix);
        lblValorPix.getStyleClass().add("label-lista-valor");
        lblValorPix.setWrapText(true);

        HBox topoPix = new HBox(8, lblTituloPix);
        topoPix.setAlignment(Pos.CENTER_LEFT);

        if (isProprioUsuario) {
            Button btnEditarPix = criarBotaoEditar();
            btnEditarPix.setOnAction(evento -> abrirPopupPix(usuario, lblValorPix));
            topoPix.getChildren().add(btnEditarPix);
        } else if (temPix) {
            Button btnCopiarPix = criarBotaoCopiar(usuario.getPix());
            topoPix.getChildren().add(btnCopiarPix);
        }

        colPix.getChildren().addAll(topoPix, lblValorPix);

        // botão para expulsar membro (visível apenas para criador ou administrador)
        Button btnExcluir = new Button("✕");
        btnExcluir.getStyleClass().add("botao-excluir-membro");
        btnExcluir.setMinWidth(44);
        btnExcluir.setPrefWidth(44);
        btnExcluir.setMaxWidth(44);

        boolean podeExpulsarEsteMembro = usuarioPodeGerenciarCargos && !isCriador && !isProprioUsuario;
        if (!podeExpulsarEsteMembro) {
            btnExcluir.setVisible(false);
            btnExcluir.setDisable(true);
        } else {
            btnExcluir.setOnAction(e -> abrirPopupExpulsao(usuario, linha));
        }

        linha.getChildren().addAll(containerFoto, colNome, colCargo, colContato, colPix, btnExcluir);
        listaMembros.getChildren().add(linha);
    }

    private Button criarBotaoCopiar(String textoParaCopiar) {
        Button btnCopiar = new Button("[copiar]");
        btnCopiar.getStyleClass().add("botao-editar-membro");

        btnCopiar.setOnAction(evento -> {
            ClipboardContent conteudo = new ClipboardContent();
            conteudo.putString(textoParaCopiar);
            Clipboard.getSystemClipboard().setContent(conteudo);

            btnCopiar.setText("[copiado!]");
            PauseTransition pausa = new PauseTransition(Duration.seconds(1.5));
            pausa.setOnFinished(ev -> btnCopiar.setText("[copiar]"));
            pausa.play();
        });

        return btnCopiar;
    }

    private void removerMembroDoGrupo(Usuario usuario, HBox linha) {
        if (grupoAtual == null || grupoAtual.getId() == null || usuario.getId() == null) {
            return;
        }

        try {
            grupoDAO.removerMembro(grupoAtual.getId(), usuario.getId());
            grupoAtual.removerMembro(usuario);
            listaMembros.getChildren().remove(linha);
        } catch (SQLException excecao) {
            exibirAlertaErro("Erro ao remover membro", "Não foi possível remover o participante do grupo.");
        }
    }

    private VBox criarColunaDados(double larguraBase) {
        VBox coluna = new VBox(4);
        coluna.setAlignment(Pos.CENTER_LEFT);
        coluna.setMinWidth(0);
        coluna.setPrefWidth(larguraBase);
        coluna.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(coluna, Priority.ALWAYS);
        return coluna;
    }

    private Button criarBotaoEditar() {
        Button botao = new Button();
        botao.getStyleClass().add("botao-editar-membro");

        Image icone = carregarImagemSegura("fotos/editar.png");
        if (icone != null) {
            ImageView visualizacao = new ImageView(icone);
            visualizacao.setFitWidth(18);
            visualizacao.setFitHeight(18);
            visualizacao.setPreserveRatio(true);
            botao.setGraphic(visualizacao);
        } else {
            botao.setText("[editar]");
        }
        return botao;
    }

    private void abrirPopupCargo(Usuario usuario, String cargoAtual, Label lblDestino) {
        this.usuarioEmEdicao = usuario;
        this.labelEmEdicao = lblDestino;

        lblMembroCargo.setText("Membro: " + usuario.getNome());
        comboNovoCargo.setValue(cargoAtual);

        overlayEditarCargo.setVisible(true);
        overlayEditarCargo.setManaged(true);
    }

    // salva o novo cargo escolhido no SQLite e atualiza a ordem da lista
    @FXML
    private void salvarCargo() {
        String novoCargo = comboNovoCargo.getValue();
        if (usuarioEmEdicao != null && usuarioEmEdicao.getId() != null && novoCargo != null
                && grupoAtual != null && grupoAtual.getId() != null) {
            try {
                grupoDAO.atualizarCargoMembro(grupoAtual.getId(), usuarioEmEdicao.getId(), novoCargo);
                carregarMembros(grupoAtual.getMembros());
            } catch (SQLException excecao) {
                exibirAlertaErro("Erro ao salvar cargo", "Não foi possível atualizar o cargo no banco de dados.");
            }
        }
        fecharPopups();
    }

    private void abrirPopupPix(Usuario usuario, Label lblDestino) {
        this.usuarioEmEdicao = usuario;
        this.labelEmEdicao = lblDestino;

        lblMembroPix.setText("Membro: " + usuario.getNome());
        txtNovoPix.setText((usuario.getPix() == null) ? "" : usuario.getPix());

        overlayEditarPix.setVisible(true);
        overlayEditarPix.setManaged(true);
    }

    // atualiza a chave Pix do Usuario logado no banco e na label da tela
    @FXML
    private void salvarPix() {
        if (usuarioEmEdicao != null && usuarioEmEdicao.getId() != null) {
            String novoPix = txtNovoPix.getText().trim();

            try {
                usuarioDAO.atualizarPix(usuarioEmEdicao.getId(), novoPix);
                usuarioEmEdicao.setPix(novoPix);
                labelEmEdicao.setText(novoPix.isEmpty() ? "Não informado" : novoPix);
            } catch (SQLException excecao) {
                exibirAlertaErro("Erro ao salvar Pix", "Não foi possível atualizar a chave Pix no banco de dados.");
            }
        }
        fecharPopups();
    }

    private void abrirPopupExpulsao(Usuario usuario, HBox linha) {
        this.usuarioParaExpulsar = usuario;
        this.linhaParaExpulsar = linha;

        lblConfirmarExpulsao.setText("Certeza que deseja expulsar " + usuario.getNome() + " do grupo?");
        overlayConfirmarExpulsao.setVisible(true);
        overlayConfirmarExpulsao.setManaged(true);
    }

    // remove o membro selecionado do grupoAtual no banco e tira a linha da interface
    @FXML
    private void confirmarExpulsao() {
        if (grupoAtual == null || grupoAtual.getId() == null || usuarioParaExpulsar == null || usuarioParaExpulsar.getId() == null) {
            fecharPopups();
            return;
        }

        String cargoAlvo = obterCargoMembro(usuarioParaExpulsar);
        if (CARGO_CRIADOR.equalsIgnoreCase(cargoAlvo)) {
            fecharPopups();
            exibirAlertaErro("Ação não permitida", "O criador do grupo não pode ser expulso.");
            return;
        }

        try {
            grupoDAO.expulsarMembro(grupoAtual.getId(), usuarioParaExpulsar.getId());
            grupoAtual.removerMembro(usuarioParaExpulsar);
            if (linhaParaExpulsar != null) {
                listaMembros.getChildren().remove(linhaParaExpulsar);
            }
        } catch (SQLException excecao) {
            exibirAlertaErro("Erro ao expulsar membro", "Não foi possível remover o participante do grupo.");
        }

        fecharPopups();
    }

    @FXML
    private void fecharPopups() {
        overlayEditarCargo.setVisible(false);
        overlayEditarCargo.setManaged(false);
        overlayEditarPix.setVisible(false);
        overlayEditarPix.setManaged(false);
        if (overlayConfirmarExpulsao != null) {
            overlayConfirmarExpulsao.setVisible(false);
            overlayConfirmarExpulsao.setManaged(false);
        }
        usuarioParaExpulsar = null;
        linhaParaExpulsar = null;
    }

    @FXML
    private void consumirClique(MouseEvent event) {
        event.consume();
    }

    private Image carregarImagemSegura(String caminho) {
        if (caminho == null || caminho.isBlank()) {
            return null;
        }
        try {
            if (caminho.startsWith("http://") || caminho.startsWith("https://") || caminho.startsWith("file:")) {
                return new Image(caminho, true);
            }
            InputStream stream = getClass().getResourceAsStream(caminho);
            return (stream != null) ? new Image(stream) : null;
        } catch (IllegalArgumentException excecao) {
            return null;
        }
    }

    @FXML
    protected void irParaHome() {
        SessaoUsuario.setGrupoAtual(null);
        trocarTela("home-view.fxml");
    }

    @FXML
    protected void irParaRelatorios() {
        trocarTela("relatorios-view.fxml");
    }

    @FXML
    protected void irParaDespesas() {
        trocarTela("despesas-view.fxml");
    }

    @FXML
    protected void irParaSaldo() {
        trocarTela("saldo-view.fxml");
    }

    @FXML
    protected void irParaConfig() {
        trocarTela("config-view.fxml");
    }

    // carrega o fxml informado e repassa o codigoGrupo para o próximo controller
    private void trocarTela(String fxml) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(fxml));
            Parent root = loader.load();

            String codigoGrupo = (grupoAtual != null && grupoAtual.getId() != null)
                    ? String.valueOf(grupoAtual.getId())
                    : null;

            Object controller = loader.getController();
            if (codigoGrupo != null) {
                if (controller instanceof DespesasController despesasController) {
                    despesasController.carregarDadosGrupo(codigoGrupo);
                } else if (controller instanceof SaldoController saldoController) {
                    saldoController.carregarDadosGrupo(codigoGrupo);
                } else if (controller instanceof ConfigController configController) {
                    configController.carregarDadosGrupo(codigoGrupo);
                } else if (controller instanceof RelatoriosController relatoriosController) {
                    relatoriosController.carregarDadosGrupo(codigoGrupo);
                }
            }

            lblNomeGrupo.getScene().setRoot(root);
        } catch (IOException excecao) {
            exibirAlertaErro("Erro de Navegação", "Não foi possível abrir a tela selecionada.");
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