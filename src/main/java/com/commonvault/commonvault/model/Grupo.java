package com.commonvault.commonvault.model;

import com.commonvault.commonvault.exception.SaldoInsuficienteException;
import com.commonvault.commonvault.persistencia.ConexaoBD;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Grupo {

    private Integer id;
    private String nome;
    private String descricao;
    private double saldo;
    private String codigo;
    private Integer destinatarioPixId;

    private List<Usuario> membros;
    private List<Transacao> transacoes;
    private List<AtualizarSistema> observadores;


    public Grupo() {
        this.saldo = 0.0;
        this.membros = new ArrayList<>();
        this.transacoes = new ArrayList<>();
        this.observadores = new ArrayList<>();
    }

    // cria um novo grupo com saldo inicial zerado
    public Grupo(String nome, String descricao) {
        this();
        this.nome = nome;
        this.descricao = descricao;
    }

    // reconstrói um grupo existente a partir dos dados do banco
    public Grupo(Integer id, String nome, String descricao, double saldo) {
        this(nome, descricao);
        this.id = id;
        this.saldo = saldo;
    }

    // adiciona um Usuario ao grupo caso ainda não esteja na lista
    public void adicionarMembro(Usuario usuario) {
        if (usuario != null && !this.membros.contains(usuario)) {
            this.membros.add(usuario);
        }
    }

    // registra a transação, atualiza o saldo e notifica os observadores
    public void registrarTransacao(Transacao transacao) throws SaldoInsuficienteException {
        double impacto = transacao.calcularImpactoSaldo();

        if (this.saldo + impacto < 0) {
            throw new SaldoInsuficienteException(this.saldo, transacao.getValor());
        }

        this.saldo += impacto;
        this.transacoes.add(transacao);
        notificarObservadores(transacao);
    }

    // cadastra um observador para receber notificações de novas transações
    public void adicionarObservador(AtualizarSistema observador) {
        if (observador != null && !this.observadores.contains(observador)) {
            this.observadores.add(observador);
        }
    }

    // lista todos os grupos em que o usuarioId participa
    public List<Grupo> listarPorUsuario(int usuarioId) throws SQLException {
        String sql = "SELECT g.id, g.nome, g.descricao, g.saldo "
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
                    Grupo grupo = new Grupo(
                            resultado.getInt("id"),
                            resultado.getString("nome"),
                            resultado.getString("descricao"),
                            resultado.getDouble("saldo")
                    );
                    carregarMembros(grupo);
                    grupos.add(grupo);
                }
            }
        }
        return grupos;
    }

    // busca um grupo no banco pelo grupoId e carrega seus membros
    public Grupo buscarPorId(int grupoId) throws SQLException {
        String sql = "SELECT id, nome, descricao, saldo FROM Grupos WHERE id = ?;";

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setInt(1, grupoId);

            try (ResultSet resultado = instrucao.executeQuery()) {
                if (resultado.next()) {
                    Grupo grupo = new Grupo(
                            resultado.getInt("id"),
                            resultado.getString("nome"),
                            resultado.getString("descricao"),
                            resultado.getDouble("saldo")
                    );
                    carregarMembros(grupo);
                    return grupo;
                }
            }
        }
        return null;
    }

    // busca os membros vinculados ao grupo no banco e preenche a lista
    public void carregarMembros(Grupo grupo) throws SQLException {
        String sql = "SELECT u.id, u.tag, u.nome, u.senha, u.renda, u.pix "
                + "FROM Usuarios u "
                + "INNER JOIN Membros_Grupo mg ON u.id = mg.usuario_id "
                + "WHERE mg.grupo_id = ? "
                + "ORDER BY u.nome;";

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
                    grupo.adicionarMembro(membro);
                }
            }
        }
    }

    // remove um Usuario da lista de membros do grupo
    public void removerMembro(Usuario usuario) {
        if (usuario != null) {
            this.membros.remove(usuario);
        }
    }

    // remove um observador da lista de notificações
    public void removerObservador(AtualizarSistema observador) {
        this.observadores.remove(observador);
    }

    // avisa todos os observadores registrados sobre a nova transacao
    private void notificarObservadores(Transacao transacao) {
        for (AtualizarSistema observador : this.observadores) {
            observador.atualizar(this, transacao);
        }
    }

    // retorna o membro definido como destinatário do Pix ou o criador como padrão
    public Usuario getDestinatarioPix() {
        if (this.membros.isEmpty()) {
            return null;
        }
        if (this.destinatarioPixId != null) {
            for (Usuario membro : this.membros) {
                if (membro.getId() != null && membro.getId().equals(this.destinatarioPixId)) {
                    return membro;
                }
            }
        }
        return this.membros.get(0);
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public double getSaldo() {
        return saldo;
    }

    public String getCodigo() { return codigo; }

    public void setCodigo(String codigo) { this.codigo = codigo; }

    public Integer getDestinatarioPixId() {
        return destinatarioPixId;
    }

    public void setDestinatarioPixId(Integer destinatarioPixId) {
        this.destinatarioPixId = destinatarioPixId;
    }

    // retorna uma lista somente leitura dos membros do grupo
    public List<Usuario> getMembros() {
        return Collections.unmodifiableList(this.membros);
    }

    // retorna uma lista somente leitura das transações do grupo
    public List<Transacao> getTransacoes() {
        return Collections.unmodifiableList(this.transacoes);
    }
}