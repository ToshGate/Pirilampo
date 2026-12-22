<h1 align="center">Pirilampo</h1>

<p align="center">Cliente Android leve e moderno para o <a href="https://www.firefly-iii.org/">Firefly III</a>, o gestor de finanças pessoais self-hosted.</p>

<p align="center">
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white">
  <img alt="Versão" src="https://img.shields.io/badge/versão-1.6-blue">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white">
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white">
  <img alt="Firefly III" src="https://img.shields.io/badge/Firefly%20III-6.x-CD5029">
  <img alt="Licença MIT" src="https://img.shields.io/badge/licença-MIT-green">
  <img alt="Desenvolvido com IA" src="https://img.shields.io/badge/desenvolvido%20com-IA-orange">
</p>

<p align="center">
  <img src="docs/screenshots/painel.png" width="230" alt="Painel">
  <img src="docs/screenshots/movimentos.png" width="230" alt="Movimentos">
  <img src="docs/screenshots/formulario.png" width="230" alt="Registar uma despesa">
</p>
<p align="center">
  <img src="docs/screenshots/outras.png" width="230" alt="Despesas em Outras">
  <img src="docs/screenshots/bloqueio-privacidade.png" width="230" alt="Bloqueio com código">
  <img src="docs/screenshots/painel-escuro.png" width="230" alt="Tema escuro">
</p>

## Funcionalidades

- **Painel:** saldo das contas, receitas e despesas do mês e ações rápidas.
  - Mostra também as contas, as despesas por categoria num gráfico circular, os orçamentos com progresso, as subscrições do mês e os últimos movimentos.
  - Cada categoria do gráfico abre os seus movimentos. «Outras» abre as restantes despesas e as que não têm categoria.
- **Movimentos:** lista por dia com paginação contínua, filtro por tipo e por mês, totais e pesquisa com a sintaxe do Firefly III. A lista mantém a posição ao voltar de um movimento.
- **Registo rápido** de despesas, receitas e transferências:
  - vírgula automática no valor, como num multibanco (3369 → 33,69);
  - categorias, etiquetas e orçamentos criados no momento, sem sair do formulário;
  - sugestões para a conta de destino;
  - confirmação antes de descartar um registo preenchido.
- **Contas:** ativos, passivos, despesas e receitas, com criação e edição (à ordem, partilhada, poupança, cartão de crédito, carteira).
- **Gestão:** categorias, etiquetas, orçamentos com limite mensal, subscrições e mealheiros.
- **Segurança:**
  - bloqueio com código de 6 algarismos (guardado só como hash PBKDF2) e, opcionalmente, impressão digital;
  - esperas crescentes após tentativas erradas;
  - pré-visualização escondida nas apps recentes.
- **Modo de privacidade:** esconde os montantes («•••»), também a partir do ecrã de bloqueio.
- **Autenticação do proxy:** suporte para servidores atrás da Cloudflare Access (service token) ou de um proxy que exija cabeçalhos próprios. A app distingue quando é o proxy a recusar o pedido.
- **Registo de diagnóstico privado:** regista só o tipo de pedido, o código e o tempo, nunca contas, valores, nomes, endereços ou tokens. Pode ser partilhado a partir das Definições.
- Tema claro, escuro ou do sistema; atalho «Nova despesa» no ícone; interface em português de Portugal.

## Requisitos

- Android 8.0 (API 26) ou superior.
- Um servidor Firefly III 6.x acessível a partir do telemóvel. A app foi testada com a versão 6.7.15.
- Um **Personal Access Token**, criado no Firefly III em *Opções → Perfil → OAuth* («Remote access and tokens» no menu do ícone de pessoa, nas versões recentes).

## Instalação

1. Descarrega `Pirilampo-1.6.apk` na página [Releases](../../releases).
2. Abre o ficheiro no telemóvel e permite a instalação de apps desta origem, se for pedido.
3. Na primeira abertura, indica o endereço do servidor (por exemplo `https://exemplo.pt` ou `http://192.168.1.x:8080`) e o token.

### Servidor atrás da Cloudflare Access

1. Na Cloudflare, em *Zero Trust → Access controls → Service credentials → Service Tokens*, cria um service token. Guarda o **Client Secret**, porque só é mostrado uma vez.
2. Na aplicação Access do Firefly III, junta uma política com a ação **Service Auth** que inclua esse token.
3. Na app, em *Autenticação do proxy* (no login ou em *Definições → Ligação*), escolhe **Cloudflare** e cola o Client ID e o Client Secret.

O token do Firefly III continua no cabeçalho `Authorization`. Por isso, um proxy com autenticação Basic (por exemplo uma *access list* do Nginx Proxy Manager) não é compatível. Usa antes a Cloudflare Access ou cabeçalhos personalizados.

## Compilar

```bash
./gradlew assembleDebug
```

Para uma versão assinada, cria um `keystore.properties` na raiz (fica fora do git) com `storeFile`, `storePassword`, `keyAlias` e `keyPassword`, e corre `./gradlew assembleRelease`.

### Testes

- `./gradlew testDebugUnitTest` corre os testes unitários.
- Os testes de integração e de ecrã (Robolectric + Roborazzi) correm contra um Firefly III real, indicado em `FIREFLY_URL` e `FIREFLY_TOKEN`. Sem essas variáveis, são ignorados.
- Em `scripts/` há ferramentas de apoio:
  - `reset_ff.py` recria uma base de demonstração num contentor Docker do Firefly III;
  - `seed.py` preenche essa base com dados inventados;
  - `fake_access.py` imita a Cloudflare Access para testar a autenticação do proxy;
  - `tabler2vd.py` converte ícones Tabler em vector drawables.

## Limitações

- Movimentos divididos (com várias partes) só podem ser vistos, não editados.
- Não há modo offline: a app precisa de ligação ao servidor.
- Relatórios, regras e importação ficam na interface web do Firefly III.

## Créditos

- [Firefly III](https://github.com/firefly-iii/firefly-iii) (AGPL-3.0). A Pirilampo é um cliente independente e não é afiliada ao projeto.
- Ícones [Tabler Icons](https://tabler.io/icons) (MIT).

## Aviso

Esta app foi desenvolvida com a ajuda de inteligência artificial e testada pelo autor. Usa-a por tua conta e risco e mantém cópias de segurança do teu servidor Firefly III.

## Licença

[MIT](LICENSE) © 2026 ToshGate
