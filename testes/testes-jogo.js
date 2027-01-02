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
ok('dica tecnico outra voz grave',html.includes('function speakCoach')&&html.includes('voice:"coach"')&&html.includes('u.pitch=isCoach?.62:isJournalist?1.35:1')&&html.includes('coachVoice()'));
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
ok('carreira defende so sua area',html.includes('zone!==match.careerPos&&!match.coachMode')&&html.includes('Ele defende.')&&html.includes('defende só a sua área'));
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
ok('camera novidades e versao',html.includes('câmera do técnico')&&html.includes('SITE_VERSION="2027.01.01-14"'));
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
console.log(fail?`\n${fail} teste(s) falharam. NÃO publique.`:'\nTodos os testes passaram.');
process.exit(fail?1:0);