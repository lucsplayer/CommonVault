package com.commonvault.commonvault.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DivisaoPorcentagem implements EstrategiaDivisao {

    private static final double CEM_POR_CENTO = 100.0;
    private static final double MARGEM_TOLERANCIA = 0.01;

    private final Map<Usuario, Double> percentuaisPorUsuario;

    public DivisaoPorcentagem(Map<Usuario, Double> percentuaisPorUsuario) {
        this.percentuaisPorUsuario = percentuaisPorUsuario;
    }

    // calcula a cota de cada Usuario aplicando o percentual informado sobre o valorTotal
    @Override
    public Map<Usuario, Double> calcularDivisao(double valorTotal, List<Usuario> participantes) {
        if (valorTotal <= 0 || participantes == null || participantes.isEmpty()) {
            throw new IllegalArgumentException("Valor total deve ser positivo e deve haver ao menos um participante.");
        }

        validarSomaPercentuais(participantes);

        Map<Usuario, Double> resultadoDivisao = new LinkedHashMap<>();
        for (Usuario participante : participantes) {
            double percentual = percentuaisPorUsuario.getOrDefault(participante, 0.0);
            double valorCota = valorTotal * (percentual / CEM_POR_CENTO);
            resultadoDivisao.put(participante, valorCota);
        }

        return resultadoDivisao;
    }

    // confere se a soma dos percentuais dos participantes fecha em 100%
    private void validarSomaPercentuais(List<Usuario> participantes) {
        if (percentuaisPorUsuario == null) {
            throw new IllegalArgumentException("Os percentuais por usuário não foram informados.");
        }

        double somaPercentuais = 0.0;
        for (Usuario participante : participantes) {
            somaPercentuais += percentuaisPorUsuario.getOrDefault(participante, 0.0);
        }

        if (Math.abs(somaPercentuais - CEM_POR_CENTO) > MARGEM_TOLERANCIA) {
            throw new IllegalArgumentException("A soma dos percentuais deve ser exatamente 100%.");
        }
    }
}