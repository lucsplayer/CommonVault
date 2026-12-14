package com.commonvault.commonvault.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DivisaoIgual implements EstrategiaDivisao {

    // divide o valorTotal igualmente entre todos os participantes
    @Override
    public Map<Usuario, Double> calcularDivisao(double valorTotal, List<Usuario> participantes) {
        if (valorTotal <= 0 || participantes == null || participantes.isEmpty()) {
            throw new IllegalArgumentException("Valor total deve ser positivo e deve haver ao menos um participante.");
        }

        double cotaIndividual = valorTotal / participantes.size();
        Map<Usuario, Double> resultadoDivisao = new LinkedHashMap<>();

        for (Usuario participante : participantes) {
            resultadoDivisao.put(participante, cotaIndividual);
        }

        return resultadoDivisao;
    }
}