package com.commonvault.commonvault.persistencia;

import com.commonvault.commonvault.model.Grupo;
import com.commonvault.commonvault.model.Usuario;

import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class GrupoDAO {

    private static final String CARACTERES_CODIGO = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final int TAMANHO_CODIGO = 10;
    private static final SecureRandom GERADOR_ALEATORIO = new SecureRandom();

    // cria um novo grupo no banco e vincula o criador como primeiro membro
    public void salvar(Grupo grupo, Usuario criador) throws SQLException {
        garantirColunaDestinatarioPix();
        String sqlGrupo = "INSERT INTO Grupos (nome, descricao, saldo, codigo, destinatario_pix_id) VALUES (?, ?, ?, ?, ?);";

        try (Connection conexao = ConexaoBD.obterConexao()) {
            String codigoGerado = (grupo.getCodigo() != null && grupo.getCodigo().matches("[A-Z0-9]{10}"))
                    ? grupo.getCodigo()
                    : gerarCodigoUnico(conexao);
            grupo.setCodigo(codigoGerado);

            Integer destinatarioInicial = (criador != null && criador.getId() != null)
                    ? criador.getId()
                    : grupo.getDestinatarioPixId();
            grupo.setDestinatarioPixId(destinatarioInicial);

            try (PreparedStatement instrucao = conexao.prepareStatement(sqlGrupo, Statement.RETURN_GENERATED_KEYS)) {
                instrucao.setString(1, grupo.getNome());
                instrucao.setString(2, grupo.getDescricao());
                instrucao.setDouble(3, grupo.getSaldo());
                instrucao.setString(4, codigoGerado);
                if (destinatarioInicial != null) {
                    instrucao.setInt(5, destinatarioInicial);
                } else {
                    instrucao.setNull(5, Types.INTEGER);
                }
                instrucao.executeUpdate();

                try (ResultSet chavesGeradas = instrucao.getGeneratedKeys()) {
                    if (chavesGeradas.next()) {
                        grupo.setId(chavesGeradas.getInt(1));
                    }
                }
            }
        }

        if (criador != null && criador.getId() != null) {
            adicionarMembro(grupo.getId(), criador.getId(), "Criador");
            grupo.adicionarMembro(criador);
        }
    }

    // registra a participação de um usuário no grupo
    public void adicionarMembro(int grupoId, int usuarioId) throws SQLException {
        adicionarMembro(grupoId, usuarioId, "Membro");
    }

    // registra a participação de um usuário no grupo com o cargo informado
    public void adicionarMembro(int grupoId, int usuarioId, String cargo) throws SQLException {
        garantirColunaCargo();
        String sql = "INSERT OR IGNORE INTO Membros_Grupo (usuario_id, grupo_id, cargo) VALUES (?, ?, ?);";

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setInt(1, usuarioId);
            instrucao.setInt(2, grupoId);
            instrucao.setString(3, (cargo != null && !cargo.isBlank()) ? cargo : "Membro");
            instrucao.executeUpdate();
        }
    }

    // lista todos os grupos dos quais o usuário participa
    public List<Grupo> listarPorUsuario(int usuarioId) throws SQLException {
        garantirColunaDestinatarioPix();
        String sql = "SELECT g.id, g.nome, g.descricao, g.saldo, g.codigo, g.destinatario_pix_id "
                + "FROM Grupos g "
                + "INNER JOIN Membros_Grupo mg ON g.id = mg.grupo_id "
                + "WHERE mg.usuario_id = ? "
                + "ORDER BY g.nome;";

        List<Grupo> grupos = new ArrayList<>();

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setInt(1, usuarioId);

            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) {
                    Grupo grupo = mapearGrupo(conexao, resultado);
                    carregarMembros(grupo);
                    grupos.add(grupo);
                }
            }
        }
        return grupos;
    }

    // busca um grupo pelo seu id no banco de dados
    public Grupo buscarPorId(int grupoId) throws SQLException {
        garantirColunaDestinatarioPix();
        String sql = "SELECT id, nome, descricao, saldo, codigo, destinatario_pix_id FROM Grupos WHERE id = ?;";

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setInt(1, grupoId);

            try (ResultSet resultado = instrucao.executeQuery()) {
                if (resultado.next()) {
                    Grupo grupo = mapearGrupo(conexao, resultado);
                    carregarMembros(grupo);
                    return grupo;
                }
            }
        }
        return null;
    }

    // busca um grupo pelo código de convite de 10 caracteres
    public Grupo buscarPorCodigo(String codigoInformado) throws SQLException {
        if (codigoInformado == null || codigoInformado.isBlank()) {
            return null;
        }

        garantirColunaDestinatarioPix();
        String codigoNormalizado = codigoInformado.trim().toUpperCase(Locale.ROOT);
        String sql = "SELECT id, nome, descricao, saldo, codigo, destinatario_pix_id FROM Grupos WHERE UPPER(codigo) = ?;";

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setString(1, codigoNormalizado);

            try (ResultSet resultado = instrucao.executeQuery()) {
                if (resultado.next()) {
                    Grupo grupo = mapearGrupo(conexao, resultado);
                    carregarMembros(grupo);
                    return grupo;
                }
            }
        }
        return null;
    }

    // constrói um objeto Grupo a partir do ResultSet e garante código válido
    private Grupo mapearGrupo(Connection conexao, ResultSet resultado) throws SQLException {
        int id = resultado.getInt("id");
        Grupo grupo = new Grupo(
                id,
                resultado.getString("nome"),
                resultado.getString("descricao"),
                resultado.getDouble("saldo")
        );

        String codigo = resultado.getString("codigo");
        if (codigo == null || !codigo.matches("[A-Z0-9]{10}")) {
            codigo = gerarCodigoUnico(conexao);
            atualizarCodigoGrupo(conexao, id, codigo);
        }
        grupo.setCodigo(codigo);

        int destinatarioId = resultado.getInt("destinatario_pix_id");
        if (!resultado.wasNull()) {
            grupo.setDestinatarioPixId(destinatarioId);
        }
        return grupo;
    }

    // gera um código alfanumérico único de 10 caracteres para o grupo
    private String gerarCodigoUnico(Connection conexao) throws SQLException {
        String codigo;
        do {
            StringBuilder sb = new StringBuilder(TAMANHO_CODIGO);
            for (int i = 0; i < TAMANHO_CODIGO; i++) {
                int indice = GERADOR_ALEATORIO.nextInt(CARACTERES_CODIGO.length());
                sb.append(CARACTERES_CODIGO.charAt(indice));
            }
            codigo = sb.toString();
        } while (codigoJaExiste(conexao, codigo));
        return codigo;
    }

    // verifica se o código informado já está em uso na tabela Grupos
    private boolean codigoJaExiste(Connection conexao, String codigo) throws SQLException {
        String sql = "SELECT 1 FROM Grupos WHERE codigo = ? LIMIT 1;";
        try (PreparedStatement instrucao = conexao.prepareStatement(sql)) {
            instrucao.setString(1, codigo);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next();
            }
        }
    }

    // grava o código gerado para um grupo existente no banco
    private void atualizarCodigoGrupo(Connection conexao, int grupoId, String codigo) throws SQLException {
        String sql = "UPDATE Grupos SET codigo = ? WHERE id = ?;";
        try (PreparedStatement instrucao = conexao.prepareStatement(sql)) {
            instrucao.setString(1, codigo);
            instrucao.setInt(2, grupoId);
            instrucao.executeUpdate();
        }
    }

    // atualiza o nome do grupo no banco de dados
    public void atualizarNome(int grupoId, String novoNome) throws SQLException {
        String sql = "UPDATE Grupos SET nome = ? WHERE id = ?;";

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setString(1, novoNome);
            instrucao.setInt(2, grupoId);
            instrucao.executeUpdate();
        }
    }

    // atualiza a descrição do grupo no banco de dados
    public void atualizarDescricao(int grupoId, String novaDescricao) throws SQLException {
        String sql = "UPDATE Grupos SET descricao = ? WHERE id = ?;";

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setString(1, novaDescricao);
            instrucao.setInt(2, grupoId);
            instrucao.executeUpdate();
        }
    }

    // atualiza o membro destinatário do Pix das contribuições do grupo
    public void atualizarDestinatarioPix(int grupoId, Integer destinatarioId) throws SQLException {
        garantirColunaDestinatarioPix();
        String sql = "UPDATE Grupos SET destinatario_pix_id = ? WHERE id = ?;";

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            if (destinatarioId != null) {
                instrucao.setInt(1, destinatarioId);
            } else {
                instrucao.setNull(1, Types.INTEGER);
            }
            instrucao.setInt(2, grupoId);
            instrucao.executeUpdate();
        }
    }

    // carrega os membros vinculados ao grupo ordenados por cargo
    public void carregarMembros(Grupo grupo) throws SQLException {
        garantirColunaCargo();
        String sql = "SELECT u.id, u.tag, u.nome, u.senha, u.telefone, u.renda, u.pix, u.foto_caminho "
                + "FROM Usuarios u "
                + "INNER JOIN Membros_Grupo mg ON u.id = mg.usuario_id "
                + "WHERE mg.grupo_id = ? "
                + "ORDER BY CASE "
                + "WHEN mg.cargo = 'Criador' THEN 0 "
                + "WHEN mg.cargo = 'Administrador' THEN 1 "
                + "ELSE 2 END, u.nome;";

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setInt(1, grupo.getId());

            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) {
                    Usuario membro = new Usuario(
                            resultado.getString("tag"),
                            resultado.getString("nome"),
                            resultado.getString("senha"),
                            resultado.getDouble("renda"),
                            resultado.getString("pix")
                    );
                    membro.setId(resultado.getInt("id"));
                    membro.setTelefone(resultado.getString("telefone"));
                    membro.setFotoCaminho(resultado.getString("foto_caminho"));
                    grupo.adicionarMembro(membro);
                }
            }
        }
    }

    // expulsa um participante do grupo impedindo a remoção do criador
    public void expulsarMembro(int grupoId, int usuarioId) throws SQLException {
        String cargoAtual = obterCargoMembro(grupoId, usuarioId);
        if ("Criador".equalsIgnoreCase(cargoAtual)) {
            throw new SQLException("O criador do grupo não pode ser expulso.");
        }
        removerMembro(grupoId, usuarioId);
    }

    // remove o vínculo de um usuário com o grupo
    public void removerMembro(int grupoId, int usuarioId) throws SQLException {
        String sql = "DELETE FROM Membros_Grupo WHERE grupo_id = ? AND usuario_id = ?;";

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setInt(1, grupoId);
            instrucao.setInt(2, usuarioId);
            instrucao.executeUpdate();
        }
    }

    // atualiza o saldo do grupo no banco de dados
    public void atualizarSaldo(int grupoId, double novoSaldo) throws SQLException {
        String sql = "UPDATE Grupos SET saldo = ? WHERE id = ?;";

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setDouble(1, novoSaldo);
            instrucao.setInt(2, grupoId);
            instrucao.executeUpdate();
        }
    }

    // consulta o cargo de um membro no grupo
    public String obterCargoMembro(int grupoId, int usuarioId) throws SQLException {
        garantirColunaCargo();
        String sql = "SELECT cargo FROM Membros_Grupo WHERE grupo_id = ? AND usuario_id = ?;";

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setInt(1, grupoId);
            instrucao.setInt(2, usuarioId);

            try (ResultSet resultado = instrucao.executeQuery()) {
                if (resultado.next()) {
                    String cargo = resultado.getString("cargo");
                    return (cargo != null && !cargo.isBlank()) ? cargo : "Membro";
                }
            }
        }
        return "Membro";
    }

    // atualiza o cargo de um participante no grupo
    public void atualizarCargoMembro(int grupoId, int usuarioId, String novoCargo) throws SQLException {
        garantirColunaCargo();
        String sql = "UPDATE Membros_Grupo SET cargo = ? "
                + "WHERE grupo_id = ? AND usuario_id = ? AND COALESCE(cargo, 'Membro') <> 'Criador';";

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setString(1, novoCargo);
            instrucao.setInt(2, grupoId);
            instrucao.setInt(3, usuarioId);
            instrucao.executeUpdate();
        }
    }

    // garante que a coluna cargo exista na tabela Membros_Grupo
    private void garantirColunaCargo() throws SQLException {
        try (Connection conexao = ConexaoBD.obterConexao();
             Statement stmt = conexao.createStatement()) {
            stmt.execute("ALTER TABLE Membros_Grupo ADD COLUMN cargo TEXT DEFAULT 'Membro';");
        } catch (SQLException excecao) {
            // Ignora apenas quando a coluna 'cargo' já existe na tabela
            if (excecao.getMessage() == null || !excecao.getMessage().toLowerCase().contains("duplicate column")) {
                throw excecao;
            }
        }
    }

    // garante que a coluna destinatario_pix_id exista na tabela Grupos
    private void garantirColunaDestinatarioPix() throws SQLException {
        try (Connection conexao = ConexaoBD.obterConexao();
             Statement stmt = conexao.createStatement()) {
            stmt.execute("ALTER TABLE Grupos ADD COLUMN destinatario_pix_id INTEGER;");
        } catch (SQLException excecao) {
            // Ignora apenas quando a coluna 'destinatario_pix_id' já existe na tabela
            if (excecao.getMessage() == null || !excecao.getMessage().toLowerCase().contains("duplicate column")) {
                throw excecao;
            }
        }
    }
}