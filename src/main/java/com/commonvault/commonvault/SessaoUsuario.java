package com.commonvault.commonvault;

import com.commonvault.commonvault.model.Grupo;
import com.commonvault.commonvault.model.Usuario;
import com.commonvault.commonvault.persistencia.UsuarioDAO;

import java.sql.SQLException;

public final class SessaoUsuario {

    private static final UsuarioDAO USUARIO_DAO = new UsuarioDAO();

    private static Usuario usuarioLogado;
    private static Grupo grupoAtual;

    private SessaoUsuario() {
    }

    // define o usuário autenticado na memória e persiste sua sessão no banco local
    public static void setUsuarioLogado(Usuario usuario) {
        usuarioLogado = usuario;

        if (usuario != null && usuario.getId() > 0) {
            try {
                USUARIO_DAO.salvarSessaoAtiva(usuario.getId());
            } catch (SQLException ignored) {
                // Mantém a sessão ativa em memória mesmo se houver falha pontual de gravação
            }
        }
    }

    // retorna o usuário atualmente autenticado ou null caso não haja sessão ativa
    public static Usuario getUsuarioLogado() {
        return usuarioLogado;
    }

    // define o grupo selecionado na tela inicial para exibição no painel
    public static void setGrupoAtual(Grupo grupo) {
        grupoAtual = grupo;
    }

    // retorna o grupo ativo no painel no momento
    public static Grupo getGrupoAtual() {
        return grupoAtual;
    }

    // restaura a sessão salva no banco de dados ao abrir o aplicativo
    public static boolean recuperarSessaoSalva() throws SQLException {
        Usuario usuarioSalvo = USUARIO_DAO.recuperarUsuarioSessaoAtiva();
        if (usuarioSalvo != null) {
            usuarioLogado = usuarioSalvo;
            return true;
        }
        return false;
    }

    // limpa os dados da sessão em memória e remove o registro persistido no banco
    public static void encerrarSessao() {
        usuarioLogado = null;
        grupoAtual = null;

        try {
            USUARIO_DAO.limparSessaoAtiva();
        } catch (SQLException ignored) {
            // Garante o encerramento da sessão em memória
        }
    }
}