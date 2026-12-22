# Changelog

Todas as alterações relevantes da Pirilampo.

## [1.6] — 2026-12-22

### Adicionado
- No painel, «Outras» em *Despesas por categoria* abre a lista dessas despesas: as categorias fora das cinco destacadas e as despesas sem categoria, no mês escolhido.

### Corrigido
- Uma etiqueta criada no registo podia ficar de fora do movimento quando se tocava em «Concluído» antes de o servidor responder. A folha agora espera pela criação e só fecha depois.

### Alterado
- O exemplo de endereço no ecrã de login passou a ser genérico (`http://192.168.1.x:8080`).

## [1.5] — 2026-12-11

### Adicionado
- **Autenticação do proxy:** suporte para a Cloudflare Access (service token com Client ID e Client Secret) e para cabeçalhos personalizados. Configura-se no login ou no novo ecrã *Definições → Ligação ao servidor*.
- Ecrã *Ligação ao servidor* para mudar o endereço e o proxy sem terminar a sessão. «Testar e guardar» só guarda depois de o servidor responder.
- Mensagens próprias quando é o proxy a recusar o pedido, em vez de culpar o token do Firefly III.

## [1.4] — 2026-12-10

### Alterado
- O ecrã de bloqueio já não pede a impressão digital sozinho: fica no código, com uma tecla para a impressão digital.
- «Esconder valores» passou a chamar-se «Modo de privacidade».

### Adicionado
- Modo de privacidade no ecrã de bloqueio.

## [1.3] — 2026-12-10

### Adicionado
- Bloqueio da app com código de 6 algarismos e, opcionalmente, impressão digital, com esperas crescentes após tentativas erradas.

### Corrigido
- Nas Definições, toda a linha passou a ligar e desligar cada interruptor.

## [1.2] — 2026-12-10

### Adicionado
- Confirmação antes de sair de um registo preenchido ou de uma edição com alterações.

### Corrigido
- As listas mantêm a posição ao voltar de um movimento.
- O botão Painel volta sempre ao início.

### Alterado
- O registo de diagnóstico deixou de guardar dados privados (contas, valores, nomes, endereços).

## [1.1] — 2026-12-10

### Adicionado
- Vírgula automática nos campos de valor, como num multibanco.

## [1.0] — 2026-12-09

### Adicionado
- Primeira versão: painel, movimentos, registo com criação de categorias e etiquetas no momento, contas, orçamentos, subscrições, mealheiros e definições.
