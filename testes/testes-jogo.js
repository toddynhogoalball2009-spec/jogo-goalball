/* Testes automáticos antes de publicar (pedido de Kauã 31/12/2026).
   Rode: node testes/testes-jogo.js
   Se algum falhar, NÃO publique. Cobre gesto bola lisa/quicada, Play sem
   repetir, narrador, conta e regressões já relatadas. */
const fs=require('fs'),path=require('path');
const html=fs.readFileSync(path.join(__dirname,'..','index.html'),'utf8');
let fail=0;const ok=(n,c)=>{console.log((c?'OK  ':'FALHOU ')+n);if(!c)fail++};
// gesto real extraído do jogo
const m=html.match(/function gestureSlide\(start,dx,dy\)\{[\s\S]*?\n\}/);
ok('gestureSlide existe',!!m);
const gestureSlide=eval('('+m[0].replace('function gestureSlide','function')+')');
const G=(dx,dy,path)=>gestureSlide({x:200,y:400,path:path||[{x:200,y:400},{x:200+dx,y:400+dy}]},dx,dy);
ok('deslize diagonal subindo direita = lisa',G(60,-90).slide===true);
ok('deslize diagonal subindo esquerda = lisa',G(-60,-90).slide===true);
ok('deslize reto = lisa',G(80,0).slide===true);
ok('deslize vertical centro = lisa',G(0,-80).slide===true);
ok('desliza e volta = lisa',G(5,5,[{x:200,y:400},{x:280,y:320},{x:205,y:405}]).slide===true);
ok('toque parado = quicada',G(2,3).slide===false);
ok('toque tremido = quicada',G(10,-8).slide===false);
// regressões
ok('touch-action none na partida',/touch-action:\s*none/.test(html));
ok('narrador não repete Play',html.includes('Pode arremessar: deslize para bola lisa ou toque para bola quicada')&&!html.includes('speak("Play!'));
ok('bola lisa e quicada nomeadas certo',html.includes('"bola lisa"')&&html.includes('"bola quicada"'));
ok('tutorial modo retrato',/modo retrato/.test(html));
ok('Josué Carvajal Miranda',html.includes('Josué Carvajal Miranda')&&!html.includes('Cavajak'));
ok('opções conta completas',['Mudar nome de usuário','Mudar senha','E-mail de recuperação','Esqueci minha senha','Sair da conta'].every(x=>html.includes(x)));
ok('aviso e-mail uma vez',html.includes('recoveryEmailNoticeShown'));
ok('versão pública 2027 falada',html.includes('versão dois mil e vinte e sete'));
ok('sintaxe scripts',(()=>{try{for(const s of html.matchAll(/<script>([\s\S]*?)<\/script>/g))new Function(s[1]);return true}catch(e){console.log(e.message);return false}})());
ok('pausa online parar ou continuar',['Continuar jogando','Parar jogo atual e voltar para a mesa','confirmStopOnlineMatch','stopOnlineMatchToTable'].every(x=>html.includes(x)));
ok('espectador pede e senta ao voltar mesa',html.includes('Pedir para parar o jogo atual e jogar desde o começo')&&html.includes('stopRequest')&&html.includes('joinTable(t,null)'));
ok('parar zera placar e libera companheiro',html.includes('status:"waiting",phase:"wait",scoreHost:0,scoreGuest:0')&&html.includes('st.companion'));
ok('ritmo calmo defesa',html.includes('force===2?3200:force===0?4500:3800'));
ok('dez segundos depois da fala offline e online',(html.match(/onend:armClock/g)||[]).length>=2&&html.includes('setTimeout(arm,7000)')&&html.includes('setTimeout(release,10000)'));
ok('pausa maior entre lances',html.includes('goal?5200:defense?1600:4300'));

ok('velocidade voz diferenca grande',html.includes('rate:.75')&&html.includes('rate:1.45')&&html.includes('rate:1.9')&&html.includes('u.rate=voiceRates[voiceRateIndex].rate'));
ok('amostra falada ao trocar velocidade',html.includes('Assim eu falo nesta velocidade')&&html.includes('matchGate:true,priority:2'));
ok('prioridade fila narrador',html.includes('function pruneSpeechQueue')&&html.includes('function dropSpeechItems')&&html.includes('speechQueue.findIndex(it=>it.priority<priority)'));
ok('pode arremessar urgente offline e online',(html.match(/onend:armClock,priority:3/g)||[]).length===2);
ok('queueSpeak baixa e arbitro importante',html.includes('function queueSpeak(text,priority=0)')&&html.includes('speakReferee')&&html.includes('{priority:2}'));
ok('fila descarta velha sem travar onend',(()=>{let speechQueue=[{text:'velha',priority:0,expires:1,last:true,hooks:{onend:()=>speechQueue.fired=1}},{text:'gol',priority:2,expires:0,last:true}];const m=html.match(/function dropSpeechItems[\s\S]*?\n}\nfunction pruneSpeechQueue\(\)\{[\s\S]*?\n}/);if(!m)return false;eval(m[0]);pruneSpeechQueue();return speechQueue.length===1&&speechQueue[0].text==='gol'&&speechQueue.fired===1})());
ok('dica tecnico outra voz grave',html.includes('function speakCoach')&&html.includes('voice:"coach"')&&html.includes('u.pitch=isCoach?.62:isJournalist?1.35:isBulletin?.85:1')&&html.includes('coachVoice()'));
ok('dica tecnico prioridade baixa',html.includes('speak(text,false,1,{priority:0,voice:"coach"')&&(html.match(/speakCoach\(aiCoachTipText\(\)\)/g)||[]).length===4&&!html.includes('queueSpeak(aiCoachTipText())'));
ok('config limpa sem limpar voz nem itens bobos',!html.includes('Limpar a voz dos amigos no chat')&&!html.includes('Proteção da conta ligada')&&!html.includes('Atualização que volta sozinha ligada')&&html.includes('let cleanVoiceEnabled=true')&&html.includes('let photoDescEnabled=true'));
ok('config agrupada submenus',['function volumesMenu','function beforeMatchMenu','function movementMenu','function lowVisionMenu','function tutorialSettingsMenu','Voltar às Configurações'].every(x=>html.includes(x)));
ok('config mantem necessarias',['Velocidade da voz','Opções da conta','Linguagem simples','Legenda ao vivo da voz','Dicas do técnico de IA','Pausar se o fone cair'].every(x=>html.includes(x)));
ok('jornalista carreira estreia quartas semi final',html.includes('function careerInterviewDue')&&html.includes('"Quartas de final","Semifinal","Final"')&&html.includes('Estreia na carreira'));
ok('jornalista outra voz e pular sem travar',html.includes('function speakJournalist')&&html.includes('voice:"journalist"')&&html.includes('Pular a entrevista e jogar'));
ok('resposta mexe moral e torcida',html.includes('st.moral=Math.max(0,Math.min(100')&&html.includes('st.torcida=Math.max(0,Math.min(100')&&html.includes('moral:50,torcida:50'));
ok('quartas avanca semifinal',html.includes('phase:"Quartas de final"')&&html.includes('Você avançou para as quartas de final'));
ok('carreira escolhe posicao ala pivo',html.includes('function careerChoosePosition')&&html.includes('CAREER_POS_NAMES=["ala esquerda","pivô","ala direita"]')&&html.includes('posicao:(posicao===undefined?2:posicao)'));
ok('carreira antiga pergunta posicao',html.includes('Antes de jogar, escolha sua posição na carreira'));
ok('carreira defende so sua area',html.includes('match.careerBenched||zone!==match.careerPos')&&html.includes('Defesa de ')&&html.includes('defende só a sua área'));
ok('carreira companheiro arremessa area dele',html.includes('function careerCompanionThrow')&&html.includes('match.careerCompanionTurn'));
ok('carreira pedir bola toque duplo botao tecla',html.includes('function careerAskBall')&&html.includes('id="askball"')&&html.includes('careerAskTapAt')&&html.includes('e.key==="b"'));
ok('carreira pedir bola aumenta chance',html.includes('Math.random()<.8')&&html.includes('Ele tocou a bola para você!'));
ok('carreira pedir bola falando ja ligado',html.includes('function startCareerVoice')&&html.includes('rec.continuous=true')&&html.includes('rec.interimResults=true')&&html.includes('if(match.career)startCareerVoice()'));
ok('carreira voz entende frases pedir bola',(()=>{const nv=html.match(/function normVoice[\s\S]*?\n}/)[0];const cv=html.match(/function careerVoiceWantsBall[\s\S]*?\n}/)[0];eval(nv);eval(cv);return careerVoiceWantsBall('pedir a bola')&&careerVoiceWantsBall('pede a bola')&&careerVoiceWantsBall('toca pra mim')&&careerVoiceWantsBall('passa a bola para mim')&&!careerVoiceWantsBall('Você pediu a bola')&&!careerVoiceWantsBall('gol do Brasil')})());
ok('carreira voz nao ouve narrador e desliga pausa fim',html.includes('speechSynthesis.speaking)return')&&html.includes('function stopCareerVoice')&&(html.match(/stopCareerVoice\(\);/g)||[]).length>=4);
ok('carreira botao pedir bola reserva',html.includes('id="askball"')&&html.includes('botão Pedir a bola na tela'));

ok('artilharia melhor sub23 existem',html.includes('function awardsText')&&html.includes('function awardTopScorers')&&html.includes('Destaque sub-23')&&html.includes('Melhor do campeonato'));
ok('sub23 sem inventar idade juvenis',html.includes('baseAthleteSet')&&html.includes('/juvenil/i.test(c.name)'));
ok('artilharia competicoes carreira pontos',html.includes('function compAwardsMenu')&&html.includes('Artilharia e destaques da carreira')&&html.includes('Artilharia e destaques do campeonato')&&html.includes('compAwardsRecord(m)'));
ok('conta gol defesa por pessoa sem penalidade',html.includes('match.awardStats')&&html.includes('goal&&match.tiebreak!=="penalties"')&&html.includes('defEntry.defs++'));
ok('simulados pontos entram artilharia',html.includes('simAwards(a,ga);simAwards(b,gb)'));
ok('gol seu festa outro murmuro grave',html.includes('noise(2.2,.42*crowdVolumeFactor())')&&html.includes('[392,330,262]')&&html.includes('buzz([120,60,120,60,260])'));
ok('narrador gol nome pessoa e time',html.includes('"Gol de "+scorerName+", do "+atkTeam.name+"! "'));
ok('novidades uma vez por versao',html.includes('seenNovidadesVersion')&&html.includes('Novidades da atualização')&&html.includes('store.set("seenNovidadesVersion",SITE_VERSION)'));
ok('premios calculam certo',(()=>{
  const DATA=[{name:'Mundial Juvenil',masc:[{players:['Jovem Um']}],fem:[]},{name:'Brasileiro',masc:[{players:['Velho Bom']}],fem:[]}];
  const window={};
  const code=html.match(/function baseAthleteSet\(\)\{[\s\S]*?\nfunction awardsMenu/)[0].replace(/\nfunction awardsMenu$/,'');
  eval(code);
  const stats={'Velho Bom':{team:'A',goals:5,defs:0,throws:6},'Jovem Um':{team:'B',goals:2,defs:4,throws:3},'Outro':{team:'C',goals:1,defs:9,throws:2}};
  const t=awardsText(stats,'Campeonato Brasileiro Série A 2027');
  return awardTopScorers(stats)[0].name==='Velho Bom'&&awardBest(stats,'Brasileiro',false).name==='Outro'&&awardBest(stats,'Brasileiro',true).name==='Jovem Um'&&t.includes('Artilharia: 1º Velho Bom')&&t.includes('Destaque sub-23: Jovem Um');
})());

ok('temporada ano inteiro SESI Paulista Regional Brasileiro',(()=>{
  const DATA=JSON.parse(html.match(/const DATA=(\[[\s\S]*?\]);/)[1]);
  eval(html.match(/function careerSeasonPlan[\s\S]*?\nfunction careerSeasonFixtures/)[0].replace(/\nfunction careerSeasonFixtures$/,''));
  const labels=careerSeasonPlan('SESI de São Paulo','Masculino','Josemarcio da Silva Sousa','adulto',DATA).map(x=>x.label);
  return labels[0]==='Campeonato Paulista'&&labels.includes('Regional Sudeste 2')&&labels.some(l=>/Brasileiro Série A/.test(l));
})());
ok('Capital Taca Brasilia Centro-Norte sem Paulista Nacional',(()=>{
  const DATA=JSON.parse(html.match(/const DATA=(\[[\s\S]*?\]);/)[1]);
  eval(html.match(/function careerSeasonPlan[\s\S]*?\nfunction careerSeasonFixtures/)[0].replace(/\nfunction careerSeasonFixtures$/,''));
  const plan=careerSeasonPlan('Capital CETEFE do Distrito Federal','Masculino','Kauã Victor Mendes Alves','sub23',DATA);
  const labels=plan.map(x=>x.label);
  return labels[0]==='Taça Brasília'&&labels.includes('Regional Centro-Norte')&&!labels.some(l=>/Paulista|Nacional/.test(l))&&labels.some(l=>/Jogos Juvenis/.test(l));
})());
ok('idade ate17 Escolares sub23 Juvenil adulto nenhum',(()=>{
  const DATA=JSON.parse(html.match(/const DATA=(\[[\s\S]*?\]);/)[1]);
  eval(html.match(/function careerSeasonPlan[\s\S]*?\nfunction careerSeasonFixtures/)[0].replace(/\nfunction careerSeasonFixtures$/,''));
  const a=careerSeasonPlan('Capital CETEFE do Distrito Federal','Masculino','Kauã Victor Mendes Alves','ate17',DATA).map(x=>x.label);
  const b=careerSeasonPlan('Capital CETEFE do Distrito Federal','Masculino','Kauã Victor Mendes Alves','adulto',DATA).map(x=>x.label);
  return a.includes('Paralimpíadas Escolares')&&a.some(l=>/Jogos Juvenis/.test(l))&&!b.some(l=>/Escolares|Juvenis/.test(l));
})());
ok('temporada sem inventar adversario fora das listas',(()=>{
  const DATA=JSON.parse(html.match(/const DATA=(\[[\s\S]*?\]);/)[1]);
  eval(html.match(/function careerSeasonPlan[\s\S]*?\nfunction careerSeasonFixtures/)[0].replace(/\nfunction careerSeasonFixtures$/,''));
  const all=new Set();for(const c of DATA)for(const t of [...c.masc,...c.fem])all.add(t.name);
  const plan=careerSeasonPlan('Capital CETEFE do Distrito Federal','Feminino','Kemilly Vitoria dos Santos Costa','ate17',DATA);
  return plan.length>0&&plan.every(st=>st.opponents.length&&st.opponents.every(o=>all.has(o)));
})());
ok('carreira escolhe idade e temporada hub',html.includes('function careerChooseAge')&&html.includes('Até 17 anos')&&html.includes('Temporada do ano inteiro')&&html.includes('careerSeasonFixtures(plan)'));

ok('fora AB disputam vaga serie B entre si e vencedor joga B',(()=>{
  const DATA=JSON.parse(html.match(/const DATA=(\[[\s\S]*?\]);/)[1]);
  eval(html.match(/function careerSeasonPlan[\s\S]*?\nfunction careerSeasonText/)[0].replace(/\nfunction careerSeasonText$/,''));
  let found=null;
  for(const c of DATA.filter(c=>/Regional/.test(c.name))){
    for(const cat of ['Masculino','Feminino']){
      const teams=cat==='Feminino'?c.fem:c.masc;
      const out=teams.filter(t=>!careerTeamInBrasileiro(t.name,cat,DATA));
      if(out.length>=2){found={team:out[0].name,cat,regional:c.name};break}
    }
    if(found)break;
  }
  if(!found)return false;
  const st={teamName:found.team,category:found.cat,season:[found.regional],
    fixtures:[{opp:'X',compLabel:found.regional,phase:found.regional+' — final',played:true,my:2,oppScore:1}]};
  const msg=careerSerieBVaga(st,st.fixtures[0],false);
  const dispute=st.fixtures.filter(f=>f.compLabel==='Disputa da vaga na Série B');
  if(!msg.includes('disputam entre si')||!dispute.length)return false;
  dispute.forEach(f=>{f.played=true;f.my=3;f.oppScore=1});
  const msg2=careerSerieBVaga(st,dispute[dispute.length-1],false);
  return msg2.includes('pegou a vaga')&&st.fixtures.filter(f=>/Série B/.test(f.compLabel)&&f.compLabel!=='Disputa da vaga na Série B').length===3;
})());
ok('semifinal quatro serie A vaga decide tabela',(()=>{
  const DATA=JSON.parse(html.match(/const DATA=(\[[\s\S]*?\]);/)[1]);
  eval(html.match(/function careerSeasonPlan[\s\S]*?\nfunction careerSeasonText/)[0].replace(/\nfunction careerSeasonText$/,''));
  // Capital e Serie A; Centro-Norte tem outros da A e time de fora
  const st={teamName:'Capital CETEFE do Distrito Federal',category:'Masculino',season:['Regional Centro-Norte'],
    fixtures:[{opp:'X',compLabel:'Regional Centro-Norte',phase:'Regional Centro-Norte — final',played:true,my:2,oppScore:1}]};
  const msg=careerSerieBVaga(st,st.fixtures[0],false);
  return careerTeamInSerieA(st.teamName,st.category,DATA)&&msg.includes('decidida pela tabela');
})());
ok('quem ja esta A ou B nao pega vaga de novo',(()=>{
  const DATA=JSON.parse(html.match(/const DATA=(\[[\s\S]*?\]);/)[1]);
  eval(html.match(/function careerSeasonPlan[\s\S]*?\nfunction careerSeasonText/)[0].replace(/\nfunction careerSeasonText$/,''));
  const st={teamName:'Capital CETEFE do Distrito Federal',category:'Masculino',season:['Regional Centro-Norte'],
    fixtures:[{opp:'X',compLabel:'Regional Centro-Norte',phase:'Regional Centro-Norte — semifinal',played:true,my:3,oppScore:0}]};
  return careerTeamInBrasileiro(st.teamName,st.category,DATA)&&careerSerieBVaga(st,st.fixtures[0],false)==='';
})());
ok('disputa serie B ligada e sub23 juvenil segue',html.includes('careerSerieBVaga(st,f,careerLost)')&&html.includes('Jogos Juvenis da CBDV, sub-23'));

ok('camera tecnico le placar e tempo',html.includes('function coachClockLeftMs')&&html.includes('function coachTimeText')&&html.includes('Câmera do técnico: ')&&html.includes('coachTimeText(msLeft)'));
ok('camera dica muda fim ganhando perdendo empatado',['Último minuto ganhando de um','Último minuto perdendo de um','Último minuto empatado','vantagem é grande','Pressão total'].every(x=>html.includes(x)));
ok('camera aviso automatico so fim depois gol',html.includes('function maybeCoachCameraAlert')&&html.includes('if(goal)maybeCoachCameraAlert()')&&html.includes('coachCameraBand')&&html.includes('match.phase!=="defend"'));
ok('camera novidades e versao',html.includes('Novidades desta atualização')&&/SITE_VERSION="2027\./.test(html));
ok('camera comportamento placar tempo',(()=>{
  let match,onlineMatch=null;
  eval(html.match(/function coachClockLeftMs[\s\S]*?\n}\n\/\* Aviso automatico/)[0].replace(/\n\/\* Aviso automatico$/,''));
  const mk=(my,opp,ms,half)=>({myScore:my,oppScore:opp,half,clockStarted:true,paused:true,clockRemainingMs:ms,aiCoach:{myThrows:[1,1,1],myGoals:[0,0,0],oppThrows:[0,0,0],conceded:[0,0,0],myDefs:[0,0,0],streak:0}});
  match=mk(5,4,45000,2);const a=aiCoachTipText();
  match=mk(4,5,45000,2);const b=aiCoachTipText();
  match=mk(4,4,45000,2);const c=aiCoachTipText();
  match=mk(5,4,300000,1);const d=aiCoachTipText();
  return a.includes('Último minuto ganhando de um')&&a.includes('faltam 45 segundos')&&b.includes('Último minuto perdendo de um')&&c.includes('Último minuto empatado')&&d.includes('primeiro tempo')&&a!==d;
})());

ok('cenarios escalacao boletim existem',html.includes('function leagueScenarioText')&&html.includes('function careerScenarioText')&&html.includes('function careerLineupSuggestion')&&html.includes('function leagueBulletinText')&&html.includes('function speakBulletin'));
ok('boletim outra voz',html.includes('voice:"bulletin"')&&html.includes('isBulletin?.85')&&html.includes('speakBulletin(st.bulletin)'));
ok('cenarios nos hubs',html.includes('scenarioMenu(leagueScenarioText(st),leagueHub)')&&html.includes('scenarioMenu(careerScenarioText(st),careerHub)'));
ok('atleta nao manda tecnico decide capitao sugere',html.includes('Escalação decidida pelo técnico')&&html.includes('Capitão: sugerir estilo ao técnico')&&html.includes('Capitão: sugerir substituição ao técnico')&&html.includes('Comandar o time como técnico'));
ok('substituicao carreira sugestao e voce nao sai',html.includes('Capitão: sugerir substituição ao técnico')&&html.includes('x.i!==match.careerPos'));
ok('cenario pontos calcula e torce',(()=>{
  eval(html.match(/function leagueSorted[\s\S]*?\nfunction leagueTableText/)[0].replace(/\nfunction leagueTableText$/,''));
  eval(html.match(/function leagueUserFixture[\s\S]*?\nfunction leagueSimulateRound/)[0].replace(/\nfunction leagueSimulateRound$/,''));
  eval(html.match(/function scenarioMenu[\s\S]*?\nfunction careerScenarioText/)[0].replace(/\nfunction careerScenarioText$/,'').replace(/function scenarioMenu[\s\S]*?\n}\n/,''));
  const mk=(pts)=>({compName:'Teste',teamName:'Meu',finished:false,champion:'',roundIdx:2,
    rounds:[[],[],[['Meu','Rival'],['Outro','Líder']]],
    table:{'Líder':{p:2,w:2,d:0,l:0,gf:6,ga:2,pts:6},'Meu':{p:2,w:1,d:1,l:0,gf:4,ga:2,pts},
           'Rival':{p:2,w:1,d:0,l:1,gf:3,ga:3,pts:3},'Outro':{p:2,w:0,d:0,l:2,gf:1,ga:7,pts:0}}});
  const a=leagueScenarioText(mk(4));
  const b=leagueScenarioText(mk(1));
  return a.includes('última rodada')&&a.includes('torcer para o Outro ganhar do Líder')&&a.includes('Chance estimada')&&b.includes('não dá mais');
})());
ok('cenario carreira mata-mata e etapa',(()=>{
  const code=html.match(/function careerNext\(st\)[^\n]*\n/)[0]+html.match(/function careerScenarioText[\s\S]*?\nfunction careerRoster/)[0].replace(/\nfunction careerRoster$/,'');
  eval(code);
  const st={athlete:'Eu',teamName:'Capital',moral:50,wins:1,draws:0,losses:0,points:0,
    fixtures:[{opp:'X',phase:'Regional — final',compLabel:'Regional',played:false}]};
  const a=careerScenarioText(st);
  st.fixtures=[{opp:'A',phase:'Regional — fase de grupos',compLabel:'Regional',played:true,my:3,oppScore:1},
               {opp:'B',phase:'Regional — final',compLabel:'Regional',played:false}];
  // final cai no mata-mata; etapa com jogo de grupos restante:
  st.fixtures[1].phase='Regional — fase de grupos';
  const b=careerScenarioText(st);
  return a.includes('jogo único, sem jogo de volta')&&a.includes('penalidades')&&b.includes('um empate já resolve');
})());
ok('escalacao sugere por forma e cansaco',(()=>{
  const DATA=JSON.parse(html.match(/const DATA=(\[[\s\S]*?\]);/)[1]);
  eval(html.match(/function careerFindTeam[\s\S]*?\nfunction careerChooseAthlete/)[0].replace(/\nfunction careerChooseAthlete$/,''));
  eval(html.match(/function careerNext\(st\)[^\n]*\n/)[0]);
  eval(html.match(/function careerSelectionInfo[\s\S]*?\nfunction careerCallUpText/)[0].replace(/\nfunction careerCallUpText$/,''));
  eval(html.match(/function careerRoster[\s\S]*?\nfunction careerLineupText/)[0].replace(/\nfunction careerLineupText$/,''));
  const team=DATA[0].masc.find(t=>t.name.includes('Capital'));
  const st={teamName:team.name,category:'Masculino',compIdx:0,athlete:'Kauã Victor Mendes Alves',posicao:2,
    awardStats:{'Mizael Castro Sousa':{goals:3,defs:2},'Jefferson Costa Gonçalves':{goals:0,defs:0}},
    fatigue:{'Mizael Castro Sousa':0,'Jefferson Costa Gonçalves':4},fixtures:[]};
  const sug=careerLineupSuggestion(st);
  return sug.starters[0]==='Mizael Castro Sousa'&&!sug.starters.includes('Jefferson Costa Gonçalves')&&sug.reason.includes('Em forma');
})());
ok('boletim rodada resultados sobe cai proximo',(()=>{
  eval(html.match(/function leagueSorted[\s\S]*?\nfunction leagueTableText/)[0].replace(/\nfunction leagueTableText$/,''));
  eval(html.match(/function leagueUserFixture[\s\S]*?\nfunction leagueSimulateRound/)[0].replace(/\nfunction leagueSimulateRound$/,''));
  eval(html.match(/function leagueBulletinText[\s\S]*?\nfunction careerBulletinText/)[0].replace(/\nfunction careerBulletinText$/,''));
  const st={compName:'Teste',teamName:'Meu',finished:false,roundIdx:1,rounds:[[],[['Meu','Rival']]],
    lastRoundResults:[{a:'Meu',b:'Outro',ga:4,gb:1},{a:'Líder',b:'Rival',ga:2,gb:2}],
    table:{'Meu':{pts:6,w:2,gf:8,ga:2},'Líder':{pts:4,w:1,gf:5,ga:3},'Rival':{pts:1,w:0,gf:2,ga:6},'Outro':{pts:0,w:0,gf:1,ga:9}}};
  const t=leagueBulletinText(st,['Líder','Meu','Rival','Outro']);
  return t.includes('Boletim da rodada')&&t.includes('Meu 4, Outro 1')&&t.includes('Meu subiu para 1º')&&t.includes('Próximo jogo do seu time: contra Rival');
})());

ok('historico amigo texto vitoria ultimo placar',(()=>{
  eval(html.match(/function friendHistoryText[\s\S]*?\nfunction friendHistoryMenu/)[0].replace(/\nfunction friendHistoryMenu$/,''));
  const t=friendHistoryText({name:'Matheus',matches:3,wins:2,draws:0,losses:1,goalsFor:10,goalsAgainst:7,last:'Capital 4, SESI 2'});
  return t.includes('Contra Matheus: 3 partidas')&&t.includes('2 vitórias suas')&&t.includes('Último jogo: Capital 4, SESI 2');
})());
ok('curiosidade time so dado das listas',(()=>{
  eval(html.match(/function teamCuriosityText[\s\S]*?\nfunction compAwardsMenu/)[0].replace(/\nfunction compAwardsMenu$/,''));
  const t=teamCuriosityText({name:'Capital CETEFE do Distrito Federal',coach:'Gabriel Goulart Siqueira',players:['A','B','C']},'Campeonato Brasileiro Série A 2027');
  return t.startsWith('Curiosidade do Capital')&&(t.includes('Gabriel')||t.includes('elenco')||t.includes('Brasileiro'));
})());
ok('calendario quando hoje amanha',(()=>{
  eval(html.match(/function calendarWhenText[\s\S]*?\nfunction calendarMenu/)[0].replace(/\nfunction calendarMenu$/,''));
  return calendarWhenText(Date.now()).startsWith('hoje')&&calendarWhenText(Date.now()+86400000).startsWith('amanhã');
})());
ok('menus historico calendario novidades',html.includes('Histórico contra amigos')&&html.includes('Calendário da carreira')&&html.includes('Curiosidade do'));

ok('carreira desempenho convocacao propostas',(()=>{
  eval(html.match(/function careerPerformance[\s\S]*?\nfunction careerTravelCost/)[0].replace(/\nfunction careerTravelCost$/,''));
  eval(html.match(/function careerTravelCost[\s\S]*?\nfunction careerCallUpText/)[0].replace(/\nfunction careerCallUpText$/,''));
  const st={athlete:'Eu',wins:4,draws:1,awardStats:{'Eu':{goals:3,defs:2}}};
  return careerPerformance(st)===21&&careerTravelCost({compLabel:'Mundial principal'})>careerTravelCost({compLabel:'Taça Brasília'});
})());
ok('carreira vida menus existem',html.includes('Convocação para a seleção')&&html.includes('Propostas de clubes')&&html.includes('Lesão: tratar ou jogar no sacrifício')&&html.includes('Descansar da viagem')&&html.includes('Virar técnico no fim da carreira')&&html.includes('Rivalidade nasceu'));
ok('novidades gol convocacao microfone',html.includes('lista inteira dos convocados')&&html.includes('microfone de pedir a bola'));

ok('lojinha precos moeda do mais barato ao mais caro',(()=>{
  const items=eval(html.match(/const SHOP_ITEMS=(\[[\s\S]*?\n\]);/)[1]);
  const prices=items.map(i=>i.price);
  const ids=items.map(i=>i.id);
  const need=['oculos','meiao','tornozeleira','manguito','coquilha','luva','caneleira','cotoveleira','joelheira','camisa','calca','protetor-quadril','peiteira','tenis-quadra','protetor-cabeca','oculos-personalizado'];
  return prices.every((p,i)=>i===0||p>prices[i-1])&&need.every(id=>ids.includes(id))&&items[0].price===0&&items[items.length-1].id==='oculos-personalizado';
})());
ok('lojinha ordena menu e sem dinheiro de verdade',html.includes('[...SHOP_ITEMS].sort((a,b)=>a.price-b.price)')&&html.includes('do mais barato ao mais caro')&&html.includes('sem dinheiro de verdade'));

ok('gol so nome do time todos lugares',html.includes('text="Gol do "+atkTeam.name+"! "')&&html.includes('text="Gol do "+scoring+"! "')&&!html.includes('"Gol seu')&&!html.includes('"Gol do adversário')&&!html.includes('Não foi gol seu'));
ok('convocacao base so convocados lista inteira',(()=>{
  const data=eval(html.match(/const DATA=(\[[\s\S]*?\]);\n/)[1]);
  const src=html.match(/function careerSelectionInfo[\s\S]*?\nfunction careerCallUpText/)[0].replace(/\nfunction careerCallUpText$/,'');
  eval('const DATA=data;'+src);
  const st={athlete:'Atleta Teste',category:'Masculino',idadeFaixa:'sub23'};
  const info=careerSelectionInfo(st,data);
  const principal=data.find(c=>c.name==='Mundial principal').masc.find(t=>t.name==='Brasil Principal').players;
  return info.base&&info.squad.length===6&&info.squad.includes('Atleta Teste')&&info.squad.slice(1).every(n=>!principal.includes(n))&&careerSelectionSquadText(st).includes(info.squad.join(', '))&&careerSelectionSquadText(st).includes('ninguém tem mais de vinte e três anos');
})());
ok('convocacao partida selecao nao clube',html.includes('const myTeam=selectionMatch?careerSelectionTeam(st,next)')&&html.includes('pendingCareerLineup=careerLineupSuggestion(st).starters')&&html.includes('fase de treinamento e competição oficial'));
ok('microfone nao religa toda hora',html.includes('careerVoiceRestartDelay=4000')&&html.includes('Math.min(20000,careerVoiceRestartDelay*2)')&&!html.includes('setTimeout(startCareerVoice,700)'));

ok('tecnico mantem comando substituicao',html.includes('match.coachMode')&&html.includes('Fazer substituição'));
ok('tecnico substitui atleta mal banco so jogo',html.includes('careerCoachMaybeBenchAthlete')&&html.includes('fica no banco só neste jogo')&&html.includes('match.careerBenched=true'));
console.log(fail?`\n${fail} teste(s) falharam. NÃO publique.`:'\nTodos os testes passaram.');
process.exit(fail?1:0);
