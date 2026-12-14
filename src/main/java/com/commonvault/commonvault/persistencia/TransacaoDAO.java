package com.commonvault.commonvault.persistencia;

import com.commonvault.commonvault.model.Contribuicao;
import com.commonvault.commonvault.model.Despesa;
import com.commonvault.commonvault.model.Grupo;
import com.commonvault.commonvault.model.Rateio;
import com.commonvault.commonvault.model.Transacao;
import com.commonvault.commonvault.model.Usuario;
import com.commonvault.commonvault.dashboard.SaldoController;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class TransacaoDAO {

    public static final String TIPO_DESPESA = "DESPESA";
    public static final String TIPO_CONTRIBUICAO = "CONTRIBUICAO";

    // persiste a despesa, seus rateios e atualiza o saldo do grupo se usar o cofre
    public void salvarDespesa(Despesa despesa, Grupo grupo) throws SQLException {
        String sqlTransacao = "INSERT INTO Transacoes "
                + "(tipo, valor, data, descricao, usar_saldo, usuario_id, grupo_id, categoria_id) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?);";

        try (Connection conexao = ConexaoBD.obterConexao()) {
            conexao.setAutoCommit(false);
            try {
                Integer categoriaId = buscarIdCategoriaPorNome(conexao, despesa.getCategoria());

                try (PreparedStatement instrucao = conexao.prepareStatement(
                        sqlTransacao, Statement.RETURN_GENERATED_KEYS)) {
                    instrucao.setString(1, TIPO_DESPESA);
                    instrucao.setDouble(2, despesa.getValor());
                    instrucao.setString(3, despesa.getData().toString());
                    instrucao.setString(4, despesa.getDescricao());
                    instrucao.setInt(5, despesa.isUsarSaldoCofre() ? 1 : 0);
                    instrucao.setInt(6, despesa.getUsuario().getId());
                    instrucao.setInt(7, grupo.getId());

                    if (categoriaId != null) {
                        instrucao.setInt(8, categoriaId);
                    } else {
                        instrucao.setNull(8, Types.INTEGER);
                    }

                    instrucao.executeUpdate();

                    try (ResultSet chavesGeradas = instrucao.getGeneratedKeys()) {
                        if (chavesGeradas.next()) {
                            despesa.setId(chavesGeradas.getInt(1));
                        }
                    }
                }

                inserirRateios(conexao, despesa);

                if (despesa.isUsarSaldoCofre()) {
                    atualizarSaldoGrupo(conexao, grupo.getId(), grupo.getSaldo());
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

    // persiste uma contribuição e atualiza o saldo do grupo no banco
    public void salvarContribuicao(Contribuicao contribuicao, Grupo grupo, String descricao) throws SQLException {
        String sql = "INSERT INTO Transacoes "
                + "(tipo, valor, data, descricao, usar_saldo, usuario_id, grupo_id, categoria_id) "
                + "VALUES (?, ?, ?, ?, 1, ?, ?, NULL);";

        try (Connection conexao = ConexaoBD.obterConexao()) {
            conexao.setAutoCommit(false);
            try {
                try (PreparedStatement instrucao = conexao.prepareStatement(sql)) {
                    instrucao.setString(1, TIPO_CONTRIBUICAO);
                    instrucao.setDouble(2, contribuicao.getValor());
                    instrucao.setString(3, contribuicao.getData().toString());
                    instrucao.setString(4, descricao);
                    instrucao.setInt(5, contribuicao.getUsuario().getId());
                    instrucao.setInt(6, grupo.getId());
                    instrucao.executeUpdate();
                }

                atualizarSaldoGrupo(conexao, grupo.getId(), grupo.getSaldo());
                conexao.commit();
            } catch (SQLException excecao) {
                conexao.rollback();
                throw excecao;
            } finally {
                conexao.setAutoCommit(true);
            }
        }
    }

    // marca uma parcela individual da tabela Rateios como quitada
    public void quitarRateio(int rateioId) throws SQLException {
        String sql = "UPDATE Rateios SET quitado = 1 WHERE id = ?;";

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setInt(1, rateioId);
            instrucao.executeUpdate();
        }
    }

    // carrega o histórico de despesas e contribuições do grupo
    public List<Transacao> listarPorGrupo(Grupo grupo) throws SQLException {
        String sql = "SELECT t.id, t.tipo, t.valor, t.data, t.descricao, t.usar_saldo, "
                + "u.id AS usuario_id, u.tag, u.nome AS usuario_nome, u.senha, u.renda, u.pix, "
                + "c.nome AS categoria_nome "
                + "FROM Transacoes t "
                + "INNER JOIN Usuarios u ON t.usuario_id = u.id "
                + "LEFT JOIN Categorias c ON t.categoria_id = c.id "
                + "WHERE t.grupo_id = ? "
                + "ORDER BY t.data DESC, t.id DESC;";

        List<Transacao> historico = new ArrayList<>();

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setInt(1, grupo.getId());

            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) {
                    Usuario autor = mapearUsuario(resultado);
                    String tipo = resultado.getString("tipo");
                    double valor = resultado.getDouble("valor");
                    LocalDate data = LocalDate.parse(resultado.getString("data"));
                    String descricao = resultado.getString("descricao");

                    if (TIPO_DESPESA.equals(tipo)) {
                        String categoria = resultado.getString("categoria_nome");
                        boolean usarSaldo = resultado.getInt("usar_saldo") == 1;
                        Despesa despesa = new Despesa(valor, data, autor, categoria, descricao, usarSaldo);
                        despesa.setId(resultado.getInt("id"));
                        carregarRateiosDaDespesa(conexao, despesa);
                        historico.add(despesa);
                    } else {
                        Contribuicao contribuicao = new Contribuicao(valor, data, autor, descricao);
                        historico.add(contribuicao);
                    }
                }
            }
        }
        return historico;
    }

    // soma o total gasto por categoria no grupo
    public Map<String, Double> calcularGastosPorCategoria(int grupoId) throws SQLException {
        String sql = "SELECT c.nome AS categoria, SUM(t.valor) AS total "
                + "FROM Transacoes t "
                + "INNER JOIN Categorias c ON t.categoria_id = c.id "
                + "WHERE t.grupo_id = ? AND t.tipo = ? "
                + "GROUP BY c.nome "
                + "ORDER BY total DESC;";

        Map<String, Double> totaisPorCategoria = new LinkedHashMap<>();

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setInt(1, grupoId);
            instrucao.setString(2, TIPO_DESPESA);

            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) {
                    totaisPorCategoria.put(
                            resultado.getString("categoria"),
                            resultado.getDouble("total")
                    );
                }
            }
        }
        return totaisPorCategoria;
    }

    // grava todas as parcelas vinculadas à despesa na tabela Rateios
    private void inserirRateios(Connection conexao, Despesa despesa) throws SQLException {
        String sqlRateio = "INSERT INTO Rateios (transacao_id, usuario_id, valor_cota, quitado) "
                + "VALUES (?, ?, ?, ?);";

        try (PreparedStatement instrucao = conexao.prepareStatement(
                sqlRateio, Statement.RETURN_GENERATED_KEYS)) {
            for (Rateio rateio : despesa.getRateios()) {
                instrucao.setInt(1, despesa.getId());
                instrucao.setInt(2, rateio.getPagador().getId());
                instrucao.setDouble(3, rateio.getValorCota());
                instrucao.setInt(4, rateio.isQuitado() ? 1 : 0);
                instrucao.executeUpdate();

                try (ResultSet chavesGeradas = instrucao.getGeneratedKeys()) {
                    if (chavesGeradas.next()) {
                        rateio.setId(chavesGeradas.getInt(1));
                    }
                }
            }
        }
    }

    // carrega os rateios de uma despesa específica
    private void carregarRateiosDaDespesa(Connection conexao, Despesa despesa) throws SQLException {
        String sql = "SELECT r.id, r.valor_cota, r.quitado, "
                + "u.id AS usuario_id, u.tag, u.nome AS usuario_nome, u.senha, u.renda, u.pix "
                + "FROM Rateios r "
                + "INNER JOIN Usuarios u ON r.usuario_id = u.id "
                + "WHERE r.transacao_id = ?;";

        try (PreparedStatement instrucao = conexao.prepareStatement(sql)) {
            instrucao.setInt(1, despesa.getId());

            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) {
                    Usuario pagador = mapearUsuario(resultado);
                    Rateio rateio = new Rateio(pagador, resultado.getDouble("valor_cota"));
                    rateio.setId(resultado.getInt("id"));
                    rateio.setQuitado(resultado.getInt("quitado") == 1);
                    despesa.adicionarRateio(rateio);
                }
            }
        }
    }

    // busca o id da categoria pelo nome na tabela Categorias
    private Integer buscarIdCategoriaPorNome(Connection conexao, String nomeCategoria) throws SQLException {
        if (nomeCategoria == null) {
            return null;
        }

        String sql = "SELECT id FROM Categorias WHERE nome = ?;";
        try (PreparedStatement instrucao = conexao.prepareStatement(sql)) {
            instrucao.setString(1, nomeCategoria);
            try (ResultSet resultado = instrucao.executeQuery()) {
                if (resultado.next()) {
                    return resultado.getInt("id");
                }
            }
        }
        return null;
    }

    // atualiza o saldo do grupo na tabela Grupos
    private void atualizarSaldoGrupo(Connection conexao, int grupoId, double novoSaldo) throws SQLException {
        String sql = "UPDATE Grupos SET saldo = ? WHERE id = ?;";
        try (PreparedStatement instrucao = conexao.prepareStatement(sql)) {
            instrucao.setDouble(1, novoSaldo);
            instrucao.setInt(2, grupoId);
            instrucao.executeUpdate();
        }
    }

    // monta um objeto Usuario a partir do ResultSet
    private Usuario mapearUsuario(ResultSet resultado) throws SQLException {
        Usuario usuario = new Usuario(
                resultado.getString("tag"),
                resultado.getString("usuario_nome"),
                resultado.getString("senha"),
                resultado.getDouble("renda"),
                resultado.getString("pix")
        );
        usuario.setId(resultado.getInt("usuario_id"));
        return usuario;
    }

    // salva uma contribuição com comprovante e atualiza o saldo do grupo se já estiver aprovada
    public void salvarContribuicaoComComprovante(
            Contribuicao contribuicao,
            Grupo grupo,
            String categoria,
            String nomeComprovante,
            String caminhoComprovante,
            boolean aprovado) throws SQLException {
        salvarContribuicaoComComprovante(
                contribuicao,
                grupo,
                categoria,
                nomeComprovante,
                caminhoComprovante,
                null,
                aprovado
        );
    }

    // salva uma contribuição com comprovante e destinatário do Pix no banco de dados
    public void salvarContribuicaoComComprovante(
            Contribuicao contribuicao,
            Grupo grupo,
            String categoria,
            String nomeComprovante,
            String caminhoComprovante,
            Integer destinatarioId,
            boolean aprovado) throws SQLException {

        garantirColunaDestinatarioTransacao();
        String sql = "INSERT INTO Transacoes "
                + "(tipo, valor, data, descricao, usar_saldo, usuario_id, grupo_id, categoria_id, "
                + "comprovante_nome, comprovante_caminho, destinatario_id, aprovado) "
                + "VALUES (?, ?, ?, ?, 1, ?, ?, ?, ?, ?, ?, ?);";

        try (Connection conexao = ConexaoBD.obterConexao()) {
            conexao.setAutoCommit(false);
            try {
                Integer categoriaId = garantirCategoria(conexao, categoria);

                try (PreparedStatement instrucao = conexao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    instrucao.setString(1, TIPO_CONTRIBUICAO);
                    instrucao.setDouble(2, contribuicao.getValor());
                    instrucao.setString(3, contribuicao.getData().toString());
                    instrucao.setString(4, contribuicao.getDescricao());
                    instrucao.setInt(5, contribuicao.getUsuario().getId());
                    instrucao.setInt(6, grupo.getId());

                    if (categoriaId != null) {
                        instrucao.setInt(7, categoriaId);
                    } else {
                        instrucao.setNull(7, Types.INTEGER);
                    }

                    instrucao.setString(8, nomeComprovante);
                    instrucao.setString(9, caminhoComprovante);

                    if (destinatarioId != null) {
                        instrucao.setInt(10, destinatarioId);
                    } else {
                        instrucao.setNull(10, Types.INTEGER);
                    }

                    instrucao.setInt(11, aprovado ? 1 : 0);
                    instrucao.executeUpdate();

                    try (ResultSet chavesGeradas = instrucao.getGeneratedKeys()) {
                        if (chavesGeradas.next()) {
                            contribuicao.setId(chavesGeradas.getInt(1));
                        }
                    }
                }

                if (aprovado) {
                    double novoSaldo = recalcularSaldoGrupo(conexao, grupo.getId());
                    atualizarSaldoGrupo(conexao, grupo.getId(), novoSaldo);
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

    // lista as contribuições do grupo agrupadas por categoria de saldo
    public List<SaldoController.Saldo> listarSaldosPorGrupo(int grupoId) throws SQLException {
        String sql = "SELECT t.id, t.valor, t.aprovado, t.comprovante_nome, t.comprovante_caminho, "
                + "u.id AS usuario_id, u.nome AS usuario_nome, "
                + "COALESCE(c.nome, 'Geral') AS categoria_nome "
                + "FROM Transacoes t "
                + "INNER JOIN Usuarios u ON t.usuario_id = u.id "
                + "LEFT JOIN Categorias c ON t.categoria_id = c.id "
                + "WHERE t.grupo_id = ? AND t.tipo = ? "
                + "ORDER BY c.nome ASC, t.id ASC;";

        Map<String, SaldoController.Saldo> mapaSaldos = new LinkedHashMap<>();

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setInt(1, grupoId);
            instrucao.setString(2, TIPO_CONTRIBUICAO);

            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) {
                    int transacaoId = resultado.getInt("id");
                    int usuarioId = resultado.getInt("usuario_id");
                    String nomeMembro = resultado.getString("usuario_nome");
                    double valor = resultado.getDouble("valor");
                    boolean aprovado = resultado.getInt("aprovado") == 1;
                    String categoria = resultado.getString("categoria_nome");

                    String nomeArquivo = resultado.getString("comprovante_nome");
                    if (nomeArquivo == null || nomeArquivo.isBlank()) {
                        nomeArquivo = "comprovante_" + transacaoId + ".txt";
                    }
                    String caminhoArquivo = resultado.getString("comprovante_caminho");

                    SaldoController.Saldo blocoSaldo = mapaSaldos.computeIfAbsent(
                            categoria,
                            chave -> new SaldoController.Saldo(chave, new ArrayList<>())
                    );

                    blocoSaldo.contribuintes.add(
                            new SaldoController.Contribuinte(transacaoId, usuarioId, nomeMembro, valor, aprovado)
                    );
                    blocoSaldo.comprovantes.add(
                            new SaldoController.ComprovanteSaldo(
                                    transacaoId, usuarioId, nomeMembro, valor, nomeArquivo, caminhoArquivo, aprovado
                            )
                    );
                }
            }
        }

        return new ArrayList<>(mapaSaldos.values());
    }

    // atualiza a aprovação de uma contribuição e recalcula o saldo do grupo
    public double atualizarAprovacaoContribuicao(int transacaoId, int grupoId, boolean aprovado) throws SQLException {
        String sql = "UPDATE Transacoes SET aprovado = ? WHERE id = ?;";

        try (Connection conexao = ConexaoBD.obterConexao()) {
            conexao.setAutoCommit(false);
            try {
                try (PreparedStatement instrucao = conexao.prepareStatement(sql)) {
                    instrucao.setInt(1, aprovado ? 1 : 0);
                    instrucao.setInt(2, transacaoId);
                    instrucao.executeUpdate();
                }

                double novoSaldo = recalcularSaldoGrupo(conexao, grupoId);
                atualizarSaldoGrupo(conexao, grupoId, novoSaldo);

                conexao.commit();
                return novoSaldo;
            } catch (SQLException excecao) {
                conexao.rollback();
                throw excecao;
            } finally {
                conexao.setAutoCommit(true);
            }
        }
    }

    // garante que a coluna destinatario_id exista na tabela Transacoes
    private void garantirColunaDestinatarioTransacao() throws SQLException {
        try (Connection conexao = ConexaoBD.obterConexao();
             Statement stmt = conexao.createStatement()) {
            stmt.execute("ALTER TABLE Transacoes ADD COLUMN destinatario_id INTEGER;");
        } catch (SQLException excecao) {
            // Ignora apenas quando a coluna 'destinatario_id' já existe na tabela
            if (excecao.getMessage() == null || !excecao.getMessage().toLowerCase().contains("duplicate column")) {
                throw excecao;
            }
        }
    }

    // busca o id da categoria pelo nome ou insere se ainda não existir
    private Integer garantirCategoria(Connection conexao, String nomeCategoria) throws SQLException {
        if (nomeCategoria == null || nomeCategoria.isBlank()) {
            return null;
        }

        Integer existente = buscarIdCategoriaPorNome(conexao, nomeCategoria);
        if (existente != null) {
            return existente;
        }

        String sqlInsercao = "INSERT OR IGNORE INTO Categorias (nome) VALUES (?);";
        try (PreparedStatement instrucao = conexao.prepareStatement(sqlInsercao)) {
            instrucao.setString(1, nomeCategoria);
            instrucao.executeUpdate();
        }

        return buscarIdCategoriaPorNome(conexao, nomeCategoria);
    }

    // calcula o saldo líquido do grupo somando contribuições aprovadas e subtraindo despesas pagas com o saldo
    private double recalcularSaldoGrupo(Connection conexao, int grupoId) throws SQLException {
        String sql = "SELECT "
                + "COALESCE(SUM(CASE WHEN tipo = 'CONTRIBUICAO' AND aprovado = 1 THEN valor ELSE 0 END), 0) - "
                + "COALESCE(SUM(CASE WHEN tipo = 'DESPESA' AND usar_saldo = 1 THEN valor ELSE 0 END), 0) AS saldo_liquido "
                + "FROM Transacoes WHERE grupo_id = ?;";

        try (PreparedStatement instrucao = conexao.prepareStatement(sql)) {
            instrucao.setInt(1, grupoId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                if (resultado.next()) {
                    return Math.max(0.0, resultado.getDouble("saldo_liquido"));
                }
            }
        }
        return 0.0;
    }

    // soma os gastos por categoria a partir da dataInicio
    public Map<String, Double> calcularGastosPorCategoriaNoPeriodo(int grupoId, LocalDate dataInicio) throws SQLException {
        String sql = "SELECT COALESCE(c.nome, 'Sem categoria') AS categoria, SUM(t.valor) AS total "
                + "FROM Transacoes t "
                + "LEFT JOIN Categorias c ON t.categoria_id = c.id "
                + "WHERE t.grupo_id = ? AND t.tipo = ? AND t.data >= ? "
                + "GROUP BY categoria "
                + "ORDER BY total DESC;";

        Map<String, Double> totaisPorCategoria = new LinkedHashMap<>();

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setInt(1, grupoId);
            instrucao.setString(2, TIPO_DESPESA);
            instrucao.setString(3, dataInicio.toString());

            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) {
                    totaisPorCategoria.put(
                            resultado.getString("categoria"),
                            resultado.getDouble("total")
                    );
                }
            }
        }
        return totaisPorCategoria;
    }

    // soma o total de contribuições aprovadas do grupo a partir da dataInicio
    public double calcularTotalContribuicoesNoPeriodo(int grupoId, LocalDate dataInicio) throws SQLException {
        String sql = "SELECT COALESCE(SUM(valor), 0.0) AS total "
                + "FROM Transacoes "
                + "WHERE grupo_id = ? AND tipo = ? AND aprovado = 1 AND data >= ?;";

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setInt(1, grupoId);
            instrucao.setString(2, TIPO_CONTRIBUICAO);
            instrucao.setString(3, dataInicio.toString());

            try (ResultSet resultado = instrucao.executeQuery()) {
                if (resultado.next()) {
                    return resultado.getDouble("total");
                }
            }
        }
        return 0.0;
    }
}