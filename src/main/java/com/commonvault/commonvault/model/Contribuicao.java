package com.commonvault.commonvault.model;

import java.time.LocalDate;

public class Contribuicao extends Transacao {

    private String categoria;

    // construtor vazio para persistência no banco de dados
    public Contribuicao() {
        super();
    }

    // cria uma contribuição geral (sem categoria específica) para o grupo
    public Contribuicao(double valor, LocalDate data, Usuario usuario, String descricao) {
        super(valor, data, usuario, null);
        setDescricao(descricao);
    }

    // cria uma contribuição direcionada a uma categoria específica do grupo
    public Contribuicao(double valor, LocalDate data, Usuario usuario, String categoria, String descricao) {
        this(valor, data, usuario, categoria);
        this.categoria = categoria;
        setDescricao(descricao);
    }

    // retorna o valor positivo a ser somado ao saldo do grupo
    @Override
    public double calcularImpactoSaldo() {
        return getValor();
    }

    public String getCategoria() {
        return categoria;
    }

    public void setCategoria(String categoria) {
        this.categoria = categoria;
    }
}