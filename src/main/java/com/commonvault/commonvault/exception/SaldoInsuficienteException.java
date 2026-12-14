package com.commonvault.commonvault.exception;

public class SaldoInsuficienteException extends Exception {

    private final double saldoAtual;
    private final double valorTentado;

    public SaldoInsuficienteException(String mensagem) {
        super(mensagem);
        this.saldoAtual = 0.0;
        this.valorTentado = 0.0;
    }

    // cria a exceção informando o saldoAtual disponível e o valorTentado na operação
    public SaldoInsuficienteException(double saldoAtual, double valorTentado) {
        super(String.format(
                "Saldo insuficiente no cofre do grupo. Disponível: R$ %.2f | Tentativa de gasto: R$ %.2f",
                saldoAtual,
                valorTentado
        ));
        this.saldoAtual = saldoAtual;
        this.valorTentado = valorTentado;
    }

    public double getSaldoAtual() {
        return saldoAtual;
    }

    public double getValorTentado() {
        return valorTentado;
    }
}