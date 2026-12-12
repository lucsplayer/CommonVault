package com.commonvault.commonvault.model;

import com.commonvault.commonvault.persistencia.ConexaoBD;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;

public class Usuario {

    private Integer id;
    private String tag;
    private String nome;
    private String senha;
    private double renda;
    private String pix;
    private String fotoCaminho;

    // construtor padrão necessário para mapeamento e persistência
    public Usuario() {
        this.renda = 0.0;
    }

    // cria um usuário local com tag, nome e senha
    public Usuario(String tagDesejada, String nome, String senha) {
        this.tag = formatarTag(tagDesejada);
        this.nome = nome;
        this.senha = senha;
        this.renda = 0.0;
        this.pix = "";
    }

    // cria um usuário informando também sua renda mensal e chave Pix
    public Usuario(String tagDesejada, String nome, String senha, double renda, String pix) {
        this(tagDesejada, nome, senha);
        this.renda = renda;
        this.pix = pix;
    }

    // garante que a tag comece com '@'
    private String formatarTag(String tagInformada) {
        if (tagInformada == null || tagInformada.isBlank()) {
            return tagInformada;
        }
        String tagLimpa = tagInformada.trim();
        return tagLimpa.startsWith("@") ? tagLimpa : "@" + tagLimpa;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getTag() {
        return tag;
    }

    public void setTag(String tag) {
        this.tag = formatarTag(tag);
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getSenha() {
        return senha;
    }

    public void setSenha(String senha) {
        this.senha = senha;
    }

    public double getRenda() {
        return renda;
    }

    public void setRenda(double renda) {
        this.renda = renda;
    }

    public String getPix() {
        return pix;
    }

    public void setPix(String pix) {
        this.pix = pix;
    }

    public String getFotoCaminho() {
        return fotoCaminho;
    }

    public void setFotoCaminho(String fotoCaminho) {
        this.fotoCaminho = fotoCaminho;
    }

    @Override
    public boolean equals(Object objeto) {
        if (this == objeto) {
            return true;
        }
        if (objeto == null || getClass() != objeto.getClass()) {
            return false;
        }
        Usuario outroUsuario = (Usuario) objeto;
        if (this.id != null && outroUsuario.id != null) {
            return Objects.equals(this.id, outroUsuario.id);
        }
        return Objects.equals(this.tag, outroUsuario.tag);
    }

    // grava ou substitui o id do usuário com sessão ativa no banco
    public void salvarSessaoAtiva(int usuarioId) throws SQLException {
        String sql = "INSERT OR REPLACE INTO Sessao_Ativa (id, usuario_id) VALUES (1, ?);";

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.setInt(1, usuarioId);
            instrucao.executeUpdate();
        }
    }

    // remove a sessão ativa armazenada no banco de dados
    public void limparSessaoAtiva() throws SQLException {
        String sql = "DELETE FROM Sessao_Ativa;";

        try (Connection conexao = ConexaoBD.obterConexao();
             PreparedStatement instrucao = conexao.prepareStatement(sql)) {

            instrucao.executeUpdate();
        }
    }

    // recupera o último usuário com sessão ativa salva no banco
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

    @Override
    public int hashCode() {
        return (this.id != null) ? Objects.hash(this.id) : Objects.hash(this.tag);
    }

    @Override
    public String toString() {
        return this.nome + " (" + this.tag + ")";
    }
}