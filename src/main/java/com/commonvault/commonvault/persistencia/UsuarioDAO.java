package com.commonvault.commonvault.persistencia;

import com.commonvault.commonvault.model.Usuario;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class UsuarioDAO {

    // recebe um objeto Usuario, salva no banco e guarda nele o id gerado
    public void salvar(Usuario usuario) throws SQLException {
        String sql = "INSERT INTO Usuarios (tag, nome, senha, renda, pix, foto_caminho) VALUES (?, ?, ?, ?, ?, ?);";

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            instrucao.setString(1, usuario.getTag());
            instrucao.setString(2, usuario.getNome());
            instrucao.setString(3, usuario.getSenha());
            instrucao.setDouble(4, usuario.getRenda());
            instrucao.setString(5, usuario.getPix());
            instrucao.setString(6, usuario.getFotoCaminho());
            instrucao.executeUpdate();

            try (ResultSet chavesGeradas = instrucao.getGeneratedKeys()) {
                if (chavesGeradas.next()) {
                    usuario.setId(chavesGeradas.getInt(1));
                }
            }
        }
    }

    // envia tagInformada e senha no banco e retorna o Usuario correspondente (ou null se não bater)
    public Usuario autenticar(String tagInformada, String senha) throws SQLException {
        String tagFormatada = tagInformada.startsWith("@") ? tagInformada.trim() : "@" + tagInformada.trim();
        String sql = "SELECT id, tag, nome, senha, renda, pix, foto_caminho FROM Usuarios WHERE tag = ? AND senha = ?;";

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setString(1, tagFormatada);
            instrucao.setString(2, senha);

            try (ResultSet resultado = instrucao.executeQuery()) {
                if (resultado.next()) {
                    return mapearUsuario(resultado);
                }
            }
        }
        return null;
    }

    // procura um Usuario pela tagInformada (com ou sem '@') e devolve null se não achar
    public Usuario buscarPorTag(String tagInformada) throws SQLException {
        String tagFormatada = tagInformada.startsWith("@") ? tagInformada.trim() : "@" + tagInformada.trim();
        String sql = "SELECT id, tag, nome, senha, renda, pix, foto_caminho FROM Usuarios WHERE tag = ?;";

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setString(1, tagFormatada);

            try (ResultSet resultado = instrucao.executeQuery()) {
                if (resultado.next()) {
                    return mapearUsuario(resultado);
                }
            }
        }
        return null;
    }

    // retorna todos os Usuario cadastrados em ordem alfabética
    public List<Usuario> listarTodos() throws SQLException {
        String sql = "SELECT id, tag, nome, senha, renda, pix, foto_caminho FROM Usuarios ORDER BY nome;";
        List<Usuario> usuarios = new ArrayList<>();

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {

            while (resultado.next()) {
                usuarios.add(mapearUsuario(resultado));
            }
        }
        return usuarios;
    }

    // monta um objeto Usuario a partir da linha atual do ResultSet resultado
    private Usuario mapearUsuario(ResultSet resultado) throws SQLException {
        Usuario usuario = new Usuario(
                resultado.getString("tag"),
                resultado.getString("nome"),
                resultado.getString("senha"),
                resultado.getDouble("renda"),
                resultado.getString("pix")
        );
        usuario.setId(resultado.getInt("id"));
        usuario.setFotoCaminho(resultado.getString("foto_caminho"));
        return usuario;
    }

    // muda a chave pix do usuário dono de usuarioId para novoPix (pode ser null se remover)
    public void atualizarPix(int usuarioId, String novoPix) throws SQLException {
        String sql = "UPDATE Usuarios SET pix = ? WHERE id = ?;";

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setString(1, novoPix);
            instrucao.setInt(2, usuarioId);
            instrucao.executeUpdate();
        }
    }

    // atualiza no banco os dados do objeto Usuario recebido
    public void atualizarPerfil(Usuario usuario) throws SQLException {
        String sql = "UPDATE Usuarios "
                + "SET tag = ?, nome = ?, senha = ?, renda = ?, pix = ?, foto_caminho = ? "
                + "WHERE id = ?;";

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setString(1, usuario.getTag());
            instrucao.setString(2, usuario.getNome());
            instrucao.setString(3, usuario.getSenha());
            instrucao.setDouble(4, usuario.getRenda());
            instrucao.setString(5, usuario.getPix());
            instrucao.setString(6, usuario.getFotoCaminho());
            instrucao.setInt(7, usuario.getId());
            instrucao.executeUpdate();
        }
    }

    // apaga a conta de usuarioId e todos os registros ligados a ela
    public void excluirConta(int usuarioId) throws SQLException {
        String sqlExcluirRateios = "DELETE FROM Rateios WHERE usuario_id = ?;";
        String sqlExcluirTransacoes = "DELETE FROM Transacoes WHERE usuario_id = ?;";
        String sqlExcluirMembros = "DELETE FROM Membros_Grupo WHERE usuario_id = ?;";
        String sqlExcluirUsuario = "DELETE FROM Usuarios WHERE id = ?;";

        try (Connection conexao = ConexaoBD.obterConexao()) {
            // desativa autoCommit pra garantir que ou apaga tudo junto ou desfaz se der erro no meio
            conexao.setAutoCommit(false);
            try {
                try (PreparedStatement stmt = conexao.prepareStatement(sqlExcluirRateios)) {
                    stmt.setInt(1, usuarioId);
                    stmt.executeUpdate();
                }
                try (PreparedStatement stmt = conexao.prepareStatement(sqlExcluirTransacoes)) {
                    stmt.setInt(1, usuarioId);
                    stmt.executeUpdate();
                }
                try (PreparedStatement stmt = conexao.prepareStatement(sqlExcluirMembros)) {
                    stmt.setInt(1, usuarioId);
                    stmt.executeUpdate();
                }
                try (PreparedStatement stmt = conexao.prepareStatement(sqlExcluirUsuario)) {
                    stmt.setInt(1, usuarioId);
                    stmt.executeUpdate();
                }
                conexao.commit();
            } catch (SQLException excecao) {
                conexao.rollback();
                throw excecao;
            } finally {
                conexao.setAutoCommit(true);
            }
        }
    }

    // salva o usuarioId na tabela Sessao_Ativa para manter o login ativo
    public void salvarSessaoAtiva(int usuarioId) throws SQLException {
        String sql = "INSERT OR REPLACE INTO Sessao_Ativa (id, usuario_id) VALUES (1, ?);";

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setInt(1, usuarioId);
            instrucao.executeUpdate();
        }
    }

    // limpa a tabela Sessao_Ativa quando o usuário sai da conta
    public void limparSessaoAtiva() throws SQLException {
        String sql = "DELETE FROM Sessao_Ativa;";

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.executeUpdate();
        }
    }

    // verifica se ficou alguma sessão salva na Sessao_Ativa e devolve o Usuario (ou null se não tiver)
    public Usuario recuperarUsuarioSessaoAtiva() throws SQLException {
        String sql = "SELECT u.id, u.tag, u.nome, u.senha, u.renda, u.pix, u.foto_caminho "
                + "FROM Sessao_Ativa s "
                + "INNER JOIN Usuarios u ON s.usuario_id = u.id "
                + "WHERE s.id = 1;";

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {

            if (resultado.next()) {
                Usuario usuario = new Usuario(
                        resultado.getString("tag"),
                        resultado.getString("nome"),
                        resultado.getString("senha"),
                        resultado.getDouble("renda"),
                        resultado.getString("pix")
                );
                usuario.setId(resultado.getInt("id"));
                usuario.setFotoCaminho(resultado.getString("foto_caminho"));
                return usuario;
            }
        }

        return null;
    }
}