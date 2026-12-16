package com.commonvault.commonvault.dashboard;

import com.commonvault.commonvault.FotoPerfilUtil;
import com.commonvault.commonvault.SessaoUsuario;
import com.commonvault.commonvault.exception.SaldoInsuficienteException;
import com.commonvault.commonvault.model.AtualizarSistema;
import com.commonvault.commonvault.model.Contribuicao;
import com.commonvault.commonvault.model.Despesa;
import com.commonvault.commonvault.model.Grupo;
import com.commonvault.commonvault.model.Transacao;
import com.commonvault.commonvault.model.Usuario;
import com.commonvault.commonvault.persistencia.GrupoDAO;
import com.commonvault.commonvault.persistencia.TransacaoDAO;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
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
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

// controla os saldos por categoria, depósitos, abatimentos e validação de comprovantes do grupo
public class SaldoController implements AtualizarSistema {

    private static final String PASTA_COMPROVANTES = "comprovantes_saldos";

    @FXML
    private Label lblNomeGrupo;

    @FXML
    private ImageView fotoPerfil;

    @FXML
    private Label lblSaldoTotal;

    @FXML
    private Label lblSuaContribuicao;

    @FXML
    private VBox listaSaldos;

    // popup 1: adicionar saldo
    @FXML
    private StackPane overlayAdicionarSaldo;

    @FXML
    private Label lblDestinatarioPixNome;

    @FXML
    private Label lblDestinatarioPixChave;

    @FXML
    private Button btnCopiarPixDestinatario;

    @FXML
    private Label lblFeedbackPixDestinatario;

    @FXML
    private TextField txtValorSaldo;

    @FXML
    private ComboBox<String> comboTipoSaldo;

    @FXML
    private HBox boxTipoSaldoPersonalizado;

    @FXML
    private TextField txtTipoSaldoPersonalizado;

    @FXML
    private Button btnEscolherComprovante;

    @FXML
    private Label lblAvisoAdicionarSaldo;

    // popup 2: comprovantes e preview lateral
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

    // popup 3: abater saldo + histórico
    @FXML
    private StackPane overlayAbaterSaldo;

    @FXML
    private ComboBox<String> comboTipoSaldoAbater;

    @FXML
    private TextField txtValorAbater;

    @FXML
    private TextField txtMotivoAbater;

    @FXML
    private Label lblAvisoAbaterSaldo;

    @FXML
    private VBox listaHistoricoAbatimentos;

    // popup 4: aviso de permissão
    @FXML
    private StackPane overlayAvisoPermissao;

    @FXML
    private Label lblMensagemAvisoPermissao;

    private final TransacaoDAO transacaoDAO = new TransacaoDAO();
    private final GrupoDAO grupoDAO = new GrupoDAO();

    private Grupo grupoAtual;
    private Usuario destinatarioPixAtual;
    private List<Saldo> saldosCarregados = new ArrayList<>();
    private File arquivoComprovanteSelecionado;

    private Saldo saldoComprovantesAtual;
    private ComprovanteSaldo comprovanteEmPreview;

    public static class Contribuinte {
        public final int transacaoId;
        public final int usuarioId;
        public final String nomeMembro;
        public double valor;
        public boolean aprovado;

        public Contribuinte(int transacaoId, int usuarioId, String nomeMembro, double valor, boolean aprovado) {
            this.transacaoId = transacaoId;
            this.usuarioId = usuarioId;
            this.nomeMembro = nomeMembro;
            this.valor = valor;
            this.aprovado = aprovado;
        }
    }

    public static class ComprovanteSaldo {
        public final int transacaoId;
        public final int usuarioId;
        public final String nomeMembro;
        public final double valor;
        public final String nomeArquivo;
        public final String caminhoArquivo;
        public boolean aprovado;

        public ComprovanteSaldo(
                int transacaoId,
                int usuarioId,
                String nomeMembro,
                double valor,
                String nomeArquivo,
                String caminhoArquivo,
                boolean aprovado) {
            this.transacaoId = transacaoId;
            this.usuarioId = usuarioId;
            this.nomeMembro = nomeMembro;
            this.valor = valor;
            this.nomeArquivo = nomeArquivo;
            this.caminhoArquivo = caminhoArquivo;
            this.aprovado = aprovado;
        }
    }

    public static class RegistroAbatimento {
        public final int transacaoId;
        public final String nomeMembro;
        public final String categoria;
        public final double valor;
        public final String data;
        public final String descricao;

        public RegistroAbatimento(
                int transacaoId,
                String nomeMembro,
                String categoria,
                double valor,
                String data,
                String descricao) {
            this.transacaoId = transacaoId;
            this.nomeMembro = nomeMembro;
            this.categoria = categoria;
            this.valor = valor;
            this.data = data;
            this.descricao = descricao;
        }
    }

    public static class Saldo {
        public final String categoria;
        public final List<Contribuinte> contribuintes;
        public final List<ComprovanteSaldo> comprovantes;
        public double valorAbatido;

        public Saldo(String categoria, List<Contribuinte> contribuintes) {
            this.categoria = categoria;
            this.contribuintes = contribuintes;
            this.comprovantes = new ArrayList<>();
            this.valorAbatido = 0.0;
        }

        public double getValorTotalAprovado() {
            double soma = 0.0;
            for (Contribuinte contribuinte : contribuintes) {
                if (contribuinte.aprovado) {
                    soma += contribuinte.valor;
                }
            }
            return Math.max(0.0, soma - valorAbatido);
        }
    }

    // carrega a foto do Usuario logado e configura o combo do popup
    @FXML
    public void initialize() {
        Usuario usuarioLogado = SessaoUsuario.getUsuarioLogado();
        if (usuarioLogado != null) {
            FotoPerfilUtil.aplicarAvatarCircular(fotoPerfil, usuarioLogado.getFotoCaminho());
        }

        configurarFormularioPopup();

        Grupo grupoSessao = SessaoUsuario.getGrupoAtual();
        if (grupoSessao != null && grupoSessao.getId() != null) {
            vincularGrupoObservado(grupoSessao);
            lblNomeGrupo.setText(grupoSessao.getNome());
        }
    }

    private void vincularGrupoObservado(Grupo novoGrupo) {
        if (this.grupoAtual != null && this.grupoAtual != novoGrupo) {
            this.grupoAtual.removerObservador(this);
        }
        this.grupoAtual = novoGrupo;
        if (this.grupoAtual != null) {
            this.grupoAtual.adicionarObservador(this);
        }
    }

    @Override
    public void atualizar(Grupo grupo, Transacao transacao) {
        if (grupo != null && lblSaldoTotal != null) {
            lblSaldoTotal.setText("Saldo total: " + formatarMoeda(grupo.getSaldo()));
        }
    }

    private void configurarFormularioPopup() {
        comboTipoSaldo.valueProperty().addListener((obs, antigo, novo) -> {
            if ("Personalizado".equals(novo)) {
                comboTipoSaldo.setVisible(false);
                comboTipoSaldo.setManaged(false);

                boxTipoSaldoPersonalizado.setVisible(true);
                boxTipoSaldoPersonalizado.setManaged(true);
                txtTipoSaldoPersonalizado.requestFocus();
            }
        });
    }

    // busca o Grupo pelo codigoGrupo, salva na SessaoUsuario e carrega os saldos do banco
    public void carregarDadosGrupo(String codigoGrupo) {
        try {
            int grupoId = Integer.parseInt(codigoGrupo);
            Grupo grupoBanco = grupoDAO.buscarPorId(grupoId);
            if (grupoBanco != null) {
                vincularGrupoObservado(grupoBanco);
                SessaoUsuario.setGrupoAtual(grupoBanco);
                lblNomeGrupo.setText(grupoBanco.getNome());
                atualizarInfoDestinatarioPix();

                this.saldosCarregados = transacaoDAO.listarSaldosPorGrupo(grupoId);
                carregarSaldos(this.saldosCarregados);
            }
        } catch (NumberFormatException | SQLException excecao) {
            exibirAlertaErro("Erro ao carregar saldos", "Não foi possível consultar os saldos no banco de dados.");
        }
    }

    // exibe os cards de Saldo por categoria e atualiza o saldo total e sua contribuição
    public void carregarSaldos(List<Saldo> saldos) {
        listaSaldos.getChildren().clear();

        double saldoTotalGrupo = 0.0;
        double suaContribuicao = 0.0;

        if (saldos == null || saldos.isEmpty()) {
            Label lblVazio = new Label("Nenhum saldo cadastrado neste grupo.");
            lblVazio.getStyleClass().add("texto-despesa-item");
            listaSaldos.getChildren().add(lblVazio);
        } else {
            for (Saldo saldo : saldos) {
                saldoTotalGrupo += saldo.getValorTotalAprovado();
                for (Contribuinte contribuinte : saldo.contribuintes) {
                    if (contribuinte.aprovado && isUsuarioAtual(contribuinte)) {
                        suaContribuicao += contribuinte.valor;
                    }
                }
                adicionarCardSaldo(saldo);
            }
        }

        if (this.grupoAtual != null) {
            this.grupoAtual.setSaldo(saldoTotalGrupo);
        }

        lblSaldoTotal.setText("Saldo total: " + formatarMoeda(saldoTotalGrupo));
        lblSuaContribuicao.setText("Sua contribuição: " + formatarMoeda(suaContribuicao));
    }

    // monta o card expansível de uma categoria de Saldo com o total aprovado e contribuintes
    private void adicionarCardSaldo(Saldo saldo) {
        VBox containerSaldo = new VBox(14);
        containerSaldo.setMaxWidth(Double.MAX_VALUE);

        String tituloFormatado = saldo.categoria.toLowerCase(Locale.ROOT).startsWith("saldo ")
                ? saldo.categoria + ":"
                : "Saldo " + saldo.categoria + ":";

        Label lblTitulo = new Label(tituloFormatado);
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
        boxDetalhes.setPadding(new Insets(0, 24, 0, 0));
        boxDetalhes.setVisible(false);
        boxDetalhes.setManaged(false);

        // coluna esquerda: valor total e botão comprovantes
        VBox colEsquerda = new VBox(14);
        colEsquerda.setAlignment(Pos.TOP_LEFT);
        colEsquerda.setMinWidth(260);
        colEsquerda.setPrefWidth(260);

        Label lblValorTotal = new Label("Valor total: " + formatarMoeda(saldo.getValorTotalAprovado()));
        lblValorTotal.getStyleClass().add("texto-despesa-item");

        Button btnComprovantes = new Button("Comprovantes");
        btnComprovantes.getStyleClass().add("botao-acao-despesa");
        btnComprovantes.setOnAction(e -> abrirPopupComprovantes(saldo));

        colEsquerda.getChildren().addAll(lblValorTotal, btnComprovantes);

        // coluna direita: contribuintes
        VBox colDireita = new VBox(8);
        colDireita.setAlignment(Pos.TOP_CENTER);
        colDireita.setPrefWidth(260);
        colDireita.setMaxWidth(260);

        Label lblTituloContribuintes = new Label("Contribuintes:");
        lblTituloContribuintes.getStyleClass().add("texto-despesa-item");
        colDireita.getChildren().add(lblTituloContribuintes);

        if (saldo.contribuintes == null || saldo.contribuintes.isEmpty()) {
            Label lblNenhum = new Label("Nenhum");
            lblNenhum.getStyleClass().add("texto-despesa-item");
            colDireita.getChildren().add(lblNenhum);
        } else {
            for (Contribuinte contribuinte : saldo.contribuintes) {
                Label lblContrib = new Label(contribuinte.nomeMembro + ": " + formatarMoeda(contribuinte.valor));
                lblContrib.getStyleClass().add("texto-despesa-item");
                lblContrib.setWrapText(true);
                lblContrib.setTextAlignment(TextAlignment.CENTER);
                lblContrib.setMaxWidth(260);

                if (!contribuinte.aprovado) {
                    lblContrib.setOpacity(0.5);
                }

                colDireita.getChildren().add(lblContrib);
            }
        }

        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);

        boxDetalhes.getChildren().addAll(colEsquerda, espaco, colDireita);

        btnToggle.setOnAction(e -> {
            boolean estaAberto = boxDetalhes.isVisible();
            boxDetalhes.setVisible(!estaAberto);
            boxDetalhes.setManaged(!estaAberto);
            lblTriangulo.setText(estaAberto ? "▼" : "▲");
        });

        containerSaldo.getChildren().addAll(btnToggle, boxDetalhes);
        listaSaldos.getChildren().add(containerSaldo);
    }

    // popup 1: adicionar saldo

    @FXML
    private void abrirAdicionarSaldo() {
        limparPopupAdicionarSaldo();
        recarregarGrupoAtualizado();
        atualizarInfoDestinatarioPix();
        carregarOpcoesTipoSaldo();

        overlayAdicionarSaldo.setVisible(true);
        overlayAdicionarSaldo.setManaged(true);
    }

    // recarrega os dados do grupo do banco para refletir alterações recentes de destinatário
    private void recarregarGrupoAtualizado() {
        if (grupoAtual == null || grupoAtual.getId() == null) {
            return;
        }
        try {
            Grupo grupoBanco = grupoDAO.buscarPorId(grupoAtual.getId());
            if (grupoBanco != null) {
                vincularGrupoObservado(grupoBanco);
                SessaoUsuario.setGrupoAtual(grupoBanco);
            }
        } catch (SQLException ignored) {
            // Mantém a instância atual em memória se houver falha momentânea
        }
    }

    // atualiza no popup os dados do destinatário definido para receber o Pix das contribuições
    private void atualizarInfoDestinatarioPix() {
        this.destinatarioPixAtual = (grupoAtual != null) ? grupoAtual.getDestinatarioPix() : null;

        lblFeedbackPixDestinatario.setVisible(false);
        lblFeedbackPixDestinatario.setManaged(false);

        if (destinatarioPixAtual == null) {
            lblDestinatarioPixNome.setText("Destinatário do Pix: Não definido");
            lblDestinatarioPixChave.setText("Pix: Nenhum destinatário disponível");
            btnCopiarPixDestinatario.setDisable(true);
            return;
        }

        lblDestinatarioPixNome.setText("Destinatário do Pix: " + destinatarioPixAtual.getNome());
        String chavePix = destinatarioPixAtual.getPix();
        if (chavePix != null && !chavePix.isBlank()) {
            lblDestinatarioPixChave.setText("Pix: " + chavePix);
            btnCopiarPixDestinatario.setDisable(false);
        } else {
            lblDestinatarioPixChave.setText("Pix: Não cadastrado pelo destinatário");
            btnCopiarPixDestinatario.setDisable(true);
        }
    }

    // copia a chave Pix do destinatário do grupo para a área de transferência
    @FXML
    private void copiarPixDestinatario() {
        if (destinatarioPixAtual == null
                || destinatarioPixAtual.getPix() == null
                || destinatarioPixAtual.getPix().isBlank()) {
            return;
        }

        ClipboardContent conteudo = new ClipboardContent();
        conteudo.putString(destinatarioPixAtual.getPix());
        Clipboard.getSystemClipboard().setContent(conteudo);

        lblFeedbackPixDestinatario.setText("Chave Pix copiada!");
        lblFeedbackPixDestinatario.setVisible(true);
        lblFeedbackPixDestinatario.setManaged(true);
    }

    @FXML
    private void fecharPopupAdicionarSaldo() {
        overlayAdicionarSaldo.setVisible(false);
        overlayAdicionarSaldo.setManaged(false);
        arquivoComprovanteSelecionado = null;
    }

    @FXML
    private void consumirClique(MouseEvent event) {
        event.consume();
    }

    @FXML
    private void voltarSelectTipoSaldo() {
        txtTipoSaldoPersonalizado.clear();
        boxTipoSaldoPersonalizado.setVisible(false);
        boxTipoSaldoPersonalizado.setManaged(false);

        comboTipoSaldo.setValue(null);
        comboTipoSaldo.setVisible(true);
        comboTipoSaldo.setManaged(true);
    }

    private void carregarOpcoesTipoSaldo() {
        Set<String> opcoes = new LinkedHashSet<>();
        opcoes.add("Geral");

        if (saldosCarregados != null) {
            for (Saldo saldo : saldosCarregados) {
                opcoes.add(saldo.categoria);
            }
        }

        opcoes.add("Energia");
        opcoes.add("Água");
        opcoes.add("Restaurante");
        opcoes.add("Aluguel");
        opcoes.add("Comida");
        opcoes.add("Lazer");
        opcoes.add("Personalizado");

        comboTipoSaldo.getItems().setAll(opcoes);
    }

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

        File arquivo = fileChooser.showOpenDialog(overlayAdicionarSaldo.getScene().getWindow());
        if (arquivo != null) {
            arquivoComprovanteSelecionado = arquivo;
            btnEscolherComprovante.setText(arquivo.getName());
            lblAvisoAdicionarSaldo.setVisible(false);
            lblAvisoAdicionarSaldo.setManaged(false);
        }
    }

    // valida o depósito, salva o comprovante na pasta local e registra a Contribuicao pendente
    @FXML
    private void salvarNovoSaldo() {
        lblAvisoAdicionarSaldo.setVisible(false);
        lblAvisoAdicionarSaldo.setManaged(false);

        String textoValor = txtValorSaldo.getText().trim()
                .replace("R$", "")
                .replace(" ", "")
                .replace(",", ".");

        double valor;
        try {
            valor = Double.parseDouble(textoValor);
            if (valor <= 0) {
                mostrarAvisoAdicionarSaldo("Digite um valor maior que zero.");
                return;
            }
        } catch (NumberFormatException excecao) {
            mostrarAvisoAdicionarSaldo("Digite um valor numérico válido.");
            return;
        }

        String categoria;
        if (boxTipoSaldoPersonalizado.isVisible()) {
            categoria = txtTipoSaldoPersonalizado.getText().trim();
            if (categoria.isEmpty()) {
                mostrarAvisoAdicionarSaldo("Digite o tipo de saldo personalizado.");
                return;
            }
        } else {
            categoria = comboTipoSaldo.getValue();
            if (categoria == null || categoria.isBlank()) {
                mostrarAvisoAdicionarSaldo("Selecione o tipo de saldo.");
                return;
            }
        }

        if (arquivoComprovanteSelecionado == null) {
            mostrarAvisoAdicionarSaldo("Anexe o comprovante do depósito.");
            return;
        }

        Usuario usuarioLogado = SessaoUsuario.getUsuarioLogado();
        if (usuarioLogado == null || usuarioLogado.getId() == null || grupoAtual == null || grupoAtual.getId() == null) {
            mostrarAvisoAdicionarSaldo("Sessão inválida. Retorne à tela inicial e tente novamente.");
            return;
        }

        try {
            String caminhoPersistido = copiarComprovanteParaPastaLocal(arquivoComprovanteSelecionado);
            String descricao = "Depósito de saldo - " + categoria;
            Contribuicao novaContribuicao = new Contribuicao(valor, LocalDate.now(), usuarioLogado, descricao);
            Integer destinatarioId = (destinatarioPixAtual != null) ? destinatarioPixAtual.getId() : null;

            transacaoDAO.salvarContribuicaoComComprovante(
                    novaContribuicao,
                    grupoAtual,
                    categoria,
                    arquivoComprovanteSelecionado.getName(),
                    caminhoPersistido,
                    destinatarioId,
                    false
            );

            this.saldosCarregados = transacaoDAO.listarSaldosPorGrupo(grupoAtual.getId());
            carregarSaldos(this.saldosCarregados);
            fecharPopupAdicionarSaldo();
        } catch (SQLException excecao) {
            mostrarAvisoAdicionarSaldo("Erro ao salvar o saldo no banco de dados.");
        }
    }

    // copia o comprovante selecionado para a pasta local da aplicação
    private String copiarComprovanteParaPastaLocal(File origem) {
        try {
            Path diretorioDestino = Paths.get(PASTA_COMPROVANTES);
            Files.createDirectories(diretorioDestino);

            String nomeUnico = System.currentTimeMillis() + "_" + origem.getName();
            Path destino = diretorioDestino.resolve(nomeUnico);
            Files.copy(origem.toPath(), destino, StandardCopyOption.REPLACE_EXISTING);
            return destino.toString();
        } catch (IOException excecao) {
            return origem.getAbsolutePath();
        }
    }

    private void limparPopupAdicionarSaldo() {
        txtValorSaldo.clear();
        txtTipoSaldoPersonalizado.clear();
        boxTipoSaldoPersonalizado.setVisible(false);
        boxTipoSaldoPersonalizado.setManaged(false);

        comboTipoSaldo.setValue(null);
        comboTipoSaldo.setVisible(true);
        comboTipoSaldo.setManaged(true);

        arquivoComprovanteSelecionado = null;
        btnEscolherComprovante.setText("Escolha aqui");

        lblAvisoAdicionarSaldo.setVisible(false);
        lblAvisoAdicionarSaldo.setManaged(false);
    }

    private void mostrarAvisoAdicionarSaldo(String mensagem) {
        lblAvisoAdicionarSaldo.setText(mensagem);
        lblAvisoAdicionarSaldo.setVisible(true);
        lblAvisoAdicionarSaldo.setManaged(true);
    }

    // popup 2: comprovantes e preview lateral

    private void abrirPopupComprovantes(Saldo saldo) {
        this.saldoComprovantesAtual = saldo;
        this.comprovanteEmPreview = null;

        fecharPreviewComprovante();
        renderizarListaComprovantes();

        overlayComprovantes.setVisible(true);
        overlayComprovantes.setManaged(true);
    }

    // renderiza os comprovantes exibindo o botão de validação apenas para criador ou administrador
    private void renderizarListaComprovantes() {
        listaComprovantesPopup.getChildren().clear();

        if (saldoComprovantesAtual == null
                || saldoComprovantesAtual.comprovantes == null
                || saldoComprovantesAtual.comprovantes.isEmpty()) {
            Label lblVazio = new Label("Nenhum comprovante enviado para este saldo.");
            lblVazio.getStyleClass().add("texto-item-comprovante");
            lblVazio.setWrapText(true);
            listaComprovantesPopup.getChildren().add(lblVazio);
            return;
        }

        boolean podeValidar = usuarioPodeValidarComprovantes();

        for (ComprovanteSaldo comp : saldoComprovantesAtual.comprovantes) {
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

    // aprova ou revoga o comprovante no banco e notifica os observadores de Grupo
    private void alternarAprovacaoComprovante(ComprovanteSaldo comp, Button btnVerificar) {
        if (grupoAtual == null || grupoAtual.getId() == null) {
            return;
        }

        if (!usuarioPodeValidarComprovantes()) {
            abrirAvisoPermissao("Apenas o criador ou administradores podem validar comprovantes.");
            return;
        }

        boolean novoStatus = !comp.aprovado;

        try {
            transacaoDAO.atualizarAprovacaoContribuicao(comp.transacaoId, grupoAtual.getId(), novoStatus);
            comp.aprovado = novoStatus;

            Grupo grupoAtualizado = grupoDAO.buscarPorId(grupoAtual.getId());
            if (grupoAtualizado != null) {
                vincularGrupoObservado(grupoAtualizado);
                SessaoUsuario.setGrupoAtual(grupoAtualizado);
            }

            if (novoStatus) {
                Usuario autor = new Usuario();
                autor.setId(comp.usuarioId);
                autor.setNome(comp.nomeMembro);
                Contribuicao contribuicaoAprovada = new Contribuicao(
                        comp.valor, LocalDate.now(), autor, saldoComprovantesAtual.categoria
                );
                grupoAtual.setSaldo(Math.max(0.0, grupoAtual.getSaldo() - comp.valor));
                grupoAtual.registrarTransacao(contribuicaoAprovada);

                if (!btnVerificar.getStyleClass().contains("botao-verificar-ativo")) {
                    btnVerificar.getStyleClass().add("botao-verificar-ativo");
                }
            } else {
                btnVerificar.getStyleClass().remove("botao-verificar-ativo");
            }

            sincronizarContribuintesComComprovantes(saldoComprovantesAtual);
            carregarSaldos(this.saldosCarregados);

            if (comprovanteEmPreview == comp && boxPreviewComprovante.isVisible()) {
                abrirPreviewComprovante(comp);
            }
        } catch (SQLException | SaldoInsuficienteException excecao) {
            exibirAlertaErro("Erro ao validar comprovante", "Não foi possível atualizar o status da contribuição.");
        }
    }

    // verifica se o usuário logado é criador ou administrador do grupo
    private boolean usuarioPodeValidarComprovantes() {
        Usuario usuarioLogado = SessaoUsuario.getUsuarioLogado();
        if (usuarioLogado == null || usuarioLogado.getId() == null || grupoAtual == null || grupoAtual.getId() == null) {
            return false;
        }

        try {
            String cargo = grupoDAO.obterCargoMembro(grupoAtual.getId(), usuarioLogado.getId());
            return "Criador".equalsIgnoreCase(cargo) || "Administrador".equalsIgnoreCase(cargo);
        } catch (SQLException excecao) {
            return false;
        }
    }

    private void sincronizarContribuintesComComprovantes(Saldo saldo) {
        if (saldo == null) {
            return;
        }

        for (Contribuinte contrib : saldo.contribuintes) {
            boolean temAprovado = saldo.comprovantes.stream()
                    .anyMatch(c -> c.transacaoId == contrib.transacaoId && c.aprovado);
            contrib.aprovado = temAprovado;
        }
    }

    private void abrirPreviewComprovante(ComprovanteSaldo comp) {
        this.comprovanteEmPreview = comp;
        lblTituloPreview.setText(comp.nomeArquivo);

        lblFeedbackDownload.setVisible(false);
        lblFeedbackDownload.setManaged(false);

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

        boxPreviewComprovante.setVisible(true);
        boxPreviewComprovante.setManaged(true);
    }

    private VBox criarCardPreviewDocumento(ComprovanteSaldo comp, String tipo) {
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

    private String extrairExtensao(String nomeArquivo) {
        if (nomeArquivo == null || !nomeArquivo.contains(".")) {
            return "ARQUIVO";
        }
        return nomeArquivo.substring(nomeArquivo.lastIndexOf('.') + 1).toUpperCase(Locale.ROOT);
    }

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
                    String resumoRecibo = "CommonVault - Comprovante de Saldo\n"
                            + "Contribuinte: " + comprovanteEmPreview.nomeMembro + "\n"
                            + "Valor: " + formatarMoeda(comprovanteEmPreview.valor) + "\n"
                            + "Status: " + (comprovanteEmPreview.aprovado ? "Aprovado" : "Pendente") + "\n";
                    Files.writeString(destino.toPath(), resumoRecibo, StandardCharsets.UTF_8);
                }

                lblFeedbackDownload.setText("Comprovante salvo com sucesso!");
                lblFeedbackDownload.setVisible(true);
                lblFeedbackDownload.setManaged(true);
            } catch (IOException excecao) {
                lblFeedbackDownload.setText("Erro ao salvar o arquivo.");
                lblFeedbackDownload.setVisible(true);
                lblFeedbackDownload.setManaged(true);
            }
        }
    }

    @FXML
    private void fecharPreviewComprovante() {
        boxPreviewComprovante.setVisible(false);
        boxPreviewComprovante.setManaged(false);
        areaPreviewConteudo.getChildren().clear();
        comprovanteEmPreview = null;
    }

    @FXML
    private void fecharPopupComprovantes() {
        fecharPreviewComprovante();
        overlayComprovantes.setVisible(false);
        overlayComprovantes.setManaged(false);
        saldoComprovantesAtual = null;
    }

    // popup 3: abater saldo + histórico dos últimos abatimentos

    @FXML
    private void abrirAbaterSaldo() {
        if (!usuarioPodeValidarComprovantes()) {
            abrirAvisoPermissao("Apenas o criador ou administradores podem abater o saldo do grupo.");
            return;
        }

        txtValorAbater.clear();
        txtMotivoAbater.clear();
        lblAvisoAbaterSaldo.setVisible(false);
        lblAvisoAbaterSaldo.setManaged(false);

        comboTipoSaldoAbater.getItems().clear();
        if (saldosCarregados != null) {
            for (Saldo saldo : saldosCarregados) {
                if (saldo.getValorTotalAprovado() > 0) {
                    comboTipoSaldoAbater.getItems().add(saldo.categoria);
                }
            }
        }
        if (!comboTipoSaldoAbater.getItems().isEmpty()) {
            comboTipoSaldoAbater.setValue(comboTipoSaldoAbater.getItems().get(0));
        }

        carregarHistoricoAbatimentos();

        overlayAbaterSaldo.setVisible(true);
        overlayAbaterSaldo.setManaged(true);
    }

    @FXML
    private void fecharPopupAbaterSaldo() {
        overlayAbaterSaldo.setVisible(false);
        overlayAbaterSaldo.setManaged(false);
    }

    // popup 4: aviso de permissão

    private void abrirAvisoPermissao(String mensagem) {
        lblMensagemAvisoPermissao.setText(mensagem);
        overlayAvisoPermissao.setVisible(true);
        overlayAvisoPermissao.setManaged(true);
    }

    @FXML
    private void fecharPopupAvisoPermissao() {
        overlayAvisoPermissao.setVisible(false);
        overlayAvisoPermissao.setManaged(false);
    }

    @FXML
    private void salvarAbatimentoSaldo() {
        lblAvisoAbaterSaldo.setVisible(false);
        lblAvisoAbaterSaldo.setManaged(false);

        if (!usuarioPodeValidarComprovantes()) {
            mostrarAvisoAbaterSaldo("Apenas o criador ou administradores podem abater o saldo.");
            return;
        }

        String categoria = comboTipoSaldoAbater.getValue();
        if (categoria == null || categoria.isBlank()) {
            mostrarAvisoAbaterSaldo("Selecione qual saldo deseja abater.");
            return;
        }

        String textoValor = txtValorAbater.getText().trim()
                .replace("R$", "")
                .replace(" ", "")
                .replace(",", ".");

        double valor;
        try {
            valor = Double.parseDouble(textoValor);
            if (valor <= 0) {
                mostrarAvisoAbaterSaldo("Digite um valor maior que zero.");
                return;
            }
        } catch (NumberFormatException excecao) {
            mostrarAvisoAbaterSaldo("Digite um valor numérico válido.");
            return;
        }

        Saldo saldoSelecionado = null;
        for (Saldo s : saldosCarregados) {
            if (s.categoria.equalsIgnoreCase(categoria)) {
                saldoSelecionado = s;
                break;
            }
        }

        double disponivelCategoria = (saldoSelecionado != null) ? saldoSelecionado.getValorTotalAprovado() : 0.0;
        if (valor > disponivelCategoria + 0.001) {
            mostrarAvisoAbaterSaldo("Saldo insuficiente nesta categoria (disponível: " + formatarMoeda(disponivelCategoria) + ").");
            return;
        }

        Usuario usuarioLogado = SessaoUsuario.getUsuarioLogado();
        if (usuarioLogado == null || usuarioLogado.getId() == null || grupoAtual == null || grupoAtual.getId() == null) {
            mostrarAvisoAbaterSaldo("Sessão inválida. Retorne à tela inicial e tente novamente.");
            return;
        }

        String motivoDigitado = txtMotivoAbater.getText().trim();
        String descricao = motivoDigitado.isEmpty()
                ? "Abatimento de saldo - " + categoria
                : motivoDigitado;

        try {
            Despesa abatimento = new Despesa(valor, LocalDate.now(), usuarioLogado, categoria, descricao, true);
            grupoAtual.registrarTransacao(abatimento);

            transacaoDAO.registrarAbatimentoSaldo(abatimento, grupoAtual, categoria);

            this.saldosCarregados = transacaoDAO.listarSaldosPorGrupo(grupoAtual.getId());
            carregarSaldos(this.saldosCarregados);
            carregarHistoricoAbatimentos();
            fecharPopupAbaterSaldo();
        } catch (SaldoInsuficienteException excecao) {
            mostrarAvisoAbaterSaldo(excecao.getMessage());
        } catch (SQLException excecao) {
            mostrarAvisoAbaterSaldo("Erro ao registrar o abatimento no banco de dados.");
        }
    }

    private void carregarHistoricoAbatimentos() {
        listaHistoricoAbatimentos.getChildren().clear();

        if (grupoAtual == null || grupoAtual.getId() == null) {
            return;
        }

        try {
            List<RegistroAbatimento> ultimos = transacaoDAO.listarUltimosAbatimentos(grupoAtual.getId(), 8);
            if (ultimos.isEmpty()) {
                Label lblVazio = new Label("Nenhum abatimento registrado ainda.");
                lblVazio.getStyleClass().add("info-porcentagem-vazia");
                listaHistoricoAbatimentos.getChildren().add(lblVazio);
                return;
            }

            DateTimeFormatter fmtEntrada = DateTimeFormatter.ISO_LOCAL_DATE;
            DateTimeFormatter fmtSaida = DateTimeFormatter.ofPattern("dd/MM/yyyy");

            for (RegistroAbatimento item : ultimos) {
                String dataFormatada = item.data;
                try {
                    dataFormatada = LocalDate.parse(item.data, fmtEntrada).format(fmtSaida);
                } catch (Exception ignored) {
                    // Mantém o texto original da data se não estiver no formato ISO
                }

                String textoLinha = dataFormatada + " • " + item.nomeMembro
                        + " abateu " + formatarMoeda(item.valor)
                        + " (" + item.categoria + ")";

                if (item.descricao != null && !item.descricao.isBlank()
                        && !item.descricao.startsWith("Abatimento de saldo - ")) {
                    textoLinha += " — " + item.descricao;
                }

                Label lblItem = new Label(textoLinha);
                lblItem.getStyleClass().add("info-porcentagem-vazia");
                lblItem.setWrapText(true);
                listaHistoricoAbatimentos.getChildren().add(lblItem);
            }
        } catch (SQLException excecao) {
            Label lblErro = new Label("Não foi possível carregar o histórico.");
            lblErro.getStyleClass().add("info-porcentagem-vazia");
            listaHistoricoAbatimentos.getChildren().add(lblErro);
        }
    }

    private void mostrarAvisoAbaterSaldo(String mensagem) {
        lblAvisoAbaterSaldo.setText(mensagem);
        lblAvisoAbaterSaldo.setVisible(true);
        lblAvisoAbaterSaldo.setManaged(true);
    }

    private boolean isUsuarioAtual(Contribuinte contribuinte) {
        Usuario usuarioLogado = SessaoUsuario.getUsuarioLogado();
        if (usuarioLogado == null || contribuinte == null) {
            return false;
        }
        if (usuarioLogado.getId() != null && usuarioLogado.getId() == contribuinte.usuarioId) {
            return true;
        }
        return usuarioLogado.getNome() != null && usuarioLogado.getNome().equalsIgnoreCase(contribuinte.nomeMembro);
    }

    private String formatarMoeda(double valor) {
        return String.format(Locale.of("pt", "BR"), "R$ %.2f", valor);
    }

    @FXML
    protected void irParaHome() {
        if (grupoAtual != null) {
            grupoAtual.removerObservador(this);
        }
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
    protected void irParaDespesas() {
        trocarTela("despesas-view.fxml");
    }

    @FXML
    protected void irParaConfig() {
        trocarTela("config-view.fxml");
    }

    // carrega o fxml informado e repassa o codigoGrupo para o próximo controller
    private void trocarTela(String fxml) {
        try {
            if (grupoAtual != null) {
                grupoAtual.removerObservador(this);
            }

            FXMLLoader loader = new FXMLLoader(getClass().getResource(fxml));
            Parent root = loader.load();

            String codigoGrupo = (grupoAtual != null && grupoAtual.getId() != null)
                    ? String.valueOf(grupoAtual.getId())
                    : null;

            Object controller = loader.getController();
            if (codigoGrupo != null) {
                if (controller instanceof DespesasController despesasController) {
                    despesasController.carregarDadosGrupo(codigoGrupo);
                } else if (controller instanceof MembrosController membrosController) {
                    membrosController.carregarDadosGrupo(codigoGrupo);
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