package com.commonvault.commonvault.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DivisaoProporcionalRenda implements EstrategiaDivisao {

    // divide o valorTotal proporcionalmente à renda de cada participante
    @Override
    public Map<Usuario, Double> calcularDivisao(double valorTotal, List<Usuario> participantes) {
        if (valorTotal <= 0 || participantes == null || participantes.isEmpty()) {
            throw new IllegalArgumentException("Valor total deve ser positivo e deve haver ao menos um participante.");
        }

        double rendaTotal = calcularRendaTotal(participantes);
        if (rendaTotal <= 0) {
            throw new IllegalArgumentException("A soma das rendas dos participantes deve ser maior que zero.");
        }

        Map<Usuario, Double> resultadoDivisao = new LinkedHashMap<>();
        for (Usuario participante : participantes) {
            double proporcao = participante.getRenda() / rendaTotal;
            double valorCota = valorTotal * proporcao;
            resultadoDivisao.put(participante, valorCota);
        }

        return resultadoDivisao;
    }

    // soma a renda mensal de todos os participantes envolvidos
    private double calcularRendaTotal(List<Usuario> participantes) {
        double somaRendas = 0.0;
        for (Usuario participante : participantes) {
            if (participante.getRenda() < 0) {
                throw new IllegalArgumentException("A renda de um participante não pode ser negativa.");
            }
            somaRendas += participante.getRenda();
        }
        return somaRendas;
    }
}