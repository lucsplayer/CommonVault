# CommonVault

O **CommonVault** (também conhecido pelo apelido da equipe como *Até que o Aluguel nos Separe*) é um aplicativo desktop feito em Java e JavaFX para ajudar a organizar finanças compartilhadas e dividir gastos do dia a dia sem dor de cabeça. Ele foi pensado para qualquer grupo de pessoas que precisa lidar com dinheiro em comum — seja dividindo o aluguel, morando em república, viajando com amigos, fazendo compras de casa ou rachando assinaturas e passeios.

Em vez de deixar cada um anotar os gastos soltos e depois tentar descobrir quem pagou o quê, o sistema centraliza os grupos, calcula a parte de cada integrante na divisão das despesas, permite anexar comprovantes de pagamento e quitação, mantém um saldo compartilhado quando o grupo quiser juntar dinheiro e ainda gera relatórios para enxergar para onde o dinheiro está indo.


**Equipe:** Capella  
**Integrantes:** Kit Lins Moura e Jorge Lucas Batista Nóbrega  
**Disciplinas:** Programação Orientada a Objetos, Banco de Dados e Desenvolvimento e Aplicação Web

---

## Como Usar o Aplicativo (Passo a Passo)

1. **Criar conta ou fazer login:** Ao abrir o aplicativo, você pode cadastrar um novo usuário informando nome, telefone, login, senha e foto de perfil, ou entrar em uma conta já existente.

![Tela Cadastro](screenshots/TelaCadastro.png) 
![Tela Login](screenshots/TelaLogin.png)

2. **Criar ou entrar em um grupo:** Na tela inicial (`Home`), quando ainda não há grupos, aparece o aviso de que não há grupos cadastrados. Clicando no botão `+`, você pode criar um novo grupo (com nome e descrição) ou digitar o código de um grupo já criado para entrar nele.]

3. ![Tela Home](screenshots/TelaHomeSemGrupo.png)
![Tela Criando Grupo](screenshots/ImagemCriandoGrupo.png)
![Tela Grupo Criado](screenshots/ImagemGrupoCriado.png)

3. **Gerenciar membros, cargos e Pix:** Dentro de um grupo, a aba **Membros** mostra quem participa, o cargo de cada um (*Criador*, *Administrador* ou *Membro*) e as chaves Pix cadastradas (com opção de editar ou copiar).
 
![Tela Membros Grupo](screenshots/TelaMembrosGrupo.png)
4. **Ajustar configurações do grupo:** Em **Configurações**, é possível alterar o nome ou a descrição do grupo, copiar o código de convite ou sair do grupo.
  
![Tela Tela Configurações Grupo](screenshots/TelaConfigGrupo.png)

5. **Adicionar e acompanhar saldo compartilhado:** Na aba **Saldo**, você visualiza o saldo total do grupo e quanto você já contribuiu. Ao clicar em **Adicionar Saldo**, dá para informar o valor, escolher o tipo de saldo e anexar um comprovante. Quando há contribuições registradas, elas aparecem listadas com os respectivos contribuintes e acesso aos comprovantes.
  
![Tela Tela Saldo Vazia](screenshots/TelaSaldoVazia.png)

6. **Lançar e quitar despesas:** Na aba **Despesas**, você vê o quanto deve e o quanto tem a receber. Clicando em **Adicionar Despesa**, basta preencher o valor, escolher o tipo de despesa, selecionar os integrantes e definir o tipo de divisão. Depois de lançadas, as despesas mostram o valor total, o que falta pagar ou receber e os botões para **Quitar** ou ver **Comprovantes**.
  
![Tela Despesas Vazia](screenshots/TelaDespesasVazia.png)
![Tela Tela Escolha Despesas](screenshots/TelaEscolhaDespesa.png)

7. **Consultar relatórios:** Na aba **Relatórios**, você escolhe o período do relatório (como o relatório mensal) para ver o total de despesas, o total de contribuições aprovadas e os gastos distribuídos por categoria.
  
![Tela Tela Relatórios Vazia](screenshots/TelaRelatóriosVazia.png)
![Tela Tela Escolha Relatórios](screenshots/TelaEscolhaRelatórios.png)

8. **Editar perfil ou sair da conta:** Clicando no avatar no topo da tela, você acessa o perfil para alterar nome, renda, nickname, foto, senha ou Pix (com confirmação da senha antiga ao salvar), além de poder sair da conta ou excluir a conta.
  
![Tela Tela Personalização de Perfil](screenshots/TelaPersoPerfil.png)
![Tela Tela de Confirmação de Mudanças de Valores do Perfil](screenshots/TelaModificarInfoPerfil.png)

---

## Contas Disponíveis para Consulta e Teste

As contas de todos os gatos cadastrados no banco de dados já estão disponíveis para consulta e teste na demonstração. **A senha de cada conta é igual ao seu nickname (incluindo o `@` antes do nome)** — por exemplo, se o nickname for `@rajadonho`, a senha também é `@rajadonho`:

* **Rajadão** — Nickname/Login: `@rajadonho` | Senha: `@rajadonho`
* **GatonaPretona** — Nickname/Login: `@adonadetudo` | Senha: `@adonadetudo`
* **MarromSadBoy** — Nickname/Login: `@marromtriste` | Senha: `@marromtriste`

![Tela Tela Contribuição Populada](screenshots/TelaContribuicaoPopulada.png)
![Tela Relatórios Mensal Populada](screenshots/TelaRelatóriosMensalPopulada.png)
![Tela Tela Membros Populada](screenshots/TelaMembrosPopulada.png)
![Tela Despesa Populada](screenshots/TelaDespesasPopulada.png)

*(Caso você acesse outras contas de gatos presentes no banco de dados durante o teste, siga a mesma regra: a senha é idêntica ao nickname com `@`.)*

---

## Como Executar

O executável `CommonVault.jar` e o banco de dados `dados.db` ficam na raiz do projeto junto com as pastas de arquivos locais (`fotos_perfil`, `comprovantes` e `comprovantes_saldos`, conforme utilizadas).

Para rodar pelo terminal na pasta raiz do projeto:

```bash
java -jar CommonVault.jar