# Jogo de Goalball — aplicativo Android (versão 50 / 2027)

Oi! Este é o projeto novo do aplicativo do Jogo de Goalball, pronto para você
assinar com a sua chave e publicar. **Não envie a sua chave para ninguém** —
ela continua só com você, no seu computador.

## O que mudou

Antes, o aplicativo e o site eram dois jogos separados por dentro: o site era
atualizado, mas o aplicativo continuava antigo, e aí aparecia o erro
“o arquivo que baixou não serve para atualizar”.

Este aplicativo novo abre **o site atualizado do jogo por dentro dele**
(WebView): `https://toddynhogoalball2009-spec.github.io/jogo-goalball/`

Com isso:

- os comandos, menus, narrador, sons e fotos são os mesmos do site;
- toda atualização futura do site aparece no aplicativo sozinha,
  **sem gerar um APK novo a cada vez**;
- o fluxo de atualizar por dentro do jogo continua existindo (ele lê o
  `update.json` do repositório), para o caso de um dia precisar trocar o
  aplicativo em si.

Dados do projeto (iguais ao aplicativo atual, para instalar por cima):

- Pacote: `br.kaua.goalball`
- versionCode: `50`
- versionName: `2027`

## Como abrir o projeto

1. Descompacte o `.zip`.
2. Abra a pasta no **Android Studio** (File → Open).
3. Espere o Gradle sincronizar (ele baixa o que precisa na primeira vez).
   É preciso ter o Android SDK 34 instalado (o Android Studio oferece baixar).

## Como assinar com a sua chave (sem mandar a chave para ninguém)

Use **a mesma chave** que assinou o APK atual. É isso que permite instalar
por cima do aplicativo antigo, sem desinstalar e sem perder dados.

Jeito 1 — pelo Android Studio:

1. Menu **Build → Generate Signed App Bundle / APK**.
2. Escolha **APK**, selecione o seu arquivo de chave (`.jks`/`.keystore`),
   digite as senhas e o alias.
3. Escolha a variante **release** e finalize.

Jeito 2 — pela linha de comando:

1. Copie `keystore.properties.example` para `keystore.properties`
   na raiz do projeto e preencha com o caminho da sua chave e as senhas.
   Esse arquivo fica só no seu computador (ele está no `.gitignore`).
2. Rode: `./gradlew assembleRelease`
3. O APK sai em `app/build/outputs/apk/release/app-release.apk`.

⚠️ Não publique o APK de **debug**: ele é assinado com chave de teste,
não instala por cima do atual e obrigaria todo mundo a desinstalar.

## Como testar antes de publicar (importante)

Instale o APK assinado **por cima** do aplicativo atual, sem desinstalar
(no celular do Todynho ou em outro que já tenha o jogo). Confira:

- abriu direto no jogo, sem pedir desinstalação;
- arremesso e defesa respondem igual ao site, sem travamento;
- narrador interno fala, com volume e velocidade das configurações;
- sons da bola, gol, torcida e árbitro tocam;
- fotos dos jogadores aparecem ao escolher jogador;
- modo carreira dentro de “Jogar offline”;
- desafio do dia, modo espectador, replay sonoro;
- tela “Evento ao vivo” e o botão “Como funciona o evento ao vivo”;
- botão voltar do celular navega dentro do jogo;
- sem internet, aparece a mensagem de erro com botão “Tentar de novo”;
- vibração funciona durante a partida.

Se algo der errado, não publique: avise o Todynho que a gente corrige no
site (a correção aparece no aplicativo sozinha) ou ajusta o projeto.

## Como publicar

1. No repositório `toddynhogoalball2009-spec/jogo-goalball`, crie uma nova
   release e anexe o APK assinado com o nome exato:
   **`jogo-de-goalball.apk`**
   (é o nome que o `update.json` aponta:
   `https://github.com/toddynhogoalball2009-spec/jogo-goalball/releases/latest/download/jogo-de-goalball.apk`)
2. **Só depois** que o arquivo novo estiver na release, volte o
   `update.json` da branch `main` para a versão 50:

   ```json
   {"apkUrl": "https://github.com/toddynhogoalball2009-spec/jogo-goalball/releases/latest/download/jogo-de-goalball.apk", "versionCode": 50, "versionName": "2027"}
   ```

   Hoje o `update.json` está na versão 49 de propósito, só para o aplicativo
   antigo parar de mostrar o erro enquanto o novo não existe. Se voltar para
   50 antes de publicar o APK novo, o erro volta.
3. Aí o Todynho abre o jogo, o aplicativo oferece a atualização por dentro,
   ele instala por cima e pronto — daí em diante, as novidades chegam pelo
   site, sem novo APK.

## Estrutura

- `app/src/main/java/br/kaua/goalball/MainActivity.java` — tela do jogo
  (WebView), tela de erro de rede acessível e atualização do aplicativo.
- `app/src/main/AndroidManifest.xml` — permissões: internet, vibração, microfone (chat de voz) e
  instalar atualizações (`REQUEST_INSTALL_PACKAGES`).
- Ícone gerado a partir do `icon.svg` do jogo.

Qualquer dúvida, fala com o Todynho que a gente resolve junto. Obrigado! ⚽

## Nota desta cópia no GitHub

Esta pasta foi publicada sem os arquivos binários (ícones PNG e gradle-wrapper.jar). O ícone virou vetor em `app/src/main/res/drawable/ic_launcher.xml`. Ao abrir no Android Studio, aceite sincronizar/regenerar o Gradle Wrapper se ele pedir; o restante do projeto é o mesmo.
