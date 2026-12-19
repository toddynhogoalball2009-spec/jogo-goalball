# Como publicar uma atualização do Jogo de Goalball

O aplicativo Android é uma casca que abre o site. Muita gente deixa o
aplicativo aberto e quase nunca fecha, então a atualização precisa avisar
dentro do próprio jogo, sem a pessoa fechar e abrir.

## Regra de ouro de toda publicação no site

1. Suba o número da versão do site nos DOIS lugares, com o mesmo valor:
   - `SITE_VERSION` dentro do `index.html` (constante no bloco
     "Atualização do site sem fechar o aplicativo").
   - Campo `versao` do arquivo `versao-site.json`.
   Formato usado: `AAAA.MM.DD-N` (ex.: `2026.12.19-1`, próxima do mesmo
   dia vira `2026.12.19-2`).
2. Publique `index.html` e `versao-site.json` juntos, no mesmo commit.
3. Quem estiver com o jogo aberto percebe sozinho: o jogo confere a
   versão ao abrir o menu principal, ao voltar para o aplicativo e a
   cada 5 minutos. Se houver versão nova, o narrador fala "Tem
   atualização nova do jogo" e aparece a opção "Atualizar o jogo agora"
   no topo do menu principal. Em partida, o aviso espera voltar ao menu.
   Ao tocar na opção, o jogo recarrega buscando a versão nova sem cache,
   mantendo conta, carreira e configurações salvas.

Se esquecer de subir a versão, quem deixa o aplicativo aberto nunca fica
sabendo da atualização. Por isso a versão sobe em TODA publicação, mesmo
que a mudança seja pequena.

## Não confundir

- `versao-site.json` = versão do site/jogo (esta regra).
- `update.json` = versão do aplicativo Android (APK). Só muda quando um
  APK novo assinado for publicado primeiro na release, com versionCode
  maior e mesma assinatura. Nunca subir o `update.json` antes do APK.

## Antes de publicar

- `node --check` no script extraído do `index.html`.
- Conferir 0 ocorrências de "Pantaneira" e de "Bola do Bryan".
- Publicar a partir da versão que está no ar (main), sem incluir
  trabalho local ainda não aprovado.
