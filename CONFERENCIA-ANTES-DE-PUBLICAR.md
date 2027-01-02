# Conferência antes de publicar (pedido de Kauã, 31/12/2026)

As três prevenções de bug combinadas com Kauã:

1. **Teste automático antes de publicar** — rode `node testes/testes-jogo.js`.
   Se algum teste falhar, não publique. Corrija e rode de novo.
2. **Lista de conferência de regressões** — confira abaixo tudo que já
   quebrou antes, para nunca voltar igual.
3. **Publicar uma vez só e conferir o site** — uma subida por vez, versão
   pública sempre "versão dois mil e vinte e sete", e depois confira o site
   servido idêntico ao publicado (GitHub Pages pode servir cópia antiga).

## Regressões que não podem voltar
- [ ] Deslizar em qualquer direção (diagonal subindo também) = bola lisa;
      toque parado = bola quicada. Offline e online.
- [ ] Árbitro fala Quiet please, apito e Play sem demora e sem o narrador
      repetir Play por cima.
- [ ] Uma bola só (gravação do Bryan), ritmo normalzinho; forte/devagar
      muda só o volume.
- [ ] Narradorzinho só na partida; menus com TalkBack/VoiceOver.
- [ ] Celular em pé, modo retrato, falado no tutorial.
- [ ] Conta: trocar nome, trocar senha, e-mail de recuperação, esqueci
      minha senha e sair da conta nas Opções da conta.
- [ ] Aviso de cadastrar e-mail de recuperação aparece uma vez só.
- [ ] Palavras curtas e simples nos menus; detalhe longo não volta.
- [ ] Nome público World Goalball Championship 2027; crédito só
      "Foi criado pelo Kauã Mendes".
- [ ] Sem lote de fotos/sons junto sem Kauã mandar; foto só confirmada.
- [ ] Pausa online: Continuar jogando ou Parar jogo atual e voltar
      para a mesa, com confirmação; quem assistia senta e joga desde
      o começo, placar zerado.
- [ ] Teste pelo ouvido de Kauã continua pendente até ele dizer que ouviu:
      versão entregue não é versão testada, não afirmar "corrigido" antes.

- Ritmo calmo: defesa 3,2/3,8/4,5s, pausa entre lances maior, dez segundos só depois que o narrador termina de falar Pode arremessar (offline e online), aviso aos sete e falta aos dez reais.

- Narrador: velocidade da voz com diferença grande (lenta/normal/rápida/muito rápida) e amostra falada ao trocar nas Configurações; fila com prioridade — importante/urgente passa na frente, fala baixa velha é descartada sem travar o jogo (onend avisado), Pode arremessar urgente.

- Dica do técnico sai em outra voz (grave, outra voz pt se houver), prioridade baixa, nunca na voz do narradorzinho.

- Configurações limpas: só o necessário, agrupado em submenus (Volumes, Antes da partida, Jogar mexendo o celular, Baixa visão, Tutorial); limpar a voz dos amigos sempre ligada sem opção para desativar; descrição da foto sempre ligada; proteção da conta e atualização que volta sozinha ligadas sem item nas Configurações.

- Jornalista da carreira: entrevista falada em outra voz na estreia, quartas, semifinal, final e jogo importante do grupo; tres respostas mexem moral/torcida; pular entrevista nunca trava a partida.

- Carreira por posição: escolhe ala esquerda, pivô ou ala direita; defende só a sua área, outro ala e pivô defendem/arremessam nas áreas deles; pedir a bola com toque duplo, botão ou tecla B, companheiro toca na maioria das vezes.

- Carreira pedir a bola falando: microfone ja ligado e ouvindo sem parar so na partida da carreira, falar pedir a bola pede na hora; botao Pedir a bola de reserva; pausa, fim ou sair desliga; voz do narrador nao pede sozinha.

- Artilharia, melhor do campeonato e destaque sub-23 nas competições, na carreira e nos pontos corridos; gol de penalidade não entra na artilharia; sub-23 só quem joga nas competições juvenis do jogo, sem inventar idade.
- Gol do seu time: festa com torcida alta e notas subindo; gol do outro time: murmúrio baixo e notas descendo; narrador fala nome de quem fez o gol e do time.
- Novidades da atualização aparece uma vez só por versão, primeira opção do menu, e some depois de ouvir.

- Carreira temporada do ano inteiro conforme pessoa/time/idade: São Paulo/SESI Paulista + Regional Sudeste 2 + Brasileiro A/B; Capital CETEFE Taça Brasília + Regional Centro-Norte, nunca Paulista nem Nacional; até 17 Paralimpíadas Escolares + Jogos Juvenis, sub-23 Jogos Juvenis; adversário só das listas do jogo, sem inventar grupo/data/time.

- Carreira Brasileiro: time na Série A/B joga o Brasileiro dele; time fora, classificando na semifinal do Regional com os outros 3 semifinalistas já no Brasileiro, pega vaga e joga a Série B na mesma temporada, uma vez só; sub-23 segue nos Jogos Juvenis.

- Vaga Série B corrigida: times fora da A/B disputam entre si depois do Regional e o vencedor joga a Série B; semifinal do Regional com os quatro já da Série A, vaga decidida pela tabela do Regional entre os de fora.

- Câmera do técnico: dica do técnico de IA em voz grave lê placar, diferença, metade e tempo que falta; muda ganhando de muito/um, empatado ou perdendo, começo ou fim; aviso automático só no fim do segundo tempo depois de gol, prioridade baixa, nunca por cima da bola.

- Cenários de classificação (pontos e carreira): o que precisa, para quem torcer, chance estimada falada como estimativa; mata-mata jogo único sem volta.
- Escalação da carreira IA sugere por cansaço/forma/adversário, pessoa aceita ou troca; pausa sugere substituição por placar/tempo e pessoa não sai na troca.
- Boletim da rodada em outra voz (nem narrador, técnico grave nem jornalista agudo): resultados, quem subiu/caiu, próximo jogo; replay no hub.

- Histórico contra amigo: só partida online contra pessoa, bot fora, uma vez por partida; menu principal e online.
- Calendário: marcar hoje/amanhã com hora, aviso falado chegando a hora, apagar tocando no jogo.
- Curiosidade do time: só dado das listas (técnico, elenco, competição), sem inventar título/história, antes da partida offline e online.
- Carreira vida: convocação por desempenho entra no calendário; proposta só clube das listas, aceita/recusa; lesão tratar fora um jogo ou sacrifício com risco; viagem cansa energia, descansar/treinar uma vez por rodada; virar técnico no fim; rivalidade do time que venceu, clima de final no reencontro.
