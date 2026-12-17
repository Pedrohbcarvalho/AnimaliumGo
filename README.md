<div align="center">
  <img width="320" src="app/src/main/res/drawable/logo_animalium_go.png" alt="Animálium GO">

  <p><strong>Jogo de exploração da fauna da Zona da Mata Mineira com geolocalização e realidade aumentada</strong></p>
</div>

## Sumário

* [Sobre](#sobre)
* [Funcionalidades](#funcionalidades)
* [Telas](#telas)
* [Arquitetura](#arquitetura)
* [Engenharia de software](#engenharia-de-software)
* [Como executar](#como-executar)
* [Sistema web](#sistema-web)
* [Origem do projeto](#origem-do-projeto)
* [Créditos](#créditos)

## Sobre

O **Animálium GO** é um jogo para Android em que o jogador explora o mundo real para encontrar e catalogar a fauna da Zona da Mata Mineira. As espécies, os habitats, as ilustrações e os dados biológicos foram levantados por colaboradores do Departamento de Biologia Animal da Universidade Federal de Viçosa (UFV).

O jogo trabalha com dois tipos de encontro com a fauna:

* **Virtual:** o aplicativo sorteia animais que representam espécies reais da região. Eles aparecem no mapa de acordo com a zona de habitat, o período do dia, o clima e os eventos ativos, e são catalogados por meio da realidade aumentada.
* **Real:** quando o jogador avista um animal na natureza, ele pode fotografá-lo e enviar um relato de **informação geográfica voluntária (VGI)**. Depois de validado por um especialista no painel web, o relato aumenta a chance de a espécie aparecer no jogo nas redondezas do avistamento.

O projeto foi desenvolvido como Trabalho de Conclusão de Curso em Ciência da Computação na UFV, no laboratório LABD2M.

[▲ voltar ao sumário](#sumário)

## Funcionalidades

* **Conta e sessão:** cadastro e login feitos pelo servidor. O aplicativo guarda apenas os *tokens* de sessão, nunca a senha.
* **Exploração do mapa:** a cada minuto, o aplicativo sorteia dez animais num raio de cerca de 300 metros ao redor do jogador. O sorteio considera as zonas de habitat de cada espécie, o período do dia (diurno, noturno ou crepuscular), os relatos VGI aprovados, os eventos ativos e a chuva, consultada no Open-Meteo.
* **Catalogação em realidade aumentada:** o animal aparece sobre a imagem da câmera, e o jogador o encontra girando o celular (giroscópio) e o mantém dentro do círculo central por três segundos. O servidor confere se o local e o horário são coerentes com o habitat e o hábito da espécie.
* **Diário de Espécies:** lista as espécies obtidas, com taxonomia, habitat, hábito, dieta, dimensões, periculosidade e status de conservação (IUCN). Também funciona sem conexão.
* **Mapa de registros:** mostra no mapa onde cada espécie foi obtida.
* **Relatos VGI:** foto do animal real, espécie e localização. Sem internet, o relato fica numa fila local e é reenviado automaticamente. Relatos de jogadores no nível 10 ou acima são aprovados automaticamente.
* **UFVStops:** pontos de interesse reais (Google Places) que dão experiência e ovos.
* **Ovos:** o jogador incuba até três ovos no ninho e os choca caminhando. Na eclosão, o servidor sorteia uma ave da região.
* **Rotas:** rota a pé até animais e UFVStops fora do alcance, obtida pelo servidor (API Directions).
* **Trocas:** troca de espécies entre jogadores próximos via Bluetooth, com o registro validado pelo servidor.
* **Progressão:** pontos de experiência (XP) e nível calculados pelo servidor.

[▲ voltar ao sumário](#sumário)

## Telas

<div align="center">
  <img width="30%" src="docs/telas/mapa.jpg" alt="Mapa com animais e UFVStops">
  <img width="30%" src="docs/telas/catalogacao_procura.jpg" alt="Procurando o animal na câmera">
  <img width="30%" src="docs/telas/catalogacao_sucesso.jpg" alt="Animal catalogado">
</div>
<div align="center">
  <img width="30%" src="docs/telas/relato_especie.jpg" alt="Escolha da espécie do relato VGI">
  <img width="30%" src="docs/telas/contribuicoes.jpg" alt="Minhas contribuições VGI">
  <img width="30%" src="docs/telas/evento.jpg" alt="Espécies de um evento no mapa">
</div>

[▲ voltar ao sumário](#sumário)

## Arquitetura

O aplicativo segue o padrão **Model-View-Controller (MVC)** do Android:

```
app/src/main/java/labd2m/ufv/animaliumgo/
├── Controller/   Activities: telas, ciclo de vida e eventos de interface
├── Model/        Entidades, regras do jogo, sorteio de aparições e cliente da API (Retrofit)
├── View/         Adapters das listas e componentes visuais (mira, marcadores)
└── Util/         Banco local (SQLite), utilitários de sessão, rede e permissões
```

* **Servidor:** todas as regras críticas (catalogação, XP, ovos, relatos) são validadas pela API REST do sistema web. O aplicativo não decide quanto XP ganha, só informa a ação realizada.
* **Funcionamento sem internet:** o catálogo de espécies, os eventos, os relatos aprovados e o Diário ficam numa cópia local, então o sorteio é feito no próprio aparelho. Relatos VGI sem conexão vão para uma fila local.
* **Serviços externos:** Google Maps SDK (mapa), Places SDK 4.0 (UFVStops), Open-Meteo (chuva) e, pelo servidor, a API Directions (rotas).

[▲ voltar ao sumário](#sumário)

## Engenharia de software

### Requisitos funcionais do aplicativo

| Módulo | Requisitos |
|---|---|
| Sessão | Splash screen, sessão ativa, login, cadastro e logout (RF-A01 a RF-A05) |
| Exploração | Geolocalização, marcador do perfil, música tema, sorteio de animais, chamada do animal, rotas e música da interação (RF-A06 a RF-A12) |
| Catalogação | Realidade aumentada, aviso de espécie inédita, catalogação por enquadramento e registro no servidor (RF-A13 a RF-A16) |
| Consulta | Perfil, mapa de registros, Diário de Espécies e detalhes da espécie (RF-A17 a RF-A20) |
| VGI | Relatar avistamento, fila para envio posterior e minhas contribuições (RF-A21 a RF-A23) |
| Progressão | Experiência e nível, UFVStops, incubação e eclosão de ovos (RF-A24 a RF-A26) |
| Troca | Troca de espécies entre jogadores (RF-A27) |

A descrição completa dos requisitos funcionais e não funcionais e dos 25 casos de uso está na monografia do projeto (Apêndices A e B).

### Casos de uso do aplicativo

<div align="center">
  <img width="55%" src="docs/diagramas/casos_de_uso.png" alt="Diagrama de casos de uso do aplicativo">
</div>

### Catalogação de um animal (UC05)

<div align="center">
  <img width="60%" src="docs/diagramas/atividade_catalogacao.png" alt="Diagrama de atividade da catalogação">
</div>

### Envio e validação de um relato VGI (UC11 e UC23)

<div align="center">
  <img width="100%" src="docs/diagramas/atividade_vgi.png" alt="Diagrama de atividade do relato VGI">
</div>

O diagrama entidade-relacionamento do banco de dados está no repositório do [sistema web](#sistema-web).

[▲ voltar ao sumário](#sumário)

## Como executar

**Requisitos:** Android Studio com o JDK 21 embutido (`jbr`), Android SDK 36 e um aparelho com Android 7.0 (API 24) ou superior. No emulador, o Google Maps pode não carregar, então mapa, UFVStops e catalogação são melhor testados num celular real.

1. Crie o arquivo `chaves.properties` na raiz do projeto com as chaves do Google Cloud. Ele não vai para o Git.
   ```properties
   MAPS_API_KEY=sua_chave_do_maps_sdk_for_android
   PLACES_API_KEY=sua_chave_do_places_sdk
   ```
2. Abra o projeto no Android Studio, ou compile pelo terminal:
   ```bash
   ./gradlew assembleDebug
   ```
3. O endereço da API fica em `Model/RetrofitClient.java` (`BASE_URL`). Por padrão, o aplicativo usa o servidor publicado.

[▲ voltar ao sumário](#sumário)

## Sistema web

O jogo depende de um sistema web, com uma API REST (Node.js, Express e Prisma sobre o Supabase) e um painel administrativo (React). No painel, especialistas cadastram as espécies e suas zonas de habitat, validam os relatos VGI e criam eventos.

* Código da API: [labd2m/AnimaliumGO-web](https://github.com/labd2m/AnimaliumGO-web)
* Painel web: [animalium-go-web.vercel.app](https://animalium-go-web.vercel.app/)
* Política de privacidade: [animalium-go-web.vercel.app/privacidade](https://animalium-go-web.vercel.app/privacidade)

[▲ voltar ao sumário](#sumário)

## Origem do projeto

O Animálium GO nasceu como uma reformulação do **Pokémon GO Clone**, um projeto didático criado pelo Prof. Lucas Francisco da Matta Vegi na disciplina INF 311 (Programação para Dispositivos Móveis) da UFV e expandido por turmas seguintes. A estrutura de mapa, sensores e câmera foi reaproveitada, e toda a identidade, as regras e os dados foram substituídos pelo contexto da Biologia Animal:

| Funcionalidade herdada | Situação | Como ficou no Animálium GO |
|---|---|---|
| Registro e autenticação | Adaptada | Autenticação feita pelo servidor; o aplicativo não armazena a senha |
| Mapa e geolocalização | Mantida | Mesmo funcionamento, com nova identidade visual |
| Aparecimento de criaturas | Substituída | Sorteio por zonas de habitat, período do dia, relatos VGI, eventos e clima |
| Captura | Substituída | Catalogação por enquadramento em realidade aumentada |
| Catálogo de criaturas | Adaptada | Diário de Espécies, com dados do servidor e cópia local |
| Perfil e experiência | Adaptada | Experiência e nível calculados pelo servidor |
| Pontos de interesse | Adaptada | UFVStops obtidas pelo Places SDK 4.0 |
| Incubação de ovos | Adaptada | Os ovos ficam no servidor, que sorteia uma ave na eclosão |
| Traçado de rotas | Adaptada | Rota a pé obtida por intermédio do servidor |
| Trocas entre jogadores | Adaptada | Troca de espécies via Bluetooth, validada pelo servidor |
| Evolução de criaturas | Desativada | Sem correspondência no contexto biológico |

O histórico completo do projeto original continua disponível no histórico de commits deste repositório e no repositório [labd2m/PokemonGoCloneOffline](https://github.com/labd2m/PokemonGoCloneOffline).

[▲ voltar ao sumário](#sumário)

## Créditos

* **Desenvolvimento:** Pedro Henrique Barbosa Carvalho
* **Orientação:** Prof. Lucas Francisco da Matta Vegi (LABD2M, Departamento de Informática, UFV)
* **Coorientação e dados biológicos:** Profa. Sirlene Souza Rodrigues Sartori e graduandos de Ciências Biológicas (Departamento de Biologia Animal, UFV)

[▲ voltar ao sumário](#sumário)
