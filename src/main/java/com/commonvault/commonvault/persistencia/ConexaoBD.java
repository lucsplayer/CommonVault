package com.commonvault.commonvault.persistencia;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;

public class ConexaoBD {

    private static final String URL_BANCO = "jdbc:sqlite:dados.db";
    private static final String[] CATEGORIAS_PADRAO = {
            "Aluguel", "Mercado", "Lazer", "Emergência", "Personalizado"
    };

    // abre e retorna uma conexão ativa com o banco SQLite
    public static Connection obterConexao() throws SQLException {
        Connection conexao = DriverManager.getConnection(URL_BANCO);
        try (Statement instrucao = conexao.createStatement()) {
            instrucao.execute("PRAGMA foreign_keys = ON;");
        }
        return conexao;
    }

    // cria as tabelas do banco e insere as categorias padrão
    public static void inicializarBanco() throws SQLException {
        String sqlUsuarios = "CREATE TABLE IF NOT EXISTS Usuarios ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "tag TEXT NOT NULL UNIQUE, "
                + "nome TEXT NOT NULL, "
                + "senha TEXT NOT NULL, "
                + "telefone TEXT, "
                + "renda REAL NOT NULL DEFAULT 0.0, "
                + "pix TEXT, "
                + "foto_caminho TEXT"
                + ");";

        String sqlGrupos = "CREATE TABLE IF NOT EXISTS Grupos ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "nome TEXT NOT NULL, "
                + "descricao TEXT, "
                + "saldo REAL NOT NULL DEFAULT 0.0, "
                + "codigo TEXT UNIQUE, "
                + "destinatario_pix_id INTEGER, "
                + "FOREIGN KEY (destinatario_pix_id) REFERENCES Usuarios(id)"
                + ");";

        String sqlMembrosGrupo = "CREATE TABLE IF NOT EXISTS Membros_Grupo ("
                + "usuario_id INTEGER NOT NULL, "
                + "grupo_id INTEGER NOT NULL, "
                + "cargo TEXT NOT NULL DEFAULT 'Membro', "
                + "PRIMARY KEY (usuario_id, grupo_id), "
                + "FOREIGN KEY (usuario_id) REFERENCES Usuarios(id), "
                + "FOREIGN KEY (grupo_id) REFERENCES Grupos(id)"
                + ");";

        String sqlCategorias = "CREATE TABLE IF NOT EXISTS Categorias ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "nome TEXT NOT NULL UNIQUE"
                + ");";

        String sqlTransacoes = "CREATE TABLE IF NOT EXISTS Transacoes ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "tipo TEXT NOT NULL, "
                + "valor REAL NOT NULL, "
                + "data TEXT NOT NULL, "
                + "descricao TEXT, "
                + "usar_saldo INTEGER NOT NULL DEFAULT 0, "
                + "usuario_id INTEGER NOT NULL, "
                + "grupo_id INTEGER NOT NULL, "
                + "categoria_id INTEGER, "
                + "destinatario_id INTEGER, "
                + "FOREIGN KEY (usuario_id) REFERENCES Usuarios(id), "
                + "FOREIGN KEY (grupo_id) REFERENCES Grupos(id), "
                + "FOREIGN KEY (categoria_id) REFERENCES Categorias(id), "
                + "FOREIGN KEY (destinatario_id) REFERENCES Usuarios(id)"
                + ");";

        String sqlRateios = "CREATE TABLE IF NOT EXISTS Rateios ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "transacao_id INTEGER NOT NULL, "
                + "usuario_id INTEGER NOT NULL, "
                + "valor_cota REAL NOT NULL, "
                + "quitado INTEGER NOT NULL DEFAULT 0, "
                + "UNIQUE (transacao_id, usuario_id), "
                + "FOREIGN KEY (transacao_id) REFERENCES Transacoes(id) ON DELETE CASCADE, "
                + "FOREIGN KEY (usuario_id) REFERENCES Usuarios(id)"
                + ");";

        String sqlSessaoAtiva = "CREATE TABLE IF NOT EXISTS Sessao_Ativa ("
                + "id INTEGER PRIMARY KEY CHECK (id = 1), "
                + "usuario_id INTEGER NOT NULL, "
                + "FOREIGN KEY (usuario_id) REFERENCES Usuarios(id) ON DELETE CASCADE"
                + ");";

        try (Connection conexao = obterConexao();
             Statement instrucao = conexao.createStatement()) {
            instrucao.execute(sqlUsuarios);
            instrucao.execute(sqlGrupos);
            instrucao.execute(sqlMembrosGrupo);
            instrucao.execute(sqlCategorias);
            instrucao.execute(sqlTransacoes);
            instrucao.execute(sqlRateios);
            instrucao.execute(sqlSessaoAtiva);
            executarAlteracaoSegura(conexao, "ALTER TABLE Usuarios ADD COLUMN telefone TEXT;");
            executarAlteracaoSegura(conexao, "ALTER TABLE Transacoes ADD COLUMN comprovante_nome TEXT;");
            executarAlteracaoSegura(conexao, "ALTER TABLE Transacoes ADD COLUMN comprovante_caminho TEXT;");
            executarAlteracaoSegura(conexao, "ALTER TABLE Transacoes ADD COLUMN aprovado INTEGER NOT NULL DEFAULT 1;");
            executarAlteracaoSegura(conexao, "ALTER TABLE Transacoes ADD COLUMN destinatario_id INTEGER;");
            executarAlteracaoSegura(conexao, "ALTER TABLE Grupos ADD COLUMN codigo TEXT;");
            executarAlteracaoSegura(conexao, "CREATE UNIQUE INDEX IF NOT EXISTS idx_grupos_codigo ON Grupos(codigo);");
            executarAlteracaoSegura(conexao, "ALTER TABLE Grupos ADD COLUMN destinatario_pix_id INTEGER;");
            executarAlteracaoSegura(conexao, "ALTER TABLE Membros_Grupo ADD COLUMN cargo TEXT NOT NULL DEFAULT 'Membro';");
        }

        inserirCategoriasPadrao();
    }

    // executa comandos ALTER TABLE ignorando erro se a coluna já existir
    private static void executarAlteracaoSegura(Connection conexao, String sql) {
        try (Statement instrucao = conexao.createStatement()) {
            instrucao.execute(sql);
        } catch (SQLException ignored) {
            // Coluna já existente no banco de dados local
        }
    }

    // insere as categorias padrão na tabela Categorias
    private static void inserirCategoriasPadrao() throws SQLException {
        String sqlInsercao = "INSERT OR IGNORE INTO Categorias (nome) VALUES (?);";

        try (Connection conexao = obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sqlInsercao)) {
            for (String categoria : CATEGORIAS_PADRAO) {
                instrucao.setString(1, categoria);
                instrucao.executeUpdate();
            }
        }
    }
}