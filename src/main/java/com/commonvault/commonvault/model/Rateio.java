package com.commonvault.commonvault.model;

public class Rateio {

    private Integer id;
    private Usuario pagador;
    private double valorCota;
    private boolean quitado;

    // cria uma parcela de rateio pendente para um participante da despesa
    public Rateio(Usuario pagador, double valorCota) {
        this.pagador = pagador;
        this.valorCota = valorCota;
        this.quitado = false;
    }

    // marca a parcela do participante como paga
    public void quitar() {
        this.quitado = true;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Usuario getPagador() {
        return pagador;
    }

    public void setPagador(Usuario pagador) {
        this.pagador = pagador;
    }

    public double getValorCota() {
        return valorCota;
    }

    public void setValorCota(double valorCota) {
        this.valorCota = valorCota;
    }

    public boolean isQuitado() {
        return quitado;
    }

    public void setQuitado(boolean quitado) {
        this.quitado = quitado;
    }
}