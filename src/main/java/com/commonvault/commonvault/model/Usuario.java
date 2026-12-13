package com.commonvault.commonvault.model;

import java.util.Objects;

public class Usuario {

    private Integer id;
    private String tag;
    private String nome;
    private String senha;
    private String telefone;
    private double renda;
    private String pix;
    private String fotoCaminho;

    // construtor padrão necessário para mapeamento e persistência
    public Usuario() {
        this.renda = 0.0;
        this.telefone = "";
    }

    // cria um usuário local com tag, nome e senha
    public Usuario(String tagDesejada, String nome, String senha) {
        this.tag = formatarTag(tagDesejada);
        this.nome = nome;
        this.senha = senha;
        this.telefone = "";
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

    public String getTelefone() {
        return telefone;
    }

    public void setTelefone(String telefone) {
        this.telefone = telefone;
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

    @Override
    public int hashCode() {
        return (this.id != null) ? Objects.hash(this.id) : Objects.hash(this.tag);
    }

    @Override
    public String toString() {
        return this.nome + " (" + this.tag + ")";
    }
}