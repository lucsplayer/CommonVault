package com.commonvault.commonvault.persistencia;

import com.commonvault.commonvault.dashboard.DespesasController.Comprovante;
import com.commonvault.commonvault.dashboard.DespesasController.Despesa;
import com.commonvault.commonvault.dashboard.DespesasController.ItemDivida;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// persiste despesas, divisões entre membros e comprovantes de quitação no banco SQLite
public class DespesaDAO {

    // representa um integrante do grupo disponível para divisão de despesas
    public static class MembroDisponivel {
        private final int usuarioId;
        private final String nome;
        private final String pix;
        private final double renda;

        public MembroDisponivel(int usuarioId, String nome, String pix, double renda) {
            this.usuarioId = usuarioId;
            this.nome = nome;
            this.pix = pix;
            this.renda = renda;
        }

        public int getUsuarioId() {
            return usuarioId;
        }

        public String getNome() {
            return nome;
        }

        public String getPix() {
            return pix;
        }

        public double getRenda() {
            return renda;
        }
    }

    // representa uma cota individual calculada na criação da despesa
    public static class CotaMembro {
        private final int devedorId;
        private final double valor;

        public CotaMembro(int devedorId, double valor) {
            this.devedorId = devedorId;
            this.valor = valor;
        }

        public int getDevedorId() {
            return devedorId;
        }

        public double getValor() {
            return valor;
        }
    }

    public DespesaDAO() {
        criarTabelasSeNecessario();
    }

    // cria as tabelas auxiliares de despesas, rateios e comprovantes no SQLite se não existirem
    private void criarTabelasSeNecessario() {
        String sqlDespesas = "CREATE TABLE IF NOT EXISTS Despesas_Detalhes ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "grupo_id INTEGER NOT NULL, "
                + "criador_id INTEGER NOT NULL, "
                + "titulo TEXT NOT NULL, "
                + "valor_total REAL NOT NULL, "
                + "data_criacao TEXT NOT NULL"
                + ");";

        String sqlRateios = "CREATE TABLE IF NOT EXISTS Despesas_Rateios ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "despesa_id INTEGER NOT NULL, "
                + "devedor_id INTEGER NOT NULL, "
                + "credor_id INTEGER NOT NULL, "
                + "valor REAL NOT NULL, "
                + "pago INTEGER NOT NULL DEFAULT 0, "
                + "FOREIGN KEY (despesa_id) REFERENCES Despesas_Detalhes(id) ON DELETE CASCADE"
                + ");";

        String sqlComprovantes = "CREATE TABLE IF NOT EXISTS Despesas_Comprovantes ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "despesa_id INTEGER NOT NULL, "
                + "usuario_id INTEGER NOT NULL, "
                + "credor_id INTEGER, "
                + "nome_membro TEXT NOT NULL, "
                + "valor REAL NOT NULL, "
                + "nome_arquivo TEXT NOT NULL, "
                + "caminho_arquivo TEXT NOT NULL, "
                + "aprovado INTEGER NOT NULL DEFAULT 0, "
                + "FOREIGN KEY (despesa_id) REFERENCES Despesas_Detalhes(id) ON DELETE CASCADE"
                + ");";

        try (Connection conexao = ConexaoBD.obterConexao();
             Statement stmt = conexao.createStatement()) {
            stmt.execute(sqlDespesas);
            stmt.execute(sqlRateios);
            stmt.execute(sqlComprovantes);

            if (!obterColunasTabela(conexao, "Despesas_Comprovantes").contains("credor_id")) {
                stmt.execute("ALTER TABLE Despesas_Comprovantes ADD COLUMN credor_id INTEGER;");
            }
        } catch (SQLException excecao) {
            throw new IllegalStateException("Falha ao inicializar tabelas de despesas no SQLite.", excecao);
        }
    }

    // lista os integrantes vinculados ao grupo com nome, chave Pix e renda
    public List<MembroDisponivel> listarMembrosDoGrupo(int grupoId) throws SQLException {
        String sql = "SELECT u.* FROM Usuarios u "
                + "INNER JOIN Membros_Grupo mg ON u.id = mg.usuario_id "
                + "WHERE mg.grupo_id = ? "
                + "ORDER BY u.nome ASC;";

        List<MembroDisponivel> membros = new ArrayList<>();

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setInt(1, grupoId);

            try (ResultSet rs = instrucao.executeQuery()) {
                Set<String> colunas = obterNomesColunas(rs.getMetaData());
                while (rs.next()) {
                    int id = rs.getInt("id");
                    String nome = rs.getString("nome");
                    String pix = colunas.contains("pix") ? rs.getString("pix") : "";
                    double renda = colunas.contains("renda") ? rs.getDouble("renda") : 0.0;
                    membros.add(new MembroDisponivel(id, nome, pix, renda));
                }
            }
        }
        return membros;
    }

    // salva uma nova despesa, suas cotas e registra a transação para os relatórios
    public void salvarDespesa(int grupoId, int criadorId, String titulo, double valorTotal, List<CotaMembro> cotas)
            throws SQLException {
        String sqlDespesa = "INSERT INTO Despesas_Detalhes (grupo_id, criador_id, titulo, valor_total, data_criacao) "
                + "VALUES (?, ?, ?, ?, ?);";
        String sqlRateio = "INSERT INTO Despesas_Rateios (despesa_id, devedor_id, credor_id, valor, pago) "
                + "VALUES (?, ?, ?, ?, 0);";

        try (Connection conexao = ConexaoBD.obterConexao()) {
            boolean autoCommitOriginal = conexao.getAutoCommit();
            conexao.setAutoCommit(false);

            try {
                int despesaId;
                try (PreparedStatement stmtDespesa = conexao.prepareStatement(sqlDespesa, Statement.RETURN_GENERATED_KEYS)) {
                    stmtDespesa.setInt(1, grupoId);
                    stmtDespesa.setInt(2, criadorId);
                    stmtDespesa.setString(3, titulo);
                    stmtDespesa.setDouble(4, valorTotal);
                    stmtDespesa.setString(5, LocalDate.now().toString());
                    stmtDespesa.executeUpdate();

                    try (ResultSet chaves = stmtDespesa.getGeneratedKeys()) {
                        if (!chaves.next()) {
                            throw new SQLException("Não foi possível obter o ID da despesa cadastrada.");
                        }
                        despesaId = chaves.getInt(1);
                    }
                }

                try (PreparedStatement stmtRateio = conexao.prepareStatement(sqlRateio)) {
                    for (CotaMembro cota : cotas) {
                        stmtRateio.setInt(1, despesaId);
                        stmtRateio.setInt(2, cota.getDevedorId());
                        stmtRateio.setInt(3, criadorId);
                        stmtRateio.setDouble(4, cota.getValor());
                        stmtRateio.addBatch();
                    }
                    stmtRateio.executeBatch();
                }

                registrarTransacaoRelatorio(conexao, grupoId, criadorId, titulo, valorTotal);
                conexao.commit();
            } catch (SQLException excecao) {
                conexao.rollback();
                throw excecao;
            } finally {
                conexao.setAutoCommit(autoCommitOriginal);
            }
        }
    }

    // carrega as despesas em aberto do grupo separando o que o usuário logado deve pagar ou receber
    public List<Despesa> listarDespesasDoGrupo(int grupoId, int usuarioLogadoId) throws SQLException {
        String sql = "SELECT id, criador_id, titulo, valor_total "
                + "FROM Despesas_Detalhes "
                + "WHERE grupo_id = ? "
                + "ORDER BY id DESC;";

        List<Despesa> despesas = new ArrayList<>();

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setInt(1, grupoId);

            try (ResultSet rs = instrucao.executeQuery()) {
                while (rs.next()) {
                    int despesaId = rs.getInt("id");
                    if (despesaEstaTotalmenteQuitada(conexao, despesaId)) {
                        continue;
                    }

                    int criadorId = rs.getInt("criador_id");
                    String titulo = rs.getString("titulo");
                    double valorTotal = rs.getDouble("valor_total");

                    List<ItemDivida> aPagar = new ArrayList<>();
                    List<ItemDivida> aReceber = new ArrayList<>();
                    carregarRateiosDaDespesa(conexao, despesaId, usuarioLogadoId, aPagar, aReceber);

                    Despesa despesa = new Despesa(despesaId, criadorId, titulo, valorTotal, aPagar, aReceber);
                    despesa.comprovantes.addAll(carregarComprovantesDaDespesa(conexao, despesaId));
                    despesas.add(despesa);
                }
            }
        }
        return despesas;
    }

    // verifica se todas as cotas registradas da despesa já foram marcadas como pagas
    private boolean despesaEstaTotalmenteQuitada(Connection conexao, int despesaId) throws SQLException {
        String sql = "SELECT COUNT(*) AS total, "
                + "COALESCE(SUM(CASE WHEN pago = 0 THEN 1 ELSE 0 END), 0) AS pendentes "
                + "FROM Despesas_Rateios "
                + "WHERE despesa_id = ?;";

        try (PreparedStatement instrucao = conexao.prepareStatement(sql)) {
            instrucao.setInt(1, despesaId);
            try (ResultSet rs = instrucao.executeQuery()) {
                if (rs.next()) {
                    int total = rs.getInt("total");
                    int pendentes = rs.getInt("pendentes");
                    return total > 0 && pendentes == 0;
                }
            }
        }
        return false;
    }

    // exclui a despesa, seus rateios, comprovantes e o lançamento correspondente nos relatórios
    public void excluirDespesa(int despesaId) throws SQLException {
        String sqlBuscar = "SELECT grupo_id, criador_id, titulo, valor_total, data_criacao "
                + "FROM Despesas_Detalhes WHERE id = ?;";
        String sqlExcluirComprovantes = "DELETE FROM Despesas_Comprovantes WHERE despesa_id = ?;";
        String sqlExcluirRateios = "DELETE FROM Despesas_Rateios WHERE despesa_id = ?;";
        String sqlExcluirDespesa = "DELETE FROM Despesas_Detalhes WHERE id = ?;";
        String sqlExcluirTransacaoRelatorio = "DELETE FROM Transacoes WHERE id = ("
                + "SELECT id FROM Transacoes "
                + "WHERE grupo_id = ? AND usuario_id = ? AND tipo = ? "
                + "AND descricao = ? AND ABS(valor - ?) < 0.01 AND data = ? "
                + "ORDER BY id DESC LIMIT 1"
                + ");";

        try (Connection conexao = ConexaoBD.obterConexao()) {
            boolean autoCommitOriginal = conexao.getAutoCommit();
            conexao.setAutoCommit(false);

            try {
                Integer grupoId = null;
                Integer criadorId = null;
                String titulo = null;
                double valorTotal = 0.0;
                String dataCriacao = null;

                try (PreparedStatement stmtBuscar = conexao.prepareStatement(sqlBuscar)) {
                    stmtBuscar.setInt(1, despesaId);
                    try (ResultSet rs = stmtBuscar.executeQuery()) {
                        if (rs.next()) {
                            grupoId = rs.getInt("grupo_id");
                            criadorId = rs.getInt("criador_id");
                            titulo = rs.getString("titulo");
                            valorTotal = rs.getDouble("valor_total");
                            dataCriacao = rs.getString("data_criacao");
                        }
                    }
                }

                try (PreparedStatement stmtComp = conexao.prepareStatement(sqlExcluirComprovantes)) {
                    stmtComp.setInt(1, despesaId);
                    stmtComp.executeUpdate();
                }

                try (PreparedStatement stmtRateios = conexao.prepareStatement(sqlExcluirRateios)) {
                    stmtRateios.setInt(1, despesaId);
                    stmtRateios.executeUpdate();
                }

                try (PreparedStatement stmtDespesa = conexao.prepareStatement(sqlExcluirDespesa)) {
                    stmtDespesa.setInt(1, despesaId);
                    stmtDespesa.executeUpdate();
                }

                if (grupoId != null && criadorId != null && titulo != null && dataCriacao != null) {
                    try (PreparedStatement stmtRelatorio = conexao.prepareStatement(sqlExcluirTransacaoRelatorio)) {
                        stmtRelatorio.setInt(1, grupoId);
                        stmtRelatorio.setInt(2, criadorId);
                        stmtRelatorio.setString(3, TransacaoDAO.TIPO_DESPESA);
                        stmtRelatorio.setString(4, titulo);
                        stmtRelatorio.setDouble(5, valorTotal);
                        stmtRelatorio.setString(6, dataCriacao);
                        stmtRelatorio.executeUpdate();
                    }
                }

                conexao.commit();
            } catch (SQLException excecao) {
                conexao.rollback();
                throw excecao;
            } finally {
                conexao.setAutoCommit(autoCommitOriginal);
            }
        }
    }

    // registra um comprovante enviado por um membro como pendente de aprovação
    public Comprovante adicionarComprovante(
            int despesaId,
            int usuarioId,
            String nomeMembro,
            double valor,
            String nomeArquivo,
            String caminhoArquivo
    ) throws SQLException {
        return adicionarComprovante(despesaId, usuarioId, 0, nomeMembro, valor, nomeArquivo, caminhoArquivo);
    }

    // registra um comprovante vinculando o pagador (usuarioId) e o recebedor (credorId)
    public Comprovante adicionarComprovante(
            int despesaId,
            int usuarioId,
            int credorId,
            String nomeMembro,
            double valor,
            String nomeArquivo,
            String caminhoArquivo
    ) throws SQLException {
        String sql = "INSERT INTO Despesas_Comprovantes "
                + "(despesa_id, usuario_id, credor_id, nome_membro, valor, nome_arquivo, caminho_arquivo, aprovado) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, 0);";

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            instrucao.setInt(1, despesaId);
            instrucao.setInt(2, usuarioId);
            if (credorId > 0) {
                instrucao.setInt(3, credorId);
            } else {
                instrucao.setNull(3, Types.INTEGER);
            }
            instrucao.setString(4, nomeMembro);
            instrucao.setDouble(5, valor);
            instrucao.setString(6, nomeArquivo);
            instrucao.setString(7, caminhoArquivo);
            instrucao.executeUpdate();

            int idGerado = 0;
            try (ResultSet chaves = instrucao.getGeneratedKeys()) {
                if (chaves.next()) {
                    idGerado = chaves.getInt(1);
                }
            }
            return new Comprovante(idGerado, usuarioId, credorId, nomeMembro, valor, nomeArquivo, caminhoArquivo, false);
        }
    }

    // atualiza a aprovação do comprovante e quita apenas a cota do devedor que enviou o comprovante
    public void atualizarAprovacaoComprovante(
            int comprovanteId,
            int despesaId,
            int devedorId,
            int credorId,
            boolean aprovado
    ) throws SQLException {
        String sqlAprovar = "UPDATE Despesas_Comprovantes SET aprovado = ? WHERE id = ?;";
        String sqlVerificarAprovados = (credorId > 0)
                ? "SELECT COUNT(*) AS total FROM Despesas_Comprovantes "
                + "WHERE despesa_id = ? AND usuario_id = ? AND (credor_id = ? OR credor_id IS NULL OR credor_id = 0) AND aprovado = 1;"
                : "SELECT COUNT(*) AS total FROM Despesas_Comprovantes "
                + "WHERE despesa_id = ? AND usuario_id = ? AND aprovado = 1;";

        String sqlAtualizarRateio = (credorId > 0)
                ? "UPDATE Despesas_Rateios SET pago = ? WHERE despesa_id = ? AND devedor_id = ? AND credor_id = ?;"
                : "UPDATE Despesas_Rateios SET pago = ? WHERE despesa_id = ? AND devedor_id = ?;";

        try (Connection conexao = ConexaoBD.obterConexao()) {
            boolean autoCommitOriginal = conexao.getAutoCommit();
            conexao.setAutoCommit(false);

            try {
                try (PreparedStatement stmtAprovar = conexao.prepareStatement(sqlAprovar)) {
                    stmtAprovar.setInt(1, aprovado ? 1 : 0);
                    stmtAprovar.setInt(2, comprovanteId);
                    stmtAprovar.executeUpdate();
                }

                boolean possuiComprovanteAprovado = false;
                try (PreparedStatement stmtCheck = conexao.prepareStatement(sqlVerificarAprovados)) {
                    stmtCheck.setInt(1, despesaId);
                    stmtCheck.setInt(2, devedorId);
                    if (credorId > 0) {
                        stmtCheck.setInt(3, credorId);
                    }
                    try (ResultSet rs = stmtCheck.executeQuery()) {
                        if (rs.next()) {
                            possuiComprovanteAprovado = rs.getInt("total") > 0;
                        }
                    }
                }

                try (PreparedStatement stmtRateio = conexao.prepareStatement(sqlAtualizarRateio)) {
                    stmtRateio.setInt(1, possuiComprovanteAprovado ? 1 : 0);
                    stmtRateio.setInt(2, despesaId);
                    stmtRateio.setInt(3, devedorId);
                    if (credorId > 0) {
                        stmtRateio.setInt(4, credorId);
                    }
                    stmtRateio.executeUpdate();
                }

                conexao.commit();
            } catch (SQLException excecao) {
                conexao.rollback();
                throw excecao;
            } finally {
                conexao.setAutoCommit(autoCommitOriginal);
            }
        }
    }

    private void carregarRateiosDaDespesa(
            Connection conexao,
            int despesaId,
            int usuarioLogadoId,
            List<ItemDivida> aPagar,
            List<ItemDivida> aReceber
    ) throws SQLException {
        String sql = "SELECT r.devedor_id, r.credor_id, r.valor, r.pago, "
                + "ud.nome AS nome_devedor, uc.nome AS nome_credor "
                + "FROM Despesas_Rateios r "
                + "INNER JOIN Usuarios ud ON r.devedor_id = ud.id "
                + "INNER JOIN Usuarios uc ON r.credor_id = uc.id "
                + "WHERE r.despesa_id = ?;";

        boolean possuiColunaPix = verificarExistenciaColuna(conexao, "Usuarios", "pix");

        try (PreparedStatement instrucao = conexao.prepareStatement(sql)) {
            instrucao.setInt(1, despesaId);

            try (ResultSet rs = instrucao.executeQuery()) {
                while (rs.next()) {
                    int devedorId = rs.getInt("devedor_id");
                    int credorId = rs.getInt("credor_id");
                    double valor = rs.getDouble("valor");
                    boolean pago = rs.getInt("pago") == 1;

                    if (devedorId == usuarioLogadoId) {
                        String nomeCredor = rs.getString("nome_credor");
                        String pixCredor = possuiColunaPix ? buscarPixUsuario(conexao, credorId) : "";
                        aPagar.add(new ItemDivida(credorId, nomeCredor, pixCredor, valor, pago));
                    } else if (credorId == usuarioLogadoId) {
                        String nomeDevedor = rs.getString("nome_devedor");
                        String pixDevedor = possuiColunaPix ? buscarPixUsuario(conexao, devedorId) : "";
                        aReceber.add(new ItemDivida(devedorId, nomeDevedor, pixDevedor, valor, pago));
                    }
                }
            }
        }
    }

    private List<Comprovante> carregarComprovantesDaDespesa(Connection conexao, int despesaId) throws SQLException {
        String sql = "SELECT id, usuario_id, credor_id, nome_membro, valor, nome_arquivo, caminho_arquivo, aprovado "
                + "FROM Despesas_Comprovantes "
                + "WHERE despesa_id = ? "
                + "ORDER BY id ASC;";

        List<Comprovante> comprovantes = new ArrayList<>();
        try (PreparedStatement instrucao = conexao.prepareStatement(sql)) {
            instrucao.setInt(1, despesaId);
            try (ResultSet rs = instrucao.executeQuery()) {
                while (rs.next()) {
                    comprovantes.add(new Comprovante(
                            rs.getInt("id"),
                            rs.getInt("usuario_id"),
                            rs.getInt("credor_id"),
                            rs.getString("nome_membro"),
                            rs.getDouble("valor"),
                            rs.getString("nome_arquivo"),
                            rs.getString("caminho_arquivo"),
                            rs.getInt("aprovado") == 1
                    ));
                }
            }
        }
        return comprovantes;
    }

    private void registrarTransacaoRelatorio(
            Connection conexao,
            int grupoId,
            int usuarioId,
            String categoriaNome,
            double valor
    ) throws SQLException {
        int categoriaId = obterOuCriarCategoria(conexao, categoriaNome);
        Set<String> colunasTransacoes = obterColunasTabela(conexao, "Transacoes");

        if (colunasTransacoes.isEmpty()) {
            return;
        }

        List<String> colunas = new ArrayList<>();
        List<Object> valores = new ArrayList<>();

        colunas.add("grupo_id");
        valores.add(grupoId);

        if (colunasTransacoes.contains("usuario_id")) {
            colunas.add("usuario_id");
            valores.add(usuarioId);
        }
        if (colunasTransacoes.contains("categoria_id")) {
            colunas.add("categoria_id");
            valores.add(categoriaId);
        }
        if (colunasTransacoes.contains("descricao")) {
            colunas.add("descricao");
            valores.add(categoriaNome);
        }
        colunas.add("valor");
        valores.add(valor);

        colunas.add("tipo");
        valores.add(TransacaoDAO.TIPO_DESPESA);

        colunas.add("data");
        valores.add(LocalDate.now().toString());

        if (colunasTransacoes.contains("aprovado")) {
            colunas.add("aprovado");
            valores.add(1);
        }

        String placeholders = String.join(", ", java.util.Collections.nCopies(colunas.size(), "?"));
        String sql = "INSERT INTO Transacoes (" + String.join(", ", colunas) + ") VALUES (" + placeholders + ");";

        try (PreparedStatement instrucao = conexao.prepareStatement(sql)) {
            for (int i = 0; i < valores.size(); i++) {
                instrucao.setObject(i + 1, valores.get(i));
            }
            instrucao.executeUpdate();
        }
    }

    private int obterOuCriarCategoria(Connection conexao, String nomeCategoria) throws SQLException {
        String sqlBusca = "SELECT id FROM Categorias WHERE LOWER(nome) = LOWER(?);";
        try (PreparedStatement stmtBusca = conexao.prepareStatement(sqlBusca)) {
            stmtBusca.setString(1, nomeCategoria);
            try (ResultSet rs = stmtBusca.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("id");
                }
            }
        }

        String sqlInsercao = "INSERT INTO Categorias (nome) VALUES (?);";
        try (PreparedStatement stmtInsercao = conexao.prepareStatement(sqlInsercao, Statement.RETURN_GENERATED_KEYS)) {
            stmtInsercao.setString(1, nomeCategoria);
            stmtInsercao.executeUpdate();
            try (ResultSet chaves = stmtInsercao.getGeneratedKeys()) {
                if (chaves.next()) {
                    return chaves.getInt(1);
                }
            }
        }
        throw new SQLException("Não foi possível registrar a categoria da despesa.");
    }

    private String buscarPixUsuario(Connection conexao, int usuarioId) throws SQLException {
        String sql = "SELECT pix FROM Usuarios WHERE id = ?;";
        try (PreparedStatement instrucao = conexao.prepareStatement(sql)) {
            instrucao.setInt(1, usuarioId);
            try (ResultSet rs = instrucao.executeQuery()) {
                if (rs.next()) {
                    String pix = rs.getString("pix");
                    return pix != null ? pix : "";
                }
            }
        }
        return "";
    }

    private boolean verificarExistenciaColuna(Connection conexao, String tabela, String coluna) throws SQLException {
        return obterColunasTabela(conexao, tabela).contains(coluna.toLowerCase());
    }

    private Set<String> obterColunasTabela(Connection conexao, String tabela) throws SQLException {
        Set<String> colunas = new HashSet<>();
        try (Statement stmt = conexao.createStatement();
             ResultSet rs = stmt.executeQuery("PRAGMA table_info(" + tabela + ");")) {
            while (rs.next()) {
                colunas.add(rs.getString("name").toLowerCase());
            }
        }
        return colunas;
    }

    private Set<String> obterNomesColunas(ResultSetMetaData metaData) throws SQLException {
        Set<String> colunas = new HashSet<>();
        for (int i = 1; i <= metaData.getColumnCount(); i++) {
            colunas.add(metaData.getColumnLabel(i).toLowerCase());
        }
        return colunas;
    }
}