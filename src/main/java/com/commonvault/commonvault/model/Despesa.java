package com.commonvault.commonvault.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Despesa extends Transacao {

    private Integer id;
    private String categoria;
    private boolean usarSaldoCofre;
    private final List<Rateio> rateios;

    // cria uma despesa padrão para divisão entre membros sem abater do saldo do grupo
    public Despesa(double valor, LocalDate data, Usuario usuario, String categoria) {
        super(valor, data, usuario, categoria);
        this.categoria = categoria;
        setDescricao(categoria);
        this.usarSaldoCofre = false;
        this.rateios = new ArrayList<>();
    }

    // cria uma despesa configurando explicitamente descrição e uso do saldo do grupo
    public Despesa(double valor, LocalDate data, Usuario usuario, String categoria,
                   String descricao, boolean usarSaldoCofre) {
        super(valor, data, usuario, descricao);
        this.categoria = categoria;
        setDescricao(descricao);
        this.usarSaldoCofre = usarSaldoCofre;
        this.rateios = new ArrayList<>();
    }

    // retorna o valor negativo da despesa se usar saldo do grupo, ou 0.0 caso contrário
    @Override
    public double calcularImpactoSaldo() {
        return this.usarSaldoCofre ? -getValor() : 0.0;
    }

    // adiciona uma cota de divisão (Rateio) à despesa
    public void adicionarRateio(Rateio rateio) {
        if (rateio != null) {
            this.rateios.add(rateio);
        }
    }

    // soma apenas as cotas que ainda não foram quitadas pelos participantes
    public double calcularValorFaltante() {
        double totalFaltante = 0.0;
        for (Rateio rateio : this.rateios) {
            if (!rateio.isQuitado()) {
                totalFaltante += rateio.getValorCota();
            }
        }
        return totalFaltante;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getCategoria() {
        return categoria;
    }

    public void setCategoria(String categoria) {
        this.categoria = categoria;
    }

    public boolean isUsarSaldoCofre() {
        return usarSaldoCofre;
    }

    public void setUsarSaldoCofre(boolean usarSaldoCofre) {
        this.usarSaldoCofre = usarSaldoCofre;
    }

    public List<Rateio> getRateios() {
        return Collections.unmodifiableList(this.rateios);
    }
}