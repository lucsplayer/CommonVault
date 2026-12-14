package com.commonvault.commonvault.model;

public interface AtualizarSistema {

    // notifica o sistema sempre que uma transação altera o saldo ou extrato do grupo
    void atualizar(Grupo grupo, Transacao transacao);
}