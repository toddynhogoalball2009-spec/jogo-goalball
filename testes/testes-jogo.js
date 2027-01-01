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
ok('dez segundos depois da fala offline e online',(html.match(/onend:armClock/g)||[]).length===2&&html.includes('setTimeout(arm,7000)')&&html.includes('},10000);'));
ok('pausa maior entre lances',html.includes('goal?5200:defense?1600:4300'));
console.log(fail?`\n${fail} teste(s) falharam. NÃO publique.`:'\nTodos os testes passaram.');
process.exit(fail?1:0);
