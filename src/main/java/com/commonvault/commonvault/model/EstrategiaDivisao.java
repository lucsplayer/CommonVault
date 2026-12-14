package com.commonvault.commonvault.model;

import java.util.List;
import java.util.Map;

public interface EstrategiaDivisao {

    // calcula quanto cada participante deve pagar de uma despesa compartilhada
    Map<Usuario, Double> calcularDivisao(double valorTotal, List<Usuario> participantes);
}