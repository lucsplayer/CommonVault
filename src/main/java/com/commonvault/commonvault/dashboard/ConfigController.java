package com.commonvault.commonvault.dashboard;

import com.commonvault.commonvault.FotoPerfilUtil;
import com.commonvault.commonvault.SessaoUsuario;
import com.commonvault.commonvault.model.Grupo;
import com.commonvault.commonvault.model.Usuario;
import com.commonvault.commonvault.persistencia.GrupoDAO;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

public class ConfigController {

    @FXML
    private Label lblNomeGrupo;

    @FXML
    private ImageView fotoPerfil;

    @FXML
    private TextField txtNomeGrupo;

    @FXML
    private Label lblMsgNome;

    @FXML
    private TextField txtDescricaoGrupo;

    @FXML
    private Label lblMsgDescricao;

    @FXML
    private Label lblCodigoGrupo;

    @FXML
    private Label lblMsgCodigo;

    @FXML
    private ComboBox<Usuario> comboDestinatarioPix;

    @FXML
    private Button btnSalvarDestinatarioPix;

    @FXML
    private Label lblMsgDestinatarioPix;

    @FXML
    private StackPane overlayConfirmacao;

    @FXML
    private Label lblTextoConfirmacao;

    private enum TipoAcao {
        ALTERAR_NOME,
        ALTERAR_DESCRICAO,
        ALTERAR_DESTINATARIO_PIX,
        SAIR_GRUPO
    }

    private final GrupoDAO grupoDAO = new GrupoDAO();
    private Grupo grupoAtual;
    private TipoAcao acaoPendente;

    // carrega a foto do Usuario logado e preenche a tela com o Grupo da SessaoUsuario
    @FXML
    public void initialize() {
        configurarComboDestinatario();

        Usuario usuarioLogado = SessaoUsuario.getUsuarioLogado();
        if (usuarioLogado != null) {
            FotoPerfilUtil.aplicarAvatarCircular(fotoPerfil, usuarioLogado.getFotoCaminho());
        }

        Grupo grupoSessao = SessaoUsuario.getGrupoAtual();
        if (grupoSessao != null) {
            exibirDadosGrupo(grupoSessao);
        }
    }

    // define como cada membro e sua chave Pix aparecem no seletor de destinatário
    private void configurarComboDestinatario() {
        comboDestinatarioPix.setCellFactory(lista -> new ListCell<>() {
            @Override
            protected void updateItem(Usuario usuario, boolean empty) {
                super.updateItem(usuario, empty);
                setText(empty || usuario == null ? null : formatarItemDestinatario(usuario));
            }
        });

        comboDestinatarioPix.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(Usuario usuario, boolean empty) {
                super.updateItem(usuario, empty);
                setText(empty || usuario == null ? null : formatarItemDestinatario(usuario));
            }
        });
    }

    // formata o nome, tag e chave Pix do membro para exibição no ComboBox
    private String formatarItemDestinatario(Usuario usuario) {
        String tag = (usuario.getTag() != null && !usuario.getTag().isBlank()) ? " (" + usuario.getTag() + ")" : "";
        String pix = (usuario.getPix() != null && !usuario.getPix().isBlank())
                ? "Pix: " + usuario.getPix()
                : "Sem chave Pix cadastrada";
        return usuario.getNome() + tag + " • " + pix;
    }

    // puxa os dados do Grupo da SessaoUsuario ou busca no banco pelo codigoGrupo
    public void carregarDadosGrupo(String codigoGrupo) {
        try {
            int grupoId = Integer.parseInt(codigoGrupo);
            Grupo grupoBanco = grupoDAO.buscarPorId(grupoId);
            if (grupoBanco != null) {
                SessaoUsuario.setGrupoAtual(grupoBanco);
                exibirDadosGrupo(grupoBanco);
                return;
            }
        } catch (NumberFormatException | SQLException excecao) {
            // Caso falhe a recarga direta, utiliza o grupo em sessão se disponível
        }

        Grupo grupoSessao = SessaoUsuario.getGrupoAtual();
        if (grupoSessao != null && String.valueOf(grupoSessao.getId()).equals(codigoGrupo)) {
            exibirDadosGrupo(grupoSessao);
        } else {
            exibirAlertaErro("Erro ao carregar grupo", "Não foi possível carregar as configurações do grupo.");
        }
    }

    // preenche os campos da tela com o nome, descrição, código e destinatário do Grupo recebido
    private void exibirDadosGrupo(Grupo grupo) {
        this.grupoAtual = grupo;
        lblNomeGrupo.setText(grupo.getNome());
        txtNomeGrupo.setText(grupo.getNome());
        txtDescricaoGrupo.setText(grupo.getDescricao());
        lblCodigoGrupo.setText(grupo.getCodigo() != null ? grupo.getCodigo() : "");

        carregarOpcoesDestinatario(grupo);
    }

    // preenche o ComboBox de destinatário do Pix e aplica permissão de edição para admin/criador
    private void carregarOpcoesDestinatario(Grupo grupo) {
        List<Usuario> membros = grupo.getMembros();
        comboDestinatarioPix.getItems().setAll(membros);

        Usuario destinatarioAtual = grupo.getDestinatarioPix();
        if (destinatarioAtual != null) {
            for (Usuario membro : comboDestinatarioPix.getItems()) {
                if (membro.getId() != null && membro.getId().equals(destinatarioAtual.getId())) {
                    comboDestinatarioPix.setValue(membro);
                    break;
                }
            }
        }

        boolean podeAlterar = usuarioPodeGerenciarGrupo();
        comboDestinatarioPix.setDisable(!podeAlterar);
        btnSalvarDestinatarioPix.setVisible(podeAlterar);
        btnSalvarDestinatarioPix.setManaged(podeAlterar);

        if (!podeAlterar) {
            mostrarFeedback(lblMsgDestinatarioPix, "Apenas o criador ou administradores podem alterar o destinatário do Pix.");
        }
    }

    // verifica se o usuário logado possui cargo de Criador ou Administrador no grupo
    private boolean usuarioPodeGerenciarGrupo() {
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

    // valida o nome em txtNomeGrupo e abre o popup de confirmação
    @FXML
    private void solicitarSalvarNome() {
        ocultarMensagens();
        String novoNome = txtNomeGrupo.getText().trim();

        if (novoNome.isEmpty()) {
            mostrarFeedback(lblMsgNome, "O nome do grupo não pode ficar vazio.");
            return;
        }

        acaoPendente = TipoAcao.ALTERAR_NOME;
        abrirPopup("Certeza que deseja alterar o nome do grupo?");
    }

    // valida a descrição em txtDescricaoGrupo e abre o popup de confirmação
    @FXML
    private void solicitarSalvarDescricao() {
        ocultarMensagens();
        String novaDescricao = txtDescricaoGrupo.getText().trim();

        if (novaDescricao.isEmpty()) {
            mostrarFeedback(lblMsgDescricao, "A descrição do grupo não pode ficar vazia.");
            return;
        }

        acaoPendente = TipoAcao.ALTERAR_DESCRICAO;
        abrirPopup("Certeza que deseja alterar a descrição do grupo?");
    }

    // valida o destinatário selecionado e abre o popup de confirmação para admin/criador
    @FXML
    private void solicitarSalvarDestinatarioPix() {
        ocultarMensagens();
        if (!usuarioPodeGerenciarGrupo()) {
            mostrarFeedback(lblMsgDestinatarioPix, "Apenas o criador ou administradores podem alterar o destinatário do Pix.");
            return;
        }

        Usuario selecionado = comboDestinatarioPix.getValue();
        if (selecionado == null || selecionado.getId() == null) {
            mostrarFeedback(lblMsgDestinatarioPix, "Selecione um membro para receber o Pix das contribuições.");
            return;
        }

        acaoPendente = TipoAcao.ALTERAR_DESTINATARIO_PIX;
        abrirPopup("Certeza que deseja definir " + selecionado.getNome() + " como destinatário do Pix?");
    }

    // copia o código de lblCodigoGrupo para a área de transferência
    @FXML
    private void copiarCodigo() {
        ocultarMensagens();
        String codigo = lblCodigoGrupo.getText();

        if (codigo != null && !codigo.isBlank()) {
            ClipboardContent conteudo = new ClipboardContent();
            conteudo.putString(codigo);
            Clipboard.getSystemClipboard().setContent(conteudo);

            mostrarFeedback(lblMsgCodigo, "Código copiado!");
        }
    }

    // pede confirmação antes de remover o Usuario logado do grupoAtual
    @FXML
    private void solicitarSairGrupo() {
        ocultarMensagens();
        acaoPendente = TipoAcao.SAIR_GRUPO;
        abrirPopup("Certeza que deseja sair do grupo?");
    }

    // executa no SQLite a operação marcada em acaoPendente quando o usuário confirma
    @FXML
    private void confirmarAcao() {
        if (grupoAtual == null || grupoAtual.getId() == null) {
            fecharPopup();
            return;
        }

        try {
            if (acaoPendente == TipoAcao.ALTERAR_NOME) {
                String novoNome = txtNomeGrupo.getText().trim();
                grupoDAO.atualizarNome(grupoAtual.getId(), novoNome);
                grupoAtual.setNome(novoNome);
                lblNomeGrupo.setText(novoNome);
                fecharPopup();
                mostrarFeedback(lblMsgNome, "Nome alterado com sucesso!");

            } else if (acaoPendente == TipoAcao.ALTERAR_DESCRICAO) {
                String novaDescricao = txtDescricaoGrupo.getText().trim();
                grupoDAO.atualizarDescricao(grupoAtual.getId(), novaDescricao);
                grupoAtual.setDescricao(novaDescricao);
                fecharPopup();
                mostrarFeedback(lblMsgDescricao, "Descrição alterada com sucesso!");

            } else if (acaoPendente == TipoAcao.ALTERAR_DESTINATARIO_PIX) {
                Usuario selecionado = comboDestinatarioPix.getValue();
                if (selecionado != null && selecionado.getId() != null) {
                    grupoDAO.atualizarDestinatarioPix(grupoAtual.getId(), selecionado.getId());
                    grupoAtual.setDestinatarioPixId(selecionado.getId());
                    SessaoUsuario.setGrupoAtual(grupoAtual);
                }
                fecharPopup();
                mostrarFeedback(lblMsgDestinatarioPix, "Destinatário do Pix atualizado com sucesso!");

            } else if (acaoPendente == TipoAcao.SAIR_GRUPO) {
                Usuario usuarioLogado = SessaoUsuario.getUsuarioLogado();
                if (usuarioLogado != null && usuarioLogado.getId() != null) {
                    grupoDAO.removerMembro(grupoAtual.getId(), usuarioLogado.getId());
                    grupoAtual.removerMembro(usuarioLogado);
                }
                SessaoUsuario.setGrupoAtual(null);
                fecharPopup();
                irParaHome();
            }
        } catch (SQLException excecao) {
            fecharPopup();
            exibirAlertaErro("Erro no Banco de Dados", "Não foi possível concluir a alteração solicitada.");
        }
    }

    private void abrirPopup(String mensagem) {
        lblTextoConfirmacao.setText(mensagem);
        overlayConfirmacao.setVisible(true);
        overlayConfirmacao.setManaged(true);
    }

    @FXML
    private void fecharPopup() {
        overlayConfirmacao.setVisible(false);
        overlayConfirmacao.setManaged(false);
        acaoPendente = null;
    }

    @FXML
    private void consumirClique(MouseEvent event) {
        event.consume();
    }

    private void mostrarFeedback(Label label, String texto) {
        label.setText(texto);
        label.setVisible(true);
        label.setManaged(true);
    }

    private void ocultarMensagens() {
        lblMsgNome.setVisible(false);
        lblMsgNome.setManaged(false);
        lblMsgDescricao.setVisible(false);
        lblMsgDescricao.setManaged(false);
        lblMsgCodigo.setVisible(false);
        lblMsgCodigo.setManaged(false);
        if (usuarioPodeGerenciarGrupo()) {
            lblMsgDestinatarioPix.setVisible(false);
            lblMsgDestinatarioPix.setManaged(false);
        }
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
    protected void irParaDespesas() {
        trocarTela("despesas-view.fxml");
    }

    @FXML
    protected void irParaSaldo() {
        trocarTela("saldo-view.fxml");
    }

    // carrega o arquivo fxml informado e troca a tela do dashboard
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