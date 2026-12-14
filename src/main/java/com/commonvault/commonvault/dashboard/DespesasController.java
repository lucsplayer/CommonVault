package com.commonvault.commonvault.dashboard;

import com.commonvault.commonvault.FotoPerfilUtil;
import com.commonvault.commonvault.SessaoUsuario;
import com.commonvault.commonvault.model.DivisaoIgual;
import com.commonvault.commonvault.model.DivisaoPorcentagem;
import com.commonvault.commonvault.model.DivisaoProporcionalRenda;
import com.commonvault.commonvault.model.EstrategiaDivisao;
import com.commonvault.commonvault.model.Grupo;
import com.commonvault.commonvault.model.Usuario;
import com.commonvault.commonvault.persistencia.DespesaDAO;
import com.commonvault.commonvault.persistencia.DespesaDAO.CotaMembro;
import com.commonvault.commonvault.persistencia.DespesaDAO.MembroDisponivel;
import com.commonvault.commonvault.persistencia.GrupoDAO;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;
import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// controla as Despesa do grupo, o rateio via EstrategiaDivisao e a validação dos Comprovante
public class DespesasController {

    private static final String CATEGORIA_PERSONALIZADO = "Personalizado";
    private static final String DIVISAO_IGUAL = "Divisão igual";
    private static final String DIVISAO_RENDA = "Divisão relativo a renda";
    private static final String DIVISAO_PORCENTAGEM = "Porcentagem";
    private static final String DIRETORIO_COMPROVANTES = "comprovantes";

    @FXML
    private Label lblNomeGrupo;

    @FXML
    private ImageView fotoPerfil;

    @FXML
    private Label lblTotalDeve;

    @FXML
    private Label lblTotalReceber;

    @FXML
    private VBox listaDespesas;

    // popup 1: adicionar despesa
    @FXML
    private StackPane overlayAdicionarDespesa;

    @FXML
    private TextField txtValorDespesa;

    @FXML
    private ComboBox<String> comboTipoDespesa;

    @FXML
    private HBox boxTipoPersonalizado;

    @FXML
    private TextField txtTipoPersonalizado;

    @FXML
    private Button btnSeletorIntegrantes;

    @FXML
    private VBox boxListaIntegrantes;

    @FXML
    private ComboBox<String> comboTipoDivisao;

    @FXML
    private VBox boxPorcentagens;

    @FXML
    private Label lblAvisoPopup;

    // popup 2: quitar despesa
    @FXML
    private StackPane overlayQuitar;

    @FXML
    private ComboBox<String> comboRecebedor;

    @FXML
    private Button btnEscolherComprovante;

    @FXML
    private Label lblAvisoQuitar;

    // popup 3: comprovantes e preview lateral
    @FXML
    private StackPane overlayComprovantes;

    @FXML
    private VBox listaComprovantesPopup;

    @FXML
    private VBox boxPreviewComprovante;

    @FXML
    private Label lblTituloPreview;

    @FXML
    private StackPane areaPreviewConteudo;

    @FXML
    private Label lblFeedbackDownload;

    // popup 4: confirmar exclusão da despesa
    @FXML
    private StackPane overlayExcluirDespesa;

    @FXML
    private Label lblTextoConfirmarExclusao;

    private final GrupoDAO grupoDAO = new GrupoDAO();
    private final DespesaDAO despesaDAO = new DespesaDAO();

    private Grupo grupoAtual;
    private String cargoUsuarioLogado = "Membro";
    private Despesa despesaParaQuitar;
    private Despesa despesaParaExcluir;
    private File arquivoComprovanteSelecionado;

    private Despesa despesaComprovantesAtual;
    private Comprovante comprovanteEmPreview;

    private final Map<MembroDisponivel, CheckBox> checksIntegrantes = new LinkedHashMap<>();
    private final Map<MembroDisponivel, TextField> inputsPorcentagem = new LinkedHashMap<>();
    private final Map<String, ItemDivida> mapaRecebedoresQuitar = new LinkedHashMap<>();

    public static class ItemDivida {
        public final int usuarioId;
        public final String nomeMembro;
        public final String pixMembro;
        public final double valor;
        public boolean pago;

        public ItemDivida(int usuarioId, String nomeMembro, String pixMembro, double valor, boolean pago) {
            this.usuarioId = usuarioId;
            this.nomeMembro = nomeMembro;
            this.pixMembro = pixMembro;
            this.valor = valor;
            this.pago = pago;
        }
    }

    public static class Comprovante {
        public final int id;
        public final int usuarioId;
        public final int credorId;
        public final String nomeMembro;
        public final double valor;
        public final String nomeArquivo;
        public final String caminhoArquivo;
        public boolean aprovado;

        public Comprovante(
                int id,
                int usuarioId,
                String nomeMembro,
                double valor,
                String nomeArquivo,
                String caminhoArquivo,
                boolean aprovado
        ) {
            this(id, usuarioId, 0, nomeMembro, valor, nomeArquivo, caminhoArquivo, aprovado);
        }

        public Comprovante(
                int id,
                int usuarioId,
                int credorId,
                String nomeMembro,
                double valor,
                String nomeArquivo,
                String caminhoArquivo,
                boolean aprovado
        ) {
            this.id = id;
            this.usuarioId = usuarioId;
            this.credorId = credorId;
            this.nomeMembro = nomeMembro;
            this.valor = valor;
            this.nomeArquivo = nomeArquivo;
            this.caminhoArquivo = caminhoArquivo;
            this.aprovado = aprovado;
        }
    }

    public static class Despesa {
        public final int id;
        public final int criadorId;
        public final String titulo;
        public final double valorTotal;
        public final List<ItemDivida> aPagar;
        public final List<ItemDivida> aReceber;
        public final List<Comprovante> comprovantes;

        public Despesa(int id, String titulo, double valorTotal, List<ItemDivida> aPagar, List<ItemDivida> aReceber) {
            this(id, 0, titulo, valorTotal, aPagar, aReceber);
        }

        public Despesa(
                int id,
                int criadorId,
                String titulo,
                double valorTotal,
                List<ItemDivida> aPagar,
                List<ItemDivida> aReceber
        ) {
            this.id = id;
            this.criadorId = criadorId;
            this.titulo = titulo;
            this.valorTotal = valorTotal;
            this.aPagar = aPagar;
            this.aReceber = aReceber;
            this.comprovantes = new ArrayList<>();
        }
    }

    // carrega a foto do Usuario logado, prepara os combos dos popups e puxa as despesas da SessaoUsuario
    @FXML
    public void initialize() {
        Usuario usuarioLogado = SessaoUsuario.getUsuarioLogado();
        if (usuarioLogado != null) {
            FotoPerfilUtil.aplicarAvatarCircular(fotoPerfil, usuarioLogado.getFotoCaminho());
        }

        configurarFormularioPopup();

        Grupo grupoSessao = SessaoUsuario.getGrupoAtual();
        if (grupoSessao != null && grupoSessao.getId() != null) {
            carregarDadosGrupo(String.valueOf(grupoSessao.getId()));
        }
    }

    // preenche os ComboBox de categoria e divisão e mostra os campos extras quando necessário
    private void configurarFormularioPopup() {
        comboTipoDespesa.getItems().setAll(
                "Aluguel",
                "Comida",
                "Luz",
                "Água",
                "Lazer",
                CATEGORIA_PERSONALIZADO
        );

        comboTipoDespesa.valueProperty().addListener((obs, antigo, novo) -> {
            if (CATEGORIA_PERSONALIZADO.equals(novo)) {
                setVisivel(comboTipoDespesa, false);
                setVisivel(boxTipoPersonalizado, true);
                txtTipoPersonalizado.requestFocus();
            }
        });

        comboTipoDivisao.getItems().setAll(
                DIVISAO_IGUAL,
                DIVISAO_RENDA,
                DIVISAO_PORCENTAGEM
        );

        comboTipoDivisao.valueProperty().addListener((obs, antigo, novo) -> {
            boolean isPorcentagem = DIVISAO_PORCENTAGEM.equals(novo);
            setVisivel(boxPorcentagens, isPorcentagem);

            if (isPorcentagem) {
                atualizarCamposPorcentagem();
            }
        });
    }

    // busca o Grupo pelo codigoGrupo, salva na SessaoUsuario e recarrega as despesas
    public void carregarDadosGrupo(String codigoGrupo) {
        try {
            int grupoId = Integer.parseInt(codigoGrupo);
            Grupo grupoBanco = grupoDAO.buscarPorId(grupoId);
            if (grupoBanco != null) {
                this.grupoAtual = grupoBanco;
                SessaoUsuario.setGrupoAtual(grupoBanco);
                lblNomeGrupo.setText(grupoBanco.getNome());
                recarregarDespesasDoBanco();
            }
        } catch (NumberFormatException | SQLException excecao) {
            exibirAlertaErro("Erro ao carregar grupo", "Não foi possível carregar as despesas deste grupo.");
        }
    }

    // consulta o cargo do usuário logado e as Despesa em aberto no DespesaDAO
    private void recarregarDespesasDoBanco() {
        Usuario usuarioLogado = SessaoUsuario.getUsuarioLogado();
        if (grupoAtual == null || grupoAtual.getId() == null || usuarioLogado == null || usuarioLogado.getId() == null) {
            return;
        }

        try {
            this.cargoUsuarioLogado = grupoDAO.obterCargoMembro(grupoAtual.getId(), usuarioLogado.getId());
            List<Despesa> despesas = despesaDAO.listarDespesasDoGrupo(grupoAtual.getId(), usuarioLogado.getId());
            carregarDespesas(despesas);
        } catch (SQLException excecao) {
            exibirAlertaErro("Erro de Banco de Dados", "Não foi possível consultar as despesas registradas.");
        }
    }

    // renderiza as despesas pendentes na tela e calcula os totais de lblTotalDeve e lblTotalReceber
    public void carregarDespesas(List<Despesa> despesas) {
        listaDespesas.getChildren().clear();

        double totalDeve = 0.0;
        double totalReceber = 0.0;
        int despesasExibidas = 0;

        if (despesas != null) {
            for (Despesa despesa : despesas) {
                double faltaPagar = 0.0;
                double faltaReceber = 0.0;

                for (ItemDivida item : despesa.aPagar) {
                    if (!item.pago) {
                        faltaPagar += item.valor;
                        totalDeve += item.valor;
                    }
                }
                for (ItemDivida item : despesa.aReceber) {
                    if (!item.pago) {
                        faltaReceber += item.valor;
                        totalReceber += item.valor;
                    }
                }

                boolean participouDoRateio = !despesa.aPagar.isEmpty() || !despesa.aReceber.isEmpty();
                boolean quitadaParaUsuario = participouDoRateio && faltaPagar <= 0.009 && faltaReceber <= 0.009;

                if (!quitadaParaUsuario) {
                    adicionarCardDespesa(despesa);
                    despesasExibidas++;
                }
            }
        }

        if (despesasExibidas == 0) {
            Label lblVazio = new Label("Nenhuma despesa cadastrada neste grupo.");
            lblVazio.getStyleClass().add("texto-despesa-item");
            listaDespesas.getChildren().add(lblVazio);
        }

        lblTotalDeve.setText("Você deve: " + formatarMoeda(totalDeve));
        lblTotalReceber.setText("A receber: " + formatarMoeda(totalReceber));
    }

    // monta o card expansível de uma Despesa com as colunas a pagar, a receber e botão de copiar pix
    private void adicionarCardDespesa(Despesa despesa) {
        VBox containerDespesa = new VBox(14);
        containerDespesa.setMaxWidth(Double.MAX_VALUE);

        Label lblTitulo = new Label("Despesa: " + despesa.titulo);
        lblTitulo.getStyleClass().add("titulo-despesa-link");

        Label lblTriangulo = new Label("▼");
        lblTriangulo.getStyleClass().add("triangulo-despesa");

        HBox conteudoBotaoToggle = new HBox(8, lblTitulo, lblTriangulo);
        conteudoBotaoToggle.setAlignment(Pos.CENTER_LEFT);

        Button btnToggle = new Button();
        btnToggle.setGraphic(conteudoBotaoToggle);
        btnToggle.getStyleClass().add("botao-toggle-despesa");

        HBox boxDetalhes = new HBox();
        boxDetalhes.setAlignment(Pos.TOP_LEFT);
        boxDetalhes.setMaxWidth(Double.MAX_VALUE);
        boxDetalhes.setPadding(new Insets(0, 18, 0, 0));
        setVisivel(boxDetalhes, false);

        VBox colEsquerda = new VBox(10);
        colEsquerda.setAlignment(Pos.TOP_LEFT);
        colEsquerda.setMinWidth(350);
        colEsquerda.setPrefWidth(350);

        Label lblValorTotal = new Label("Valor total: " + formatarMoeda(despesa.valorTotal));
        lblValorTotal.getStyleClass().add("texto-despesa-item");

        double faltaPagar = despesa.aPagar.stream().filter(i -> !i.pago).mapToDouble(i -> i.valor).sum();
        double faltaReceber = despesa.aReceber.stream().filter(i -> !i.pago).mapToDouble(i -> i.valor).sum();

        String textoFalta;
        if (faltaReceber > 0) {
            textoFalta = "Falta: +" + formatarMoeda(faltaReceber);
        } else if (faltaPagar > 0) {
            textoFalta = "Falta: -" + formatarMoeda(faltaPagar);
        } else {
            textoFalta = "Falta: " + formatarMoeda(0.0);
        }

        Label lblFalta = new Label(textoFalta);
        lblFalta.getStyleClass().add("texto-despesa-item");

        HBox boxBotoes = new HBox(12);
        boxBotoes.setAlignment(Pos.CENTER_LEFT);

        if (faltaPagar > 0.009) {
            Button btnQuitar = new Button("Quitar");
            btnQuitar.getStyleClass().add("botao-acao-despesa");
            btnQuitar.setMinWidth(Region.USE_PREF_SIZE);
            btnQuitar.setOnAction(e -> abrirPopupQuitar(despesa));
            boxBotoes.getChildren().add(btnQuitar);
        }

        Button btnComprovantes = new Button("Comprovantes");
        btnComprovantes.getStyleClass().add("botao-acao-despesa");
        btnComprovantes.setMinWidth(Region.USE_PREF_SIZE);
        btnComprovantes.setOnAction(e -> abrirPopupComprovantes(despesa));
        boxBotoes.getChildren().add(btnComprovantes);

        if (usuarioPodeExcluirDespesa(despesa)) {
            Button btnExcluir = new Button("Excluir");
            btnExcluir.getStyleClass().add("botao-acao-despesa");
            btnExcluir.setMinWidth(Region.USE_PREF_SIZE);
            btnExcluir.setOnAction(e -> abrirPopupExcluir(despesa));
            boxBotoes.getChildren().add(btnExcluir);
        }

        colEsquerda.getChildren().addAll(lblValorTotal, lblFalta, boxBotoes);

        VBox colCentro = new VBox(8);
        colCentro.setAlignment(Pos.TOP_CENTER);
        colCentro.setPrefWidth(220);
        colCentro.setMaxWidth(220);

        Label lblTituloPagar = new Label("A pagar:");
        lblTituloPagar.getStyleClass().add("texto-despesa-item");
        colCentro.getChildren().add(lblTituloPagar);

        if (despesa.aPagar == null || despesa.aPagar.isEmpty()) {
            Label lblNenhum = new Label("Nenhum");
            lblNenhum.getStyleClass().add("texto-despesa-item");
            colCentro.getChildren().add(lblNenhum);
        } else {
            for (ItemDivida item : despesa.aPagar) {
                VBox blocoItemPagar = new VBox(4);
                blocoItemPagar.setAlignment(Pos.CENTER);
                blocoItemPagar.setMaxWidth(220);

                Label lblDevedor = new Label(item.nomeMembro + ": " + formatarMoeda(item.valor));
                lblDevedor.getStyleClass().add("texto-despesa-item");
                lblDevedor.setWrapText(true);
                lblDevedor.setTextAlignment(TextAlignment.CENTER);
                lblDevedor.setMaxWidth(220);
                if (item.pago) {
                    lblDevedor.setOpacity(0.5);
                }

                Button btnCopiarPix = new Button("copiar pix");
                btnCopiarPix.getStyleClass().add("botao-copiar-pix");

                Label lblFeedbackPix = new Label("Pix copiado com sucesso!");
                lblFeedbackPix.getStyleClass().add("msg-pix-copiado");
                setVisivel(lblFeedbackPix, false);

                btnCopiarPix.setOnAction(e -> {
                    String chave = (item.pixMembro == null || item.pixMembro.isBlank())
                            ? "Chave Pix não cadastrada"
                            : item.pixMembro;

                    ClipboardContent content = new ClipboardContent();
                    content.putString(chave);
                    Clipboard.getSystemClipboard().setContent(content);

                    setVisivel(lblFeedbackPix, true);
                });

                blocoItemPagar.getChildren().addAll(lblDevedor, btnCopiarPix, lblFeedbackPix);
                colCentro.getChildren().add(blocoItemPagar);
            }
        }

        VBox colDireita = new VBox(8);
        colDireita.setAlignment(Pos.TOP_CENTER);
        colDireita.setPrefWidth(220);
        colDireita.setMaxWidth(220);

        Label lblTituloReceber = new Label("A receber:");
        lblTituloReceber.getStyleClass().add("texto-despesa-item");
        colDireita.getChildren().add(lblTituloReceber);

        if (despesa.aReceber == null || despesa.aReceber.isEmpty()) {
            Label lblNenhum = new Label("Nenhum");
            lblNenhum.getStyleClass().add("texto-despesa-item");
            colDireita.getChildren().add(lblNenhum);
        } else {
            for (ItemDivida item : despesa.aReceber) {
                Label lblReceberItem = new Label(item.nomeMembro + ": " + formatarMoeda(item.valor));
                lblReceberItem.getStyleClass().add("texto-despesa-item");
                lblReceberItem.setWrapText(true);
                lblReceberItem.setTextAlignment(TextAlignment.CENTER);
                lblReceberItem.setMaxWidth(220);
                if (item.pago) {
                    lblReceberItem.setOpacity(0.5);
                }
                colDireita.getChildren().add(lblReceberItem);
            }
        }

        Region espaco1 = new Region();
        HBox.setHgrow(espaco1, Priority.ALWAYS);

        Region espaco2 = new Region();
        HBox.setHgrow(espaco2, Priority.ALWAYS);

        boxDetalhes.getChildren().addAll(colEsquerda, espaco1, colCentro, espaco2, colDireita);

        btnToggle.setOnAction(e -> {
            boolean estaAberto = boxDetalhes.isVisible();
            setVisivel(boxDetalhes, !estaAberto);
            lblTriangulo.setText(estaAberto ? "▼" : "▲");
        });

        containerDespesa.getChildren().addAll(btnToggle, boxDetalhes);
        listaDespesas.getChildren().add(containerDespesa);
    }

    // verifica se o usuário logado é criador do grupo, administrador ou criador da despesa
    private boolean usuarioPodeExcluirDespesa(Despesa despesa) {
        Usuario usuarioLogado = SessaoUsuario.getUsuarioLogado();
        if (usuarioLogado == null || usuarioLogado.getId() == null || despesa == null) {
            return false;
        }

        if (usuarioLogado.getId() == despesa.criadorId) {
            return true;
        }

        return "Criador".equalsIgnoreCase(cargoUsuarioLogado)
                || "Administrador".equalsIgnoreCase(cargoUsuarioLogado);
    }

    // popup 1: adicionar despesa

    @FXML
    private void abrirAdicionarDespesa() {
        limparPopupAdicionar();
        carregarOpcoesIntegrantes();
        setVisivel(overlayAdicionarDespesa, true);
    }

    @FXML
    private void fecharPopupAdicionar() {
        setVisivel(overlayAdicionarDespesa, false);
    }

    @FXML
    private void consumirClique(MouseEvent event) {
        event.consume();
    }

    @FXML
    private void voltarSelectTipo() {
        txtTipoPersonalizado.clear();
        setVisivel(boxTipoPersonalizado, false);

        comboTipoDespesa.setValue(null);
        setVisivel(comboTipoDespesa, true);
    }

    @FXML
    private void alternarListaIntegrantes() {
        setVisivel(boxListaIntegrantes, !boxListaIntegrantes.isVisible());
    }

    // busca os MembroDisponivel do grupoAtual e cria os CheckBox de seleção no popup
    private void carregarOpcoesIntegrantes() {
        boxListaIntegrantes.getChildren().clear();
        checksIntegrantes.clear();

        if (grupoAtual == null || grupoAtual.getId() == null) {
            return;
        }

        try {
            List<MembroDisponivel> membros = despesaDAO.listarMembrosDoGrupo(grupoAtual.getId());
            for (MembroDisponivel membro : membros) {
                CheckBox cb = new CheckBox(membro.getNome());
                cb.getStyleClass().add("check-integrante-popup");
                cb.setMaxWidth(Double.MAX_VALUE);

                cb.selectedProperty().addListener((obs, antes, agora) -> {
                    atualizarTextoSeletorIntegrantes();
                    if (DIVISAO_PORCENTAGEM.equals(comboTipoDivisao.getValue())) {
                        atualizarCamposPorcentagem();
                    }
                });

                checksIntegrantes.put(membro, cb);
                boxListaIntegrantes.getChildren().add(cb);
            }
        } catch (SQLException excecao) {
            mostrarAvisoPopup("Não foi possível carregar os integrantes do grupo.");
        }
    }

    // atualiza o texto do btnSeletorIntegrantes conforme os integrantes marcados
    private void atualizarTextoSeletorIntegrantes() {
        List<String> nomesSelecionados = new ArrayList<>();
        for (Map.Entry<MembroDisponivel, CheckBox> entry : checksIntegrantes.entrySet()) {
            if (entry.getValue().isSelected()) {
                nomesSelecionados.add(entry.getKey().getNome());
            }
        }

        if (nomesSelecionados.isEmpty()) {
            btnSeletorIntegrantes.setText("Escolha aqui");
        } else if (nomesSelecionados.size() <= 2) {
            btnSeletorIntegrantes.setText(String.join(", ", nomesSelecionados));
        } else {
            btnSeletorIntegrantes.setText(nomesSelecionados.size() + " integrantes selecionados");
        }
    }

    // monta um TextField de porcentagem para cada integrante selecionado
    private void atualizarCamposPorcentagem() {
        Map<MembroDisponivel, String> valoresAnteriores = new LinkedHashMap<>();
        for (Map.Entry<MembroDisponivel, TextField> entry : inputsPorcentagem.entrySet()) {
            valoresAnteriores.put(entry.getKey(), entry.getValue().getText());
        }

        boxPorcentagens.getChildren().clear();
        inputsPorcentagem.clear();

        List<MembroDisponivel> selecionados = getIntegrantesSelecionados();
        if (selecionados.isEmpty()) {
            Label lblInfo = new Label("Selecione os integrantes acima para definir as porcentagens.");
            lblInfo.getStyleClass().add("info-porcentagem-vazia");
            lblInfo.setWrapText(true);
            boxPorcentagens.getChildren().add(lblInfo);
            return;
        }

        for (MembroDisponivel membro : selecionados) {
            HBox linhaPct = new HBox(10);
            linhaPct.setAlignment(Pos.CENTER_LEFT);

            Label lblNome = new Label(membro.getNome() + ":");
            lblNome.getStyleClass().add("label-membro-porcentagem");
            lblNome.setWrapText(true);
            lblNome.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(lblNome, Priority.ALWAYS);

            TextField txtPct = new TextField();
            txtPct.setPromptText("%");
            txtPct.getStyleClass().add("input-porcentagem-popup");
            txtPct.setPrefWidth(88);
            txtPct.setMinWidth(88);
            txtPct.setMaxWidth(88);

            if (valoresAnteriores.containsKey(membro)) {
                txtPct.setText(valoresAnteriores.get(membro));
            }

            inputsPorcentagem.put(membro, txtPct);
            linhaPct.getChildren().addAll(lblNome, txtPct);
            boxPorcentagens.getChildren().add(linhaPct);
        }
    }

    // retorna a lista de MembroDisponivel marcados nos CheckBox
    private List<MembroDisponivel> getIntegrantesSelecionados() {
        List<MembroDisponivel> selecionados = new ArrayList<>();
        for (Map.Entry<MembroDisponivel, CheckBox> entry : checksIntegrantes.entrySet()) {
            if (entry.getValue().isSelected()) {
                selecionados.add(entry.getKey());
            }
        }
        return selecionados;
    }

    // valida os campos do popup, calcula as cotas e salva a nova Despesa no SQLite
    @FXML
    private void salvarNovaDespesa() {
        ocultarAvisoPopup();

        Usuario usuarioLogado = SessaoUsuario.getUsuarioLogado();
        if (grupoAtual == null || grupoAtual.getId() == null || usuarioLogado == null || usuarioLogado.getId() == null) {
            mostrarAvisoPopup("Sessão inválida. Faça login novamente.");
            return;
        }

        String textoValor = txtValorDespesa.getText().trim()
                .replace("R$", "")
                .replace(" ", "")
                .replace(",", ".");

        double valorTotal;
        try {
            valorTotal = Double.parseDouble(textoValor);
            if (valorTotal <= 0) {
                mostrarAvisoPopup("Digite um valor maior que zero.");
                return;
            }
        } catch (NumberFormatException excecao) {
            mostrarAvisoPopup("Digite um valor numérico válido.");
            return;
        }

        String tituloDespesa;
        if (boxTipoPersonalizado.isVisible()) {
            tituloDespesa = txtTipoPersonalizado.getText().trim();
            if (tituloDespesa.isEmpty()) {
                mostrarAvisoPopup("Digite o nome da despesa personalizada.");
                return;
            }
        } else {
            tituloDespesa = comboTipoDespesa.getValue();
            if (tituloDespesa == null || tituloDespesa.isBlank()) {
                mostrarAvisoPopup("Selecione o tipo de despesa.");
                return;
            }
        }

        String tipoDivisao = comboTipoDivisao.getValue();
        if (tipoDivisao == null || tipoDivisao.isBlank()) {
            mostrarAvisoPopup("Selecione o tipo de divisão.");
            return;
        }

        List<MembroDisponivel> selecionados = getIntegrantesSelecionados();
        List<CotaMembro> cotas = calcularCotasDivisao(tipoDivisao, valorTotal, selecionados, usuarioLogado.getId());
        if (cotas == null) {
            return;
        }

        try {
            despesaDAO.salvarDespesa(grupoAtual.getId(), usuarioLogado.getId(), tituloDespesa, valorTotal, cotas);
            recarregarDespesasDoBanco();
            fecharPopupAdicionar();
        } catch (SQLException excecao) {
            mostrarAvisoPopup("Não foi possível salvar a despesa no banco de dados.");
        }
    }

    // separa o cálculo do rateio para a EstrategiaDivisao escolhida e converte o resultado em CotaMembro
    private List<CotaMembro> calcularCotasDivisao(
            String tipoDivisao,
            double valorTotal,
            List<MembroDisponivel> selecionados,
            int criadorId
    ) {
        List<CotaMembro> cotas = new ArrayList<>();
        if (selecionados.isEmpty()) {
            return cotas;
        }

        List<Usuario> participantes = new ArrayList<>();
        Map<Usuario, Double> mapaPercentuais = new LinkedHashMap<>();

        for (MembroDisponivel membro : selecionados) {
            Usuario participante = converterParaUsuario(membro);
            participantes.add(participante);

            if (DIVISAO_PORCENTAGEM.equals(tipoDivisao)) {
                TextField campo = inputsPorcentagem.get(membro);
                String raw = (campo != null) ? campo.getText().trim().replace("%", "").replace(",", ".") : "";
                try {
                    double pct = Double.parseDouble(raw);
                    if (pct < 0) {
                        mostrarAvisoPopup("As porcentagens não podem ser negativas.");
                        return null;
                    }
                    mapaPercentuais.put(participante, pct);
                } catch (NumberFormatException excecao) {
                    mostrarAvisoPopup("Preencha todas as porcentagens com números válidos.");
                    return null;
                }
            }
        }

        EstrategiaDivisao estrategia;
        if (DIVISAO_IGUAL.equals(tipoDivisao)) {
            estrategia = new DivisaoIgual();
        } else if (DIVISAO_RENDA.equals(tipoDivisao)) {
            estrategia = new DivisaoProporcionalRenda();
        } else if (DIVISAO_PORCENTAGEM.equals(tipoDivisao)) {
            estrategia = new DivisaoPorcentagem(mapaPercentuais);
        } else {
            return cotas;
        }

        try {
            Map<Usuario, Double> resultado = estrategia.calcularDivisao(valorTotal, participantes);
            for (Map.Entry<Usuario, Double> entry : resultado.entrySet()) {
                Usuario participante = entry.getKey();
                double valorCota = entry.getValue();
                if (participante.getId() != null && participante.getId() != criadorId && valorCota > 0) {
                    cotas.add(new CotaMembro(participante.getId(), valorCota));
                }
            }
            return cotas;
        } catch (IllegalArgumentException excecao) {
            mostrarAvisoPopup(excecao.getMessage());
            return null;
        }
    }

    // adapta um MembroDisponivel retornado pelo DAO para um Usuario do pacote model
    private Usuario converterParaUsuario(MembroDisponivel membro) {
        Usuario usuario = new Usuario();
        usuario.setId(membro.getUsuarioId());
        usuario.setNome(membro.getNome());
        usuario.setRenda(Math.max(0.0, membro.getRenda()));
        return usuario;
    }

    // popup 2: quitar despesa e mandar comprovante para aprovação

    // preenche o comboRecebedor apenas com os credores pendentes do usuário e abre o popup de quitação
    private void abrirPopupQuitar(Despesa despesa) {
        this.despesaParaQuitar = despesa;
        this.arquivoComprovanteSelecionado = null;

        comboRecebedor.getItems().clear();
        comboRecebedor.setValue(null);
        mapaRecebedoresQuitar.clear();

        if (despesa.aPagar != null) {
            for (ItemDivida item : despesa.aPagar) {
                if (!item.pago) {
                    mapaRecebedoresQuitar.putIfAbsent(item.nomeMembro, item);
                }
            }
        }

        comboRecebedor.getItems().addAll(mapaRecebedoresQuitar.keySet());
        if (comboRecebedor.getItems().size() == 1) {
            comboRecebedor.getSelectionModel().selectFirst();
        }

        btnEscolherComprovante.setText("Escolha aqui");
        setVisivel(lblAvisoQuitar, false);
        setVisivel(overlayQuitar, true);
    }

    @FXML
    private void fecharPopupQuitar() {
        setVisivel(overlayQuitar, false);
        despesaParaQuitar = null;
        arquivoComprovanteSelecionado = null;
    }

    // abre o explorador de arquivos e guarda o arquivo escolhido em arquivoComprovanteSelecionado
    @FXML
    private void selecionarArquivoComprovante() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Selecionar Comprovante");

        fileChooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter(
                        "Comprovantes (PDF, Word, Imagens, Extratos)",
                        "*.pdf", "*.doc", "*.docx",
                        "*.png", "*.jpg", "*.jpeg", "*.webp", "*.heic", "*.bmp",
                        "*.txt", "*.ofx"
                ),
                new FileChooser.ExtensionFilter("Documentos (PDF, Word)", "*.pdf", "*.doc", "*.docx"),
                new FileChooser.ExtensionFilter("Imagens (PNG, JPG, JPEG, WEBP, HEIC)", "*.png", "*.jpg", "*.jpeg", "*.webp", "*.heic", "*.bmp"),
                new FileChooser.ExtensionFilter("Todos os arquivos", "*.*")
        );

        File arquivo = fileChooser.showOpenDialog(overlayQuitar.getScene().getWindow());
        if (arquivo != null) {
            arquivoComprovanteSelecionado = arquivo;
            btnEscolherComprovante.setText(arquivo.getName());
            setVisivel(lblAvisoQuitar, false);
        }
    }

    // valida o recebedor e o anexo, salva o arquivo na pasta local e registra o Comprovante vinculado ao pagador
    @FXML
    private void confirmarQuitacao() {
        String recebedor = comboRecebedor.getValue();
        if (recebedor == null || recebedor.isBlank()) {
            mostrarAvisoQuitar("Selecione o nome do recebedor.");
            return;
        }

        if (arquivoComprovanteSelecionado == null) {
            mostrarAvisoQuitar("Anexe o comprovante de pagamento.");
            return;
        }

        Usuario usuarioLogado = SessaoUsuario.getUsuarioLogado();
        if (despesaParaQuitar == null || usuarioLogado == null || usuarioLogado.getId() == null) {
            mostrarAvisoQuitar("Não foi possível identificar a despesa selecionada.");
            return;
        }

        ItemDivida itemRelacionado = mapaRecebedoresQuitar.get(recebedor);
        if (itemRelacionado == null) {
            mostrarAvisoQuitar("Selecione um recebedor válido para esta despesa.");
            return;
        }

        try {
            String caminhoPersistido = copiarComprovanteParaPastaLocal(arquivoComprovanteSelecionado);
            double valorItem = itemRelacionado.valor;
            int pagadorId = usuarioLogado.getId();
            int credorId = itemRelacionado.usuarioId;
            String nomePagador = (usuarioLogado.getNome() != null && !usuarioLogado.getNome().isBlank())
                    ? usuarioLogado.getNome()
                    : "Membro #" + pagadorId;

            Comprovante salvo = despesaDAO.adicionarComprovante(
                    despesaParaQuitar.id,
                    pagadorId,
                    credorId,
                    nomePagador,
                    valorItem,
                    arquivoComprovanteSelecionado.getName(),
                    caminhoPersistido
            );
            despesaParaQuitar.comprovantes.add(salvo);
            fecharPopupQuitar();
        } catch (IOException | SQLException excecao) {
            mostrarAvisoQuitar("Erro ao salvar o comprovante no sistema.");
        }
    }

    // copia o arquivo origem para a pasta comprovantes com timestamp no nome e retorna o caminho final
    private String copiarComprovanteParaPastaLocal(File origem) throws IOException {
        Path pastaDestino = Paths.get(DIRETORIO_COMPROVANTES);
        Files.createDirectories(pastaDestino);

        String nomeSeguro = System.currentTimeMillis() + "_" + origem.getName();
        Path destino = pastaDestino.resolve(nomeSeguro);
        Files.copy(origem.toPath(), destino, StandardCopyOption.REPLACE_EXISTING);
        return destino.toAbsolutePath().toString();
    }

    private void mostrarAvisoQuitar(String mensagem) {
        lblAvisoQuitar.setText(mensagem);
        setVisivel(lblAvisoQuitar, true);
    }

    // popup 3: lista de comprovantes e preview lateral

    // abre o modal de Comprovante da Despesa selecionada
    private void abrirPopupComprovantes(Despesa despesa) {
        this.despesaComprovantesAtual = despesa;
        this.comprovanteEmPreview = null;

        fecharPreviewComprovante();
        renderizarListaComprovantes();
        setVisivel(overlayComprovantes, true);
    }

    // lista os Comprovante enviados e mostra o botão de aprovar apenas para quem recebe
    private void renderizarListaComprovantes() {
        listaComprovantesPopup.getChildren().clear();

        if (despesaComprovantesAtual == null
                || despesaComprovantesAtual.comprovantes == null
                || despesaComprovantesAtual.comprovantes.isEmpty()) {
            Label lblVazio = new Label("Nenhum comprovante enviado para esta despesa.");
            lblVazio.getStyleClass().add("texto-item-comprovante");
            lblVazio.setWrapText(true);
            listaComprovantesPopup.getChildren().add(lblVazio);
            return;
        }

        boolean podeValidar = usuarioEhRecebedorDaDespesa(despesaComprovantesAtual);

        for (Comprovante comp : despesaComprovantesAtual.comprovantes) {
            HBox linha = new HBox(12);
            linha.setAlignment(Pos.CENTER_LEFT);

            VBox infoMembro = new VBox(2);
            infoMembro.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(infoMembro, Priority.ALWAYS);

            Label lblNome = new Label(comp.nomeMembro);
            lblNome.getStyleClass().add("texto-item-comprovante");
            lblNome.setWrapText(true);

            Label lblValor = new Label("Valor: " + formatarMoeda(comp.valor));
            lblValor.getStyleClass().add("texto-item-comprovante");

            infoMembro.getChildren().addAll(lblNome, lblValor);

            Button btnVisualizar = new Button("Visualizar");
            btnVisualizar.getStyleClass().add("botao-visualizar-comprovante");
            btnVisualizar.setOnAction(e -> abrirPreviewComprovante(comp));

            HBox acoes = new HBox(12);
            acoes.setAlignment(Pos.CENTER_RIGHT);

            if (podeValidar) {
                Button btnVerificar = new Button("✓");
                btnVerificar.getStyleClass().add("botao-verificar-comprovante");
                if (comp.aprovado) {
                    btnVerificar.getStyleClass().add("botao-verificar-ativo");
                }
                btnVerificar.setOnAction(e -> alternarAprovacaoComprovante(comp, btnVerificar));
                acoes.getChildren().addAll(btnVisualizar, btnVerificar);
            } else {
                Label lblStatus = new Label(comp.aprovado ? "Aprovado" : "Pendente");
                lblStatus.getStyleClass().add("texto-item-comprovante");
                acoes.getChildren().addAll(lblStatus, btnVisualizar);
            }

            linha.getChildren().addAll(infoMembro, acoes);
            listaComprovantesPopup.getChildren().add(linha);
        }
    }

    // alterna o status aprovado do Comprovante no banco apenas para o pagador correspondente
    private void alternarAprovacaoComprovante(Comprovante comp, Button btnVerificar) {
        if (despesaComprovantesAtual == null) {
            return;
        }

        if (!usuarioEhRecebedorDaDespesa(despesaComprovantesAtual)) {
            exibirAlertaErro("Permissão negada", "Apenas o recebedor da despesa pode validar este comprovante.");
            return;
        }

        boolean novoStatus = !comp.aprovado;

        try {
            despesaDAO.atualizarAprovacaoComprovante(
                    comp.id,
                    despesaComprovantesAtual.id,
                    comp.usuarioId,
                    comp.credorId,
                    novoStatus
            );
            comp.aprovado = novoStatus;

            if (comp.aprovado) {
                if (!btnVerificar.getStyleClass().contains("botao-verificar-ativo")) {
                    btnVerificar.getStyleClass().add("botao-verificar-ativo");
                }
            } else {
                btnVerificar.getStyleClass().remove("botao-verificar-ativo");
            }

            recarregarDespesasDoBanco();

            if (comprovanteEmPreview == comp && boxPreviewComprovante.isVisible()) {
                abrirPreviewComprovante(comp);
            }
        } catch (SQLException excecao) {
            exibirAlertaErro("Erro ao validar comprovante", "Não foi possível atualizar o status do pagamento.");
        }
    }

    // verifica se o Usuario logado tem valores em aReceber e nada em aPagar nessa Despesa
    private boolean usuarioEhRecebedorDaDespesa(Despesa despesa) {
        Usuario usuarioLogado = SessaoUsuario.getUsuarioLogado();
        if (usuarioLogado == null || usuarioLogado.getId() == null || despesa == null) {
            return false;
        }

        boolean temValoresAReceber = despesa.aReceber != null && !despesa.aReceber.isEmpty();
        boolean temValoresAPagar = despesa.aPagar != null && !despesa.aPagar.isEmpty();
        return temValoresAReceber && !temValoresAPagar;
    }

    // exibe a imagem, o texto ou um card resumo do Comprovante na lateral do modal
    private void abrirPreviewComprovante(Comprovante comp) {
        this.comprovanteEmPreview = comp;
        lblTituloPreview.setText(comp.nomeArquivo);
        setVisivel(lblFeedbackDownload, false);
        areaPreviewConteudo.getChildren().clear();

        File arquivo = (comp.caminhoArquivo != null && !comp.caminhoArquivo.isBlank())
                ? new File(comp.caminhoArquivo)
                : null;

        String nomeLower = comp.nomeArquivo.toLowerCase(Locale.ROOT);
        boolean isImagem = nomeLower.endsWith(".png")
                || nomeLower.endsWith(".jpg")
                || nomeLower.endsWith(".jpeg")
                || nomeLower.endsWith(".gif")
                || nomeLower.endsWith(".bmp")
                || nomeLower.endsWith(".webp");

        boolean isTexto = nomeLower.endsWith(".txt") || nomeLower.endsWith(".ofx");

        if (arquivo != null && arquivo.exists() && isImagem) {
            Image img = new Image(arquivo.toURI().toString());
            if (!img.isError()) {
                ImageView iv = new ImageView(img);
                iv.setFitWidth(370);
                iv.setFitHeight(300);
                iv.setPreserveRatio(true);
                areaPreviewConteudo.getChildren().add(iv);
            } else {
                areaPreviewConteudo.getChildren().add(criarCardPreviewDocumento(comp, "IMAGEM"));
            }
        } else if (arquivo != null && arquivo.exists() && isTexto) {
            try {
                String conteudo = Files.readString(arquivo.toPath(), StandardCharsets.UTF_8);
                TextArea areaTexto = new TextArea(conteudo);
                areaTexto.setEditable(false);
                areaTexto.setWrapText(true);
                areaTexto.getStyleClass().add("texto-preview-arquivo");
                areaPreviewConteudo.getChildren().add(areaTexto);
            } catch (IOException excecao) {
                areaPreviewConteudo.getChildren().add(criarCardPreviewDocumento(comp, "TEXTO"));
            }
        } else {
            String ext = extrairExtensao(comp.nomeArquivo);
            areaPreviewConteudo.getChildren().add(criarCardPreviewDocumento(comp, ext));
        }

        setVisivel(boxPreviewComprovante, true);
    }

    // monta um card informativo quando o arquivo do Comprovante não é imagem nem texto
    private VBox criarCardPreviewDocumento(Comprovante comp, String tipo) {
        VBox card = new VBox(10);
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(18));

        Label badge = new Label(tipo);
        badge.getStyleClass().add("badge-tipo-documento");

        Label lblArquivo = new Label(comp.nomeArquivo);
        lblArquivo.getStyleClass().add("nome-arquivo-preview");
        lblArquivo.setWrapText(true);
        lblArquivo.setTextAlignment(TextAlignment.CENTER);

        Label lblDetalhes = new Label(comp.nomeMembro + " • " + formatarMoeda(comp.valor));
        lblDetalhes.getStyleClass().add("detalhe-arquivo-preview");

        Label lblStatus = new Label(comp.aprovado ? "Status: Aprovado" : "Status: Aguardando aprovação");
        lblStatus.getStyleClass().add("detalhe-arquivo-preview");

        card.getChildren().addAll(badge, lblArquivo, lblDetalhes, lblStatus);
        return card;
    }

    // pega a extensão do nomeArquivo em maiúsculo ou devolve ARQUIVO
    private String extrairExtensao(String nomeArquivo) {
        if (nomeArquivo == null || !nomeArquivo.contains(".")) {
            return "ARQUIVO";
        }
        return nomeArquivo.substring(nomeArquivo.lastIndexOf('.') + 1).toUpperCase(Locale.ROOT);
    }

    // salva uma cópia do comprovanteEmPreview no local escolhido pelo usuário
    @FXML
    private void baixarComprovanteAtual() {
        if (comprovanteEmPreview == null) {
            return;
        }

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Salvar Comprovante");
        fileChooser.setInitialFileName(comprovanteEmPreview.nomeArquivo);

        File destino = fileChooser.showSaveDialog(overlayComprovantes.getScene().getWindow());
        if (destino != null) {
            try {
                File origem = (comprovanteEmPreview.caminhoArquivo != null && !comprovanteEmPreview.caminhoArquivo.isBlank())
                        ? new File(comprovanteEmPreview.caminhoArquivo)
                        : null;

                if (origem != null && origem.exists()) {
                    Files.copy(origem.toPath(), destino.toPath(), StandardCopyOption.REPLACE_EXISTING);
                } else {
                    String resumoRecibo = "CommonVault - Comprovante de Pagamento\n"
                            + "Membro: " + comprovanteEmPreview.nomeMembro + "\n"
                            + "Valor: " + formatarMoeda(comprovanteEmPreview.valor) + "\n"
                            + "Status: " + (comprovanteEmPreview.aprovado ? "Aprovado" : "Pendente") + "\n";
                    Files.writeString(destino.toPath(), resumoRecibo, StandardCharsets.UTF_8);
                }

                lblFeedbackDownload.setText("Comprovante salvo com sucesso!");
                setVisivel(lblFeedbackDownload, true);
            } catch (IOException excecao) {
                lblFeedbackDownload.setText("Erro ao salvar o arquivo.");
                setVisivel(lblFeedbackDownload, true);
            }
        }
    }

    @FXML
    private void fecharPreviewComprovante() {
        setVisivel(boxPreviewComprovante, false);
        areaPreviewConteudo.getChildren().clear();
        comprovanteEmPreview = null;
    }

    @FXML
    private void fecharPopupComprovantes() {
        fecharPreviewComprovante();
        setVisivel(overlayComprovantes, false);
        despesaComprovantesAtual = null;
    }

    // popup 4: confirmar exclusão da despesa

    // abre o popup de confirmação para excluir a despesa selecionada
    private void abrirPopupExcluir(Despesa despesa) {
        if (!usuarioPodeExcluirDespesa(despesa)) {
            exibirAlertaErro("Permissão negada", "Apenas o criador do grupo, administradores ou o criador da despesa podem excluí-la.");
            return;
        }

        this.despesaParaExcluir = despesa;
        lblTextoConfirmarExclusao.setText("Certeza que deseja excluir a despesa \"" + despesa.titulo + "\"?");
        setVisivel(overlayExcluirDespesa, true);
    }

    // fecha o popup de confirmação de exclusão da despesa
    @FXML
    private void fecharPopupExcluir() {
        setVisivel(overlayExcluirDespesa, false);
        despesaParaExcluir = null;
    }

    // exclui a despesa confirmada no banco e atualiza a listagem da tela
    @FXML
    private void confirmarExclusaoDespesa() {
        if (despesaParaExcluir == null) {
            fecharPopupExcluir();
            return;
        }

        if (!usuarioPodeExcluirDespesa(despesaParaExcluir)) {
            fecharPopupExcluir();
            exibirAlertaErro("Permissão negada", "Apenas o criador do grupo, administradores ou o criador da despesa podem excluí-la.");
            return;
        }

        try {
            despesaDAO.excluirDespesa(despesaParaExcluir.id);
            fecharPopupExcluir();
            recarregarDespesasDoBanco();
        } catch (SQLException excecao) {
            fecharPopupExcluir();
            exibirAlertaErro("Erro ao excluir despesa", "Não foi possível apagar a despesa do banco de dados.");
        }
    }

    private void limparPopupAdicionar() {
        txtValorDespesa.clear();
        txtTipoPersonalizado.clear();
        setVisivel(boxTipoPersonalizado, false);

        comboTipoDespesa.setValue(null);
        setVisivel(comboTipoDespesa, true);

        btnSeletorIntegrantes.setText("Escolha aqui");
        setVisivel(boxListaIntegrantes, false);

        comboTipoDivisao.setValue(null);
        boxPorcentagens.getChildren().clear();
        setVisivel(boxPorcentagens, false);
        inputsPorcentagem.clear();

        ocultarAvisoPopup();
    }

    private void mostrarAvisoPopup(String mensagem) {
        lblAvisoPopup.setText(mensagem);
        setVisivel(lblAvisoPopup, true);
    }

    private void ocultarAvisoPopup() {
        setVisivel(lblAvisoPopup, false);
    }

    private void setVisivel(Node elemento, boolean visivel) {
        elemento.setVisible(visivel);
        elemento.setManaged(visivel);
    }

    private String formatarMoeda(double valor) {
        return String.format(Locale.of("pt", "BR"), "R$ %.2f", valor);
    }

    @FXML
    protected void irParaHome() {
        SessaoUsuario.setGrupoAtual(null);
        trocarTela("home-view.fxml");
    }

    @FXML
    protected void irParaMembros() {
        trocarTela("membros-view.fxml");
    }

    @FXML
    protected void irParaRelatorios() {
        trocarTela("relatorios-view.fxml");
    }

    @FXML
    protected void irParaSaldo() {
        trocarTela("saldo-view.fxml");
    }

    @FXML
    protected void irParaConfig() {
        trocarTela("config-view.fxml");
    }

    // carrega o fxml informado e troca a tela mantendo o grupo na SessaoUsuario
    private void trocarTela(String fxml) {
        try {
            Parent raiz = FXMLLoader.load(getClass().getResource(fxml));
            lblNomeGrupo.getScene().setRoot(raiz);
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