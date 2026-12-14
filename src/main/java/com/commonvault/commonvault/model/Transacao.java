package com.commonvault.commonvault.model;

import java.time.LocalDate;

public abstract class Transacao {

    private Integer id;
    private Double valor;
    private LocalDate data;
    private Usuario usuario;
    private String categoria;
    private String descricao;


    public Transacao() {
    }

    // cria uma transação com valor, data, usuário responsável e categoria
    public Transacao(Double valor, LocalDate data, Usuario usuario, String categoria) {
        this.valor = valor;
        this.data = data;
        this.usuario = usuario;
        this.categoria = categoria;
    }

    // calcula quanto a transação soma (contribuição) ou subtrai (despesa) do saldo do grupo
    public abstract double calcularImpactoSaldo();

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Double getValor() {
        return valor;
    }

    public void setValor(Double valor) {
        this.valor = valor;
    }

    public LocalDate getData() {
        return data;
    }

    public void setData(LocalDate data) {
        this.data = data;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public void setUsuario(Usuario usuario) {
        this.usuario = usuario;
    }

    public void setCategoria(String categoria) {
        this.categoria = categoria;
    }

    public String getCategoria() {
        return categoria;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}