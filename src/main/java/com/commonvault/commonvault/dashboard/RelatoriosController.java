package com.commonvault.commonvault.dashboard;

import com.commonvault.commonvault.FotoPerfilUtil;
import com.commonvault.commonvault.SessaoUsuario;
import com.commonvault.commonvault.model.Grupo;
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
import javafx.scene.control.ProgressBar;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Map;

// controla a geração e exibição dos relatórios financeiros do grupo por período
public class RelatoriosController {

    @FXML
    private Label lblNomeGrupo;

    @FXML
    private ImageView fotoPerfil;

    @FXML
    private Button btnEscolher;

    @FXML
    private VBox boxVazio;

    @FXML
    private VBox boxEmConstrucao;

    @FXML
    private Label lblTempoEscolhido;

    @FXML
    private StackPane overlayPopup;

    @FXML
    private ComboBox<String> comboTempo;

    private final GrupoDAO grupoDAO = new GrupoDAO();
    private final TransacaoDAO transacaoDAO = new TransacaoDAO();
    private Grupo grupoAtual;

    // carrega a foto do Usuario logado, preenche os períodos e puxa o Grupo da SessaoUsuario
    @FXML
    public void initialize() {
        Usuario usuarioLogado = SessaoUsuario.getUsuarioLogado();
        if (usuarioLogado != null) {
            FotoPerfilUtil.aplicarAvatarCircular(fotoPerfil, usuarioLogado.getFotoCaminho());
        }

        comboTempo.getItems().setAll("Semanal", "Mensal", "Trimestral", "Anual");

        Grupo grupoSessao = SessaoUsuario.getGrupoAtual();
        if (grupoSessao != null && grupoSessao.getId() != null) {
            carregarDadosGrupo(String.valueOf(grupoSessao.getId()));
        }
    }

    // busca o Grupo pelo codigoGrupo, salva na SessaoUsuario e atualiza o título
    public void carregarDadosGrupo(String codigoGrupo) {
        try {
            int grupoId = Integer.parseInt(codigoGrupo);
            Grupo grupoBanco = grupoDAO.buscarPorId(grupoId);
            if (grupoBanco != null) {
                this.grupoAtual = grupoBanco;
                SessaoUsuario.setGrupoAtual(grupoBanco);
                lblNomeGrupo.setText(grupoBanco.getNome());
            }
        } catch (NumberFormatException | SQLException excecao) {
            exibirAlertaErro("Erro ao carregar grupo", "Não foi possível consultar os dados do grupo.");
        }
    }

    @FXML
    protected void abrirPopupTempo() {
        overlayPopup.setVisible(true);
        overlayPopup.setManaged(true);
    }

    @FXML
    protected void fecharPopupTempo(MouseEvent event) {
        if (event.getTarget() == overlayPopup) {
            overlayPopup.setVisible(false);
            overlayPopup.setManaged(false);
        }
    }

    // aplica o período escolhido no combo, monta o relatório e fecha o popup
    @FXML
    protected void selecionarTempo() {
        String tempoSelecionado = comboTempo.getValue();
        if (tempoSelecionado == null) {
            return;
        }

        if (btnEscolher != null) {
            btnEscolher.setText(tempoSelecionado);
        }
        lblTempoEscolhido.setText("Relatório " + tempoSelecionado);

        renderizarRelatorioPeriodo(tempoSelecionado);

        boxVazio.setVisible(false);
        boxVazio.setManaged(false);

        boxEmConstrucao.setVisible(true);
        boxEmConstrucao.setManaged(true);

        overlayPopup.setVisible(false);
        overlayPopup.setManaged(false);
    }

    // consulta os totais no TransacaoDAO e monta as barras de gastos por categoria
    private void renderizarRelatorioPeriodo(String periodo) {
        boxEmConstrucao.getChildren().setAll(lblTempoEscolhido);

        if (grupoAtual == null || grupoAtual.getId() == null) {
            return;
        }

        LocalDate dataInicio = calcularDataInicial(periodo);

        try {
            Map<String, Double> gastosPorCategoria =
                    transacaoDAO.calcularGastosPorCategoriaNoPeriodo(grupoAtual.getId(), dataInicio);
            double totalContribuicoes =
                    transacaoDAO.calcularTotalContribuicoesNoPeriodo(grupoAtual.getId(), dataInicio);

            double totalDespesas = 0.0;
            for (double valor : gastosPorCategoria.values()) {
                totalDespesas += valor;
            }

            VBox painelResumo = new VBox(14);
            painelResumo.setAlignment(Pos.TOP_LEFT);
            painelResumo.setPadding(new Insets(12, 24, 12, 24));
            painelResumo.setMaxWidth(680);

            Label lblTotalDespesas = new Label("Total de despesas no período: " + formatarMoeda(totalDespesas));
            lblTotalDespesas.getStyleClass().add("texto-despesa-item");

            Label lblTotalAportes = new Label("Total de contribuições aprovadas: " + formatarMoeda(totalContribuicoes));
            lblTotalAportes.getStyleClass().add("texto-despesa-item");

            painelResumo.getChildren().addAll(lblTotalDespesas, lblTotalAportes);

            if (gastosPorCategoria.isEmpty()) {
                Label lblSemGastos = new Label("Nenhuma despesa registrada neste período.");
                lblSemGastos.getStyleClass().add("texto-despesa-item");
                painelResumo.getChildren().add(lblSemGastos);
            } else {
                Label lblSubtitulo = new Label("Gastos por categoria:");
                lblSubtitulo.getStyleClass().add("titulo-despesa-link");
                painelResumo.getChildren().add(lblSubtitulo);

                for (Map.Entry<String, Double> entrada : gastosPorCategoria.entrySet()) {
                    double percentual = totalDespesas > 0 ? (entrada.getValue() / totalDespesas) : 0.0;

                    HBox linhaCategoria = new HBox(12);
                    linhaCategoria.setAlignment(Pos.CENTER_LEFT);

                    Label lblNomeCategoria = new Label(entrada.getKey());
                    lblNomeCategoria.getStyleClass().add("texto-despesa-item");

                    Region espacador = new Region();
                    HBox.setHgrow(espacador, Priority.ALWAYS);

                    Label lblValorCategoria = new Label(
                            String.format(Locale.of("pt", "BR"), "%s (%.0f%%)", formatarMoeda(entrada.getValue()), percentual * 100)
                    );
                    lblValorCategoria.getStyleClass().add("texto-despesa-item");

                    linhaCategoria.getChildren().addAll(lblNomeCategoria, espacador, lblValorCategoria);

                    ProgressBar barraProgresso = new ProgressBar(percentual);
                    barraProgresso.setMaxWidth(Double.MAX_VALUE);
                    barraProgresso.setPrefHeight(10);

                    VBox itemCategoria = new VBox(4, linhaCategoria, barraProgresso);
                    painelResumo.getChildren().add(itemCategoria);
                }
            }

            boxEmConstrucao.getChildren().add(painelResumo);
        } catch (SQLException excecao) {
            exibirAlertaErro("Erro ao gerar relatório", "Não foi possível consultar os dados financeiros no banco.");
        }
    }

    // calcula a data inicial com base no período selecionado
    private LocalDate calcularDataInicial(String periodo) {
        LocalDate hoje = LocalDate.now();
        return switch (periodo) {
            case "Semanal" -> hoje.minusDays(7);
            case "Trimestral" -> hoje.minusMonths(3);
            case "Anual" -> hoje.minusYears(1);
            default -> hoje.minusMonths(1);
        };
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
    protected void abrirMembros() {
        trocarTela("membros-view.fxml");
    }

    @FXML
    protected void abrirDespesas() {
        trocarTela("despesas-view.fxml");
    }

    @FXML
    protected void abrirSaldo() {
        trocarTela("saldo-view.fxml");
    }

    @FXML
    protected void abrirConfiguracoes() {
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
                if (controller instanceof MembrosController membrosController) {
                    membrosController.carregarDadosGrupo(codigoGrupo);
                } else if (controller instanceof DespesasController despesasController) {
                    despesasController.carregarDadosGrupo(codigoGrupo);
                } else if (controller instanceof SaldoController saldoController) {
                    saldoController.carregarDadosGrupo(codigoGrupo);
                } else if (controller instanceof ConfigController configController) {
                    configController.carregarDadosGrupo(codigoGrupo);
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