package br.kaua.goalball;

import android.app.Activity;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.content.SharedPreferences;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.provider.Settings;
import android.content.ClipData;
import android.content.pm.PackageInfo;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.webkit.WebView;
import android.webkit.WebChromeClient;
import android.webkit.PermissionRequest;
import android.webkit.JavascriptInterface;
import android.webkit.WebViewClient;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.EditText;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.ImageView;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.accessibility.AccessibilityManager;
import android.view.accessibility.AccessibilityEvent;
import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Queue;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import java.util.Random;

public class MainActivity extends Activity implements TextToSpeech.OnInitListener {
    // Vozes reais de árbitro: só entram arquivos identificados e autorizados
    // (CBDV/Goalball BR), cortados limpos, em res/raw com estes nomes.
    // Sem o arquivo no APK, o comando cai automaticamente na voz atual do
    // árbitro (TTS mais grave e um pouquinho mais baixo), sem travar o jogo.
    static class VoiceBank {
        static final String REFEREE_QUIET_PLEASE = "referee_quiet_please";
        static final String REFEREE_PLAY = "referee_play";
        // Corte real da CBDV aprovado por Kauã em 15/12/2026: "Quiet please",
        // apito e "Play" juntinhos, com a música removida o máximo possível.
        static final String REFEREE_QUIET_APITO_PLAY = "referee_quiet_apito_play_cbdv";
        static final String REFEREE_SUBSTITUTION = "referee_substitution";
        // Cortes reais aprovados por Kauã para entrar quando a escuta da
        // quadra secundária das Américas 2025 identificar trechos limpos:
        // time out, equipment check e technical. Sem o arquivo em res/raw,
        // cada comando cai na voz atual do árbitro, sem travar o jogo.
        static final String REFEREE_TIME_OUT = "referee_time_out";
        static final String REFEREE_EQUIPMENT_CHECK = "referee_equipment_check";
        static final String REFEREE_TECHNICAL = "referee_technical";
        static final String REFEREE_TIME = "referee_time";
        static final String[] REFEREE_FILES = {REFEREE_QUIET_PLEASE+".mp3",REFEREE_PLAY+".mp3",REFEREE_SUBSTITUTION+".mp3",REFEREE_TIME_OUT+".mp3",REFEREE_EQUIPMENT_CHECK+".mp3",REFEREE_TECHNICAL+".mp3",REFEREE_TIME+".mp3"};
    }

    enum State { MENU_MAIN, MENU_PLAYER, MENU_NAME_LETTERS, MENU_CATEGORY, MENU_MODE, MENU_COMPETITION, MENU_TEAM, MENU_PERSON, MENU_SCENARIO, MENU_OPPONENT, INTRO, PRACTICE_ATTACK, PRACTICE_DEFENSE, ATTACK, DEFENSE_WAIT, BUSY, PAUSED, FINISHED, ONLINE_MENU, ONLINE_AUTH_CHOICE, ONLINE_TEXT, ONLINE_COMPETITION, ONLINE_TEAM, ONLINE_PERSON, ONLINE_TABLE_NAME, ONLINE_TABLE_VISIBILITY, ONLINE_LIST, ONLINE_PLAYERS, ONLINE_WAIT, ONLINE_MATCH, ONLINE_INVITE, ONLINE_FRIEND_REQUEST, KEYBOARD_CHOICE, TEXT_ENTRY_NORMAL, ONLINE_BOT_CATEGORY, ONLINE_BOT_THEME, ONLINE_BOT_MODE, ONLINE_BOT_LIST, ONLINE_CATEGORY, ONLINE_FRIENDS, ONLINE_PROFILE, ONLINE_MESSAGES, ONLINE_CHAT, ONLINE_BOT_LEVEL, ONLINE_RANKING, MENU_SETTINGS, MENU_ABOUT, UPDATE_AVAILABLE, UPDATE_DOWNLOADING, UPDATE_ERROR, UPDATE_READY, UPDATE_INSTALLING, TALKBACK_SUSPEND, TALKBACK_RESUME }
    enum Speaker { NARRATOR, COMMENTATOR, REFEREE, COACH, PLAYER }

    static class Player {
        String name; int number; String position;
        // Foto por jogador (v21): só foto real identificada em fonte oficial
        // (CBDV/CPB) com crédito, ou foto enviada por Kauã/Goalball BR.
        // Sem foto autorizada fica vazio e a tela mostra imagem padrão sem pessoa.
        String photoUrl=""; String photoCredit=""; String photoSource="";
        Player(String name,int number,String position){this.name=name;this.number=number;this.position=position;
            String[] ph=identifiedPhoto(name);
            if(ph!=null){ photoUrl=ph[0]; photoCredit=ph[1]; photoSource=ph[2]; }
        }
        String display(){ return "número "+number+", "+name+", "+position; }
        boolean hasPhoto(){ return photoUrl!=null&&!photoUrl.isEmpty(); }
        // Fotos de ação da CBDV com nomes identificados na legenda/descrição.
        // A foto mostra a pessoa com companheiros; nunca atribuir a quem não está na legenda.
        static String[] identifiedPhoto(String name){
            String n=name==null?"":name.toLowerCase(java.util.Locale.ROOT);
            // Legenda CBDV 27/10/2026: Bryan à direita, Vitinho (Victor Hugo) à esquerda.
            // Kauã confirmou em 2026-12-14: Brian (SESI-SP) e Bryan (seleção de base/INSEP/CIDEP)
            // são a mesma pessoa, só grafia diferente nas listas; a mesma foto vale para os dois
            // elencos, sem duplicar a contagem de foto. Correção guardada para o próximo lote,
            // sem publicar atualização ainda (nome público versão 2027).
            if(n.contains("bryan robert rosa")||n.contains("brian robert rosa")||n.contains("victor hugo da costa"))
                return new String[]{"https://www.cbdv.org.br/goalball-mas_braxcol_cc_66-1-1.jpg/@@images/e87b5c92-3736-4945-ab8f-f946f5f17fcb.jpeg",
                    "Foto de ação com Bryan e Vitinho identificados na legenda. Fonte: CBDV.",
                    "https://www.cbdv.org.br/cbdv-convoca-atletas-para-o-mundial-de-jovens-da-ibsa"};
            // Legenda CBDV 30/11/2026: Kemilly Silva, Carolina Senna e Amanda Beatriz. Crédito: Sofia Brito/CBDV.
            if(n.contains("kemilly")||n.contains("carolina senna")||n.contains("amanda beatriz saturnino"))
                return new String[]{"https://www.cbdv.org.br/177a0057.jpg/@@images/2ccecaef-dd2a-4568-9c32-7b49697ae1d7.jpeg",
                    "Foto de ação com Kemilly, Carolina Senna e Amanda Beatriz identificadas na legenda. Crédito: Sofia Brito/CBDV.",
                    "https://www.cbdv.org.br/brasil-abre-mundial-de-jovens-com-duas-vitorias"};
            // Busca ampliada v22: só legenda/descrição identificando nome, com crédito e fonte.
            // CBDV 09/12/2026: descrição identifica Emerson Ernesto (camisa 7). Crédito: Brenda Mendes/CBDV.
            if(n.contains("emerson ernesto"))
                return new String[]{"https://www.cbdv.org.br/55345377834_c333ed5317_o.jpg/@@images/e55cacb8-25f6-4608-b0bc-9a94f02e3c40.jpeg",
                    "Foto de Emerson Ernesto identificado na descrição. Crédito: Brenda Mendes/CBDV.",
                    "https://www.cbdv.org.br/brenda-freitas-e-eleita-melhor-atleta-feminina-do-brasil-no-premio-brasil-paralimpico-2026"};
            // Olimpíada Todo Dia 14/06/2026: legenda identifica Leomon Moreno. Foto: Brenda Mendes/CPB.
            if(n.contains("leomon"))
                return new String[]{"https://www.olimpiadatododia.com.br/wp-content/uploads/2026/06/goalball-Leomon-Moreno-BRA-em-defesa-no-Mundial-de-Goalball-2026-na-China-Foto-Brenda-MendesCPB-.png",
                    "Foto de Leomon Moreno identificado na legenda. Foto: Brenda Mendes/CPB, via Olimpíada Todo Dia.",
                    "https://www.olimpiadatododia.com.br/goalball/748794-brasil-perde-china-bronze-mundial-goalball/"};
            // Prefeitura de São José dos Campos 20/05/2026: legenda identifica Emerson, Paulo Saturnino e André Dantas. Foto: Divulgação.
            if(n.contains("paulo rubens")||n.contains("andré claudio")||n.contains("andre claudio"))
                return new String[]{"https://www.sjc.sp.gov.br/media/wdxjftfo/sjiag1.jpeg?rmode=max&width=500",
                    "Foto com Emerson Ernesto, Paulo Saturnino e André Dantas identificados na legenda. Foto: Divulgação/Prefeitura de São José dos Campos.",
                    "https://www.sjc.sp.gov.br/noticias/2026/maio/20/sao-jose-tem-8-convocados-para-o-mundial-de-goaball/"};
            // Prefeitura de São José dos Campos 20/05/2026: legenda identifica Jéssica, Larissa, Moniza e Victoria. Foto: Divulgação.
            if(n.contains("jéssica gomes vitorino")||n.contains("jessica gomes vitorino")||n.contains("larissa santos de")||n.contains("moniza aparecida")||n.contains("victoria amorim"))
                return new String[]{"https://www.sjc.sp.gov.br/media/caogqbb5/sjiag2.jpeg?rmode=max&width=500",
                    "Foto com Jéssica Vitorino, Larissa Santos, Moniza Lima e Victoria Amorim identificadas na legenda. Foto: Divulgação/Prefeitura de São José dos Campos.",
                    "https://www.sjc.sp.gov.br/noticias/2026/maio/20/sao-jose-tem-8-convocados-para-o-mundial-de-goaball/"};
            // SESI-SP 16/05/2025: legenda identifica Ana Gabriely, Moniza, Danielle, Ana Beatriz e Geovana. Foto: Karim Kahn/SESI-SP.
            if(n.contains("ana gabriely")||n.contains("danielle vil")||n.contains("ana beatriz de lima")||n.contains("geovana clara"))
                return new String[]{"https://cronos-media.sesisenaisp.org.br/api/media/1-0/files?img=img_10_250516_25665a10-3071-4886-a955-0208df6293be_o.jpg&tipo=s",
                    "Foto da equipe feminina do SESI-SP com Ana Gabriely, Moniza, Danielle, Ana Beatriz e Geovana identificadas na legenda. Foto: Karim Kahn/SESI-SP.",
                    "https://www.sesisp.org.br/esporte/noticia/atletas-do-sesi-mogi-das-cruzes-disputarao-o-mundial-de-clubes-de-goalball-na-finlandia"};
            // SESI-SP 16/05/2025: legenda identifica Josemarcio, Elysson, Marcos Vinícius, Marco Antonio, Marcelino e Cristiano. Foto: Divulgação/SESI-SP.
            if(n.contains("josemarcio")||n.contains("elysson")||n.contains("marcos vinicius ramos")||n.contains("marco antônio de almeida")||n.contains("marco antonio de almeida"))
                return new String[]{"https://cronos-media.sesisenaisp.org.br/api/media/1-0/files?img=img_10_250516_48d80e31-56af-44df-a7ef-839c554003d8_o.jpeg&tipo=s",
                    "Foto da equipe masculina do SESI-SP com Josemarcio, Elysson, Marcos Vinícius e Marco Antonio identificados na legenda. Foto: Divulgação/SESI-SP.",
                    "https://www.sesisp.org.br/esporte/noticia/atletas-do-sesi-mogi-das-cruzes-disputarao-o-mundial-de-clubes-de-goalball-na-finlandia"};
            // Busca adicional v24 (dica de Kauã: YouTube/TV Camisa 10, camisa e jornais): só legenda identificando nome.
            // CBDV 21/07/2026: legenda identifica Sophia dos Santos (SESI). Crédito: Su Zeurgo/CBDV.
            if(n.contains("sophia braz dos santos"))
                return new String[]{"https://www.cbdv.org.br/ga8a1337-jpgss.jpg/@@images/a98c26e0-d0fe-4206-a9e6-27afa4d94819.jpeg",
                    "Foto de Sophia dos Santos identificada na legenda. Crédito: Su Zeurgo/CBDV.",
                    "https://www.cbdv.org.br/novas-geracoes-do-goalball-ganham-espaco-no-regional-sudeste-2"};
            // CBDV 01/12/2026: legenda identifica Gabriela (camisa 4) e Amanda (camisa 3) no Mundial de Jovens;
            // Gabriela Oliveira do texto = Gabriela Cristina Araújo Bibiano Oliveira, única Gabriela da seleção de base. Crédito: Sofia Brito/CBDV.
            if(n.contains("gabriela cristina"))
                return new String[]{"https://www.cbdv.org.br/177a0009.jpg/@@images/54beec81-0cae-47a8-8dac-73f28c09689a.jpeg",
                    "Foto com Gabriela, camisa 4, e Amanda, camisa 3, identificadas na legenda. Crédito: Sofia Brito/CBDV.",
                    "https://www.cbdv.org.br/brasil-goleia-a-suecia-garante-vaga-nas-quartas-de-final-e-meninas-vencem-dois-jogos"};
            // CBDV 26/11/2025: legenda identifica Tamiris (camisa 10 do futebol de cegas, atleta de goalball do IRM). Foto: Renan Cacioli/CBDV.
            if(n.contains("tamiris silva souza"))
                return new String[]{"https://www.cbdv.org.br/imprensa/noticias/54841100945_4283ea4b60_k.jpg/@@images/e35dc0ed-cf3a-41d5-b21a-4b858c0726f5.jpeg",
                    "Foto de Tamiris Souza, camisa 10, identificada na legenda. Foto: Renan Cacioli/CBDV.",
                    "https://www.cbdv.org.br/imprensa/noticias/craque-do-futebol-de-cegas-se-destaca-na-serie-b-do-brasileiro-de-goalball"};
            // CBDV 20/07/2022: legenda identifica o pivô Alesson Pinheiro dos Santos de Jesus. Fonte: CBDV.
            if(n.contains("alesson pinheiro"))
                return new String[]{"https://www.cbdv.org.br/imagens/52088542591_adf94db8bf_k.jpg/@@images/ea8fca50-68a9-48fe-aa5a-fb38d1df24a1.jpeg",
                    "Foto do pivô Alesson identificado na legenda. Fonte: CBDV.",
                    "https://www.cbdv.org.br/imprensa/noticias/grand-prix-de-futebol-de-cegos-puxa-listas-de-convocacoes-da-selecao-brasileira"};
            // Busca ainda mais ampla v27 (dica de Kauã: YouTube, CBDV, Instagram da CBDV e perfis públicos):
            // só legenda/descrição/perfil oficial identificando nome. Instagram/YouTube sem identificação
            // estável não entrou; foto de perfil pública só com nome claro e URL estável.
            // CBDV 12/04/2025: descrição e legenda identificam Sharlley.
            if(n.contains("sharlley"))
                return new String[]{"https://www.cbdv.org.br/imprensa/noticias/54446862381_886ff21249_k.jpg/@@images/48f32535-51b8-4bde-9db5-ed2f2125c017.jpeg",
                    "Foto de Sharlley identificado na descrição e na legenda. Fonte: CBDV.",
                    "https://www.cbdv.org.br/imprensa/noticias/assobecer-e-apace-faturam-titulos-do-regional-nordeste-de-goalball"};
            // CBDV 12/04/2025: descrição identifica Mariela no centro com troféu de Artilheira.
            if(n.contains("mariela"))
                return new String[]{"https://www.cbdv.org.br/imprensa/noticias/54447293569_5d65e475c5_k.jpg/@@images/3d8c3acb-e4c9-40ab-9b35-5ddbc72426ea.jpeg",
                    "Foto com Mariela identificada na descrição, segurando o troféu de Artilheira. Fonte: CBDV.",
                    "https://www.cbdv.org.br/imprensa/noticias/assobecer-e-apace-faturam-titulos-do-regional-nordeste-de-goalball"};
            // CBDV 27/02/2025: legenda identifica Alex Melo em treino da Seleção.
            if(n.contains("alex melo")||n.contains("alex de melo"))
                return new String[]{"https://www.cbdv.org.br/imprensa/noticias/54352650634_ec0b18f29b_k.jpg/@@images/d265aad1-d32b-4ae3-8424-f8e79c4f4e8f.jpeg",
                    "Foto de Alex Melo identificado na legenda, em treino da Seleção. Fonte: CBDV.",
                    "https://www.cbdv.org.br/imprensa/noticias/selecao-brasileira-masculina-de-goalball-e-convocada-para-torneio-na-alemanha"};
            // CBDV 21/06/2023: legenda identifica Leomon, Paulinho e Pedrinho (Pedro Lucas dos Santos, do elenco do Santos na matéria).
            if(n.contains("pedro lucas dos santos"))
                return new String[]{"https://www.cbdv.org.br/imagens/52395109086_fe1e31e633_k.jpg/@@images/89416311-6281-4519-a481-817d2da07694.jpeg",
                    "Foto com Leomon, Paulinho e Pedrinho identificados na legenda. Fonte: CBDV.",
                    "https://www.cbdv.org.br/sesi-e-santos-colocam-forca-a-prova-no-regional-sudeste-2-de-goalball"};
            // CBDV 17/07/2022: legenda identifica Mizael recebendo troféu de Artilheiro.
            if(n.contains("mizael castro"))
                return new String[]{"https://www.cbdv.org.br/imagens/177a9868.jpg/@@images/f5406017-ca49-473d-a816-622acfff2586.jpeg",
                    "Foto de Mizael identificado na legenda, recebendo o troféu de Artilheiro. Fonte: CBDV.",
                    "https://www.cbdv.org.br/icemat-ganha-seu-primeiro-regional-e-amc-amplia-dominio-no-feminino"};
            // CBDV, página oficial da Seleção Brasileira masculina: card de Denis Henrique de Oliveira.
            if(n.contains("denis henrique"))
                return new String[]{"https://www.cbdv.org.br/denis-card.png/@@images/cc92ba75-09d7-4da4-a00d-901c7c2f8917.png",
                    "Foto de Denis Henrique de Oliveira na página oficial da Seleção Brasileira masculina. Fonte: CBDV.",
                    "https://www.cbdv.org.br/modalidades/goalball/selecao-brasileira-masculina"};
            // CBDV 14/07/2025: legenda lista na ordem Danielle, Larissa, Romário, Moniza, Son, Dantas, Jéssica, Parazinho, Kátia, Leomon, Emerson e Gaby.
            if(n.contains("katia aparecida")||n.contains("kátia aparecida"))
                return new String[]{"https://www.cbdv.org.br/imprensa/noticias/2c8edabb-4265-4fee-ab95-8f44d2e5f3f1.jpeg/@@images/c94060e1-3d99-465e-b113-f31ece7ad1db.jpeg",
                    "Foto de grupo com Kátia identificada na legenda, na ordem dos atletas. Fonte: CBDV.",
                    "https://www.cbdv.org.br/imprensa/noticias/selecoes-de-goalball-do-brasil-sao-convocadas-para-o-campeonato-das-americas"};
            // Instagram público (busca ampla 14/12/2026): foto de perfil pública do próprio atleta,
            // copiada para assets/photos para não depender de URL expirável. Crédito/fonte: perfil público.
            if(n.equals("kauã victor mendes alves")) return new String[]{"asset:photos/kaua-victor-mendes-alves.jpg","Foto de perfil pública de Kauã Victor Mendes Alves no Instagram @kauagoalball. Fonte: perfil público do atleta.","https://www.instagram.com/kauagoalball/"};
            if(n.equals("ivanilton idalino da silva")) return new String[]{"asset:photos/ivanilton-idalino-da-silva.jpg","Foto de perfil pública de Ivanilton Idalino da Silva no Instagram @tons1lv4. Fonte: perfil público do atleta.","https://www.instagram.com/tons1lv4/"};
            if(n.equals("giorgiana de pinho lima dantas")) return new String[]{"asset:photos/giorgiana-de-pinho-lima-dantas.jpg","Foto de perfil pública de Giorgiana de Pinho Lima Dantas no Instagram @giorgianagilberto. Fonte: perfil público do atleta.","https://www.instagram.com/giorgianagilberto/"};
            if(n.equals("angeliane krislene do nascimento batista")) return new String[]{"asset:photos/angeliane-krislene-do-nascimento-batista.jpg","Foto de perfil pública de Angeliane Krislene do Nascimento Batista no Instagram @angeliane_nascimento. Fonte: perfil público do atleta.","https://www.instagram.com/angeliane_nascimento/"};
            if(n.equals("zaine de frança mariano")) return new String[]{"asset:photos/zaine-de-franca-mariano.jpg","Foto de perfil pública de Zaine de França Mariano no Instagram @zaine_mariano. Fonte: perfil público do atleta.","https://www.instagram.com/zaine_mariano/"};
            if(n.equals("milena alice nogueira moreno")) return new String[]{"asset:photos/milena-alice-nogueira-moreno.jpg","Foto de perfil pública de Milena Alice Nogueira Moreno no Instagram @milenaalicemoreno. Fonte: perfil público do atleta.","https://www.instagram.com/milenaalicemoreno/"};
            if(n.equals("rafael tavares de morais")) return new String[]{"asset:photos/rafael-tavares-de-morais.jpg","Foto de perfil pública de Rafael Tavares de Morais no Instagram @rftavares320. Fonte: perfil público do atleta.","https://www.instagram.com/rftavares320/"};
            if(n.equals("jessica dos santos martins")) return new String[]{"asset:photos/jessica-dos-santos-martins.jpg","Foto de perfil pública de Jessica dos Santos Martins no Instagram @jessica.martins.97. Fonte: perfil público do atleta.","https://www.instagram.com/jessica.martins.97/"};
            if(n.equals("claudia paula gonçalves de amorim oliveira")) return new String[]{"asset:photos/claudia-paula-goncalves-de-amorim-oliveira.jpg","Foto de perfil pública de Claudia Paula Gonçalves de Amorim Oliveira no Instagram @claudia_paula_amoriim. Fonte: perfil público do atleta.","https://www.instagram.com/claudia_paula_amoriim/"};
            if(n.equals("gabrielle angelica rodrigues borghi")) return new String[]{"asset:photos/gabrielle-angelica-rodrigues-borghi.jpg","Foto de perfil pública de Gabrielle Angelica Rodrigues Borghi no Instagram @gabrielleborghi. Fonte: perfil público do atleta.","https://www.instagram.com/gabrielleborghi/"};
            if(n.equals("leandra dias cordeiro")) return new String[]{"asset:photos/leandra-dias-cordeiro.jpg","Foto de perfil pública de Leandra Dias Cordeiro no Instagram @leandra_atleta. Fonte: perfil público do atleta.","https://www.instagram.com/leandra_atleta/"};
            if(n.equals("rieko takahashi")) return new String[]{"asset:photos/rieko-takahashi.jpg","Foto de perfil pública de Rieko Takahashi no Instagram @rieko_goalball. Fonte: perfil público do atleta.","https://www.instagram.com/rieko_goalball/"};
            if(n.equals("ester nadiesca giuliani")) return new String[]{"asset:photos/ester-nadiesca-giuliani.jpg","Foto de perfil pública de Ester Nadiesca Giuliani no Instagram @esteratleta07. Fonte: perfil público do atleta.","https://www.instagram.com/esteratleta07/"};
            if(n.equals("camila bargas gueiros granja")) return new String[]{"asset:photos/camila-bargas-gueiros-granja.jpg","Foto de perfil pública de Camila Bargas Gueiros Granja no Instagram @atleta_camila. Fonte: perfil público do atleta.","https://www.instagram.com/atleta_camila/"};
            if(n.equals("daiane mendes rodrigues")) return new String[]{"asset:photos/daiane-mendes-rodrigues.jpg","Foto de perfil pública de Daiane Mendes Rodrigues no Instagram @dai.atleta. Fonte: perfil público do atleta.","https://www.instagram.com/dai.atleta/"};
            if(n.equals("camila dos santos theodoro")) return new String[]{"asset:photos/camila-dos-santos-theodoro.jpg","Foto de perfil pública de Camila dos Santos Theodoro no Instagram @ca_theoddoro. Fonte: perfil público do atleta.","https://www.instagram.com/ca_theoddoro/"};
            if(n.equals("nicole ochavano lopez")) return new String[]{"asset:photos/nicole-ochavano-lopez.jpg","Foto de perfil pública de Nicole Ochavano Lopez no Instagram @nicole.lopez_19. Fonte: perfil público do atleta.","https://www.instagram.com/nicole.lopez_19/"};
            if(n.equals("barbara silva laudino moreira")) return new String[]{"asset:photos/barbara-silva-laudino-moreira.jpg","Foto de perfil pública de Barbara Silva Laudino Moreira no Instagram @barbara_goalball. Fonte: perfil público do atleta.","https://www.instagram.com/barbara_goalball/"};
            if(n.equals("paolla victoria neves martins")) return new String[]{"asset:photos/paolla-victoria-neves-martins.jpg","Foto de perfil pública de Paolla Victoria Neves Martins no Instagram @paollaneves12. Fonte: perfil público do atleta.","https://www.instagram.com/paollaneves12/"};
            if(n.equals("debora camila de oliveira")) return new String[]{"asset:photos/debora-camila-de-oliveira.jpg","Foto de perfil pública de Debora Camila de Oliveira no Instagram @debora.camila35. Fonte: perfil público do atleta.","https://www.instagram.com/debora.camila35/"};
            if(n.equals("stefane pereira da costa")) return new String[]{"asset:photos/stefane-pereira-da-costa.jpg","Foto de perfil pública de Stefane Pereira da Costa no Instagram @stefane_costx. Fonte: perfil público do atleta.","https://www.instagram.com/stefane_costx/"};
            if(n.equals("samela christina christo pereira")) return new String[]{"asset:photos/samela-christina-christo-pereira.jpg","Foto de perfil pública de Samela Christina Christo Pereira no Instagram @samelachristo. Fonte: perfil público do atleta.","https://www.instagram.com/samelachristo/"};
            if(n.equals("eusilane lopes soares")) return new String[]{"asset:photos/eusilane-lopes-soares.jpg","Foto de perfil pública de Eusilane Lopes Soares no Instagram @zih_lopes19. Fonte: perfil público do atleta.","https://www.instagram.com/zih_lopes19/"};
            if(n.equals("maélia gomes de souza")) return new String[]{"asset:photos/maelia-gomes-de-souza.jpg","Foto de perfil pública de Maélia Gomes de Souza no Instagram @maelia_souza_compositora_. Fonte: perfil público do atleta.","https://www.instagram.com/maelia_souza_compositora_/"};
            if(n.equals("joyce wilca neves da silva")) return new String[]{"asset:photos/joyce-wilca-neves-da-silva.jpg","Foto de perfil pública de Joyce Wilca Neves da Silva no Instagram @joycewilca. Fonte: perfil público do atleta.","https://www.instagram.com/joycewilca/"};
            if(n.equals("jefferson inacio vasconcelos")) return new String[]{"asset:photos/jefferson-inacio-vasconcelos.jpg","Foto de perfil pública de Jefferson Inacio Vasconcelos no Instagram @jefferson_vasconselos. Fonte: perfil público do atleta.","https://www.instagram.com/jefferson_vasconselos/"};
            if(n.equals("edu charles ramos faustino")) return new String[]{"asset:photos/edu-charles-ramos-faustino.jpg","Foto de perfil pública de Edu Charles Ramos Faustino no Instagram @educharlesramosfaustino. Fonte: perfil público do atleta.","https://www.instagram.com/educharlesramosfaustino/"};
            if(n.equals("fernando brito narciso")) return new String[]{"asset:photos/fernando-brito-narciso.jpg","Foto de perfil pública de Fernando Brito Narciso no Instagram @_fernandonarciso. Fonte: perfil público do atleta.","https://www.instagram.com/_fernandonarciso/"};
            if(n.equals("gabriel manhães dos santos")) return new String[]{"asset:photos/gabriel-manhaes-dos-santos.jpg","Foto de perfil pública de Gabriel Manhães dos Santos no Instagram @gabriel__manhaes_. Fonte: perfil público do atleta.","https://www.instagram.com/gabriel__manhaes_/"};
            if(n.equals("wallef philipe dos santos de almeida")) return new String[]{"asset:photos/wallef-philipe-dos-santos-de-almeida.jpg","Foto de perfil pública de Wallef Philipe dos Santos de Almeida no Instagram @wallefphilipe. Fonte: perfil público do atleta.","https://www.instagram.com/wallefphilipe/"};
            if(n.equals("edson ribeiro junior")) return new String[]{"asset:photos/edson-ribeiro-junior.jpg","Foto de perfil pública de Edson Ribeiro Junior no Instagram @atleta_edson. Fonte: perfil público do atleta.","https://www.instagram.com/atleta_edson/"};
            if(n.equals("rafael chimicoviati")) return new String[]{"asset:photos/rafael-chimicoviati.jpg","Foto de perfil pública de Rafael Chimicoviati no Instagram @rafarl.chimicoviati. Fonte: perfil público do atleta.","https://www.instagram.com/rafarl.chimicoviati/"};
            if(n.equals("vinicius gomes de freitas")) return new String[]{"asset:photos/vinicius-gomes-de-freitas.jpg","Foto de perfil pública de Vinicius Gomes de Freitas no Instagram @viniciusgomesdfreitas. Fonte: perfil público do atleta.","https://www.instagram.com/viniciusgomesdfreitas/"};
            if(n.equals("glailton winckler da silva")) return new String[]{"asset:photos/glailton-winckler-da-silva.jpg","Foto de perfil pública de Glailton Winckler da Silva no Instagram @glailtonwinckler. Fonte: perfil público do atleta.","https://www.instagram.com/glailtonwinckler/"};
            if(n.equals("douglas andré martins")) return new String[]{"asset:photos/douglas-andre-martins.jpg","Foto de perfil pública de Douglas André Martins no Instagram @douglasandremartins. Fonte: perfil público do atleta.","https://www.instagram.com/douglasandremartins/"};
            if(n.equals("pablo barretti")) return new String[]{"asset:photos/pablo-barretti.jpg","Foto de perfil pública de Pablo Barretti no Instagram @barrettipablo. Fonte: perfil público do atleta.","https://www.instagram.com/barrettipablo/"};
            if(n.equals("mauro sebastian ortiz")) return new String[]{"asset:photos/mauro-sebastian-ortiz.jpg","Foto de perfil pública de Mauro Sebastian Ortiz no Instagram @mauroortiz604. Fonte: perfil público do atleta.","https://www.instagram.com/mauroortiz604/"};
            if(n.equals("antenor soares da cunha")) return new String[]{"asset:photos/antenor-soares-da-cunha.jpg","Foto de perfil pública de Antenor Soares da Cunha no Instagram @antenorsoares08. Fonte: perfil público do atleta.","https://www.instagram.com/antenorsoares08/"};
            if(n.equals("thales julio silva araujo")) return new String[]{"asset:photos/thales-julio-silva-araujo.jpg","Foto de perfil pública de Thales Julio Silva Araujo no Instagram @thaless.julio. Fonte: perfil público do atleta.","https://www.instagram.com/thaless.julio/"};
            if(n.equals("wallace guilherme da silva lirio")) return new String[]{"asset:photos/wallace-guilherme-da-silva-lirio.jpg","Foto de perfil pública de Wallace Guilherme da Silva Lirio no Instagram @wallace_guilherme_goalball. Fonte: perfil público do atleta.","https://www.instagram.com/wallace_guilherme_goalball/"};
            if(n.equals("fabricio medeiros da cunha")) return new String[]{"asset:photos/fabricio-medeiros-da-cunha.jpg","Foto de perfil pública de Fabricio Medeiros da Cunha no Instagram @fabriciomedeiros.cunha. Fonte: perfil público do atleta.","https://www.instagram.com/fabriciomedeiros.cunha/"};
            if(n.equals("josé gomes bezerril neto")) return new String[]{"asset:photos/jose-gomes-bezerril-neto.jpg","Foto de perfil pública de José Gomes Bezerril Neto no Instagram @jose_bezerril. Fonte: perfil público do atleta.","https://www.instagram.com/jose_bezerril/"};
            if(n.equals("daniel machado")) return new String[]{"asset:photos/daniel-machado.jpg","Foto de perfil pública de Daniel Machado no Instagram @daniel_atleta_machado_. Fonte: perfil público do atleta.","https://www.instagram.com/daniel_atleta_machado_/"};
            if(n.equals("reginaldo muritiba")) return new String[]{"asset:photos/reginaldo-muritiba.jpg","Foto de perfil pública de Reginaldo Muritiba no Instagram @reginaldo_atleta. Fonte: perfil público do atleta.","https://www.instagram.com/reginaldo_atleta/"};
            if(n.equals("andré luiz da silva saturnino")) return new String[]{"asset:photos/andre-luiz-da-silva-saturnino.jpg","Foto de perfil pública de André Luiz da Silva Saturnino no Instagram @andre_saturnino_oficial. Fonte: perfil público do atleta.","https://www.instagram.com/andre_saturnino_oficial/"};
            if(n.equals("jefferson costa gonçalves")) return new String[]{"asset:photos/jefferson-costa-goncalves.jpg","Foto de perfil pública de Jefferson Costa Gonçalves no Instagram @jefferson_atleta_goncalves. Fonte: perfil público do atleta.","https://www.instagram.com/jefferson_atleta_goncalves/"};
            if(n.equals("joão vitor da silva custódio")) return new String[]{"asset:photos/joao-vitor-da-silva-custodio.jpg","Foto de perfil pública de João Vitor da Silva Custódio no Instagram @joaovitordasilvacustodio. Fonte: perfil público do atleta.","https://www.instagram.com/joaovitordasilvacustodio/"};
            if(n.equals("mayron christiano nichikuma rocha nagano")) return new String[]{"asset:photos/mayron-christiano-nichikuma-rocha-nagano.jpg","Foto de perfil pública de Mayron Christiano Nichikuma Rocha Nagano no Instagram @mayron_nichikuma. Fonte: perfil público do atleta.","https://www.instagram.com/mayron_nichikuma/"};
            if(n.equals("ícaro dantas almeida")) return new String[]{"asset:photos/icaro-dantas-almeida.jpg","Foto de perfil pública de Ícaro Dantas Almeida no Instagram @icaro_dantas17. Fonte: perfil público do atleta.","https://www.instagram.com/icaro_dantas17/"};
            if(n.equals("paulo isac da silva")) return new String[]{"asset:photos/paulo-isac-da-silva.jpg","Foto de perfil pública de Paulo Isac da Silva no Instagram @paulimho_goalball_silva22. Fonte: perfil público do atleta.","https://www.instagram.com/paulimho_goalball_silva22/"};
            if(n.equals("carlos alberto barbosa lopes")) return new String[]{"asset:photos/carlos-alberto-barbosa-lopes.jpg","Foto de perfil pública de Carlos Alberto Barbosa Lopes no Instagram @carlos_goalball. Fonte: perfil público do atleta.","https://www.instagram.com/carlos_goalball/"};
            if(n.equals("ermisson neves de morais")) return new String[]{"asset:photos/ermisson-neves-de-morais.jpg","Foto de perfil pública de Ermisson Neves de Morais no Instagram @ermissonneves07. Fonte: perfil público do atleta.","https://www.instagram.com/ermissonneves07/"};
            if(n.equals("wesley diniz vieira")) return new String[]{"asset:photos/wesley-diniz-vieira.jpg","Foto de perfil pública de Wesley Diniz Vieira no Instagram @wesleydiniz.oficial. Fonte: perfil público do atleta.","https://www.instagram.com/wesleydiniz.oficial/"};
            if(n.equals("luiz antonio mendonça")) return new String[]{"asset:photos/luiz-antonio-mendonca.jpg","Foto de perfil pública de Luiz Antonio Mendonça no Instagram @lmendonca02. Fonte: perfil público do atleta.","https://www.instagram.com/lmendonca02/"};
            if(n.equals("jean carlos do carmo rosada")) return new String[]{"asset:photos/jean-carlos-do-carmo-rosada.jpg","Foto de perfil pública de Jean Carlos do Carmo Rosada no Instagram @jeanrosada. Fonte: perfil público do atleta.","https://www.instagram.com/jeanrosada/"};
            if(n.equals("kim wagner gonçalves de lima da silva")) return new String[]{"asset:photos/kim-wagner-goncalves-de-lima-da-silva.jpg","Foto de perfil pública de Kim Wagner Gonçalves de Lima da Silva no Instagram @kimdeverdade. Fonte: perfil público do atleta.","https://www.instagram.com/kimdeverdade/"};
            if(n.equals("lucas janiel de fontes silva")) return new String[]{"asset:photos/lucas-janiel-de-fontes-silva.jpg","Foto de perfil pública de Lucas Janiel de Fontes Silva no Instagram @lucas.janiel_. Fonte: perfil público do atleta.","https://www.instagram.com/lucas.janiel_/"};
            if(n.equals("alysson cláudio da silva")) return new String[]{"asset:photos/alysson-claudio-da-silva.jpg","Foto de perfil pública de Alysson Cláudio da Silva no Instagram @alyssonsilvay3. Fonte: perfil público do atleta.","https://www.instagram.com/alyssonsilvay3/"};
            if(n.equals("kevin calixto pires")) return new String[]{"asset:photos/kevin-calixto-pires.jpg","Foto de perfil pública de Kevin Calixto Pires no Instagram @kevinpires.goalball. Fonte: perfil público do atleta.","https://www.instagram.com/kevinpires.goalball/"};
            if(n.equals("rafael francisco giuliani")) return new String[]{"asset:photos/rafael-francisco-giuliani.jpg","Foto de perfil pública de Rafael Francisco Giuliani no Instagram @rafaelfgiuliani. Fonte: perfil público do atleta.","https://www.instagram.com/rafaelfgiuliani/"};
            if(n.equals("esio cleber de oliveira junior")) return new String[]{"asset:photos/esio-cleber-de-oliveira-junior.jpg","Foto de perfil de Esio Cleber de Oliveira Junior no Instagram @juniorvxt. Fonte: perfil do atleta indicado por Kauã; bio identifica atleta paralímpico de goalball do Capital CETEFE.","https://www.instagram.com/juniorvxt/"};
            if(n.equals("ana paula pereira dos santos")) return new String[]{"asset:photos/ana-paula-pereira-dos-santos.jpg","Foto de perfil pública de Ana Paula Pereira dos Santos no Instagram @paula3399. Fonte: perfil público do atleta.","https://www.instagram.com/paula3399/"};
            if(n.equals("bruna gomes da silva")) return new String[]{"asset:photos/bruna-gomes-da-silva.jpg","Foto de perfil pública de Bruna Gomes da Silva no Instagram @bruninha_gomes_b_g. Fonte: perfil público do atleta.","https://www.instagram.com/bruninha_gomes_b_g/"};
            if(n.equals("elidjane barroso lopes")) return new String[]{"asset:photos/elidjane-barroso-lopes.jpg","Foto de perfil pública de Elidjane Barroso Lopes no Instagram @eli.lopes.150420. Fonte: perfil público do atleta.","https://www.instagram.com/eli.lopes.150420/"};
            if(n.equals("ana beatriz rocha vilas boas simões")) return new String[]{"asset:photos/ana-beatriz-rocha-vilas-boas-simoes.jpg","Foto de perfil pública de Ana Beatriz Rocha Vilas Boas Simões no Instagram @_htts.bia22. Fonte: perfil público do atleta.","https://www.instagram.com/_htts.bia22/"};
            if(n.equals("luciano de souza batista")) return new String[]{"asset:photos/luciano-de-souza-batista.jpg","Foto de perfil pública de Luciano de Souza Batista no Instagram @luciano.batista16. Fonte: perfil público do atleta.","https://www.instagram.com/luciano.batista16/"};
            if(n.equals("emilly victoria barbosa da silva")) return new String[]{"asset:photos/emilly-victoria-barbosa-da-silva.jpg","Foto de perfil pública de Emilly Victoria Barbosa da Silva no Instagram @emillygoalball. Fonte: perfil público do atleta.","https://www.instagram.com/emillygoalball/"};
            if(n.equals("fábio silva souza júnior")) return new String[]{"asset:photos/fabio-silva-souza-junior.jpg","Foto de perfil pública de Fábio Silva Souza Júnior no Instagram @fabynho_jr7. Fonte: perfil público do atleta.","https://www.instagram.com/fabynho_jr7/"};
            if(n.equals("alan alex nogueira das neves")) return new String[]{"asset:photos/alan-alex-nogueira-das-neves.jpg","Foto de perfil pública de Alan Alex Nogueira das Neves no Instagram @alanparatleta. Fonte: perfil público do atleta.","https://www.instagram.com/alanparatleta/"};
            if(n.equals("pedro henrique nóbrega vélez")) return new String[]{"asset:photos/pedro-henrique-nobrega-velez.jpg","Foto de perfil pública de Pedro Henrique Nóbrega Vélez no Instagram @pedro_velez0. Fonte: perfil público do atleta.","https://www.instagram.com/pedro_velez0/"};
            if(n.equals("braian araújo")) return new String[]{"asset:photos/braian-araujo.jpg","Foto de perfil pública de Braian Araújo no Instagram @braian_araujo_. Fonte: perfil público do atleta.","https://www.instagram.com/braian_araujo_/"};
            if(n.equals("israele letícia pereira gomes")) return new String[]{"asset:photos/israele-leticia-pereira-gomes.jpg","Foto de perfil pública de Israele Letícia Pereira Gomes no Instagram @gomezisraele. Fonte: perfil público do atleta.","https://www.instagram.com/gomezisraele/"};
            if(n.equals("alaine lilian da silva marques")) return new String[]{"asset:photos/alaine-lilian-da-silva-marques.jpg","Foto de perfil pública de Alaine Lilian da Silva Marques no Instagram @alaineliliandasilvamarques. Fonte: perfil público do atleta.","https://www.instagram.com/alaineliliandasilvamarques/"};
            if(n.equals("kazuya kaneko")) return new String[]{"asset:photos/kazuya-kaneko.jpg","Foto de perfil pública de Kazuya Kaneko no Instagram @kaneko_kazuya7. Fonte: perfil público do atleta.","https://www.instagram.com/kaneko_kazuya7/"};
            if(n.equals("carollaynne caline da cunha silva")) return new String[]{"asset:photos/carollaynne-caline-da-cunha-silva.jpg","Foto de perfil pública de Carollaynne Caline da Cunha Silva no Instagram @carollaynnecunha06. Fonte: perfil público do atleta.","https://www.instagram.com/carollaynnecunha06/"};
            if(n.equals("angela de souza ocleciano")) return new String[]{"asset:photos/angela-de-souza-ocleciano.jpg","Foto de perfil pública de Angela de Souza Ocleciano no Instagram @angelaocleciano. Fonte: perfil público do atleta.","https://www.instagram.com/angelaocleciano/"};
            if(n.equals("jeferson conrado dos santos")) return new String[]{"asset:photos/jeferson-conrado-dos-santos.jpg","Foto de perfil pública de Jeferson Conrado dos Santos no Instagram @jeferson_conrado_adv. Fonte: perfil público do atleta.","https://www.instagram.com/jeferson_conrado_adv/"};
            if(n.equals("neusimar clemente dos santos")) return new String[]{"asset:photos/neusimar-clemente-dos-santos.jpg","Foto de perfil pública de Neusimar Clemente dos Santos no Instagram @santosneusimar1981. Fonte: perfil público do atleta.","https://www.instagram.com/santosneusimar1981/"};
            if(n.equals("lihi yehudith ben david")) return new String[]{"asset:photos/lihi-yehudith-ben-david.jpg","Foto de perfil pública de Lihi Yehudith Ben David no Instagram @lihib.d6. Fonte: perfil público do atleta.","https://www.instagram.com/lihib.d6/"};
            if(n.equals("matias ezequiel miranda")) return new String[]{"asset:photos/matias-ezequiel-miranda.jpg","Foto de perfil pública de Matias Ezequiel Miranda no Instagram @matiasezequielmiranda10. Fonte: perfil público do atleta.","https://www.instagram.com/matiasezequielmiranda10/"};
            if(n.equals("eloy david nieva")) return new String[]{"asset:photos/eloy-david-nieva.jpg","Foto de perfil pública de Eloy David Nieva no Instagram @david_nievaok. Fonte: perfil público do atleta.","https://www.instagram.com/david_nievaok/"};
            if(n.equals("elielson dos santos")) return new String[]{"asset:photos/elielson-dos-santos.jpg","Foto de perfil pública de Elielson dos Santos no Instagram @eligoalball0107. Fonte: perfil público do atleta.","https://www.instagram.com/eligoalball0107/"};
            if(n.equals("oscar adolfo mendez silva")) return new String[]{"asset:photos/oscar-adolfo-mendez-silva.jpg","Foto de perfil pública de Oscar Adolfo Mendez Silva no Instagram @oscarmendez4360. Fonte: perfil público do atleta.","https://www.instagram.com/oscarmendez4360/"};
            if(n.equals("adenilson de oliveira vicente")) return new String[]{"asset:photos/adenilson-de-oliveira-vicente.jpg","Foto de perfil pública de Adenilson de Oliveira Vicente no Instagram @adenilsonvicente_. Fonte: perfil público do atleta.","https://www.instagram.com/adenilsonvicente_/"};
            if(n.equals("patricio pablo finoli")) return new String[]{"asset:photos/patricio-pablo-finoli.jpg","Foto de perfil pública de Patricio Pablo Finoli no Instagram @patofinoliatleta. Fonte: perfil público do atleta.","https://www.instagram.com/patofinoliatleta/"};
            if(n.equals("sofia nicol orquera")) return new String[]{"asset:photos/sofia-nicol-orquera.jpg","Foto de perfil pública de Sofia Nicol Orquera no Instagram @sofia_orquera. Fonte: perfil público do atleta.","https://www.instagram.com/sofia_orquera/"};
            if(n.equals("tainá da encarnação campelo")) return new String[]{"asset:photos/taina-da-encarnacao-campelo.jpg","Foto de perfil pública de Tainá da Encarnação Campelo no Instagram @taina_campelo.98. Fonte: perfil público do atleta.","https://www.instagram.com/taina_campelo.98/"};
            if(n.equals("celia gomez hernando")) return new String[]{"asset:photos/celia-gomez-hernando.jpg","Foto de perfil pública de Celia Gomez Hernando no Instagram @celiagomezh6. Fonte: perfil público do atleta.","https://www.instagram.com/celiagomezh6/"};
            if(n.equals("daiani domingos")) return new String[]{"asset:photos/daiani-domingos.jpg","Foto de perfil pública de Daiani Domingos no Instagram @daiani.domingos. Fonte: perfil público do atleta.","https://www.instagram.com/daiani.domingos/"};
            if(n.equals("cineia de oliveira")) return new String[]{"asset:photos/cineia-de-oliveira.jpg","Foto de perfil pública de Cineia de Oliveira no Instagram @cineiadeoliveiraa. Fonte: perfil público do atleta.","https://www.instagram.com/cineiadeoliveiraa/"};
            if(n.equals("airis gomes dos santos")) return new String[]{"asset:photos/airis-gomes-dos-santos.jpg","Foto de perfil pública de Airis Gomes dos Santos no Instagram @airis_atleta. Fonte: perfil público do atleta.","https://www.instagram.com/airis_atleta/"};
            if(n.equals("mariana bargas gueiros granja")) return new String[]{"asset:photos/mariana-bargas-gueiros-granja.jpg","Foto de perfil pública de Mariana Bargas Gueiros Granja no Instagram @mary_analua. Fonte: perfil público do atleta.","https://www.instagram.com/mary_analua/"};
            if(n.equals("christiane maria moreira")) return new String[]{"asset:photos/christiane-maria-moreira.jpg","Foto de perfil pública de Christiane Maria Moreira no Instagram @christianepile. Fonte: perfil público do atleta.","https://www.instagram.com/christianepile/"};
            if(n.equals("maria girleia jardim")) return new String[]{"asset:photos/maria-girleia-jardim.jpg","Foto de perfil pública de Maria Girleia Jardim no Instagram @jirleiajardim. Fonte: perfil público do atleta.","https://www.instagram.com/jirleiajardim/"};
            if(n.equals("thais pessoa brittes")) return new String[]{"asset:photos/thais-pessoa-brittes.jpg","Foto de perfil pública de Thais Pessoa Brittes no Instagram @thais_brittes_ofc. Fonte: perfil público do atleta.","https://www.instagram.com/thais_brittes_ofc/"};
            if(n.equals("fabrícia lopes de sousa")) return new String[]{"asset:photos/fabricia-lopes-de-sousa.jpg","Foto de perfil pública de Fabrícia Lopes de Sousa no Instagram @fabricialopes36. Fonte: perfil público do atleta.","https://www.instagram.com/fabricialopes36/"};
            if(n.equals("amanda montenegro silva")) return new String[]{"asset:photos/amanda-montenegro-silva.jpg","Foto de perfil pública de Amanda Montenegro Silva no Instagram @amanda.montenegro.3954. Fonte: perfil público do atleta.","https://www.instagram.com/amanda.montenegro.3954/"};
            if(n.equals("analice ernesto lopes")) return new String[]{"asset:photos/analice-ernesto-lopes.jpg","Foto de perfil pública de Analice Ernesto Lopes no Instagram @083_analice.lopes. Fonte: perfil público do atleta.","https://www.instagram.com/083_analice.lopes/"};
            if(n.equals("rafaela paulino silva")) return new String[]{"asset:photos/rafaela-paulino-silva.jpg","Foto de perfil pública de Rafaela Paulino Silva no Instagram @rafynha.atleta. Fonte: perfil público do atleta.","https://www.instagram.com/rafynha.atleta/"};
            if(n.equals("aline maciel malte")) return new String[]{"asset:photos/aline-maciel-malte.jpg","Foto de perfil pública de Aline Maciel Malte no Instagram @alynemalt. Fonte: perfil público do atleta.","https://www.instagram.com/alynemalt/"};
            if(n.equals("benilce de araujo lourenço")) return new String[]{"asset:photos/benilce-de-araujo-lourenco.jpg","Foto de perfil pública de Benilce de Araujo Lourenço no Instagram @benilcearaujoo. Fonte: perfil público do atleta.","https://www.instagram.com/benilcearaujoo/"};
            if(n.equals("leandro moreno da silva")) return new String[]{"asset:photos/leandro-moreno-da-silva.jpg","Foto de perfil pública de Leandro Moreno da Silva no Instagram @leandro_moreno_original. Fonte: perfil público do atleta.","https://www.instagram.com/leandro_moreno_original/"};
            if(n.equals("gabriel olavo damasceno rodrigues")) return new String[]{"asset:photos/gabriel-olavo-damasceno-rodrigues.jpg","Foto de perfil pública de Gabriel Olavo Damasceno Rodrigues no Instagram @gabriel_olavo_rodrigues. Fonte: perfil público do atleta.","https://www.instagram.com/gabriel_olavo_rodrigues/"};
            if(n.equals("matheus silva de jesus")) return new String[]{"asset:photos/matheus-silva-de-jesus.jpg","Foto de perfil pública de Matheus Silva de Jesus no Instagram @aquelematheus.j. Fonte: perfil público do atleta.","https://www.instagram.com/aquelematheus.j/"};
            if(n.equals("anderson dias da fonseca")) return new String[]{"asset:photos/anderson-dias-da-fonseca.jpg","Foto de perfil pública de Anderson Dias da Fonseca no Instagram @diasurece. Fonte: perfil público do atleta.","https://www.instagram.com/diasurece/"};
            if(n.equals("flávia rafaela campos")) return new String[]{"asset:photos/flavia-rafaela-campos.jpg","Foto de perfil pública de Flávia Rafaela Campos no Instagram @flavia_rafaela__. Fonte: perfil público do atleta.","https://www.instagram.com/flavia_rafaela__/"};
            if(n.equals("hoseanne costa pereira lopes")) return new String[]{"asset:photos/hoseanne-costa-pereira-lopes.jpg","Foto de perfil pública de Hoseanne Costa Pereira Lopes no Instagram @hoseannecosta. Fonte: perfil público do atleta.","https://www.instagram.com/hoseannecosta/"};
            if(n.equals("josiele cristina da silva")) return new String[]{"asset:photos/josiele-cristina-da-silva.jpg","Foto de perfil pública de Josiele Cristina da Silva no Instagram @sjosiele022. Fonte: perfil público do atleta.","https://www.instagram.com/sjosiele022/"};
            if(n.equals("luciana ferreira da silva")) return new String[]{"asset:photos/luciana-ferreira-da-silva.jpg","Foto de perfil pública de Luciana Ferreira da Silva no Instagram @lu_silva_05. Fonte: perfil público do atleta.","https://www.instagram.com/lu_silva_05/"};
            if(n.equals("nagila hellen pereira da silva")) return new String[]{"asset:photos/nagila-hellen-pereira-da-silva.jpg","Foto de perfil pública de Nagila Hellen Pereira da Silva no Instagram @nagila.hellen. Fonte: perfil público do atleta.","https://www.instagram.com/nagila.hellen/"};
            if(n.equals("luana madalena leocadio fraga")) return new String[]{"asset:photos/luana-madalena-leocadio-fraga.jpg","Foto de perfil pública de Luana Madalena Leocadio Fraga no Instagram @lua_leocadio_. Fonte: perfil público do atleta.","https://www.instagram.com/lua_leocadio_/"};
            if(n.equals("erinelma da silva barbosa")) return new String[]{"asset:photos/erinelma-da-silva-barbosa.jpg","Foto de perfil pública de Erinelma da Silva Barbosa no Instagram @nelmaabarbosa. Fonte: perfil público do atleta.","https://www.instagram.com/nelmaabarbosa/"};
            if(n.equals("pedro sales oliveira")) return new String[]{"asset:photos/pedro-sales-oliveira.jpg","Foto de perfil pública de Pedro Sales Oliveira no Instagram @pedrosales883. Fonte: perfil público do atleta.","https://www.instagram.com/pedrosales883/"};
            if(n.equals("mariana da silva")) return new String[]{"asset:photos/mariana-da-silva.jpg","Foto de perfil pública de Mariana da Silva no Instagram @marianadasilva5182. Fonte: perfil público do atleta.","https://www.instagram.com/marianadasilva5182/"};
            if(n.equals("gabriel oliveira matias santos")) return new String[]{"asset:photos/gabriel-oliveira-matias-santos.jpg","Foto de perfil pública de Gabriel Oliveira Matias Santos no Instagram @gabriel_oliveiram.s. Fonte: perfil público do atleta.","https://www.instagram.com/gabriel_oliveiram.s/"};
            if(n.equals("débora carvalho santos")) return new String[]{"asset:photos/debora-carvalho-santos.jpg","Foto de perfil pública de Débora Carvalho Santos no Instagram @debora_carvalho_24. Fonte: perfil público do atleta.","https://www.instagram.com/debora_carvalho_24/"};
            if(n.equals("joilson das neves bahia")) return new String[]{"asset:photos/joilson-das-neves-bahia.jpg","Foto de perfil pública de Joilson das Neves Bahia no Instagram @joilson44bahia. Fonte: perfil público do atleta.","https://www.instagram.com/joilson44bahia/"};
            if(n.equals("ícaro klippel lugao")) return new String[]{"asset:photos/icaro-klippel-lugao.jpg","Foto de perfil pública de Ícaro Klippel Lugao no Instagram @icarokl. Fonte: perfil público do atleta.","https://www.instagram.com/icarokl/"};
            if(n.equals("josé carlos santos de souza")) return new String[]{"asset:photos/jose-carlos-santos-de-souza.jpg","Foto de perfil pública de José Carlos Santos de Souza no Instagram @car.lossousa13. Fonte: perfil público do atleta.","https://www.instagram.com/car.lossousa13/"};
            if(n.equals("eduardo bispo dos santos")) return new String[]{"asset:photos/eduardo-bispo-dos-santos.jpg","Foto de perfil pública de Eduardo Bispo dos Santos no Instagram @eduardobispo1992. Fonte: perfil público do atleta.","https://www.instagram.com/eduardobispo1992/"};
            if(n.equals("renan bezerra da silva")) return new String[]{"asset:photos/renan-bezerra-da-silva.jpg","Foto de perfil pública de Renan Bezerra da Silva no Instagram @renan.bezerra.03. Fonte: perfil público do atleta.","https://www.instagram.com/renan.bezerra.03/"};
            if(n.equals("amanda emilly fernandes de santana")) return new String[]{"asset:photos/amanda-emilly-fernandes-de-santana.jpg","Foto de perfil pública de Amanda Emilly Fernandes de Santana no Instagram @amanda.emillyoficial. Fonte: perfil público do atleta.","https://www.instagram.com/amanda.emillyoficial/"};
            if(n.equals("ivan carlos de oliveira ribeiro")) return new String[]{"asset:photos/ivan-carlos-de-oliveira-ribeiro.jpg","Foto de perfil pública de Ivan Carlos de Oliveira Ribeiro no Instagram @ivan.carlos98. Fonte: perfil público do atleta.","https://www.instagram.com/ivan.carlos98/"};
            if(n.equals("lucas junio dos reis")) return new String[]{"asset:photos/lucas-junio-dos-reis.jpg","Foto de perfil pública de Lucas Junio dos Reis no Instagram @lucasjuniodosreis. Fonte: perfil público do atleta.","https://www.instagram.com/lucasjuniodosreis/"};
            if(n.equals("caíque silva de jesus")) return new String[]{"asset:photos/caique-silva-de-jesus.jpg","Foto de perfil pública de Caíque Silva de Jesus no Instagram @caique.silvadejesus.12. Fonte: perfil público do atleta.","https://www.instagram.com/caique.silvadejesus.12/"};
            if(n.equals("leonardo moreno da silva")) return new String[]{"asset:photos/leonardo-moreno-da-silva.jpg","Foto de perfil pública de Leonardo Moreno da Silva no Instagram @leo_moreno_silva. Fonte: perfil público do atleta.","https://www.instagram.com/leo_moreno_silva/"};
            if(n.equals("clécio nascimento de lima")) return new String[]{"asset:photos/clecio-nascimento-de-lima.jpg","Foto de perfil pública de Clécio Nascimento de Lima no Instagram @limaclecionascimentode. Fonte: perfil público do atleta.","https://www.instagram.com/limaclecionascimentode/"};
            if(n.equals("marcos antônio dos santos cabral")) return new String[]{"asset:photos/marcos-antonio-dos-santos-cabral.jpg","Foto de perfil pública de Marcos Antônio dos Santos Cabral no Instagram @marcossantosatleta. Fonte: perfil público do atleta.","https://www.instagram.com/marcossantosatleta/"};
            if(n.equals("cristiano garcia de souza")) return new String[]{"asset:photos/cristiano-garcia-de-souza.jpg","Foto de perfil pública de Cristiano Garcia de Souza no Instagram @cristianosouza8. Fonte: perfil público do atleta.","https://www.instagram.com/cristianosouza8/"};
            if(n.equals("matias fernando britez")) return new String[]{"asset:photos/matias-fernando-britez.jpg","Foto de perfil pública de Matias Fernando Britez no Instagram @matias_britez_goalball_arg. Fonte: perfil público do atleta.","https://www.instagram.com/matias_britez_goalball_arg/"};
            if(n.equals("patrick vieira da silva engelmann")) return new String[]{"asset:photos/patrick-vieira-da-silva-engelmann.jpg","Foto de perfil pública de Patrick Vieira da Silva Engelmann no Instagram @_patrickengelmann. Fonte: perfil público do atleta.","https://www.instagram.com/_patrickengelmann/"};
            if(n.equals("jeferson ramos vieira")) return new String[]{"asset:photos/jeferson-ramos-vieira.jpg","Foto de perfil pública de Jeferson Ramos Vieira no Instagram @jefersonrv5. Fonte: perfil público do atleta.","https://www.instagram.com/jefersonrv5/"};
            if(n.equals("cleybson dayvid da cunha silva")) return new String[]{"asset:photos/cleybson-dayvid-da-cunha-silva.jpg","Foto de perfil pública de Cleybson Dayvid da Cunha Silva no Instagram @dayvid_cunha_atleta. Fonte: perfil público do atleta.","https://www.instagram.com/dayvid_cunha_atleta/"};
            if(n.equals("marcio ximenes ramos")) return new String[]{"asset:photos/marcio-ximenes-ramos.jpg","Foto de perfil pública de Marcio Ximenes Ramos no Instagram @marcioxramos. Fonte: perfil público do atleta.","https://www.instagram.com/marcioxramos/"};
            if(n.equals("matheus henrique dos santos donato")) return new String[]{"asset:photos/matheus-henrique-dos-santos-donato.jpg","Foto de perfil pública de Matheus Henrique dos Santos Donato no Instagram @matheus_donatoatleta. Fonte: perfil público do atleta.","https://www.instagram.com/matheus_donatoatleta/"};
            if(n.equals("rai da silva souza")) return new String[]{"asset:photos/rai-da-silva-souza.jpg","Foto de perfil pública de Rai da Silva Souza no Instagram @rai_da_silva_souza. Fonte: perfil público do atleta.","https://www.instagram.com/rai_da_silva_souza/"};
            if(n.equals("eunício laina soares")) return new String[]{"asset:photos/eunicio-laina-soares.jpg","Foto de perfil pública de Eunício Laina Soares no Instagram @euniciolainasoares. Fonte: perfil público do atleta.","https://www.instagram.com/euniciolainasoares/"};
            if(n.equals("joão paulo ferreira da silva")) return new String[]{"asset:photos/joao-paulo-ferreira-da-silva.jpg","Foto de perfil pública de João Paulo Ferreira da Silva no Instagram @joao.goalball. Fonte: perfil público do atleta.","https://www.instagram.com/joao.goalball/"};
            if(n.equals("wallace vieira de aquino")) return new String[]{"asset:photos/wallace-vieira-de-aquino.jpg","Foto de perfil pública de Wallace Vieira de Aquino no Instagram @wallacevieira.jj. Fonte: perfil público do atleta.","https://www.instagram.com/wallacevieira.jj/"};
            if(n.equals("micael santos silva")) return new String[]{"asset:photos/micael-santos-silva.jpg","Foto de perfil pública de Micael Santos Silva no Instagram @santos_micaeel. Fonte: perfil público do atleta.","https://www.instagram.com/santos_micaeel/"};
            if(n.equals("júlio césar matias de jesus")) return new String[]{"asset:photos/julio-cesar-matias-de-jesus.jpg","Foto de perfil pública de Júlio César Matias de Jesus no Instagram @juliocesarmatias012. Fonte: perfil público do atleta.","https://www.instagram.com/juliocesarmatias012/"};
            if(n.equals("carlos cristiano da silva paradello")) return new String[]{"asset:photos/carlos-cristiano-da-silva-paradello.jpg","Foto de perfil pública de Carlos Cristiano da Silva Paradello no Instagram @carlos.c.paradello. Fonte: perfil público do atleta.","https://www.instagram.com/carlos.c.paradello/"};
            if(n.equals("jailson henrique benedito")) return new String[]{"asset:photos/jailson-henrique-benedito.jpg","Foto de perfil pública de Jailson Henrique Benedito no Instagram @jailson_atleta.gb. Fonte: perfil público do atleta.","https://www.instagram.com/jailson_atleta.gb/"};
            if(n.equals("nilcarlos reis pereira de souza")) return new String[]{"asset:photos/nilcarlos-reis-pereira-de-souza.jpg","Foto de perfil pública de Nilcarlos Reis Pereira de Souza no Instagram @nilcarlosreispereirade. Fonte: perfil público do atleta.","https://www.instagram.com/nilcarlosreispereirade/"};
            if(n.equals("dinarte roque de oliveira")) return new String[]{"asset:photos/dinarte-roque-de-oliveira.jpg","Foto de perfil pública de Dinarte Roque de Oliveira no Instagram @dinarteroqueoliveira. Fonte: perfil público do atleta.","https://www.instagram.com/dinarteroqueoliveira/"};
            if(n.equals("josé henrique campana cosine")) return new String[]{"asset:photos/jose-henrique-campana-cosine.jpg","Foto de perfil pública de José Henrique Campana Cosine no Instagram @josegoalball_024. Fonte: perfil público do atleta.","https://www.instagram.com/josegoalball_024/"};
            if(n.equals("clayton eurípedes pacheco")) return new String[]{"asset:photos/clayton-euripedes-pacheco.jpg","Foto de perfil pública de Clayton Eurípedes Pacheco no Instagram @claytoneuripe. Fonte: perfil público do atleta.","https://www.instagram.com/claytoneuripe/"};
            if(n.equals("josemar de souza araujo")) return new String[]{"asset:photos/josemar-de-souza-araujo.jpg","Foto de perfil pública de Josemar de Souza Araujo no Instagram @souza.josemarde. Fonte: perfil público do atleta.","https://www.instagram.com/souza.josemarde/"};
            if(n.equals("rodney átila césar")) return new String[]{"asset:photos/rodney-atila-cesar.jpg","Foto de perfil pública de Rodney Átila César no Instagram @rodneyatila. Fonte: perfil público do atleta.","https://www.instagram.com/rodneyatila/"};
            if(n.equals("cauã rodrigues de jesus")) return new String[]{"asset:photos/caua-rodrigues-de-jesus.jpg","Foto de perfil pública de Cauã Rodrigues de Jesus no Instagram @cauajesus5143li. Fonte: perfil público do atleta.","https://www.instagram.com/cauajesus5143li/"};
            if(n.equals("raul ferrarez alves")) return new String[]{"asset:photos/raul-ferrarez-alves.jpg","Foto de perfil pública de Raul Ferrarez Alves no Instagram @ferrarezraul. Fonte: perfil público do atleta.","https://www.instagram.com/ferrarezraul/"};
            if(n.equals("kenny cristian dos santos souza")) return new String[]{"asset:photos/kenny-cristian-dos-santos-souza.jpg","Foto de perfil pública de Kenny Cristian dos Santos Souza no Instagram @kenny.cristian1. Fonte: perfil público do atleta.","https://www.instagram.com/kenny.cristian1/"};
            if(n.equals("claudinei aparecido souza santos")) return new String[]{"asset:photos/claudinei-aparecido-souza-santos.jpg","Foto de perfil pública de Claudinei Aparecido Souza Santos no Instagram @aparecidoclaudinei36. Fonte: perfil público do atleta.","https://www.instagram.com/aparecidoclaudinei36/"};
            if(n.equals("joão luiz alves da silva")) return new String[]{"asset:photos/joao-luiz-alves-da-silva.jpg","Foto de perfil pública de João Luiz Alves da Silva no Instagram @joao_luiz.ads. Fonte: perfil público do atleta.","https://www.instagram.com/joao_luiz.ads/"};
            if(n.equals("matheus soares de oliveira")) return new String[]{"asset:photos/matheus-soares-de-oliveira.jpg","Foto de perfil pública de Matheus Soares de Oliveira no Instagram @maths_ol. Fonte: perfil público do atleta.","https://www.instagram.com/maths_ol/"};
            if(n.equals("glaisson henrique pedroso campos")) return new String[]{"asset:photos/glaisson-henrique-pedroso-campos.jpg","Foto de perfil pública de Glaisson Henrique Pedroso Campos no Instagram @glaisson_atleta. Fonte: perfil público do atleta.","https://www.instagram.com/glaisson_atleta/"};
            if(n.equals("alisson fermino lima ferreira de castro")) return new String[]{"asset:photos/alisson-fermino-lima-ferreira-de-castro.jpg","Foto de perfil pública de Alisson Fermino Lima Ferreira de Castro no Instagram @alissonferminodecastro. Fonte: perfil público do atleta.","https://www.instagram.com/alissonferminodecastro/"};
            if(n.equals("max diego nascimento rosário moura")) return new String[]{"asset:photos/max-diego-nascimento-rosario-moura.jpg","Foto de perfil pública de Max Diego Nascimento Rosário Moura no Instagram @max_goalball. Fonte: perfil público do atleta.","https://www.instagram.com/max_goalball/"};
            if(n.equals("jefferson luan almeida de oliveira")) return new String[]{"asset:photos/jefferson-luan-almeida-de-oliveira.jpg","Foto de perfil pública de Jefferson Luan Almeida de Oliveira no Instagram @jeffeoliveira08. Fonte: perfil público do atleta.","https://www.instagram.com/jeffeoliveira08/"};
            if(n.equals("antônio jorge ferreira de lima")) return new String[]{"asset:photos/antonio-jorge-ferreira-de-lima.jpg","Foto de perfil pública de Antônio Jorge Ferreira de Lima no Instagram @jorje.ferreira.378. Fonte: perfil público do atleta.","https://www.instagram.com/jorje.ferreira.378/"};
            if(n.equals("luan carlos dos reis")) return new String[]{"asset:photos/luan-carlos-dos-reis.jpg","Foto de perfil pública de Luan Carlos dos Reis no Instagram @luan.carlos.794. Fonte: perfil público do atleta.","https://www.instagram.com/luan.carlos.794/"};
            if(n.equals("giovani frança pereira")) return new String[]{"asset:photos/giovani-franca-pereira.jpg","Foto de perfil pública de Giovani França Pereira no Instagram @giovanifrancapereira. Fonte: perfil público do atleta.","https://www.instagram.com/giovanifrancapereira/"};
            if(n.equals("daverlan dalla lana machado")) return new String[]{"asset:photos/daverlan-dalla-lana-machado.jpg","Foto de perfil pública de Daverlan Dalla Lana Machado no Instagram @daverlan. Fonte: perfil público do atleta.","https://www.instagram.com/daverlan/"};
            if(n.equals("william gabriel flores")) return new String[]{"asset:photos/william-gabriel-flores.jpg","Foto de perfil pública de William Gabriel Flores no Instagram @floreswilliamgabriel. Fonte: perfil público do atleta.","https://www.instagram.com/floreswilliamgabriel/"};
            if(n.equals("jorge daniel pereira hanoff")) return new String[]{"asset:photos/jorge-daniel-pereira-hanoff.jpg","Foto de perfil pública de Jorge Daniel Pereira Hanoff no Instagram @jorgehanoff. Fonte: perfil público do atleta.","https://www.instagram.com/jorgehanoff/"};
            if(n.equals("ricardo becker cavalheiro")) return new String[]{"asset:photos/ricardo-becker-cavalheiro.jpg","Foto de perfil pública de Ricardo Becker Cavalheiro no Instagram @ricardobc1989. Fonte: perfil público do atleta.","https://www.instagram.com/ricardobc1989/"};
            if(n.equals("gustavo volf calheiro")) return new String[]{"asset:photos/gustavo-volf-calheiro.jpg","Foto de perfil pública de Gustavo Volf Calheiro no Instagram @gustavo.c.a.l.h.e.i.ro. Fonte: perfil público do atleta.","https://www.instagram.com/gustavo.c.a.l.h.e.i.ro/"};
            if(n.equals("gustavo oliveira")) return new String[]{"asset:photos/gustavo-oliveira.jpg","Foto de perfil pública de Gustavo Oliveira no Instagram @gustavooliveira__006. Fonte: perfil público do atleta.","https://www.instagram.com/gustavooliveira__006/"};
            if(n.equals("cleison muczinski")) return new String[]{"asset:photos/cleison-muczinski.jpg","Foto de perfil pública de Cleison Muczinski no Instagram @cleisonmuczinski. Fonte: perfil público do atleta.","https://www.instagram.com/cleisonmuczinski/"};
            if(n.equals("luziano lima galvão")) return new String[]{"asset:photos/luziano-lima-galvao.jpg","Foto de perfil pública de Luziano Lima Galvão no Instagram @luzianogalvao2. Fonte: perfil público do atleta.","https://www.instagram.com/luzianogalvao2/"};
            if(n.equals("felipe bento da silva")) return new String[]{"asset:photos/felipe-bento-da-silva.jpg","Foto de perfil pública de Felipe Bento da Silva no Instagram @felipe_bento91. Fonte: perfil público do atleta.","https://www.instagram.com/felipe_bento91/"};
            if(n.equals("dany joel hernanes mujica")) return new String[]{"asset:photos/dany-joel-hernanes-mujica.jpg","Foto de perfil pública de Dany Joel Hernanes Mujica no Instagram @danymujica123. Fonte: perfil público do atleta.","https://www.instagram.com/danymujica123/"};
            if(n.equals("andré rolim")) return new String[]{"asset:photos/andre-rolim.jpg","Foto de perfil pública de André Rolim no Instagram @dek_rolim. Fonte: perfil público do atleta.","https://www.instagram.com/dek_rolim/"};
            if(n.equals("daniel afonso gelsdorf")) return new String[]{"asset:photos/daniel-afonso-gelsdorf.jpg","Foto de perfil pública de Daniel Afonso Gelsdorf no Instagram @daniel_gelsdorf. Fonte: perfil público do atleta.","https://www.instagram.com/daniel_gelsdorf/"};
            if(n.equals("everton garra machado")) return new String[]{"asset:photos/everton-garra-machado.jpg","Foto de perfil pública de Everton Garra Machado no Instagram @everton_garra_m. Fonte: perfil público do atleta.","https://www.instagram.com/everton_garra_m/"};
            if(n.equals("adevaldo sarmento dos santos")) return new String[]{"asset:photos/adevaldo-sarmento-dos-santos.jpg","Foto de perfil pública de Adevaldo Sarmento dos Santos no Instagram @delfisioterapia. Fonte: perfil público do atleta.","https://www.instagram.com/delfisioterapia/"};
            if(n.equals("eduardo jose de souza neto")) return new String[]{"asset:photos/eduardo-jose-de-souza-neto.jpg","Foto de perfil pública de Eduardo Jose de Souza Neto no Instagram @eduardo_judoka. Fonte: perfil público do atleta.","https://www.instagram.com/eduardo_judoka/"};
            if(n.equals("allesson lucas soares albuquerque")) return new String[]{"asset:photos/allesson-lucas-soares-albuquerque.jpg","Foto de perfil pública de Allesson Lucas Soares Albuquerque no Instagram @allesson_goalball. Fonte: perfil público do atleta.","https://www.instagram.com/allesson_goalball/"};
            if(n.equals("venis de souza cruz")) return new String[]{"asset:photos/venis-de-souza-cruz.jpg","Foto de perfil pública de Venis de Souza Cruz no Instagram @wenis_cruz. Fonte: perfil público do atleta.","https://www.instagram.com/wenis_cruz/"};
            if(n.equals("matheus rennan gonçalves da silva")) return new String[]{"asset:photos/matheus-rennan-goncalves-da-silva.jpg","Foto de perfil pública de Matheus Rennan Gonçalves da Silva no Instagram @_matheusrennan. Fonte: perfil público do atleta.","https://www.instagram.com/_matheusrennan/"};
            if(n.equals("jhonilton jose santos conrado")) return new String[]{"asset:photos/jhonilton-jose-santos-conrado.jpg","Foto de perfil pública de Jhonilton Jose Santos Conrado no Instagram @nito_conrado. Fonte: perfil público do atleta.","https://www.instagram.com/nito_conrado/"};
            if(n.equals("francisco josé querino")) return new String[]{"asset:photos/francisco-jose-querino.jpg","Foto de perfil pública de Francisco José Querino no Instagram @franjoque. Fonte: perfil público do atleta.","https://www.instagram.com/franjoque/"};
            if(n.equals("francisco leão da silva junior")) return new String[]{"asset:photos/francisco-leao-da-silva-junior.jpg","Foto de perfil pública de Francisco Leão da Silva Junior no Instagram @juniorleao010. Fonte: perfil público do atleta.","https://www.instagram.com/juniorleao010/"};
            if(n.equals("joão batista medeiros")) return new String[]{"asset:photos/joao-batista-medeiros.jpg","Foto de perfil pública de João Batista Medeiros no Instagram @joao_.vaqueiro. Fonte: perfil público do atleta.","https://www.instagram.com/joao_.vaqueiro/"};
            if(n.equals("fernando antonio medeiros bezerra")) return new String[]{"asset:photos/fernando-antonio-medeiros-bezerra.jpg","Foto de perfil pública de Fernando Antonio Medeiros Bezerra no Instagram @fernando_antonio_85. Fonte: perfil público do atleta.","https://www.instagram.com/fernando_antonio_85/"};
            if(n.equals("josé tiago oliveira santos")) return new String[]{"asset:photos/jose-tiago-oliveira-santos.jpg","Foto de perfil pública de José Tiago Oliveira Santos no Instagram @tiago_pb_oficial. Fonte: perfil público do atleta.","https://www.instagram.com/tiago_pb_oficial/"};
            if(n.equals("jose arthur albuquerque costa")) return new String[]{"asset:photos/jose-arthur-albuquerque-costa.jpg","Foto de perfil pública de Jose Arthur Albuquerque Costa no Instagram @j.arthurcoxta. Fonte: perfil público do atleta.","https://www.instagram.com/j.arthurcoxta/"};
            if(n.equals("igor pontes medeiros")) return new String[]{"asset:photos/igor-pontes-medeiros.jpg","Foto de perfil pública de Igor Pontes Medeiros no Instagram @igorratak. Fonte: perfil público do atleta.","https://www.instagram.com/igorratak/"};
            if(n.equals("isis paes da cruz")) return new String[]{"asset:photos/isis-paes-da-cruz.jpg","Foto de perfil pública de Isis Paes da Cruz no Instagram @paes.isis. Fonte: perfil público do atleta.","https://www.instagram.com/paes.isis/"};
            if(n.equals("luzia eduarda santos borba")) return new String[]{"asset:photos/luzia-eduarda-santos-borba.jpg","Foto de perfil pública de Luzia Eduarda Santos Borba no Instagram @eu_luz_. Fonte: perfil público do atleta.","https://www.instagram.com/eu_luz_/"};
            if(n.equals("larissa sousa da silva")) return new String[]{"asset:photos/larissa-sousa-da-silva.jpg","Foto de perfil pública de Larissa Sousa da Silva no Instagram @lary3sousa. Fonte: perfil público do atleta.","https://www.instagram.com/lary3sousa/"};
            if(n.equals("ana carolina duarte ruas custódio")) return new String[]{"asset:photos/ana-carolina-duarte-ruas-custodio.jpg","Foto de perfil pública de Ana Carolina Duarte Ruas Custódio no Instagram @duarteanacarolina23. Fonte: perfil público do atleta.","https://www.instagram.com/duarteanacarolina23/"};
            if(n.equals("thaiani soares da cruz")) return new String[]{"asset:photos/thaiani-soares-da-cruz.jpg","Foto de perfil pública de Thaiani Soares da Cruz no Instagram @thaiatleta_de_goalball. Fonte: perfil público do atleta.","https://www.instagram.com/thaiatleta_de_goalball/"};
            if(n.equals("ana laura niedack")) return new String[]{"asset:photos/ana-laura-niedack.jpg","Foto de perfil pública de Ana Laura Niedack no Instagram @niedackana. Fonte: perfil público do atleta.","https://www.instagram.com/niedackana/"};
            if(n.equals("luzia de alcântara santana lustosa")) return new String[]{"asset:photos/luzia-de-alcantara-santana-lustosa.jpg","Foto de perfil pública de Luzia de Alcântara Santana Lustosa no Instagram @luzia.alcantaraa. Fonte: perfil público do atleta.","https://www.instagram.com/luzia.alcantaraa/"};
            if(n.equals("gessica oliveira do vale")) return new String[]{"asset:photos/gessica-oliveira-do-vale.jpg","Foto de perfil pública de Gessica Oliveira do Vale no Instagram @psi_gessica_oliveiraa. Fonte: perfil público do atleta.","https://www.instagram.com/psi_gessica_oliveiraa/"};
            if(n.equals("izamara vieira da silva")) return new String[]{"asset:photos/izamara-vieira-da-silva.jpg","Foto de perfil pública de Izamara Vieira da Silva no Instagram @izah__silva. Fonte: perfil público do atleta.","https://www.instagram.com/izah__silva/"};
            if(n.equals("carolina aragão santos")) return new String[]{"asset:photos/carolina-aragao-santos.jpg","Foto de perfil pública de Carolina Aragão Santos no Instagram @carolina_goalball. Fonte: perfil público do atleta.","https://www.instagram.com/carolina_goalball/"};
            if(n.equals("sandra custodio martins")) return new String[]{"asset:photos/sandra-custodio-martins.jpg","Foto de perfil pública de Sandra Custodio Martins no Instagram @sandra_atleta_e_massoterapeuta. Fonte: perfil público do atleta.","https://www.instagram.com/sandra_atleta_e_massoterapeuta/"};
            if(n.equals("raquel oliveira lima")) return new String[]{"asset:photos/raquel-oliveira-lima.jpg","Foto de perfil pública de Raquel Oliveira Lima no Instagram @rakeulima. Fonte: perfil público do atleta.","https://www.instagram.com/rakeulima/"};
            if(n.equals("sirlei paula de souza")) return new String[]{"asset:photos/sirlei-paula-de-souza.jpg","Foto de perfil pública de Sirlei Paula de Souza no Instagram @sirleidepaulasouza. Fonte: perfil público do atleta.","https://www.instagram.com/sirleidepaulasouza/"};
            if(n.equals("melany solange olave collao")) return new String[]{"asset:photos/melany-solange-olave-collao.jpg","Foto de perfil pública de Melany Solange Olave Collao no Instagram @melany_collao915. Fonte: perfil público do atleta.","https://www.instagram.com/melany_collao915/"};
            if(n.equals("joselita da rocha dos santos nunes")) return new String[]{"asset:photos/joselita-da-rocha-dos-santos-nunes.jpg","Foto de perfil pública de Joselita da Rocha dos Santos Nunes no Instagram @joselitarocha_s.n. Fonte: perfil público do atleta.","https://www.instagram.com/joselitarocha_s.n/"};
            if(n.equals("sofia massi alves")) return new String[]{"asset:photos/sofia-massi-alves.jpg","Foto de perfil pública de Sofia Massi Alves no Instagram @sofia_massi_. Fonte: perfil público do atleta.","https://www.instagram.com/sofia_massi_/"};
            if(n.equals("maria luiza gomes de souza")) return new String[]{"asset:photos/maria-luiza-gomes-de-souza.jpg","Foto de perfil pública de Maria Luiza Gomes de Souza no Instagram @malu_g_souza. Fonte: perfil público do atleta.","https://www.instagram.com/malu_g_souza/"};
            if(n.equals("clenilva amorim dos santos")) return new String[]{"asset:photos/clenilva-amorim-dos-santos.jpg","Foto de perfil pública de Clenilva Amorim dos Santos no Instagram @clenilvasantos. Fonte: perfil público do atleta.","https://www.instagram.com/clenilvasantos/"};
            if(n.equals("viviane aparecida dos santos")) return new String[]{"asset:photos/viviane-aparecida-dos-santos.jpg","Foto de perfil pública de Viviane Aparecida dos Santos no Instagram @vivianesantos3865. Fonte: perfil público do atleta.","https://www.instagram.com/vivianesantos3865/"};
            if(n.equals("ana júlia soares fernandes")) return new String[]{"asset:photos/ana-julia-soares-fernandes.jpg","Foto de perfil pública de Ana Júlia Soares Fernandes no Instagram @anafernandes_so. Fonte: perfil público do atleta.","https://www.instagram.com/anafernandes_so/"};
            if(n.equals("daniela briel costa")) return new String[]{"asset:photos/daniela-briel-costa.jpg","Foto de perfil pública de Daniela Briel Costa no Instagram @danielabrielcosta. Fonte: perfil público do atleta.","https://www.instagram.com/danielabrielcosta/"};
            if(n.equals("natieli carolina ferreira")) return new String[]{"asset:photos/natieli-carolina-ferreira.jpg","Foto de perfil pública de Natieli Carolina Ferreira no Instagram @natielle.carolina. Fonte: perfil público do atleta.","https://www.instagram.com/natielle.carolina/"};
            if(n.equals("gleyse priscila portioli henrique")) return new String[]{"asset:photos/gleyse-priscila-portioli-henrique.jpg","Foto de perfil pública de Gleyse Priscila Portioli Henrique no Instagram @gleyse_portioli_nutricionista_. Fonte: perfil público do atleta.","https://www.instagram.com/gleyse_portioli_nutricionista_/"};
            if(n.equals("jennifer arazely mamami cheje")) return new String[]{"asset:photos/jennifer-arazely-mamami-cheje.jpg","Foto de perfil pública de Jennifer Arazely Mamami Cheje no Instagram @jenniffermamanicheje. Fonte: perfil público do atleta.","https://www.instagram.com/jenniffermamanicheje/"};
            // Lote mais recente de fotos confirmadas, publicado junto nesta atualização.
            if(n.equals("janaina berud xavier")) return new String[]{"asset:photos/janaina-berud-xavier.jpg","Foto de perfil pública de Janaina Berud Xavier no Instagram @janaina_berud. Fonte: perfil público do atleta.","https://www.instagram.com/janaina_berud/"};
            if(n.equals("taina barros muniz")) return new String[]{"asset:photos/taina-barros-muniz.jpg","Foto de perfil pública de Taina Barros Muniz no Instagram @tainabmuniz. Fonte: perfil público do atleta.","https://www.instagram.com/tainabmuniz/"};
            if(n.equals("sofia bandeira dos santos")) return new String[]{"asset:photos/sofia-bandeira-dos-santos.jpg","Foto de perfil pública de Sofia Bandeira dos Santos no Instagram @sofiabandeira014_. Fonte: perfil público do atleta.","https://www.instagram.com/sofiabandeira014_/"};
            if(n.equals("ana cecilia barcelos")) return new String[]{"asset:photos/ana-cecilia-barcelos.jpg","Foto de perfil pública de Ana Cecilia Barcelos no Instagram @prof_cega. Fonte: perfil público do atleta.","https://www.instagram.com/prof_cega/"};
            if(n.equals("maria luzia ramos lirio")) return new String[]{"asset:photos/maria-luzia-ramos-lirio.jpg","Foto de perfil pública de Maria Luzia Ramos Lirio no Instagram @malu.ramosgoalball. Fonte: perfil público do atleta.","https://www.instagram.com/malu.ramosgoalball/"};
            if(n.equals("tamiris aparecida sinhuri de lima")) return new String[]{"asset:photos/tamiris-aparecida-sinhuri-de-lima.jpg","Foto de perfil pública de Tamiris Aparecida Sinhuri de Lima no Instagram @tamirissinhuri. Fonte: perfil público do atleta.","https://www.instagram.com/tamirissinhuri/"};
            if(n.equals("camila beatriz morinigo mendoza")) return new String[]{"asset:photos/camila-beatriz-morinigo-mendoza.jpg","Foto de perfil pública de Camila Beatriz Morinigo Mendoza no Instagram @camimorinigo26. Fonte: perfil público do atleta.","https://www.instagram.com/camimorinigo26/"};
            if(n.equals("vivas nahuel rodrigo")) return new String[]{"asset:photos/vivas-nahuel-rodrigo.jpg","Foto de perfil pública de Vivas Nahuel Rodrigo no Instagram @nahuel_r_vivas. Fonte: perfil público do atleta.","https://www.instagram.com/nahuel_r_vivas/"};
            if(n.equals("juan roman riquelme francisco leandro da silva")) return new String[]{"asset:photos/juan-roman-riquelme-francisco-leandro-da-silva.jpg","Foto de perfil pública de Juan Roman Riquelme Francisco Leandro da Silva no Instagram @j.riquelmee14. Fonte: perfil público do atleta.","https://www.instagram.com/j.riquelmee14/"};
            if(n.equals("adria rocha santos")) return new String[]{"asset:photos/adria-rocha-santos.jpg","Foto de perfil pública de Adria Rocha Santos no Instagram @adriasantosatleta. Fonte: perfil público do atleta.","https://www.instagram.com/adriasantosatleta/"};
            if(n.equals("washington elvis da silva santos")) return new String[]{"asset:photos/washington-elvis-da-silva-santos.jpg","Foto de perfil pública de Washington Elvis da Silva Santos no Instagram @washingtonelves. Fonte: perfil público do atleta.","https://www.instagram.com/washingtonelves/"};
            if(n.equals("milagros soledad soria poretta")) return new String[]{"asset:photos/milagros-soledad-soria-poretta.jpg","Foto de perfil pública de Milagros Soledad Soria Poretta no Instagram @milagros_porretta. Fonte: perfil público do atleta.","https://www.instagram.com/milagros_porretta/"};
            if(n.equals("alexsander almeida maciel celente")) return new String[]{"asset:photos/alexsander-almeida-maciel-celente.jpg","Foto de perfil pública de Alexsander Almeida Maciel Celente no Instagram @alexgauchooficial. Fonte: perfil público do atleta.","https://www.instagram.com/alexgauchooficial/"};
            if(n.equals("bruno roberto targino pereira")) return new String[]{"asset:photos/bruno-roberto-targino-pereira.jpg","Foto de perfil pública de Bruno Roberto Targino Pereira no Instagram @bruno_roberto_pereira. Fonte: perfil público do atleta.","https://www.instagram.com/bruno_roberto_pereira/"};
            if(n.equals("matheus lima de souza")) return new String[]{"asset:photos/matheus-lima-de-souza.jpg","Foto de perfil pública de Matheus Lima de Souza no Instagram @matheuslimaef. Fonte: perfil público do atleta.","https://www.instagram.com/matheuslimaef/"};
            if(n.equals("barbara sabina santos silva")) return new String[]{"asset:photos/barbara-sabina-santos-silva.jpg","Foto de perfil pública de Barbara Sabina Santos Silva no Instagram @bah_sabina. Fonte: perfil público do atleta.","https://www.instagram.com/bah_sabina/"};
            if(n.equals("ediléia heidemann warmling")) return new String[]{"asset:photos/edileia-heidemann-warmling.jpg","Foto de perfil pública de Ediléia Heidemann Warmling no Instagram @edileiahw. Fonte: perfil público do atleta.","https://www.instagram.com/edileiahw/"};
            if(n.equals("patricia machado")) return new String[]{"asset:photos/patricia-machado.jpg","Foto de perfil pública de Patricia Machado no Instagram @_pathymachado. Fonte: perfil público do atleta.","https://www.instagram.com/_pathymachado/"};
            if(n.equals("zulmara kuskoski andrade")) return new String[]{"asset:photos/zulmara-kuskoski-andrade.jpg","Foto de perfil pública de Zulmara Kuskoski Andrade no Instagram @zulmaraandrade. Fonte: perfil público do atleta.","https://www.instagram.com/zulmaraandrade/"};
            if(n.equals("gabriel davi santos sousa")) return new String[]{"asset:photos/gabriel-davi-santos-sousa.jpg","Foto de perfil pública de Gabriel Davi Santos Sousa no Instagram @gabriel_davi25. Fonte: perfil público do atleta.","https://www.instagram.com/gabriel_davi25/"};
            if(n.equals("gustavo de souza vieira")) return new String[]{"asset:photos/gustavo-de-souza-vieira.jpg","Foto de perfil pública de Gustavo de Souza Vieira no Instagram @gu.goalball. Fonte: perfil público do atleta.","https://www.instagram.com/gu.goalball/"};
            if(n.equals("wendel amaral de magalhães")) return new String[]{"asset:photos/wendel-amaral-de-magalhaes.jpg","Foto de perfil pública de Wendel Amaral de Magalhães no Instagram @wendel_amaral45. Fonte: perfil público do atleta.","https://www.instagram.com/wendel_amaral45/"};
            if(n.equals("maria eduarda cain peinhopf")) return new String[]{"asset:photos/maria-eduarda-cain-peinhopf.jpg","Foto de perfil pública de Maria Eduarda Cain Peinhopf no Instagram @mariapeinhopf. Fonte: perfil público do atleta.","https://www.instagram.com/mariapeinhopf/"};
            if(n.equals("matheus duarte ambrósio")) return new String[]{"asset:photos/matheus-duarte-ambrosio.jpg","Foto de perfil pública de Matheus Duarte Ambrósio no Instagram @matheus_duarte__. Fonte: perfil público do atleta.","https://www.instagram.com/matheus_duarte__/"};
            if(n.equals("lorena dos santos batista")) return new String[]{"asset:photos/lorena-dos-santos-batista.jpg","Foto de perfil pública de Lorena dos Santos Batista no Instagram @loreatleta23. Fonte: perfil público do atleta.","https://www.instagram.com/loreatleta23/"};
            if(n.equals("stephany lisboa santa rita")) return new String[]{"asset:photos/stephany-lisboa-santa-rita.jpg","Foto de perfil pública de Stephany Lisboa Santa Rita no Instagram @stephany.lisboa.925. Fonte: perfil público do atleta.","https://www.instagram.com/stephany.lisboa.925/"};
            if(n.equals("bruna maria guedes fernandes santos")) return new String[]{"asset:photos/bruna-maria-guedes-fernandes-santos.jpg","Foto de perfil pública de Bruna Maria Guedes Fernandes Santos no Instagram @_bruna_maria_09. Fonte: perfil público do atleta.","https://www.instagram.com/_bruna_maria_09/"};
            if(n.equals("michelle caroline da silva gomes")) return new String[]{"asset:photos/michelle-caroline-da-silva-gomes.jpg","Foto de perfil pública de Michelle Caroline da Silva Gomes no Instagram @michelle.carolinne.gomes. Fonte: perfil público do atleta.","https://www.instagram.com/michelle.carolinne.gomes/"};
            if(n.equals("letícia dos santos silva")) return new String[]{"asset:photos/leticia-dos-santos-silva.jpg","Foto de perfil pública de Letícia dos Santos Silva no Instagram @lettyciasantosoficial. Fonte: perfil público do atleta.","https://www.instagram.com/lettyciasantosoficial/"};
            if(n.equals("ione de jesus pereira")) return new String[]{"asset:photos/ione-de-jesus-pereira.jpg","Foto de perfil pública de Ione de Jesus Pereira no Instagram @ione14pereira. Fonte: perfil público do atleta.","https://www.instagram.com/ione14pereira/"};
            if(n.equals("adriele helmer de souza")) return new String[]{"asset:photos/adriele-helmer-de-souza.jpg","Foto de perfil pública de Adriele Helmer de Souza no Instagram @dri.helmer. Fonte: perfil público do atleta.","https://www.instagram.com/dri.helmer/"};
            if(n.equals("tania maria barbosa xavier neves")) return new String[]{"asset:photos/tania-maria-barbosa-xavier-neves.jpg","Foto de perfil pública de Tania Maria Barbosa Xavier Neves no Instagram @taniamariabarbosaxavier. Fonte: perfil público do atleta.","https://www.instagram.com/taniamariabarbosaxavier/"};
            if(n.equals("simine de fatima skura")) return new String[]{"asset:photos/simine-de-fatima-skura.jpg","Foto de perfil pública de Simine de Fatima Skura no Instagram @simoneskura. Fonte: perfil público do atleta.","https://www.instagram.com/simoneskura/"};
            if(n.equals("kênia luara damásio da silva")) return new String[]{"asset:photos/kenia-luara-damasio-da-silva.jpg","Foto de perfil pública de Kênia Luara Damásio da Silva no Instagram @kikisilva_oficial. Fonte: perfil público do atleta.","https://www.instagram.com/kikisilva_oficial/"};
            if(n.equals("ariana feitosa leite")) return new String[]{"asset:photos/ariana-feitosa-leite.jpg","Foto de perfil pública de Ariana Feitosa Leite no Instagram @arifleite. Fonte: perfil público do atleta.","https://www.instagram.com/arifleite/"};
            if(n.equals("pérscilla fuckner schneider")) return new String[]{"asset:photos/perscilla-fuckner-schneider.jpg","Foto de perfil pública de Pérscilla Fuckner Schneider no Instagram @perscilla. Fonte: perfil público do atleta.","https://www.instagram.com/perscilla/"};
            if(n.equals("catia regina pereira")) return new String[]{"asset:photos/catia-regina-pereira.jpg","Foto de perfil pública de Catia Regina Pereira no Instagram @catiaregina249. Fonte: perfil público do atleta.","https://www.instagram.com/catiaregina249/"};
            if(n.equals("tiago oliveira de lima")) return new String[]{"asset:photos/tiago-oliveira-de-lima.jpg","Foto de perfil pública de Tiago Oliveira de Lima no Instagram @tiago_lima2203. Fonte: perfil público do atleta.","https://www.instagram.com/tiago_lima2203/"};
            if(n.equals("gesualdo rodrigo dos santos")) return new String[]{"asset:photos/gesualdo-rodrigo-dos-santos.jpg","Foto de perfil pública de Gesualdo Rodrigo dos Santos no Instagram @gesualdoatleta21. Fonte: perfil público do atleta.","https://www.instagram.com/gesualdoatleta21/"};
            if(n.equals("ana beatriz da conceição gomes")) return new String[]{"asset:photos/ana-beatriz-da-conceicao-gomes.jpg","Foto de perfil pública de Ana Beatriz da Conceição Gomes no Instagram @anabeatriz12gomes. Fonte: perfil público do atleta.","https://www.instagram.com/anabeatriz12gomes/"};
            if(n.equals("marcus vinicius ribeiro antunes robim")) return new String[]{"asset:photos/marcus-vinicius-ribeiro-antunes-robim.jpg","Foto de perfil pública de Marcus Vinicius Ribeiro Antunes Robim no Instagram @marcusrobim. Fonte: perfil público do atleta.","https://www.instagram.com/marcusrobim/"};
            if(n.equals("diego fernando dos reis moreti")) return new String[]{"asset:photos/diego-fernando-dos-reis-moreti.jpg","Foto de perfil pública de Diego Fernando dos Reis Moreti no Instagram @diegof.moreti. Fonte: perfil público do atleta.","https://www.instagram.com/diegof.moreti/"};
            if(n.equals("arnaldo lucas gois neres")) return new String[]{"asset:photos/arnaldo-lucas-gois-neres.jpg","Foto de perfil pública de Arnaldo Lucas Gois Neres no Instagram @arnaldo_lucas_. Fonte: perfil público do atleta.","https://www.instagram.com/arnaldo_lucas_/"};
            if(n.equals("fernandes dantas de lima")) return new String[]{"asset:photos/fernandes-dantas-de-lima.jpg","Foto de perfil pública de Fernandes Dantas de Lima no Instagram @fernades_dantas_. Fonte: perfil público do atleta.","https://www.instagram.com/fernades_dantas_/"};
            if(n.equals("rodrigo reis dos santos")) return new String[]{"asset:photos/rodrigo-reis-dos-santos.jpg","Foto de perfil pública de Rodrigo Reis dos Santos no Instagram @reiskbca. Fonte: perfil público do atleta.","https://www.instagram.com/reiskbca/"};
            if(n.equals("lislaine nathane dos santos")) return new String[]{"asset:photos/lislaine-nathane-dos-santos.jpg","Foto de perfil pública de Lislaine Nathane dos Santos no Instagram @lisnathane. Fonte: perfil público do atleta.","https://www.instagram.com/lisnathane/"};
            if(n.equals("sebastião candido dos santos")) return new String[]{"asset:photos/sebastiao-candido-dos-santos.jpg","Foto de perfil pública de Sebastião Candido dos Santos no Instagram @sebastiaocandido80. Fonte: perfil público do atleta.","https://www.instagram.com/sebastiaocandido80/"};
            if(n.equals("délio josé ribeiro junior")) return new String[]{"asset:photos/delio-jose-ribeiro-junior.jpg","Foto de perfil pública de Délio José Ribeiro Junior no Instagram @junior8.3. Fonte: perfil público do atleta.","https://www.instagram.com/junior8.3/"};
            if(n.equals("thiago carlos leite")) return new String[]{"asset:photos/thiago-carlos-leite.jpg","Foto de perfil pública de Thiago Carlos Leite no Instagram @thyagocarlosleite. Fonte: perfil público do atleta.","https://www.instagram.com/thyagocarlosleite/"};
            if(n.equals("alexsandro batista dos santos")) return new String[]{"asset:photos/alexsandro-batista-dos-santos.jpg","Foto de perfil pública de Alexsandro Batista dos Santos no Instagram @batista.aleex. Fonte: perfil público do atleta.","https://www.instagram.com/batista.aleex/"};
            if(n.equals("cristofer ricardo luiz camargo")) return new String[]{"asset:photos/cristofer-ricardo-luiz-camargo.jpg","Foto de perfil pública de Cristofer Ricardo Luiz Camargo no Instagram @cristofercamargo07. Fonte: perfil público do atleta.","https://www.instagram.com/cristofercamargo07/"};
            if(n.equals("keila cristina oliveira dos santos")) return new String[]{"asset:photos/keila-cristina-oliveira-dos-santos.jpg","Foto de perfil pública de Keila Cristina Oliveira dos Santos no Instagram @keilasantos509. Fonte: perfil público do atleta.","https://www.instagram.com/keilasantos509/"};
            if(n.equals("andrea conceição duarte")) return new String[]{"asset:photos/andrea-conceicao-duarte.jpg","Foto de perfil pública de Andrea Conceição Duarte no Instagram @duarte6646. Fonte: perfil público do atleta.","https://www.instagram.com/duarte6646/"};
            if(n.equals("jean cesar felix moureira")) return new String[]{"asset:photos/jean-cesar-felix-moureira.jpg","Foto de perfil pública de Jean Cesar Felix Moureira no Instagram @jecesar21. Fonte: perfil público do atleta.","https://www.instagram.com/jecesar21/"};
            if(n.equals("javier serrato calero")) return new String[]{"asset:photos/javier-serrato-calero.jpg","Foto de perfil pública de Javier Serrato Calero no Instagram @javi8sc. Fonte: perfil público do atleta.","https://www.instagram.com/javi8sc/"};
            if(n.equals("marcio augusto mariano de carvalho")) return new String[]{"asset:photos/marcio-augusto-mariano-de-carvalho.jpg","Foto de perfil pública de Marcio Augusto Mariano de Carvalho no Instagram @gbmarcio_augusto. Fonte: perfil público do atleta.","https://www.instagram.com/gbmarcio_augusto/"};
            if(n.equals("ana isabella coura rocha")) return new String[]{"asset:photos/ana-isabella-coura-rocha.jpg","Foto de Ana Isabella Coura Rocha em arte oficial da APEBH (@apebh), Melhor Jogadora Sub-23 do Regional Sudeste I 2026. Fonte: post oficial da equipe.","https://www.instagram.com/bela_pvd2008/"};
            return null;
        }
    }
    static class Team {
        String name; int strength; Player[] starters; Player[] reserves; String coach;
        Team(String n,int s,String coach,Player[] st,Player[] re){name=n;strength=s;this.coach=coach;starters=st;reserves=re;}
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private TextView screen;
    private TextToSpeech tts;
    private boolean ttsReady=false;
    private final Queue<String[]> speechQueue = new ArrayDeque<>();
    private boolean speaking=false;
    private long speakingSince=0;
    private State watchdogState=null; private long watchdogStateSince=0; private String watchdogOnlineKey=""; private long watchdogOnlineSince=0;
    private State state=State.MENU_COMPETITION;
    private State stateBeforePause=State.MENU_COMPETITION;

    // Atualização automática ativada: JSON estável no repositório público do jogo.
    // Formato: {"versionCode":15,"apkUrl":"https://.../jogo-de-goalball.apk"}
    private static final int APP_VERSION_CODE=49; // código interno; nome público é 2027
    private static final String APP_VERSION_NAME="2027";
    private static final String UPDATE_MANIFEST_URL="https://raw.githubusercontent.com/toddynhogoalball2009-spec/jogo-goalball/main/update.json";
    // v23: download dentro do jogo, com porcentagem falada e escrita.
    private int updateProgressPercent=0;
    private int updateLastSpokenPercent=-1;
    private int updateOptionIndex2=0;
    private String updateStatusText="";
    private String updateErrorText="";
    private volatile boolean updateDownloadCancelled=false;
    private volatile HttpURLConnection updateConnection=null;
    private java.io.File downloadedUpdateFile=null;
    private boolean updateRetryInstall=false;
    private String updateMenuBuiltFor="";
    private int updateInstallTick=0;
    private boolean updateInstallerOpened=false;
    private final Runnable updateInstallTicker=new Runnable(){
        @Override public void run(){
            if(state!=State.UPDATE_INSTALLING) return;
            updateInstallTick++;
            updateStatusText="Instalando a versão "+pendingUpdateName+". Aguarde"+".".repeat(1+(updateInstallTick%3))+" Não feche o jogo.";
            updateScreen();
            if(updateInstallTick%4==0) sayNow(Speaker.NARRATOR,"Instalando. Aguarde.");
            handler.postDelayed(this,1000);
        }
    };
    // Aviso de atualização na abertura (v18), igual a outros aplicativos e jogos.
    private final String[] updateOptions={"Cancelar","Atualizar"};
    private int updateOptionIndex=0;
    private int pendingUpdateVersion=0;
    private String pendingUpdateName="";
    private String pendingUpdateUrl="";
    private State stateBeforeUpdatePrompt=State.MENU_COMPETITION;
    private boolean startupUpdateCheckStarted=false;
    private boolean updatePromptShown=false;
    private boolean introShown=false;
    private final String[] competitions={"Campeonato Brasileiro Série A dois mil e vinte e sete","Campeonato Brasileiro Série B dois mil e vinte e sete","Regional Centro-Norte","Regional Sudeste 1","Regional Sudeste 2","Regional Sul","Regional Nordeste","Seleção Brasileira","Mundial principal","Mundial Juvenil","Paralimpíada","Jogos Juvenis da CBDV","Desafio de Seleções do CPB","Jogar online","Escolher jogador ou jogar com meu nome","Masculino ou feminino nas mesas online","Atualizar jogo","Trocar jogador atual"};
    private final String[] competitionInfo={
        "Campeonato Brasileiro Série A, temporada dois mil e vinte e sete. O Capital CETEFE foi campeão da Série B em dois mil e vinte e seis e a URECE foi vice; os dois subiram para a Série A. ADEVIRN e AMACAP caíram para a Série B. Os grupos de dois mil e vinte e sete ainda não foram publicados pela CBDV. No formato de dois mil e vinte e seis, o masculino tinha doze times em três grupos de quatro, e os oito melhores iam para as quartas de final. Só clubes da elite, nada de seleção aqui.",
        "Campeonato Brasileiro Série B, temporada dois mil e vinte e sete. Só clubes da Série B. O Capital CETEFE não está mais aqui, porque subiu para a Série A.",
        "Regional Centro-Norte. Só clubes do Distrito Federal, Goiás, Mato Grosso e Mato Grosso do Sul.",
        "Regional Sudeste Um. Só clubes de Minas Gerais, Rio de Janeiro e Espírito Santo.",
        "Regional Sudeste Dois. Só clubes do estado de São Paulo.",
        "Regional Sul. Só clubes do Paraná, Santa Catarina e Rio Grande do Sul.",
        "Regional Nordeste. Só clubes do Nordeste.",
        "Seleção Brasileira. Você joga com o Brasil de base ou principal, contra seleções de outros países.",
        "Mundial principal. Seleções adultas de países, nível mais alto do mundo, com os países do Mundial de Hangzhou de dois mil e vinte e seis.",
        "Mundial Juvenil. Seleções de base de países, com o Brasil de base e os países do Mundial de Jovens de Astana de dois mil e vinte e seis. É diferente do Mundial principal.",
        "Paralimpíada. Só seleções de países, com as oito seleções masculinas dos Jogos Paralímpicos de Paris de dois mil e vinte e quatro: Japão, Ucrânia, Brasil, China, Irã, Estados Unidos, França e Egito.",
        "Jogos Juvenis da CBDV. Seleções regionais juvenis do Brasil, com elencos reais de dois mil e vinte e seis.",
        "Desafio de Seleções do CPB. Brasil contra seleções de outros países, clima de preparação paralímpica.",
        "Jogar online. Conta com nome de usuário e senha, igual Play Um e Game Lounge. Criar mesa, entrar em uma mesa vendo se está aberta ou ocupada, jogadores conectados, meus amigos, chat da sala principal com voz ao vivo ou texto e adicionar bot na sua mesa. Masculino ou feminino é escolhido já dentro da mesa.",
        "Escolher jogador: escolha um time e uma pessoa real daquele elenco para jogar como ela em quadra. Ou jogue com o seu nome de usuário.",
        "Masculino ou feminino: no offline a escolha é na hora de começar a jogar; no online, já dentro da mesa.",
        "Atualizar jogo. Verifica se tem versão nova, baixa e abre o instalador para instalar por cima, mantendo o nome do jogador.",
        "Trocar o nome do jogador atual neste aparelho. Cada pessoa cria o próprio perfil neste celular."
    };
    private final List<Team> serieA=new ArrayList<>(), serieB=new ArrayList<>();
    private final List<Team> regCentroNorte=new ArrayList<>(), regSudeste1=new ArrayList<>(), regSudeste2=new ArrayList<>(), regSul=new ArrayList<>(), regNordeste=new ArrayList<>();
    private final List<Team> countries=new ArrayList<>();
    private final List<Team> seniorCountries=new ArrayList<>(), paralympicCountries=new ArrayList<>();
    private final List<Team> brazilTeams=new ArrayList<>();
    private final List<Team> regionalYouth=new ArrayList<>();
    // Categoria feminina (v12): elencos reais CBDV/CPB/IBSA 2026; onde falta nome, só time e posição.
    private final List<Team> fSerieA=new ArrayList<>(), fSerieB=new ArrayList<>();
    private final List<Team> fRegCentroNorte=new ArrayList<>(), fRegSudeste1=new ArrayList<>(), fRegSudeste2=new ArrayList<>(), fRegSul=new ArrayList<>(), fRegNordeste=new ArrayList<>();
    private final List<Team> fCountries=new ArrayList<>(), fSeniorCountries=new ArrayList<>(), fParalympicCountries=new ArrayList<>();
    private final List<Team> fBrazilTeams=new ArrayList<>(), fRegionalYouth=new ArrayList<>();
    private String playerName="Jogador";
    private boolean hasSavedPlayer=false;
    private int playerOptionIndex=0, letterIndex=0;
    private String builtName="";
    private final String[] playerOptions={"Escrever meu nome no teclado normal","Montar meu nome letra por letra","Jogador","Atleta","Craque","Capitão"};
    private final String letters="ABCDEFGHIJKLMNOPQRSTUVWXYZ ";
    private int competitionIndex=0, teamIndex=0, opponentIndex=1, teamChoiceIndex=0;
    // Menu principal (v19): Jogar online logo no começo, bem falado, sem procurar.
    private int mainMenuIndex=0;
    private final String[] mainMenuOptions={"Jogar online","Jogar offline, competições","Escolher jogador ou jogar com meu nome","Configurações","Trocar jogador atual"};
    private int settingsIndex=0;
    private boolean vibrationEnabled=true;
    private int refereeVolumePercent=100, crowdVolumePercent=100, ballVolumePercent=100;
    private float refereeVolumeFactor(){ return refereeVolumePercent/100f; }
    private float crowdVolumeFactor(){ return crowdVolumePercent/100f; }
    // Bola nunca muda: volume salvo em 0 (ciclo antigo das configurações)
    // apagava guizo, gravação e reserva de uma vez no arremesso. Piso audível
    // e ciclo sem zero; pan aprovado e defesa não mudam.
    private float ballVolumeFactor(){ return Math.max(0.35f,ballVolumePercent/100f); }
    private int nextBallVolumePercent(int value){ return value<=25?100:value-25; }
    private int normalizeVolumePercent(int value){ return Math.max(0,Math.min(100,Math.round(value/25f)*25)); }
    private int nextVolumePercent(int value){ return value<=0?100:value-25; }
    private void saveVolumeSettings(){ try{ getSharedPreferences("goalball",MODE_PRIVATE).edit().putInt("refereeVolumePercent",refereeVolumePercent).putInt("crowdVolumePercent",crowdVolumePercent).putInt("ballVolumePercent",ballVolumePercent).apply(); }catch(Exception ignored){} }
    private String aboutGameText(){ return "Sobre o jogo. Jogo de Goalball, versão dois mil e vinte e sete. Foi criado pelo Kauã Mendes. Feito para jogar ouvindo, com menus acessíveis, competições, times e atletas reais, jogo offline e mesas online. Créditos: bola do Bryan, gol, torcida e árbitro; apito real de SpliceSound; fotos públicas dos atletas com crédito na tela."; }
    private String[] settingsOptions(){ return new String[]{"Vibração "+(vibrationEnabled?"ligada":"desligada"),"Volume do árbitro: "+refereeVolumePercent+" por cento. Toque para mudar","Volume da torcida: "+crowdVolumePercent+" por cento. Toque para mudar","Volume da bola: "+ballVolumePercent+" por cento. Toque para mudar","Sobre o jogo","Atualizar jogo","Voltar ao menu principal"}; }
    // Escolher deslizando nos menus (v19): desliza passa opções falando cada uma;
    // tocar duas vezes escolhe. Na hora de jogar, controles continuam os mesmos.
    private float menuTouchX=0, menuTouchY=0, menuSwipeAnchorX=0, menuSwipeAnchorY=0;
    private boolean menuTouchDown=false, menuSwiped=false, shortMenuSpeech=false;
    private long lastMenuTapUpAt=0;
    private Runnable pendingMenuTap=null;
    private int categoryIndex=0; // 0 masculino, 1 feminino
    private int modeIndex=0; // 0 nome de usuário, 1 escolher jogador/pessoa real
    private int personIndex=0;
    private String chosenPersonName="";
    // Mesa da partida (pedido de Kauã em 17/12/2026, ~18:35): jogar com os
    // três titulares ou só com um e o tempo da partida ficam NA MESA, na hora
    // de jogar, nunca nas Configurações. Bug corrigido: antes a escolha ficava
    // salva nas Configurações (soloScenario) e era reaproveitada sem a pessoa
    // ver — no modo nome de usuário a tela de cenário nem aparecia e, no
    // online, a opção não criava companheiro nenhum (só entrava quem já estava
    // sentado na mesa), então mesmo escolhendo três entrava só a pessoa
    // escolhida sozinha. Agora cada partida abre a mesa com os três titulares
    // como padrão, a escolha vale só para aquela partida e, no online, o dono
    // da mesa completa os lugares vazios com titulares companheiros.
    private int scenarioIndex=0; // cursor na mesa offline (0..3)
    private boolean soloScenario=false;
    private int soloMySlot=1, soloOppSlot=1;
    private String mesaWho(){ return modeIndex==1&&!chosenPersonName.trim().isEmpty()?chosenPersonName:playerName; }
    private String[] mesaOptions(){
        return new String[]{
            (soloScenario?"":"Escolhido: ")+"Jogar com os três titulares do meu time, você e dois companheiros em quadra",
            (soloScenario?"Escolhido: ":"")+"Jogar só com um: "+mesaWho()+", sem companheiros",
            "Tempo da partida: "+matchDurationLabel()+". Toque para mudar",
            "Começar partida: "+(soloScenario?"jogar só com um":"jogar com os três titulares do meu time")+", tempo "+matchDurationLabel()};
    }
    private String scenarioOptionLabel(int i){ String[] o=mesaOptions(); return o[Math.max(0,Math.min(i,o.length-1))]; }
    // Tempos falados por Kauã: cinco minutos; doze minutos normal (dois tempos
    // de doze); dois minutos de cada tempo; mantidos trinta e doze segundos.
    private int matchDurationIndex=1;
    private final String[] matchDurationLabels={"cinco minutos","doze minutos normal, dois tempos de doze minutos","dois minutos de cada tempo","trinta segundos","doze segundos"};
    private final int[] matchDurationHalfSeconds={5*60,12*60,2*60,30,12};
    private final int[] matchDurationHalves={1,2,2,1,1};
    private int matchDurationIdx(){ return Math.max(0,Math.min(matchDurationIndex,matchDurationLabels.length-1)); }
    private String matchDurationLabel(){ return matchDurationLabels[matchDurationIdx()]; }
    private String matchDurationLabelFor(int idx){ return matchDurationLabels[Math.max(0,Math.min(idx,matchDurationLabels.length-1))]; }
    private int matchHalfSecondsFor(int idx){ return matchDurationHalfSeconds[Math.max(0,Math.min(idx,matchDurationHalfSeconds.length-1))]; }
    private int matchHalvesFor(int idx){ return matchDurationHalves[Math.max(0,Math.min(idx,matchDurationHalves.length-1))]; }
    private void saveMatchOptions(){ try{ getSharedPreferences("goalball",MODE_PRIVATE).edit().putInt("matchDurationIndexV2",matchDurationIndex).remove("soloScenario").apply(); }catch(Exception ignored){} }
    private boolean matchClockStarted=false, matchTimeExpired=false;
    private int matchClockHalf=1;
    private boolean matchIntervalAnnounced=false, matchClockInInterval=false;
    private long matchClockDeadlineAt=0, matchClockRemainingMs=0;
    private final Runnable matchIntervalResume=new Runnable(){
        @Override public void run(){
            if(state==State.PAUSED||state==State.FINISHED||isMenu()) return;
            matchClockInInterval=false;
            matchClockRemainingMs=matchHalfSecondsFor(matchDurationIndex)*1000L;
            matchClockDeadlineAt=System.currentTimeMillis()+matchClockRemainingMs;
            handler.removeCallbacks(matchClockTimeout);
            handler.postDelayed(matchClockTimeout,matchClockRemainingMs);
            say(Speaker.NARRATOR,"Começa o segundo tempo. Relógio ligado: "+matchDurationLabel()+". Placar: "+scoreText()+".");
        }
    };
    private final Runnable matchClockTimeout=new Runnable(){
        @Override public void run(){
            if(!matchClockStarted||state==State.PAUSED||state==State.FINISHED||isMenu()) return;
            if(matchHalvesFor(matchDurationIndex)==2&&matchClockHalf==1&&!matchIntervalAnnounced){
                matchIntervalAnnounced=true; matchClockHalf=2; half=2; matchClockInInterval=true;
                whistleLong(2); crowd(1500);
                say(Speaker.NARRATOR,"Fim do primeiro tempo. Intervalo entre os tempos. "+scoreText()+". Troca de lado das equipes. Mesa de controle confirma o placar.");
                sayRefereeCommand("Equipment check.",VoiceBank.REFEREE_EQUIPMENT_CHECK);
                say(Speaker.NARRATOR,"Árbitro confere vendas e equipamentos antes do segundo tempo. Relógio congelado no intervalo.");
                maybeSubstitutions(true);
                handler.removeCallbacks(matchIntervalResume);
                handler.postDelayed(matchIntervalResume,4500);
                return;
            }
            matchTimeExpired=true;
            say(Speaker.NARRATOR,"Tempo esgotado. Acabou o tempo da partida de "+matchDurationLabel()+".");
            finishMatch();
        }
    };
    private void startMatchClock(){
        if(matchClockStarted) return;
        matchClockStarted=true; matchTimeExpired=false; matchClockHalf=1; matchIntervalAnnounced=false; matchClockInInterval=false;
        matchClockRemainingMs=matchHalfSecondsFor(matchDurationIndex)*1000L;
        matchClockDeadlineAt=System.currentTimeMillis()+matchClockRemainingMs;
        handler.removeCallbacks(matchClockTimeout);
        handler.postDelayed(matchClockTimeout,matchClockRemainingMs);
        say(Speaker.NARRATOR,"Relógio da partida ligado: "+matchDurationLabel()+(matchHalvesFor(matchDurationIndex)==2?", primeiro tempo.":"."));
    }
    private void pauseMatchClock(){
        pauseOnlineClock();
        if(!matchClockStarted||matchTimeExpired) return;
        if(matchClockInInterval){ handler.removeCallbacks(matchIntervalResume); return; }
        matchClockRemainingMs=Math.max(0,matchClockDeadlineAt-System.currentTimeMillis());
        handler.removeCallbacks(matchClockTimeout);
    }
    private void resumeMatchClock(){
        resumeOnlineClock();
        if(!matchClockStarted||matchTimeExpired||state==State.FINISHED) return;
        if(matchClockInInterval){ handler.removeCallbacks(matchIntervalResume); handler.postDelayed(matchIntervalResume,1200); return; }
        matchClockDeadlineAt=System.currentTimeMillis()+Math.max(0,matchClockRemainingMs);
        handler.removeCallbacks(matchClockTimeout);
        handler.postDelayed(matchClockTimeout,Math.max(0,matchClockRemainingMs));
    }
    private void stopMatchClock(){
        handler.removeCallbacks(matchClockTimeout);
        handler.removeCallbacks(matchIntervalResume);
        matchClockStarted=false; matchClockDeadlineAt=0; matchClockRemainingMs=0;
        matchClockHalf=1; matchIntervalAnnounced=false; matchClockInInterval=false;
        stopOnlineClock();
    }
    // Relógio da mesa online: quem manda é o dono da mesa; o fim do tempo é
    // anunciado no evento para todo mundo, com intervalo e placar.
    private boolean onlineSolo=false;
    private int onlineMatchDurationIndex=1;
    private boolean onlineClockRunning=false, onlineHalfExpired=false, onlineTimeExpired=false;
    private long onlineClockDeadlineAt=0, onlineClockRemainingMs=0;
    private final Runnable onlineClockTimeout=new Runnable(){
        @Override public void run(){
            if(!onlineClockRunning||!iAmHost||currentTable==null) return;
            if(matchHalvesFor(onlineMatchDurationIndex)==2&&currentTable.optInt("half",1)==1&&!onlineHalfExpired&&!onlineTimeExpired){
                onlineHalfExpired=true;
                say(Speaker.NARRATOR,"O relógio do primeiro tempo acabou. O intervalo é anunciado no fim deste lance.");
            } else {
                onlineTimeExpired=true;
                say(Speaker.NARRATOR,"Tempo esgotado no relógio da mesa. O fim da partida é anunciado no fim deste lance, com o placar.");
            }
        }
    };
    private void scheduleOnlineClock(){
        stopOnlineClock();
        if(!iAmHost) return;
        onlineClockRunning=true; onlineHalfExpired=false; onlineTimeExpired=false;
        onlineClockRemainingMs=matchHalfSecondsFor(onlineMatchDurationIndex)*1000L;
        onlineClockDeadlineAt=System.currentTimeMillis()+onlineClockRemainingMs;
        handler.postDelayed(onlineClockTimeout,onlineClockRemainingMs);
    }
    private void scheduleOnlineSecondHalfClock(){
        handler.removeCallbacks(onlineClockTimeout);
        onlineHalfExpired=false; onlineTimeExpired=false;
        if(!iAmHost){ onlineClockRunning=false; return; }
        onlineClockRunning=true;
        onlineClockRemainingMs=matchHalfSecondsFor(onlineMatchDurationIndex)*1000L;
        onlineClockDeadlineAt=System.currentTimeMillis()+onlineClockRemainingMs;
        handler.postDelayed(onlineClockTimeout,onlineClockRemainingMs);
    }
    private void pauseOnlineClock(){
        if(!onlineClockRunning||!iAmHost) return;
        onlineClockRemainingMs=Math.max(0,onlineClockDeadlineAt-System.currentTimeMillis());
        handler.removeCallbacks(onlineClockTimeout);
    }
    private void resumeOnlineClock(){
        if(!onlineClockRunning||!iAmHost||onlineTimeExpired) return;
        onlineClockDeadlineAt=System.currentTimeMillis()+Math.max(0,onlineClockRemainingMs);
        handler.removeCallbacks(onlineClockTimeout);
        handler.postDelayed(onlineClockTimeout,Math.max(0,onlineClockRemainingMs));
    }
    private void stopOnlineClock(){
        handler.removeCallbacks(onlineClockTimeout);
        onlineClockRunning=false; onlineHalfExpired=false; onlineTimeExpired=false;
        onlineClockDeadlineAt=0; onlineClockRemainingMs=0;
    }
    private Player myDefenderAt(int zone){ return soloScenario?myLineup[soloMySlot]:myLineup[zone]; }
    private Player oppDefenderAt(int zone){ return soloScenario?oppLineup[soloOppSlot]:oppLineup[zone]; }
    private final String[] categoryOptions={"Masculino","Feminino"};
    private final String[] modeOptions={"Jogar com meu nome de usuário","Escolher jogador"};
    private long lastTouchAt=0;
    private final Runnable idleRepeat=new Runnable(){
        @Override public void run(){
            if(isMenu() && !isTalkBackOn() && ttsReady && !speaking){
                say(Speaker.NARRATOR,currentMenuPrompt()+" Deslize o dedo para passar as opções, toque duas vezes para escolher. Ou toque na esquerda ou na direita para trocar e no centro para confirmar.");
            } else if((state==State.ATTACK||state==State.PRACTICE_ATTACK) && ttsReady && !speaking){
                say(Speaker.NARRATOR,counterAttackMine?"Contra-ataque! Rápido: deslize para o lado para bola lisa, ou toque no canto para bola quicada, antes que a defesa deles se arrume!":"Sua vez de atacar. "+attackHowTo());
            }
            if(isMenu()||state==State.ATTACK||state==State.PRACTICE_ATTACK) handler.postDelayed(this,6000);
        }
    };
    private Team myTeam, opponent;
    private int myScore=0, oppScore=0, turn=0, half=1;
    private final int totalTurns=24;
    private int defenseSide=1;
    private int defensePosition=4; // posição numerada da quadra (1 a 6) onde a bola vem
    private final java.util.Set<String> announcedPlayers=new java.util.HashSet<>();
    private int practiceDefenseSide=1;
    private int practiceDefenseStep=0;
    private final int[] practiceDefenseOrder={0,1,2};
    private double attackForceBonus=0;
    private int throwForce=1; // 0 fraca, 1 média, 2 forte (deslizamento no arremesso)
    private int oppThrowForce=1;
    private int throwType=1; // 0 bola lisa (deslizar p/ lado), 1 bola quicada (tocar)
    private int oppThrowType=1;
    private int practiceDefenseType=0;
    private float touchDownX=0, touchDownY=0;
    private boolean attackTouchDown=false;
    private Runnable pendingAttackThrow=null;
    // Arremesso rápido como antes (Kauã, 18/12/2026): o toque responde no
    // dedo, sem esperar soltar a tela. Toque simples dispara em 200 ms
    // ainda com o dedo na tela; deslizar dispara na hora que cruza o
    // limite; soltar antes também dispara na hora.
    private void cancelPendingAttackThrow(){
        if(pendingAttackThrow!=null){ handler.removeCallbacks(pendingAttackThrow); pendingAttackThrow=null; }
    }
    private void fireAttackTouch(float dx,float dy,float w,float h){
        cancelPendingAttackThrow();
        if(!attackTouchDown) return;
        attackTouchDown=false; lastTouchAt=System.currentTimeMillis();
        float threshold=Math.max(56f,h*0.05f);
        float sideThreshold=Math.max(56f,w*0.10f);
        throwForce=dy>threshold?2:(dy<-threshold?0:1);
        attackForceBonus=forceBonus(throwForce);
        int zone;
        if(Math.abs(dx)>=sideThreshold && Math.abs(dx)>=Math.abs(dy)*0.65f){
            throwType=0; zone=dx<0?0:2; // deslizar para o lado = bola lisa
        } else {
            throwType=1; zone=touchDownX<w/3f?0:(touchDownX>w*2f/3f?2:1); // tocar = bola quicada
        }
        handleTouch(zone);
    }
    private long duckUntil=0;
    private int defenseCueSeq=0; // abaixa torcida/arrasto enquanto o guizo de defesa toca
    // Teclado normal do celular (v17): campo acessível com TalkBack, sem tirar o teclado do jogo.
    private LinearLayout inputPanel;
    private TextView inputLabel;
    private EditText normalInput;
    private String textEntryPurpose=""; // profile, online, tableName
    // v21 igual Game Lounge: menus com TalkBack (botões acessíveis reais);
    // só a partida usa toque direto com narrador interno, após aviso escrito.
    private ScrollView menuScroll;
    private LinearLayout menuPanel;
    private TextView menuTitle;
    private ImageView trophyView;
    private TextView trophyCaption;
    private ImageView playerPhotoView;
    private TextView playerPhotoCaption;
    private final Map<String,Bitmap> photoCache=new HashMap<>();
    private String photoLoadingUrl="";
    private String menuSignature="";
    private Runnable pendingMatchStart=null, pendingMatchCancel=null, pendingMenuReturn=null;
    private String pendingMatchLabel="";
    private boolean directTouchMatchActive=false;
    private String readerNoticeMessage="";
    // v25: narradorzinho aparece sozinho ao suspender o TalkBack.
    // Listener de acessibilidade + vigia por tempo (reserva), porque a
    // suspensão nem sempre dispara o listener em todos os aparelhos.
    private AccessibilityManager accessibilityManager=null;
    private AccessibilityManager.TouchExplorationStateChangeListener touchExplorationListener=null;
    private AccessibilityManager.AccessibilityStateChangeListener accessibilityStateListener=null;
    private boolean readerGateAutoStarting=false;
    private long lastReaderGateTapAt=0;
    private final Runnable readerGateWatcher=new Runnable(){
        @Override public void run(){
            checkReaderGateTransition();
            if(state==State.TALKBACK_SUSPEND||state==State.TALKBACK_RESUME) handler.postDelayed(this,400);
        }
    };
    private int keyboardChoiceIndex=0;
    private final String[] keyboardOptions={"Teclado normal do celular","Teclado do jogo, letra por letra"};
    private String pendingGoalFor=""; // online: host, guest ou vazio
    // Bots conhecidos: o jogador adiciona na própria mesa, sem mesa pronta deles.
    private int botCategoryIndex=0, botThemeIndex=0, botModeIndex=0, botIndex=0;
    private boolean botMatchActive=false, botPurposePending=false;
    private String botName="", botCategoryName="", botThemeName="";
    private int botLevel=1;
    private final String[] botCategories={"Futebol","Música","Novela","Engraçado"};
    // Só Música e Novela são por tema: tipo musical ou novela escolhida.
    private final String[][] botThemeNames={
        {""},
        {"Sertanejo","Funk","Pagode","Pop","Rap e trap","Forró"},
        {"Quem Ama Cuida","Vale Tudo","Três Graças","Coração Acelerado","A Nobreza do Amor","Êta Mundo Melhor!"},
        {""}
    };
    private final String[][][] botThemeBots={
        {{"Neymar","Vini Jr","Endrick","Marta","Gabigol","Cristiano Ronaldo"}},
        {
            {"Henrique e Juliano","Panda","Jorge e Mateus","Zé Neto e Cristiano","Ana Castela","Simone Mendes"},
            {"MC Ryan SP","MC Meno K","MC Lele JP","DJ Japa NK","MC IG","MC Daniel"},
            {"Menos É Mais","Thiaguinho","Ferrugem","Péricles","Sorriso Maroto","Turma do Pagode"},
            {"Anitta","Ludmilla","Marina Sena","Luísa Sonza","Pabllo Vittar","Gloria Groove"},
            {"Hungria","Tribo da Periferia","Matuê","Veigh","Kayblack","Orochi"},
            {"Wesley Safadão","Xand Avião","João Gomes","Zé Vaqueiro","Mari Fernandez","Nattan"}
        },
        {
            {"Letícia Colin","Chay Suede","Isabel Teixeira","Tony Ramos","Mariana Ximenes","Tatá Werneck"},
            {"Taís Araújo","Bella Campos","Débora Bloch","Paolla Oliveira","Cauã Reymond","Renato Góes"},
            {"Sophie Charlotte","Grazi Massafera","Murilo Benício","Dira Paes","Alana Cabral","Juliano Cazarré"},
            {"Isadora Cruz","Filipe Bragança","Isabelle Drummond","Gabz","Leandra Leal","Letícia Spiller"},
            {"Duda Santos","Ronald Sotto","Lázaro Ramos","Erika Januza","Nicolas Prattes","Theresa Fonseca"},
            {"Sergio Guizé","Jeniffer Nascimento","Larissa Manoela","Heloísa Périssé","Eriberto Leão","Flávia Alessandra"}
        },
        {{"Whindersson Nunes","Tirulipa","Carlinhos Maia","Gkay","Renato Albani","Bruna Louise"}}
    };
    private final String[] botModeNames={"Jogar uma rodada com cada um","Jogar com três","Escolher um artista"};
    private boolean botHasThemes(){ return botCategoryIndex==1||botCategoryIndex==2; }
    private String[] currentBotNames(){ return botThemeBots[botCategoryIndex][botHasThemes()?botThemeIndex:0]; }
    private String currentBotThemeName(){ return botHasThemes()?botThemeNames[botCategoryIndex][botThemeIndex]:""; }
    private String botThemeLabel(){ String t=currentBotThemeName(); return botCategories[botCategoryIndex]+(t.isEmpty()?"":", "+t); }
    private final String[] botLevelNames={"fácil","médio","difícil"};
    private String botPhrase(boolean botScored){
        if(botCategoryName.equals("Futebol")) return botScored?"O bot comemora: hoje a rede balançou para o meu lado!":"O bot fala: boa bola, mas a final ainda não acabou!";
        if(botCategoryName.equals("Música")) return botScored?"O bot canta: esse gol entrou no ritmo!":"O bot fala: você acertou o refrão dessa vez!";
        if(botCategoryName.equals("Novela")) return botScored?"O bot anuncia: capítulo de hoje termina com gol meu!":"O bot fala: que reviravolta, não esperava essa!";
        return botScored?"O bot zoa: gol com piada pronta!":"O bot fala: essa defesa foi mais engraçada que eu!";
    }
    private long defenseDeadline=0;
    private boolean playerTurnAttack=true;
    private boolean counterAttackMine=false, counterAttackOpp=false, practiceCounterAttack=false;
    private long counterAttackStartedAt=0;
    private int counterChain=0;
    private int[] myThrowHistory=new int[3];
    private int[] myDefenseHistory=new int[3];
    private int myGoalsStreak=0, oppGoalsStreak=0;
    private double aiSkill=0.52; // IA adaptativa offline
    private boolean timeoutUsedMy=false, timeoutUsedOpp=false;
    private int subsMy=0, subsOpp=0;
    private Player[] myLineup=new Player[3], oppLineup=new Player[3];
    private final List<Player> myBench=new ArrayList<>(), oppBench=new ArrayList<>();
    private Player currentMyThrower=null, currentOppThrower=null;
    private int myThrowerRotation=0, oppThrowerRotation=0;
    private final Map<String,Integer> goalsByPlayer=new HashMap<>();
    private String lastEvent="";

    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        // Abertura blindada (v8): nenhuma falha de TTS, som, vibração ou dado salvo
        // pode impedir o jogo de abrir. Cada etapa tem seu próprio try/catch.
        try{ setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT); }catch(Exception ignored){}
        try{
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE); // início, voltar e recentes do telefone continuam visíveis e funcionando
        }catch(Exception ignored){}
        try{
            SharedPreferences prefs=getSharedPreferences("goalball",MODE_PRIVATE);
            hasSavedPlayer=prefs.contains("playerName");
            String saved=prefs.getString("playerName","");
            hasSavedPlayer=saved!=null&&!saved.trim().isEmpty()&&!saved.trim().equalsIgnoreCase("Kauã")&&!saved.trim().equalsIgnoreCase("Kaua");
            if(!hasSavedPlayer) prefs.edit().remove("playerName").apply();
            playerName=hasSavedPlayer?saved:"Jogador";
            categoryIndex=Math.max(0,Math.min(1,prefs.getInt("categoryIndex",0)));
            modeIndex=Math.max(0,Math.min(1,prefs.getInt("modeIndex",0)));
            keyboardChoiceIndex=Math.max(0,Math.min(1,prefs.getInt("keyboardChoice",0)));
            vibrationEnabled=prefs.getBoolean("vibrationEnabled",true);
            refereeVolumePercent=normalizeVolumePercent(prefs.getInt("refereeVolumePercent",100));
            crowdVolumePercent=normalizeVolumePercent(prefs.getInt("crowdVolumePercent",100));
            ballVolumePercent=normalizeVolumePercent(prefs.getInt("ballVolumePercent",100)); if(ballVolumePercent<=0){ ballVolumePercent=100; saveVolumeSettings(); }
            soloScenario=false; // mesa decide a cada partida; nada salvo das Configurações
            if(prefs.contains("matchDurationIndexV2")) matchDurationIndex=Math.max(0,Math.min(4,prefs.getInt("matchDurationIndexV2",1)));
            else { int oldIdx=prefs.getInt("matchDurationIndex",0); matchDurationIndex=oldIdx==1?3:oldIdx==2?4:1; }
            onlineMatchDurationIndex=matchDurationIndex;
        }catch(Exception e){ hasSavedPlayer=false; playerName="Jogador"; }
        state=hasSavedPlayer?State.MENU_MAIN:State.MENU_PLAYER;
        try{ buildTeams(); }catch(Exception ignored){}
        screen=new TextView(this);
        screen.setBackgroundColor(Color.rgb(7,59,76));
        screen.setTextColor(Color.WHITE);
        screen.setTextSize(30);
        screen.setGravity(Gravity.CENTER);
        screen.setPadding(36,36,36,36);
        screen.setText("JOGO DE GOALBALL\n\nMenus com TalkBack.\nNa hora da partida, aviso para suspender o TalkBack.");
        // Raiz com painel de teclado normal escondido; só aparece ao escrever nome/senha/mesa.
        FrameLayout root=new FrameLayout(this);
        root.addView(screen,new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,FrameLayout.LayoutParams.MATCH_PARENT));
        menuScroll=new ScrollView(this);
        menuScroll.setBackgroundColor(Color.rgb(7,59,76));
        menuScroll.setFillViewport(true);
        menuPanel=new LinearLayout(this);
        menuPanel.setOrientation(LinearLayout.VERTICAL);
        menuPanel.setPadding(28,28,28,28);
        menuTitle=new TextView(this);
        menuTitle.setTextColor(Color.WHITE);
        menuTitle.setTextSize(26);
        menuTitle.setPadding(8,8,8,22);
        menuTitle.setAccessibilityHeading(true);
        menuPanel.addView(menuTitle);
        // Troféu bonito na entrada do jogo (menu principal/primeiro uso), sem
        // mostrar quem criou na tela principal; isso fica discreto no Sobre.
        trophyView=new ImageView(this);
        trophyView.setAdjustViewBounds(true);
        trophyView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        trophyView.setContentDescription("Imagem do começo do jogo: um troféu dourado grande e brilhante, de duas alças, sobre uma base marrom. No meio da taça tem uma bola de goalball azul com pontinhos amarelos. Atrás do troféu há um círculo verde-escuro com brilho dourado, folhas verdes dos dois lados e estrelinhas amarelas piscando ao redor.");
        try{ java.io.InputStream tin=getAssets().open("trophy.png"); trophyView.setImageBitmap(BitmapFactory.decodeStream(tin)); tin.close(); }catch(Exception ignored){}
        trophyView.setVisibility(View.GONE);
        menuPanel.addView(trophyView,new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,560));
        trophyCaption=new TextView(this);
        trophyCaption.setText("Troféu dourado do Jogo de Goalball, com uma bola azul no meio, folhas verdes e estrelinhas ao redor.");
        trophyCaption.setContentDescription("Descrição da imagem: troféu dourado grande e brilhante, de duas alças, sobre uma base marrom, com uma bola de goalball azul no meio da taça, folhas verdes dos dois lados e estrelinhas amarelas ao redor.");
        trophyCaption.setTextColor(Color.WHITE); trophyCaption.setTextSize(17); trophyCaption.setGravity(Gravity.CENTER);
        trophyCaption.setPadding(8,2,8,18); trophyCaption.setVisibility(View.GONE);
        menuPanel.addView(trophyCaption);
        playerPhotoView=new ImageView(this);
        playerPhotoView.setAdjustViewBounds(true);
        playerPhotoView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        playerPhotoView.setBackgroundColor(Color.rgb(10,90,110));
        playerPhotoView.setVisibility(View.GONE);
        menuPanel.addView(playerPhotoView,new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,520));
        playerPhotoCaption=new TextView(this);
        playerPhotoCaption.setTextColor(Color.WHITE); playerPhotoCaption.setTextSize(17);
        playerPhotoCaption.setPadding(8,10,8,18); playerPhotoCaption.setVisibility(View.GONE);
        menuPanel.addView(playerPhotoCaption);
        menuScroll.addView(menuPanel);
        root.addView(menuScroll,new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,FrameLayout.LayoutParams.MATCH_PARENT));
        inputPanel=new LinearLayout(this);
        inputPanel.setOrientation(LinearLayout.VERTICAL);
        inputPanel.setBackgroundColor(Color.WHITE);
        inputPanel.setPadding(36,28,36,28);
        inputPanel.setVisibility(View.GONE);
        inputPanel.setClickable(true);
        inputLabel=new TextView(this);
        inputLabel.setTextColor(Color.BLACK); inputLabel.setTextSize(24);
        normalInput=new EditText(this);
        normalInput.setTextSize(26); normalInput.setSingleLine(true);
        normalInput.setImeOptions(EditorInfo.IME_ACTION_DONE);
        normalInput.setOnEditorActionListener((v,actionId,event)->{ if(actionId==EditorInfo.IME_ACTION_DONE){ confirmNormalKeyboard(); return true; } return false; });
        Button confirmBtn=new Button(this);
        confirmBtn.setText("Confirmar");
        confirmBtn.setContentDescription("Confirmar o texto escrito no teclado normal");
        confirmBtn.setOnClickListener(v->confirmNormalKeyboard());
        Button gameKbBtn=new Button(this);
        gameKbBtn.setText("Usar teclado do jogo, letra por letra");
        gameKbBtn.setContentDescription("Fechar o teclado normal e usar o teclado do jogo, letra por letra");
        gameKbBtn.setOnClickListener(v->switchToGameKeyboard());
        inputPanel.addView(inputLabel);
        inputPanel.addView(normalInput);
        inputPanel.addView(confirmBtn);
        inputPanel.addView(gameKbBtn);
        FrameLayout.LayoutParams panelLp=new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,FrameLayout.LayoutParams.WRAP_CONTENT,Gravity.BOTTOM);
        root.addView(inputPanel,panelLp);
        // Voz ao vivo (WebRTC) roda numa WebView oculta de 1x1; a tela e o
        // toque continuam sendo do jogo, sem botão escondido para achar.
        liveVoiceView=new WebView(this);
        liveVoiceView.setVisibility(View.INVISIBLE);
        liveVoiceView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        root.addView(liveVoiceView,new FrameLayout.LayoutParams(1,1));
        setContentView(root);
        try{
            accessibilityManager=(AccessibilityManager)getSystemService(Context.ACCESSIBILITY_SERVICE);
            if(accessibilityManager!=null){
                touchExplorationListener=enabled->handler.post(this::checkReaderGateTransition);
                accessibilityStateListener=enabled->handler.post(this::checkReaderGateTransition);
                accessibilityManager.addTouchExplorationStateChangeListener(touchExplorationListener);
                accessibilityManager.addAccessibilityStateChangeListener(accessibilityStateListener);
            }
        }catch(Exception ignored){}
        try{ updateScreen(); }catch(Exception ignored){}
        try{ tts=new TextToSpeech(this,this); }catch(Exception e){ tts=null; ttsReady=false; }
        // Verifica atualização logo na abertura, sem bloquear o jogo. Se houver
        // versão nova, aviso padrão Cancelar ou Atualizar.
        checkForUpdateOnStartup();
        // Convite de mesa e solicitação de amizade aparecem em qualquer menu,
        // inclusive na tela inicial, com a conta salva neste aparelho.
        startInviteWatcher();
        handler.postDelayed(matchWatchdog,1000);
        // Se o TTS demorar ou falhar, o menu aparece mesmo assim e o toque funciona.
        handler.postDelayed(()->{
            if(!ttsReady){ try{ updateScreen(); scheduleIdleRepeat(); }catch(Exception ignored){} }
        },4000);
    }


    // Elencos reais pesquisados em fontes oficiais CBDV/CPB/IBSA de 2026.
    // Onde a fonte não traz elenco completo, completa só com time e posição, sem inventar pessoa.
    private Team team(String name,int strength,String coach,String... players){
        String[] pos={"ala esquerda","pivô","ala direita"};
        int[] nums={2,4,3,6,7,8};
        Player[] all=new Player[6];
        for(int i=0;i<6;i++){
            String position=i<3?pos[i]:"reserva, "+pos[i-3];
            String pname=i<players.length?players[i]:(pos[i%3]+" do "+name);
            all[i]=new Player(pname,nums[i],position);
        }
        return new Team(name,strength,coach,new Player[]{all[0],all[1],all[2]},new Player[]{all[3],all[4],all[5]});
    }
    private Team find(List<Team> list,String name){ for(Team t:list) if(t.name.equals(name)) return t; return null; }
    private void addIfAbsent(List<Team> list,Team t){ if(t!=null && find(list,t.name)==null) list.add(t); }
    // Acrescenta um reserva real sem tirar ninguém do elenco já conferido (ex.: transferência informada por Kauã).
    private void addReserve(Team t,String playerName){
        if(t==null) return;
        for(Player p:t.starters) if(p.name.equals(playerName)) return;
        for(Player p:t.reserves) if(p.name.equals(playerName)) return;
        Player[] re=new Player[t.reserves.length+1];
        System.arraycopy(t.reserves,0,re,0,t.reserves.length);
        String[] pos={"ala esquerda","pivô","ala direita"};
        re[t.reserves.length]=new Player(playerName,9,"reserva, "+pos[t.reserves.length%3]);
        t.reserves=re;
    }
    private void buildTeams(){
        // Série A 2026 (CBDV): 12 clubes masculinos, elencos reais.
        serieA.add(team("Instituto Athlon de São Paulo",90,"Thiago Afonso Frango","Alan Alex Nogueira das Neves","Emerson Ernesto da Silva","Alex de Melo Sousa","Luciano de Souza Batista","André Claudio Botelho Dantas","Paulo Rubens Ferreira Saturnino"));
        serieA.add(team("INSEP de São Paulo",89,"Francisco das Chagas Ferreira","Braian Araújo","Fábio Silva Souza Júnior","Fabricio Medeiros da Cunha","José Eduardo de Almeida Santos","Kazuya Kaneko","Bryan Robert Rosa Rodrigues"));
        addReserve(find(serieA,"INSEP de São Paulo"),"Marcos Antônio dos Santos Cabral"); // Marcos Cabral, após 10 anos na APEC/PE, é reforço do INSEP/SP para 2027 (Goalball BR, informado por Kauã em 2026-12-17)
        serieA.add(team("Santos de São Paulo",88,"Danilo de Souza Rong","Pedro Lucas dos Santos","Ivanilton Idalino da Silva","Leomon Nogueira Moreno","Rafael Tavares de Morais","Denis Henrique de Oliveira","Bruno Fernando da Silva"));
        serieA.add(team("SESI de São Paulo",88,"João Pedro Ferreira dos Santos","Josemarcio da Silva Sousa","Sharlley Anthonny do Nascimento Silva","Elysson Marcos Silva de Souza","Marcos Vinicius Ramos dos Santos","Brian Robert Rosa Rodrigues"));
        serieA.add(team("APACE da Paraíba",86,"Ítalo Henrique Fabião Cavalcanti Lima","José Gomes Bezerril Neto","João Vítor dos Santos Rodrigues","Lucas Araken Silva de Araújo","Renan Bezerra da Silva","Thyago de Aguiar Alves")); // Victor Hugo transferido para o IRM (informado por Kauã)
        serieA.add(team("IRM do Paraná",85,"Marcio Rafael da Silva","Victor Hugo da Costa Sousa","Daniel Machado","Pedro Henrique Nóbrega Vélez","Wallace Guilherme da Silva Lirio","Jefferson Alencar da Silva","Reginaldo Muritiba")); // Pedro Vélez (ex-ICEMAT) e Victor Hugo (ex-APACE) agora no IRM, informado por Kauã
        serieA.add(team("ICEMAT de Mato Grosso",83,"Jonas Juvenal da Silva","Ivan Carlos de Oliveira Ribeiro","André Luiz da Silva Saturnino","Lucas Junio dos Reis","Miller da Silva Souza","Tiago Oliveira de Lima")); // Pedro Vélez transferido para o IRM (informado por Kauã)
        serieA.add(team("UNIACE do Distrito Federal",82,"Cristine Oliveira Conrado dos Santos","Jeferson Conrado dos Santos","Leandro Moreno da Silva","Pedro William Prado Martins","Leonardo Moreno da Silva","Javier Serrato Calero","Caíque Silva de Jesus"));
        serieA.add(team("IFP de São Paulo",82,"Renê da Costa Quintas Oliveira","Alesson Pinheiro dos Santos de Jesus","Marcio Augusto Mariano de Carvalho","Adilson Benedito de Oliveira","Gabriel Olavo Damasceno Rodrigues","João Vitor da Silva Custódio","Matheus Silva de Jesus"));
        serieB.add(team("ADEVIRN do Rio Grande do Norte",81,"Arthur Disnard Mangabeira Bentes","Carlos Alberto Barbosa Lopes","Clécio Nascimento de Lima","Ermisson Neves de Morais","Marcos de Oliveira Cardoso","Patrício Pablo Finoli"));
        serieA.add(team("ARDV de Mato Grosso",80,"Clovenilson da Silva Pires","Cristiano Garcia de Souza","Divino Oliveira","Mayron Christiano Nichikuma Rocha Nagano","Edmilson Rodrigues Bispo","Maurício Vital Stral","Matias Fernando Britez"));
        serieB.add(team("AMACAP do Paraná",80,"Rosana Besagio Crippa da Silva","Jean Carlos do Carmo Rosada","Oscar Adolfo Mendez Silva","Wesley Diniz Vieira","Luiz Antonio Mendonça","Patrick Vieira da Silva Engelmann","Adenilson de Oliveira Vicente"));
        // Temporada 2027 (CBDV): Capital CETEFE campeão e URECE vice da Série B 2026 subiram;
        // ADEVIRN e AMACAP, últimos da Série A 2026, caíram. Série A masculina volta a ter 12 clubes.
        // Grupos de 2027 ainda não publicados pela CBDV (calendário: outubro de 2027); não inventar chave.
        serieA.add(team("Capital CETEFE do Distrito Federal",84,"Gabriel Goulart Siqueira","Mizael Castro Sousa","Jefferson Costa Gonçalves","Kauã Victor Mendes Alves","Paulo Isac da Silva","Esio Cleber de Oliveira Junior","Ícaro Dantas Almeida"));
        serieA.add(team("URECE do Rio de Janeiro",82,"Marcio Aurelio Rufino Silva dos Santos","Jeferson Ramos Vieira","Anderson Dias da Fonseca","Filippe Santos Silvestre","Luiz Pereira da Silva Filho","José Carlos Rodrigues da Cruz"));
        serieB.add(team("APEC de Pernambuco",80,"Edmar Sampaio dos Santos","Kim Wagner Gonçalves de Lima da Silva","Lucas Janiel de Fontes Silva","Elielson dos Santos","Cleybson Dayvid da Cunha Silva")); // Marcos Cabral saiu para o INSEP/SP em 2027 (Goalball BR, informado por Kauã)
        serieB.add(team("ADEVIBEL de Minas Gerais",79,"Diego Valadares Godoy","Adriano Lopes Silva","Alysson Cláudio da Silva","Igor de Rocha Nunes","Josue Cavajak Miranda","Jonathan Roberto Carneiro da Conceição"));
        serieB.add(team("ACESA de Santa Catarina",78,"Leonardo Roberto Goulart","Tarso Germany Dornelles","Matias Ezequiel Miranda","Marcelo Augusto de Oliveira","Kevin Calixto Pires","Rafael Francisco Giuliani","Leandro de Oliveira"));
        addReserve(find(serieB,"ACESA de Santa Catarina"),"Marco Antônio de Almeida Santos"); // Marco Antônio saiu do SESI-SP para a ACESA-SC (informado por Kauã)
        serieB.add(team("ADV VALE de São Paulo",77,"Thiago Albuquerque Estrela Batista","Eloy David Nieva","Manoel Elena Veiga Silva","Marcus Vinicius Ribeiro Antunes Robim","Maurilio Valério da Silva","Washington Elvis da Silva Santos","Josué Lucas Alves de Medeiros"));
        serieB.add(team("ASSOBECER de Pernambuco",76,"Matheus dos Santos Nobrega","Kelvin Nascimento Barbosa","Jose Fabiano Silva Barbosa","Wellington Gomes da Silva","Robson Ferreira da Rocha Junior","Francisco Rafael de Sousa Barroso"));
        serieB.add(team("Louis Braille de Mato Grosso",75,"Clovenilson da Silva Pires","Bruno Marques Antunes","Luciano Ferreira Martins","Edival de Souza","Valdivino dos Santos Oliveira","Marilson Fernandes Pinto","Ronaldo Ferreira Martins Sabino"));
        // Regional Centro-Norte 2026 (CBDV)
        addIfAbsent(regCentroNorte,find(serieA,"Capital CETEFE do Distrito Federal"));
        addIfAbsent(regCentroNorte,find(serieA,"ICEMAT de Mato Grosso"));
        addIfAbsent(regCentroNorte,find(serieA,"UNIACE do Distrito Federal"));
        addIfAbsent(regCentroNorte,find(serieA,"ARDV de Mato Grosso"));
        addIfAbsent(regCentroNorte,find(serieB,"Louis Braille de Mato Grosso"));
        regCentroNorte.add(team("ISMAC de Mato Grosso do Sul",76,"Edison Montenegro Alonso","Pablo Silva dos Santos","Rafael Renato Gazoni Moreira","Valdir Antônio Lustosa Alcântara","Mauricio Vital Stral","Gustavo Nahuel Barroso","Marcio Ximenes Ramos"));
        regCentroNorte.add(team("ASPAEGO de Goiás",74,"Jeannie Carolina Pizarro Ubilla","Pedro Fernando de Paula Machado","Matheus Henrique dos Santos Donato","Jefferson Inacio Vasconcelos","Gabriel Davi Santos Sousa","Gustavo de Souza Vieira","Rafael dos Santos Rodrigues"));
        regCentroNorte.add(team("ADEVAS de Mato Grosso",73,"Fabricio da Silva Gonçalves","João Correa de Arruda Neto","Rai da Silva Souza","Itamar da Silva Souza","Hugo Emmanuel El Jerez","Thiago Winicius Gomes de Oliveira","Jean Carlos Peña"));
        regCentroNorte.add(team("RDM do Distrito Federal",73,"Ruann Henrique Ribeiro de Mesquita","Éder Fonseca Costa","Elinaldo Camelo Paiva","Gabriel Mendes Marques","Jefferson Carlos Rodrigues de Oliveira","Reginaldo Ferreira Barboza","Roberto dos Santos"));
        regCentroNorte.add(team("ADVIMS de Mato Grosso do Sul",72,"Antonio Carlos Esmi Júnior","Eunício Laina Soares","Damião Zacarias Sousa da Silva","Wendel Amaral de Magalhães","Raimundo Nonato Cruz","Jonys Ribeiro da Silva","Ronaldo Ferreira Martins Sabino"));
        // Regional Sudeste 1 2026 (CBDV): MG, RJ e ES
        addIfAbsent(regSudeste1,find(serieA,"URECE do Rio de Janeiro"));
        addIfAbsent(regSudeste1,find(serieB,"ADEVIBEL de Minas Gerais"));
        regSudeste1.add(team("Goalball JF de Minas Gerais",76,"Renato Fligliolino Filho","Marcos Antônio do Espírito Santo","João Paulo Ferreira da Silva","Júlio César Matias de Jesus","Carlos Cristiano da Silva Paradello","Micael Santos Silva","Wallace Vieira de Aquino"));
        regSudeste1.add(team("ADEVIUDI de Minas Gerais",75,"Gilmar Inácio da Silva","Wedielson Antônio de Moura Sousa","Ivando Pereira de Araújo","Nilcarlos Reis Pereira de Souza","Dinarte Roque de Oliveira","Márcio Grinário Vasconcelos Costa","Orlando Pinheiro da Silva"));
        regSudeste1.add(team("ADEVITRIM de Minas Gerais",74,"Gabriela Silva Borges","Clayton Eurípedes Pacheco","Edu Charles Ramos Faustino","José Ramos de Barros","Rafael Cerqueira Nunes","Rafael Estevão de Lima","Sandoval Francelino Ramos"));
        regSudeste1.add(team("IBC do Rio de Janeiro",74,"Fábio Brandolin, com Monique da Silva Santanna como auxiliar técnica","José Carlos Santos Junior","Luiz Fabiano Lima Rocah","Vinicius Canazaro de Oliveira","Leonardo Rodrigues da Cruz","José Carlos Rodrigues da Cruz","Edson Lopes da Silva"));
        regSudeste1.add(team("CIDEP de Minas Gerais",75,"Leonardo Rodrigues de Souza","Gesualdo Rodrigo dos Santos","Jailson Henrique Benedito","Fernando Brito Narciso"));
        regSudeste1.add(team("APAE Leopoldina de Minas Gerais",73,"Duany Ferreira Pereira","Antônio Marcos Meireles da Costa","Matheus Duarte Ambrósio","José Henrique Campana Cosine","José Maria Dias","Eduardo José Valadão"));
        regSudeste1.add(team("ADEVITA de Minas Gerais",73,"Lucinete Ferreira Silva","Matheus Filipe da Silva Nunes","Luiz Ricardo Souza Ribeiro","Ronildo Quintão Moreira","Josemar de Souza Araujo","Romário Rocha Reis","Fellipe Ramos Vila Nova"));
        regSudeste1.add(team("CEP de Campos dos Goytacazes do Rio de Janeiro",73,"João Carlos Rodrigues Barbosa Júnior","Diullianno Xavier","Gabriel Manhães dos Santos","Gelter Caetano Paulino","Maicon Bello de Carvalho","Marcelo de Oliveira","Rodney Átila César"));
        regSudeste1.add(team("APEBH de Minas Gerais",72,"Sabrina Miranda Brandão","Gabriel de Freitas de Paula","Felipe Ignacio Villanueva Veragua","Cauã Rodrigues de Jesus","Hamilton Gonçalves Faria"));
        regSudeste1.add(team("ICBC de Minas Gerais",72,"Alvino Pereira de Aquino","Sebastião Candido dos Santos","Peter Oliveira de Aguiar","Alexandre Barbosa Pereira","Kauê Ferreira Eduardo"));
        regSudeste1.add(team("IVOS do Espírito Santo",72,"Oldorcas Adriana de Novais","Arnaldo Lucas Gois Neres","Iago Machado dos Santos Barreto","Vanderson Nogueira de Almeida","Wallef Philipe dos Santos de Almeida","Rodrigo Rodrigues Ferreira","Pedro Henrique Carvalho de Oliveira"));
        regSudeste1.add(team("SASJO do Rio de Janeiro",71,"Marcelo de Oliveira Coutinho","Cristiano Soares Moreira","Gustavo Costa dos Santos","Jean Carlos Conceição Cêrca","Miquéias Silva dos Santos","Raul Ferrarez Alves","William Rodrigues de Almeida"));
        regSudeste1.add(team("IEPES do Espírito Santo",71,"Julio Cesar Moreira Paiva","Délio José Ribeiro Junior","Kenny Cristian dos Santos Souza","Thiago Carlos Leite","Edson Ribeiro Junior","Ícaro Klippel Lugao","Victor Soares Nogueira"));
        // Regional Sudeste 2 2026 (CBDV): só São Paulo
        addIfAbsent(regSudeste2,find(serieA,"Santos de São Paulo"));
        addIfAbsent(regSudeste2,find(serieA,"SESI de São Paulo"));
        addIfAbsent(regSudeste2,find(serieA,"Instituto Athlon de São Paulo"));
        // Kazuya Kaneko foi só contratado/emprestado ao INSEP para o Brasileiro (informado por Kauã):
        // aparece na Série A, mas não no Regional Sudeste 2. Bryan/Brian Robert Rosa Rodrigues é a mesma pessoa (confirmado por Kauã em 2026-12-14); grafia Bryan no INSEP/seleção de base e Brian no SESI-SP.
        regSudeste2.add(team("INSEP de São Paulo",89,"Francisco das Chagas Ferreira","Braian Araújo","Fábio Silva Souza Júnior","Fabricio Medeiros da Cunha","José Eduardo de Almeida Santos","Bryan Robert Rosa Rodrigues"));
        addReserve(find(regSudeste2,"INSEP de São Paulo"),"Marcos Antônio dos Santos Cabral"); // reforço do INSEP/SP para 2027 também no regional (Goalball BR, informado por Kauã)
        addIfAbsent(regSudeste2,find(serieA,"IFP de São Paulo"));
        addIfAbsent(regSudeste2,find(serieB,"ADV VALE de São Paulo"));
        regSudeste2.add(team("APADV de São Paulo",74,"Ricardo Aparecido de Oliveira","Alexandro José Correia de Lima","Alexandre Magno de Moraes Junior","Rogerio Ribeiro de Menezes","Jussimario de Jesus Silva","Rodrigo Mitsuo Yanaze Picolo","Rafael Chimicoviati"));
        regSudeste2.add(team("Goalball Bauru de São Paulo",72,"Jefferson Henrique de Castro","Félix dos Santos Lopes","João Vitor Gonçalves Rodrigues","Fernando Alves Mazetto"));
        regSudeste2.add(team("CADEVI de São Paulo",72,"Bruno Arruda da Mota","Adilson Braz","Lucas Rodrigues","Vivas Nahuel Rodrigo","Diego Fernando dos Reis Moreti","Juan Roman Riquelme Francisco Leandro da Silva","Yimmy Rafael Villanueva Villanueva"));
        regSudeste2.add(team("ADEVIRP de São Paulo",71,"Marisa Aparecida dos Santos Belisario","Claudinei Aparecido Souza Santos","João Luiz Alves da Silva","Luis Roberto de Paula Machado","Jose Carlos da Silva","Matheus Soares de Oliveira"));
        regSudeste2.add(team("SFITC de São Paulo",71,"Flaviana Marciana Olinto","Wellington Antonio de Oliveira","Vinicius Gomes de Freitas","Fernandes Dantas de Lima","Expedito Carlos de Oliveira","Edgar Ambrosio da Silva","Luiz Carlos Porto de Andrade"));
        // Regional Sul 2026 (CBDV): PR, SC e RS
        addIfAbsent(regSul,find(serieA,"IRM do Paraná"));
        addIfAbsent(regSul,find(serieB,"AMACAP do Paraná"));
        addIfAbsent(regSul,find(serieB,"ACESA de Santa Catarina"));
        regSul.add(team("ADEVOSC de Santa Catarina",72,"Sandra Aparecida Ferron","Moisés de Amaral","Elias do Nascimento Junior","Claudinês Machado","Glaisson Henrique Pedroso Campos","Gabriel Munhoz de Morais","Alisson Fermino Lima Ferreira de Castro"));
        regSul.add(team("ADEVIMAR do Paraná",74,"Anelise Teixeira dos Santos","Adenilson de Oliveira Vicente","Heber Alexandre Garcia da Silva","Alexsandro Batista dos Santos","Edmilson Rodrigues Bispo"));
        regSul.add(team("ACERGS do Rio Grande do Sul",74,"Carlos Aurélio Machado Gomes","Alexsander Almeida Maciel Celente","Edinei Antonio da Silva Morais","Wellington Fagner Silva de Souza","Sérgio Gabriel Gallo","Glailton Winckler da Silva","Lucas Luan Siqueira de Lima"));
        regSul.add(team("ADEVIFOZ do Paraná",72,"Vander Mantovani de Sousa","Jair Marques","Bruno Ramos Camara","Luis Fernando Rodriguez","Max Diego Nascimento Rosário Moura","Hernan Federico Acosta Santacruz","Luiz Eduardo Carvalho de Oliveira"));
        regSul.add(team("AJIDEVI de Santa Catarina",71,"Bruno Eduardo Soares","Amarildo da Rocha","Alexsandro Celestino","Douglas André Martins","Giovanni Richter Tardivo","Marcos Aurelio Ribeiro da Silva","Bruno Roberto Targino Pereira"));
        regSul.add(team("APADEVI de Ponta Grossa do Paraná",71,"Patrícia Simões de Campos","Aguinaldo Machado","Cristofer Ricardo Luiz Camargo","Jefferson Luan Almeida de Oliveira","Antônio Jorge Ferreira de Lima","Luan Carlos dos Reis","Mauro Sebastian Ortiz"));
        regSul.add(team("AFADEV do Rio Grande do Sul",70,"Márcia Rohr da Cruz","Abner Pereira da Silva","Daverlan Dalla Lana Machado","Giovani França Pereira","Pablo Barretti","William Gabriel Flores"));
        regSul.add(team("ADEA do Paraná",70,"Simone da Silva","Agustín Emilio Lopez","Jorge Daniel Pereira Hanoff","Lindomar Alves Cardoso","Eleonai Fagundes Caetano","Jurandir Pereira da Silva"));
        regSul.add(team("APADAVIX de Santa Catarina",70,"Jean Carlos Lemos","Ricardo Becker Cavalheiro","Gustavo Volf Calheiro","Luiz Carlos Cavalheiro","Gustavo Oliveira","Cleison Muczinski","Luziano Lima Galvão"));
        regSul.add(team("APAC de Cascavel do Paraná",73,"Eduardo da Silva Antunes","Felipe Bento da Silva","Juvande Roque de Melo","Joel Franco Ribeiro","Patrick Vieira da Silva Engelmann","Dany Joel Hernanes Mujica","Eduardo dos Santos Ribeiro"));
        regSul.add(team("APADEVI de Guarapuava do Paraná",71,"Juliana Rodrigues Lupepsa","Adolfo Ferraz","Renilson José Kluber","Vilson dos Santos","Bruno Santos","Daniel Ribeiro do Carmo","Márcio Luiz de Souza"));
        regSul.add(team("MAESTRO do Paraná",74,"Marcos Vinicius Gomes dos Santos","Gilberto Yoshikazu Ozawa","Matheus Lima de Souza","Rodrigo Reis dos Santos","Dante Yair Gomez","André Rolim","Antonio Marcos Cabral"));
        regSul.add(team("UFSM do Rio Grande do Sul",71,"Felipe de Lima Gaspary","Daniel Afonso Gelsdorf","Everton Garra Machado","Gilson de Vargas dos Santos","Dalison José Teixeira"));
        // Regional Nordeste 2026 (CBDV)
        addIfAbsent(regNordeste,find(serieA,"APACE da Paraíba"));
        addIfAbsent(regNordeste,find(serieB,"ADEVIRN do Rio Grande do Norte"));
        addIfAbsent(regNordeste,find(serieB,"APEC de Pernambuco"));
        addIfAbsent(regNordeste,find(serieB,"ASSOBECER de Pernambuco"));
        regNordeste.add(team("ADESUL do Ceará",75,"Juciliane Nogueira","Antenor Soares da Cunha","Davi do Nascimento da Silva","Henrique Teixeira da Silva Brito","José Nilson Alves da Silva","Pedro Sales Oliveira","José Vinícius Medeiros Alves"));
        regNordeste.add(team("ACSB da Bahia",73,"Kleyanderson e Souza Silva","Jailton Silva dos Anjos","José Pereira Costa Junior","Alex Francisco dos Santos","Marcelo Francisco dos Santos","Adevaldo Sarmento dos Santos","Weliton Silva Oliveira"));
        regNordeste.add(team("AFDV da Bahia",73,"Renato Figliolino Filho","Gabriel Oliveira Matias Santos","Jam Ferreira Costa","Erick Francino Rodrigues","Heleno Alves dos Santos Júnior","José Carlos Santos de Souza","Wadson Alves Souza"));
        regNordeste.add(team("AJECE da Bahia",72,"Tassia Pereira Alves","Gabriel Santos Souza","Ananias Melo Peixoto","Eduardo Bispo dos Santos","Everton Silva de Jesus","Joilson das Neves Bahia","Vinicius Lucas da Silva Jesus"));
        regNordeste.add(team("AMPE de Pernambuco",72,"Pedro Lucas Silva de Araujo","Elias Felipe Miranda de Lima","Severino Antonio da Silva Filho","José Ricardo de Santana Oliveira","Jefferson Monteiro Gonçalves","Manoel José da Silva Junior","Jose Alves da Silva"));
        regNordeste.add(team("ACACE de Pernambuco",71,"Bruna Gabriele do Nascimento Coragem","Everton Ernandes Pimentel Silva","Eduardo Jose de Souza Neto","Joabyson Manoel do Nascimento","Arthur Franco Silva da Costa"));
        regNordeste.add(team("ADVAMPE de Pernambuco",71,"Priscila Fernanda Ribeiro da Silva","Allesson Lucas Soares Albuquerque","Lucas Gonçalves Lima de Santana","Venis de Souza Cruz","Matheus Rennan Gonçalves da Silva"));
        regNordeste.add(team("ADEVISE de Sergipe",71,"Italo Jullian Messias","Jhonilton Jose Santos Conrado","Idelfonso Carmo Santos","Givaldo Souza da Conceição","Francisco José Querino","José Paulo Santos Nunes"));
        regNordeste.add(team("ICB da Bahia",72,"Carlerranzy Silva de Carvalho","Cleberson de Jesus Trindade","Samuel Silva Maia","Francisco de Jesus","Abel Gabriel Ferreira Jesus Conceição","Rahel Bina Santana da Silva de Souza"));
        regNordeste.add(team("IERC do Rio Grande do Norte",71,"Ana Cláudia Alves de Souza Santos","Danilo Nascimento Cunha","Luan Lopes da Silva","Francisco Leão da Silva Junior","Heriberto Simão de Abreu","Mateus Gabriel Silva de Paiva","Erivan Pereira da Silva Junior"));
        regNordeste.add(team("CRP da Paraíba",71,"Leilson Pedro Freire","João Batista Medeiros","Fernando Antonio Medeiros Bezerra","José Tiago Oliveira Santos","Jônatas Cerqueira do Rosário","Rafael Santana da Silva"));
        regNordeste.add(team("IAPQ de Pernambuco",70,"Natashy Kelly Melo Barbosa","Jose Arthur Albuquerque Costa","Thales Julio Silva Araujo","Marcelo Luis da Silva Lima","Everton Guilherme Alves de Lima","Jean Cesar Felix Moureira","Matheus Lima Silva"));
        regNordeste.add(team("APEDVA da Bahia",72,"Kleverson Pereira Rocha Pita","Alean Cristian Santos Cruz","Matheus das Mercês Santos","Marcos Filipe Santos de Carvalho","Lucas Matheus Oliveira Botelho","Marcos Vinícius dos Santos"));
        regNordeste.add(team("ASDEV da Bahia",72,"Evaldo Mucuge Dunningham Junior","Carlos Alberto Barbosa Lopes","Carlos Alberto dos Santos","Evaldo Mucuge Dunningham Junior","Wanderson Machado dos Santos","Adileuson de Jesus Santos"));
        regNordeste.add(team("CEDEMAC do Maranhão",71,"Nélia Pereira Ferreira","Igor Pontes Medeiros","Manoel Nascimento Campos Pinheiro","José Carlos dos Santos","Deibson Pereira dos Santos","Robson Santos da Silva"));
        regNordeste.add(team("IEACN da Paraíba",71,"Renan Barros Rodrigues","Gabriel da Silva Ferreira","Carlos Alberto de Brito Rodrigues","Lairton Goncalves da Silva","Antonio Araujo da Silva","Thiago Jose Duarte","Severino Marte da Silva"));
        // Seleções: Brasil principal (CPB, sétima fase 2026) e Brasil de base (CPB, Mundial de Jovens 2026)
        Team brasilPrincipal=team("Brasil Principal",92,"Jônatas Castro","André Claudio Dantas","Emerson Ernesto","Leomon Moreno","Braian Araújo","Josemarcio da Silva Sousa","Paulo Rubens Saturnino");
        Team brasilBase=team("Brasil de Base",85,"Gabriel Goulart Siqueira","André Luiz da Silva Saturnino","Fábio Silva Souza Júnior","Kauã Victor Mendes Alves","Bryan Robert Rosa Rodrigues","Ícaro Dantas Almeida","Victor Hugo da Costa Sousa");
        countries.add(brasilBase); countries.add(brasilPrincipal);
        // Mundial de Jovens IBSA 2026: países da classificação final; nomes só onde a IBSA publicou.
        countries.add(team("Israel",88,"técnico de Israel","Shai Avni","Doron Hodeda"));
        countries.add(team("Alemanha",84,"técnico da Alemanha"));
        countries.add(team("Cazaquistão",83,"técnico do Cazaquistão","Yerzat","Tamerlan","Yerassyl"));
        countries.add(team("Estados Unidos",83,"técnico dos Estados Unidos"));
        countries.add(team("Turquia",82,"técnico da Turquia"));
        countries.add(team("Polônia",81,"técnico da Polônia"));
        countries.add(team("Austrália",80,"técnico da Austrália"));
        countries.add(team("Coreia do Sul",80,"técnico da Coreia do Sul","Dominic Han"));
        countries.add(team("Canadá",78,"técnico do Canadá","Harry Nickerson"));
        countries.add(team("Índia",76,"técnico da Índia"));
        countries.add(team("Suécia",77,"técnico da Suécia"));
        countries.add(team("Espanha",76,"técnico da Espanha"));
        countries.add(team("Kuwait",72,"técnico do Kuwait"));
        // Mundial principal 2026 (Hangzhou): 16 seleções masculinas; China campeã, Alemanha vice, Brasil bronze, Japão quarto.
        // Nomes reais onde há fonte (Brasil principal CPB; Japão e Ucrânia medalhistas de Paris 2024); demais: país e posição.
        Team japao=team("Japão",91,"técnico do Japão","Yuto Sano","Naoki Hagiwara","Yuji Taguchi","Kazuya Kaneko","Koji Miyajiki","Haruki Torii");
        Team ucrania=team("Ucrânia",90,"técnico da Ucrânia","Oleksandr Toporkov","Vasyl Oliinyk","Anton Strelchyk","Fedir Sydorenko","Yevheniy Tsyhanenko","Rodion Zhyhalin");
        seniorCountries.add(brasilPrincipal);
        seniorCountries.add(team("China",93,"técnico da China"));
        seniorCountries.add(team("Alemanha",90,"técnico da Alemanha"));
        seniorCountries.add(japao); seniorCountries.add(ucrania);
        seniorCountries.add(team("Turquia",86,"técnico da Turquia"));
        seniorCountries.add(team("Irã",86,"técnico do Irã"));
        seniorCountries.add(team("Estados Unidos",84,"técnico dos Estados Unidos"));
        seniorCountries.add(team("Israel",84,"técnico de Israel"));
        seniorCountries.add(team("Argentina",82,"técnico da Argentina"));
        seniorCountries.add(team("Polônia",82,"técnico da Polônia"));
        seniorCountries.add(team("Argélia",81,"técnico da Argélia"));
        seniorCountries.add(team("Canadá",80,"técnico do Canadá"));
        seniorCountries.add(team("Austrália",80,"técnico da Austrália"));
        seniorCountries.add(team("Egito",79,"técnico do Egito"));
        seniorCountries.add(team("Finlândia",78,"técnico da Finlândia"));
        seniorCountries.add(team("Tailândia",77,"técnico da Tailândia"));
        // Paralimpíada Paris 2024: 8 seleções masculinas na classificação final oficial.
        paralympicCountries.add(japao); paralympicCountries.add(ucrania); paralympicCountries.add(brasilPrincipal);
        paralympicCountries.add(team("China",92,"técnico da China"));
        paralympicCountries.add(team("Irã",87,"técnico do Irã"));
        paralympicCountries.add(team("Estados Unidos",85,"técnico dos Estados Unidos"));
        paralympicCountries.add(team("França",82,"técnico da França"));
        paralympicCountries.add(team("Egito",79,"técnico do Egito"));
        brazilTeams.add(brasilBase); brazilTeams.add(brasilPrincipal);
        // Jogos Juvenis CBDV 2026: seleções regionais juvenis, elencos reais.
        regionalYouth.add(team("Seleção Centro-Norte Juvenil",82,"Jonas Juvenal da Silva","Matheus Henrique dos Santos Donato","André Luiz da Silva Saturnino","Kauã Victor Mendes Alves","Ícaro Dantas Almeida","Caique Silva de Jesus","Pedro Fernando de Paula Machado"));
        regionalYouth.add(team("Seleção Sudeste Dois Juvenil",84,"Francisco das Chagas da Silva","Alexandre Magno de Moraes Junior","Fábio Silva Souza Júnior","Marco Antônio de Almeida Santos","Braian Araújo","José Eduardo de Almeida Santos","Juan Roman Riquelme"));
        regionalYouth.add(team("Seleção Sudeste Um Juvenil",82,"Leonardo Rodrigues de Souza","Nilcarlos Reis Pereira de Souza","Bryan Robert Rosa Rodrigues","Micael Santos Silva","José Henrique Campana Cosine","Cauã Rodrigues de Jesus"));
        regionalYouth.add(team("Seleção Nordeste Juvenil",80,"Ítalo Henrique Lima","Davi do Nascimento da Silva","Thiago José Duarte","Victor Hugo da Costa Sousa","Everton Guilherme Alves de Lima","José Arthur Albuquerque Costa","Venis de Souza Cruz"));
        regionalYouth.add(team("Seleção Sul Juvenil",78,"Bruno Eduardo Soares","Glaisson Henrique Pedroso Campos","Gustavo Volf Calheiro","Kevin Calixto Pires","Bruno Roberto Targino Pereira","Daniel Afonso Gelsdorf","Bruno Ramos Camara"));
        buildFemaleTeams();
    }

    // Categoria feminina: Regionais e Brasileiro das listas oficiais CBDV 2026 de inscritos
    // ("Quem está na disputa?"), Seleção/Mundial/Juvenil CBDV-CPB-IBSA 2026 e Paralimpíada Paris 2024.
    // Onde a lista oficial traz menos de 6 atletas ou não publica elenco, completa só com time e posição.
    private void buildFemaleTeams(){
        // Regional Centro-Norte feminino 2026 (CBDV): 8 equipes
        fRegCentroNorte.add(team("AMC de Mato Grosso",84,"Carlos Henrique R. de Almeida","Claudia Paula Gonçalves de Amorim Oliveira","Doracil Maria de Oliveira","Isis Paes da Cruz","Denise Daniele Batista de Souza","Luzinete Antonia Pereira","Nicole Ochavano Lopez"));
        fRegCentroNorte.add(team("Capital CETEFE do Distrito Federal",83,"Gabriel Goulart Siqueira","Ana Paula Pereira dos Santos","Bruna Gomes da Silva","Leandra Dias Cordeiro","Elidjane Barroso Lopes","Kemilly Vitoria dos Santos Costa","Jessica dos Santos Martins"));
        fRegCentroNorte.add(team("ICEMAT de Mato Grosso",85,"Altemir Trapp","Ana Carolina Duarte Trapp","Neusimar Clemente dos Santos","Paolla Victoria Neves Martins","Luzia Eduarda Santos Borba","Larissa Sousa da Silva","Hoseanne Costa Pereira Lopes"));
        fRegCentroNorte.add(team("ISMAC de Mato Grosso do Sul",78,"Edison Montenegro Alonso","Thaiani Soares da Cruz","Ana Laura Niedack","Luzia de Alcântara Santana Lustosa","Benilce de Araujo Lourenço","Daiane Mendes Rodrigues","Graziele Mendes Marques"));
        fRegCentroNorte.add(team("ARDV de Mato Grosso",72,"Clovenilson da Silva Pires","Gessica Oliveira do Vale","Marly Rosa Borges","Maria Andrea Pereira dos Santos","Josiane Pereira dos Santos"));
        fRegCentroNorte.add(team("ASPAEGO de Goiás",73,"Jeannie Carolina Pizarro Ubilla","Kezia de Sena Pereira","Izamara Vieira da Silva","Luana Mendes Farias","Carolina Aragão Santos","Barbara Silva Laudino Moreira"));
        fRegCentroNorte.add(team("Louis Braille de Mato Grosso",71,"Evellyn Rezende Rocha","Janaina Kelly Cavalheiro","Maria de Fátima Andrade da Silva","Sandra Custodio Martins","Debora Camila de Oliveira"));
        fRegCentroNorte.add(team("RDM do Distrito Federal",72,"Angela Ferreira Costa","Ana Clara Mendes Correia","Jackeline Pereira da Silva","Kênia Luara Damásio da Silva","Mariana Oliveira dos Santos","Elaine Maria Mendes de Jesus"));
        // Regional Sudeste 1 feminino 2026 (CBDV): 9 equipes
        fRegSudeste1.add(team("ADEVIUDI de Minas Gerais",76,"Gilmar Inácio da Silva","Luciana Maria da Silva","Raquel Oliveira Lima","Giseli Ferreira da Silva","Loene Marrala Gomes Pereira de Oliveira","Sirlei Paula de Souza"));
        fRegSudeste1.add(team("ADEVIBEL de Minas Gerais",80,"Diego Valadares Godoy","Christiane Maria Moreira","Cristina Rodrigues da Silva","Joselita da Rocha dos Santos Nunes","Geslaine Elizabeth Silva","Melany Solange Olave Collao"));
        fRegSudeste1.add(team("APEBH de Minas Gerais",75,"Sabrina Miranda Brandão","Ana Isabella Coura Rocha","Sofia Massi Alves","Camila Carolina Carmo e Souza","Mirelle Souza da Silva","Maria Luiza Gomes de Souza"));
        fRegSudeste1.add(team("APAE Leopoldina de Minas Gerais",74,"Duany Ferreira Pereira","Maria Girleia Jardim","Camila dos Santos Throdoro","Maria Luzia Ferreira Carias","Rosângela Aparecida Celestino"));
        fRegSudeste1.add(team("IBC do Rio de Janeiro",79,"Monique da Silva Santanna","Ana Helena Alves Faria","Sarah Trindade Costa","Fabiane Cristina Alves","Miriam Lima Bizarria","Stefane Pereira da Costa","Alice Maria Lopes Furtado"));
        addReserve(find(fRegSudeste1,"IBC do Rio de Janeiro"),"Thais Pessoa Brittes"); // Thais Brittes, ex-IEPES/ES em 2026, é contratada do IBC/RJ para 2027 (Goalball BR, informado por Kauã em 2026-12-17)
        fRegSudeste1.add(team("ICBC de Minas Gerais",70,"Alvino Pereira de Aquino","Clenilva Amorim dos Santos","Luana Madalena Leocádio Fraga","Letícia Lombarde Vilela"));
        fRegSudeste1.add(team("IEPES do Espírito Santo",73,"Julio Cesar Moreira Paiva","Ana Júlia Soares Fernandes","Daniela Briel Costa","Samela Christina Christo Pereira","Eusilane Lopes Soares","Natieli Carolina Ferreira")); // Thais Brittes saiu para o IBC/RJ em 2027 (Goalball BR, informado por Kauã)
        fRegSudeste1.add(team("IVOS do Espírito Santo",74,"Oldorcas Adriana de Novais","Adriele Helmer de Souza","Ana Maria dos Santos Botelho","Francielly Almeida de Oliveira","Kelly dos Santos de Almeida Oliveira","Tania Maria Barbosa Xavier Neves","Andrielly Mariano Couto"));
        fRegSudeste1.add(team("SASJO do Rio de Janeiro",73,"Marcelo de Oliveira Coutinho","Claudia Marcia dos Santos Marques","Giovana Gomes Neves Silva","Janaina Berud Xavier","Raquel de Mello Castro","Verônica da Silva Ferreira","Verônica da Silva Gonçalves"));
        // Regional Sudeste 2 feminino 2026 (CBDV): 9 equipes, só São Paulo
        fRegSudeste2.add(team("SESI de São Paulo",90,"João Pedro Ferreira dos Santos","Ana Gabriely Brito Assunção","Ana Beatriz de Lima Bernado","Amanda Beatriz Saturnino Braz","Geovana Clara Costa de Moura","Danielle Villas Longhini","Sophia Braz dos Santos"));
        fRegSudeste2.add(team("Instituto Athlon de São Paulo",89,"Thiago Afonso Frango","Katia Aparecida Ferreira Silva","Jéssica Gomes Vitorino","Giorgiana de Pinho Lima Dantas","Israele Letícia Pereira Gomes","Larissa Santos de Espirito Saturnino","Moniza Aparecida de Lima"));
        fRegSudeste2.add(team("Santos de São Paulo",86,"Danilo de Souza Rong","Alaine Lilian da Silva Marques","Amanda Emilly Fernandes de Santana","Gabrielle Angelica Rodrigues Borghi","Carolina Senna Marques","Milena Alice Nogueira Moreno","Marleide Maria da Silva"));
        fRegSudeste2.add(team("INSEP de São Paulo",84,"Luciana de Tilio Matos Muller","Ana Beatriz Rocha Vilas Boas Simões","Angela de Souza Ocleciano","Carollaynne Caline da Cunha Silva","Erinelma da Silva Barbosa","Aline Vitória Rodrigues"));
        fRegSudeste2.add(team("IFP de São Paulo",82,"Emerson Ernesto da Silva","Angeliane Krislene do Nascimento Batista","Maria Aparecida Marques","Victoria Amorim do Nascimento","Emilly Victoria Barbosa da Silva","Viviane Aparecida dos Santos","Zaine de França Mariano"));
        fRegSudeste2.add(team("APADV de São Paulo",76,"Ricardo Aparecido de Oliveira","Mariana Bargas Gueiros Granja","Camila Bargas Gueiros Granja","Gleyse Priscila Portioli Henrique","Gecica de Sousa Silva","Jennifer Arazely Mamami Cheje"));
        fRegSudeste2.add(team("SFITC de São Paulo",73,"Flaviana Marciana Olinto","Ariana Feitosa Leite","Edna Aparecida Cavalcante","Ana Paula Aparecida Rocha","Pollyana Kever Silva Andrade","Keila Cristina Oliveira dos Santos"));
        fRegSudeste2.add(team("CADEVI de São Paulo",74,"Bruno Arruda da Mota","Sofia Bandeira dos Santos","Kamilly Melissa Rocha de Almeida Jorge","Gabriela Cristina Araujo Bibiano Oliveira","Julia Martins Tenório","Taina Barros Muniz"));
        fRegSudeste2.add(team("ADEVIRP de São Paulo",72,"Marisa Aparecida dos Santos Belisario","Ana Cecilia Barcelos","Isadora Carla Zagato da Silva","Jessimara Vitória da Rocha Neves","Lorraine Martins dos Santos"));
        // Regional Sul feminino 2026 (CBDV): 11 equipes
        fRegSul.add(team("IRM do Paraná",82,"Karine Mottin","Ana Beatriz da Conceição Gomes","Maria Eduarda Ferreira da Silva","Maria Luzia Ramos Lirio","Sinara Pedroso","Tamiris Silva Souza","Tamiris Aparecida Sinhuri de Lima"));
        fRegSul.add(team("ADEVIFOZ do Paraná",76,"Vander Mantovani de Sousa","Salete Maria Marafon Tomaz","Danielly de Sousa Veras","Odilha Aparecida Vieira dos Santos","Graciela Soledad Almada","Guelly Cristina Ortellado Wochner","Camila Beatriz Morinigo Mendoza"));
        fRegSul.add(team("AJIDEVI de Santa Catarina",75,"Bruno Eduardo Soares","Adria Rocha Santos","Catia Regina Pereira","Anice Nancyr Lopes","Simone Sabino Barreiro","Pérscilla Fuckner Schneider","Francisca Arlete de Sousa"));
        fRegSul.add(team("ADEA do Paraná",71,"Simone da Silva","Maria Eloir Barbosa Gritti","Jane Maria Pasuch","Angela Fatima Drago","Cristiane Freitas Leite"));
        fRegSul.add(team("APADEVI de Guarapuava do Paraná",73,"Juliana Rodrigues Lupepsa","Cleoni Belém Camargo","Evanize Andrade Bertão de Souza","Salete Aparecida Quadros","Célia de Oliveira dos Santos","Eloisa Marieta Lurdes Pedroso","Jeniffer Aparecida Rodrigues"));
        fRegSul.add(team("ACESA de Santa Catarina",80,"Leonardo Roberto Goulart","Daiani Domingos","Celia Gomez Hernando","Cineia de Oliveira","Airis Gomes dos Santos","Ester Nadiesca Giuliani","Heloiza Helena Freitas"));
        fRegSul.add(team("MAESTRO do Paraná",75,"Marcos Vinicius Gomes dos Santos","Lislaine Nathane dos Santos","Fernanda Eloa Ferreira","Lysamara Andreia Rubim","Milagros Soledad Soria Poretta","Cristiana Gomes do Rego"));
        fRegSul.add(team("APADEVI de Ponta Grossa do Paraná",73,"Patrícia Simões de Campos","Barbara Sabina Santos Silva","Stephanie Raianny Borba","Sônia Marques Velasco","Claudiane Dias Soares","Lurdes Milagros Del Valle Segovia"));
        fRegSul.add(team("APADAVIX de Santa Catarina",72,"Jean Carlos Lemos","Ediléia Heidemann Warmling","Patricia Machado","Zulmara Kuskoski Andrade","Marcia de Avila","Elizete Roque"));
        fRegSul.add(team("ADEVOSC de Santa Catarina",73,"Sandra Aparecida Ferron","Andrea Conceição Duarte","Maria Eduarda Cain Peinhopf","Ana Vitória Alves dos Santos","Winderlys Hamiri Herrera Carvajal","Samara Cristinn Pieroz"));
        fRegSul.add(team("APAC de Cascavel do Paraná",74,"Eduardo da Silva Antunes","Milagros Domingues Aballay","Yasmin Alves dos Reis Floriano","Rosicler Lurdes da Mota","Simine de Fatima Skura","Adriana da Costa Fonseca","Ilza Carla de Lara Diniz"));
        // Regional Nordeste feminino 2026 (CBDV): 10 equipes
        fRegNordeste.add(team("ICB da Bahia",82,"Marcio Peruna da Silva","Barabara Vitória de Jesus Oliveira","Lorena dos Santos Batista","Stephany Lisboa Santa Rita","Taina da Encarnação Campelo","Sofia Nicol Orquera"));
        fRegNordeste.add(team("CRP da Paraíba",78,"Leilson Pedro Freire","Analice Ernesto Lopes","Amanda Montenegro Silva","Mariela Elizabeth Almada","Ramine Nunes dos Santos","Bruna Maria Guedes Fernandes Santos"));
        fRegNordeste.add(team("IAPQ de Pernambuco",75,"Natashy Kelly Melo Barbosa","Brunna Rayssa Pereira do Nascimento","Michelle Caroline da Silva Gomes","Naely Vitoria Ferreira da Silva","Ana Paula de Almeida Martins","Assiria Angelina Batista da Silva","Bruna Santos Lima"));
        fRegNordeste.add(team("AJECE da Bahia",72,"Tassia Pereira Alves","Maria das Dores Luiz da Silva","Marinélia Ramos Santana","Maria Clara Silva Ribeiro","Kailana Santana Souza"));
        fRegNordeste.add(team("AFDV da Bahia",73,"Tattiana Côrtes Farias de Mendonça","Letícia dos Santos Silva","Ione de Jesus Pereira","Valdirene Vieira Bonfim","Débora Carvalho Santos","Sthefanie da Silva Guimarães"));
        fRegNordeste.add(team("ADEVIRN do Rio Grande do Norte",80,"Arthur Disnard Mangabeira Bentes","Jayne Cristina Vieira Soares","Josiele Cristina da Silva","Maélia Gomes de Souza","Vilma Lúcia Alves da Silva"));
        fRegNordeste.add(team("IERC do Rio Grande do Norte",76,"Ana Cláudia Alves de Souza Santos","Nagila Hellen Pereira da Silva","Luciana Ferreira da Silva","Maria Clara Diniz do Nascimento"));
        fRegNordeste.add(team("APEC de Pernambuco",74,"Edmar Sampaio dos Santos","Veronica Maria Rodrigues da Silva","Monica Freire","Gloria Maria Correia Tavares","Cristina de Matos Rodrigues","Joyce Wilca Neves da Silva"));
        fRegNordeste.add(team("ADESUL do Ceará",75,"Valéria Maria de Sousa Monteiro","Mariana da Silva","Maria Júlia Valentim dos Reis","Carla Cristina Nunes Rodrigues","Francisca Raíssa Porfírio da Silva","Karen Hellen da Silva Nascimento"));
        fRegNordeste.add(team("IEACN da Paraíba",74,"Renan Barros Rodrigues","Maria Clara Morais dos Santos","Maria Clara Galdino Delfino","Daiany Sabino de Souza","Aléxia Catarine de Lima Valença","Patricia Patryne Sousa da Silva","Rafaela Paulino Silva"));
        // Brasileiro Série A feminino 2026 (CBDV): 10 equipes; IFP, campeão da Série B 2026, sobe para 2027 no jogo.
        fSerieA.add(team("SESI de São Paulo",90,"João Pedro Ferreira dos Santos","Ana Gabriely Brito Assunção","Danielle Vilas Longhini","Geovana Clara Costa de Moura","Amanda Beatriz Saturnino Braz","Ana Beatriz de Lima Bernado","Sophia Braz dos Santos"));
        fSerieA.add(team("Instituto Athlon de São Paulo",91,"Thiago Afonso Frango","Kátia Aparecida Ferreira Silva","Giorgiana de Pinho Lima Dantas","Larissa Santos de Espirito Saturnino","Jéssica Gomes Vitorino","Israele Letícia Pereira Gomes","Moniza Aparecida de Lima"));
        fSerieA.add(team("Santos de São Paulo",86,"Cesar Augusto Vatrin Araujo","Alaine Lilian da Silva Marques","Amanda Emilly Fernandes de Santana","Gabrielle Angelica Rodrigues Borghi","Carolina Senna Marques","Marleide Maria da Silva","Milena Alice Nogueira Moreno"));
        fSerieA.add(team("INSEP de São Paulo",85,"Luciana Di Tilio Matos Muller","Ana Beatriz Rocha Vilas Boas Simões","Angela de Souza Ocleciano","Aline Vitoria Rodrigues","Carollayne Caline da Cunha Silva","Erinelma da Silva Barbosa","Rieko Takahashi"));
        fSerieA.add(team("ICEMAT de Mato Grosso",86,"Altemir Trapp","Neusimar Clemente dos Santos","Larissa Sousa da Silva","Hoseanne Costa Pereira Lopes","Flávia Rafaela Campos","Lihi Yehudith Ben David","Ana Carolina Duarte Ruas Custódio"));
        fSerieA.add(team("AMC de Mato Grosso",84,"Carlos Henrique R de Almeida","Claudia Paula Gonçalves de Amorim Oliveira","Doracil Maria de Oliveira","Denise Daniele Batista de Souza","Gécica de Sousa Silva","Luzinete Antonia Pereira","Gleyse Priscila Portioli Souza"));
        fSerieA.add(team("Capital CETEFE do Distrito Federal",83,"Gabriel Goulart Siqueira","Kemilly Vitoria dos Santos Costa","Elidjane Barroso Lopes","Ana Paula Pereira dos Santos","Jessica dos Santos Martins","Leandra Dias Cordeiro","Bruna Gomes da Silva"));
        fSerieA.add(team("ADEVIRN do Rio Grande do Norte",82,"Arthur Disnard Mangabeira Bentes","Jayne Cristina Vieira Soares","Josiele Cristina da Silva","Maria Luzia Ramos Lirio","Mailen Sol Benitez","Vilma Lúcia Alves da Silva","Ana Beatriz da Conceição Gomes"));
        fSerieB.add(team("ICB da Bahia",82,"Marcio Peruna da Silva","Barbara Vitória de Jesus Oliveira","Sofia Nicol Orquera","Tainá da Encarnação Campelo","Stephany Lisboa Santa Rita","Lorena dos Santos Batista"));
        fSerieA.add(team("IERC do Rio Grande do Norte",80,"Ana Cláudia Alves de Souza Santos","Luciana Ferreira da Silva","Nagila Hellen Pereira da Silva","Maria Clara Diniz do Nascimento","Luana Madalena Leocadio Fraga","Raquel Oliveira Lima","Natieli Carolina Ferreira"));
        fSerieA.add(team("IFP de São Paulo",83,"Emerson Ernesto da Silva","Angeliane Krislene do Nascimento Batista","Maria Aparecida Marques","Victoria Amorim do Nascimento","Emilly Victória Barbosa da Silva","Viviane Aparecida dos Santos","Zaine de França Mariano"));
        // Brasileiro Série B feminino 2027 no jogo: sem o IFP, que subiu, e com o ICB, rebaixado da Série A 2026 (CBDV).
        fSerieB.add(team("ACESA de Santa Catarina",80,"Leonardo Roberto Goulart","Celia Gomez Hernando","Daiani Domingos","Cineia de Oliveira","Mariana Bargas Gueiros Granja","Ester Nadiesca Giuliani","Airis Gomes dos Santos"));
        fSerieB.add(team("ADEVIBEL de Minas Gerais",79,"Diego Valadares Godoy","Christiane Maria Moreira","Geslaine Elizabeth Silva","Melany Solange Olave Collao","Camila Carolina Carmo e Souza","Joselita dos Santos","Ana Isabella Coura Rocha"));
        fSerieB.add(team("APAE Leopoldina de Minas Gerais",75,"Duany Ferreira Pereira","Maria Girleia Jardim","Maria Luzia Ferreira Carias","Rosângela Aparecida Celestino","Camila dos Santos Theodoro","Ana Julia Soares Fernandes")); // Thais Brittes não segue na APAE em 2027: contratada do IBC/RJ (Goalball BR, informado por Kauã)
        fSerieB.add(team("CRP da Paraíba",78,"Thiago Henrique Firmino da Costa","Tamiris Silva Souza","Fabrícia Lopes de Sousa","Amanda Montenegro Silva","Analice Ernesto Lopes","Almada Mariela Elizabeth","Rafaela Paulino Silva"));
        fSerieB.add(team("ISMAC de Mato Grosso do Sul",77,"Edison Montenegro Alonso","Aline Maciel Malte","Benilce de Araujo Lourenço","Camila Bargas Gueiros Granja","Daiane Mendes Rodrigues","Graziele Mendes Marques","Luzia de Alcântara Santana Lustosa"));
        // Seleção Brasileira feminina: principal do Mundial de Hangzhou 2026 (CBDV/CPB) e base do Mundial de Jovens 2026 (CBDV).
        Team brasilPrincipalF=team("Brasil Principal",90,"Alessandro Tosim","Ana Gabriely Brito Assunção","Danielle Vilas Longhini","Jéssica Gomes Vitorino","Larissa Santos de Espírito Saturnino","Moniza Aparecida de Lima","Victoria Amorim do Nascimento");
        Team brasilBaseF=team("Brasil de Base",84,"Márcio Rafael da Silva","Ana Beatriz Rocha Vilas Boas Simões","Kemilly Victória dos Santos Costa","Emilly Victoria Barbosa da Silva","Gabriela Cristina Araújo Bibiano Oliveira","Amanda Beatriz Saturnino Braz","Carolina Senna Marques");
        fBrazilTeams.add(brasilBaseF); fBrazilTeams.add(brasilPrincipalF);
        // Mundial principal feminino Hangzhou 2026: 16 seleções; nomes reais do Brasil, demais país e posição.
        fSeniorCountries.add(brasilPrincipalF);
        String[] seniorF={"China","Israel","Turquia","Estados Unidos","Argentina","Canadá","Finlândia","Grã-Bretanha","Grécia","Japão","México","Polônia","Coreia do Sul","Tailândia","Ucrânia"};
        int[] seniorFStrength={93,91,90,88,82,84,81,80,80,85,79,82,84,78,83};
        for(int i=0;i<seniorF.length;i++) fSeniorCountries.add(team(seniorF[i],seniorFStrength[i],"técnico de "+seniorF[i]));
        // Mundial Juvenil feminino Astana 2026 (IBSA): 12 seleções, classificação final; nomes onde a IBSA publicou.
        fCountries.add(brasilBaseF);
        fCountries.add(team("Israel",89,"técnico de Israel","Salsabil Sawaed","Reut Artzi"));
        fCountries.add(team("Turquia",88,"técnico da Turquia","Berfin Altan","Fatma Gul Guler Erman","Ceren Yilman"));
        fCountries.add(team("Polônia",84,"técnico da Polônia","Katarzyna Twardoch","Alicja Mazur"));
        fCountries.add(team("Austrália",82,"técnico da Austrália","Molly Smith","Chanakan Buakhao"));
        fCountries.add(team("NPT",81,"técnico do NPT"));
        fCountries.add(team("Estados Unidos",80,"técnico dos Estados Unidos","Reese Branch","Miriam Larson","Sarabeth Tate"));
        fCountries.add(team("Tailândia",79,"técnico da Tailândia"));
        fCountries.add(team("Coreia do Sul",78,"técnico da Coreia do Sul"));
        fCountries.add(team("Cazaquistão",77,"técnico do Cazaquistão"));
        fCountries.add(team("Alemanha",76,"técnico da Alemanha"));
        fCountries.add(team("Índia",74,"técnico da Índia"));
        // Paralimpíada Paris 2024 feminina: 8 seleções na classificação final; elencos medalhistas e do Brasil.
        fParalympicCountries.add(team("Turquia",92,"técnico da Turquia","Fatma Gül Güler","Reyhan Yılmaz","Sevda Altunoluk","Şeydanur Kaplan","Sevtap Altunoluk","Berfin Altan"));
        fParalympicCountries.add(team("Israel",90,"técnico de Israel","Elham Mahamid Ruzin","Noa Malka","Gal Hamrani","Ori Mizrahi","Roni Ohayon","Lihi Ben-David"));
        fParalympicCountries.add(team("China",90,"técnico da China","Zhang Xiling","Cao Zhenhua","Xu Miao","Wang Chunyan","Ke Peiying","Wang Chunhua"));
        fParalympicCountries.add(team("Brasil Principal",88,"Alessandro Tosim","Ana Gabriely Brito Assunção","Danielle Vilas Longhini","Geovana Clara Costa de Moura","Jéssica Gomes Vitorino","Kátia Aparecida Ferreira Silva","Moniza Aparecida de Lima"));
        fParalympicCountries.add(team("Canadá",84,"técnico do Canadá"));
        fParalympicCountries.add(team("Japão",84,"técnico do Japão"));
        fParalympicCountries.add(team("Coreia do Sul",82,"técnico da Coreia do Sul"));
        fParalympicCountries.add(team("França",78,"técnico da França"));
        // Jogos Juvenis CBDV 2026 feminino: seleções regionais juvenis, elencos reais da lista oficial.
        fRegionalYouth.add(team("Seleção Centro-Norte Juvenil",82,"Edison Montenegro e Jeannie Carolina Ubilla","Barbara Silva Laudino Moreira","Graziele Mendes Marques","Ana Laura Niedack","Kemilly Vitória dos Santos Costa","Thaiani Soares da Cruz","Paolla Vitória Neves Martins"));
        fRegionalYouth.add(team("Seleção Sudeste Dois Juvenil",85,"Bruno Arruda de Mota e Marisa Aparecida Belisário","Sofia Bandeira dos Santos","Amanda Beatriz Saturnino Braz","Júlia Martins Tenório","Emilly Victória Barbosa da Silva","Gabriela Cristina Araújo Bibiano Oliveira","Carolina Senna Marques"));
        fRegionalYouth.add(team("Seleção Sudeste Um Juvenil",80,"Monique da Silva Santanna e Diego Godoy","Ana Isabella Coura Rocha","Maria Luiza Gomes de Souza","Stefane Pereira da Costa","Alice Maria Lopes Furtado"));
        fRegionalYouth.add(team("Seleção Nordeste Juvenil",78,"Natashy Kelly Barbosa e Juciliane Nogueira","Francisca Raíssa Porfírio da Silva","Karen Hellen da Silva Nascimento","Mariana da Silva","Lorena dos Santos Batista","Naely Vitoria Ferreira da Silva","Brunna Rayssa Pereira do Nascimento"));
        fRegionalYouth.add(team("Seleção Sul Juvenil",77,"Karine Mottin e Felipe de Lima Gaspary","Ana Vitória Alves dos Santos","Winderlys Hamiri Herrera Carvajal","Odilha Aparecida Vieira dos Santos","Yasmin Alves dos Reis Floriano"));
    }
    private boolean isMenu(){ return state==State.MENU_MAIN||state==State.MENU_PLAYER||state==State.MENU_NAME_LETTERS||state==State.MENU_CATEGORY||state==State.MENU_SETTINGS||state==State.MENU_ABOUT||state==State.MENU_MODE||state==State.MENU_COMPETITION||state==State.MENU_TEAM||state==State.MENU_PERSON||state==State.MENU_SCENARIO||state==State.MENU_OPPONENT||state==State.ONLINE_MENU||state==State.ONLINE_AUTH_CHOICE||state==State.ONLINE_TEXT||state==State.ONLINE_COMPETITION||state==State.ONLINE_TEAM||state==State.ONLINE_PERSON||state==State.ONLINE_TABLE_NAME||state==State.ONLINE_TABLE_VISIBILITY||state==State.ONLINE_LIST||state==State.ONLINE_PLAYERS||state==State.ONLINE_INVITE||state==State.ONLINE_FRIEND_REQUEST||state==State.KEYBOARD_CHOICE||state==State.ONLINE_BOT_CATEGORY||state==State.ONLINE_BOT_THEME||state==State.ONLINE_BOT_MODE||state==State.ONLINE_BOT_LIST||state==State.ONLINE_CATEGORY||state==State.ONLINE_FRIENDS||state==State.ONLINE_PROFILE||state==State.ONLINE_MESSAGES||state==State.ONLINE_CHAT||state==State.ONLINE_BOT_LEVEL||state==State.ONLINE_RANKING||state==State.UPDATE_AVAILABLE||state==State.UPDATE_DOWNLOADING||state==State.UPDATE_ERROR||state==State.UPDATE_READY||state==State.UPDATE_INSTALLING||state==State.ONLINE_WAIT||state==State.TALKBACK_SUSPEND||state==State.TALKBACK_RESUME; }
    private boolean female(){ return categoryIndex==1; }
    private String categoryName(){ return female()?"feminina":"masculina"; }
    private String modeName(){ return modeIndex==1?"escolher jogador, pessoa real do elenco":"jogar com meu nome de usuário, "+playerName; }
    private String activeName(){ return modeIndex==1&&chosenPersonName!=null&&!chosenPersonName.trim().isEmpty()?chosenPersonName:playerName; }
    private void saveCategoryMode(){ try{ getSharedPreferences("goalball",MODE_PRIVATE).edit().putInt("categoryIndex",categoryIndex).putInt("modeIndex",modeIndex).apply(); }catch(Exception ignored){} }
    private List<Player> roster(Team t){ List<Player> r=new ArrayList<>(); if(t==null) return r; r.addAll(Arrays.asList(t.starters)); r.addAll(Arrays.asList(t.reserves)); return r; }
    private boolean isPlaceholder(Player pl){ return pl.name.startsWith("ala esquerda do ")||pl.name.startsWith("pivô do ")||pl.name.startsWith("ala direita do "); }
    private List<Player> realRoster(Team t){ List<Player> r=new ArrayList<>(); for(Player pl:roster(t)) if(!isPlaceholder(pl)) r.add(pl); return r; }
    private String competitionInfoText(){
        if(competitionIndex==10) return female()?"Paralimpíada, categoria feminina. Só seleções de países, com as oito seleções femininas dos Jogos Paralímpicos de Paris de dois mil e vinte e quatro: Turquia, Israel, China, Brasil, Canadá, Japão, Coreia do Sul e França.":"Paralimpíada, categoria masculina. Só seleções de países, com as oito seleções masculinas dos Jogos Paralímpicos de Paris de dois mil e vinte e quatro: Japão, Ucrânia, Brasil, China, Irã, Estados Unidos, França e Egito.";
        if(competitionIndex==0&&female()) return "Campeonato Brasileiro Série A, categoria feminina, temporada dois mil e vinte e sete no jogo, com elencos oficiais de dois mil e vinte e seis. O IFP foi campeão da Série B feminina em dois mil e vinte e seis e subiu para a Série A; o ICB caiu para a Série B. Os grupos de dois mil e vinte e sete ainda não foram publicados pela CBDV. No formato de dois mil e vinte e seis, o feminino tinha dez times em dois grupos de cinco, e as duas melhores de cada grupo iam para as semifinais. Só clubes da elite, nada de seleção aqui.";
        if(competitionIndex==1&&female()) return "Campeonato Brasileiro Série B, categoria feminina, temporada dois mil e vinte e sete no jogo, com elencos oficiais de dois mil e vinte e seis. O IFP não está mais aqui, porque subiu para a Série A.";
        return "Categoria "+categoryName()+". "+competitionInfo[competitionIndex];
    }
    private List<Team> myPool(){
        if(female()){
            switch(competitionIndex){
                case 0: return fSerieA;
                case 1: return fSerieB;
                case 2: return fRegCentroNorte;
                case 3: return fRegSudeste1;
                case 4: return fRegSudeste2;
                case 5: return fRegSul;
                case 6: return fRegNordeste;
                case 7: case 12: return fBrazilTeams;
                case 8: return fSeniorCountries;
                case 9: return fCountries;
                case 10: return fParalympicCountries;
                default: return fRegionalYouth;
            }
        }
        switch(competitionIndex){
            case 0: return serieA;
            case 1: return serieB;
            case 2: return regCentroNorte;
            case 3: return regSudeste1;
            case 4: return regSudeste2;
            case 5: return regSul;
            case 6: return regNordeste;
            case 7: case 12: return brazilTeams;
            case 8: return seniorCountries;
            case 9: return countries;
            case 10: return paralympicCountries;
            default: return regionalYouth;
        }
    }
    private List<Team> opponentPool(){
        if(competitionIndex==7||competitionIndex==12){
            List<Team> foreign=new ArrayList<>();
            for(Team t: (female()?fSeniorCountries:seniorCountries)) if(!t.name.startsWith("Brasil")) foreign.add(t);
            return foreign;
        }
        return myPool();
    }
    // Offline, masculino/feminino só é perguntado na hora de começar a
    // jogar (depois de escolher Jogar offline), nunca na abertura do jogo.
    // A lista combinada fica só como apoio interno, fora do fluxo do jogador.
    private java.util.List<Team> combinedTeamChoices(){
        java.util.List<Team> out=new ArrayList<>(); int saved=categoryIndex;
        categoryIndex=0; out.addAll(myPool()); categoryIndex=1; out.addAll(myPool()); categoryIndex=saved; return out;
    }
    private int combinedTeamCount(){ int saved=categoryIndex; categoryIndex=0; int a=myPool().size(); categoryIndex=1; int b=myPool().size(); categoryIndex=saved; return a+b; }
    private String combinedTeamLabel(int idx){
        int saved=categoryIndex; categoryIndex=0; java.util.List<Team> masc=myPool();
        if(idx<masc.size()){ categoryIndex=saved; return masc.get(idx).name+", masculino"; }
        categoryIndex=1; java.util.List<Team> fem=myPool(); categoryIndex=saved;
        int j=Math.max(0,Math.min(idx-masc.size(),fem.size()-1)); return fem.get(j).name+", feminino";
    }
    private void applyCombinedTeamChoice(int idx){
        int saved=categoryIndex; categoryIndex=0; int mascSize=myPool().size();
        if(idx<mascSize){ categoryIndex=0; teamIndex=idx; }
        else { categoryIndex=1; teamIndex=Math.max(0,idx-mascSize); }
        teamChoiceIndex=idx; saveCategoryMode();
    }
    private int letterOptionCount(){ return letters.length()+2; } // letras+espaço, apagar letra, terminar
    private String letterOptionName(){
        if(letterIndex<26) return String.valueOf(letters.charAt(letterIndex));
        if(letterIndex==26) return "espaço";
        if(letterIndex==27) return "apagar letra";
        return "terminar";
    }
    private String currentMenuPrompt(){
        if(state==State.TALKBACK_SUSPEND) return talkBackSuspendPrompt();
        if(state==State.TALKBACK_RESUME) return talkBackResumePrompt();
        if(state==State.ONLINE_WAIT) return "Mesa criada e esperando outro jogador. Você ainda está nos menus, com TalkBack. Quando a partida começar, aparece o aviso escrito para suspender o TalkBack.";
        if(state==State.UPDATE_AVAILABLE) return updateAvailablePrompt();
        if(state==State.UPDATE_DOWNLOADING) return updateDownloadingPrompt();
        if(state==State.UPDATE_ERROR) return updateErrorPrompt();
        if(state==State.UPDATE_READY) return updateReadyPrompt();
        if(state==State.UPDATE_INSTALLING) return updateInstallingPrompt();
        if(state.name().startsWith("ONLINE")) return onlinePrompt();
        if(state==State.MENU_CATEGORY) return "Hora de jogar offline. Categoria "+categoryOptions[categoryIndex]+". Escolha masculino ou feminino agora, só na hora de começar a jogar. Depois você escolhe a competição e o time dessa categoria.";
        if(state==State.MENU_SETTINGS) return "Configurações. "+settingsOptions()[settingsIndex]+". Deslize para passar as opções e toque duas vezes para escolher. Nos volumes, cada toque diminui vinte e cinco por cento; depois de zero, volta para cem por cento.";
        if(state==State.MENU_ABOUT) return aboutGameText()+" Toque duas vezes para voltar às configurações.";
        if(state==State.MENU_MODE) return "Como você quer jogar? "+modeOptions[modeIndex]+". Jogar com meu nome de usuário usa o perfil "+playerName+" em quadra. Escolher jogador deixa você escolher um time e uma pessoa real daquele elenco para jogar como ela.";
        if(state==State.MENU_MAIN) return "Menu principal. "+mainMenuOptions[mainMenuIndex]+". "+(mainMenuIndex==0?"Jogar online: conta com nome de usuário e senha, igual Play Um e Game Lounge. Dentro tem criar mesa, entrar em uma mesa vendo se está aberta ou ocupada, meus amigos, chat com voz ao vivo ou texto e adicionar bot na sua mesa.":mainMenuIndex==1?"Jogar offline: na hora de começar, escolha masculino ou feminino, depois a competição, o time e o adversário. Modo "+modeName()+".":"Deslize o dedo para passar as opções e toque duas vezes para escolher.");
        if(state==State.MENU_COMPETITION) return "Competição offline, times masculinos e femininos na mesma lista, modo "+modeName()+". "+competitions[competitionIndex]+". "+competitionInfoText();
        if(state==State.KEYBOARD_CHOICE) return "Como você quer escrever? "+keyboardOptions[keyboardChoiceIndex]+". Teclado normal do celular abre o teclado de sempre, com TalkBack. Teclado do jogo é letra por letra, tocando na tela. Escolha o que for mais fácil para você.";
        if(state==State.MENU_PLAYER) return "Quem vai jogar neste aparelho? "+playerOptions[playerOptionIndex]+". Você pode escrever seu nome no teclado normal do celular, montar letra por letra no teclado do jogo, ou escolher um nome pronto. "+(hasSavedPlayer?"Jogador atual salvo neste aparelho: "+playerName+".":"Nenhum nome salvo ainda neste aparelho. Escolha o seu nome para começar.");
        if(state==State.MENU_NAME_LETTERS) return "Monte seu nome. Opção atual: "+letterOptionName()+". Nome até agora: "+(builtName.isEmpty()?"vazio":builtName)+". Deslize para passar as opções, incluindo apagar letra, espaço e terminar. Toque duas vezes para confirmar a opção. Dois dedos também termina o nome.";
        if(state==State.MENU_TEAM) return "Seu time "+categoryName()+". "+myPool().get(Math.max(0,Math.min(teamChoiceIndex,myPool().size()-1))).name+". "+(modeIndex==1?"Depois você escolhe uma pessoa real deste elenco para jogar como ela.":"Você joga com o seu nome de usuário, "+playerName+".");
        if(state==State.MENU_PERSON){ Team t=myPool().get(teamIndex); List<Player> people=realRoster(t); if(people.isEmpty()) return "Escolher jogador. O elenco real do "+t.name+" não foi publicado na fonte oficial, então não dá para escolher uma pessoa real deste time sem inventar. Toque no centro para voltar e trocar de time, ou troque o modo para jogar com seu nome de usuário."; Player pl=people.get(Math.min(personIndex,people.size()-1)); return "Escolher jogador do "+t.name+", categoria "+categoryName()+". "+pl.display()+". Toque duas vezes para jogar como "+pl.name+" em quadra."; }
        if(state==State.MENU_SCENARIO) return "Mesa da partida, na hora de jogar. Escolhido agora: "+(soloScenario?"jogar só com um, "+mesaWho()+" sem companheiros":"jogar com os três titulares do meu time, você e dois companheiros em quadra")+". Tempo: "+matchDurationLabel()+". Opção atual: "+scenarioOptionLabel(scenarioIndex)+". Deslize para passar e toque duas vezes para escolher. No fim, escolha Começar partida.";
        if(state==State.MENU_OPPONENT) return "Adversário. "+opponentPool().get(opponentIndex).name+".";
        return "";
    }
    private String shortMenuLabel(){
        try{
        if(state==State.MENU_MAIN) return mainMenuOptions[mainMenuIndex];
        if(state==State.MENU_COMPETITION||state==State.ONLINE_COMPETITION) return competitions[Math.max(0,Math.min(12,competitionIndex))];
        if(state==State.MENU_TEAM) return safeTeamName(myPool(),teamChoiceIndex)+", "+categoryName();
        if(state==State.ONLINE_TEAM) return myPool().get(Math.max(0,Math.min(teamIndex,myPool().size()-1))).name;
        if(state==State.MENU_OPPONENT) return opponentPool().get(Math.max(0,Math.min(opponentIndex,opponentPool().size()-1))).name;
        if(state==State.MENU_PERSON||state==State.ONLINE_PERSON){ List<Player> people=realRoster(myPool().get(teamIndex)); return people.isEmpty()?"elenco real não publicado":people.get(Math.max(0,Math.min(personIndex,people.size()-1))).display(); }
        if(state==State.MENU_SCENARIO) return scenarioOptionLabel(scenarioIndex);
        if(state==State.MENU_CATEGORY) return categoryOptions[categoryIndex];
        if(state==State.MENU_SETTINGS) return settingsOptions()[settingsIndex];
        if(state==State.MENU_ABOUT) return "Sobre o jogo";
        if(state==State.MENU_MODE) return modeOptions[modeIndex];
        if(state==State.MENU_PLAYER) return playerOptions[playerOptionIndex];
        if(state==State.MENU_NAME_LETTERS) return letterOptionName();
        if(state==State.KEYBOARD_CHOICE) return keyboardOptions[keyboardChoiceIndex];
        if(state==State.UPDATE_AVAILABLE) return updateOptions[updateOptionIndex];
        if(state==State.UPDATE_DOWNLOADING) return updateProgressPercent+" por cento carregando";
        if(state==State.UPDATE_ERROR) return updateErrorOptions()[updateOptionIndex2];
        if(state==State.UPDATE_READY) return updateReadyOptions()[updateOptionIndex2];
        if(state==State.UPDATE_INSTALLING) return "instalando, aguarde";
        if(state==State.ONLINE_MENU) return onlineMenuOptions()[Math.max(0,Math.min(onlineMenuIndex,onlineMenuOptions().length-1))];
        if(state==State.ONLINE_AUTH_CHOICE) return onlineAuthOptions[onlineAuthIndex];
        if(state==State.ONLINE_TEXT) return onlineLetterName();
        if(state==State.ONLINE_TABLE_NAME) return tableNameOptions()[onlineTableNameIndex];
        if(state==State.ONLINE_TABLE_VISIBILITY) return tableVisibilityOptions()[Math.max(0,Math.min(tableVisibilityIndex,2))];
        if(state==State.ONLINE_BOT_CATEGORY) return botCategoryIndex<botCategories.length?botCategories[botCategoryIndex]:"voltar";
        if(state==State.ONLINE_BOT_THEME) return botThemeIndex<botThemeNames[botCategoryIndex].length?botThemeNames[botCategoryIndex][botThemeIndex]:"voltar";
        if(state==State.ONLINE_BOT_MODE) return botModeIndex<botModeNames.length?botModeNames[botModeIndex]:"voltar";
        if(state==State.ONLINE_BOT_LIST) return botIndex<currentBotNames().length?("Bot "+currentBotNames()[botIndex]):"voltar";
        if(state==State.ONLINE_BOT_LEVEL) return botLevel<3?("Nível "+botLevelNames[botLevel]):"voltar";
        if(state==State.ONLINE_CATEGORY) return onlineCategoryIndex<2?categoryOptions[onlineCategoryIndex]:"voltar";
        if(state==State.ONLINE_FRIENDS) return onlineFriendIndex>=onlineFriends.size()?(friendsReturnState==State.ONLINE_WAIT?"voltar para a mesa":"voltar ao menu do online"):friendSpoken(onlineFriends.get(Math.max(0,Math.min(onlineFriendIndex,onlineFriends.size()-1))));
        if(state==State.ONLINE_PROFILE) return profileOptions()[Math.max(0,Math.min(onlineProfileIndex,profileOptions().length-1))];
        if(state==State.ONLINE_MESSAGES) return onlineMessages.isEmpty()?"nenhuma mensagem":messageSpoken(onlineMessages.get(Math.max(0,Math.min(onlineMessageIndex,onlineMessages.size()-1))));
        if(state==State.ONLINE_CHAT) return chatOptions()[Math.max(0,Math.min(chatIndex,chatOptions().length-1))];
        if(state==State.ONLINE_WAIT) return onlineWaitOptions()[Math.max(0,Math.min(onlineWaitIndex,onlineWaitOptions().length-1))];
        if(state==State.ONLINE_LIST) return onlineTables.isEmpty()?"nenhuma mesa":tableSpoken(onlineTables.get(Math.max(0,Math.min(onlineListIndex,onlineTables.size()-1))));
        if(state==State.ONLINE_PLAYERS) return onlinePlayers.isEmpty()?"nenhum jogador":playerSpoken(onlinePlayers.get(Math.max(0,Math.min(onlinePlayerIndex,onlinePlayers.size()-1))));
        if(state==State.ONLINE_RANKING) return onlineRanking.isEmpty()?"ranking vazio":rankingSpoken(Math.max(0,Math.min(onlineRankingIndex,onlineRanking.size()-1)));
        if(state==State.ONLINE_INVITE) return invitePromptOptions()[Math.max(0,Math.min(invitePromptIndex,2))];
        if(state==State.ONLINE_FRIEND_REQUEST) return friendRequestPromptOptions()[Math.max(0,Math.min(friendRequestPromptIndex,2))];
        if(state==State.ONLINE_WAIT) return "esperando outro jogador";
        if(state==State.TALKBACK_SUSPEND) return "suspender o TalkBack para jogar";
        if(state==State.TALKBACK_RESUME) return "reativar o TalkBack";
        }catch(Exception ignored){}
        return currentMenuPrompt();
    }
    private String menuHowTo(){ return isTalkBackOn()?"Use o TalkBack nos menus: deslize para passar pelos botões e toque duas vezes para escolher.":"Toque num botão para escolher, ou deslize e toque duas vezes."; }
    private void scheduleIdleRepeat(){
        handler.removeCallbacks(idleRepeat);
        if(isMenu()||state==State.ATTACK||state==State.PRACTICE_ATTACK) handler.postDelayed(idleRepeat,6000);
    }
    private void vibrate(long ms){
        if(!vibrationEnabled) return;
        try{
            Vibrator v=(Vibrator)getSystemService(Context.VIBRATOR_SERVICE);
            if(v!=null) v.vibrate(VibrationEffect.createOneShot(ms,VibrationEffect.DEFAULT_AMPLITUDE));
        }catch(Exception ignored){}
    }
    private void touchFeedback(){ vibrate(45); menuMoveSound(); }
    private void confirmFeedback(){ vibratePattern(new long[]{0,45,45,70}); menuConfirmSound(); }

    @Override public void onInit(int status){
        try{
        if(status==TextToSpeech.SUCCESS && tts!=null){
            int r=tts.setLanguage(new Locale("pt","BR"));
            if(r==TextToSpeech.LANG_MISSING_DATA||r==TextToSpeech.LANG_NOT_SUPPORTED) tts.setLanguage(Locale.getDefault());
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){
                public void onStart(String id){}
                public void onDone(String id){ handler.post(()->{speaking=false; speakNext();}); }
                @Deprecated public void onError(String id){ handler.post(()->{speaking=false; speakNext();}); }
                public void onError(String id,int code){ handler.post(()->{speaking=false; speakNext();}); }
            });
            ttsReady=true;
            showMenu(true);
        } else {
            // Sem TTS o jogo continua aberto e jogável pelo toque e pela tela.
            ttsReady=false;
            try{ updateScreen(); scheduleIdleRepeat(); }catch(Exception ignored){}
        }
        }catch(Exception e){
            ttsReady=false;
            try{ updateScreen(); }catch(Exception ignored){}
        }
    }

    private void say(Speaker sp,String text){
        // Nos menus com TalkBack ligado, quem fala é o TalkBack (botões acessíveis),
        // sem narrador interno dobrando a fala. Na partida, narrador interno assume.
        if(isMenu() && isTalkBackOn()){
            lastEvent=text;
            try{ if(menuTitle!=null) menuTitle.announceForAccessibility(text); }catch(Exception ignored){}
            try{ updateScreen(); }catch(Exception ignored){}
            return;
        }
        speechQueue.add(new String[]{sp.name(),text,""});
        speakNext();
    }
    // Comando de árbitro com áudio real autorizado quando o arquivo existir
    // em res/raw; sem arquivo, fala o mesmo comando na voz atual do árbitro.
    private void sayRefereeCommand(String text,String rawName){
        if(isMenu() && isTalkBackOn()){ say(Speaker.REFEREE,text); return; }
        speechQueue.add(new String[]{Speaker.REFEREE.name(),text,rawName==null?"":rawName});
        speakNext();
    }
    private boolean isTalkBackOn(){
        try{
            AccessibilityManager am=(AccessibilityManager)getSystemService(Context.ACCESSIBILITY_SERVICE);
            return am!=null && am.isEnabled() && am.isTouchExplorationEnabled();
        }catch(Exception e){ return false; }
    }
    private String talkBackSuspendPrompt(){
        return "Hora de jogar"+(pendingMatchLabel.isEmpty()?"":": "+pendingMatchLabel)+". Suspenda o TalkBack para jogar, igual Game Lounge. "
            +"Nos menus você usou o TalkBack normalmente. Só na partida o toque é direto e o narrador do jogo fala tudo. "
            +"O jogo não consegue suspender o TalkBack sozinho automaticamente. Use o atalho de acessibilidade do seu celular, o menu do TalkBack para pausar o feedback, ou segure os botões de volume para cima e para baixo juntos se esse atalho estiver ligado. "
            +"Assim que você suspender, o narrador do jogo aparece sozinho, fala que está pronto e a partida começa. Se quiser começar na hora, toque duas vezes em qualquer lugar da tela."
            +(readerNoticeMessage.isEmpty()?"":" "+readerNoticeMessage);
    }
    private String talkBackResumePrompt(){
        return "Partida encerrada. Reative o TalkBack para voltar aos menus. "
            +"O jogo não consegue reativar o TalkBack sozinho automaticamente. Use o mesmo atalho de acessibilidade, o botão de acessibilidade, ou segure os botões de volume para cima e para baixo juntos se esse atalho estiver ligado. "
            +"Assim que você reativar, o jogo volta sozinho para os menus. Se preferir, continue sem reativar agora e use os botões tocando direto.";
    }
    private void requestMatchStart(Runnable start,Runnable cancel,String label){
        if(!isTalkBackOn()){ directTouchMatchActive=true; start.run(); return; }
        pendingMatchStart=start; pendingMatchCancel=cancel; pendingMatchLabel=label==null?"":label; readerNoticeMessage="";
        readerGateAutoStarting=false; lastReaderGateTapAt=0;
        handler.removeCallbacks(idleRepeat); clearSpeech();
        state=State.TALKBACK_SUSPEND; updateScreen();
        handler.removeCallbacks(readerGateWatcher); handler.removeCallbacks(inviteWatcher); inviteWatcherStarted=false; handler.postDelayed(readerGateWatcher,400);
        try{ if(menuTitle!=null) menuTitle.announceForAccessibility(talkBackSuspendPrompt()); }catch(Exception ignored){}
    }
    private void checkReaderGateTransition(){
        try{
            if(state==State.TALKBACK_SUSPEND && !isTalkBackOn()) onTalkBackSuspendedDetected();
            else if(state==State.TALKBACK_RESUME && isTalkBackOn()) onTalkBackResumedDetected();
        }catch(Exception ignored){}
    }
    private void onTalkBackSuspendedDetected(){
        if(state!=State.TALKBACK_SUSPEND||readerGateAutoStarting) return;
        readerGateAutoStarting=true;
        // Narradorzinho interno ativa sozinho: fala que está pronto e a
        // partida começa sem precisar achar botão. Toque duplo em qualquer
        // lugar começa na hora (ver onTouchEvent).
        clearSpeech();
        sayNow(Speaker.NARRATOR,"Narrador do jogo ativado. Pronto para jogar. A partida vai começar. Toque duas vezes em qualquer lugar da tela para começar agora.");
        try{ vibratePattern(new long[]{0,120,80,180}); }catch(Exception ignored){}
        handler.postDelayed(()->{ if(state==State.TALKBACK_SUSPEND) confirmTalkBackSuspended(); },3400);
    }
    private void onTalkBackResumedDetected(){
        if(state!=State.TALKBACK_RESUME) return;
        confirmTalkBackResume();
    }
    private void confirmTalkBackSuspended(){
        if(isTalkBackOn()){
            readerNoticeMessage="Ainda detectei o TalkBack ligado. Suspenda o TalkBack primeiro e depois toque no centro da tela.";
            menuSignature=""; updateScreen();
            try{ if(menuTitle!=null) menuTitle.announceForAccessibility(readerNoticeMessage); }catch(Exception ignored){}
            return;
        }
        handler.removeCallbacks(readerGateWatcher);
        Runnable start=pendingMatchStart;
        pendingMatchStart=null; pendingMatchCancel=null; pendingMatchLabel=""; readerNoticeMessage=""; readerGateAutoStarting=false; lastReaderGateTapAt=0;
        directTouchMatchActive=true;
        if(start!=null) start.run();
    }
    private void cancelTalkBackSuspend(){
        handler.removeCallbacks(readerGateWatcher); readerGateAutoStarting=false; lastReaderGateTapAt=0;
        Runnable cancel=pendingMatchCancel;
        pendingMatchStart=null; pendingMatchCancel=null; pendingMatchLabel=""; readerNoticeMessage="";
        if(cancel!=null) cancel.run();
        else { mainMenuIndex=0; state=State.MENU_MAIN; showMenu(false); }
    }
    private void requestReturnToMenus(Runnable back){
        if(!directTouchMatchActive){ back.run(); return; }
        pendingMenuReturn=back; handler.removeCallbacks(idleRepeat); clearSpeech(); lastReaderGateTapAt=0;
        state=State.TALKBACK_RESUME; updateScreen();
        handler.removeCallbacks(readerGateWatcher); handler.postDelayed(readerGateWatcher,400);
        if(isTalkBackOn()){ try{ if(menuTitle!=null) menuTitle.announceForAccessibility(talkBackResumePrompt()); }catch(Exception ignored){} }
        else say(Speaker.NARRATOR,talkBackResumePrompt());
    }
    private void confirmTalkBackResume(){
        handler.removeCallbacks(readerGateWatcher); lastReaderGateTapAt=0;
        Runnable back=pendingMenuReturn; pendingMenuReturn=null; directTouchMatchActive=false;
        if(back!=null) back.run();
        else { mainMenuIndex=0; state=State.MENU_MAIN; showMenu(false); }
    }
    private void sayNow(Speaker sp,String text){
        speechQueue.clear(); try{ if(ttsReady && tts!=null) tts.stop(); }catch(Exception ignored){}
        try{ if(refereeVoicePlayer!=null){ refereeVoicePlayer.stop(); refereeVoicePlayer.release(); refereeVoicePlayer=null; } }catch(Exception ignored){}
        speaking=false; say(sp,text);
    }
    private void speakNext(){
        if(speaking||speechQueue.isEmpty()) return;
        // Áudio real de árbitro não depende do TTS: toca mesmo sem TTS pronto.
        String[] head=speechQueue.peek();
        if(head!=null && head.length>2 && !head[2].isEmpty() && playRecordedReferee(head)) return;
        if(!ttsReady||tts==null) return;
        try{
        String[] item=speechQueue.poll(); speaking=true; speakingSince=System.currentTimeMillis();
        Speaker sp=Speaker.valueOf(item[0]);
        float pitch=1.0f, rate=isMenu()?0.82f:0.98f; // ritmo normalzinho (Kauã: estava muito rápido)
        if(sp==Speaker.REFEREE){pitch=item[1].startsWith("Play")?0.72f:0.82f;rate=item[1].startsWith("Play")?0.82f:0.90f;}
        if(sp==Speaker.COMMENTATOR){pitch=1.10f;rate=1.02f;}
        if(sp==Speaker.COACH){pitch=0.92f;rate=0.96f;}
        if(sp==Speaker.PLAYER){pitch=1.05f;rate=1.0f;}
        tts.setPitch(pitch); tts.setSpeechRate(rate);
        Bundle params=new Bundle(); params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME,sp==Speaker.REFEREE?0.84f*refereeVolumeFactor():1.0f); // árbitro um pouquinho mais baixo (pedido de Kauã)
        tts.speak(item[1],TextToSpeech.QUEUE_FLUSH,params,"u"+System.nanoTime());
        lastEvent=item[1]; updateScreen();
        }catch(Exception e){ speaking=false; }
    }
    private MediaPlayer refereeVoicePlayer;
    // Toca o comando gravado se o arquivo autorizado estiver no APK.
    // Retorna false sem consumir a fila quando não há arquivo, para o
    // speakNext falar o comando na voz atual do árbitro.
    private boolean playRecordedReferee(String[] item){
        MediaPlayer mp=null;
        try{
            int resId=getResources().getIdentifier(item[2],"raw",getPackageName());
            if(resId==0) return false;
            mp=createRawPlayer(resId,AudioAttributes.CONTENT_TYPE_SPEECH);
            if(mp==null) return false;
            try{ if(refereeVoicePlayer!=null){ refereeVoicePlayer.stop(); refereeVoicePlayer.release(); } }catch(Exception ignored){}
            speechQueue.poll(); speaking=true; speakingSince=System.currentTimeMillis(); refereeVoicePlayer=mp;
            mp.setVolume(0.88f*refereeVolumeFactor(),0.88f*refereeVolumeFactor()); // árbitro um pouquinho mais baixo, sem sumir
            final MediaPlayer player=mp;
            mp.setOnCompletionListener(m->{ try{m.release();}catch(Exception ignored){} if(refereeVoicePlayer==m){ refereeVoicePlayer=null; speaking=false; speakNext(); } });
            mp.setOnErrorListener((m,a,b)->{ try{m.release();}catch(Exception ignored){} if(refereeVoicePlayer==m){ refereeVoicePlayer=null; speaking=false; say(Speaker.REFEREE,item[1]); } return true; });
            lastEvent=item[1]; updateScreen(); player.start(); return true;
        }catch(Exception e){
            // Não deixar speaking travado: era um jeito de o árbitro tocar
            // uma vez e nunca mais. Sem o corte, fala na voz do árbitro.
            try{ if(mp!=null) mp.release(); }catch(Exception ignored){}
            if(refereeVoicePlayer==mp) refereeVoicePlayer=null;
            speaking=false;
            String[] head=speechQueue.peek();
            if(head==item) speechQueue.poll();
            say(Speaker.REFEREE,item[1]);
            return true;
        }
    }
    // Árbitro CBDV direto no online: fora da fila de fala, para o próximo
    // evento (clearSpeech) não cortar o "Quiet please", apito e "Play"
    // antes de tocar. Um player só: o novo substitui o anterior.
    private MediaPlayer refereeDirectPlayer;
    private int onlineRefereePlayedForSeq=-1;
    private void playRefereeCbdvDirect(){
        MediaPlayer mp=null;
        try{
            mp=createRawPlayer(R.raw.referee_quiet_apito_play_cbdv,AudioAttributes.CONTENT_TYPE_SPEECH);
            if(mp==null){ whistleSound(false); say(Speaker.REFEREE,"Play!"); return; }
            try{ if(refereeDirectPlayer!=null){ refereeDirectPlayer.stop(); refereeDirectPlayer.release(); } }catch(Exception ignored){}
            refereeDirectPlayer=mp;
            mp.setVolume(0.95f*refereeVolumeFactor(),0.95f*refereeVolumeFactor());
            mp.setOnCompletionListener(m->{ try{m.release();}catch(Exception ignored){} if(refereeDirectPlayer==m) refereeDirectPlayer=null; });
            mp.setOnErrorListener((m,a,b)->{ try{m.release();}catch(Exception ignored){} if(refereeDirectPlayer==m) refereeDirectPlayer=null; return true; });
            mp.start();
        }catch(Exception e){
            try{ if(mp!=null) mp.release(); }catch(Exception ignored){}
            if(refereeDirectPlayer==mp) refereeDirectPlayer=null;
            whistleSound(false); say(Speaker.REFEREE,"Play!");
        }
    }
    private void clearSpeech(){ speechQueue.clear(); try{ if(ttsReady && tts!=null) tts.stop(); }catch(Exception ignored){} try{ if(refereeVoicePlayer!=null){ refereeVoicePlayer.stop(); refereeVoicePlayer.release(); refereeVoicePlayer=null; } }catch(Exception ignored){} speaking=false; }

    private String scoreText(){ return myTeam.name+" "+myScore+", "+opponent.name+" "+oppScore; }
    private String clockText(){
        if(matchClockStarted){
            long remainingMs=state==State.PAUSED?matchClockRemainingMs:Math.max(0,matchClockDeadlineAt-System.currentTimeMillis());
            long totalSeconds=(remainingMs+999)/1000;
            if(totalSeconds>=60) return matchClockHalf+"º tempo, faltam "+(totalSeconds/60)+" minutos e "+(totalSeconds%60)+" segundos de "+matchDurationLabel();
            return matchClockHalf+"º tempo, faltam "+totalSeconds+" segundos de "+matchDurationLabel();
        }
        int minute=Math.min(24,turn); int halfMinute=half==1?minute:minute-12;
        return half+"º tempo, "+Math.max(0,halfMinute)+" minutos. Tempo da partida: "+matchDurationLabel();
    }
    private String safeTeamName(List<Team> pool,int index){
        if(pool==null||pool.isEmpty()) return "time";
        int i=((index%pool.size())+pool.size())%pool.size();
        Team t=pool.get(i); return t==null?"time":t.name;
    }

    // Menus acessíveis (v21): botões reais para o TalkBack antes da partida.
    private java.util.List<String[]> accessibleMenuOptions(){
        java.util.List<String[]> out=new ArrayList<>();
        java.util.function.BiConsumer<String,String> add=(label,desc)->out.add(new String[]{label,desc==null?"":desc});
        try{
        switch(state){
            case MENU_PLAYER: for(String o:playerOptions) add.accept(o,""); break;
            case MENU_NAME_LETTERS:
                for(int i=0;i<26;i++) add.accept("Letra "+letters.charAt(i),"Nome até agora: "+(builtName.isEmpty()?"vazio":builtName));
                add.accept("Espaço",""); add.accept("Apagar letra",""); add.accept("Terminar","Confirmar o nome "+builtName); break;
            case MENU_CATEGORY: for(String o:categoryOptions) add.accept(o,"Jogar offline na categoria "+o); break;
            case MENU_SETTINGS: for(String o:settingsOptions()) add.accept(o,o.startsWith("Volume")?"Toque para diminuir vinte e cinco por cento e ouvir uma prévia. Depois de zero, volta para cem por cento.":o.equals("Sobre o jogo")?"Quem criou o jogo e créditos":"Configurações do jogo"); break;
            case MENU_ABOUT: add.accept("Voltar às configurações",aboutGameText()); break;
            case MENU_MODE: for(String o:modeOptions) add.accept(o,""); break;
            case MENU_MAIN: for(String o:mainMenuOptions) add.accept(o,o.equals("Jogar online")?"Conta, mesas contra pessoas e bots que você adiciona na sua mesa":""); break;
            case MENU_COMPETITION: case ONLINE_COMPETITION:
                for(int i=0;i<13;i++) add.accept(competitions[i],competitionInfo[i]); break;
            case MENU_TEAM:
                for(Team t:myPool()) add.accept(t.name+", "+categoryName(),"Técnico "+t.coach); break;
            case ONLINE_TEAM:
                for(Team t:onlineTeamChoices()) add.accept(t.name,"Técnico "+t.coach+". Categoria "+categoryName()); break;
            case MENU_PERSON: case ONLINE_PERSON: {
                List<Player> people=realRoster(myPool().get(teamIndex));
                if(people.isEmpty()) add.accept("Voltar e trocar de time","Elenco real não publicado");
                else for(Player pl:people) add.accept(pl.display(),"Jogar como "+pl.name+(pl.hasPhoto()?". Tem foto de ação identificada da CBDV, com crédito na tela.":". Sem foto autorizada ainda; imagem padrão sem pessoa.")); break; }
            case MENU_SCENARIO: {
                String[] mesa=mesaOptions();
                add.accept(mesa[0],"Três titulares em quadra de cada lado, igual partida de verdade, com substituição");
                add.accept(mesa[1],"Só a pessoa escolhida em quadra, sem companheiros; do outro lado também só uma pessoa, sem substituição");
                add.accept(mesa[2],"Toque para trocar: cinco minutos, doze minutos normal com dois tempos de doze, dois minutos de cada tempo, trinta segundos ou doze segundos. O relógio começa depois do treinamentozinho");
                add.accept(mesa[3],"Começar com o que está escolhido nesta mesa");
                break; }
            case MENU_OPPONENT: for(Team t:opponentPool()) add.accept(t.name,"Técnico "+t.coach); break;
            case KEYBOARD_CHOICE: for(String o:keyboardOptions) add.accept(o,""); break;
            case UPDATE_AVAILABLE: for(String o:updateOptions) add.accept(o,o.equals("Atualizar")?"Baixar e instalar a versão "+pendingUpdateName:"Continuar nesta versão"); break;
            case UPDATE_DOWNLOADING: add.accept("Ouvir o progresso","Agora está em "+updateProgressPercent+" por cento carregando"); add.accept("Cancelar download","Parar a atualização e voltar ao jogo"); break;
            case UPDATE_ERROR: for(String o:updateErrorOptions()) add.accept(o,o.equals("Tentar de novo")?"Tentar a atualização de novo":"Voltar ao jogo sem atualizar"); break;
            case UPDATE_READY: for(String o:updateReadyOptions()) add.accept(o,o.equals("Cancelar")?"Voltar ao jogo sem instalar":"Continuar a instalação por cima, sem desinstalar"); break;
            case UPDATE_INSTALLING: add.accept("Ouvir o andamento","Instalando a versão "+pendingUpdateName+". Aguarde."); break;
            case ONLINE_MENU: for(String o:onlineMenuOptions()) add.accept(o,""); break;
            case ONLINE_AUTH_CHOICE: for(String o:onlineAuthOptions) add.accept(o,"Nome de usuário e senha"); break;
            case ONLINE_TEXT:
                for(int i=0;i<onlineLetters.length();i++){ char c=onlineLetters.charAt(i); add.accept(c==' '?"Espaço":"Letra ou número "+c,""); }
                add.accept("Apagar letra",""); add.accept("Terminar",""); break;
            case ONLINE_TABLE_NAME: for(String o:tableNameOptions()) add.accept(o,""); break;
            case ONLINE_TABLE_VISIBILITY: for(String o:tableVisibilityOptions()) add.accept(o,o.startsWith("Mesa aberta")?"Aparece na lista Entrar em uma mesa para todo mundo":o.startsWith("Mesa privada")?"Não aparece na lista. Só entra quem você convidar":"Voltar ao nome da mesa"); break;
            case ONLINE_LIST:
                if(onlineTables.isEmpty()) add.accept("Voltar ao menu do online","Nenhuma mesa agora");
                else for(org.json.JSONObject t:onlineTables) add.accept(tableSpoken(t),""); break;
            case ONLINE_PLAYERS:
                if(onlinePlayers.isEmpty()) add.accept("Voltar ao menu do online","Nenhum outro jogador agora");
                else for(org.json.JSONObject pl:onlinePlayers) add.accept(playerSpoken(pl),""); break;
            case ONLINE_RANKING:
                if(onlineRanking.isEmpty()) add.accept("Voltar ao menu do online","Ranking vazio agora");
                else for(int ri=0;ri<onlineRanking.size();ri++) add.accept(rankingSpoken(ri),"Abrir perfil");
                add.accept("Voltar ao menu do online",""); break;
            case ONLINE_INVITE: for(String o:invitePromptOptions()) add.accept(o,onlinePrompt()); break;
            case ONLINE_FRIEND_REQUEST: for(String o:friendRequestPromptOptions()) add.accept(o,onlinePrompt()); break;
            case ONLINE_CATEGORY:
                add.accept("Masculino","Mesas masculinas"); add.accept("Feminino","Mesas femininas"); add.accept("Voltar",""); break;
            case ONLINE_FRIENDS:
                for(org.json.JSONObject f:onlineFriends) add.accept(friendSpoken(f),"Abrir perfil");
                add.accept(friendsReturnState==State.ONLINE_WAIT?"Voltar para a mesa":"Voltar ao menu do online",onlineFriends.isEmpty()?"Nenhum amigo ou solicitação agora":"");
                break;
            case ONLINE_PROFILE:
                for(String o:profileOptions()) add.accept(o,profileSpoken()); break;
            case ONLINE_MESSAGES:
                if(onlineMessages.isEmpty()) add.accept("Voltar ao menu do online","Nenhuma mensagem privada agora");
                else for(org.json.JSONObject m:onlineMessages) add.accept(messageSpoken(m),"Ouvir mensagem");
                break;
            case ONLINE_BOT_CATEGORY:
                for(String o:botCategories) add.accept(o,o.equals("Música")?"Escolha o tipo de música":o.equals("Novela")?"Escolha a novela":"Bots conhecidos para adicionar na sua mesa");
                add.accept("Voltar",""); break;
            case ONLINE_BOT_THEME:
                for(String o:botThemeNames[botCategoryIndex]) add.accept(o,botCategoryIndex==1?"Tipo de música":"Novela escolhida");
                add.accept("Voltar",""); break;
            case ONLINE_BOT_MODE:
                for(String o:botModeNames) add.accept(o,botThemeLabel());
                add.accept("Voltar",""); break;
            case ONLINE_BOT_LIST:
                for(int i=0;i<currentBotNames().length;i++) add.accept("Bot "+currentBotNames()[i],botThemeLabel()+". Adicionar na sua mesa");
                add.accept("Voltar",""); break;
            case ONLINE_BOT_LEVEL:
                for(String o:botLevelNames) add.accept("Nível "+o,""); add.accept("Voltar",""); break;
            case ONLINE_CHAT:
                for(String o:chatOptions()) add.accept(o,"Mesmo chat "+chatWhere()+": fale por voz ao vivo ou escreva em texto"); break;
            case ONLINE_WAIT:
                for(String o:onlineWaitOptions()) add.accept(o,tableSpoken(currentTable)); break;
            case TALKBACK_SUSPEND:
                add.accept("Já suspendi o TalkBack, começar a partida","Só funciona depois de suspender o TalkBack");
                add.accept("Voltar","Não começar a partida agora"); break;
            case TALKBACK_RESUME:
                add.accept("Já reativei o TalkBack, voltar aos menus","");
                add.accept("Continuar sem reativar agora","Usar os menus tocando direto nos botões"); break;
            default: break;
        }
        }catch(Exception ignored){}
        return out;
    }
    private int accessibleSelectedIndex(int count){
        int idx=0;
        switch(state){
            case MENU_PLAYER: idx=playerOptionIndex; break;
            case MENU_NAME_LETTERS: idx=letterIndex; break;
            case MENU_CATEGORY: idx=categoryIndex; break;
            case MENU_SETTINGS: idx=settingsIndex; break;
            case MENU_ABOUT: idx=0; break;
            case MENU_MODE: idx=modeIndex; break;
            case MENU_MAIN: idx=mainMenuIndex; break;
            case MENU_COMPETITION: case ONLINE_COMPETITION: idx=Math.min(competitionIndex,12); break;
            case MENU_TEAM: idx=teamChoiceIndex; break;
            case ONLINE_TEAM: idx=teamIndex; break;
            case MENU_PERSON: case ONLINE_PERSON: idx=personIndex; break;
            case MENU_SCENARIO: idx=scenarioIndex; break;
            case MENU_OPPONENT: idx=opponentIndex; break;
            case KEYBOARD_CHOICE: idx=keyboardChoiceIndex; break;
            case UPDATE_AVAILABLE: idx=updateOptionIndex; break;
            case UPDATE_DOWNLOADING: case UPDATE_ERROR: case UPDATE_READY: idx=updateOptionIndex2; break;
            case UPDATE_INSTALLING: idx=0; break;
            case ONLINE_MENU: idx=onlineMenuIndex; break;
            case ONLINE_AUTH_CHOICE: idx=onlineAuthIndex; break;
            case ONLINE_TEXT: idx=onlineLetterIndex; break;
            case ONLINE_TABLE_NAME: idx=onlineTableNameIndex; break;
            case ONLINE_TABLE_VISIBILITY: idx=tableVisibilityIndex; break;
            case ONLINE_LIST: idx=onlineListIndex; break;
            case ONLINE_PLAYERS: idx=onlinePlayerIndex; break;
            case ONLINE_RANKING: idx=onlineRankingIndex; break;
            case ONLINE_BOT_CATEGORY: idx=botCategoryIndex; break;
            case ONLINE_BOT_THEME: idx=botThemeIndex; break;
            case ONLINE_BOT_MODE: idx=botModeIndex; break;
            case ONLINE_BOT_LIST: idx=botIndex; break;
            case ONLINE_CATEGORY: idx=onlineCategoryIndex; break;
            case ONLINE_FRIENDS: idx=onlineFriendIndex; break;
            case ONLINE_PROFILE: idx=onlineProfileIndex; break;
            case ONLINE_MESSAGES: idx=onlineMessageIndex; break;
            case ONLINE_BOT_LEVEL: idx=botLevel; break;
            case ONLINE_CHAT: idx=chatIndex; break;
            case ONLINE_WAIT: idx=onlineWaitIndex; break;
            case ONLINE_INVITE: idx=invitePromptIndex; break;
            case ONLINE_FRIEND_REQUEST: idx=friendRequestPromptIndex; break;
            default: idx=0; break;
        }
        return count<=0?0:Math.max(0,Math.min(idx,count-1));
    }
    private void selectAccessibleOption(int i){
        try{
        switch(state){
            case MENU_PLAYER: playerOptionIndex=i; break;
            case MENU_NAME_LETTERS: letterIndex=i; break;
            case MENU_CATEGORY: categoryIndex=i; break;
            case MENU_SETTINGS: settingsIndex=i; break;
            case MENU_ABOUT: break;
            case MENU_MODE: modeIndex=i; break;
            case MENU_MAIN: mainMenuIndex=i; break;
            case MENU_COMPETITION: case ONLINE_COMPETITION: competitionIndex=i; break;
            case MENU_TEAM: teamChoiceIndex=i; break;
            case ONLINE_TEAM: teamIndex=i; break;
            case MENU_PERSON: case ONLINE_PERSON: personIndex=i; break;
            case MENU_SCENARIO: scenarioIndex=i; break;
            case MENU_OPPONENT: opponentIndex=i; break;
            case KEYBOARD_CHOICE: keyboardChoiceIndex=i; break;
            case UPDATE_AVAILABLE: updateOptionIndex=i; break;
            case UPDATE_DOWNLOADING: case UPDATE_ERROR: case UPDATE_READY: updateOptionIndex2=i; break;
            case UPDATE_INSTALLING: updateOptionIndex2=0; break;
            case ONLINE_MENU: onlineMenuIndex=i; break;
            case ONLINE_AUTH_CHOICE: onlineAuthIndex=i; break;
            case ONLINE_TEXT: onlineLetterIndex=i; break;
            case ONLINE_TABLE_NAME: onlineTableNameIndex=i; break;
            case ONLINE_TABLE_VISIBILITY: tableVisibilityIndex=i; break;
            case ONLINE_LIST: onlineListIndex=i; break;
            case ONLINE_PLAYERS: onlinePlayerIndex=i; break;
            case ONLINE_RANKING: onlineRankingIndex=i; break;
            case ONLINE_BOT_CATEGORY: botCategoryIndex=i; break;
            case ONLINE_BOT_THEME: botThemeIndex=i; break;
            case ONLINE_BOT_MODE: botModeIndex=i; break;
            case ONLINE_BOT_LIST: botIndex=i; break;
            case ONLINE_CATEGORY: onlineCategoryIndex=i; break;
            case ONLINE_FRIENDS: onlineFriendIndex=i; break;
            case ONLINE_PROFILE: onlineProfileIndex=i; break;
            case ONLINE_MESSAGES: onlineMessageIndex=i; break;
            case ONLINE_BOT_LEVEL: botLevel=i; break;
            case ONLINE_CHAT: chatIndex=i; break;
            case ONLINE_WAIT: onlineWaitIndex=i; break;
            case ONLINE_INVITE: invitePromptIndex=i; handleTouch(1); return;
            case ONLINE_FRIEND_REQUEST: friendRequestPromptIndex=i; handleTouch(1); return;
            case TALKBACK_SUSPEND: if(i==0) confirmTalkBackSuspended(); else cancelTalkBackSuspend(); return;
            case TALKBACK_RESUME: confirmTalkBackResume(); return;
            default: return;
        }
        handleTouch(1);
        }catch(Exception ignored){}
    }
    private String accessibleMenuTitle(){
        if(state==State.UPDATE_DOWNLOADING) return "Atualização disponível\nVersão "+pendingUpdateName+"\n\n"+updateProgressPercent+"% carregando\n"+updateProgressBar()+"\n"+updateStatusText;
        if(state==State.UPDATE_ERROR) return "Não consegui atualizar\n\n"+updateErrorText;
        if(state==State.UPDATE_READY) return "Atualização pronta\nVersão "+pendingUpdateName+"\n\n100% carregando\n"+updateStatusText;
        if(state==State.UPDATE_INSTALLING) return "Instalando a atualização\nVersão "+pendingUpdateName+"\n\n100% baixado\nInstalando... aguarde\n"+updateStatusText;
        if(state==State.TALKBACK_SUSPEND) return "Hora de jogar\n\n"+talkBackSuspendPrompt();
        if(state==State.TALKBACK_RESUME) return "Reativar o TalkBack\n\n"+talkBackResumePrompt();
        if(state==State.ONLINE_WAIT) return "Esperando na mesa\n\n"+currentMenuPrompt();
        String prompt=currentMenuPrompt();
        return (prompt==null||prompt.isEmpty()?"Jogo de Goalball":prompt)+"\n\n"+menuHowTo();
    }
    private Player selectedPersonForPhoto(){
        try{
            if(state!=State.MENU_PERSON&&state!=State.ONLINE_PERSON) return null;
            List<Player> people=realRoster(myPool().get(teamIndex));
            if(people.isEmpty()) return null;
            return people.get(Math.max(0,Math.min(personIndex,people.size()-1)));
        }catch(Exception e){ return null; }
    }
    private void refreshPlayerPhoto(){
        if(playerPhotoView==null||playerPhotoCaption==null) return;
        Player pl=selectedPersonForPhoto();
        if(pl==null){ playerPhotoView.setVisibility(View.GONE); playerPhotoCaption.setVisibility(View.GONE); return; }
        playerPhotoView.setVisibility(View.VISIBLE); playerPhotoCaption.setVisibility(View.VISIBLE);
        if(!pl.hasPhoto()){
            playerPhotoView.setImageBitmap(null);
            playerPhotoView.setContentDescription("Sem foto autorizada de "+pl.name+" ainda. Imagem padrão do time, sem pessoa.");
            playerPhotoCaption.setText("⚽ "+pl.name+"\nSem foto autorizada ainda. Imagem padrão sem pessoa; foto real só entra com identificação e permissão.");
            return;
        }
        playerPhotoView.setContentDescription("Foto de "+pl.name+" em ação com companheiros. "+pl.photoCredit);
        playerPhotoCaption.setText(pl.name+"\n"+pl.photoCredit);
        Bitmap cached=photoCache.get(pl.photoUrl);
        if(cached!=null){ playerPhotoView.setImageBitmap(cached); return; }
        playerPhotoView.setImageBitmap(null);
        if(pl.photoUrl.equals(photoLoadingUrl)) return;
        photoLoadingUrl=pl.photoUrl;
        final String url=pl.photoUrl;
        new Thread(()->{
            try{
                java.io.InputStream in;
                if(url.startsWith("asset:")){ in=getAssets().open(url.substring(6)); }
                else { HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
                c.setConnectTimeout(8000); c.setReadTimeout(12000);
                in=c.getInputStream(); }
                Bitmap bmp=BitmapFactory.decodeStream(in);
                try{in.close();}catch(Exception ignored){}
                if(bmp!=null){
                    int max=900;
                    if(bmp.getWidth()>max){ int h=Math.max(1,bmp.getHeight()*max/bmp.getWidth()); bmp=Bitmap.createScaledBitmap(bmp,max,h,true); }
                    photoCache.put(url,bmp);
                    handler.post(()->{ photoLoadingUrl=""; menuSignature=""; refreshAccessibleMenu(); });
                } else photoLoadingUrl="";
            }catch(Exception e){ photoLoadingUrl=""; }
        }).start();
    }
    private void refreshAccessibleMenu(){
        if(menuScroll==null||menuPanel==null) return;
        try{
        if(!isMenu()){ menuScroll.setVisibility(View.GONE); menuSignature=""; return; }
        if((state==State.UPDATE_DOWNLOADING && "UPDATE_DOWNLOADING".equals(updateMenuBuiltFor)) || (state==State.UPDATE_INSTALLING && "UPDATE_INSTALLING".equals(updateMenuBuiltFor))){
            // Só troca o texto do progresso, sem reconstruir botões nem roubar o foco do TalkBack.
            menuScroll.setVisibility(View.VISIBLE);
            String t=accessibleMenuTitle();
            menuTitle.setText(t); menuTitle.setContentDescription(t);
            return;
        }
        java.util.List<String[]> options=accessibleMenuOptions();
        String title=accessibleMenuTitle();
        int selected=accessibleSelectedIndex(options.size());
        StringBuilder sig=new StringBuilder(state.name()).append('|').append(title).append('|').append(selected);
        for(String[] o:options) sig.append('|').append(o[0]);
        Player selPerson=selectedPersonForPhoto(); if(selPerson!=null) sig.append("|photo:").append(selPerson.name).append(selPerson.photoUrl);
        if(sig.toString().equals(menuSignature)){ menuScroll.setVisibility(View.VISIBLE); return; }
        menuSignature=sig.toString();
        updateMenuBuiltFor=state.name();
        menuScroll.setVisibility(View.VISIBLE);
        while(menuPanel.getChildCount()>5) menuPanel.removeViewAt(5);
        if(trophyView!=null) trophyView.setVisibility((state==State.MENU_MAIN||state==State.MENU_PLAYER)?View.VISIBLE:View.GONE);
        if(trophyCaption!=null) trophyCaption.setVisibility((state==State.MENU_MAIN||state==State.MENU_PLAYER)?View.VISIBLE:View.GONE);
        refreshPlayerPhoto();
        menuTitle.setText(title);
        menuTitle.setContentDescription(title);
        Button focusButton=null;
        for(int i=0;i<options.size();i++){
            final int idx=i;
            String label=options.get(i)[0], desc=options.get(i)[1];
            Button b=new Button(this);
            b.setText((i==selected?"▶ ":"")+label);
            b.setTextSize(22);
            b.setMinHeight(150);
            b.setPadding(24,20,24,20);
            b.setGravity(Gravity.CENTER_VERTICAL|Gravity.LEFT);
            b.setContentDescription(label+(desc.isEmpty()?"":". "+desc)+(i==selected?". Selecionado.":""));
            b.setOnClickListener(v->selectAccessibleOption(idx));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0,0,0,14);
            menuPanel.addView(b,lp);
            if(i==selected) focusButton=b;
        }
        final Button fb=focusButton;
        if(fb!=null) handler.postDelayed(()->{
            try{ fb.requestFocus(); fb.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_FOCUSED); }catch(Exception ignored){}
        },120);
        }catch(Exception ignored){}
    }

    private void updateScreen(){
        if(screen==null) return;
        try{
        String title="JOGO DE GOALBALL\n";
        String body="";
        if(state==State.UPDATE_AVAILABLE) body="Atualização disponível\nVersão "+pendingUpdateName+"\n\nCancelar    Atualizar\n\nSelecionado: "+updateOptions[updateOptionIndex]+"\nDeslize para trocar. Toque duas vezes para confirmar.";
        else if(state==State.UPDATE_DOWNLOADING) body="Atualização disponível\nVersão "+pendingUpdateName+"\n\n"+updateProgressPercent+"% carregando\n"+updateProgressBar()+"\n\n"+updateStatusText+"\nAguarde. Não precisa desinstalar nada.";
        else if(state==State.UPDATE_ERROR) body="Não consegui atualizar\n\n"+updateErrorText+"\n\nSelecionado: "+updateErrorOptions()[updateOptionIndex2]+"\nDeslize para trocar. Toque duas vezes para confirmar.";
        else if(state==State.UPDATE_READY) body="Atualização pronta\nVersão "+pendingUpdateName+"\n\n100% carregando\n"+updateProgressBar()+"\n\n"+updateStatusText+"\n\nSelecionado: "+updateReadyOptions()[updateOptionIndex2];
        else if(state==State.UPDATE_INSTALLING) body="Instalando a atualização\nVersão "+pendingUpdateName+"\n\n100% baixado\nInstalando... aguarde\n\n"+updateStatusText+"\nNão feche o jogo. Quando concluir, o jogo abre falando a versão nova.";
        else if(state==State.TALKBACK_SUSPEND) body="HORA DE JOGAR\n\nSuspenda o TalkBack para jogar.\n\n"+talkBackSuspendPrompt();
        else if(state==State.TALKBACK_RESUME) body="REATIVAR O TALKBACK\n\n"+talkBackResumePrompt();
        else if(state==State.ONLINE_WAIT) body="Esperando na mesa\n\nMenus com TalkBack.\nQuando a partida começar, aviso para suspender o TalkBack.";
        else if(state==State.KEYBOARD_CHOICE) body="Como escrever?\n"+keyboardOptions[keyboardChoiceIndex]+"\n\nDeslize: passar opções\nToque duas vezes: escolher\n◀ ▶ trocar • ● centro confirma";
        else if(state==State.TEXT_ENTRY_NORMAL) body="Teclado normal do celular\nEscreva no campo abaixo\ne toque em Confirmar.";
        else if(state==State.MENU_PLAYER) body="Quem vai jogar?\n"+playerOptions[playerOptionIndex]+"\n\nDeslize: passar opções\nToque duas vezes: escolher\n◀ ▶ trocar • ● centro confirma";
        else if(state==State.MENU_NAME_LETTERS) body="Monte seu nome\n"+builtName+"\nOpção: "+letterOptionName()+"\n\n◀ opção ▶  ● confirma\nApagar letra • Espaço • Terminar\nDois dedos: termina";
        else if(state==State.MENU_SETTINGS) body="CONFIGURAÇÕES\n"+settingsOptions()[settingsIndex]+"\n\nDeslize: passar opções\nToque duas vezes: escolher\n◀ ▶ trocar • ● centro confirma";
        else if(state==State.MENU_ABOUT) body="SOBRE O JOGO\n\nJogo de Goalball\nVersão 2027\n\nFoi criado pelo Kauã Mendes.\n\nFeito para jogar ouvindo, com menus\nacessíveis, competições, times e atletas\nreais, jogo offline e mesas online.\n\nCréditos: bola do Bryan, gol, torcida e árbitro;\napito real: SpliceSound, CC0;\nfotos públicas dos atletas com crédito na tela.\n\nToque duas vezes para voltar.";
        else if(state==State.MENU_CATEGORY) body="Hora de jogar offline\nCategoria: "+categoryOptions[categoryIndex]+"\n\nDeslize: passar opções\nToque duas vezes: escolher\n◀ ▶ trocar • ● centro confirma";
        else if(state==State.MENU_MODE) body="Como jogar?\n"+modeOptions[modeIndex]+"\n\nDeslize: passar opções\nToque duas vezes: escolher\n◀ ▶ trocar • ● centro confirma";
        else if(state==State.MENU_MAIN) body="MENU PRINCIPAL\n"+mainMenuOptions[mainMenuIndex]+"\n\nDeslize: passar opções\nToque duas vezes: escolher\n◀ ▶ trocar • ● centro confirma\n\nApito real: SpliceSound, CC0\nBola do Bryan, gol, torcida e árbitro";
        else if(state==State.MENU_COMPETITION) body="Competição offline\n"+competitions[competitionIndex]+"\n\nDeslize: passar opções\nToque duas vezes: escolher\n◀ ▶ trocar • ● centro confirma";
        else if(state==State.MENU_TEAM) body="Seu time "+categoryName()+"\n"+safeTeamName(myPool(),teamChoiceIndex)+"\n\nDeslize: passar opções\nToque duas vezes: escolher\n◀ ▶ trocar • ● centro confirma";
        else if(state==State.MENU_PERSON){ Team t=myPool().get(teamIndex); List<Player> people=realRoster(t); body="Escolher jogador\n"+t.name+"\n"+(people.isEmpty()?"elenco real não publicado":people.get(Math.min(personIndex,people.size()-1)).display())+"\n\nDeslize: passar opções\nToque duas vezes: escolher\n◀ ▶ trocar • ● centro confirma"; }
        else if(state==State.MENU_SCENARIO) body="Mesa da partida\n"+scenarioOptionLabel(scenarioIndex)+"\n\nDeslize: passar opções\nToque duas vezes: escolher\n◀ ▶ trocar • ● centro confirma";
        else if(state==State.MENU_OPPONENT) body="Adversário\n"+safeTeamName(opponentPool(),opponentIndex)+"\n\nDeslize: passar opções\nToque duas vezes: escolher\n◀ ▶ trocar • ● centro confirma";
        else if(state.name().startsWith("ONLINE")) body="Online\n"+onlinePrompt()+"\n\nDeslize: passar opções\nToque duas vezes: escolher\nDois dedos: ouvir de novo";
        else if(myTeam!=null) body=competitions[competitionIndex]+" "+categoryName()+"\n"+scoreText()+"\n"+clockText()+"\n\n"+lastEvent+"\n\nCelular em pé\nEsquerda • Centro • Direita\nDois dedos: pausa e placar";
        screen.setText(title+"\n"+body);
        refreshAccessibleMenu();
        }catch(Exception ignored){}
    }

    private void savePlayerName(String name){
        playerName=name.trim().isEmpty()?"Jogador":name.trim();
        getSharedPreferences("goalball",MODE_PRIVATE).edit().putString("playerName",playerName).apply();
        hasSavedPlayer=true;
    }
    private void showMenu(boolean first){
        if(first && pendingUpdateVersion>APP_VERSION_CODE && !pendingUpdateUrl.isEmpty() && !updatePromptShown){
            showUpdateAvailablePrompt();
            return;
        }
        updateScreen();
        if(first){
            introShown=true;
            say(Speaker.NARRATOR,"Jogo de Goalball. Versão dois mil e vinte e sete.");
            say(Speaker.NARRATOR,"Descrição da imagem do começo: um troféu dourado grande e brilhante, de duas alças, sobre uma base marrom. No meio da taça tem uma bola de goalball azul com pontinhos amarelos. Atrás do troféu há um círculo verde-escuro com brilho dourado, folhas verdes dos dois lados e estrelinhas amarelas ao redor.");
            say(Speaker.NARRATOR,"Segure o celular em pé, retrato, com uma mão. Não precisa deitar o celular.");
            say(Speaker.NARRATOR,"Antes de jogar, use o TalkBack normalmente nos menus, igual nos outros aplicativos. Só na hora da partida aparece o aviso escrito para suspender o TalkBack, igual Game Lounge, e o narrador do jogo assume com toque direto.");
            say(Speaker.NARRATOR,"Use fone de ouvido para ouvir a bola na esquerda, no centro e na direita.");
            say(Speaker.NARRATOR,"Ouça o narrador do jogo. Ele fala tudo.");
            say(Speaker.NARRATOR,"Nos menus, use os botões com o TalkBack: deslize para passar e toque duas vezes para escolher. Por exemplo, deslize para ouvir o próximo time.");
            say(Speaker.NARRATOR,"Se preferir do jeito antigo, toque na esquerda ou na direita para trocar e toque no centro para confirmar.");
            say(Speaker.NARRATOR,"Toque com dois dedos para ouvir a opção de novo. No ataque, deslize o dedo para cima para arremessar com força forte, deslize para baixo para força fraca, ou toque simples para força média.");
            if(!hasSavedPlayer) say(Speaker.NARRATOR,"Primeiro uso neste aparelho. Nenhum perfil vem pronto: escolha quem vai jogar, monte o seu nome ou escolha um nome pronto. A escolha fica salva só neste celular.");
        }
        if(shortMenuSpeech && !first){ shortMenuSpeech=false; clearSpeech(); say(Speaker.NARRATOR,shortMenuLabel()+". "+menuHowTo()); }
        else say(Speaker.NARRATOR,currentMenuPrompt());
        scheduleIdleRepeat();
    }

    private boolean isAttackTouchState(){
        return state==State.ATTACK||state==State.PRACTICE_ATTACK||(state==State.ONLINE_MATCH&&"attack".equals(onlinePhase)&&!iAmSpectator);
    }
    private String forceName(int f){ return f==2?"força forte":f==0?"força fraca":"força média"; }
    private String throwTypeName(int t){ return t==0?"bola lisa":"bola quicada"; }
    private String attackHowTo(){ return "Deslize para a esquerda para bola lisa na esquerda, deslize para a direita para bola lisa na direita. Toque na esquerda, no centro ou na direita para bola quicada nesse lado. Deslizar para cima junto deixa a força forte, para baixo força fraca, toque simples força média."; }
    private double forceBonus(int f){ return f==2?0.10:f==0?-0.08:0.0; }
    // Anti-travamento 3 (Kauã: mesmo problema): vigia de 1s que destrava
    // qualquer lance preso — fala do TTS que nunca termina, estado BUSY
    // sem transição, defesa vencida sem timer e mesa online esperando
    // sem evento novo. Nada aqui muda a regra do jogo; só retoma o lance.
    private final Runnable matchWatchdog=new Runnable(){
        @Override public void run(){
            try{ matchWatchdogTick(); }catch(Exception ignored){}
            handler.postDelayed(this,1000);
        }
    };
    private void matchWatchdogTick(){
        long now=System.currentTimeMillis();
        if(speaking && speakingSince>0 && now-speakingSince>14000){
            // TTS preso: libera a fila para o narrador voltar a falar.
            speaking=false; speakingSince=0;
            try{ if(ttsReady&&tts!=null) tts.stop(); }catch(Exception ignored){}
            try{ if(refereeVoicePlayer!=null){ refereeVoicePlayer.stop(); refereeVoicePlayer.release(); refereeVoicePlayer=null; } }catch(Exception ignored){}
            speakNext();
        }
        if(state!=watchdogState){ watchdogState=state; watchdogStateSince=now; }
        if(state==State.BUSY && myTeam!=null && opponent!=null && now-watchdogStateSince>9000){
            watchdogStateSince=now;
            clearSpeech();
            say(Speaker.NARRATOR,"O lance travou e eu destravei. O jogo continua. "+scoreText()+".");
            nextTurn();
            return;
        }
        if(state==State.DEFENSE_WAIT && defenseDeadline>0 && now>defenseDeadline+2500){
            // Timer da defesa perdido: resolve como gol por não chegar a tempo.
            defenseDeadline=0; defenseCueSeq++; state=State.BUSY; oppScore++; oppGoalsStreak++; myGoalsStreak=0; goalSound(false); clearSpeech(); if(currentOppThrower!=null) addGoal(currentOppThrower);
            say(Speaker.NARRATOR,narratorGoal(false,opponent.name)+" A bola foi "+positionPhrase(defenseSide,defensePosition)+" e a defesa não chegou a tempo."+goalScoreRepeat());
            counterAttackOpp=false; counterChain=0;
            endTurn();
            return;
        }
        if(state==State.ONLINE_MATCH && currentTable!=null && !iAmSpectator){
            String key=onlinePhase+"|"+currentTable.optInt("eventSeq",0)+"|"+currentTable.optString("phase");
            if(!key.equals(watchdogOnlineKey)){ watchdogOnlineKey=key; watchdogOnlineSince=now; }
            else if(now-watchdogOnlineSince>16000){
                watchdogOnlineSince=now;
                if(iAmHost && "defend".equals(currentTable.optString("phase"))){ onlineDefendDeadline=0; hostResolveDefense(-1); }
                else if(iAmHost && "attack".equals(currentTable.optString("phase"))){
                    int atkSeat=currentTable.optInt("attackerSeat",0);
                    org.json.JSONObject atk=seatAt(currentTable,atkSeat);
                    if(atk!=null&&(!atk.optBoolean("bot")||!seatPlaysAlone(atkSeat))){ onlineAttackDeadline=0; hostBotAttack(atkSeat,true); }
                } else {
                    // Convidado esperando: força leitura nova da mesa.
                    pollInFlight=false; pollTable();
                    if("wait".equals(onlinePhase)) say(Speaker.NARRATOR,"Esperando o lance. "+onlineScoreText());
                }
            }
        } else { watchdogOnlineKey=""; watchdogOnlineSince=now; }
    }
    private boolean isMatchTouchState(){
        return state==State.ATTACK||state==State.DEFENSE_WAIT||state==State.BUSY||state==State.PRACTICE_ATTACK||state==State.PRACTICE_DEFENSE||state==State.INTRO||state==State.ONLINE_MATCH||state==State.PAUSED||state==State.FINISHED;
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        // Na partida o toque é direto: nenhum botão, painel ou camada por
        // cima pode roubar o toque de arremessar/defender.
        if(isMatchTouchState() && state!=State.TEXT_ENTRY_NORMAL){
            return onTouchEvent(e);
        }
        return super.dispatchTouchEvent(e);
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(state==State.TEXT_ENTRY_NORMAL) return true; // painel do teclado normal cuida do toque
        if(state==State.TALKBACK_SUSPEND||state==State.TALKBACK_RESUME){
            // Com TalkBack ligado, os botões acessíveis cuidam do toque.
            // Depois de suspender (v25): o narradorzinho já aparece sozinho;
            // tocar duas vezes em QUALQUER lugar da tela começa na hora,
            // sem precisar achar botão nem centro da tela.
            if(!isTalkBackOn()&&e.getAction()==MotionEvent.ACTION_DOWN){
                if(state==State.TALKBACK_SUSPEND){
                    long now=System.currentTimeMillis();
                    if(now-lastReaderGateTapAt<=650){ lastReaderGateTapAt=0; confirmTalkBackSuspended(); }
                    else{
                        lastReaderGateTapAt=now;
                        if(!readerGateAutoStarting) onTalkBackSuspendedDetected();
                    }
                } else confirmTalkBackResume();
            }
            return true;
        }
        if(e.getActionMasked()==MotionEvent.ACTION_POINTER_DOWN && e.getPointerCount()>=3){
            cancelPendingAttackThrow(); attackTouchDown=false;
            if(state==State.ONLINE_MATCH||state==State.ONLINE_WAIT) toggleVoiceChat();
            else say(Speaker.NARRATOR,"Chat de voz fica nas mesas online, no menu das mesas e durante a partida online.");
            return true;
        }
        if(e.getActionMasked()==MotionEvent.ACTION_POINTER_DOWN && e.getPointerCount()>=2){
            cancelPendingAttackThrow(); attackTouchDown=false;
            if(state==State.MENU_NAME_LETTERS){ finishBuiltName(); }
            else if(state==State.ONLINE_TEXT){ finishOnlineText(); }
            else if(isMenu()){ cancelPendingMenuTap(); clearSpeech(); say(Speaker.NARRATOR,currentMenuPrompt()+" "+menuHowTo()+" Ou toque na esquerda ou na direita para trocar e no centro para confirmar."); scheduleIdleRepeat(); }
            else pauseGame();
            return true;
        }
        float w=getWindow().getDecorView().getWidth();
        float h=getWindow().getDecorView().getHeight();
        // Arremesso com força: espera soltar o dedo para ler o deslizamento.
        // Deslizar para cima = força forte; para baixo = força fraca; toque simples = força média.
        if(isAttackTouchState()){
            if(e.getAction()==MotionEvent.ACTION_DOWN){
                touchDownX=e.getX(); touchDownY=e.getY(); attackTouchDown=true;
                cancelPendingAttackThrow();
                final float fw=w, fh=h;
                pendingAttackThrow=()->fireAttackTouch(0,0,fw,fh);
                handler.postDelayed(pendingAttackThrow,200);
                return true;
            }
            if(e.getAction()==MotionEvent.ACTION_MOVE&&attackTouchDown){
                float dx=e.getX()-touchDownX, dy=touchDownY-e.getY();
                // Deslizou: arremessa já, sem esperar soltar o dedo.
                if(Math.abs(dx)>=Math.max(56f,w*0.10f)||Math.abs(dy)>=Math.max(56f,h*0.05f)) fireAttackTouch(dx,dy,w,h);
                return true;
            }
            if(e.getAction()==MotionEvent.ACTION_UP&&attackTouchDown){
                fireAttackTouch(e.getX()-touchDownX,touchDownY-e.getY(),w,h);
                return true;
            }
            if(e.getAction()==MotionEvent.ACTION_CANCEL&&attackTouchDown){
                // Toque cancelado pelo sistema não pode engolir o arremesso:
                // vale como toque simples no lado onde o dedo desceu.
                fireAttackTouch(0,0,w,h);
                return true;
            }
            return true;
        }
        // Menus antes do jogo (v19): deslizar passa as opções falando cada uma;
        // tocar duas vezes escolhe. Esquerda/direita + centro continua valendo.
        // Na hora de jogar (ataque, defesa, partida online) nada muda aqui.
        if(isMenu()){
            if(e.getAction()==MotionEvent.ACTION_DOWN){
                menuTouchDown=true; menuSwiped=false;
                menuTouchX=menuSwipeAnchorX=e.getX(); menuTouchY=menuSwipeAnchorY=e.getY();
                return true;
            }
            if(e.getAction()==MotionEvent.ACTION_MOVE&&menuTouchDown){
                float dx=e.getX()-menuSwipeAnchorX, dy=e.getY()-menuSwipeAnchorY;
                float threshold=Math.max(80f,w*0.14f);
                if(Math.abs(dx)>=threshold||Math.abs(dy)>=threshold){
                    boolean next=Math.abs(dx)>=Math.abs(dy)?dx>0:dy<0; // direita ou cima: próxima; esquerda ou baixo: anterior
                    menuSwiped=true; cancelPendingMenuTap();
                    menuSwipeAnchorX=e.getX(); menuSwipeAnchorY=e.getY();
                    throwForce=1; attackForceBonus=0;
                    shortMenuSpeech=true; handleTouch(next?2:0); shortMenuSpeech=false;
                }
                return true;
            }
            if(e.getAction()==MotionEvent.ACTION_UP&&menuTouchDown){
                menuTouchDown=false;
                if(menuSwiped){ menuSwiped=false; lastMenuTapUpAt=0; return true; }
                long now=System.currentTimeMillis();
                float x=e.getX();
                int zone=x<w/3f?0:(x>w*2f/3f?2:1);
                throwForce=1; attackForceBonus=0;
                if(pendingMenuTap!=null&&now-lastMenuTapUpAt<=500){
                    // Segundo toque rápido: escolhe a opção atual, onde quer que toque.
                    cancelPendingMenuTap(); lastMenuTapUpAt=0; lastTouchAt=now;
                    handleTouch(1);
                    return true;
                }
                lastMenuTapUpAt=now;
                final int tapZone=zone;
                pendingMenuTap=()->{ pendingMenuTap=null; lastTouchAt=System.currentTimeMillis(); handleTouch(tapZone); };
                handler.postDelayed(pendingMenuTap,500);
                return true;
            }
            if(e.getAction()==MotionEvent.ACTION_CANCEL){ menuTouchDown=false; menuSwiped=false; return true; }
            return true;
        }
        if(e.getAction()!=MotionEvent.ACTION_DOWN) return true;
        long now=System.currentTimeMillis();
        lastTouchAt=now;
        float x=e.getX();
        int zone=x<w/3f?0:(x>w*2f/3f?2:1);
        throwForce=1; attackForceBonus=0;
        handleTouch(zone);
        return true;
    }
    private void cancelPendingMenuTap(){
        if(pendingMenuTap!=null){ handler.removeCallbacks(pendingMenuTap); pendingMenuTap=null; }
    }
    private void returnToMenusFromMatch(){
        stopMatchClock();
        clearSpeech(); handler.removeCallbacks(idleRepeat);
        if(state==State.ONLINE_MATCH||stateBeforePause==State.ONLINE_MATCH||state==State.ONLINE_WAIT){
            leaveCurrentTable(true);
            return;
        }
        final boolean wasBot=botMatchActive&&onlineActive;
        requestReturnToMenus(()->{
            botMatchActive=false; botPurposePending=false;
            if(wasBot){ state=State.ONLINE_MENU; say(Speaker.NARRATOR,"Você voltou ao menu do online."); }
            else { mainMenuIndex=0; state=State.MENU_MAIN; say(Speaker.NARRATOR,"Você voltou aos menus do jogo."); }
            showMenu(false);
        });
    }
    @Override public void onBackPressed(){
        // Voltar do telefone navega dentro do jogo; início e recentes são do
        // sistema e não são bloqueados (sem tela cheia imersiva).
        if(state==State.TEXT_ENTRY_NORMAL){ switchToGameKeyboard(); return; }
        if(state==State.TALKBACK_SUSPEND){ cancelTalkBackSuspend(); return; }
        if(state==State.TALKBACK_RESUME){ confirmTalkBackResume(); return; }
        if(state==State.PAUSED){ handleTouch(1); return; }
        if(state==State.ONLINE_MATCH||state==State.ATTACK||state==State.DEFENSE_WAIT||state==State.BUSY||state==State.PRACTICE_ATTACK||state==State.PRACTICE_DEFENSE||state==State.INTRO){ pauseGame(); return; }
        if(state==State.FINISHED){ handleTouch(1); return; }
        if(state==State.ONLINE_WAIT){ leaveCurrentTable(true); return; }
        if(state==State.ONLINE_INVITE){ snoozeTableInvite(); return; }
        if(state==State.ONLINE_FRIEND_REQUEST){ snoozeFriendRequest(); return; }
        if(state==State.ONLINE_CHAT){ closeTextChat(); return; }
        if(state==State.ONLINE_TABLE_VISIBILITY){ state=State.ONLINE_TABLE_NAME; showMenu(false); return; }
        if(state==State.ONLINE_FRIENDS){ state=friendsReturnState; showMenu(false); return; }
        if(state==State.ONLINE_PROFILE){ state=profileReturnState==State.ONLINE_PROFILE?State.ONLINE_MENU:profileReturnState; showMenu(false); return; }
        if((state==State.ONLINE_TEAM||state==State.ONLINE_PERSON)&&changingTableCategory){ changingTableCategory=false; if(currentTable!=null) categoryIndex=tableCategoryIndex(currentTable); state=State.ONLINE_WAIT; say(Speaker.NARRATOR,"Categoria continua "+(currentTable==null?categoryName():tableCategorySpoken(currentTable))+". Você voltou para a mesa."); showMenu(false); return; }
        if(state==State.ONLINE_TEAM){ state=pendingJoinTableId.isEmpty()?State.ONLINE_COMPETITION:State.ONLINE_LIST; showMenu(false); return; }
        if(state==State.ONLINE_PERSON){ state=State.ONLINE_TEAM; showMenu(false); return; }
        if(state==State.ONLINE_TABLE_NAME||state==State.ONLINE_COMPETITION||state==State.ONLINE_CATEGORY||state==State.ONLINE_LIST||state==State.ONLINE_PLAYERS||state==State.ONLINE_MESSAGES||state==State.ONLINE_RANKING){ state=State.ONLINE_MENU; showMenu(false); return; }
        if(state==State.ONLINE_BOT_LIST){ state=State.ONLINE_BOT_MODE; showMenu(false); return; }
        if(state==State.ONLINE_BOT_MODE){ state=botHasThemes()?State.ONLINE_BOT_THEME:State.ONLINE_BOT_CATEGORY; showMenu(false); return; }
        if(state==State.ONLINE_BOT_THEME){ state=State.ONLINE_BOT_CATEGORY; showMenu(false); return; }
        if(state==State.ONLINE_BOT_LEVEL){ state=botModeIndex==2?State.ONLINE_BOT_LIST:State.ONLINE_BOT_MODE; showMenu(false); return; }
        if(state==State.ONLINE_BOT_CATEGORY){ state=myTableId.isEmpty()?State.ONLINE_MENU:State.ONLINE_WAIT; showMenu(false); return; }
        if(state==State.ONLINE_MENU){ leaveOnline(); return; }
        if(state==State.ONLINE_AUTH_CHOICE||state==State.ONLINE_TEXT||state==State.KEYBOARD_CHOICE){ mainMenuIndex=0; state=State.MENU_MAIN; showMenu(false); return; }
        if(state==State.MENU_COMPETITION){ state=State.MENU_CATEGORY; showMenu(false); return; }
        if(state==State.MENU_ABOUT){ state=State.MENU_SETTINGS; showMenu(false); return; }
        if(state==State.MENU_CATEGORY||state==State.MENU_SETTINGS||state==State.MENU_MODE){ mainMenuIndex=0; state=State.MENU_MAIN; showMenu(false); return; }
        if(state==State.MENU_TEAM){ state=State.MENU_COMPETITION; showMenu(false); return; }
        if(state==State.MENU_PERSON){ state=State.MENU_TEAM; showMenu(false); return; }
        if(state==State.MENU_SCENARIO){ state=State.MENU_OPPONENT; showMenu(false); return; }
        if(state==State.MENU_OPPONENT){ state=modeIndex==1?State.MENU_PERSON:State.MENU_TEAM; showMenu(false); return; }
        if(state==State.MENU_NAME_LETTERS){ state=State.MENU_PLAYER; showMenu(false); return; }
        if(state==State.MENU_PLAYER&&hasSavedPlayer){ mainMenuIndex=0; state=State.MENU_MAIN; showMenu(false); return; }
        super.onBackPressed();
    }
    // ---------- Teclado normal do celular ----------
    private String textEntryLabel(){
        if(textEntryPurpose.equals("profile")) return "Seu nome de jogador";
        if(textEntryPurpose.equals("tableName")) return "Nome da mesa";
        if(textEntryPurpose.equals("privateMessage")) return "Mensagem privada";
        if(textEntryPurpose.equals("textChat")) return "Chat de texto "+chatWhere();
        return onlineTextPurpose.contains("pass")?"Sua senha do online":"Seu nome de usuário do online";
    }
    private void showNormalKeyboard(String purpose){
        textEntryPurpose=purpose; state=State.TEXT_ENTRY_NORMAL;
        handler.removeCallbacks(idleRepeat); clearSpeech();
        String label=textEntryLabel();
        boolean password=purpose.equals("online")&&onlineTextPurpose.contains("pass");
        inputLabel.setText(label+(password?" (pelo menos 6 letras ou números)":""));
        normalInput.setText(""); normalInput.setHint(label);
        normalInput.setContentDescription(label+". Campo de texto do teclado normal do celular. Escreva e toque em Confirmar.");
        normalInput.setInputType(password?129:8193);
        inputPanel.setVisibility(View.VISIBLE);
        updateScreen();
        say(Speaker.NARRATOR,"Teclado normal do celular aberto. "+label+". Escreva com o teclado de sempre, com TalkBack se estiver ligado, e toque em Confirmar. Se preferir, toque no botão usar teclado do jogo, letra por letra.");
        normalInput.requestFocus();
        handler.postDelayed(()->{
            try{
                android.view.inputmethod.InputMethodManager imm=(android.view.inputmethod.InputMethodManager)getSystemService("input_method");
                if(imm!=null) imm.showSoftInput(normalInput,1);
            }catch(Exception ignored){}
        },350);
    }
    private void hideNormalKeyboard(){
        try{
            android.view.inputmethod.InputMethodManager imm=(android.view.inputmethod.InputMethodManager)getSystemService("input_method");
            if(imm!=null) imm.hideSoftInputFromWindow(normalInput.getWindowToken(),0);
        }catch(Exception ignored){}
        if(inputPanel!=null) inputPanel.setVisibility(View.GONE);
    }
    private void confirmNormalKeyboard(){
        String v=normalInput.getText()==null?"":normalInput.getText().toString().trim();
        String purpose=textEntryPurpose;
        if(purpose.equals("profile")){
            if(v.isEmpty()){ say(Speaker.NARRATOR,"Nome vazio. Escreva seu nome no teclado normal e toque em Confirmar."); return; }
            hideNormalKeyboard(); builtName=v.toUpperCase(); finishBuiltName(); return;
        }
        if(purpose.equals("tableName")){
            if(v.length()<3||cleanName(v).isEmpty()){ say(Speaker.NARRATOR,"Nome da mesa muito curto ou não pode ser usado. Escreva outro nome e toque em Confirmar."); return; }
            hideNormalKeyboard(); askTableVisibility(v); return;
        }
        if(purpose.equals("textChat")){
            onlineTextPurpose="textChat"; onlineTextBuilt=v; finishOnlineTextValue(true); return;
        }
        if(purpose.equals("privateMessage")){
            onlineTextPurpose="privateMessage"; onlineTextBuilt=v; finishOnlineTextValue(true); return;
        }
        onlineTextBuilt=onlineTextPurpose.contains("pass")?v:v.replace(" ","");
        finishOnlineTextValue(true);
    }
    private void switchToGameKeyboard(){
        hideNormalKeyboard();
        String purpose=textEntryPurpose;
        if(purpose.equals("profile")){
            builtName=""; letterIndex=0; state=State.MENU_NAME_LETTERS;
            say(Speaker.NARRATOR,"Teclado do jogo, letra por letra. Monte seu nome. Rodando as opções você também encontra apagar letra, espaço e terminar.");
            showMenu(false); return;
        }
        if(purpose.equals("tableName")){
            onlineTextPurpose="tableName"; onlineTextBuilt=""; onlineLetterIndex=0; state=State.ONLINE_TEXT;
            say(Speaker.NARRATOR,"Teclado do jogo, letra por letra. Monte o nome da mesa. Rodando as opções você encontra espaço, apagar letra e terminar.");
            showMenu(false); return;
        }
        if(purpose.equals("privateMessage")) onlineTextPurpose="privateMessage";
        if(purpose.equals("textChat")) onlineTextPurpose="textChat";
        onlineTextBuilt=""; onlineLetterIndex=0; state=State.ONLINE_TEXT;
        say(Speaker.NARRATOR,"Teclado do jogo, letra por letra. Monte "+(onlineTextPurpose.equals("privateMessage")?"sua mensagem privada":onlineTextPurpose.equals("textChat")?"sua mensagem do chat de texto":onlineTextPurpose.contains("pass")?"sua senha":"seu nome de usuário")+". Rodando as opções você encontra apagar letra e terminar.");
        showMenu(false);
    }
    private void handleTouch(int zone){
        if(state.name().startsWith("ONLINE")&&state!=State.ONLINE_MATCH){ handleOnlineTouch(zone); return; }
        if(state==State.PAUSED){
            if(zone==1){ state=stateBeforePause; resumeMatchClock(); say(Speaker.NARRATOR,"Jogo retomado. "+(myTeam!=null?scoreText():"")); updateScreen(); if(state==State.DEFENSE_WAIT) startDefenseTimer(); }
            else if(zone==2){ returnToMenusFromMatch(); }
            else if(stateBeforePause==State.ONLINE_MATCH){ toggleVoiceChat(); }
            else { say(Speaker.NARRATOR,"Pausa. Toque no centro para continuar. Toque na direita para voltar aos menus."); }
            return;
        }
        if(state==State.UPDATE_AVAILABLE){
            if(zone!=1){ updateOptionIndex=(updateOptionIndex+1)%updateOptions.length; showMenu(false); return; }
            if(updateOptionIndex==1){ startUpdateDownload(pendingUpdateUrl,pendingUpdateVersion); }
            else {
                updatePromptShown=true; state=stateBeforeUpdatePrompt; clearSpeech();
                say(Speaker.NARRATOR,"Atualização cancelada.");
                if(!introShown) showMenu(true); else showMenu(false);
            }
            return;
        }
        if(state==State.UPDATE_DOWNLOADING){
            if(zone!=1){ updateOptionIndex2=(updateOptionIndex2+1)%2; showMenu(false); return; }
            if(updateOptionIndex2==0){ say(Speaker.NARRATOR,updateDownloadingPrompt()); }
            else cancelUpdateDownload();
            return;
        }
        if(state==State.UPDATE_ERROR){
            if(zone!=1){ updateOptionIndex2=(updateOptionIndex2+1)%2; showMenu(false); return; }
            if(updateOptionIndex2==0){ if(updateRetryInstall&&downloadedUpdateFile!=null&&downloadedUpdateFile.exists()) openUpdateInstaller(); else startUpdateDownload(pendingUpdateUrl,pendingUpdateVersion); }
            else {
                state=stateBeforeUpdatePrompt; clearSpeech();
                say(Speaker.NARRATOR,"Atualização cancelada. Você continua nesta versão.");
                if(!introShown) showMenu(true); else showMenu(false);
            }
            return;
        }
        if(state==State.UPDATE_READY){
            if(zone!=1){ updateOptionIndex2=(updateOptionIndex2+1)%2; showMenu(false); return; }
            if(updateOptionIndex2==0){ openUpdateInstaller(); }
            else {
                state=stateBeforeUpdatePrompt; clearSpeech();
                say(Speaker.NARRATOR,"Instalação cancelada. Você continua nesta versão.");
                if(!introShown) showMenu(true); else showMenu(false);
            }
            return;
        }
        if(state==State.UPDATE_INSTALLING){
            say(Speaker.NARRATOR,updateInstallingPrompt());
            return;
        }
        if(state==State.KEYBOARD_CHOICE){
            if(zone!=1){ keyboardChoiceIndex=(keyboardChoiceIndex+1)%2; showMenu(false); return; }
            try{ getSharedPreferences("goalball",MODE_PRIVATE).edit().putInt("keyboardChoice",keyboardChoiceIndex).apply(); }catch(Exception ignored){}
            if(keyboardChoiceIndex==0){ showNormalKeyboard("online"); return; }
            state=State.ONLINE_TEXT;
            say(Speaker.NARRATOR,"Teclado do jogo, letra por letra. Monte seu nome de usuário, sem espaço. Rodando as opções você encontra apagar letra e terminar.");
            showMenu(false); return;
        }
        if(state==State.MENU_PLAYER){
            if(zone==1) confirmFeedback(); else touchFeedback(); clearSpeech();
            if(zone==0) playerOptionIndex=(playerOptionIndex+playerOptions.length-1)%playerOptions.length;
            else if(zone==2) playerOptionIndex=(playerOptionIndex+1)%playerOptions.length;
            else {
                if(playerOptionIndex==0){ showNormalKeyboard("profile"); return; }
                if(playerOptionIndex==1){ builtName=""; letterIndex=0; state=State.MENU_NAME_LETTERS; say(Speaker.NARRATOR,"Monte seu nome letra por letra no teclado do jogo. Rodando as opções você também encontra apagar letra, espaço e terminar. Se errar uma letra, escolha apagar letra e confirme no centro."); showMenu(false); return; }
                builtName=playerOptions[playerOptionIndex].toUpperCase(); finishBuiltName(); return;
            }
            showMenu(false); return;
        }
        if(state==State.MENU_NAME_LETTERS){
            if(zone==1) confirmFeedback(); else touchFeedback(); clearSpeech();
            if(zone==0) letterIndex=(letterIndex+letterOptionCount()-1)%letterOptionCount();
            else if(zone==2) letterIndex=(letterIndex+1)%letterOptionCount();
            else {
                if(letterIndex==27){
                    if(builtName.isEmpty()){ say(Speaker.NARRATOR,"Não tem letra para apagar. Nome até agora: vazio."); }
                    else {
                        char removed=builtName.charAt(builtName.length()-1);
                        builtName=builtName.substring(0,builtName.length()-1);
                        say(Speaker.NARRATOR,"Apaguei "+(removed==' '?"o espaço":"a letra "+removed)+". Nome até agora: "+(builtName.isEmpty()?"vazio":builtName)+".");
                    }
                    scheduleIdleRepeat(); updateScreen(); return;
                }
                if(letterIndex==28){ finishBuiltName(); return; }
                if(builtName.length()<20) builtName+=letters.charAt(letterIndex);
                say(Speaker.NARRATOR,"Nome até agora: "+builtName+". Continue, escolha apagar letra se errar, ou terminar para confirmar.");
                scheduleIdleRepeat(); updateScreen(); return;
            }
            showMenu(false); return;
        }
        if(state==State.MENU_CATEGORY){
            if(zone==1) confirmFeedback(); else touchFeedback(); clearSpeech();
            if(zone==0) categoryIndex=(categoryIndex+categoryOptions.length-1)%categoryOptions.length;
            else if(zone==2) categoryIndex=(categoryIndex+1)%categoryOptions.length;
            else {
                saveCategoryMode(); chosenPersonName=""; if(competitionIndex>12)competitionIndex=0; state=State.MENU_COMPETITION;
                say(Speaker.NARRATOR,"Categoria "+categoryName()+" escolhida para esta partida offline. Agora escolha a competição.");
                showMenu(false); return;
            }
            showMenu(false); return;
        }
        if(state==State.MENU_ABOUT){
            if(zone==1){ confirmFeedback(); clearSpeech(); state=State.MENU_SETTINGS; say(Speaker.NARRATOR,"Voltando às configurações."); }
            else touchFeedback();
            showMenu(false); return;
        }
        if(state==State.MENU_SETTINGS){
            if(zone==1) confirmFeedback(); else touchFeedback(); clearSpeech();
            String[] opts=settingsOptions();
            if(zone==0) settingsIndex=(settingsIndex+opts.length-1)%opts.length;
            else if(zone==2) settingsIndex=(settingsIndex+1)%opts.length;
            else {
                if(settingsIndex==0){ vibrationEnabled=!vibrationEnabled; try{ getSharedPreferences("goalball",MODE_PRIVATE).edit().putBoolean("vibrationEnabled",vibrationEnabled).apply(); }catch(Exception ignored){} say(Speaker.NARRATOR,"Vibração "+(vibrationEnabled?"ligada":"desligada")+"."); if(vibrationEnabled) vibrate(80); }
                else if(settingsIndex==1){ refereeVolumePercent=nextVolumePercent(refereeVolumePercent); saveVolumeSettings(); say(Speaker.NARRATOR,"Volume do árbitro: "+refereeVolumePercent+" por cento."); handler.postDelayed(()->whistleSound(false),1100); }
                else if(settingsIndex==2){ crowdVolumePercent=nextVolumePercent(crowdVolumePercent); saveVolumeSettings(); say(Speaker.NARRATOR,"Volume da torcida: "+crowdVolumePercent+" por cento."); handler.postDelayed(()->crowdTalk(900,true),1100); }
                else if(settingsIndex==3){ ballVolumePercent=nextBallVolumePercent(ballVolumePercent); saveVolumeSettings(); say(Speaker.NARRATOR,"Volume da bola: "+ballVolumePercent+" por cento."); handler.postDelayed(()->ballSound(1,900,0,1),1100); }
                else if(settingsIndex==4){ state=State.MENU_ABOUT; say(Speaker.NARRATOR,aboutGameText()); }
                else if(settingsIndex==5){ checkForUpdate(); return; }
                else { mainMenuIndex=0; state=State.MENU_MAIN; say(Speaker.NARRATOR,"Voltando ao menu principal."); }
            }
            showMenu(false); return;
        }
        if(state==State.MENU_MODE){
            if(zone==1) confirmFeedback(); else touchFeedback(); clearSpeech();
            if(zone==0) modeIndex=(modeIndex+modeOptions.length-1)%modeOptions.length;
            else if(zone==2) modeIndex=(modeIndex+1)%modeOptions.length;
            else {
                saveCategoryMode(); chosenPersonName=""; mainMenuIndex=0; state=State.MENU_MAIN;
                say(Speaker.NARRATOR,(modeIndex==1?"Modo escolher jogador. Você vai escolher a competição, o time e uma pessoa real daquele elenco para jogar como ela em quadra. ":"Modo nome de usuário. Você joga em quadra com o seu perfil, "+playerName+". ")+"Menu principal. A primeira opção é Jogar online.");
                showMenu(false); return;
            }
            showMenu(false); return;
        }
        if(state==State.MENU_MAIN){
            if(zone==1) confirmFeedback(); else touchFeedback(); clearSpeech();
            if(zone==0) mainMenuIndex=(mainMenuIndex+mainMenuOptions.length-1)%mainMenuOptions.length;
            else if(zone==2) mainMenuIndex=(mainMenuIndex+1)%mainMenuOptions.length;
            else {
                if(mainMenuIndex==0){ enterOnline(); return; }
                if(mainMenuIndex==1){ state=State.MENU_CATEGORY; say(Speaker.NARRATOR,"Jogar offline. Hora de começar: escolha masculino ou feminino. Depois você escolhe a competição e o time."); showMenu(false); return; }
                if(mainMenuIndex==3){ settingsIndex=0; state=State.MENU_SETTINGS; say(Speaker.NARRATOR,"Configurações. Vibração, volumes, sobre o jogo e atualizar jogo. Jogar com um ou com os três e o tempo da partida ficam na mesa, na hora de jogar."); showMenu(false); return; }
                if(mainMenuIndex==2){ state=State.MENU_MODE; say(Speaker.NARRATOR,"Escolher jogador ou jogar com meu nome. Hoje o modo é "+modeName()+"."); showMenu(false); return; }
                playerOptionIndex=0; state=State.MENU_PLAYER; say(Speaker.NARRATOR,"Trocar jogador atual. "+(hasSavedPlayer?"Hoje está salvo neste aparelho: "+playerName+".":"Nenhum nome salvo ainda neste aparelho.")); showMenu(false); return;
            }
            showMenu(false); return;
        }
        if(state==State.MENU_COMPETITION){
            if(zone==1) confirmFeedback(); else touchFeedback(); clearSpeech();
            if(competitionIndex>12) competitionIndex=0;
            if(zone==0) competitionIndex=(competitionIndex+12)%13;
            else if(zone==2) competitionIndex=(competitionIndex+1)%13;
            else {
                teamIndex=0; teamChoiceIndex=0; opponentIndex=0; state=State.MENU_TEAM;
                say(Speaker.NARRATOR,"Você escolheu "+competitions[competitionIndex]+", categoria "+categoryName()+".");
                showMenu(false); return;
            }
            showMenu(false); return;
        }
        if(state==State.MENU_TEAM){
            if(zone==1) confirmFeedback(); else touchFeedback(); clearSpeech();
            int count=myPool().size();
            if(zone==0) teamChoiceIndex=(teamChoiceIndex+count-1)%count;
            else if(zone==2) teamChoiceIndex=(teamChoiceIndex+1)%count;
            else {
                teamIndex=Math.max(0,Math.min(teamChoiceIndex,myPool().size()-1)); saveCategoryMode();
                List<Team> pool=myPool();
                chosenPersonName=""; personIndex=0;
                if(modeIndex==1){
                    state=State.MENU_PERSON;
                    say(Speaker.NARRATOR,"Você escolheu "+pool.get(teamIndex).name+", categoria "+categoryName()+". Agora escolha uma pessoa real deste elenco para jogar como ela.");
                } else {
                    opponentIndex=0;
                    if(opponentPool().get(opponentIndex)==pool.get(teamIndex)) opponentIndex=1;
                    state=State.MENU_OPPONENT;
                    say(Speaker.NARRATOR,"Você escolheu "+pool.get(teamIndex).name+". Você joga com o seu nome de usuário, "+playerName+". Agora escolha o adversário. Depois, na mesa da partida, você escolhe jogar com os três titulares ou só com um e o tempo.");
                }
                showMenu(false); return;
            }
            showMenu(false); return;
        }
        if(state==State.MENU_PERSON){
            if(zone==1) confirmFeedback(); else touchFeedback(); clearSpeech();
            Team t=myPool().get(teamIndex); List<Player> people=realRoster(t);
            if(people.isEmpty()){
                if(zone==1){ state=State.MENU_TEAM; say(Speaker.NARRATOR,"Voltando para escolher outro time com elenco real publicado."); }
                showMenu(false); return;
            }
            if(zone==0) personIndex=(personIndex+people.size()-1)%people.size();
            else if(zone==2) personIndex=(personIndex+1)%people.size();
            else {
                chosenPersonName=people.get(personIndex).name;
                opponentIndex=0;
                if(opponentPool().get(opponentIndex)==myPool().get(teamIndex)) opponentIndex=1;
                state=State.MENU_OPPONENT;
                say(Speaker.NARRATOR,"Você vai jogar como "+chosenPersonName+", do "+t.name+", categoria "+categoryName()+". Agora escolha o adversário. Depois, na mesa da partida, você escolhe jogar com os três titulares do seu time ou só com um e o tempo.");
                showMenu(false); return;
            }
            showMenu(false); return;
        }
        if(state==State.MENU_SCENARIO){
            if(zone==1) confirmFeedback(); else touchFeedback(); clearSpeech();
            if(zone==0) scenarioIndex=(scenarioIndex+3)%4;
            else if(zone==2) scenarioIndex=(scenarioIndex+1)%4;
            else if(scenarioIndex==0){
                soloScenario=false;
                say(Speaker.NARRATOR,"Escolhido na mesa: jogar com os três titulares do seu time. "+mesaWho()+" e dois companheiros titulares em quadra, e três do outro lado, com substituição. Agora escolha o tempo ou Começar partida.");
            } else if(scenarioIndex==1){
                soloScenario=true;
                say(Speaker.NARRATOR,"Escolhido na mesa: jogar só com um. "+mesaWho()+" em quadra, sem companheiros. Do outro lado também fica só uma pessoa, sem substituição. Agora escolha o tempo ou Começar partida.");
            } else if(scenarioIndex==2){
                matchDurationIndex=(matchDurationIndex+1)%matchDurationLabels.length; saveMatchOptions();
                say(Speaker.NARRATOR,"Tempo da partida: "+matchDurationLabel()+". O relógio é de verdade e só começa depois do treinamentozinho. Toque de novo para trocar, ou escolha Começar partida.");
            } else {
                say(Speaker.NARRATOR,"Começando a partida da mesa: "+(soloScenario?"jogar só com um, "+mesaWho()+" sem companheiros":"jogar com os três titulares do seu time, você e dois companheiros em quadra")+". Tempo: "+matchDurationLabel()+".");
                startMatch(); return;
            }
            showMenu(false); return;
        }
        if(state==State.MENU_OPPONENT){
            if(zone==1) confirmFeedback(); else touchFeedback(); clearSpeech();
            List<Team> pool=opponentPool();
            if(zone==0) opponentIndex=(opponentIndex+pool.size()-1)%pool.size();
            else if(zone==2) opponentIndex=(opponentIndex+1)%pool.size();
            else {
                if(pool.get(opponentIndex)==myPool().get(teamIndex)){ say(Speaker.NARRATOR,"Esse é o seu time. Troque o adversário tocando na esquerda ou na direita."); scheduleIdleRepeat(); return; }
                // Mesa da partida: sempre abre com os três titulares escolhidos;
                // nada de preferência antiga das Configurações decidindo sozinha.
                soloScenario=false; scenarioIndex=0; state=State.MENU_SCENARIO;
                say(Speaker.NARRATOR,"Mesa da partida. "+myPool().get(teamIndex).name+" contra "+pool.get(opponentIndex).name+". Na mesa você escolhe: jogar com os três titulares do seu time, você e dois companheiros em quadra, ou jogar só com um, "+mesaWho()+" sem companheiros. Também escolhe o tempo da partida. Agora está escolhido jogar com os três titulares, tempo "+matchDurationLabel()+". Deslize para passar as opções da mesa e toque duas vezes para escolher. No fim, Começar partida.");
                showMenu(false); return;
            }
            showMenu(false); return;
        }
        if(state==State.PRACTICE_ATTACK){
            touchFeedback(); state=State.BUSY; clearSpeech(); floorDrag(); ballSound(zone,950,throwType,throwForce);
            if(practiceCounterAttack){
                practiceCounterAttack=false;
                handler.postDelayed(()->say(Speaker.NARRATOR,"Contra-ataque de treino! Você puxou rápido "+throwTypeName(throwType)+" para a "+sideName(zone)+" com "+forceName(throwForce)+", com a defesa adversária desarrumada. No jogo, depois de defender, toque rápido no canto para contra-atacar. Se demorar, a defesa se arruma e a vantagem acaba. Treino acabou. Agora começa a partida de verdade."),1950);
                handler.postDelayed(this::nextTurn,4600);
            } else {
                handler.postDelayed(()->say(Speaker.NARRATOR,"Isso! Você arremessou "+throwTypeName(throwType)+" para a "+sideName(zone)+" com "+forceName(throwForce)+". No jogo é igual: deslize para o lado é bola lisa, toque é bola quicada. A defesa continua do mesmo jeito para as duas."),1950);
                handler.postDelayed(this::startPracticeDefense,4200);
            }
            return;
        }
        if(state==State.PRACTICE_DEFENSE){
            defenseCueSeq++; touchFeedback(); state=State.BUSY; clearSpeech();
            boolean last=practiceDefenseStep>=2;
            if(zone==practiceDefenseSide){ bodyThud(); say(Speaker.NARRATOR,"Defesa certa! Bola "+positionPhrase(practiceDefenseSide,defensePosition)+", você tocou na "+sideName(zone)+" e defendeu."+(last?" Agora vem o treino de contra-ataque.":"")); }
            else { goalSound(false); say(Speaker.NARRATOR,"Gol do adversário no treino. Não foi gol seu. A bola foi "+positionPhrase(practiceDefenseSide,defensePosition)+" e você tocou na "+sideName(zone)+". Escute: esquerda é guizo só no ouvido esquerdo, som grave e duas vibrações curtas. Centro é guizo nos dois ouvidos, som médio e uma vibração longa. Direita é guizo só no ouvido direito, som agudo e três vibrações curtas."+(last?" Agora vem o treino de contra-ataque.":"")); }
            if(last){ handler.postDelayed(this::startPracticeCounterAttack,2200); }
            else { practiceDefenseStep++; handler.postDelayed(this::practiceDefenseCue,2200); }
            return;
        }
        if(state==State.ATTACK){ playerAttack(zone); return; }
        if(state==State.DEFENSE_WAIT){ playerDefend(zone); return; }
        if(state==State.FINISHED){
            clearSpeech();
            final boolean wasBot=botMatchActive&&onlineActive;
            requestReturnToMenus(()->{
                botMatchActive=false;
                if(wasBot){ state=State.ONLINE_MENU; say(Speaker.NARRATOR,"Voltando ao menu do online. Dá para criar sua mesa e adicionar outro bot, ou jogar contra pessoa."); }
                else { mainMenuIndex=0; state=State.MENU_MAIN; }
                showMenu(false);
            });
            return;
        }
    }

    // ---------- Atualização igual outros aplicativos (v23) ----------
    // Abrir -> "Atualização disponível" Cancelar/Atualizar -> porcentagem
    // falada e escrita durante o download -> instalador por cima.
    // Sem baixar arquivo manualmente e sem desinstalar.
    private String[] updateErrorOptions(){ return new String[]{"Tentar de novo","Cancelar"}; }
    private String[] updateReadyOptions(){
        return new String[]{canInstallPackages()?"Instalar agora":"Permitir instalar","Cancelar"};
    }
    private boolean canInstallPackages(){
        try{ return android.os.Build.VERSION.SDK_INT<26 || getPackageManager().canRequestPackageInstalls(); }
        catch(Exception e){ return true; }
    }
    private String updateProgressBar(){
        int filled=Math.max(0,Math.min(20,updateProgressPercent/5));
        StringBuilder b=new StringBuilder();
        for(int i=0;i<20;i++) b.append(i<filled?"█":"░");
        return b.toString();
    }
    private String updateAvailablePrompt(){
        return "Atualização disponível. Versão "+pendingUpdateName+". Cancelar ou Atualizar. Opção atual: "+updateOptions[updateOptionIndex]+". Deslize para trocar. Toque duas vezes para confirmar.";
    }
    private String updateDownloadingPrompt(){
        return "Atualizando para a versão "+pendingUpdateName+". "+updateProgressPercent+" por cento carregando. Aguarde. Não precisa desinstalar nada.";
    }
    private String updateErrorPrompt(){
        return "Não consegui atualizar. "+updateErrorText+" Opção atual: "+updateErrorOptions()[updateOptionIndex2]+". Deslize para trocar. Toque duas vezes para confirmar.";
    }
    private String updateReadyPrompt(){
        return "Atualização pronta. Cem por cento carregando. "+updateStatusText+" Opção atual: "+updateReadyOptions()[updateOptionIndex2]+". Deslize para trocar. Toque duas vezes para confirmar.";
    }
    private String updateInstallingPrompt(){
        return "Instalando a atualização. Versão "+pendingUpdateName+". Cem por cento baixado. Instalando, aguarde. Não feche o jogo. Quando concluir, o jogo abre falando a versão nova.";
    }
    private boolean canShowUpdatePromptNow(){
        return state==State.MENU_MAIN||state==State.MENU_PLAYER||state==State.MENU_CATEGORY||state==State.MENU_SETTINGS||state==State.MENU_ABOUT||state==State.MENU_MODE||state==State.MENU_COMPETITION;
    }
    private void showUpdateAvailablePrompt(){
        if(pendingUpdateVersion<=APP_VERSION_CODE||pendingUpdateUrl.isEmpty()) return;
        if(state==State.UPDATE_DOWNLOADING||state==State.UPDATE_ERROR||state==State.UPDATE_READY||state==State.UPDATE_INSTALLING) return;
        if(state!=State.UPDATE_AVAILABLE) stateBeforeUpdatePrompt=state;
        updateOptionIndex=1;
        updatePromptShown=true;
        state=State.UPDATE_AVAILABLE;
        handler.removeCallbacks(idleRepeat);
        clearSpeech();
        updateScreen();
        say(Speaker.NARRATOR,updateAvailablePrompt());
        scheduleIdleRepeat();
    }
    private void setUpdateProgress(int percent,boolean speakMilestone){
        updateProgressPercent=Math.max(0,Math.min(100,percent));
        updateStatusText=updateProgressPercent>=100?"Download terminado.":"Baixando a versão "+pendingUpdateName+".";
        updateScreen();
        if(speakMilestone && updateProgressPercent!=updateLastSpokenPercent){
            updateLastSpokenPercent=updateProgressPercent;
            sayNow(Speaker.NARRATOR,updateProgressPercent+" por cento carregando.");
        }
    }
    private void showUpdateError(String simpleError,boolean retryInstall){
        updateRetryInstall=retryInstall;
        updateErrorText=simpleError;
        updateOptionIndex2=0;
        state=State.UPDATE_ERROR;
        handler.removeCallbacks(idleRepeat);
        menuSignature=""; updateMenuBuiltFor="";
        clearSpeech();
        updateScreen();
        say(Speaker.NARRATOR,updateErrorPrompt());
        scheduleIdleRepeat();
    }
    private void cancelUpdateDownload(){
        updateDownloadCancelled=true;
        try{ if(updateConnection!=null) updateConnection.disconnect(); }catch(Exception ignored){}
        state=stateBeforeUpdatePrompt;
        clearSpeech();
        say(Speaker.NARRATOR,"Download da atualização cancelado. Você continua nesta versão.");
        if(!introShown) showMenu(true); else showMenu(false);
    }
    private void startUpdateDownload(String url,int version){
        if(url==null||url.isEmpty()){
            showUpdateError("O endereço da atualização não veio. Confira a internet e tente de novo.",false);
            return;
        }
        pendingUpdateUrl=url; pendingUpdateVersion=version;
        if(pendingUpdateName.isEmpty()) pendingUpdateName=String.valueOf(version);
        updateDownloadCancelled=false;
        updateRetryInstall=false;
        updateProgressPercent=0; updateLastSpokenPercent=-1; updateOptionIndex2=0;
        updateStatusText="Começando o download.";
        state=State.UPDATE_DOWNLOADING;
        handler.removeCallbacks(idleRepeat);
        menuSignature=""; updateMenuBuiltFor="";
        clearSpeech();
        updateScreen();
        say(Speaker.NARRATOR,"Atualizando para a versão "+pendingUpdateName+". Zero por cento carregando. Aguarde.");
        updateLastSpokenPercent=0;
        final String downloadUrl=url;
        new Thread(()->downloadUpdateApk(downloadUrl)).start();
    }
    private void downloadUpdateApk(String startUrl){
        java.io.File tmpFile=null;
        try{
            java.io.File dir=new java.io.File(getCacheDir(),"update");
            if(!dir.exists()) dir.mkdirs();
            tmpFile=new java.io.File(dir,"jogo-de-goalball.apk.tmp");
            java.io.File finalFile=new java.io.File(dir,"jogo-de-goalball.apk");
            if(tmpFile.exists()) tmpFile.delete();
            String url=startUrl;
            HttpURLConnection conn=null;
            for(int redirect=0;redirect<8;redirect++){
                if(updateDownloadCancelled) return;
                conn=(HttpURLConnection)new URL(url).openConnection();
                updateConnection=conn;
                conn.setConnectTimeout(15000); conn.setReadTimeout(30000);
                conn.setInstanceFollowRedirects(false);
                conn.setRequestProperty("User-Agent","JogoDeGoalball-Android");
                conn.setRequestProperty("Accept","application/vnd.android.package-archive,*/*");
                int code=conn.getResponseCode();
                if(code==301||code==302||code==303||code==307||code==308){
                    String loc=conn.getHeaderField("Location");
                    conn.disconnect();
                    if(loc==null||loc.isEmpty()) throw new Exception("redirect sem destino");
                    url=new URL(new URL(url),loc).toString();
                    continue;
                }
                if(code<200||code>=300) throw new Exception("servidor respondeu "+code);
                break;
            }
            if(conn==null) throw new Exception("sem conexão");
            long total=conn.getContentLengthLong();
            java.io.InputStream in=conn.getInputStream();
            java.io.FileOutputStream out=new java.io.FileOutputStream(tmpFile);
            byte[] buf=new byte[16384];
            long done=0; int read; int lastPercent=-1;
            while((read=in.read(buf))!=-1){
                if(updateDownloadCancelled){
                    try{in.close();}catch(Exception ignored){}
                    try{out.close();}catch(Exception ignored){}
                    try{conn.disconnect();}catch(Exception ignored){}
                    if(tmpFile.exists()) tmpFile.delete();
                    return;
                }
                out.write(buf,0,read);
                done+=read;
                if(total>0){
                    int percent=(int)Math.min(99,(done*100)/total);
                    if(percent!=lastPercent){
                        lastPercent=percent;
                        final int p=percent;
                        handler.post(()->{ if(state==State.UPDATE_DOWNLOADING) setUpdateProgress(p,p%10==0); });
                    }
                } else if(done%131072<16384){
                    final long kb=done/1024;
                    handler.post(()->{ if(state==State.UPDATE_DOWNLOADING){ updateStatusText="Baixando a versão "+pendingUpdateName+". Já baixou "+kb+" KB."; updateScreen(); } });
                }
            }
            out.flush(); out.close(); in.close(); conn.disconnect(); updateConnection=null;
            if(updateDownloadCancelled){ if(tmpFile.exists()) tmpFile.delete(); return; }
            if(done<10000) throw new Exception("arquivo muito pequeno");
            if(total>0 && done!=total) throw new Exception("download incompleto");
            // Confere se é mesmo o jogo e se é versão mais nova, antes de instalar.
            PackageInfo info=getPackageManager().getPackageArchiveInfo(tmpFile.getAbsolutePath(),0);
            if(info==null || !"br.kaua.goalball".equals(info.packageName))
                throw new Exception("arquivo não é o jogo");
            long archiveVersion=android.os.Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode;
            if(archiveVersion<=APP_VERSION_CODE)
                throw new Exception("versão baixada não é mais nova");
            if(finalFile.exists()) finalFile.delete();
            if(!tmpFile.renameTo(finalFile)){
                java.io.FileInputStream fis=new java.io.FileInputStream(tmpFile);
                java.io.FileOutputStream fos=new java.io.FileOutputStream(finalFile);
                while((read=fis.read(buf))!=-1) fos.write(buf,0,read);
                fos.close(); fis.close(); tmpFile.delete();
            }
            downloadedUpdateFile=finalFile;
            handler.post(()->{
                if(state!=State.UPDATE_DOWNLOADING) return;
                setUpdateProgress(100,false);
                updateLastSpokenPercent=100;
                if(canInstallPackages()){
                    updateStatusText="Download pronto. Agora instalando. Toque em Instalar na tela do Android para atualizar por cima. Seu nome e sua conta continuam salvos.";
                    state=State.UPDATE_INSTALLING; updateOptionIndex2=0; updateInstallTick=0; updateInstallerOpened=false;
                    menuSignature=""; updateMenuBuiltFor=""; updateScreen();
                    sayNow(Speaker.NARRATOR,"Cem por cento carregando. Download pronto. Instalando. Aguarde e toque em Instalar na tela do Android.");
                    handler.removeCallbacks(updateInstallTicker); handler.postDelayed(updateInstallTicker,1000);
                    handler.postDelayed(()->{ if(state==State.UPDATE_INSTALLING) openUpdateInstaller(); },1600);
                } else {
                    updateStatusText="Download pronto. O Android precisa da sua permissão para este jogo instalar a atualização. Toque em Permitir instalar, ligue a permissão e volte para o jogo. Não precisa desinstalar nada.";
                    state=State.UPDATE_READY; updateOptionIndex2=0;
                    menuSignature=""; updateMenuBuiltFor=""; clearSpeech(); updateScreen();
                    say(Speaker.NARRATOR,updateReadyPrompt());
                    scheduleIdleRepeat();
                }
            });
        }catch(Exception e){
            try{ if(updateConnection!=null) updateConnection.disconnect(); }catch(Exception ignored){}
            updateConnection=null;
            if(updateDownloadCancelled) return;
            if(tmpFile!=null && tmpFile.exists()) tmpFile.delete();
            String msg=String.valueOf(e.getMessage());
            final String simple;
            if(msg.contains("não é o jogo")||msg.contains("não é mais nova")||msg.contains("muito pequeno"))
                simple="O arquivo que baixou não serve para atualizar. Tente de novo com internet boa.";
            else if(msg.contains("incompleto"))
                simple="O download parou no meio. Confira a internet e tente de novo.";
            else
                simple="Não consegui baixar a atualização. Confira a internet e tente de novo.";
            handler.post(()->showUpdateError(simple,false));
        }
    }
    private void openInstallPermissionSettings(){
        try{
            updateStatusText="Na tela que vai abrir, ligue a permissão de instalar aplicativos para o Jogo de Goalball e depois volte para o jogo. Aí toque em Instalar agora.";
            updateScreen();
            say(Speaker.NARRATOR,updateStatusText);
            Intent intent=new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName()));
            startActivity(intent);
        }catch(Exception e){
            showUpdateError("Não consegui abrir a tela de permissão do Android. Tente de novo.",true);
        }
    }
    private void openUpdateInstaller(){
        try{
            if(downloadedUpdateFile==null||!downloadedUpdateFile.exists()){
                showUpdateError("O arquivo da atualização sumiu. Tente baixar de novo.",false);
                return;
            }
            if(!canInstallPackages()){
                state=State.UPDATE_READY; updateOptionIndex2=0;
                updateStatusText="O Android precisa da sua permissão para este jogo instalar a atualização. Toque em Permitir instalar, ligue a permissão e volte para o jogo.";
                menuSignature=""; updateMenuBuiltFor=""; updateScreen();
                say(Speaker.NARRATOR,updateReadyPrompt());
                return;
            }
            if(state!=State.UPDATE_INSTALLING){
                state=State.UPDATE_INSTALLING; updateOptionIndex2=0; updateInstallTick=0;
                updateStatusText="Instalando a versão "+pendingUpdateName+". Aguarde. Toque em Instalar na tela do Android.";
                menuSignature=""; updateMenuBuiltFor=""; updateScreen();
                handler.removeCallbacks(updateInstallTicker); handler.postDelayed(updateInstallTicker,1000);
            }
            Uri uri=Uri.parse("content://br.kaua.goalball.updatefile/jogo-de-goalball.apk");
            Intent install=new Intent(Intent.ACTION_VIEW);
            install.setDataAndType(uri,"application/vnd.android.package-archive");
            install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            install.setClipData(ClipData.newRawUri("Jogo de Goalball",uri));
            sayNow(Speaker.NARRATOR,"Instalando. Toque em Instalar para atualizar por cima, sem desinstalar. Aguarde até concluir.");
            updateInstallerOpened=true;
            startActivity(install);
        }catch(Exception e){
            handler.removeCallbacks(updateInstallTicker);
            showUpdateError("Não consegui abrir o instalador do Android. Tente de novo.",true);
        }
    }
    @Override protected void onResume(){
        super.onResume();
        try{ getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE); }catch(Exception ignored){}
        try{ checkReaderGateTransition(); }catch(Exception ignored){}
        try{
            if(state==State.UPDATE_INSTALLING && updateInstallerOpened){
                // Voltou para esta versão: a instalação não concluiu ou foi cancelada
                // na tela do Android. Mostra andamento de novo, sem tela parada.
                handler.removeCallbacks(updateInstallTicker);
                updateInstallerOpened=false;
                state=State.UPDATE_READY; updateOptionIndex2=0;
                updateStatusText="A instalação ainda não concluiu nesta versão. Toque em Instalar agora para continuar, ou Cancelar para voltar ao jogo.";
                menuSignature=""; updateMenuBuiltFor=""; updateScreen();
                say(Speaker.NARRATOR,updateReadyPrompt());
            } else if(state==State.UPDATE_READY && downloadedUpdateFile!=null && downloadedUpdateFile.exists()){
                menuSignature=""; updateMenuBuiltFor="";
                if(canInstallPackages()){
                    updateStatusText="Permissão pronta. Toque em Instalar agora para atualizar por cima, sem desinstalar.";
                }
                updateScreen();
            }
        }catch(Exception ignored){}
    }
    private void fetchUpdateManifest(boolean startup){
        new Thread(()->{
            try{
                HttpURLConnection conn=(HttpURLConnection)new URL(UPDATE_MANIFEST_URL).openConnection();
                conn.setConnectTimeout(10000); conn.setReadTimeout(10000);
                BufferedReader br=new BufferedReader(new InputStreamReader(conn.getInputStream(),"UTF-8"));
                StringBuilder sb=new StringBuilder(); String line;
                while((line=br.readLine())!=null) sb.append(line);
                br.close(); conn.disconnect();
                String json=sb.toString();
                int remote=APP_VERSION_CODE; String apkUrl=""; String versionName="";
                java.util.regex.Matcher m=java.util.regex.Pattern.compile("\"versionCode\"\\s*:\\s*(\\d+)").matcher(json);
                if(m.find()) remote=Integer.parseInt(m.group(1));
                m=java.util.regex.Pattern.compile("\"versionName\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
                if(m.find()) versionName=m.group(1);
                m=java.util.regex.Pattern.compile("\"apkUrl\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
                if(m.find()) apkUrl=m.group(1);
                final int remoteVersion=remote; final String url=apkUrl;
                final String remoteName=versionName.isEmpty()?String.valueOf(remote):versionName;
                handler.post(()->{
                    if(remoteVersion>APP_VERSION_CODE && !url.isEmpty()){
                        pendingUpdateVersion=remoteVersion;
                        pendingUpdateName=remoteName;
                        pendingUpdateUrl=url;
                        // Na abertura avisa logo; se a pessoa já entrou numa partida,
                        // não interrompe o jogo no meio.
                        if(!startup || canShowUpdatePromptNow()) showUpdateAvailablePrompt();
                    } else if(!startup){
                        say(Speaker.NARRATOR,"Você já está na versão mais nova, versão dois mil e vinte e sete.");
                        showMenu(false);
                    }
                });
            }catch(Exception e){
                if(!startup) handler.post(()->showUpdateError("Não consegui verificar se tem atualização. Confira a internet e tente de novo.",false));
            }
        }).start();
    }
    private void checkForUpdateOnStartup(){
        if(startupUpdateCheckStarted||UPDATE_MANIFEST_URL.isEmpty()) return;
        startupUpdateCheckStarted=true;
        fetchUpdateManifest(true);
    }
    private void checkForUpdate(){
        if(UPDATE_MANIFEST_URL.isEmpty()){
            say(Speaker.NARRATOR,"Atualizar jogo. Você está na versão dois mil e vinte e sete.");
            say(Speaker.NARRATOR,"A atualização automática não conseguiu usar o endereço do jogo neste aparelho. Quando sair versão nova, este botão verifica, baixa e abre o instalador sozinho.");
            say(Speaker.NARRATOR,"Por enquanto, quando sair versão nova, é só instalar o arquivo novo por cima do antigo. Não precisa apagar o jogo e o nome do jogador continua salvo.");
            showMenu(false); return;
        }
        if(pendingUpdateVersion>APP_VERSION_CODE && !pendingUpdateUrl.isEmpty()){
            showUpdateAvailablePrompt();
            return;
        }
        say(Speaker.NARRATOR,"Verificando se tem versão nova do jogo. Aguarde um pouco.");
        fetchUpdateManifest(false);
    }
    private void finishBuiltName(){
        clearSpeech();
        if(builtName.trim().isEmpty()){ say(Speaker.NARRATOR,"Nome vazio. Coloque pelo menos uma letra com toque no centro."); scheduleIdleRepeat(); return; }
        String name=builtName.trim();
        if(name.equalsIgnoreCase("Kaua")||name.equalsIgnoreCase("Kauã")){
            builtName=""; state=State.MENU_PLAYER;
            say(Speaker.NARRATOR,"Esse nome é de um atleta dos elencos reais do jogo. Crie o seu próprio perfil com outro nome.");
            showMenu(false); return;
        }
        name=name.substring(0,1).toUpperCase()+name.substring(1).toLowerCase();
        savePlayerName(name);
        state=State.MENU_MODE;
        say(Speaker.NARRATOR,"Jogador atual salvo neste aparelho: "+playerName+". Agora escolha como jogar: com o seu nome de usuário ou escolher jogador real do elenco.");
        showMenu(false);
    }
    private void pauseGame(){
        if(state==State.PAUSED) return;
        stateBeforePause=state; state=State.PAUSED; pauseMatchClock(); clearSpeech();
        say(Speaker.NARRATOR,"Pausa. "+(stateBeforePause==State.ONLINE_MATCH?onlineScoreText():(myTeam!=null?scoreText()+". "+clockText()+".":""))+" Toque no centro para continuar. Toque na direita para voltar aos menus."+(stateBeforePause==State.ONLINE_MATCH?" Toque na esquerda para o chat de voz.":""));
        updateScreen();
    }

    private void startMatch(){
        requestMatchStart(this::startMatchNow,()->{
            if(botMatchActive){ botMatchActive=false; botPurposePending=false; state=State.ONLINE_MENU; showMenu(false); }
            else { state=State.MENU_SCENARIO; showMenu(false); }
        },botMatchActive?("partida com bot "+botName+" na sua mesa"):"partida offline");
    }
    private void startMatchNow(){
        handler.removeCallbacks(idleRepeat); stopMatchClock(); matchTimeExpired=false; myTeam=myPool().get(teamIndex); opponent=opponentPool().get(opponentIndex);
        myScore=0;oppScore=0;turn=0;half=1;playerTurnAttack=true;counterAttackMine=false;counterAttackOpp=false;practiceCounterAttack=false;counterChain=0;
        myThrowHistory=new int[3]; myDefenseHistory=new int[3];
        myGoalsStreak=0;oppGoalsStreak=0;timeoutUsedMy=false;timeoutUsedOpp=false;subsMy=0;subsOpp=0;
        myLineup=myTeam.starters.clone(); oppLineup=opponent.starters.clone();
        myBench.clear(); oppBench.clear();
        myBench.addAll(Arrays.asList(myTeam.reserves)); oppBench.addAll(Arrays.asList(opponent.reserves));
        // Quem você é em quadra: nome de usuário do perfil ou pessoa real escolhida do elenco.
        int playerSlot=-1;
        if(modeIndex==1&&!chosenPersonName.trim().isEmpty()){
            for(int i=0;i<3;i++) if(myLineup[i].name.equals(chosenPersonName)) playerSlot=i;
            if(playerSlot<0){
                for(int i=0;i<myBench.size();i++) if(myBench.get(i).name.equals(chosenPersonName)){
                    Player chosen=myBench.remove(i);
                    playerSlot=Math.min(i,2);
                    Player displaced=myLineup[playerSlot];
                    String[] slotPos={"ala esquerda","pivô","ala direita"};
                    myLineup[playerSlot]=new Player(chosen.name,chosen.number,slotPos[playerSlot]);
                    myBench.add(i,new Player(displaced.name,displaced.number,"reserva, "+slotPos[playerSlot]));
                    break;
                }
            }
            if(playerSlot<0){ modeIndex=0; chosenPersonName=""; }
        }
        if(playerSlot<0){
            for(int i=0;i<3;i++) if(myLineup[i].name.equals(playerName)) playerSlot=i;
        }
        if(playerSlot<0){
            // Perfil do aparelho entra preferencialmente de ala direita, sem apagar
            // um atleta real do elenco (ex.: Kauã continua no time dele normalmente).
            int[] preference={2,1,0};
            for(int i:preference) if(!myLineup[i].name.startsWith("Kauã")){ playerSlot=i; break; }
            if(playerSlot<0) playerSlot=2;
            String[] slotPos={"ala esquerda","pivô","ala direita"};
            myLineup[playerSlot]=new Player(playerName,myLineup[playerSlot].number,slotPos[playerSlot]);
        }
        soloMySlot=playerSlot; soloOppSlot=1;
        goalsByPlayer.clear(); announcedPlayers.clear();
        if(soloScenario){ announcedPlayers.add(myTeam.name+"|"+myLineup[soloMySlot].name); announcedPlayers.add(opponent.name+"|"+oppLineup[soloOppSlot].name); }
        else { for(Player pl:myLineup) announcedPlayers.add(myTeam.name+"|"+pl.name); for(Player pl:oppLineup) announcedPlayers.add(opponent.name+"|"+pl.name); }
        myThrowerRotation=playerSlot; oppThrowerRotation=soloScenario?soloOppSlot:random.nextInt(3);
        currentMyThrower=myLineup[playerSlot]; currentOppThrower=oppLineup[oppThrowerRotation];
        aiSkill=0.42+(opponent.strength-myTeam.strength)*0.008;
        aiSkill=clamp(aiSkill,0.34,0.72);
        state=State.BUSY; updateScreen(); crowdTalk(1400,false);
        say(Speaker.NARRATOR,"Competição, "+competitions[competitionIndex]+", categoria "+categoryName()+". Seu time, "+myTeam.name+". Adversário, "+opponent.name+". "+(modeIndex==1?"Você joga como "+activeName()+", pessoa real do elenco.":"Você joga com o seu nome de usuário, "+playerName+"."));
        if(botMatchActive) say(Speaker.PLAYER,"Bot "+botName+" na sua mesa"+", categoria "+botCategoryName+", nível "+botLevelNames[botLevel]+". "+botPhrase(false));
        say(Speaker.NARRATOR,"Começa a partida. Tempo da partida: "+matchDurationLabel()+". O relógio só liga depois do treinamentozinho. Toque com dois dedos para pausar. Na pausa, toque na direita para voltar aos menus.");
        if(soloScenario){
            say(Speaker.NARRATOR,"Jogar só com um: "+myLineup[soloMySlot].display()+", do "+myTeam.name+", em quadra sem companheiros, atacando e defendendo tudo.");
            say(Speaker.NARRATOR,"Do outro lado, só "+oppLineup[soloOppSlot].display()+", do "+opponent.name+", também sem companheiros. Técnico adversário: "+opponent.coach+", comandado pela inteligência artificial.");
        } else {
            say(Speaker.NARRATOR,"Aquecimento encerrado. Os três em quadra pelo "+myTeam.name+" são: "+joinPlayers(myLineup)+". "+activeName()+" está em quadra com dois companheiros. Banco de reservas: "+joinPlayers(myBench)+". Técnico: "+myTeam.coach+".");
            say(Speaker.NARRATOR,"Os três em quadra pelo "+opponent.name+" são: "+joinPlayers(oppLineup)+". Banco de reservas: "+joinPlayers(oppBench)+". Técnico: "+opponent.coach+", comandado pela inteligência artificial.");
        }
        say(Speaker.COACH,coachTip());
        handler.postDelayed(this::startPracticeAttack,3500);
    }

    private void startPracticeAttack(){
        if(state==State.PAUSED){ handler.postDelayed(this::startPracticeAttack,700); return; }
        clearSpeech(); state=State.PRACTICE_ATTACK; updateScreen();
        say(Speaker.NARRATOR,"Treino rápido antes da partida. Use fone de ouvido para ouvir esquerda e direita na defesa. Primeiro, atacar.");
        handler.postDelayed(()->refereeSilenceSequence(()->{ floorDrag(); say(Speaker.NARRATOR,"Sua vez de atacar. "+attackHowTo()); scheduleIdleRepeat(); },true),500);
    }
    private void startPracticeDefense(){
        clearSpeech(); practiceDefenseStep=0; state=State.BUSY; updateScreen();
        say(Speaker.NARRATOR,"Agora o treino de defesa, para diferenciar o lado pelo som. Use fone de ouvido: com fone, esquerda toca só no ouvido esquerdo e direita só no ouvido direito. Sem fone fica bem mais difícil.");
        say(Speaker.NARRATOR,"São três bolas de treino: primeiro esquerda, depois centro, depois direita. A bola do Bryan toca uma vez só, sozinha, para você diferenciar a esquerda e a direita pelo ouvido.");
        say(Speaker.NARRATOR,"Na defesa, a quadra tem posições numeradas de um a seis. Esquerda é posição um e dois. Centro é posição três e quatro. Direita é posição cinco e seis. O narrador e o técnico vão falar a posição. Por exemplo: bola na posição quatro.");
        handler.postDelayed(this::practiceDefenseCue,6000);
    }
    private String defenseSoundHint(int side){
        if(side==0) return "guizo só no ouvido esquerdo, som mais grave, ritmo lento e duas vibrações curtas";
        if(side==2) return "guizo só no ouvido direito, som mais agudo, ritmo rápido e três vibrações curtas";
        return "guizo nos dois ouvidos, som médio e uma vibração longa";
    }
    private void startPracticeCounterAttack(){
        if(state==State.PAUSED){ handler.postDelayed(this::startPracticeCounterAttack,700); return; }
        clearSpeech(); practiceCounterAttack=true; state=State.BUSY; updateScreen(); crowdTalk(800,true);
        say(Speaker.NARRATOR,"Treino de contra-ataque. Você acabou de defender e a defesa adversária está desarrumada. A torcida comemora, mas o árbitro pede silêncio.");
        say(Speaker.COACH,"Contra-ataque! Vai rápido no canto, antes que eles se arrumem!");
        handler.postDelayed(()->refereeSilenceSequence(()->{
            state=State.PRACTICE_ATTACK; updateScreen();
            say(Speaker.NARRATOR,"Agora! Deslize rápido para o lado para bola lisa, ou toque rápido no canto para bola quicada, para puxar o contra-ataque.");
            scheduleIdleRepeat();
        },true),3600);
    }
    private void practiceDefenseCue(){
        if(state==State.PAUSED){ handler.postDelayed(this::practiceDefenseCue,700); return; }
        clearSpeech(); state=State.BUSY; practiceDefenseSide=practiceDefenseOrder[practiceDefenseStep]; practiceDefenseType=practiceDefenseStep==1?1:0; defensePosition=positionForSide(practiceDefenseSide); updateScreen();
        say(Speaker.NARRATOR,"Bola de treino "+throwTypeName(practiceDefenseType)+" "+positionPhrase(practiceDefenseSide,defensePosition)+". Escute: "+(practiceDefenseType==0?"bola lisa deslizando e rolando sem parar na quadra":"bola quicada batendo na quadra, quique por quique")+", "+defenseSoundHint(practiceDefenseSide)+". Defender é do mesmo jeito: toque na "+sideName(practiceDefenseSide)+"!");
        say(Speaker.COACH,coachDefenseCall(practiceDefenseSide,defensePosition));
        duckUntil=System.currentTimeMillis()+2600; floorDrag(); defenseCue(practiceDefenseSide,2200,practiceDefenseType,1); vibrateSide(practiceDefenseSide);
        state=State.PRACTICE_DEFENSE; updateScreen();
    }
    private String join(String[] a){ return String.join(", ",a); }
    private double clamp(double v,double lo,double hi){ return Math.max(lo,Math.min(hi,v)); }
    private String sideName(int s){ return s==0?"esquerda":s==1?"centro":"direita"; }
    // Posições numeradas da quadra na defesa: esquerda 1-2, centro 3-4, direita 5-6.
    private int positionForSide(int side){ return side==0?(random.nextBoolean()?1:2):side==1?(random.nextBoolean()?3:4):(random.nextBoolean()?5:6); }
    private String positionWord(int pos){ String[] w={"","um","dois","três","quatro","cinco","seis"}; return w[Math.max(1,Math.min(6,pos))]; }
    private String positionPhrase(int side,int pos){
        if(pos==2||pos==3) return "entre a dois e a três, na "+sideName(side);
        if(pos==4||pos==5) return "entre a quatro e a cinco, no "+sideName(side);
        return "na "+sideName(side)+", na posição "+positionWord(pos);
    }
    private String coachDefenseCall(int side,int pos){
        if(side==0) return "Fecha a esquerda! Bola na posição "+positionWord(pos)+", entre a um e a dois. Deita pra esquerda!";
        if(side==2) return "Fecha a direita! Bola na posição "+positionWord(pos)+", entre a cinco e a seis. Deita pra direita!";
        return "Fecha o centro! Bola na posição "+positionWord(pos)+", entre a três e a quatro. Corpo no meio!";
    }
    private String coachAttackCall(){
        int weak=0; for(int i=1;i<3;i++) if(myThrowHistory[i]<myThrowHistory[weak]) weak=i;
        String[] calls={
            "Vai no canto da "+sideName(weak)+"! A defesa deles está aberta ali.",
            "Fecha a mão e solta rasteiro no canto. Sem pressa, escuta o silêncio da galeria.",
            "Varia o canto agora. Eles estão lendo o seu arremesso.",
            "Bola rente ao chão, no canto da "+sideName(weak)+". Confia e solta!"
        };
        return calls[random.nextInt(calls.length)];
    }
    // Garante que nenhum reserva arremesse/defenda sem anúncio prévio da entrada.
    private void announceIfNeeded(Player player,Team team){
        if(player==null||announcedPlayers.contains(team.name+"|"+player.name)) return;
        announcedPlayers.add(team.name+"|"+player.name);
        say(Speaker.NARRATOR,"Atenção: "+player.display()+" está em quadra pelo "+team.name+". Formação atual anunciada antes do lance.");
    }
    private String joinPlayers(Player[] players){
        StringBuilder b=new StringBuilder();
        for(int i=0;i<players.length;i++){ if(i>0)b.append("; "); b.append(players[i].display()); }
        return b.toString();
    }
    private String joinPlayers(List<Player> players){
        StringBuilder b=new StringBuilder();
        for(int i=0;i<players.size();i++){ if(i>0)b.append("; "); b.append(players.get(i).display()); }
        return b.toString();
    }
    private void addGoal(Player player){ goalsByPlayer.put(player.name,goalsByPlayer.getOrDefault(player.name,0)+1); }
    private void substitute(boolean mine){
        if(soloScenario) return; // cenário só com a pessoa escolhida: sem substituição
        Player[] lineup=mine?myLineup:oppLineup;
        List<Player> bench=mine?myBench:oppBench;
        if(bench.isEmpty()) return;
        int outIndex;
        if(mine){
            // O jogador atual fica em quadra; sai um companheiro e entra reserva nomeado.
            outIndex=random.nextInt(3);
            if(lineup[outIndex].name.equals(activeName())) outIndex=(outIndex+1)%3;
        } else outIndex=random.nextInt(3);
        Player out=lineup[outIndex];
        Player in=bench.remove(0);
        // Reserva assume a posição de quem saiu, mantendo três em quadra.
        Player entering=new Player(in.name,in.number,out.position);
        lineup[outIndex]=entering;
        bench.add(new Player(out.name,out.number,"reserva, "+out.position));
        whistle(1);
        announcedPlayers.add((mine?myTeam.name:opponent.name)+"|"+entering.name);
        sayRefereeCommand("Substitution.",VoiceBank.REFEREE_SUBSTITUTION);
        say(Speaker.NARRATOR,"Partida pausada para substituição. Cronômetro parado.");
        say(Speaker.NARRATOR,"Substituição no "+(mine?myTeam.name:opponent.name)+". Sai "+out.display()+". Entra "+entering.display()+", assumindo a posição de "+entering.position+". Nova formação em quadra: "+joinPlayers(lineup)+".");
        say(Speaker.NARRATOR,"Substituição anunciada com calma. Agora a partida continua.");
    }

    private void nextTurn(){
        if(state==State.FINISHED) return;
        if(state==State.PAUSED){ handler.postDelayed(this::nextTurn,700); return; }
        startMatchClock();
        if(turn>=totalTurns || Math.abs(myScore-oppScore)>=10){ finishMatch(); return; }
        if(turn==12 && half==1 && matchHalvesFor(matchDurationIndex)==2 && !matchIntervalAnnounced){
            half=2; matchClockHalf=2; matchIntervalAnnounced=true; state=State.BUSY; whistleLong(2); crowd(1500);
            say(Speaker.NARRATOR,"Fim do primeiro tempo. Intervalo entre os tempos. "+scoreText()+". Troca de lado das equipes. Mesa de controle confirma o placar."); sayRefereeCommand("Equipment check.",VoiceBank.REFEREE_EQUIPMENT_CHECK); say(Speaker.NARRATOR,"Árbitro confere vendas e equipamentos antes do segundo tempo. Relógio congelado no intervalo.");
            maybeSubstitutions(true);
            // Segundo tempo com relógio cheio depois do intervalo.
            handler.removeCallbacks(matchClockTimeout);
            matchClockRemainingMs=matchHalfSecondsFor(matchDurationIndex)*1000L;
            matchClockDeadlineAt=System.currentTimeMillis()+4500+matchClockRemainingMs;
            handler.postDelayed(matchClockTimeout,4500+matchClockRemainingMs);
            handler.postDelayed(this::nextTurn,4500); turn++; return;
        }
        adaptDifficulty();
        if(aiCoachDecisions()){
            // Partida parada: só continua depois do anúncio completo da substituição.
            state=State.BUSY; updateScreen();
            handler.postDelayed(this::continueTurn,4200);
            return;
        }
        continueTurn();
    }
    private void continueTurn(){
        if(state==State.FINISHED) return;
        if(state==State.PAUSED){ handler.postDelayed(this::continueTurn,700); return; }
        if(playerTurnAttack){
            state=State.BUSY; updateScreen(); clearSpeech();
            currentMyThrower=soloScenario?myLineup[soloMySlot]:myLineup[myThrowerRotation%3]; myThrowerRotation++;
            announceIfNeeded(currentMyThrower,myTeam);
            // Ataque vale na hora, com fala curta: arremesso rápido como antes.
            floorDrag(); state=State.ATTACK; vibrate(60); updateScreen();
            say(Speaker.NARRATOR,"Sua vez de atacar com "+currentMyThrower.name+". Toque ou deslize.");
            scheduleIdleRepeat();
        } else {
            state=State.BUSY; updateScreen(); clearSpeech();
            currentOppThrower=soloScenario?oppLineup[soloOppSlot]:oppLineup[oppThrowerRotation%3]; oppThrowerRotation++;
            announceIfNeeded(currentOppThrower,opponent);
            say(Speaker.NARRATOR,"Vez do "+opponent.name+" atacar, com "+currentOppThrower.name+". Prepare para defender.");
            // Ritmo normal: primeiro o anúncio, depois UMA bola sozinha.
            handler.postDelayed(this::aiAttack,1900);
        }
    }

    private void adaptDifficulty(){
        int diff=myScore-oppScore;
        double target=(botMatchActive?(botLevel==0?0.34:botLevel==1?0.54:0.74):0.42)+(opponent.strength-myTeam.strength)*0.008 - diff*0.025 + (myGoalsStreak-oppGoalsStreak)*0.015;
        aiSkill += (clamp(target,0.30,0.78)-aiSkill)*0.35;
    }

    private boolean aiCoachDecisions(){
        boolean substituted=false;
        // IA do tecnico adversario: tempo e substituicao conforme momento.
        if(!timeoutUsedOpp && oppGoalsStreak>=2 && turn>4){
            timeoutUsedOpp=true; whistleLong(1); sayRefereeCommand("Time out.",VoiceBank.REFEREE_TIME_OUT); substituted=true;
            say(Speaker.NARRATOR,"Partida parada para o time out. Cronômetro parado. Tempo técnico pedido pelo "+opponent.name+".");
        }
        if(!soloScenario && subsOpp<3 && (myGoalsStreak>=2 || (turn>16 && myScore>oppScore)) && random.nextDouble()<0.55){
            subsOpp++; substitute(false); substituted=true;
            say(Speaker.COMMENTATOR,"O técnico adversário muda a marcação com o banco de reservas.");
        }
        if(!timeoutUsedMy && oppGoalsStreak>=2 && turn>4 && random.nextDouble()<0.7){
            timeoutUsedMy=true; whistleLong(1); sayRefereeCommand("Time out.",VoiceBank.REFEREE_TIME_OUT); substituted=true;
            say(Speaker.NARRATOR,"Partida parada para o time out. Cronômetro parado."); say(Speaker.COACH,"Tempo técnico nosso. Respira, "+activeName()+". "+coachTip());
        }
        if(maybeSubstitutions(false)) substituted=true;
        return substituted;
    }
    private boolean maybeSubstitutions(boolean halftime){
        if(!soloScenario && subsMy<3 && (halftime || oppGoalsStreak>=2) && random.nextDouble()<(halftime?0.8:0.35)){
            subsMy++; substitute(true); return true;
        }
        return false;
    }

    private String coachTip(){
        int weak=0; for(int i=1;i<3;i++) if(myThrowHistory[i]<myThrowHistory[weak]) weak=i;
        String[] tips={
            "Escuta o guizo até o fim e só deita quando tiver certeza do lado.",
            "Varie o canto do arremesso. A defesa adversária está lendo seu padrão.",
            "Arremesso rasteiro e forte no canto costuma passar por baixo da defesa.",
            "Se a galeria fizer barulho, espera o árbitro pedir silêncio. Quiet please é sagrado.",
            "Você está bem em quadra. Quando der, gira o corpo e solta a bola rente ao chão.",
            "O canto menos usado por você hoje é a "+sideName(weak)+". Pode surpreender por ali."
        };
        return tips[random.nextInt(tips.length)];
    }

    private String narratorGoal(boolean mine,String team){
        // v19: sempre a mesma frase clara, para não confundir de quem foi o gol.
        if(mine) return "Gol seu! Gol do "+team+"! É gol do seu time! A galeria explode!";
        return "Gol do adversário. Gol do "+team+". Não foi gol seu. Silêncio na quadra.";
    }
    private String goalScoreRepeat(){ return " Placar: "+scoreText()+". Repito o placar: "+scoreText()+"."; }
    private String commentatorLine(){
        String[] lines={
            "Comentário: o jogo está muito tático, cada arremesso muda o desenho da defesa.",
            "Comentário: a leitura do guizo está decidindo a partida.",
            "Comentário: quem variar o canto vai levar vantagem nessa reta.",
            "Comentário: defesa corporal bem treinada, mas o canto continua sendo o caminho.",
            "Comentário: a inteligência artificial do adversário está ajustando a marcação a cada lance."
        };
        return lines[random.nextInt(lines.length)];
    }

    private void startMyCounterAttack(Player defender){
        if(state==State.PAUSED){ handler.postDelayed(()->startMyCounterAttack(defender),2200); return; }
        if(state==State.FINISHED) return;
        counterAttackMine=true; counterAttackOpp=false; counterChain++;
        counterAttackStartedAt=System.currentTimeMillis();
        currentMyThrower=defender; announceIfNeeded(defender,myTeam);
        state=State.BUSY; updateScreen(); crowdTalk(900,true); vibratePattern(new long[]{0,60,50,60,50,110});
        say(Speaker.COACH,"Contra-ataque! "+defender.name+" puxou a bola! Vai rápido no canto!");
        counterAttackStartedAt=System.currentTimeMillis();
        state=State.ATTACK; updateScreen(); vibrate(60);
        say(Speaker.NARRATOR,"Agora! Toque ou deslize rápido para contra-atacar.");
        scheduleIdleRepeat();
        handler.postDelayed(new Runnable(){
            @Override public void run(){
            if(state==State.ATTACK && counterAttackMine && System.currentTimeMillis()-counterAttackStartedAt<6500){
                handler.postDelayed(this,1200); return;
            }
            if(state==State.ATTACK && counterAttackMine && System.currentTimeMillis()-counterAttackStartedAt>=6500){
                counterAttackMine=false;
                say(Speaker.NARRATOR,"Você demorou e a defesa do "+opponent.name+" se arrumou. Contra-ataque virou ataque normal. Toque na esquerda, no centro ou na direita.");
                say(Speaker.COACH,"Sem pressa agora. Escolhe o canto e solta rasteiro.");
                scheduleIdleRepeat(); updateScreen();
            }
            }
        },6600);
    }
    private void startOppCounterAttack(Player defender){
        if(state==State.PAUSED){ handler.postDelayed(()->startOppCounterAttack(defender),2200); return; }
        if(state==State.FINISHED) return;
        counterAttackOpp=true; counterAttackMine=false; counterChain++;
        currentOppThrower=defender; announceIfNeeded(defender,opponent);
        playerTurnAttack=false; state=State.BUSY; updateScreen(); crowdTalk(900,true); vibratePattern(new long[]{0,110,50,60,50,60});
        say(Speaker.NARRATOR,"Contra-ataque do "+opponent.name+"! "+defender.display()+" defendeu e puxou rápido, com a sua defesa desarrumada. Prepare para defender!");
        say(Speaker.COACH,"Volta rápido pra defesa! Escuta o guizo e a posição!");
        handler.postDelayed(this::aiAttack,1900);
    }
    private void playerAttack(int zone){
        touchFeedback(); handler.removeCallbacks(idleRepeat);
        state=State.BUSY; myThrowHistory[zone]++; clearSpeech();
        String type=throwTypeName(throwType);
        final boolean wasCounter=counterAttackMine;
        final long counterElapsed=wasCounter?System.currentTimeMillis()-counterAttackStartedAt:0;
        counterAttackMine=false;
        final Player thrower=currentMyThrower!=null?currentMyThrower:myLineup[2];
        final Player defender=oppDefenderAt(zone); announceIfNeeded(thrower,myTeam); announceIfNeeded(defender,opponent);
        floorDrag(); final int ballMs=throwForce==2?650:throwForce==0?1100:850; ballSound(zone,ballMs,throwType,throwForce);
        handler.postDelayed(()->say(Speaker.NARRATOR,(wasCounter?"Contra-ataque! ":"")+"Arremessou "+type+" para a "+sideName(zone)+"."),1950);
        handler.postDelayed(()->{
            double readBonus=myThrowHistory[zone]*0.035;
            double counterBonus=wasCounter?(counterElapsed<=3500?0.20:0.12):0.0;
            double goalChance=clamp(0.62-aiSkill*0.42-readBonus+attackForceBonus+counterBonus+(myTeam.strength-opponent.strength)*0.004,0.18,0.86);
            double roll=random.nextDouble();
            double foulChance=(wasCounter?0.025:0.045)+(throwForce==2?0.025:throwForce==0?-0.015:0.0);
            if(roll<foulChance){
                whistleLong(1); say(Speaker.REFEREE,random.nextBoolean()?"High ball.":"Long ball.");
                say(Speaker.NARRATOR,"Falta de "+thrower.display()+". Penalidade marcada pelo árbitro. A defesa de "+defender.name+" respira.");
                oppGoalsStreak=0;
            } else if(roll<foulChance+goalChance){
                myScore++; myGoalsStreak++; oppGoalsStreak=0; goalSound(true); addGoal(thrower);
                say(Speaker.NARRATOR,narratorGoal(true,myTeam.name)+(wasCounter?" Gol de contra-ataque de ":" Gol de ")+thrower.display()+" com "+forceName(throwForce)+"! "+defender.name+" não alcançou."+goalScoreRepeat());
                say(Speaker.PLAYER,botMatchActive?botPhrase(false):"Vamos! É nosso!");
                if(random.nextDouble()<0.45) say(Speaker.COMMENTATOR,commentatorLine());
            } else if(roll<foulChance+goalChance+(throwForce==2?0.13:0.10)){
                postClang();
                say(Speaker.NARRATOR,"Na trave! O arremesso de "+thrower.name+" bate na trave e sai. "+defender.name+" só ouviu a bola passar!");
                myGoalsStreak=0;
            } else if(roll<foulChance+goalChance+(throwForce==2?0.23:throwForce==0?0.15:0.18)){
                ballOut(zone);
                say(Speaker.NARRATOR,"Bola fora. O arremesso de "+thrower.name+" passou raspando o gol de nove metros, defendido por "+defender.name+".");
                myGoalsStreak=0;
            } else {
                bodyThud(); crowd(900);
                say(Speaker.NARRATOR,"Defesa com o corpo de "+defender.display()+", do "+opponent.name+"! Ele leu o arremesso com "+forceName(throwForce)+" de "+thrower.name+" e fechou a "+sideName(zone)+".");
                say(Speaker.COACH,coachTip()); myGoalsStreak=0;
                if(counterChain<2 && random.nextDouble()<0.55){
                    handler.postDelayed(()->startOppCounterAttack(defender),2200);
                    return;
                }
            }
            if(wasCounter) playerTurnAttack=true;
            counterChain=0;
            endTurn();
        },throwForce==2?2050:throwForce==0?2350:2200);
    }

    private int aiChooseThrowSide(){
        // IA escolhe lado explorando onde Kauã menos defende e variando padrao.
        double[] w=new double[3];
        for(int i=0;i<3;i++) w[i]=1.0+aiSkill*1.4-myDefenseHistory[i]*0.22+random.nextDouble()*0.7;
        double sum=w[0]+w[1]+w[2], r=random.nextDouble()*sum;
        for(int i=0;i<3;i++){ r-=w[i]; if(r<=0) return i; }
        return 1;
    }

    private void aiAttack(){
        if(state==State.FINISHED) return;
        if(state==State.PAUSED){ handler.postDelayed(this::aiAttack,700); return; }
        defenseSide=aiChooseThrowSide(); defensePosition=positionForSide(defenseSide);
        double fr=random.nextDouble(); oppThrowForce=fr<0.28?0:(fr<0.72?1:2);
        oppThrowType=random.nextBoolean()?0:1;
        String type=throwTypeName(oppThrowType);
        // Correção anti-travamento 2 (Kauã: mesmo problema): defesa vale
        // NA HORA, sem esperar árbitro, fala longa nem guizo atrasado.
        // Bola toca já, anúncio curto primeiro, toque aceito desde já.
        announceIfNeeded(currentOppThrower,opponent);
        state=State.DEFENSE_WAIT; updateScreen(); startDefenseTimer(0);
        clearSpeech();
        duckUntil=System.currentTimeMillis()+2800; floorDrag();
        defenseCue(defenseSide,oppThrowForce==2?1800:oppThrowForce==0?2600:2200,oppThrowType,oppThrowForce);
        vibrateSide(defenseSide);
        // Bola soa primeiro, sozinha; o anúncio vem logo depois para a voz
        // não cobrir o guizo (toque já vale desde o começo do lance).
        handler.postDelayed(()->{ if(state==State.DEFENSE_WAIT) say(Speaker.NARRATOR,"Defenda! Bola "+positionPhrase(defenseSide,defensePosition)+"! Toque na "+sideName(defenseSide)+"!"); },1550);
    }
    private void startDefenseTimer(){
        // Retomando da pausa: toca a bola UMA vez de novo, depois do aviso.
        handler.postDelayed(()->{ if(state==State.DEFENSE_WAIT){ defenseCue(defenseSide,2000,oppThrowType,oppThrowForce); vibrateSide(defenseSide); } },1400);
        startDefenseTimer(1400);
    }
    private void startDefenseTimer(long extraMs){
        final long windowMs=extraMs+(counterAttackOpp?7000:9000)+(oppThrowForce==2?-1200:oppThrowForce==0?1200:0);
        defenseDeadline=System.currentTimeMillis()+windowMs;
        // Correção de Kauã (18/12/2026): UMA bola só por arremesso. Antes o
        // sinal de defesa repetia a bola em 1,7 s, 2,9 s e 5,6 s e parecia
        // duas bolas ao mesmo tempo, confundindo a defesa. Agora, se ainda
        // não defendeu, só um lembrete falado, sem bola nem piado por cima.
        handler.postDelayed(()->{
            if(state==State.DEFENSE_WAIT) say(Speaker.NARRATOR,"Defenda! Bola "+positionPhrase(defenseSide,defensePosition)+"! Toque na "+sideName(defenseSide)+"!");
        },extraMs+4600);
        handler.postDelayed(()->{
            if(state==State.DEFENSE_WAIT && System.currentTimeMillis()>=defenseDeadline){
                defenseCueSeq++; state=State.BUSY; oppScore++; oppGoalsStreak++; myGoalsStreak=0; goalSound(false); clearSpeech(); addGoal(currentOppThrower);
                say(Speaker.NARRATOR,narratorGoal(false,opponent.name)+(counterAttackOpp?" Gol de contra-ataque de ":" Gol de ")+currentOppThrower.display()+". A bola foi "+positionPhrase(defenseSide,defensePosition)+" e "+myDefenderAt(defenseSide).name+" não chegou a tempo."+goalScoreRepeat());
                counterAttackOpp=false; counterChain=0;
                endTurn();
            }
        },windowMs+100);
    }

    private void playerDefend(int zone){
        defenseCueSeq++; touchFeedback(); state=State.BUSY; myDefenseHistory[zone]++; clearSpeech();
        final Player defender=myDefenderAt(zone);
        final Player thrower=currentOppThrower!=null?currentOppThrower:oppLineup[1];
        boolean breakthrough=zone==defenseSide&&oppThrowForce==2&&random.nextDouble()<0.16;
        if(zone==defenseSide&&!breakthrough){
            bodyThud(); handler.postDelayed(()->crowdTalk(1300,true),320);
            say(Speaker.NARRATOR,"Defesa espetacular de "+defender.display()+" "+positionPhrase(defenseSide,defensePosition)+"! "+(female()?"Ela":"Ele")+" parou o arremesso de "+thrower.name+" com o corpo, bola dominada!");
            say(Speaker.PLAYER,"Aqui não passa!");
            oppGoalsStreak=0;
            if(counterChain<2){
                counterAttackOpp=false;
                handler.postDelayed(()->startMyCounterAttack(defender),2200);
                return;
            }
        } else {
            double saveChance=clamp(0.30-aiSkill*0.18+(oppThrowForce==0?0.14:oppThrowForce==2?-0.10:0.0),0.04,0.45);
            if(random.nextDouble()<saveChance){
                bodyThud(); crowd(1000);
                say(Speaker.NARRATOR,defender.name+" se estica "+(female()?"toda":"todo")+" e salva no limite o arremesso de "+thrower.name+"! A bola bate no corpo e sai!");
                oppGoalsStreak=0;
                if(counterChain<2){
                    counterAttackOpp=false;
                    final Player counterDefender=myDefenderAt(defenseSide);
                    handler.postDelayed(()->startMyCounterAttack(counterDefender),2200);
                    return;
                }
            } else {
                oppScore++; oppGoalsStreak++; myGoalsStreak=0; goalSound(false); addGoal(thrower);
                say(Speaker.NARRATOR,narratorGoal(false,opponent.name)+(breakthrough?" A bola forte furou a defesa! ":" ")+(counterAttackOpp?" Gol de contra-ataque de ":" Gol de ")+thrower.display()+". A bola foi "+positionPhrase(defenseSide,defensePosition)+", onde estava "+myDefenderAt(defenseSide).name+", e a defesa foi para a "+sideName(zone)+", com "+defender.name+"."+goalScoreRepeat());
                if(botMatchActive) say(Speaker.PLAYER,botPhrase(true));
                say(Speaker.COACH,coachTip());
            }
        }
        counterAttackOpp=false; counterChain=0;
        endTurn();
    }

    private void endTurn(){
        turn++; playerTurnAttack=!playerTurnAttack; updateScreen();
        if(random.nextDouble()<0.16){
            boolean myFoul=random.nextBoolean();
            Player foulPlayer=soloScenario?(myFoul?myLineup[soloMySlot]:oppLineup[soloOppSlot]):(myFoul?myLineup[random.nextInt(3)]:oppLineup[random.nextInt(3)]);
            String[] fouls={"Noise. Barulho da galeria durante o arremesso.","Ten seconds. "+foulPlayer.name+" demorou para devolver a bola.","Long ball. O arremesso de "+foulPlayer.name+" não tocou na área certa.","Technical."};
            int foulIndex=random.nextInt(fouls.length);
            whistleLong(1);
            if(foulIndex==3) sayRefereeCommand("Technical.",VoiceBank.REFEREE_TECHNICAL);
            else say(Speaker.REFEREE,fouls[foulIndex]);
            say(Speaker.NARRATOR,(foulIndex==0?"Árbitro marca falta de barulho da galeria.":foulIndex==3?"Árbitro marca falta técnica contra o "+(myFoul?myTeam.name:opponent.name)+".":"Falta de "+foulPlayer.display()+", do "+(myFoul?myTeam.name:opponent.name)+".")+" Árbitro organiza a quadra. Cronômetro parado pela mesa de controle.");
        }
        say(Speaker.NARRATOR,"Placar: "+scoreText()+".");
        handler.postDelayed(this::nextTurn,2700);
    }

    private void finishMatch(){
        if(state==State.FINISHED) return;
        stopMatchClock();
        state=State.FINISHED; whistleLong(3); handler.postDelayed(()->crowd(2400),900); updateScreen();
        String result=myScore>oppScore?"Vitória do "+myTeam.name+"! "+activeName()+" decide a partida!":myScore<oppScore?"Vitória do "+opponent.name+". Jogo duro, "+activeName()+" lutou até o fim.":"Empate! Jogo equilibrado do começo ao fim.";
        if(Math.abs(myScore-oppScore)>=10) say(Speaker.NARRATOR,"Mercy rule. Diferença de dez gols, partida encerrada.");
        say(Speaker.NARRATOR,"Fim de partida de "+competitions[competitionIndex]+", categoria "+categoryName()+". "+result+" Placar final: "+scoreText()+".");
        String topScorer=""; int topGoals=0;
        for(Map.Entry<String,Integer> e: goalsByPlayer.entrySet()) if(e.getValue()>topGoals){topGoals=e.getValue();topScorer=e.getKey();}
        if(topGoals>0) say(Speaker.NARRATOR,"Artilheiro da partida: "+topScorer+", com "+topGoals+(topGoals==1?" gol.":" gols."));
        say(Speaker.COMMENTATOR,soloScenario?"Comentário final: foi um contra um, só com um de cada lado, atacando e defendendo tudo.":"Comentário final: os três jogadores de cada lado participaram dos lances, com reservas entrando e a inteligência artificial adaptando o adversário ao seu jogo.");
        say(Speaker.NARRATOR,"Toque em qualquer lugar da tela. Antes dos menus, aparece o aviso escrito para reativar o TalkBack.");
    }

    // Sons sintetizados offline, pensados para parecer quadra de verdade:
    // apito com trinado, guizo metálico rolando, corpo, trave, rede, torcida e buzina.
    // Correção do som da bola sumindo (Kauã, 18/12/2026): antes cada som
    // criava um AudioTrack com buffer do tamanho inteiro do áudio, escrevia
    // tudo ANTES de tocar (write em MODE_STREAM pode travar esperando espaço
    // que nunca libera) e dezenas de tracks/threads simultâneos (torcida,
    // arrasto, guizo, piados, árbitro) estouravam o limite do aparelho; o
    // track novo nascia sem inicializar e a bola simplesmente não aparecia.
    // Agora: buffer pequeno do sistema, play() primeiro, escrita em partes
    // enquanto toca, e teto de sons de fundo simultâneos. Bola/guizo/piado
    // de defesa têm prioridade e nunca são descartados pelo teto.
    private final java.util.concurrent.atomic.AtomicInteger activeTracks=new java.util.concurrent.atomic.AtomicInteger();
    private void playBuffer(final short[] buf){ playBuffer(buf,false); }
    private void playBuffer(final short[] buf,final boolean priority){
        if(buf==null||buf.length==0) return;
        if(!priority && activeTracks.get()>=8) return; // fundo cede lugar para a bola
        new Thread(()->{
            AudioTrack track=null;
            activeTracks.incrementAndGet();
            try{
            int minBuf=AudioTrack.getMinBufferSize(44100,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT);
            track=new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(44100).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                .setBufferSizeInBytes(Math.max(minBuf>0?minBuf:8192,16384)).build();
            if(track.getState()!=AudioTrack.STATE_INITIALIZED){ track.release(); track=null; return; }
            track.play();
            int off=0;
            while(off<buf.length){
                int n=track.write(buf,off,Math.min(4096,buf.length-off));
                if(n<=0) break;
                off+=n;
            }
            try{Thread.sleep(280);}catch(Exception ignored){}
            try{track.stop();}catch(Exception ignored){}
            }catch(Exception ignored){
            }finally{ activeTracks.decrementAndGet(); try{ if(track!=null) track.release(); }catch(Exception ignored){} }
        }).start();
    }
    // MediaPlayer do jeito certo: atributos ANTES de preparar. Com
    // MediaPlayer.create() o player já vem preparado e setAudioAttributes
    // depois pode falhar/ser ignorado conforme o aparelho, e a gravação da
    // bola não tocava. Aqui monta, prepara e só então quem chamou dá play.
    private MediaPlayer createRawPlayer(int res,int contentType) throws Exception{
        MediaPlayer mp=new MediaPlayer();
        try{
            mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(contentType).build());
            AssetFileDescriptor afd=getResources().openRawResourceFd(res);
            if(afd==null){ mp.release(); return null; }
            mp.setDataSource(afd.getFileDescriptor(),afd.getStartOffset(),afd.getLength());
            afd.close();
            mp.prepare();
            return mp;
        }catch(Exception e){ try{mp.release();}catch(Exception ignored){} throw e; }
    }
    private short clampSample(double v){ return (short)Math.max(-32767,Math.min(32767,v)); }
    private void vibratePattern(long[] pattern){
        if(!vibrationEnabled) return;
        try{
            Vibrator v=(Vibrator)getSystemService(Context.VIBRATOR_SERVICE);
            if(v!=null) v.vibrate(VibrationEffect.createWaveform(pattern,-1));
        }catch(Exception ignored){}
    }
    private void tone(double freq,int ms,float left,float right,double noiseMix){
        int rate=44100,count=rate*ms/1000; short[] buf=new short[count*2]; Random rnd=new Random();
        for(int i=0;i<count;i++){
            double t=(double)i/rate;
            double env=Math.min(1.0,i/(rate*0.01))*Math.max(0.0,1.0-(double)i/count);
            double s=Math.sin(2*Math.PI*freq*t)*(1-noiseMix)+(rnd.nextDouble()*2-1)*noiseMix;
            short v=clampSample(s*env*22000);
            buf[i*2]=clampSample(v*left); buf[i*2+1]=clampSample(v*right);
        }
        playBuffer(buf);
    }
    private void whistleSound(boolean longWhistle){
        // Apito de verdade (gravação real em ginásio, SpliceSound, CC0),
        // curto para pedir silêncio/Play e longo para falta/fim. Se o
        // arquivo não tocar, cai no apito sintetizado de reserva.
        try{
            MediaPlayer mp=createRawPlayer(longWhistle?R.raw.referee_whistle_long:R.raw.referee_whistle_short,AudioAttributes.CONTENT_TYPE_SONIFICATION);
            if(mp!=null){
                mp.setVolume(0.88f*refereeVolumeFactor(),0.88f*refereeVolumeFactor()); // árbitro um pouquinho mais baixo, sem sumir
                mp.setOnCompletionListener(m->{ try{m.release();}catch(Exception ignored){} });
                mp.setOnErrorListener((m,a,b)->{ try{m.release();}catch(Exception ignored){} return true; });
                mp.start(); vibrate(longWhistle?110:55); return;
            }
        }catch(Exception ignored){}
        whistleSynth(longWhistle);
    }
    private void whistleSynth(boolean longWhistle){
        int rate=44100,ms=longWhistle?900:390,count=rate*ms/1000;
        short[] buf=new short[count*2]; Random rnd=new Random(7);
        double phase=0;
        for(int i=0;i<count;i++){
            double t=(double)i/rate;
            double freq=2280+210*Math.sin(2*Math.PI*29*t)+60*Math.sin(2*Math.PI*7*t);
            phase+=2*Math.PI*freq/rate;
            double trill=0.58+0.42*Math.sin(2*Math.PI*34*t);
            double attack=Math.min(1.0,i/(rate*0.018));
            double release=Math.min(1.0,(count-i)/(rate*0.07));
            double env=attack*release;
            double s=(Math.sin(phase)*0.82+Math.sin(phase*2.01)*0.18)*trill+(rnd.nextDouble()*2-1)*0.16;
            short v=clampSample(s*env*19000*refereeVolumeFactor()); // apito um pouquinho mais baixo, sem sumir
            buf[i*2]=v; buf[i*2+1]=v;
        }
        playBuffer(buf); vibrate(longWhistle?110:55);
    }
    private void whistle(int times){ for(int i=0;i<times;i++) handler.postDelayed(()->whistleSound(false),i*470); }
    private void whistleLong(int times){ for(int i=0;i<times;i++) handler.postDelayed(()->whistleSound(true),i*1010); }
    // Igual à vida real: torcida falando, árbitro para o jogo, pede silêncio
    // com "Quiet please", a galeria cala até o silêncio de verdade, e só
    // então apito e "Play!". Às vezes a torcida faz barulho, o árbitro
    // interrompe, manda fazer silêncio e retoma.
    private void refereeSilenceSequence(Runnable afterPlay,boolean quick){
        // Jogo rolando (pedido de Kauã): silêncio rápido e já arremessa, sem parar entre lances.
        // Só para de verdade em gol, falta, substituição anunciada e fim de tempo/partida.
        if(state==State.PAUSED){ handler.postDelayed(()->refereeSilenceSequence(afterPlay,quick),500); return; }
        crowdTalk(450,false);
        // Corte real da CBDV aprovado por Kauã: "Quiet please", apito e
        // "Play" juntinhos num áudio só (2,5 s; apito por volta de 1,5 s e
        // "Play" por volta de 2,0 s). Sem o arquivo, cai na voz atual do
        // árbitro falando o comando, sem travar o jogo.
        long clipAt=430;
        if(random.nextDouble()<0.06){
            handler.postDelayed(()->{ whistleSound(false); vibratePattern(new long[]{0,55,70,90}); },280);
            handler.postDelayed(()->{ crowdTalk(600,true); },1250);
            handler.postDelayed(()->{ whistleSound(false); whistleSound(false); },1650);
            clipAt=1950;
        }
        final long at=clipAt;
        handler.postDelayed(()->{ if(state==State.ONLINE_MATCH) playRefereeCbdvDirect(); else sayRefereeCommand("Quiet please. Play!",VoiceBank.REFEREE_QUIET_APITO_PLAY); },at);
        handler.postDelayed(this::crowdHush,at+420);
        handler.postDelayed(()->vibratePattern(new long[]{0,55,70,90}),at+1500);
        handler.postDelayed(afterPlay,at+2400);
    }
    private void refereePlay(){
        refereeSilenceSequence(()->{},false);
    }
    private void refereePlay(Runnable afterPlay){
        refereeSilenceSequence(afterPlay,false);
    }
    private void horn(){
        int rate=44100,ms=950,count=rate*ms/1000; short[] buf=new short[count*2];
        for(int i=0;i<count;i++){
            double t=(double)i/rate;
            double env=Math.min(1.0,i/(rate*0.025))*Math.min(1.0,(count-i)/(rate*0.16));
            double s=Math.sin(2*Math.PI*196*t)*0.55+Math.sin(2*Math.PI*392*t)*0.30+Math.sin(2*Math.PI*588*t)*0.15;
            short v=clampSample(s*env*23500*crowdVolumeFactor()); buf[i*2]=v; buf[i*2+1]=v;
        }
        playBuffer(buf); vibratePattern(new long[]{0,180,70,260});
    }
    private void crowd(int ms){
        int rate=44100,count=rate*ms/1000; short[] buf=new short[count*2]; Random rnd=new Random();
        double lpL=0,lpR=0;
        for(int i=0;i<count;i++){
            double p=(double)i/count;
            double env=Math.sin(Math.PI*Math.min(1,p))*0.75+0.25;
            double nL=rnd.nextDouble()*2-1,nR=rnd.nextDouble()*2-1;
            lpL+=0.055*(nL-lpL); lpR+=0.055*(nR-lpR);
            double clap=(rnd.nextDouble()<0.0016)?(rnd.nextDouble()*1.4-0.7):0;
            double duck=System.currentTimeMillis()<duckUntil?0.30:1.0;
            buf[i*2]=clampSample((lpL*1.55+clap)*env*19000*duck*crowdVolumeFactor());
            buf[i*2+1]=clampSample((lpR*1.55+clap*0.8)*env*19000*duck*crowdVolumeFactor());
        }
        playBuffer(buf);
    }
    private void crowdHush(){
        // Galeria abaixando até silêncio de verdade: murmúrio e "shhh" sumindo.
        int rate=44100,ms=1500,count=rate*ms/1000; short[] buf=new short[count*2]; Random rnd=new Random();
        double lpL=0,lpR=0,prev=0;
        for(int i=0;i<count;i++){
            double p=(double)i/count;
            double env=Math.pow(1-p,3.0);
            double n=rnd.nextDouble()*2-1;
            lpL+=0.035*((rnd.nextDouble()*2-1)-lpL);
            lpR+=0.035*((rnd.nextDouble()*2-1)-lpR);
            double shh=(n-prev)*0.16; prev=n;
            buf[i*2]=clampSample((lpL*1.35+shh)*env*16500*crowdVolumeFactor());
            buf[i*2+1]=clampSample((lpR*1.35+shh*0.9)*env*16500*crowdVolumeFactor());
        }
        playBuffer(buf);
    }
    private void crowdTalk(int ms,boolean excited){
        // Torcida falando/comemorando: murmúrio com sílabas e palmas sintetizadas.
        int rate=44100,count=rate*ms/1000; short[] buf=new short[count*2]; Random rnd=new Random();
        double lpL=0,lpR=0,phaseL=0,phaseR=0;
        double[] voiceFreq={118,142,167,196,224,261};
        for(int i=0;i<count;i++){
            double t=(double)i/rate; double p=(double)i/count;
            double env=Math.min(1,p*7)*Math.min(1,(1-p)*5+0.25);
            double syllable=Math.pow(Math.max(0,Math.sin(2*Math.PI*(excited?5.2:3.4)*t)),3);
            double syllable2=Math.pow(Math.max(0,Math.sin(2*Math.PI*(excited?4.1:2.7)*t+1.7)),3);
            phaseL+=2*Math.PI*voiceFreq[(i/5200)%voiceFreq.length]/rate;
            phaseR+=2*Math.PI*voiceFreq[(i/6100+2)%voiceFreq.length]/rate;
            double voiceL=(Math.sin(phaseL)*0.55+Math.sin(phaseL*2.03)*0.25+Math.sin(phaseL*3.01)*0.12)*syllable;
            double voiceR=(Math.sin(phaseR)*0.55+Math.sin(phaseR*2.03)*0.25+Math.sin(phaseR*3.01)*0.12)*syllable2;
            lpL+=0.05*((rnd.nextDouble()*2-1)-lpL);
            lpR+=0.05*((rnd.nextDouble()*2-1)-lpR);
            double clap=(excited&&rnd.nextDouble()<0.0022)?(rnd.nextDouble()*1.5-0.75):0;
            double amp=(excited?20500:14500)*(System.currentTimeMillis()<duckUntil?0.30:1.0)*crowdVolumeFactor();
            buf[i*2]=clampSample((voiceL*0.62+lpL*1.05+clap)*env*amp);
            buf[i*2+1]=clampSample((voiceR*0.62+lpR*1.05+clap*0.85)*env*amp);
        }
        playBuffer(buf);
    }
    // Guizo de defesa bem diferenciado por lado (pedido de Kauã):
    // esquerda = só ouvido esquerdo, grave, ritmo lento; centro = dois ouvidos, médio;
    // direita = só ouvido direito, agudo, ritmo rápido. Volume cresce conforme a bola chega.
    private void vibrateSide(int side){
        if(side==0) vibratePattern(new long[]{0,90,90,90});            // esquerda: duas curtas
        else if(side==2) vibratePattern(new long[]{0,60,60,60,60,60}); // direita: três curtas
        else vibratePattern(new long[]{0,240});                          // centro: uma longa
    }
    private void bells(int side,int ms){
        float left=side==0?1.0f:side==1?0.88f:0.0f;
        float right=side==2?1.0f:side==1?0.88f:0.0f;
        double baseFreq=side==0?2150:side==1?3180:4350;
        double pulseRate=side==0?3.6:side==1?5.6:8.2;
        int rate=44100,count=rate*ms/1000; short[] buf=new short[count*2]; Random rnd=new Random(31+side);
        double lp=0;
        for(int i=0;i<count;i++){
            double t=(double)i/rate; double p=(double)i/count;
            double pulse=Math.pow(Math.max(0,Math.sin(2*Math.PI*(pulseRate+1.6*p)*t)),7);
            double metal=Math.sin(2*Math.PI*baseFreq*t)*0.46+Math.sin(2*Math.PI*baseFreq*1.34*t+1.3)*0.30+Math.sin(2*Math.PI*baseFreq*1.72*t+2.1)*0.18;
            lp+=0.025*((rnd.nextDouble()*2-1)-lp);
            double approach=0.58+0.42*p; // guizo bem alto desde o começo e crescendo: bola chegando perto
            double env=Math.min(1,p*9)*Math.min(1,(1-p)*6+0.25)*approach;
            double chirp=p>0.62?Math.sin(2*Math.PI*(baseFreq*1.55)*t)*Math.pow(Math.max(0,Math.sin(2*Math.PI*11*t)),6)*0.55*((p-0.62)/0.38):0;
            double s=(metal*pulse*1.15+lp*0.45+chirp)*env;
            buf[i*2]=clampSample(s*left*32767*ballVolumeFactor());
            buf[i*2+1]=clampSample(s*right*32767*ballVolumeFactor());
        }
        playBuffer(buf,true);
    }
    // Sinal de defesa (o "passarinho" do finalzinho): guizo no volume máximo,
    // outros sons abaixados (duckUntil) e três piados finais bem altos no mesmo
    // lado da bola, sem mudar o pan aprovado por Kauã (direita só no ouvido direito).
    // Bola lisa x bola quicada (pedido de Kauã), bem diferentes pelo ouvido:
    // lisa = deslizando/rolando sem parar, ruído contínuo da quadra + guizo contínuo;
    // quicada = batidas separadas na quadra (quique por quique) com guizo em rajadas e silêncio entre.
    // O lado continua igual (pan aprovado) e defender continua do mesmo jeito.
    // Som da bola de verdade (v26): trechos curtos de gravação real de goalball
    // do pacote "Goalball" de luminadii no Freesound, licença CC BY 4.0
    // (https://freesound.org/people/luminadii/packs/19474/), cortados, com
    // tocados em velocidade/tom naturais: forte = mais alto, devagar =
    // mais baixo. Goalball BR autorizou (relatado por Kauã) usar áudio de
    // vídeo deles; quando o arquivo/link identificado chegar, trocar aqui.
    // Bola que cai/quicada (pedido de Kauã em 15/12/2026): arremesso real do
    // Bryan Robert cortado do reel sem música da CBDV (@cbdvoficial,
    // DP9Jn0EjGpQ), também na defesa e não só no gol. A bola lisa continua
    // sendo a gravação atual de luminadii até achar uma bola lisa melhor
    // identificada em vídeo da CBDV/Copa América/atleta. Guardado para a
    // próxima atualização; nome público continua versão 2027.
    private final java.util.Set<MediaPlayer> activeBallPlayers=new java.util.HashSet<>();
    private boolean playBallSample(int side,int ms,int type,int force){
        try{
            // Correção de Kauã (18/12/2026): a bola é a do Bryan, do gol
            // nos Jogos Juvenis, em TODO arremesso e defesa — lisa ou
            // quicada, forte ou devagar. Nada de outra gravação de bola.
            int res=R.raw.cbdv_bola_arremesso_gol; int clipMs=1850;
            MediaPlayer mp=createRawPlayer(res,AudioAttributes.CONTENT_TYPE_SONIFICATION);
            if(mp==null) return false;
            // Bola normal mesmo: gravação real em velocidade e tom naturais,
            // sem acelerar, desacelerar ou mudar o guizo. A força muda só o
            // volume; o lado continua no pan aprovado por Kauã.
            float gain=(force==2?1.0f:force==0?0.88f:1.0f)*ballVolumeFactor();
            float left=(side==0?1.0f:side==1?0.88f:0.0f)*gain;
            float right=(side==2?1.0f:side==1?0.88f:0.0f)*gain;
            mp.setVolume(left,right);
            activeBallPlayers.add(mp);
            mp.setOnCompletionListener(m->{ activeBallPlayers.remove(m); try{m.release();}catch(Exception ignored){} });
            mp.setOnErrorListener((m,a,b)->{ activeBallPlayers.remove(m); try{m.release();}catch(Exception ignored){} handler.post(()->ballSoundSynth(side,ms,type,force)); return true; });
            mp.start();
            handler.postDelayed(()->{ activeBallPlayers.remove(mp); try{ if(mp.isPlaying()) mp.stop(); mp.release(); }catch(Exception ignored){} },Math.max(ms,clipMs)+450); // não corta a bola do Bryan no meio
            return true;
        }catch(Exception e){ return false; }
    }
    private void ballSound(int side,int ms,int type){ ballSound(side,ms,type,1); }
    private void ballSound(int side,int ms,int type,int force){
        // Correção de Kauã: a bola tem que se ouvir em TODOS os arremessos,
        // atacando e defendendo, não só no gol. Além da gravação real, o
        // guizo sintetizado toca junto no mesmo lado, bem audível, para a
        // fala do narrador não cobrir a bola.
        lastLocalBallAt=System.currentTimeMillis(); lastLocalBallZone=side;
        for(MediaPlayer old:new java.util.ArrayList<>(activeBallPlayers)){ try{old.stop();}catch(Exception ignored){} try{old.release();}catch(Exception ignored){} }
        activeBallPlayers.clear();
        duckUntil=Math.max(duckUntil,System.currentTimeMillis()+Math.max(ms,1850)+300);
        // Só a bola do Bryan, sozinha: guizo sintetizado por cima fazia
        // parecer outra bola. Ele só entra de reserva se a gravação falhar.
        if(playBallSample(side,ms,type,force)) return;
        bells(side,Math.max(650,ms));
        ballSoundSynth(side,ms,type,force);
    }
    private void ballSoundSynth(int side,int ms,int type,int force){
        // Reserva sintetizada fiel ao arremesso real, se o áudio não tocar.
        if(type!=0){ // quicada
            float left=side==0?1.0f:side==1?0.88f:0.0f;
            float right=side==2?1.0f:side==1?0.88f:0.0f;
            double baseFreq=side==0?2150:side==1?3180:4350;
            int rate=44100,count=rate*ms/1000; short[] buf=new short[count*2]; Random rnd=new Random(53+side);
            double lp=0;
            int bounces=Math.max(3,ms/260);
            for(int i=0;i<count;i++){
                double t=(double)i/rate; double p=(double)i/count;
                double cycle=p*bounces; double frac=cycle-Math.floor(cycle);
                double bounceEnv=Math.exp(-frac*7.0); // batida forte e cai: quique
                double thump=Math.sin(2*Math.PI*(105-35*frac)*t)*bounceEnv*0.95;
                lp+=0.14*((rnd.nextDouble()*2-1)-lp);
                double court=lp*bounceEnv*0.85;
                double bellEnv=Math.pow(Math.max(0,Math.sin(Math.PI*Math.min(1,frac*1.15))),3);
                double metal=(Math.sin(2*Math.PI*baseFreq*t)*0.46+Math.sin(2*Math.PI*baseFreq*1.34*t+1.3)*0.30)*bellEnv;
                double approach=0.62+0.38*p;
                double env=Math.min(1,p*10)*Math.min(1,(1-p)*7+0.3)*approach;
                double s=(thump+court+metal*0.95)*env;
                buf[i*2]=clampSample(s*left*32767*ballVolumeFactor());
                buf[i*2+1]=clampSample(s*right*32767*ballVolumeFactor());
            }
            playBuffer(buf,true);
            return;
        }
        // lisa: rolamento contínuo, sem batidas separadas
        float left=side==0?1.0f:side==1?0.88f:0.0f;
        float right=side==2?1.0f:side==1?0.88f:0.0f;
        double baseFreq=side==0?2150:side==1?3180:4350;
        int rate=44100,count=rate*ms/1000; short[] buf=new short[count*2]; Random rnd=new Random(71+side);
        double lp=0,lp2=0;
        for(int i=0;i<count;i++){
            double t=(double)i/rate; double p=(double)i/count;
            lp+=0.045*((rnd.nextDouble()*2-1)-lp);
            lp2+=0.012*((rnd.nextDouble()*2-1)-lp2);
            double roll=lp*1.15+lp2*0.9; // deslizando na quadra, contínuo
            double wobble=0.82+0.18*Math.sin(2*Math.PI*2.3*t);
            double metal=(Math.sin(2*Math.PI*baseFreq*t)*0.40+Math.sin(2*Math.PI*baseFreq*1.34*t+1.3)*0.26+Math.sin(2*Math.PI*baseFreq*1.72*t+2.1)*0.16)*wobble;
            double approach=0.58+0.42*p;
            double env=Math.min(1,p*9)*Math.min(1,(1-p)*6+0.25)*approach;
            double chirp=p>0.62?Math.sin(2*Math.PI*(baseFreq*1.55)*t)*Math.pow(Math.max(0,Math.sin(2*Math.PI*11*t)),6)*0.5*((p-0.62)/0.38):0;
            double s=(roll*0.85+metal*0.9+chirp)*env;
            buf[i*2]=clampSample(s*left*32767*ballVolumeFactor());
            buf[i*2+1]=clampSample(s*right*32767*ballVolumeFactor());
        }
        playBuffer(buf,true);
    }
    private void defenseCue(int side,int ms){ defenseCue(side,ms,oppThrowType,oppThrowForce); }
    private void defenseCue(int side,int ms,int type){ defenseCue(side,ms,type,1); }
    private void defenseCue(int side,int ms,int type,int force){
        defenseCueSeq++;
        duckUntil=System.currentTimeMillis()+ms+500;
        // Uma bola só, a do Bryan, sozinha: sem piado/passarinho por cima
        // (Kauã: dois barulhos confundiam e ele não conseguia defender).
        ballSound(side,ms,type,force);
    }
    private void floorDrag(){
        int rate=44100,ms=620,count=rate*ms/1000; short[] buf=new short[count*2]; Random rnd=new Random();
        double lp=0;
        for(int i=0;i<count;i++){
            double t=(double)i/rate,p=(double)i/count;
            lp+=0.09*((rnd.nextDouble()*2-1)-lp);
            double squeak=Math.sin(2*Math.PI*(1050+420*Math.sin(2*Math.PI*3*t))*t)*Math.pow(Math.max(0,Math.sin(2*Math.PI*4.5*t)),5)*0.16;
            double env=Math.sin(Math.PI*p);
            short v=clampSample((lp*0.85+squeak)*env*17000*(System.currentTimeMillis()<duckUntil?0.35:1.0));
            buf[i*2]=v; buf[i*2+1]=clampSample(v*0.92);
        }
        playBuffer(buf);
    }
    private void bodyThud(){
        int rate=44100,ms=520,count=rate*ms/1000; short[] buf=new short[count*2]; Random rnd=new Random();
        double lp=0;
        for(int i=0;i<count;i++){
            double t=(double)i/rate;
            double freq=92-48*Math.min(1,t*3);
            lp+=0.16*((rnd.nextDouble()*2-1)-lp);
            double env=Math.exp(-t*9);
            short v=clampSample((Math.sin(2*Math.PI*freq*t)*0.82+lp*0.55)*env*27000);
            buf[i*2]=v; buf[i*2+1]=v;
        }
        playBuffer(buf); vibratePattern(new long[]{0,120,45,80});
    }
    private void postClang(){
        int rate=44100,ms=950,count=rate*ms/1000; short[] buf=new short[count*2];
        double[] partials={612,918,1475,2210,3180};
        double[] amps={0.34,0.26,0.20,0.13,0.07};
        for(int i=0;i<count;i++){
            double t=(double)i/rate,s=0;
            for(int j=0;j<partials.length;j++) s+=Math.sin(2*Math.PI*partials[j]*t+j)*amps[j]*Math.exp(-t*(4+j*2.2));
            short v=clampSample(s*25500); buf[i*2]=v; buf[i*2+1]=clampSample(v*0.9);
        }
        playBuffer(buf); vibrate(95);
    }
    private void netSwish(){
        int rate=44100,ms=780,count=rate*ms/1000; short[] buf=new short[count*2]; Random rnd=new Random();
        double lp=0,hp=0,prev=0;
        for(int i=0;i<count;i++){
            double p=(double)i/count;
            double n=rnd.nextDouble()*2-1;
            lp+=0.22*(n-lp); hp=lp-prev; prev=lp;
            double env=Math.sin(Math.PI*p);
            short v=clampSample((hp*2.4+lp*0.35)*env*21000);
            buf[i*2]=v; buf[i*2+1]=clampSample(v*0.94);
        }
        playBuffer(buf);
    }
    private void ballOut(int side){
        bells(side,1050);
        int rate=44100,ms=850,count=rate*ms/1000; short[] buf=new short[count*2]; Random rnd=new Random();
        float left=side==0?1.0f:side==1?0.7f:0.25f,right=side==2?1.0f:side==1?0.7f:0.25f;
        double lp=0;
        for(int i=0;i<count;i++){
            double p=(double)i/count;
            lp+=0.07*((rnd.nextDouble()*2-1)-lp);
            double env=Math.sin(Math.PI*p)*(1-p*0.55);
            buf[i*2]=clampSample(lp*env*left*19000*ballVolumeFactor());
            buf[i*2+1]=clampSample(lp*env*right*19000*ballVolumeFactor());
        }
        playBuffer(buf,true);
    }
    private final java.util.Set<MediaPlayer> activeCbdvPlayers=new java.util.HashSet<>();
    private void playCbdvClip(int res,float volume){ playCbdvClip(res,volume,true); }
    private void playCbdvClip(int res,float volume,boolean retry){
        // Som real da CBDV aprovado por Kauã (reel sem música do gol de
        // ouro do Bryan, @cbdvoficial). Se o player falhar ao abrir, tenta
        // de novo uma vez em vez de o gol ficar sem o áudio.
        MediaPlayer mp=null;
        try{
            mp=createRawPlayer(res,AudioAttributes.CONTENT_TYPE_SONIFICATION);
            if(mp==null) throw new IllegalStateException("sem player");
            final MediaPlayer player=mp;
            activeCbdvPlayers.add(player);
            mp.setVolume(volume,volume);
            mp.setOnCompletionListener(m->{ activeCbdvPlayers.remove(m); try{m.release();}catch(Exception ignored){} });
            mp.setOnErrorListener((m,a,b)->{ activeCbdvPlayers.remove(m); try{m.release();}catch(Exception ignored){} if(retry) handler.postDelayed(()->playCbdvClip(res,volume,false),350); return true; });
            mp.start();
        }catch(Exception e){
            if(mp!=null){ activeCbdvPlayers.remove(mp); try{mp.release();}catch(Exception ignored){} }
            if(retry) handler.postDelayed(()->playCbdvClip(res,volume,false),350);
        }
    }
    private void goalSound(boolean mine){
        netSwish();
        // Correção de Kauã: o áudio do gol do Bryan toca em todo gol,
        // seu ou do adversário (antes só tocava em gol seu, por isso no
        // online tinha hora que o gol vinha sem esse áudio).
        // Uma bola só por lance: se a bola do Bryan acabou de tocar no
        // arremesso, o gol não toca a mesma bola de novo por cima.
        if(System.currentTimeMillis()-lastLocalBallAt>2600)
            playCbdvClip(R.raw.cbdv_bola_arremesso_gol,0.92f*ballVolumeFactor());
        if(mine){
            // Gol seu (v19): buzina longa duas vezes, torcida explodindo,
            // subida alegre bem alta e vibração de comemoração.
            handler.postDelayed(this::horn,220);
            handler.postDelayed(this::horn,1250);
            handler.postDelayed(()->playCbdvClip(R.raw.cbdv_gol_ouro_torcida,0.95f*crowdVolumeFactor()),380);
            tone(659,220,1.0f,1.0f,0.01);
            handler.postDelayed(()->tone(880,240,1.0f,1.0f,0.01),210);
            handler.postDelayed(()->tone(1175,320,1.0f,1.0f,0.01),440);
            handler.postDelayed(()->tone(1568,520,1.0f,1.0f,0.01),740);
            vibratePattern(new long[]{0,200,70,260,70,380,70,520});
        } else {
            handler.postDelayed(()->playCbdvClip(R.raw.cbdv_gol_ouro_torcida,0.45f*crowdVolumeFactor()),380);
            // Gol do adversário (v19): sem buzina, descida triste bem grave,
            // torcida calando com vaia leve e vibração curta e seca.
            tone(330,340,0.85f,0.85f,0.04);
            handler.postDelayed(()->tone(262,380,0.8f,0.8f,0.04),330);
            handler.postDelayed(()->tone(196,760,0.75f,0.75f,0.04),700);
            handler.postDelayed(this::crowdHush,300);
            handler.postDelayed(()->crowdTalk(900,false),900);
            vibratePattern(new long[]{0,420,160,220});
        }
    }
    private void menuMoveSound(){ tone(660,75,0.45f,0.45f,0.03); }
    private void menuConfirmSound(){
        tone(740,95,0.5f,0.5f,0.02);
        handler.postDelayed(()->tone(1046,130,0.5f,0.5f,0.02),105);
    }

    // ================= MODO ONLINE =================
    // Conta nome de usuário + senha. Firebase Auth + Realtime Database REST.
    // Mesa v2: até 6 jogadores (3 de cada lado), bots adicionados pelo dono
    // da mesa, host autoritativo, ações por jogador e evento numerado.
    private static final String FB_API_KEY="CHAVE_REMOVIDA";
    private static final String FB_DB="https://jogo-goalball-default-rtdb.firebaseio.com";
    private String fbUid="", fbIdToken="", fbRefresh="", onlineUser="";
    private boolean onlineActive=false, onlineBusy=false;
    private int onlineMenuIndex=0, onlineAuthIndex=0, onlineListIndex=0, onlinePlayerIndex=0, onlineTableNameIndex=0;
    private int onlineCategoryIndex=0, onlineWaitIndex=0, onlineFriendIndex=0, onlineProfileIndex=0, onlineMessageIndex=0, onlineRankingIndex=0;
    // Masculino/feminino e Meus amigos dentro da mesa (pedido de Kauã):
    // a pessoa entra na mesa primeiro e escolhe a categoria já lá dentro;
    // Meus amigos abre na área da mesa e volta para a mesa.
    private State friendsReturnState=State.ONLINE_MENU, profileReturnState=State.ONLINE_MENU;
    private boolean changingTableCategory=false;
    private long lastLocalBallAt=0; private int lastLocalBallZone=-1;
    private boolean onlineHistoryVisible=false;
    private String[] onlineMenuOptions(){
        // Correção de Kauã: bot só dentro da mesa; mensagem privada só pelo
        // perfil da pessoa. Na tela inicial do online fica o Histórico, que
        // mostra ao apertar e oculta ao apertar de novo.
        java.util.List<String> o=new ArrayList<>(Arrays.asList("Criar mesa","Entrar em uma mesa","Jogadores conectados","Ranking dos jogadores","Meus amigos","Histórico"));
        if(onlineHistoryVisible){
            if(onlineMessages.isEmpty()) o.add("Histórico vazio: nenhuma mensagem agora");
            else for(org.json.JSONObject m:onlineMessages) o.add("Histórico: "+messageSpoken(m));
        }
        o.add(chatLabel("sala principal"));
        o.add("Sair do online");
        return o.toArray(new String[0]);
    }
    private final String[] onlineAuthOptions={"Criar conta nova","Entrar com minha conta"};
    private String onlineTextPurpose="", onlineTextBuilt="", onlinePendingUser="";
    private int onlineLetterIndex=0;
    private final String onlineLetters="ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789 ";
    private String onlinePurpose="create"; // create, invite, list
    private String inviteTargetUid="", inviteTargetUser="";
    private final List<org.json.JSONObject> onlineTables=new ArrayList<>();
    private final List<org.json.JSONObject> onlinePlayers=new ArrayList<>();
    private final List<org.json.JSONObject> onlineFriends=new ArrayList<>();
    private final List<org.json.JSONObject> onlineRanking=new ArrayList<>();
    private final List<org.json.JSONObject> onlineMessages=new ArrayList<>();
    private final List<org.json.JSONObject> chatMessages=new ArrayList<>();
    private int chatIndex=0; private String chatScope="lobby"; private State chatReturn=State.ONLINE_MENU;
    private long lastLobbyChatTs=0, lastTableChatTs=0; private boolean chatInFlight=false;
    private org.json.JSONObject profileTarget=null;
    private String myTableId="", pendingJoinTableId="";
    private String pendingTableName=""; private int tableVisibilityIndex=0;
    private boolean joiningViaInvite=false, tablesFetchInFlight=false; private long tablesLastFetchAt=0;
    private boolean iAmHost=false, iAmSpectator=false;
    private int mySeat=-1, mySide=-1;
    private org.json.JSONObject currentTable=null;
    private int lastEventSeq=-1, myActionSeq=0;
    private final java.util.Map<String,Integer> lastActionSeqByUid=new HashMap<>();
    private final java.util.Set<String> processedOnlineActions=new java.util.HashSet<>();
    private String onlinePhase=""; // attack, defend, wait, spectate, finished
    private int onlineDefenseZone=1, onlineDefensePos=4;
    private long onlineLastPresence=0, onlineDefendDeadline=0, onlineAttackDeadline=0;
    private org.json.JSONObject pendingInvite=null;
    private org.json.JSONObject pendingFriendRequest=null;
    private int invitePromptIndex=0, friendRequestPromptIndex=0;
    private State inviteReturnState=State.MENU_MAIN;
    private boolean inviteWatcherStarted=false, friendRequestInFlight=false;
    private String snoozedInviteKey="", snoozedFriendRequestKey="";
    private long snoozedInviteUntil=0, snoozedFriendRequestUntil=0;
    private final Set<String> friendUids=new HashSet<>();
    private final Set<String> friendRequestUids=new HashSet<>();
    private final Runnable inviteWatcher=new Runnable(){
        @Override public void run(){
            if(!inviteWatcherStarted) return;
            checkInvitesAndFriendRequests();
            handler.postDelayed(this,5000);
        }
    };
    private boolean pollInFlight=false, inviteInFlight=false, refreshingToken=false;
    private int onlineActionSentForSeq=-1;
    private String statsRecordedForTable="";
    private WebView liveVoiceView=null;
    private boolean liveVoiceWanted=false, liveVoiceMuted=false, liveVoiceReady=false;
    private final Runnable onlinePoll=new Runnable(){
        @Override public void run(){
            if(!onlineActive) return;
            long now=System.currentTimeMillis();
            if(now-onlineLastPresence>10000){ onlineLastPresence=now; publishPresence(); publishProfile(false); heartbeatTable(); }
            checkInvitesAndFriendRequests();
            if(state==State.ONLINE_WAIT||state==State.ONLINE_MATCH||(state==State.PAUSED&&!myTableId.isEmpty())||(!myTableId.isEmpty()&&(state==State.ONLINE_FRIENDS||state==State.ONLINE_PROFILE||state==State.ONLINE_CHAT||state==State.ONLINE_PLAYERS||state==State.ONLINE_RANKING))) pollTable();
            if(state==State.ONLINE_LIST&&now-tablesLastFetchAt>5000) fetchTables(true);
            if(state==State.ONLINE_CHAT) fetchTextChat(chatScope,false);
            else if(state==State.ONLINE_MENU) fetchTextChat("lobby",true);
            else if(state==State.ONLINE_WAIT&&!myTableId.isEmpty()) fetchTextChat(myTableId,true);
            syncLiveVoice(); // sala principal <-> mesa/jogo, sem virar mensagem
            handler.postDelayed(this,2500);
        }
    };
    private interface HttpCb{ void done(int code,String body); }
    private void http(String method,String url,String body,HttpCb cb){ http(method,url,body,cb,true); }
    private void http(String method,String url,String body,HttpCb cb,boolean allowRefresh){
        new Thread(()->{
            int code=0; String resp="";
            try{
                HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
                c.setRequestMethod(method); c.setConnectTimeout(12000); c.setReadTimeout(12000);
                c.setRequestProperty("Content-Type","application/json");
                if(body!=null){ c.setDoOutput(true); c.getOutputStream().write(body.getBytes("UTF-8")); }
                code=c.getResponseCode();
                java.io.InputStream in=code>=400?c.getErrorStream():c.getInputStream();
                if(in!=null){ BufferedReader br=new BufferedReader(new InputStreamReader(in,"UTF-8")); StringBuilder sb=new StringBuilder(); String l; while((l=br.readLine())!=null)sb.append(l); resp=sb.toString(); }
            }catch(Exception e){ code=0; resp=""; }
            final int fc=code; final String fr=resp;
            handler.post(()->{
                if(allowRefresh&&fc==401&&(onlineActive||inviteWatcherStarted)&&!fbRefresh.isEmpty()&&!refreshingToken){
                    refreshingToken=true;
                    refreshToken(ok->{ refreshingToken=false; if(ok) http(method,dbUrlFromOld(url),body,cb,false); else cb.done(fc,fr); });
                } else cb.done(fc,fr);
            });
        }).start();
    }
    private String dbUrlFromOld(String url){
        int i=url.indexOf(".json?auth=");
        return i<0?url:url.substring(0,i)+".json?auth="+fbIdToken;
    }
    private String dbUrl(String path){ return FB_DB+path+".json?auth="+fbIdToken; }
    private String esc(String s){
        if(s==null) return "";
        StringBuilder b=new StringBuilder();
        for(char c:s.toCharArray()){
            if(c=='\\') b.append("\\\\"); else if(c=='"') b.append("\\\"");
            else if(c=='\n') b.append("\\n"); else if(c=='\r') b.append("\\r"); else if(c=='\t') b.append("\\t");
            else if(c<32) b.append(String.format("\\u%04x",(int)c)); else b.append(c);
        }
        return b.toString();
    }
    private String cleanName(String s){
        String[] bad={"merda","porra","caralho","puta","fdp","bosta","cuzao","viado","preto safado"};
        String low=s==null?"":s.toLowerCase();
        for(String b:bad) if(low.contains(b)) return "";
        return s==null?"":s.trim();
    }
    private String myDisplayName(){
        String n=activeName();
        return n==null||n.trim().isEmpty()?onlineUser:n.trim();
    }
    private String spokenPerson(String display,String user){
        String d=display==null?"":display.trim(), u=user==null?"":user.trim();
        if(d.isEmpty()) return u;
        if(u.isEmpty()||d.equalsIgnoreCase(u)) return d;
        return d+", usuário "+u;
    }
    private void enterOnline(){
        clearSpeech();
        SharedPreferences prefs=getSharedPreferences("goalball",MODE_PRIVATE);
        onlineUser=prefs.getString("onlineUser",""); fbUid=prefs.getString("fbUid",""); fbRefresh=prefs.getString("fbRefresh","");
        say(Speaker.NARRATOR,"Jogar online. Conta com nome de usuário e senha, mesas de até seis jogadores, meus amigos, chat com voz ao vivo ou texto e bot que você adiciona na sua mesa. Masculino ou feminino você escolhe já dentro da mesa, e Meus amigos também fica na área da mesa.");
        if(!onlineUser.isEmpty()&&!fbRefresh.isEmpty()){
            say(Speaker.NARRATOR,"Entrando com sua conta "+spokenPerson(myDisplayName(),onlineUser)+". Aguarde um pouco.");
            refreshToken(ok->{
                if(ok) startOnlineSession();
                else { state=State.ONLINE_AUTH_CHOICE; onlineAuthIndex=1; say(Speaker.NARRATOR,"Sua conta precisa entrar de novo. Escolha criar conta nova ou entrar com minha conta."); showMenu(false); }
            });
        } else {
            state=State.ONLINE_AUTH_CHOICE; onlineAuthIndex=0;
            say(Speaker.NARRATOR,"Primeiro, sua conta do online: nome de usuário e senha. Escolha criar conta nova ou entrar com minha conta.");
            showMenu(false);
        }
        updateScreen();
    }
    private void refreshToken(java.util.function.Consumer<Boolean> cb){
        http("POST","https://securetoken.googleapis.com/v1/token?key="+FB_API_KEY,
            "{\"grant_type\":\"refresh_token\",\"refresh_token\":\""+esc(fbRefresh)+"\"}",(code,body)->{
            try{
                org.json.JSONObject j=new org.json.JSONObject(body);
                if(code==200&&j.has("id_token")){ fbIdToken=j.getString("id_token"); fbUid=j.optString("user_id",fbUid); if(j.has("refresh_token"))fbRefresh=j.getString("refresh_token"); saveOnlineAccount(); cb.accept(true); return; }
            }catch(Exception ignored){}
            cb.accept(false);
        },false);
    }
    private void saveOnlineAccount(){
        try{ getSharedPreferences("goalball",MODE_PRIVATE).edit().putString("onlineUser",onlineUser).putString("fbUid",fbUid).putString("fbRefresh",fbRefresh).apply(); }catch(Exception ignored){}
    }
    private void startOnlineSession(){
        startInviteWatcher();
        onlineActive=true; onlineLastPresence=0;
        handler.removeCallbacks(onlinePoll); handler.post(onlinePoll);
        publishPresence(); publishProfile(true); fetchLobbyCounts();
        state=State.ONLINE_MENU; onlineMenuIndex=0; showMenu(false); updateScreen();
    }
    private void publishProfile(boolean announce){
        if(fbUid.isEmpty()||fbIdToken.isEmpty()) return;
        String body="{\"username\":\""+esc(onlineUser)+"\",\"displayName\":\""+esc(myDisplayName())+"\",\"person\":\""+esc(modeIndex==1?chosenPersonName:"")+"\",\"category\":\""+esc(categoryName())+"\",\"updated\":"+System.currentTimeMillis()+"}";
        http("PATCH",dbUrl("/profiles/"+fbUid),body,(c,b)->{});
    }
    private void fetchLobbyCounts(){
        http("GET",dbUrl("/presence"),null,(code,body)->{
            int n=countFreshPresence(body);
            http("GET",dbUrl("/tables"),null,(c2,b2)->{
                int[] t=countTables(b2);
                say(Speaker.NARRATOR,"Você entrou no online como "+spokenPerson(myDisplayName(),onlineUser)+". "+n+(n==1?" jogador conectado agora. ":" jogadores conectados agora. ")+t[0]+(t[0]==1?" mesa aberta esperando, ":" mesas abertas esperando, ")+t[1]+(t[1]==1?" mesa ocupada jogando.":" mesas ocupadas jogando."));
                if(state==State.ONLINE_MENU) showMenu(false);
            });
        });
    }
    private int countFreshPresence(String body){
        int n=0; long now=System.currentTimeMillis();
        try{ org.json.JSONObject j=new org.json.JSONObject(body); java.util.Iterator<String> it=j.keys();
            while(it.hasNext()){ org.json.JSONObject v=j.optJSONObject(it.next()); if(v!=null&&now-v.optLong("ts",0)<40000)n++; }
        }catch(Exception ignored){}
        return Math.max(n,1);
    }
    private int[] countTables(String body){
        int open=0,playing=0; long now=System.currentTimeMillis();
        try{ org.json.JSONObject j=new org.json.JSONObject(body); java.util.Iterator<String> it=j.keys();
            while(it.hasNext()){ org.json.JSONObject v=j.optJSONObject(it.next()); if(v==null)continue; if(now-Math.max(v.optLong("updated",0),v.optLong("created",0))>1800000)continue; if(!canSeeTableInList(v))continue;
                if(isTableOpen(v))open++; else if("playing".equals(v.optString("status")))playing++; }
        }catch(Exception ignored){}
        return new int[]{open,playing};
    }
    private String presenceState(){
        if(state==State.ONLINE_WAIT) return "esperando numa mesa aberta";
        if(state==State.ONLINE_MATCH) return iAmSpectator?"assistindo uma mesa":"jogando agora";
        return "livre no online";
    }
    private org.json.JSONObject mySeatObj(){
        if(currentTable==null||mySeat<0) return null;
        org.json.JSONObject seats=currentTable.optJSONObject("seats");
        return seats==null?null:seats.optJSONObject(String.valueOf(mySeat));
    }
    private void publishPresence(){
        if(fbUid.isEmpty()||fbIdToken.isEmpty()) return;
        org.json.JSONObject seat=mySeatObj();
        String team=seat!=null?seat.optString("team"):(currentTable==null?"":(iAmHost?currentTable.optString("hostTeam"):currentTable.optString("guestTeam")));
        String body="{\"username\":\""+esc(onlineUser)+"\",\"displayName\":\""+esc(myDisplayName())+"\",\"state\":\""+esc(presenceState())+"\",\"category\":\""+esc(currentTable!=null?currentTable.optString("category",categoryName()):categoryName())+"\",\"competition\":\""+esc(competitionIndex<=12?competitions[competitionIndex]:"")+"\",\"team\":\""+esc(team)+"\",\"person\":\""+esc(modeIndex==1?chosenPersonName:"")+"\",\"tableId\":\""+esc(myTableId)+"\",\"ts\":"+System.currentTimeMillis()+"}";
        http("PUT",dbUrl("/presence/"+fbUid),body,(c,b)->{});
    }
    private void heartbeatTable(){
        if(myTableId.isEmpty()||iAmSpectator) return;
        // Só o dono renova a mesa; convidado renova a própria presença.
        if(iAmHost) http("PATCH",dbUrl("/tables/"+myTableId),"{\"updated\":"+System.currentTimeMillis()+"}",(c,b)->{});
    }
    private void authSubmit(boolean create,String user,String pass){
        String email=user.toLowerCase()+"@jogogoalball.app";
        String url="https://identitytoolkit.googleapis.com/v1/accounts:"+(create?"signUp":"signInWithPassword")+"?key="+FB_API_KEY;
        say(Speaker.NARRATOR,create?"Criando sua conta "+user+". Aguarde um pouco.":"Entrando na conta "+user+". Aguarde um pouco.");
        http("POST",url,"{\"email\":\""+esc(email)+"\",\"password\":\""+esc(pass)+"\",\"returnSecureToken\":true}",(code,body)->{
            try{
                org.json.JSONObject j=new org.json.JSONObject(body);
                if(code==200&&j.has("idToken")){
                    fbIdToken=j.getString("idToken"); fbUid=j.getString("localId"); fbRefresh=j.optString("refreshToken",""); onlineUser=user.toLowerCase();
                    saveOnlineAccount();
                    say(Speaker.NARRATOR,create?"Conta criada! Bem-vindo ao online, "+spokenPerson(myDisplayName(),onlineUser)+".":"Bem-vindo de volta, "+spokenPerson(myDisplayName(),onlineUser)+".");
                    startOnlineSession(); return;
                }
                String msg=j.optJSONObject("error")==null?"":j.getJSONObject("error").optString("message","");
                String spoken;
                if(msg.contains("EMAIL_EXISTS")) spoken="Esse nome de usuário já existe. Escolha outro nome ou entre com sua conta.";
                else if(msg.contains("INVALID_LOGIN_CREDENTIALS")||msg.contains("INVALID_PASSWORD")||msg.contains("EMAIL_NOT_FOUND")) spoken="Nome de usuário ou senha não conferem. Tente de novo devagar.";
                else if(msg.contains("WEAK_PASSWORD")) spoken="Senha fraca. Use pelo menos seis letras ou números.";
                else if(msg.contains("CONFIGURATION_NOT_FOUND")||msg.contains("OPERATION_NOT_ALLOWED")) spoken="O servidor de contas ainda não foi ligado pelo dono do jogo. Tente de novo mais tarde.";
                else spoken="Não consegui entrar no online agora. Confira a internet e tente de novo.";
                say(Speaker.NARRATOR,spoken); state=State.ONLINE_AUTH_CHOICE; showMenu(false);
            }catch(Exception e){
                say(Speaker.NARRATOR,"Não consegui falar com o servidor do online. Confira a internet e tente de novo.");
                state=State.ONLINE_AUTH_CHOICE; showMenu(false);
            }
        },false);
    }
    private String[] tableNameOptions(){ return new String[]{"Escrever nome da mesa no teclado normal","Escrever nome da mesa letra por letra","Mesa de "+onlineUser,"Mesa do Capital","Série valendo","Treino de defesa","Jogo bom","Desafio aberto"}; }
    private String onlineLetterName(){
        if(onlineLetterIndex<onlineLetters.length()){ char c=onlineLetters.charAt(onlineLetterIndex); return c==' '?"espaço":String.valueOf(c); }
        if(onlineLetterIndex==onlineLetters.length()) return "apagar letra";
        return "terminar";
    }
    private int seatCount(org.json.JSONObject t){
        if(t==null) return 0;
        int n=0; for(int i=0;i<6;i++) if(seatAt(t,i)!=null)n++;
        return n;
    }
    private boolean isTableOpen(org.json.JSONObject t){
        return t!=null&&"waiting".equals(t.optString("status"))&&seatCount(t)<6;
    }
    // Mesa aberta para todo mundo aparece na lista; mesa privada só entra
    // por convite. Mesa antiga, sem o campo, é aberta para todo mundo.
    private boolean isTablePrivate(org.json.JSONObject t){
        return t!=null&&("private".equals(t.optString("visibility"))||t.optBoolean("privateTable"));
    }
    private boolean canSeeTableInList(org.json.JSONObject t){
        return !isTablePrivate(t)||fbUid.equals(t.optString("hostUid"));
    }
    // A categoria era gravada diferente no APK ("masculina") e na web
    // ("Masculino") e a lista filtrava pelo texto exato: a mesa do amigo
    // sumia. Agora a lista mostra todas e a categoria é só falada.
    private String tableCategorySpoken(org.json.JSONObject t){
        String c=t==null?"":t.optString("category").toLowerCase(Locale.ROOT);
        return c.startsWith("fem")?"feminina":"masculina";
    }
    private int tableCategoryIndex(org.json.JSONObject t){ return "feminina".equals(tableCategorySpoken(t))?1:0; }
    private String[] tableVisibilityOptions(){ return new String[]{"Mesa aberta para todo mundo","Mesa privada, só entra quem você convidar","Voltar"}; }
    private void askTableVisibility(String tableName){
        pendingTableName=tableName; tableVisibilityIndex=0; state=State.ONLINE_TABLE_VISIBILITY;
        say(Speaker.NARRATOR,"Mesa aberta ou mesa privada? Mesa aberta para todo mundo aparece na lista Entrar em uma mesa, para qualquer pessoa entrar. Mesa privada não aparece na lista: só entra quem você convidar. O padrão é mesa aberta para todo mundo. Deslize para passar as opções e toque duas vezes para escolher.");
        showMenu(false);
    }
    private org.json.JSONObject seatAt(org.json.JSONObject t,int seat){
        if(t==null) return null;
        org.json.JSONObject seats=t.optJSONObject("seats");
        if(seats!=null) return seats.optJSONObject(String.valueOf(seat));
        org.json.JSONArray seatArray=t.optJSONArray("seats");
        if(seatArray!=null&&seat>=0&&seat<seatArray.length()) return seatArray.optJSONObject(seat);
        // Mesa antiga 1 contra 1.
        try{
            if(seat==0&&!t.optString("hostUid").isEmpty()){
                org.json.JSONObject o=new org.json.JSONObject();
                o.put("uid",t.optString("hostUid")); o.put("username",t.optString("hostUser"));
                o.put("displayName",t.optString("hostDisplayName",t.optString("hostPerson",t.optString("hostUser"))));
                o.put("team",t.optString("hostTeam")); o.put("person",t.optString("hostPerson")); o.put("side",0); o.put("bot",false);
                return o;
            }
            if(seat==3&&!t.optString("guestUid").isEmpty()){
                org.json.JSONObject o=new org.json.JSONObject();
                o.put("uid",t.optString("guestUid")); o.put("username",t.optString("guestUser"));
                o.put("displayName",t.optString("guestDisplayName",t.optString("guestPerson",t.optString("guestUser"))));
                o.put("team",t.optString("guestTeam")); o.put("person",t.optString("guestPerson")); o.put("side",1); o.put("bot",false);
                return o;
            }
        }catch(Exception ignored){}
        return null;
    }
    private String seatSpoken(org.json.JSONObject seat){
        if(seat==null) return "lugar vazio";
        String name=spokenPerson(seat.optString("displayName"),seat.optString("username"));
        if(seat.optBoolean("companion")) name=seat.optString("displayName")+", titular companheiro";
        else if(seat.optBoolean("bot")) name="Bot "+seat.optString("displayName")+", nível "+botLevelNames[Math.max(0,Math.min(2,seat.optInt("level",1)))];
        return name+", time "+seat.optString("team");
    }
    private String tablePlayersSpoken(org.json.JSONObject t){
        StringBuilder b=new StringBuilder();
        for(int i=0;i<6;i++){ org.json.JSONObject seat=seatAt(t,i); if(seat==null)continue;
            if(b.length()>0)b.append("; ");
            b.append(i<3?"lado um, ":"lado dois, ").append(seatSpoken(seat));
        }
        return b.length()==0?"ninguém ainda":b.toString();
    }
    private String tableSpoken(org.json.JSONObject t){
        if(t==null) return "Nenhuma mesa selecionada.";
        int n=seatCount(t);
        String mesaOpts=t.has("matchSolo")?(" Opções da mesa: "+(t.optBoolean("matchSolo")?"jogar só com um de cada lado":"jogar com os três titulares de cada lado")+", tempo "+matchDurationLabelFor(t.optInt("matchDurationIndex",1))+"."):"";
        String vis=isTablePrivate(t)?"Mesa privada, não aparece na lista, só entra quem foi convidado. ":"Mesa aberta para todo mundo, aparece na lista. ";
        String base=(isTableOpen(t)?"Mesa aberta esperando. ":"Mesa ocupada. ")+vis+t.optString("name")+". "+t.optString("competition")+", categoria "+tableCategorySpoken(t)+". "+n+" de 6 jogadores. Quem está: "+tablePlayersSpoken(t)+"."+mesaOpts+" ";
        if(isTableOpen(t)) return base+"Toque duas vezes para entrar e escolher seu time.";
        if("playing".equals(t.optString("status"))) return base+"Jogando agora. Placar: "+t.optString("hostTeam")+" "+t.optInt("scoreHost")+", "+t.optString("guestTeam")+" "+t.optInt("scoreGuest")+", "+t.optInt("half",1)+"º tempo. Toque duas vezes para assistir como espectador.";
        return base+"Mesa cheia ou fechada. Toque duas vezes para assistir se estiver jogando.";
    }
    private String playerSpoken(org.json.JSONObject p){
        String base="Jogador "+spokenPerson(p.optString("displayName"),p.optString("username"))+". "+p.optString("state")+".";
        if(!p.optString("team").isEmpty()) base+=" Time "+p.optString("team")+".";
        if(!p.optString("competition").isEmpty()) base+=" "+p.optString("competition")+".";
        base+=" Toque duas vezes para abrir o perfil.";
        return base;
    }
    private String friendSpoken(org.json.JSONObject f){
        String who=spokenPerson(f.optString("displayName"),f.optString("username"));
        if("request".equals(f.optString("kind"))) return "Solicitação de amizade de "+who+". Toque duas vezes para abrir o perfil e aceitar ou recusar.";
        return "Amigo "+who+(f.optString("state").isEmpty()?"":", "+f.optString("state"))+". Toque duas vezes para abrir o perfil.";
    }
    private String messageSpoken(org.json.JSONObject m){
        return "Mensagem de "+spokenPerson(m.optString("fromDisplayName"),m.optString("fromUser"))+": "+m.optString("text");
    }
    private String profileSpoken(){
        if(profileTarget==null) return "Nenhum perfil selecionado.";
        org.json.JSONObject st=profileTarget.optJSONObject("stats");
        int matches=st==null?0:st.optInt("matches"), wins=st==null?0:st.optInt("wins"), losses=st==null?0:st.optInt("losses"), draws=st==null?0:st.optInt("draws"), goals=st==null?0:st.optInt("goals"), defenses=st==null?0:st.optInt("defenses");
        String rel="friend".equals(profileTarget.optString("kind"))?" Vocês já são amigos.":"request".equals(profileTarget.optString("kind"))?" Essa pessoa mandou solicitação de amizade para você.":"sent".equals(profileTarget.optString("kind"))?" Você já mandou solicitação de amizade para essa pessoa.":"";
        return "Perfil de "+spokenPerson(profileTarget.optString("displayName"),profileTarget.optString("username"))+"."+rel+" Estatísticas: "+matches+" partidas, "+wins+" vitórias, "+losses+" derrotas, "+draws+" empates, "+goals+" gols e "+defenses+" defesas.";
    }
    private String[] profileOptions(){
        // Quem já é amigo (ou já recebeu sua solicitação) não mostra
        // "Mandar convite de amigo" de novo.
        if(profileTarget!=null&&"request".equals(profileTarget.optString("kind")))
            return new String[]{"Mandar mensagem privada","Ver estatísticas","Aceitar solicitação de amizade","Recusar solicitação","Voltar"};
        if(profileTarget!=null&&("friend".equals(profileTarget.optString("kind"))||friendUids.contains(profileTarget.optString("uid"))))
            return new String[]{"Mandar mensagem privada","Ver estatísticas","Convidar para a minha mesa","Voltar"};
        if(profileTarget!=null&&"sent".equals(profileTarget.optString("kind")))
            return new String[]{"Mandar mensagem privada","Ver estatísticas","Convidar para a minha mesa","Voltar"};
        return new String[]{"Mandar mensagem privada","Ver estatísticas","Mandar convite de amigo","Convidar para a minha mesa","Voltar"};
    }
    private String[] onlineWaitOptions(){
        java.util.List<String> o=new ArrayList<>();
        if(iAmHost){
            o.add("Começar partida");
            o.add("Opções da mesa: "+(onlineSolo?"jogar só com um":"jogar com os três titulares do meu time")+". Toque para mudar");
            o.add("Tempo da mesa: "+matchDurationLabelFor(onlineMatchDurationIndex)+". Toque para mudar");
            o.add(isTablePrivate(currentTable)?"Mesa privada, só entra quem você convidar. Toque para deixar aberta para todo mundo":"Mesa aberta para todo mundo. Toque para deixar privada");
            o.add("Adicionar bot à minha mesa"); o.add("Convidar jogador conectado");
        }
        // Masculino/feminino só dentro da mesa já (pedido de Kauã): ninguém
        // escolhe categoria na hora de entrar na mesa; o dono troca aqui.
        o.add("Categoria da mesa: "+(currentTable==null?categoryName():tableCategorySpoken(currentTable))+(iAmHost?". Toque para trocar masculino ou feminino aqui dentro da mesa":". Quem troca é quem criou a mesa"));
        o.add("Meus amigos");
        o.add(chatLabel("mesa"));
        o.add("Ouvir quem está na mesa");
        o.add(iAmHost?"Cancelar mesa e voltar aos menus":"Sair da mesa e voltar aos menus");
        return o.toArray(new String[0]);
    }
    private String onlinePrompt(){
        if(state==State.ONLINE_AUTH_CHOICE) return "Conta do online. "+onlineAuthOptions[onlineAuthIndex]+". Nome de usuário e senha.";
        if(state==State.ONLINE_TEXT){
            String what=onlineTextPurpose.contains("pass")?"senha":onlineTextPurpose.equals("tableName")?"nome da mesa":onlineTextPurpose.equals("privateMessage")?"mensagem privada":onlineTextPurpose.equals("textChat")?"mensagem do chat de texto":"nome de usuário";
            String shown=what.equals("senha")?(onlineTextBuilt.length()+" caracteres digitados"):(onlineTextBuilt.isEmpty()?"vazio":onlineTextBuilt);
            return "Monte seu "+what+" letra por letra. Opção atual: "+onlineLetterName()+". Até agora: "+shown+". Deslize para passar, toque duas vezes confirma, dois dedos termina.";
        }
        if(state==State.ONLINE_MENU) return "Menu do online, conta "+spokenPerson(myDisplayName(),onlineUser)+". "+onlineMenuOptions()[Math.max(0,Math.min(onlineMenuIndex,onlineMenuOptions().length-1))]+". Deslize para passar as opções e toque duas vezes para escolher.";
        if(state==State.ONLINE_CATEGORY) return "Categoria das mesas online. "+(onlineCategoryIndex<2?categoryOptions[onlineCategoryIndex]:"voltar")+". Escolha masculino ou feminino só para as mesas online.";
        if(state==State.ONLINE_BOT_CATEGORY) return "Adicionar bot à sua mesa. Categoria: "+(botCategoryIndex<botCategories.length?botCategories[botCategoryIndex]:"voltar")+". Escolha Futebol, Música, Novela ou Engraçado. Em Música você escolhe o tipo, como sertanejo ou funk. Em Novela você escolhe a novela, como Quem Ama Cuida. O bot entra na sua mesa, sem mesa pronta dele.";
        if(state==State.ONLINE_BOT_THEME) return (botCategoryIndex==1?"Escolha o tipo de música: ":"Escolha a novela: ")+(botThemeIndex<botThemeNames[botCategoryIndex].length?botThemeNames[botCategoryIndex][botThemeIndex]:"voltar")+".";
        if(state==State.ONLINE_BOT_MODE) return botThemeLabel()+". Como você quer jogar? "+(botModeIndex<botModeNames.length?botModeNames[botModeIndex]:"voltar")+". Uma rodada com cada um troca o bot a cada rodada até passar por todos. Jogar com três coloca três bots de uma vez. Escolher um artista coloca só o artista que você escolher.";
        if(state==State.ONLINE_BOT_LIST){
            if(botIndex>=currentBotNames().length) return "Voltar para como quer jogar.";
            return "Bot "+currentBotNames()[botIndex]+", "+botThemeLabel()+". Toque duas vezes para escolher o nível e adicionar esse artista na sua mesa.";
        }
        if(state==State.ONLINE_BOT_LEVEL) return "Nível "+(botModeIndex==0?"dos bots, um por rodada":botModeIndex==1?"dos três bots":"do bot "+botName)+", "+botThemeLabel()+". "+(botLevel<3?botLevelNames[botLevel]:"voltar")+".";
        if(state==State.ONLINE_COMPETITION) return "Competição da mesa, categoria "+categoryName()+". "+competitions[competitionIndex]+".";
        if(state==State.ONLINE_TEAM){
            java.util.List<Team> pool=onlineTeamChoices();
            return "Seu time no online, categoria "+categoryName()+". "+pool.get(Math.max(0,Math.min(teamIndex,pool.size()-1))).name+".";
        }
        if(state==State.ONLINE_PERSON){ Team t=onlineTeamChoices().get(Math.max(0,Math.min(teamIndex,onlineTeamChoices().size()-1))); List<Player> people=realRoster(t); if(people.isEmpty()) return "Escolher jogador. O elenco real do "+t.name+" não foi publicado. Toque no centro para voltar e trocar de time."; return "Escolher jogador do "+t.name+". "+people.get(Math.min(personIndex,people.size()-1)).display()+". Toque duas vezes para jogar como essa pessoa."; }
        if(state==State.ONLINE_TABLE_NAME) return "Nome da mesa. "+tableNameOptions()[onlineTableNameIndex]+". Você pode escrever o nome no teclado normal do celular, letra por letra no teclado do jogo, ou escolher um nome pronto. Depois você escolhe mesa aberta para todo mundo ou mesa privada.";
        if(state==State.ONLINE_TABLE_VISIBILITY) return "Mesa aberta ou mesa privada? "+tableVisibilityOptions()[Math.max(0,Math.min(tableVisibilityIndex,2))]+". Mesa aberta aparece na lista para todo mundo. Mesa privada não aparece na lista, só entra quem você convidar.";
        if(state==State.ONLINE_LIST){ if(onlineTables.isEmpty()) return "Nenhuma mesa agora. Todas as mesas abertas, masculinas e femininas, aparecem aqui sozinhas quando alguém cria. Mesa privada de outra pessoa não aparece: só entra por convite. Toque no centro para voltar e criar uma mesa."; return tableSpoken(onlineTables.get(Math.min(onlineListIndex,onlineTables.size()-1))); }
        if(state==State.ONLINE_PLAYERS){ if(onlinePlayers.isEmpty()) return "Nenhum outro jogador conectado agora. Toque no centro para voltar."; return playerSpoken(onlinePlayers.get(Math.min(onlinePlayerIndex,onlinePlayers.size()-1))); }
        if(state==State.ONLINE_RANKING){ if(onlineRanking.isEmpty()) return "Ranking dos jogadores. Ninguém no ranking ainda. Toque no centro para voltar."; return rankingSpoken(Math.min(onlineRankingIndex,onlineRanking.size()-1))+" Deslize para passar o ranking e toque duas vezes para abrir o perfil."; }
        if(state==State.ONLINE_FRIENDS){ if(onlineFriends.isEmpty()) return "Meus amigos. Nenhum amigo ou solicitação agora. Toque no centro para voltar."; return friendSpoken(onlineFriends.get(Math.min(onlineFriendIndex,onlineFriends.size()-1))); }
        if(state==State.ONLINE_PROFILE) return profileSpoken()+" Opção: "+profileOptions()[Math.max(0,Math.min(onlineProfileIndex,profileOptions().length-1))]+".";
        if(state==State.ONLINE_MESSAGES){ if(onlineMessages.isEmpty()) return "Mensagens privadas. Nenhuma mensagem agora. Toque no centro para voltar."; return messageSpoken(onlineMessages.get(Math.min(onlineMessageIndex,onlineMessages.size()-1))); }
        if(state==State.ONLINE_CHAT) return "Chat "+chatWhere()+". É o mesmo chat: quem quer falar entra na voz ao vivo, quem não quer falar escreve em texto. "+chatOptions()[Math.max(0,Math.min(chatIndex,chatOptions().length-1))]+". Deslize para passar as opções e toque duas vezes para escolher.";
        if(state==State.ONLINE_WAIT) return tableSpoken(currentTable)+" Opção: "+onlineWaitOptions()[Math.max(0,Math.min(onlineWaitIndex,onlineWaitOptions().length-1))]+".";
        if(state==State.ONLINE_INVITE&&pendingInvite!=null) return "Convite recebido. "+spokenPerson(pendingInvite.optString("fromDisplayName"),pendingInvite.optString("fromUser"))+" convidou você para entrar na mesa "+pendingInvite.optString("tableName")+", "+pendingInvite.optString("competition")+", categoria "+pendingInvite.optString("category")+". Opção: "+invitePromptOptions()[Math.max(0,Math.min(invitePromptIndex,2))]+". Deslize para passar as opções e toque duas vezes para escolher.";
        if(state==State.ONLINE_FRIEND_REQUEST&&pendingFriendRequest!=null) return "Solicitação de amizade recebida. "+spokenPerson(pendingFriendRequest.optString("displayName"),pendingFriendRequest.optString("username"))+" quer ser seu amigo. Opção: "+friendRequestPromptOptions()[Math.max(0,Math.min(friendRequestPromptIndex,2))]+". Deslize para passar as opções e toque duas vezes para escolher.";
        return "";
    }
    private java.util.List<Team> onlineTeamChoices(){
        java.util.List<Team> pool=myPool();
        if(changingTableCategory) return pool;
        if(pendingJoinTableId.isEmpty()||currentTable==null) return pool;
        String hostTeam=currentTable.optString("hostTeam"), guestTeam=currentTable.optString("guestTeam");
        java.util.List<Team> out=new ArrayList<>();
        for(Team t:pool){
            if(t.name.equals(hostTeam)) out.add(t);
            else if(guestTeam.isEmpty()||t.name.equals(guestTeam)) out.add(t);
        }
        return out.isEmpty()?pool:out;
    }
    private Team findTeamByName(String name){
        for(Team t:myPool()) if(t.name.equals(name)) return t;
        return myPool().isEmpty()?null:myPool().get(0);
    }
    private void chooseOnlineCategory(String purpose){
        // Correção de Kauã: não escolher masculino/feminino na hora de
        // entrar/criar a mesa. A pessoa entra na mesa primeiro e escolhe a
        // categoria já dentro da mesa, na opção Categoria da mesa.
        onlinePurpose=purpose;
        if(competitionIndex>12) competitionIndex=0;
        state=State.ONLINE_COMPETITION;
        say(Speaker.NARRATOR,("invite".equals(purpose)?"Convidar "+inviteTargetUser+". Criar sua mesa. ":"Criar mesa. ")+"Primeiro escolha a competição. Masculino ou feminino você escolhe depois, já dentro da mesa.");
        showMenu(false);
    }
    private void changeTableCategoryInsideMesa(){
        if(currentTable==null||myTableId.isEmpty()){ say(Speaker.NARRATOR,"Categoria masculino ou feminino se escolhe dentro da mesa. Crie ou entre numa mesa primeiro."); return; }
        if(!iAmHost){ say(Speaker.NARRATOR,"Categoria desta mesa: "+tableCategorySpoken(currentTable)+". Quem troca masculino ou feminino é quem criou a mesa, aqui dentro da mesa."); return; }
        if(seatCount(currentTable)>1){ say(Speaker.NARRATOR,"Já tem gente ou bot sentado nesta mesa, então a categoria fica "+tableCategorySpoken(currentTable)+". Para trocar masculino ou feminino, escolha a categoria dentro da mesa antes de convidar ou adicionar bot."); return; }
        changingTableCategory=true;
        categoryIndex=tableCategoryIndex(currentTable)==1?0:1; saveCategoryMode();
        teamIndex=0; personIndex=0; chosenPersonName="";
        state=State.ONLINE_TEAM;
        say(Speaker.NARRATOR,"Dentro da mesa, categoria "+categoryName()+" escolhida. Agora escolha seu time "+categoryName()+" desta competição para a mesa ficar "+categoryName()+".");
        showMenu(false);
    }
    private void finishTableCategoryChange(){
        changingTableCategory=false;
        Team team=myPool().get(Math.max(0,Math.min(teamIndex,myPool().size()-1)));
        try{
            currentTable.put("category",categoryName()); currentTable.put("hostTeam",team.name);
            currentTable.put("hostPerson",modeIndex==1?chosenPersonName:""); currentTable.put("hostDisplayName",myDisplayName());
            org.json.JSONObject seats=currentTable.optJSONObject("seats");
            if(seats==null){ seats=new org.json.JSONObject(); currentTable.put("seats",seats); }
            seats.put("0",makeSeat(0,0,fbUid,onlineUser,myDisplayName(),team.name,modeIndex==1?chosenPersonName:"",false,1));
            org.json.JSONObject patch=new org.json.JSONObject();
            patch.put("category",categoryName()); patch.put("hostTeam",team.name);
            patch.put("hostPerson",modeIndex==1?chosenPersonName:""); patch.put("hostDisplayName",myDisplayName());
            patch.put("seats/0",seats.optJSONObject("0")); patch.put("updated",System.currentTimeMillis());
            http("PATCH",dbUrl("/tables/"+myTableId),patch.toString(),(c,b)->{});
        }catch(Exception ignored){}
        state=State.ONLINE_WAIT; onlineWaitIndex=0; publishPresence();
        say(Speaker.NARRATOR,"Pronto, dentro da mesa: categoria "+categoryName()+", seu time "+team.name+". Agora dá para convidar, adicionar bot ou esperar gente entrar.");
        showMenu(false); updateScreen();
    }
    private void afterOnlineCategoryChosen(){
        categoryIndex=onlineCategoryIndex; saveCategoryMode(); teamIndex=0; personIndex=0;
        if("list".equals(onlinePurpose)){ fetchTables(); return; }
        if(competitionIndex>12) competitionIndex=0;
        state=State.ONLINE_COMPETITION;
        say(Speaker.NARRATOR,("invite".equals(onlinePurpose)?"Convidar "+inviteTargetUser+". ":"Criar mesa. ")+"Categoria "+categoryName()+". Primeiro escolha a competição.");
        showMenu(false);
    }
    private void handleOnlineTouch(int zone){
        if(zone==1) confirmFeedback(); else touchFeedback();
        if(state==State.ONLINE_AUTH_CHOICE){
            clearSpeech();
            if(zone!=1) onlineAuthIndex=(onlineAuthIndex+1)%2;
            else { onlineTextPurpose=onlineAuthIndex==0?"user":"loginuser"; onlineTextBuilt=""; onlineLetterIndex=0; state=State.KEYBOARD_CHOICE;
                say(Speaker.NARRATOR,"Como você quer escrever seu nome de usuário e sua senha? Teclado normal do celular, com TalkBack, ou teclado do jogo, letra por letra."); showMenu(false); return; }
            showMenu(false); return;
        }
        if(state==State.ONLINE_TEXT){
            clearSpeech(); int count=onlineLetters.length()+2;
            if(zone==0) onlineLetterIndex=(onlineLetterIndex+count-1)%count;
            else if(zone==2) onlineLetterIndex=(onlineLetterIndex+1)%count;
            else {
                if(onlineLetterIndex==onlineLetters.length()){
                    if(!onlineTextBuilt.isEmpty()) onlineTextBuilt=onlineTextBuilt.substring(0,onlineTextBuilt.length()-1);
                    say(Speaker.NARRATOR,"Apaguei. Até agora: "+(onlineTextBuilt.isEmpty()?"vazio":onlineTextBuilt.length()+" caracteres")+".");
                } else if(onlineLetterIndex==onlineLetters.length()+1){ finishOnlineText(); return; }
                else {
                    if(onlineTextBuilt.length()<160) onlineTextBuilt+=onlineLetters.charAt(onlineLetterIndex);
                    boolean pass=onlineTextPurpose.contains("pass");
                    say(Speaker.NARRATOR,pass?("Senha com "+onlineTextBuilt.length()+" caracteres. Continue ou escolha terminar."):("Até agora: "+onlineTextBuilt+". Continue, escolha apagar letra se errar, ou terminar."));
                }
                scheduleIdleRepeat(); updateScreen(); return;
            }
            showMenu(false); return;
        }
        if(state==State.ONLINE_CATEGORY){
            clearSpeech(); int count=3;
            if(zone==0) onlineCategoryIndex=(onlineCategoryIndex+count-1)%count;
            else if(zone==2) onlineCategoryIndex=(onlineCategoryIndex+1)%count;
            else {
                if(onlineCategoryIndex>=2){ state=State.ONLINE_MENU; showMenu(false); return; }
                afterOnlineCategoryChosen(); return;
            }
            showMenu(false); return;
        }
        if(state==State.ONLINE_MENU){
            clearSpeech();
            if(zone==0) onlineMenuIndex=(onlineMenuIndex+onlineMenuOptions().length-1)%onlineMenuOptions().length;
            else if(zone==2) onlineMenuIndex=(onlineMenuIndex+1)%onlineMenuOptions().length;
            else {
                String opt=onlineMenuOptions()[Math.max(0,Math.min(onlineMenuIndex,onlineMenuOptions().length-1))];
                if(opt.equals("Criar mesa")) chooseOnlineCategory("create");
                else if(opt.equals("Entrar em uma mesa")) fetchTables();
                else if(opt.equals("Jogadores conectados")) fetchPlayers();
                else if(opt.equals("Ranking dos jogadores")) fetchRanking();
                else if(opt.equals("Meus amigos")) fetchFriends();
                else if(opt.equals("Histórico")) toggleOnlineHistory();
                else if(opt.startsWith("Histórico:")) say(Speaker.NARRATOR,opt.substring("Histórico: ".length()));
                else if(opt.startsWith("Histórico vazio")) say(Speaker.NARRATOR,"Histórico vazio. Nenhuma mensagem agora. Aperte em Histórico de novo para ocultar.");
                else if(opt.startsWith("Chat da sala principal")) openTextChat("lobby",State.ONLINE_MENU);
                else leaveOnline();
                return;
            }
            showMenu(false); return;
        }
        if(state==State.ONLINE_BOT_CATEGORY){
            clearSpeech(); int count=botCategories.length+1;
            if(zone==0) botCategoryIndex=(botCategoryIndex+count-1)%count;
            else if(zone==2) botCategoryIndex=(botCategoryIndex+1)%count;
            else {
                if(botCategoryIndex>=botCategories.length){ state=myTableId.isEmpty()?State.ONLINE_MENU:State.ONLINE_WAIT; showMenu(false); return; }
                botThemeIndex=0; botModeIndex=0; botIndex=0;
                if(botHasThemes()){ state=State.ONLINE_BOT_THEME;
                    say(Speaker.NARRATOR,botCategoryIndex==1?"Música. Escolha o tipo de música: sertanejo, funk, pagode, pop, rap e trap ou forró.":"Novela. Escolha a novela: Quem Ama Cuida, Vale Tudo, Três Graças, Coração Acelerado, A Nobreza do Amor ou Êta Mundo Melhor!");
                } else { state=State.ONLINE_BOT_MODE;
                    say(Speaker.NARRATOR,botCategories[botCategoryIndex]+". Como você quer jogar? Uma rodada com cada um, com três, ou escolher um artista.");
                }
                showMenu(false); return;
            }
            showMenu(false); return;
        }
        if(state==State.ONLINE_BOT_THEME){
            clearSpeech(); int count=botThemeNames[botCategoryIndex].length+1;
            if(zone==0) botThemeIndex=(botThemeIndex+count-1)%count;
            else if(zone==2) botThemeIndex=(botThemeIndex+1)%count;
            else {
                if(botThemeIndex>=botThemeNames[botCategoryIndex].length){ state=State.ONLINE_BOT_CATEGORY; showMenu(false); return; }
                botModeIndex=0; botIndex=0; state=State.ONLINE_BOT_MODE;
                say(Speaker.NARRATOR,botThemeLabel()+". Como você quer jogar? Uma rodada com cada um, com três, ou escolher um artista.");
                showMenu(false); return;
            }
            showMenu(false); return;
        }
        if(state==State.ONLINE_BOT_MODE){
            clearSpeech(); int count=botModeNames.length+1;
            if(zone==0) botModeIndex=(botModeIndex+count-1)%count;
            else if(zone==2) botModeIndex=(botModeIndex+1)%count;
            else {
                if(botModeIndex>=botModeNames.length){ state=botHasThemes()?State.ONLINE_BOT_THEME:State.ONLINE_BOT_CATEGORY; showMenu(false); return; }
                botCategoryName=botCategories[botCategoryIndex]; botThemeName=currentBotThemeName(); botLevel=1;
                if(botModeIndex==2){ botIndex=0; state=State.ONLINE_BOT_LIST;
                    say(Speaker.NARRATOR,botThemeLabel()+". Escolha um artista para entrar na sua mesa.");
                } else { botName=currentBotNames()[0]; state=State.ONLINE_BOT_LEVEL;
                    say(Speaker.NARRATOR,botModeIndex==0?botThemeLabel()+". Você joga uma rodada com cada um, começando por "+botName+", até passar por todos os "+currentBotNames().length+". Escolha o nível.":botThemeLabel()+". Entram três bots de uma vez: "+currentBotNames()[0]+", "+currentBotNames()[1]+" e "+currentBotNames()[2]+". Escolha o nível.");
                }
                showMenu(false); return;
            }
            showMenu(false); return;
        }
        if(state==State.ONLINE_BOT_LIST){
            clearSpeech(); int count=currentBotNames().length+1;
            if(zone==0) botIndex=(botIndex+count-1)%count;
            else if(zone==2) botIndex=(botIndex+1)%count;
            else {
                if(botIndex>=currentBotNames().length){ state=State.ONLINE_BOT_MODE; showMenu(false); return; }
                botName=currentBotNames()[botIndex]; botCategoryName=botCategories[botCategoryIndex]; botThemeName=currentBotThemeName(); botLevel=1;
                state=State.ONLINE_BOT_LEVEL;
                say(Speaker.NARRATOR,"Bot "+botName+", "+botThemeLabel()+". Escolha o nível: fácil, médio ou difícil.");
                showMenu(false); return;
            }
            showMenu(false); return;
        }
        if(state==State.ONLINE_BOT_LEVEL){
            clearSpeech(); int count=4;
            if(zone==0) botLevel=(botLevel+count-1)%count;
            else if(zone==2) botLevel=(botLevel+1)%count;
            else {
                if(botLevel>=3){ botLevel=1; state=botModeIndex==2?State.ONLINE_BOT_LIST:State.ONLINE_BOT_MODE; showMenu(false); return; }
                addBotToMyTable(); return;
            }
            showMenu(false); return;
        }
        if(state==State.ONLINE_COMPETITION){
            clearSpeech();
            if(zone==0) competitionIndex=(competitionIndex+12)%13;
            else if(zone==2) competitionIndex=(competitionIndex+1)%13;
            else { teamIndex=0; state=State.ONLINE_TEAM; say(Speaker.NARRATOR,"Competição da mesa: "+competitions[competitionIndex]+", categoria "+categoryName()+". Agora escolha seu time."); showMenu(false); return; }
            showMenu(false); return;
        }
        if(state==State.ONLINE_TEAM){
            clearSpeech(); java.util.List<Team> pool=onlineTeamChoices();
            if(zone==0) teamIndex=(teamIndex+pool.size()-1)%pool.size();
            else if(zone==2) teamIndex=(teamIndex+1)%pool.size();
            else {
                chosenPersonName=""; personIndex=0;
                if(modeIndex==1){ state=State.ONLINE_PERSON; say(Speaker.NARRATOR,"Seu time: "+pool.get(teamIndex).name+". Agora escolha uma pessoa real deste elenco para jogar como ela."); }
                else afterOnlineTeamChosen();
                showMenu(false); return;
            }
            showMenu(false); return;
        }
        if(state==State.ONLINE_PERSON){
            clearSpeech(); Team t=onlineTeamChoices().get(Math.max(0,Math.min(teamIndex,onlineTeamChoices().size()-1))); List<Player> people=realRoster(t);
            if(people.isEmpty()){ if(zone==1) state=State.ONLINE_TEAM; showMenu(false); return; }
            if(zone==0) personIndex=(personIndex+people.size()-1)%people.size();
            else if(zone==2) personIndex=(personIndex+1)%people.size();
            else { chosenPersonName=people.get(personIndex).name; say(Speaker.NARRATOR,"Você joga como "+chosenPersonName+", do "+t.name+"."); afterOnlineTeamChosen(); showMenu(false); return; }
            showMenu(false); return;
        }
        if(state==State.ONLINE_TABLE_NAME){
            clearSpeech();
            if(zone==0) onlineTableNameIndex=(onlineTableNameIndex+tableNameOptions().length-1)%tableNameOptions().length;
            else if(zone==2) onlineTableNameIndex=(onlineTableNameIndex+1)%tableNameOptions().length;
            else {
                if(onlineTableNameIndex==0){ showNormalKeyboard("tableName"); return; }
                if(onlineTableNameIndex==1){ onlineTextPurpose="tableName"; onlineTextBuilt=""; onlineLetterIndex=0; state=State.ONLINE_TEXT;
                    say(Speaker.NARRATOR,"Teclado do jogo, letra por letra. Monte o nome da mesa."); showMenu(false); return; }
                askTableVisibility(tableNameOptions()[onlineTableNameIndex]); return;
            }
            showMenu(false); return;
        }
        if(state==State.ONLINE_TABLE_VISIBILITY){
            clearSpeech();
            if(zone==0) tableVisibilityIndex=(tableVisibilityIndex+2)%3;
            else if(zone==2) tableVisibilityIndex=(tableVisibilityIndex+1)%3;
            else {
                if(tableVisibilityIndex>=2){ state=State.ONLINE_TABLE_NAME; showMenu(false); return; }
                createTable(pendingTableName,tableVisibilityIndex==1); return;
            }
            showMenu(false); return;
        }
        if(state==State.ONLINE_LIST){
            clearSpeech();
            if(onlineTables.isEmpty()){ if(zone==1){ state=State.ONLINE_MENU; showMenu(false);} return; }
            if(zone==0) onlineListIndex=(onlineListIndex+onlineTables.size()-1)%onlineTables.size();
            else if(zone==2) onlineListIndex=(onlineListIndex+1)%onlineTables.size();
            else {
                org.json.JSONObject t=onlineTables.get(onlineListIndex);
                if(isTableOpen(t)){
                    if(fbUid.equals(t.optString("hostUid"))){ myTableId=t.optString("id"); currentTable=t; iAmHost=true; mySeat=0; mySide=0; state=State.ONLINE_WAIT; onlineWaitIndex=0; say(Speaker.NARRATOR,"Essa mesa é sua. "+tableSpoken(t)); showMenu(false); return; }
                    pendingJoinTableId=t.optString("id"); currentTable=t; joiningViaInvite=false;
                    categoryIndex=tableCategoryIndex(t);
                    competitionIndex=Math.max(0,Math.min(12,t.optInt("competitionIndex",0)));
                    teamIndex=0; state=State.ONLINE_TEAM;
                    say(Speaker.NARRATOR,"Entrando em uma mesa aberta: "+t.optString("name")+", "+t.optString("competition")+", categoria "+tableCategorySpoken(t)+". Escolha seu time. Se escolher o time de quem criou, você joga no mesmo lado; outro time joga contra.");
                    showMenu(false);
                } else spectateTable(t);
                return;
            }
            showMenu(false); return;
        }
        if(state==State.ONLINE_PLAYERS){
            clearSpeech();
            if(onlinePlayers.isEmpty()){ if(zone==1){ state=State.ONLINE_MENU; showMenu(false);} return; }
            if(zone==0) onlinePlayerIndex=(onlinePlayerIndex+onlinePlayers.size()-1)%onlinePlayers.size();
            else if(zone==2) onlinePlayerIndex=(onlinePlayerIndex+1)%onlinePlayers.size();
            else openProfile(onlinePlayers.get(onlinePlayerIndex));
            showMenu(false); return;
        }
        if(state==State.ONLINE_RANKING){
            clearSpeech();
            int count=onlineRanking.size()+1;
            if(zone==0) onlineRankingIndex=(onlineRankingIndex+count-1)%count;
            else if(zone==2) onlineRankingIndex=(onlineRankingIndex+1)%count;
            else {
                if(onlineRankingIndex>=onlineRanking.size()){ state=State.ONLINE_MENU; showMenu(false); return; }
                openProfile(onlineRanking.get(onlineRankingIndex)); return;
            }
            showMenu(false); return;
        }
        if(state==State.ONLINE_FRIENDS){
            clearSpeech();
            int count=onlineFriends.size()+1;
            if(zone==0) onlineFriendIndex=(onlineFriendIndex+count-1)%count;
            else if(zone==2) onlineFriendIndex=(onlineFriendIndex+1)%count;
            else if(onlineFriendIndex>=onlineFriends.size()){ state=friendsReturnState; showMenu(false); return; }
            else openProfile(onlineFriends.get(onlineFriendIndex));
            showMenu(false); return;
        }
        if(state==State.ONLINE_PROFILE){
            clearSpeech(); String[] opts=profileOptions();
            if(zone==0) onlineProfileIndex=(onlineProfileIndex+opts.length-1)%opts.length;
            else if(zone==2) onlineProfileIndex=(onlineProfileIndex+1)%opts.length;
            else handleProfileOption(opts[onlineProfileIndex]);
            showMenu(false); return;
        }
        if(state==State.ONLINE_MESSAGES){
            clearSpeech();
            if(onlineMessages.isEmpty()){ if(zone==1){ state=State.ONLINE_MENU; showMenu(false);} return; }
            if(zone==0) onlineMessageIndex=(onlineMessageIndex+onlineMessages.size()-1)%onlineMessages.size();
            else if(zone==2) onlineMessageIndex=(onlineMessageIndex+1)%onlineMessages.size();
            else say(Speaker.NARRATOR,messageSpoken(onlineMessages.get(onlineMessageIndex)));
            showMenu(false); return;
        }
        if(state==State.ONLINE_INVITE){
            clearSpeech();
            if(zone==0) invitePromptIndex=(invitePromptIndex+2)%3;
            else if(zone==2) invitePromptIndex=(invitePromptIndex+1)%3;
            else if(invitePromptIndex==0&&pendingInvite!=null){
                String tid=pendingInvite.optString("tableId");
                http("DELETE",dbUrl("/invites/"+fbUid),null,(c,b)->{});
                pendingInvite=null;
                if(!onlineActive){ onlineActive=true; handler.removeCallbacks(onlinePoll); handler.post(onlinePoll); publishPresence(); publishProfile(false); }
                http("GET",dbUrl("/tables/"+tid),null,(code,body)->{
                    try{ org.json.JSONObject t=new org.json.JSONObject(body); t.put("id",tid);
                        if(!isTableOpen(t)){ say(Speaker.NARRATOR,"Essa mesa já encheu, começou ou fechou."); state=State.ONLINE_MENU; showMenu(false); return; }
                        pendingJoinTableId=tid; currentTable=t; joiningViaInvite=true;
                        categoryIndex=tableCategoryIndex(t);
                        competitionIndex=Math.max(0,Math.min(12,t.optInt("competitionIndex",0)));
                        teamIndex=0; state=State.ONLINE_TEAM;
                        say(Speaker.NARRATOR,"Convite aceito. Escolha seu time para entrar na mesa, categoria "+tableCategorySpoken(t)+"."); showMenu(false);
                    }catch(Exception e){ say(Speaker.NARRATOR,"Não consegui entrar nessa mesa agora."); state=State.ONLINE_MENU; showMenu(false); }
                });
                return;
            } else if(invitePromptIndex==1){
                http("DELETE",dbUrl("/invites/"+fbUid),null,(c,b)->{});
                pendingInvite=null; returnFromInvitePrompt("Convite recusado."); return;
            } else { snoozeTableInvite(); return; }
            showMenu(false); return;
        }
        if(state==State.ONLINE_FRIEND_REQUEST){
            clearSpeech();
            if(zone==0) friendRequestPromptIndex=(friendRequestPromptIndex+2)%3;
            else if(zone==2) friendRequestPromptIndex=(friendRequestPromptIndex+1)%3;
            else if(friendRequestPromptIndex==0&&pendingFriendRequest!=null){
                org.json.JSONObject req=pendingFriendRequest; pendingFriendRequest=null;
                acceptFriendRequest(req,()->returnFromInvitePrompt("Agora vocês são amigos: "+spokenPerson(req.optString("displayName"),req.optString("username"))+"."));
                return;
            } else if(friendRequestPromptIndex==1&&pendingFriendRequest!=null){
                String uid=pendingFriendRequest.optString("uid"); pendingFriendRequest=null;
                friendRequestUids.remove(uid);
                http("DELETE",dbUrl("/friendRequests/"+fbUid+"/"+uid),null,(c,b)->{});
                returnFromInvitePrompt("Solicitação de amizade recusada."); return;
            } else { snoozeFriendRequest(); return; }
            showMenu(false); return;
        }
        if(state==State.ONLINE_CHAT){
            clearSpeech(); String[] opts=chatOptions();
            if(zone==0) chatIndex=(chatIndex+opts.length-1)%opts.length;
            else if(zone==2) chatIndex=(chatIndex+1)%opts.length;
            else {
                String opt=opts[Math.max(0,Math.min(chatIndex,opts.length-1))];
                if(opt.startsWith("Falar por voz")){ toggleVoiceChat(); }
                else if(opt.startsWith("Sair da voz")){ leaveLiveVoice(true); }
                else if(opt.startsWith("Escrever")){ onlineTextPurpose="textChat"; onlineTextBuilt=""; onlineLetterIndex=0;
                    say(Speaker.NARRATOR,"Escrever no chat de texto "+chatWhere()+". Escreva no teclado normal ou monte letra por letra no teclado do jogo.");
                    showNormalKeyboard("textChat"); return; }
                else if(opt.startsWith("Voltar")){ closeTextChat(); return; }
                else say(Speaker.NARRATOR,opt);
            }
            showMenu(false); return;
        }
        if(state==State.ONLINE_WAIT){
            clearSpeech(); String[] opts=onlineWaitOptions();
            if(zone==0) onlineWaitIndex=(onlineWaitIndex+opts.length-1)%opts.length;
            else if(zone==2) onlineWaitIndex=(onlineWaitIndex+1)%opts.length;
            else handleWaitOption(opts[Math.max(0,Math.min(onlineWaitIndex,opts.length-1))]);
            showMenu(false); return;
        }
        if(state==State.ONLINE_MATCH){
            if("finished".equals(onlinePhase)){ if(zone==1&&iAmHost&&botRotationHasNext()) advanceBotRotation(); else leaveCurrentTable(false); return; }
            if(iAmSpectator){ if(zone==1) leaveCurrentTable(false); else say(Speaker.NARRATOR,"Assistindo a mesa. "+onlineScoreText()+" Toque no centro para voltar aos menus."); return; }
            if("attack".equals(onlinePhase)) onlineAttackTouch(zone);
            else if("defend".equals(onlinePhase)) onlineDefendTouch(zone);
            else say(Speaker.NARRATOR,"Esperando o lance. "+onlineScoreText()+" Toque com dois dedos para pausar e voltar aos menus. Toque com três dedos para entrar na voz ao vivo ou silenciar o microfone.");
            return;
        }
    }
    private void patchTableMesaOptions(){
        if(currentTable==null||!iAmHost) return;
        try{ currentTable.put("matchSolo",onlineSolo); currentTable.put("matchDurationIndex",onlineMatchDurationIndex); }catch(Exception ignored){}
        http("PATCH",dbUrl("/tables/"+myTableId),"{\"matchSolo\":"+(onlineSolo?"true":"false")+",\"matchDurationIndex\":"+onlineMatchDurationIndex+",\"updated\":"+System.currentTimeMillis()+"}",(c,b)->{});
    }
    private void handleWaitOption(String opt){
        if(opt.startsWith("Começar")) startTableMatch();
        else if(opt.startsWith("Opções da mesa")){
            onlineSolo=!onlineSolo; patchTableMesaOptions();
            say(Speaker.NARRATOR,onlineSolo?"Opções da mesa: jogar só com um. Só uma pessoa de cada lado, sem companheiros e sem substituição. Se já tiver mais gente sentada, a partida não começa assim.":"Opções da mesa: jogar com os três titulares do seu time. Ao começar, os lugares vazios são completados com titulares companheiros: você e dois companheiros em quadra, e três do outro lado, com substituição no intervalo.");
        }
        else if(opt.startsWith("Tempo da mesa")){
            onlineMatchDurationIndex=(onlineMatchDurationIndex+1)%matchDurationLabels.length;
            matchDurationIndex=onlineMatchDurationIndex; saveMatchOptions(); patchTableMesaOptions();
            say(Speaker.NARRATOR,"Tempo da mesa: "+matchDurationLabelFor(onlineMatchDurationIndex)+". O relógio é de verdade, começa com a partida e o dono da mesa anuncia o intervalo e o tempo esgotado para todo mundo.");
        }
        else if(opt.startsWith("Mesa aberta para todo mundo")||opt.startsWith("Mesa privada")){
            boolean makePrivate=!isTablePrivate(currentTable);
            try{ currentTable.put("visibility",makePrivate?"private":"public"); currentTable.put("privateTable",makePrivate); }catch(Exception ignored){}
            http("PATCH",dbUrl("/tables/"+myTableId),"{\"visibility\":\""+(makePrivate?"private":"public")+"\",\"privateTable\":"+(makePrivate?"true":"false")+",\"updated\":"+System.currentTimeMillis()+"}",(c,b)->{});
            say(Speaker.NARRATOR,makePrivate?"Agora sua mesa é privada. Ela saiu da lista Entrar em uma mesa: só entra quem você convidar. Quem já está sentado continua na mesa.":"Agora sua mesa é aberta para todo mundo. Ela aparece na lista Entrar em uma mesa, masculina ou feminina, para qualquer pessoa entrar.");
        }
        else if(opt.startsWith("Adicionar bot")){ botCategoryIndex=0; state=State.ONLINE_BOT_CATEGORY; say(Speaker.NARRATOR,"Adicionar bot à sua mesa. Escolha Futebol, Música, Novela ou Engraçado."); }
        else if(opt.startsWith("Categoria da mesa")) changeTableCategoryInsideMesa();
        else if(opt.equals("Meus amigos")) fetchFriends(State.ONLINE_WAIT);
        else if(opt.startsWith("Convidar")) fetchPlayers();
        else if(opt.startsWith("Chat da mesa")) openTextChat(myTableId,State.ONLINE_WAIT);
        else if(opt.startsWith("Ver estatísticas")||opt.startsWith("Ouvir")) say(Speaker.NARRATOR,tableSpoken(currentTable));
        else leaveCurrentTable(true);
    }
    private void finishOnlineText(){ finishOnlineTextValue(false); }
    private boolean finishOnlineTextValue(boolean fromNormal){
        String v=onlineTextBuilt.trim();
        if(onlineTextPurpose.equals("tableName")){
            if(v.length()<3||cleanName(v).isEmpty()){ say(Speaker.NARRATOR,"Nome da mesa muito curto ou não pode ser usado. Escolha outro nome."); if(!fromNormal)scheduleIdleRepeat(); return false; }
            onlineTextBuilt=""; if(fromNormal) hideNormalKeyboard(); askTableVisibility(v); return true;
        }
        if(onlineTextPurpose.equals("privateMessage")){
            if(v.isEmpty()){ say(Speaker.NARRATOR,"Mensagem vazia. Escreva alguma coisa."); return false; }
            onlineTextBuilt=""; if(fromNormal) hideNormalKeyboard(); sendPrivateMessage(v); return true;
        }
        if(onlineTextPurpose.equals("textChat")){
            if(v.isEmpty()){ say(Speaker.NARRATOR,"Mensagem vazia. Escreva alguma coisa."); return false; }
            onlineTextBuilt=""; if(fromNormal) hideNormalKeyboard(); sendTextChat(v); return true;
        }
        if(onlineTextPurpose.equals("user")||onlineTextPurpose.equals("loginuser")){
            v=v.replace(" ","");
            if(v.length()<3){ say(Speaker.NARRATOR,"Nome de usuário muito curto. Use pelo menos três letras ou números, sem espaço."); if(!fromNormal)scheduleIdleRepeat(); return false; }
            if(cleanName(v).isEmpty()){ say(Speaker.NARRATOR,"Esse nome não pode ser usado. Escolha outro nome de usuário."); onlineTextBuilt=""; if(!fromNormal)scheduleIdleRepeat(); return false; }
            onlinePendingUser=v.toLowerCase();
            onlineTextPurpose=onlineTextPurpose.equals("user")?"pass":"loginpass";
            onlineTextBuilt=""; onlineLetterIndex=0;
            if(fromNormal){ say(Speaker.NARRATOR,"Nome de usuário: "+onlinePendingUser+". Agora escreva sua senha no teclado normal, pelo menos seis letras ou números."); showNormalKeyboard("online"); }
            else { say(Speaker.NARRATOR,"Nome de usuário: "+onlinePendingUser+". Agora monte sua senha, pelo menos seis letras ou números. A senha não é falada, só conto os caracteres."); showMenu(false); }
            return true;
        }
        if(v.length()<6){ say(Speaker.NARRATOR,"Senha muito curta. Use pelo menos seis letras ou números."); if(!fromNormal)scheduleIdleRepeat(); return false; }
        boolean create=onlineTextPurpose.equals("pass");
        onlineTextBuilt=""; if(fromNormal) hideNormalKeyboard(); authSubmit(create,onlinePendingUser,v); return true;
    }
    private void afterOnlineTeamChosen(){
        if(changingTableCategory){ finishTableCategoryChange(); return; }
        if(!pendingJoinTableId.isEmpty()){ joinTable(); return; }
        onlineTableNameIndex=0; state=State.ONLINE_TABLE_NAME;
        say(Speaker.NARRATOR,"Agora escolha o nome da mesa.");
    }
    private void openProfile(org.json.JSONObject base){
        if(base==null) return;
        profileReturnState=state;
        profileTarget=base; onlineProfileIndex=0; state=State.ONLINE_PROFILE;
        say(Speaker.NARRATOR,profileSpoken());
        String uid=base.optString("uid");
        if(!uid.isEmpty()){
            // Confere a relação de verdade: já amigo ou solicitação já enviada
            // não mostra "Mandar convite de amigo" de novo, venha de onde vier
            // (meus amigos, jogadores conectados ou ranking).
            if(friendUids.contains(uid)){ try{base.put("kind","friend");}catch(Exception ignored){} }
            http("GET",dbUrl("/friends/"+fbUid+"/"+uid),null,(c,b)->{
                if(b!=null&&!b.equals("null")&&!b.isEmpty()){
                    friendUids.add(uid);
                    if(profileTarget!=null&&uid.equals(profileTarget.optString("uid"))&&state==State.ONLINE_PROFILE){
                        try{profileTarget.put("kind","friend");}catch(Exception ignored){}
                        say(Speaker.NARRATOR,"Vocês já são amigos."); showMenu(false);
                    }
                }
            });
            http("GET",dbUrl("/friendRequests/"+uid+"/"+fbUid),null,(c,b)->{
                if(b!=null&&!b.equals("null")&&!b.isEmpty()&&profileTarget!=null&&uid.equals(profileTarget.optString("uid"))&&state==State.ONLINE_PROFILE
                        &&!"friend".equals(profileTarget.optString("kind"))&&!"request".equals(profileTarget.optString("kind"))){
                    try{profileTarget.put("kind","sent");}catch(Exception ignored){}
                    showMenu(false);
                }
            });
            http("GET",dbUrl("/profiles/"+uid),null,(code,body)->{
                try{
                    org.json.JSONObject pr=new org.json.JSONObject(body);
                    pr.put("uid",uid);
                    String kind=profileTarget!=null&&uid.equals(profileTarget.optString("uid"))?profileTarget.optString("kind"):base.optString("kind");
                    pr.put("kind",kind); pr.put("state",base.optString("state"));
                    if(pr.optString("username").isEmpty()) pr.put("username",base.optString("username"));
                    if(pr.optString("displayName").isEmpty()) pr.put("displayName",base.optString("displayName"));
                    if(profileTarget!=null&&uid.equals(profileTarget.optString("uid"))){
                        profileTarget=pr; if(state==State.ONLINE_PROFILE){ say(Speaker.NARRATOR,profileSpoken()); showMenu(false); }
                    }
                }catch(Exception ignored){}
            });
        }
        showMenu(false);
    }
    private void handleProfileOption(String opt){
        if(profileTarget==null){ state=State.ONLINE_MENU; return; }
        String uid=profileTarget.optString("uid"), user=profileTarget.optString("username");
        if(opt.startsWith("Ouvir")){ say(Speaker.NARRATOR,profileSpoken()); return; }
        if(opt.startsWith("Voltar")){ state=profileReturnState==State.ONLINE_PROFILE?State.ONLINE_MENU:profileReturnState; return; }
        if(opt.startsWith("Mandar mensagem privada")||opt.startsWith("Enviar mensagem")){
            onlineTextPurpose="privateMessage"; onlineTextBuilt=""; onlineLetterIndex=0;
            say(Speaker.NARRATOR,"Mensagem privada para "+spokenPerson(profileTarget.optString("displayName"),user)+". Escreva no teclado normal ou monte letra por letra.");
            showNormalKeyboard("privateMessage"); return;
        }
        if(opt.startsWith("Mandar convite de amigo")||opt.startsWith("Enviar solicitação")){
            String body="{\"fromUid\":\""+fbUid+"\",\"fromUser\":\""+esc(onlineUser)+"\",\"fromDisplayName\":\""+esc(myDisplayName())+"\",\"ts\":"+System.currentTimeMillis()+"}";
            http("PUT",dbUrl("/friendRequests/"+uid+"/"+fbUid),body,(c,b)->{
                if(c>=200&&c<300){ try{profileTarget.put("kind","sent");}catch(Exception ignored){} onlineProfileIndex=0; }
                say(Speaker.NARRATOR,c>=200&&c<300?"Solicitação de amizade enviada para "+spokenPerson(profileTarget.optString("displayName"),user)+".":"Não consegui enviar a solicitação agora.");
                if(state==State.ONLINE_PROFILE) showMenu(false);
            });
            return;
        }
        if(opt.startsWith("Aceitar")){
            String mine="{\"username\":\""+esc(user)+"\",\"displayName\":\""+esc(profileTarget.optString("displayName"))+"\",\"since\":"+System.currentTimeMillis()+"}";
            String theirs="{\"username\":\""+esc(onlineUser)+"\",\"displayName\":\""+esc(myDisplayName())+"\",\"since\":"+System.currentTimeMillis()+"}";
            http("PUT",dbUrl("/friends/"+fbUid+"/"+uid),mine,(c,b)->{
                http("PUT",dbUrl("/friends/"+uid+"/"+fbUid),theirs,(c2,b2)->{
                    http("DELETE",dbUrl("/friendRequests/"+fbUid+"/"+uid),null,(c3,b3)->{});
                    friendUids.add(uid); friendRequestUids.remove(uid);
                    try{profileTarget.put("kind","friend");}catch(Exception ignored){}
                    say(Speaker.NARRATOR,"Agora vocês são amigos: "+spokenPerson(profileTarget.optString("displayName"),user)+".");
                    fetchFriends(friendsReturnState);
                });
            });
            return;
        }
        if(opt.startsWith("Recusar")){
            friendRequestUids.remove(uid);
            http("DELETE",dbUrl("/friendRequests/"+fbUid+"/"+uid),null,(c,b)->{ say(Speaker.NARRATOR,"Solicitação recusada."); fetchFriends(friendsReturnState); });
            return;
        }
        if(opt.startsWith("Convidar")){
            inviteTargetUid=uid; inviteTargetUser=user;
            if(!myTableId.isEmpty()&&currentTable!=null&&isTableOpen(currentTable)){ sendInvite(); state=State.ONLINE_WAIT; }
            else { say(Speaker.NARRATOR,"Para convidar, primeiro crie a sua mesa. Depois convide pelo perfil ou por jogadores conectados."); chooseOnlineCategory("invite"); }
        }
    }
    private void sendPrivateMessage(String text){
        if(profileTarget==null) return;
        String uid=profileTarget.optString("uid");
        String id=System.currentTimeMillis()+"-"+fbUid.substring(0,Math.min(6,fbUid.length()));
        String body="{\"fromUid\":\""+fbUid+"\",\"fromUser\":\""+esc(onlineUser)+"\",\"fromDisplayName\":\""+esc(myDisplayName())+"\",\"text\":\""+esc(text)+"\",\"ts\":"+System.currentTimeMillis()+"}";
        http("PUT",dbUrl("/messages/"+uid+"/"+id),body,(c,b)->{
            say(Speaker.NARRATOR,c>=200&&c<300?"Mensagem privada enviada para "+spokenPerson(profileTarget.optString("displayName"),profileTarget.optString("username"))+".":"Não consegui enviar a mensagem agora.");
            state=State.ONLINE_PROFILE; showMenu(false);
        });
    }
    private void fetchFriends(){ fetchFriends(State.ONLINE_MENU); }
    private void fetchFriends(State back){
        friendsReturnState=back==null?State.ONLINE_MENU:back;
        say(Speaker.NARRATOR,"Buscando meus amigos e solicitações.");
        http("GET",dbUrl("/friends/"+fbUid),null,(code,body)->{
            onlineFriends.clear(); friendUids.clear(); friendRequestUids.clear();
            try{ org.json.JSONObject j=new org.json.JSONObject(body); java.util.Iterator<String> it=j.keys();
                while(it.hasNext()){ String uid=it.next(); org.json.JSONObject f=j.optJSONObject(uid); if(f==null)continue; f.put("uid",uid); f.put("kind","friend"); friendUids.add(uid); onlineFriends.add(f); }
            }catch(Exception ignored){}
            http("GET",dbUrl("/friendRequests/"+fbUid),null,(c2,b2)->{
                try{ org.json.JSONObject j=new org.json.JSONObject(b2); java.util.Iterator<String> it=j.keys();
                    while(it.hasNext()){ String uid=it.next(); org.json.JSONObject r=j.optJSONObject(uid); if(r==null)continue;
                        org.json.JSONObject f=new org.json.JSONObject(); f.put("uid",uid); f.put("kind","request");
                        f.put("username",r.optString("fromUser")); f.put("displayName",r.optString("fromDisplayName")); friendRequestUids.add(uid); onlineFriends.add(0,f); }
                }catch(Exception ignored){}
                // Estado atual dos amigos pela presença.
                http("GET",dbUrl("/presence"),null,(c3,b3)->{
                    try{ org.json.JSONObject pres=new org.json.JSONObject(b3); long now=System.currentTimeMillis();
                        for(org.json.JSONObject f:onlineFriends){ org.json.JSONObject p=pres.optJSONObject(f.optString("uid"));
                            if(p!=null&&now-p.optLong("ts",0)<40000){ f.put("state",p.optString("state")); if(f.optString("displayName").isEmpty())f.put("displayName",p.optString("displayName")); }
                            else if("friend".equals(f.optString("kind"))) f.put("state","fora do online agora"); }
                    }catch(Exception ignored){}
                    onlineFriendIndex=0; state=State.ONLINE_FRIENDS;
                    say(Speaker.NARRATOR,onlineFriends.isEmpty()?"Meus amigos. Nenhum amigo ou solicitação agora.":onlineFriends.size()+" amigos ou solicitações. "+friendSpoken(onlineFriends.get(0))+(friendsReturnState==State.ONLINE_WAIT?" Você continua na mesa; voltar retorna para a mesa.":""));
                    showMenu(false);
                });
            });
        });
    }

    // Chat ÚNICO da sala principal e da mesa (correção de Kauã): é o
    // mesmo chat; a pessoa escolhe falar na voz ao vivo ou escrever em
    // texto. Não são dois chats separados.
    // Nós: /chatLobby/{id} e /chatTable/{mesa}/{id}; leitura de quem está
    // logado, escrita só da própria mensagem nova (regras guardadas).
    private String chatWhere(){ return "lobby".equals(chatScope)?"da sala principal":"da mesa"; }
    private String chatLabel(String where){ return "Chat da "+where+": voz ao vivo ou texto"; }
    private String chatPath(String scope){ return "lobby".equals(scope)?"/chatLobby":"/chatTable/"+scope; }
    private String[] chatOptions(){
        java.util.List<String> o=new ArrayList<>();
        o.add(voiceLabel(chatWhere()));
        o.add("Escrever no chat de texto "+chatWhere());
        if(chatMessages.isEmpty()) o.add("Nenhuma mensagem no chat de texto "+chatWhere()+" ainda");
        else for(org.json.JSONObject m:chatMessages) o.add(messageSpoken(m));
        if(liveVoiceWanted) o.add("Sair da voz ao vivo");
        o.add("Voltar");
        return o.toArray(new String[0]);
    }
    private void openTextChat(String scope,State back){
        if(scope==null||scope.isEmpty()){ say(Speaker.NARRATOR,"Chat de texto da mesa fica dentro da sua mesa. Crie ou entre numa mesa primeiro."); return; }
        chatScope=scope; chatReturn=back; chatIndex=0; state=State.ONLINE_CHAT;
        say(Speaker.NARRATOR,"Chat "+chatWhere()+". É o mesmo chat: quem quer falar entra na voz ao vivo, quem não quer falar escreve em texto. Buscando as mensagens de texto. Primeira opção: falar por voz ao vivo; deslizando você encontra escrever, as mensagens e voltar.");
        fetchTextChat(scope,false); showMenu(false); updateScreen();
    }
    private void closeTextChat(){
        state=chatReturn; showMenu(false); updateScreen();
    }
    private void fetchTextChat(final String scope,final boolean quiet){
        if(chatInFlight||fbUid.isEmpty()||fbIdToken.isEmpty()) return;
        chatInFlight=true;
        http("GET",dbUrl(chatPath(scope)),null,(code,body)->{
            chatInFlight=false;
            java.util.List<org.json.JSONObject> all=new ArrayList<>();
            try{ org.json.JSONObject j=new org.json.JSONObject(body); java.util.Iterator<String> it=j.keys();
                while(it.hasNext()){ String id=it.next(); org.json.JSONObject m=j.optJSONObject(id); if(m==null)continue; m.put("id",id); all.add(m); }
            }catch(Exception ignored){}
            java.util.Collections.sort(all,(a,b)->Long.compare(a.optLong("ts",0),b.optLong("ts",0)));
            if(all.size()>50) all=new ArrayList<>(all.subList(all.size()-50,all.size()));
            long seen="lobby".equals(scope)?lastLobbyChatTs:lastTableChatTs;
            org.json.JSONObject newest=null;
            for(org.json.JSONObject m:all) if(m.optLong("ts",0)>seen&&!fbUid.equals(m.optString("fromUid"))) newest=m;
            long maxTs=seen; for(org.json.JSONObject m:all) maxTs=Math.max(maxTs,m.optLong("ts",0));
            if("lobby".equals(scope)) lastLobbyChatTs=maxTs; else lastTableChatTs=maxTs;
            boolean mine=scope.equals(chatScope);
            if(mine){ chatMessages.clear(); chatMessages.addAll(all); }
            if(newest!=null&&seen>0){
                String where="lobby".equals(scope)?"da sala principal":"da mesa";
                if(state==State.ONLINE_CHAT&&mine){ say(Speaker.NARRATOR,"Mensagem nova no chat de texto "+where+". "+messageSpoken(newest)); showMenu(false); }
                else if(quiet&&(state==State.ONLINE_MENU||state==State.ONLINE_WAIT))
                    say(Speaker.NARRATOR,"Mensagem nova no chat de texto "+where+". "+messageSpoken(newest));
            } else if(state==State.ONLINE_CHAT&&mine&&!quiet) showMenu(false);
        });
    }
    private void sendTextChat(String text){
        String scope=chatScope;
        String id=System.currentTimeMillis()+"-"+fbUid.substring(0,Math.min(6,fbUid.length()));
        String body="{\"fromUid\":\""+fbUid+"\",\"fromUser\":\""+esc(onlineUser)+"\",\"fromDisplayName\":\""+esc(myDisplayName())+"\",\"text\":\""+esc(text)+"\",\"ts\":"+System.currentTimeMillis()+"}";
        http("PUT",dbUrl(chatPath(scope)+"/"+id),body,(c,b)->{
            say(Speaker.NARRATOR,c>=200&&c<300?"Mensagem enviada no chat de texto "+chatWhere()+".":"Não consegui enviar a mensagem do chat de texto agora.");
            state=State.ONLINE_CHAT; chatIndex=0; fetchTextChat(scope,false); showMenu(false); updateScreen();
        });
    }
    private void toggleOnlineHistory(){
        if(onlineHistoryVisible){
            onlineHistoryVisible=false;
            onlineMenuIndex=Math.min(onlineMenuIndex,6);
            say(Speaker.NARRATOR,"Histórico ocultado.");
            state=State.ONLINE_MENU; showMenu(false); return;
        }
        say(Speaker.NARRATOR,"Buscando o histórico.");
        http("GET",dbUrl("/messages/"+fbUid),null,(code,body)->{
            onlineMessages.clear();
            try{ org.json.JSONObject j=new org.json.JSONObject(body); java.util.Iterator<String> it=j.keys();
                while(it.hasNext()){ String id=it.next(); org.json.JSONObject m=j.optJSONObject(id); if(m==null)continue; m.put("id",id); onlineMessages.add(m); }
            }catch(Exception ignored){}
            java.util.Collections.sort(onlineMessages,(a,b)->Long.compare(b.optLong("ts",0),a.optLong("ts",0)));
            onlineHistoryVisible=true; onlineMenuIndex=6; state=State.ONLINE_MENU;
            say(Speaker.NARRATOR,onlineMessages.isEmpty()?"Histórico aberto. Nenhuma mensagem agora. Aperte em Histórico de novo para ocultar.":"Histórico aberto. "+onlineMessages.size()+" mensagens. Deslize para ouvir. Aperte em Histórico de novo para ocultar.");
            showMenu(false);
        });
    }
    // Chat de voz AO VIVO, igual Game Lounge: WebRTC em malha numa WebView
    // oculta (assets/voice.html), sinalização no Firebase já existente e
    // STUN público. Não é mensagem gravada. Sem TURN pago, algumas redes de
    // celular podem bloquear a ligação direta; o jogo avisa e tenta de novo.
    private String voiceRoom(){ return myTableId.isEmpty()?"lobby":myTableId; }
    private String voiceLabel(String where){
        if(!liveVoiceWanted) return "Falar por voz ao vivo: entrar e falar";
        return liveVoiceMuted
            ?"Falar por voz ao vivo: microfone silenciado, tocar para falar"
            :"Falar por voz ao vivo: microfone ligado, tocar para silenciar";
    }
    private void toggleVoiceChat(){
        if(!onlineActive){ say(Speaker.NARRATOR,"Chat de voz ao vivo fica no online: na sala principal, na mesa e durante a partida."); return; }
        if(liveVoiceWanted){
            liveVoiceMuted=!liveVoiceMuted;
            syncLiveVoice();
            return;
        }
        if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            say(Speaker.NARRATOR,"Para entrar na voz ao vivo, autorize o microfone na tela do Android. É conversa ao vivo, igual Game Lounge, não é mensagem gravada. O microfone fica ligado até você silenciar ou sair da voz.");
            requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},77);
            return;
        }
        enterLiveVoice();
    }
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults){
        super.onRequestPermissionsResult(requestCode,permissions,grantResults);
        if(requestCode==77){
            if(grantResults.length>0&&grantResults[0]==PackageManager.PERMISSION_GRANTED){
                say(Speaker.NARRATOR,"Microfone autorizado. Entrando na voz ao vivo.");
                enterLiveVoice();
            } else say(Speaker.NARRATOR,"Microfone não autorizado. Sem microfone, você não entra na voz ao vivo. Você pode autorizar depois nas configurações do Android e tocar de novo.");
        }
    }
    private void enterLiveVoice(){
        liveVoiceWanted=true; liveVoiceMuted=false;
        ensureLiveVoiceView();
        syncLiveVoice();
    }
    private void leaveLiveVoice(boolean announce){
        liveVoiceWanted=false; liveVoiceMuted=false;
        syncLiveVoice();
        if(announce) say(Speaker.NARRATOR,"Você saiu da voz ao vivo. O microfone desligou.");
    }
    private void ensureLiveVoiceView(){
        if(liveVoiceView==null) return;
        if(liveVoiceReady||liveVoiceView.getTag()!=null) return;
        liveVoiceView.setTag("voice");
        liveVoiceView.getSettings().setJavaScriptEnabled(true);
        liveVoiceView.getSettings().setMediaPlaybackRequiresUserGesture(false);
        liveVoiceView.getSettings().setDomStorageEnabled(true);
        liveVoiceView.addJavascriptInterface(new Object(){
            @JavascriptInterface public void onReady(){
                handler.post(()->{ liveVoiceReady=true; syncLiveVoice(); });
            }
            @JavascriptInterface public void onEvent(String type,String message){
                handler.post(()->{
                    if("mic-denied".equals(type)){ liveVoiceWanted=false; liveVoiceMuted=false; }
                    if(message!=null&&!message.isEmpty()) say(Speaker.NARRATOR,message);
                });
            }
            @JavascriptInterface public void requestToken(){
                handler.post(()->refreshToken(ok->{ if(ok) syncLiveVoice(); }));
            }
        },"AndroidVoice");
        liveVoiceView.setWebChromeClient(new WebChromeClient(){
            @Override public void onPermissionRequest(PermissionRequest request){
                // Só o microfone, e só depois da permissão do Android acima.
                if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)
                    request.grant(new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});
                else request.deny();
            }
        });
        liveVoiceView.setWebViewClient(new WebViewClient());
        try{
            java.io.InputStream in=getAssets().open("voice.html");
            java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
            byte[] buf=new byte[8192]; int n;
            while((n=in.read(buf))>0) out.write(buf,0,n);
            in.close();
            // Origem https do próprio banco: contexto seguro p/ microfone e
            // sinalização, sem servidor novo e sem publicar nada.
            liveVoiceView.loadDataWithBaseURL(FB_DB+"/",out.toString("UTF-8"),"text/html","UTF-8",null);
        }catch(Exception e){
            liveVoiceWanted=false;
            say(Speaker.NARRATOR,"Não consegui abrir a voz ao vivo neste aparelho agora.");
        }
    }
    private void syncLiveVoice(){
        if(liveVoiceView==null||!liveVoiceReady) return;
        if(fbUid.isEmpty()||fbIdToken.isEmpty()) return;
        String json="{\"wanted\":"+(liveVoiceWanted&&onlineActive)
            +",\"muted\":"+liveVoiceMuted
            +",\"room\":\""+esc(voiceRoom())+"\""
            +",\"uid\":\""+esc(fbUid)+"\""
            +",\"token\":\""+esc(fbIdToken)+"\""
            +",\"username\":\""+esc(onlineUser)+"\""
            +",\"displayName\":\""+esc(myDisplayName())+"\"}";
        liveVoiceView.evaluateJavascript("window.__voiceSync&&window.__voiceSync("+org.json.JSONObject.quote(json)+")",null);
    }
    private org.json.JSONObject makeSeat(int seat,int side,String uid,String user,String display,String team,String person,boolean bot,int level){
        org.json.JSONObject o=new org.json.JSONObject();
        try{
            o.put("seat",seat); o.put("side",side); o.put("uid",uid); o.put("username",user);
            o.put("displayName",display); o.put("team",team); o.put("person",person==null?"":person);
            o.put("bot",bot); o.put("level",level); o.put("joined",System.currentTimeMillis());
        }catch(Exception ignored){}
        return o;
    }
    private void createTable(String tableName,boolean privateTable){
        if(onlineBusy) return; onlineBusy=true;
        String id=fbUid.substring(0,Math.min(8,fbUid.length()))+"-"+System.currentTimeMillis();
        Team team=myPool().get(Math.max(0,Math.min(teamIndex,myPool().size()-1)));
        org.json.JSONObject t=new org.json.JSONObject();
        try{
            t.put("name",cleanName(tableName).isEmpty()?"Mesa de "+onlineUser:tableName);
            t.put("category",categoryName()); t.put("competition",competitions[competitionIndex]); t.put("competitionIndex",competitionIndex);
            t.put("hostUid",fbUid); t.put("hostUser",onlineUser); t.put("hostDisplayName",myDisplayName());
            t.put("hostTeam",team.name); t.put("hostPerson",modeIndex==1?chosenPersonName:""); t.put("hostMode",modeIndex);
            t.put("guestUid",""); t.put("guestUser",""); t.put("guestDisplayName",""); t.put("guestTeam",""); t.put("guestPerson","");
            onlineSolo=false; onlineMatchDurationIndex=matchDurationIndex;
            t.put("matchSolo",false); t.put("matchDurationIndex",onlineMatchDurationIndex);
            t.put("visibility",privateTable?"private":"public"); t.put("privateTable",privateTable);
            t.put("status","waiting"); t.put("scoreHost",0); t.put("scoreGuest",0); t.put("turn",0); t.put("half",1);
            t.put("eventSeq",0); t.put("maxPlayers",6); t.put("playerCount",1);
            t.put("created",System.currentTimeMillis()); t.put("updated",System.currentTimeMillis());
            org.json.JSONObject seats=new org.json.JSONObject();
            seats.put("0",makeSeat(0,0,fbUid,onlineUser,myDisplayName(),team.name,modeIndex==1?chosenPersonName:"",false,1));
            t.put("seats",seats);
        }catch(Exception ignored){}
        http("PUT",dbUrl("/tables/"+id),t.toString(),(code,resp)->{
            onlineBusy=false;
            if(code>=200&&code<300){
                myTableId=id; iAmHost=true; iAmSpectator=false; mySeat=0; mySide=0;
                lastEventSeq=-1; lastActionSeqByUid.clear(); onlineActionSentForSeq=-1;
                try{ currentTable=new org.json.JSONObject(t.toString()); currentTable.put("id",id); }catch(Exception ignored){}
                state=State.ONLINE_WAIT; onlineWaitIndex=0; publishPresence();
                say(Speaker.NARRATOR,(privateTable?"Mesa privada criada: ":"Mesa aberta criada: ")+tableName+", "+competitions[competitionIndex]+", categoria "+categoryName()+", seu time "+team.name+". "+(privateTable?"Ela não aparece na lista Entrar em uma mesa: só entra quem você convidar. Na tela da mesa você pode deixar aberta para todo mundo quando quiser.":"Ela aparece na lista Entrar em uma mesa para todo mundo. Na tela da mesa você pode deixar privada quando quiser.")+" Na sua mesa, as opções ficam aqui: categoria masculino ou feminino, Meus amigos, jogar com os três titulares do seu time ou só com um, o tempo da partida e mesa aberta ou privada. Agora está escolhido jogar com os três titulares, tempo "+matchDurationLabelFor(onlineMatchDurationIndex)+". Você pode esperar pessoas, convidar, usar o chat da mesa por voz ao vivo ou texto, ou adicionar bot à sua mesa. Quando tiver alguém ou bot do outro lado, escolha Começar partida.");
                if("invite".equals(onlinePurpose)&&!inviteTargetUid.isEmpty()) sendInvite();
                updateScreen(); showMenu(false);
            } else {
                say(Speaker.NARRATOR,"Não consegui criar a mesa. Confira a internet e tente de novo.");
                state=State.ONLINE_MENU; showMenu(false);
            }
        });
    }
    private void sendInvite(){
        if(currentTable==null||inviteTargetUid.isEmpty()) return;
        String body="{\"fromUid\":\""+fbUid+"\",\"fromUser\":\""+esc(onlineUser)+"\",\"fromDisplayName\":\""+esc(myDisplayName())+"\",\"tableId\":\""+esc(myTableId)+"\",\"tableName\":\""+esc(currentTable.optString("name"))+"\",\"competition\":\""+esc(currentTable.optString("competition"))+"\",\"category\":\""+esc(currentTable.optString("category"))+"\",\"ts\":"+System.currentTimeMillis()+"}";
        final String target=inviteTargetUser;
        http("PUT",dbUrl("/invites/"+inviteTargetUid),body,(code,resp)->{
            say(Speaker.NARRATOR,code>=200&&code<300?("Convite enviado para "+target+". Esperando aceitar na sua mesa."):("Não consegui enviar o convite agora."));
            inviteTargetUid=""; inviteTargetUser=""; onlinePurpose="create";
        });
    }
    // Convite de mesa e solicitação de amizade aparecem na tela inicial e em
    // qualquer menu (pedido de Kauã): o vigia roda com a conta salva neste
    // aparelho, mesmo antes de entrar no online, e só não interrompe partida,
    // mesa esperando, chat, escrita de texto/senha, atualização e TalkBack.
    private String[] invitePromptOptions(){ return new String[]{"Aceitar convite","Recusar convite","Agora não, voltar"}; }
    private String[] friendRequestPromptOptions(){ return new String[]{"Aceitar convite de amizade","Recusar solicitação","Agora não, voltar"}; }
    private boolean canShowInvitePrompt(){
        if(!isMenu()) return false;
        switch(state){
            case ONLINE_INVITE: case ONLINE_FRIEND_REQUEST: case ONLINE_WAIT: case ONLINE_CHAT:
            case ONLINE_TEXT: case ONLINE_AUTH_CHOICE: case KEYBOARD_CHOICE: case TEXT_ENTRY_NORMAL:
            case MENU_PLAYER: case MENU_NAME_LETTERS:
            case UPDATE_AVAILABLE: case UPDATE_DOWNLOADING: case UPDATE_ERROR: case UPDATE_READY: case UPDATE_INSTALLING:
            case TALKBACK_SUSPEND: case TALKBACK_RESUME:
                return false;
            default: return true;
        }
    }
    private void startInviteWatcher(){
        if(inviteWatcherStarted) return;
        inviteWatcherStarted=true;
        try{
            SharedPreferences prefs=getSharedPreferences("goalball",MODE_PRIVATE);
            if(onlineUser.isEmpty()) onlineUser=prefs.getString("onlineUser","");
            if(fbUid.isEmpty()) fbUid=prefs.getString("fbUid","");
            if(fbRefresh.isEmpty()) fbRefresh=prefs.getString("fbRefresh","");
        }catch(Exception ignored){}
        if(!fbRefresh.isEmpty()&&fbIdToken.isEmpty()) refreshToken(ok->{ if(ok) checkInvitesAndFriendRequests(); });
        handler.removeCallbacks(inviteWatcher); handler.postDelayed(inviteWatcher,3000);
    }
    private void checkInvitesAndFriendRequests(){
        if(fbUid.isEmpty()||fbIdToken.isEmpty()) return;
        checkInvite();
        checkFriendRequests();
    }
    private void returnFromInvitePrompt(String msg){
        State back=inviteReturnState;
        if(back==State.ONLINE_INVITE||back==State.ONLINE_FRIEND_REQUEST) back=State.MENU_MAIN;
        if(back.name().startsWith("ONLINE")&&!onlineActive) back=State.MENU_MAIN;
        if(back==State.ONLINE_FRIENDS&&onlineActive){ if(msg!=null&&!msg.isEmpty()) say(Speaker.NARRATOR,msg); fetchFriends(); return; }
        state=back;
        if(msg!=null&&!msg.isEmpty()) say(Speaker.NARRATOR,msg);
        showMenu(false); updateScreen();
    }
    private void snoozeTableInvite(){
        if(pendingInvite!=null){
            snoozedInviteKey=pendingInvite.optString("fromUid")+"|"+pendingInvite.optLong("ts",0)+"|"+pendingInvite.optString("tableId");
            snoozedInviteUntil=System.currentTimeMillis()+45000;
            pendingInvite=null;
        }
        returnFromInvitePrompt("Convite guardado. Ele aparece de novo daqui a pouco, enquanto a mesa estiver esperando.");
    }
    private void snoozeFriendRequest(){
        if(pendingFriendRequest!=null){
            snoozedFriendRequestKey=pendingFriendRequest.optString("uid")+"|"+pendingFriendRequest.optLong("ts",0);
            snoozedFriendRequestUntil=System.currentTimeMillis()+300000;
            pendingFriendRequest=null;
        }
        returnFromInvitePrompt("Solicitação guardada. Ela aparece de novo daqui a pouco, e também fica em Meus amigos.");
    }
    private void acceptFriendRequest(org.json.JSONObject req,Runnable done){
        String uid=req.optString("uid"), user=req.optString("username");
        String mine="{\"username\":\""+esc(user)+"\",\"displayName\":\""+esc(req.optString("displayName"))+"\",\"since\":"+System.currentTimeMillis()+"}";
        String theirs="{\"username\":\""+esc(onlineUser)+"\",\"displayName\":\""+esc(myDisplayName())+"\",\"since\":"+System.currentTimeMillis()+"}";
        http("PUT",dbUrl("/friends/"+fbUid+"/"+uid),mine,(c,b)->{
            http("PUT",dbUrl("/friends/"+uid+"/"+fbUid),theirs,(c2,b2)->{
                http("DELETE",dbUrl("/friendRequests/"+fbUid+"/"+uid),null,(c3,b3)->{});
                friendUids.add(uid); friendRequestUids.remove(uid);
                if(done!=null) done.run();
            });
        });
    }
    private void checkInvite(){
        if(fbUid.isEmpty()||fbIdToken.isEmpty()||inviteInFlight||pendingInvite!=null) return;
        if(!canShowInvitePrompt()) return;
        inviteInFlight=true;
        http("GET",dbUrl("/invites/"+fbUid),null,(code,body)->{
            inviteInFlight=false;
            if(!canShowInvitePrompt()||pendingInvite!=null) return;
            try{
                if(body==null||body.equals("null")||body.isEmpty()) return;
                org.json.JSONObject inv=new org.json.JSONObject(body);
                if(System.currentTimeMillis()-inv.optLong("ts",0)>90000){ http("DELETE",dbUrl("/invites/"+fbUid),null,(c,b)->{}); return; }
                String key=inv.optString("fromUid")+"|"+inv.optLong("ts",0)+"|"+inv.optString("tableId");
                if(key.equals(snoozedInviteKey)&&System.currentTimeMillis()<snoozedInviteUntil) return;
                pendingInvite=inv; inviteReturnState=state; invitePromptIndex=0;
                state=State.ONLINE_INVITE; clearSpeech(); vibrate(200);
                say(Speaker.NARRATOR,onlinePrompt()); scheduleIdleRepeat(); updateScreen(); showMenu(false);
            }catch(Exception ignored){}
        });
    }
    private void checkFriendRequests(){
        if(fbUid.isEmpty()||fbIdToken.isEmpty()||friendRequestInFlight||pendingFriendRequest!=null||pendingInvite!=null) return;
        if(!canShowInvitePrompt()) return;
        friendRequestInFlight=true;
        http("GET",dbUrl("/friendRequests/"+fbUid),null,(code,body)->{
            friendRequestInFlight=false;
            if(!canShowInvitePrompt()||pendingFriendRequest!=null||pendingInvite!=null) return;
            try{
                if(body==null||body.equals("null")||body.isEmpty()) return;
                org.json.JSONObject j=new org.json.JSONObject(body);
                java.util.List<org.json.JSONObject> reqs=new ArrayList<>();
                java.util.Iterator<String> it=j.keys();
                while(it.hasNext()){
                    String uid=it.next(); org.json.JSONObject r=j.optJSONObject(uid); if(r==null) continue;
                    if(friendUids.contains(uid)) continue;
                    org.json.JSONObject f=new org.json.JSONObject();
                    f.put("uid",uid); f.put("kind","request");
                    f.put("username",r.optString("fromUser")); f.put("displayName",r.optString("fromDisplayName"));
                    f.put("ts",r.optLong("ts",0));
                    reqs.add(f);
                }
                if(reqs.isEmpty()) return;
                java.util.Collections.sort(reqs,(a,b)->Long.compare(b.optLong("ts",0),a.optLong("ts",0)));
                org.json.JSONObject req=null;
                for(org.json.JSONObject f:reqs){
                    String key=f.optString("uid")+"|"+f.optLong("ts",0);
                    if(key.equals(snoozedFriendRequestKey)&&System.currentTimeMillis()<snoozedFriendRequestUntil) continue;
                    req=f; break;
                }
                if(req==null) return;
                pendingFriendRequest=req; inviteReturnState=state; friendRequestPromptIndex=0;
                state=State.ONLINE_FRIEND_REQUEST; clearSpeech(); vibrate(200);
                say(Speaker.NARRATOR,onlinePrompt()); scheduleIdleRepeat(); updateScreen(); showMenu(false);
            }catch(Exception ignored){}
        });
    }
    private void fetchTables(){ fetchTables(false); }
    private void fetchTables(boolean silentRefresh){
        if(tablesFetchInFlight) return;
        if(silentRefresh&&state!=State.ONLINE_LIST) return;
        tablesFetchInFlight=true; tablesLastFetchAt=System.currentTimeMillis();
        if(!silentRefresh) say(Speaker.NARRATOR,"Buscando todas as mesas. Todas as mesas abertas, masculinas e femininas, aparecem na lista, falando aberta ou ocupada, quantos de seis e quem está. Mesa privada de outra pessoa não aparece: só entra por convite.");
        http("GET",dbUrl("/tables"),null,(code,body)->{
            tablesFetchInFlight=false; tablesLastFetchAt=System.currentTimeMillis();
            java.util.List<org.json.JSONObject> found=new ArrayList<>(); long now=System.currentTimeMillis();
            try{ org.json.JSONObject j=new org.json.JSONObject(body); java.util.Iterator<String> it=j.keys();
                while(it.hasNext()){ String id=it.next(); org.json.JSONObject t=j.optJSONObject(id); if(t==null)continue;
                    if(now-Math.max(t.optLong("updated",0),t.optLong("created",0))>1800000) continue;
                    String st=t.optString("status");
                    if(!("waiting".equals(st)||"playing".equals(st))) continue;
                    if(!canSeeTableInList(t)) continue;
                    t.put("id",id); found.add(t); }
            }catch(Exception ignored){}
            java.util.Collections.sort(found,(a,b)->{
                int sa=isTableOpen(a)?0:1, sb=isTableOpen(b)?0:1;
                return sa!=sb?sa-sb:Long.compare(b.optLong("updated",0),a.optLong("updated",0));
            });
            if(silentRefresh){
                if(state!=State.ONLINE_LIST) return;
                java.util.Set<String> oldIds=new java.util.HashSet<>();
                for(org.json.JSONObject t:onlineTables) oldIds.add(t.optString("id"));
                String selectedId=onlineTables.isEmpty()?"":onlineTables.get(Math.max(0,Math.min(onlineListIndex,onlineTables.size()-1))).optString("id");
                java.util.List<org.json.JSONObject> newOpen=new ArrayList<>();
                for(org.json.JSONObject t:found) if(isTableOpen(t)&&!oldIds.contains(t.optString("id"))) newOpen.add(t);
                StringBuilder oldSig=new StringBuilder(), newSig=new StringBuilder();
                for(org.json.JSONObject t:onlineTables) oldSig.append(tableSpoken(t)).append('|');
                for(org.json.JSONObject t:found) newSig.append(tableSpoken(t)).append('|');
                onlineTables.clear(); onlineTables.addAll(found);
                onlineListIndex=0;
                for(int i=0;i<onlineTables.size();i++) if(onlineTables.get(i).optString("id").equals(selectedId)){ onlineListIndex=i; break; }
                if(!oldSig.toString().equals(newSig.toString())) updateScreen();
                if(!newOpen.isEmpty()){
                    org.json.JSONObject t=newOpen.get(0);
                    say(Speaker.NARRATOR,"Nova mesa aberta na lista: "+tableSpoken(t)+(newOpen.size()>1?" E mais "+(newOpen.size()-1)+" mesa nova na lista.":""));
                }
                return;
            }
            onlineTables.clear(); onlineTables.addAll(found);
            onlineListIndex=0; state=State.ONLINE_LIST;
            if(onlineTables.isEmpty()) say(Speaker.NARRATOR,"Nenhuma mesa agora. Todas as mesas abertas, masculinas e femininas, aparecem aqui sozinhas quando alguém cria, sem precisar sair e entrar. Mesa privada de outra pessoa só entra por convite. Crie uma mesa ou espere aqui.");
            else say(Speaker.NARRATOR,onlineTables.size()+(onlineTables.size()==1?" mesa encontrada. ":" mesas encontradas. ")+tableSpoken(onlineTables.get(0)));
            scheduleIdleRepeat(); updateScreen(); showMenu(false);
        });
    }
    private int statOf(org.json.JSONObject p,String k){ org.json.JSONObject st=p.optJSONObject("stats"); return st==null?0:st.optInt(k); }
    private String rankingSpoken(int i){
        org.json.JSONObject p=onlineRanking.get(i);
        String who=spokenPerson(p.optString("displayName"),p.optString("username"));
        String me=fbUid.equals(p.optString("uid"))?" Você.":"";
        return (i+1)+"º lugar: "+who+"."+me+" "+statOf(p,"wins")+" vitórias, "+statOf(p,"goals")+" gols, "+statOf(p,"defenses")+" defesas, "+statOf(p,"matches")+" partidas.";
    }
    private void fetchRanking(){
        say(Speaker.NARRATOR,"Buscando o ranking dos jogadores.");
        http("GET",dbUrl("/profiles"),null,(code,body)->{
            onlineRanking.clear();
            try{ org.json.JSONObject j=new org.json.JSONObject(body); java.util.Iterator<String> it=j.keys();
                while(it.hasNext()){ String uid=it.next(); org.json.JSONObject p=j.optJSONObject(uid);
                    if(p==null) continue;
                    if(p.optString("username").isEmpty()&&p.optString("displayName").isEmpty()) continue;
                    p.put("uid",uid); onlineRanking.add(p); }
            }catch(Exception ignored){}
            java.util.Collections.sort(onlineRanking,(a,b)->{
                int d=Integer.compare(statOf(b,"wins"),statOf(a,"wins")); if(d!=0) return d;
                d=Integer.compare(statOf(b,"goals"),statOf(a,"goals")); if(d!=0) return d;
                d=Integer.compare(statOf(b,"defenses"),statOf(a,"defenses")); if(d!=0) return d;
                return Integer.compare(statOf(b,"matches"),statOf(a,"matches"));
            });
            if(onlineRanking.size()>50) onlineRanking.subList(50,onlineRanking.size()).clear();
            onlineRankingIndex=0; state=State.ONLINE_RANKING;
            int myPos=-1; for(int i=0;i<onlineRanking.size();i++) if(fbUid.equals(onlineRanking.get(i).optString("uid"))) myPos=i;
            say(Speaker.NARRATOR,"Ranking dos jogadores online, por vitórias, depois gols e defesas. "+(onlineRanking.isEmpty()?"Ninguém no ranking ainda.":onlineRanking.size()+" jogadores no ranking. "+(myPos>=0?"Você está em "+(myPos+1)+"º lugar. ":"")+rankingSpoken(0)));
            scheduleIdleRepeat(); updateScreen(); showMenu(false);
        });
    }
    private void fetchPlayers(){
        say(Speaker.NARRATOR,"Buscando jogadores conectados.");
        http("GET",dbUrl("/presence"),null,(code,body)->{
            onlinePlayers.clear(); long now=System.currentTimeMillis();
            try{ org.json.JSONObject j=new org.json.JSONObject(body); java.util.Iterator<String> it=j.keys();
                while(it.hasNext()){ String uid=it.next(); if(uid.equals(fbUid))continue; org.json.JSONObject p=j.optJSONObject(uid);
                    if(p==null||now-p.optLong("ts",0)>40000)continue; p.put("uid",uid); onlinePlayers.add(p); }
            }catch(Exception ignored){}
            onlinePlayerIndex=0; state=State.ONLINE_PLAYERS;
            say(Speaker.NARRATOR,(onlinePlayers.size()+1)+" jogadores conectados agora, contando você. "+(onlinePlayers.isEmpty()?"Nenhum outro jogador no momento.":playerSpoken(onlinePlayers.get(0))));
            scheduleIdleRepeat(); updateScreen(); showMenu(false);
        });
    }
    private int firstEmptySeat(org.json.JSONObject t,int side){
        int start=side==0?0:3;
        for(int i=start;i<start+3;i++) if(seatAt(t,i)==null) return i;
        return -1;
    }
    private boolean sideHasPlayer(org.json.JSONObject t,int side){
        int start=side==0?0:3;
        for(int i=start;i<start+3;i++) if(seatAt(t,i)!=null) return true;
        return false;
    }
    private void joinTable(){
        if(onlineBusy) return; onlineBusy=true;
        final String tid=pendingJoinTableId;
        Team chosen=onlineTeamChoices().get(Math.max(0,Math.min(teamIndex,onlineTeamChoices().size()-1)));
        http("GET",dbUrl("/tables/"+tid),null,(code,body)->{
            try{
                org.json.JSONObject t=new org.json.JSONObject(body); t.put("id",tid);
                if(isTablePrivate(t)&&!joiningViaInvite&&!fbUid.equals(t.optString("hostUid"))){ onlineBusy=false; pendingJoinTableId=""; joiningViaInvite=false; say(Speaker.NARRATOR,"Essa mesa é privada. Ela não aparece na lista e só entra quem foi convidado pelo dono da mesa."); state=State.ONLINE_MENU; showMenu(false); return; }
                if(!isTableOpen(t)){ onlineBusy=false; pendingJoinTableId=""; joiningViaInvite=false; say(Speaker.NARRATOR,"Essa mesa encheu, começou ou fechou. Escolha outra mesa aberta."); state=State.ONLINE_MENU; showMenu(false); return; }
                categoryIndex=tableCategoryIndex(t);
                int side=chosen.name.equals(t.optString("hostTeam"))?0:1;
                if(side==1&&!t.optString("guestTeam").isEmpty()&&!chosen.name.equals(t.optString("guestTeam"))){
                    onlineBusy=false; say(Speaker.NARRATOR,"O time do outro lado já é "+t.optString("guestTeam")+". Escolha "+t.optString("hostTeam")+" para jogar junto ou "+t.optString("guestTeam")+" para jogar contra."); state=State.ONLINE_TEAM; showMenu(false); return;
                }
                int seat=firstEmptySeat(t,side);
                if(seat<0){ onlineBusy=false; say(Speaker.NARRATOR,"Esse lado da mesa já tem três jogadores. Escolha o outro time ou outra mesa."); state=State.ONLINE_TEAM; showMenu(false); return; }
                org.json.JSONObject seatObj=makeSeat(seat,side,fbUid,onlineUser,myDisplayName(),chosen.name,modeIndex==1?chosenPersonName:"",false,1);
                org.json.JSONObject patch=new org.json.JSONObject();
                patch.put("seats/"+seat,seatObj);
                patch.put("playerCount",seatCount(t)+1); patch.put("updated",System.currentTimeMillis());
                if(side==1&&t.optString("guestTeam").isEmpty()){
                    patch.put("guestUid",fbUid); patch.put("guestUser",onlineUser); patch.put("guestDisplayName",myDisplayName());
                    patch.put("guestTeam",chosen.name); patch.put("guestPerson",modeIndex==1?chosenPersonName:""); patch.put("guestMode",modeIndex);
                }
                http("PATCH",dbUrl("/tables/"+tid),patch.toString(),(c2,b2)->{
                    onlineBusy=false;
                    if(c2>=200&&c2<300){
                        myTableId=tid; pendingJoinTableId=""; iAmHost=false; iAmSpectator=false; mySeat=seat; mySide=side;
                        lastEventSeq=-1; lastActionSeqByUid.clear(); onlineActionSentForSeq=-1;
                        currentTable=t;
                        try{
                            org.json.JSONObject seats=currentTable.optJSONObject("seats"); if(seats==null){seats=new org.json.JSONObject(); currentTable.put("seats",seats);}
                            seats.put(String.valueOf(seat),seatObj); currentTable.put("playerCount",seatCount(currentTable));
                            if(side==1&&currentTable.optString("guestTeam").isEmpty()){ currentTable.put("guestUid",fbUid); currentTable.put("guestUser",onlineUser); currentTable.put("guestDisplayName",myDisplayName()); currentTable.put("guestTeam",chosen.name); }
                        }catch(Exception ignored){}
                        state=State.ONLINE_WAIT; onlineWaitIndex=0; publishPresence();
                        say(Speaker.NARRATOR,"Você entrou na mesa aberta com o time "+chosen.name+", lado "+(side==0?"um":"dois")+", lugar "+(seat%3+1)+" de três. Esperando o dono da mesa começar. Aqui dentro da mesa tem Meus amigos, categoria da mesa e o chat da mesa por voz ao vivo ou texto.");
                        updateScreen(); showMenu(false); pollTable();
                    } else {
                        pendingJoinTableId=""; say(Speaker.NARRATOR,"Não consegui entrar nessa mesa. Ela pode ter enchido ou fechado.");
                        state=State.ONLINE_MENU; showMenu(false);
                    }
                });
            }catch(Exception e){
                onlineBusy=false; pendingJoinTableId=""; say(Speaker.NARRATOR,"Não consegui entrar nessa mesa agora.");
                state=State.ONLINE_MENU; showMenu(false);
            }
        });
    }
    private void spectateTable(org.json.JSONObject t){
        if(isTablePrivate(t)&&!fbUid.equals(t.optString("hostUid"))){ say(Speaker.NARRATOR,"Essa mesa é privada. Só entra ou assiste quem foi convidado pelo dono da mesa."); state=State.ONLINE_MENU; showMenu(false); return; }
        myTableId=t.optString("id"); currentTable=t; iAmHost=false; iAmSpectator=true; mySeat=-1; mySide=-1; lastEventSeq=-1;
        categoryIndex=tableCategoryIndex(t);
        requestMatchStart(()->{
            state=State.ONLINE_MATCH; onlinePhase="spectate"; publishPresence();
            say(Speaker.NARRATOR,"Você entrou como espectador na mesa ocupada "+t.optString("name")+". "+tableSpoken(t)+" Toque no centro para voltar aos menus. Toque com três dedos para entrar na voz ao vivo ou silenciar o microfone.");
            pollTable(); updateScreen();
        },()->leaveCurrentTable(false),"assistir a mesa");
    }
    private void addBotToMyTable(){
        if(myTableId.isEmpty()||currentTable==null||!iAmHost||!"waiting".equals(currentTable.optString("status"))){
            say(Speaker.NARRATOR,"Bot só entra na sua mesa aberta, antes de começar. Crie a sua mesa primeiro.");
            state=State.ONLINE_MENU; showMenu(false); return;
        }
        String[] themeNames=currentBotNames();
        java.util.List<String> toAdd=new ArrayList<>();
        if(botModeIndex==1){ toAdd.add(themeNames[0]); toAdd.add(themeNames[1]); toAdd.add(themeNames[2]); }
        else toAdd.add(botModeIndex==0?themeNames[0]:botName);
        int free=6-seatCount(currentTable);
        if(free<toAdd.size()){
            say(Speaker.NARRATOR,botModeIndex==1?"Para jogar com três bots precisa de três lugares livres na mesa. Agora só tem "+free+".":"Sua mesa já tem seis jogadores. Não cabe mais bot.");
            state=State.ONLINE_WAIT; showMenu(false); return;
        }
        // Prefere o lado dois (adversário); completa no lado um se precisar.
        java.util.List<Integer> seatsToUse=new ArrayList<>();
        for(int seat=3;seat<6&&seatsToUse.size()<toAdd.size();seat++) if(seatAt(currentTable,seat)==null) seatsToUse.add(seat);
        for(int seat=0;seat<3&&seatsToUse.size()<toAdd.size();seat++) if(seatAt(currentTable,seat)==null) seatsToUse.add(seat);
        org.json.JSONObject patch=new org.json.JSONObject();
        try{
            String guestTeam=currentTable.optString("guestTeam");
            boolean needsGuestTeam=guestTeam.isEmpty();
            for(int seat:seatsToUse) if(seat>=3&&needsGuestTeam){
                Team opp=null;
                for(Team cand:myPool()) if(!cand.name.equals(currentTable.optString("hostTeam"))){ opp=cand; break; }
                guestTeam=opp==null?"Time do bot":opp.name;
                patch.put("guestTeam",guestTeam); patch.put("guestUser","bot"); patch.put("guestDisplayName",toAdd.get(0));
                needsGuestTeam=false;
            }
            java.util.List<org.json.JSONObject> seatObjs=new ArrayList<>();
            for(int i=0;i<toAdd.size();i++){
                int seat=seatsToUse.get(i), side=seat<3?0:1;
                String name=toAdd.get(i);
                String teamName=side==0?currentTable.optString("hostTeam"):guestTeam;
                String botUid="bot-"+name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+","-")+"-"+seat;
                org.json.JSONObject seatObj=makeSeat(seat,side,botUid,"bot",name,teamName,"",true,botLevel);
                seatObj.put("botCategory",botCategories[botCategoryIndex]);
                seatObj.put("botTheme",currentBotThemeName());
                seatObjs.add(seatObj);
                patch.put("seats/"+seat,seatObj);
            }
            org.json.JSONObject rotation=null;
            if(botModeIndex==0){
                rotation=new org.json.JSONObject();
                rotation.put("category",botCategories[botCategoryIndex]);
                rotation.put("theme",currentBotThemeName());
                org.json.JSONArray names=new org.json.JSONArray();
                for(String n:themeNames) names.put(n);
                rotation.put("names",names); rotation.put("index",0);
                rotation.put("seat",seatsToUse.get(0)); rotation.put("level",botLevel);
                patch.put("botRotation",rotation);
            } else patch.put("botRotation",org.json.JSONObject.NULL);
            patch.put("playerCount",seatCount(currentTable)+toAdd.size());
            patch.put("updated",System.currentTimeMillis());
            final String fGuestTeam=guestTeam;
            final org.json.JSONObject fRotation=rotation;
            final java.util.List<Integer> fSeats=new ArrayList<>(seatsToUse);
            final java.util.List<org.json.JSONObject> fSeatObjs=new ArrayList<>(seatObjs);
            final java.util.List<String> fAdded=new ArrayList<>(toAdd);
            http("PATCH",dbUrl("/tables/"+myTableId),patch.toString(),(c,b)->{
                if(c>=200&&c<300){
                    try{
                        org.json.JSONObject seats=currentTable.optJSONObject("seats"); if(seats==null){seats=new org.json.JSONObject(); currentTable.put("seats",seats);}
                        for(int i=0;i<fSeats.size();i++) seats.put(String.valueOf(fSeats.get(i)),fSeatObjs.get(i));
                        currentTable.put("playerCount",seatCount(currentTable));
                        if(currentTable.optString("guestTeam").isEmpty()&&!fGuestTeam.isEmpty()) currentTable.put("guestTeam",fGuestTeam);
                        if(fRotation!=null) currentTable.put("botRotation",fRotation); else currentTable.remove("botRotation");
                    }catch(Exception ignored){}
                    if(botModeIndex==0) say(Speaker.NARRATOR,botThemeLabel()+", nível "+botLevelNames[botLevel]+". Rodada 1 de "+themeNames.length+": bot "+fAdded.get(0)+" entrou na sua mesa. Quando a rodada acabar, entra o próximo, até passar por todos. Agora são "+seatCount(currentTable)+" de 6 jogadores.");
                    else if(botModeIndex==1) say(Speaker.NARRATOR,botThemeLabel()+", nível "+botLevelNames[botLevel]+". Três bots entraram na sua mesa: "+fAdded.get(0)+", "+fAdded.get(1)+" e "+fAdded.get(2)+". Agora são "+seatCount(currentTable)+" de 6 jogadores.");
                    else say(Speaker.NARRATOR,"Bot "+fAdded.get(0)+", "+botThemeLabel()+", nível "+botLevelNames[botLevel]+", entrou na sua mesa. Agora são "+seatCount(currentTable)+" de 6 jogadores.");
                } else say(Speaker.NARRATOR,"Não consegui adicionar o bot agora.");
                state=State.ONLINE_WAIT; onlineWaitIndex=0; showMenu(false);
            });
        }catch(Exception e){ say(Speaker.NARRATOR,"Não consegui adicionar o bot agora."); state=State.ONLINE_WAIT; showMenu(false); }
    }
    private org.json.JSONObject botRotation(){ return currentTable==null?null:currentTable.optJSONObject("botRotation"); }
    private boolean botRotationHasNext(){
        org.json.JSONObject r=botRotation(); if(r==null) return false;
        org.json.JSONArray names=r.optJSONArray("names");
        return names!=null&&r.optInt("index",0)+1<names.length();
    }
    private String botRotationNextName(){
        org.json.JSONObject r=botRotation(); if(r==null) return "";
        org.json.JSONArray names=r.optJSONArray("names");
        int next=r.optInt("index",0)+1;
        return names!=null&&next<names.length()?names.optString(next):"";
    }
    private void scheduleBotRotationNext(){
        if(!iAmHost||!botRotationHasNext()) return;
        final String tid=myTableId;
        final int idx=botRotation().optInt("index",0);
        handler.postDelayed(()->{
            if(tid.equals(myTableId)&&"finished".equals(onlinePhase)&&botRotation()!=null&&botRotation().optInt("index",0)==idx) advanceBotRotation();
        },7000);
    }
    private void advanceBotRotation(){
        org.json.JSONObject r=botRotation();
        if(!iAmHost||r==null||!botRotationHasNext()||currentTable==null) return;
        try{
            org.json.JSONArray names=r.optJSONArray("names");
            int next=r.optInt("index",0)+1;
            int seat=r.optInt("seat",3), side=seat<3?0:1;
            String name=names.optString(next);
            org.json.JSONObject old=seatAt(currentTable,seat);
            String teamName=old==null?(side==0?currentTable.optString("hostTeam"):currentTable.optString("guestTeam")):old.optString("team");
            String botUid="bot-"+name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+","-")+"-"+seat;
            org.json.JSONObject seatObj=makeSeat(seat,side,botUid,"bot",name,teamName,"",true,r.optInt("level",botLevel));
            seatObj.put("botCategory",r.optString("category")); seatObj.put("botTheme",r.optString("theme"));
            r.put("index",next);
            org.json.JSONObject seats=currentTable.optJSONObject("seats"); if(seats==null){seats=new org.json.JSONObject(); currentTable.put("seats",seats);}
            seats.put(String.valueOf(seat),seatObj);
            currentTable.put("botRotation",r);
            currentTable.put("status","playing"); currentTable.put("scoreHost",0); currentTable.put("scoreGuest",0);
            currentTable.put("turn",0); currentTable.put("half",1);
            currentTable.put("attackSeatBySide0",-1); currentTable.put("attackSeatBySide1",-1);
            currentTable.put("seatGoals",new org.json.JSONObject()); currentTable.put("seatDefenses",new org.json.JSONObject());
            if(side==1) currentTable.put("guestDisplayName",name);
            org.json.JSONObject patch=new org.json.JSONObject();
            patch.put("seats/"+seat,seatObj); patch.put("botRotation",r);
            scheduleOnlineClock();
            patch.put("status","playing"); patch.put("scoreHost",0); patch.put("scoreGuest",0);
            patch.put("turn",0); patch.put("half",1);
            if(side==1) patch.put("guestDisplayName",name);
            patch.put("updated",System.currentTimeMillis());
            http("PATCH",dbUrl("/tables/"+myTableId),patch.toString(),(c,b)->{});
            onlinePhase="wait"; state=State.ONLINE_MATCH;
            String theme=r.optString("theme");
            say(Speaker.NARRATOR,"Rodada "+(next+1)+" de "+names.length()+", "+r.optString("category")+(theme.isEmpty()?"":", "+theme)+". Agora o bot é "+name+".");
            hostWriteEvent("attack",nextAttackSeat(0),"Rodada "+(next+1)+" de "+names.length()+". Agora joga o bot "+name+". "+currentTable.optString("hostTeam")+" contra "+currentTable.optString("guestTeam")+". Jogadores: "+tablePlayersSpoken(currentTable)+".");
            updateScreen();
        }catch(Exception ignored){}
    }
    private void leaveCurrentTable(boolean announce){
        String tid=myTableId;
        boolean wasHost=iAmHost, wasSpectator=iAmSpectator;
        int seat=mySeat;
        if(!tid.isEmpty()&&!wasSpectator){
            if(wasHost){
                http("PATCH",dbUrl("/tables/"+tid),"{\"status\":\"finished\",\"updated\":"+System.currentTimeMillis()+"}",(c,b)->{});
            } else if(seat>=0){
                // Remove só o meu lugar; a mesa continua para os outros.
                http("DELETE",dbUrl("/tables/"+tid+"/seats/"+seat),null,(c,b)->{});
            }
        }
        myTableId=""; currentTable=null; iAmHost=false; iAmSpectator=false; mySeat=-1; mySide=-1; onlinePhase=""; lastEventSeq=-1; pendingJoinTableId="";
        Runnable back=()->{ state=State.ONLINE_MENU; publishPresence(); if(announce) say(Speaker.NARRATOR,"Você voltou aos menus do online."); showMenu(false); updateScreen(); };
        if(directTouchMatchActive) requestReturnToMenus(back); else back.run();
    }
    private void leaveOnline(){
        leaveLiveVoice(false);
        if(!myTableId.isEmpty()) leaveCurrentTable(false);
        if(!fbUid.isEmpty()) http("DELETE",dbUrl("/presence/"+fbUid),null,(c,b)->{});
        onlineActive=false; botMatchActive=false; botPurposePending=false; directTouchMatchActive=false; handler.removeCallbacks(onlinePoll);
        myTableId=""; currentTable=null; mySeat=-1; mySide=-1;
        mainMenuIndex=0; state=State.MENU_MAIN;
        say(Speaker.NARRATOR,"Você saiu do online. Sua conta "+spokenPerson(myDisplayName(),onlineUser)+" fica salva neste aparelho para entrar de novo. Se um amigo mandar convite ou solicitação de amizade, aparece aqui na tela inicial.");
        showMenu(false);
    }
    private String onlineScoreText(){
        if(currentTable==null) return "";
        return currentTable.optString("hostTeam")+" "+currentTable.optInt("scoreHost")+", "+currentTable.optString("guestTeam")+" "+currentTable.optInt("scoreGuest")+".";
    }
    private int sideSeatCount(org.json.JSONObject t,int side){
        int n=0; for(int i=side*3;i<side*3+3;i++) if(seatAt(t,i)!=null) n++; return n;
    }
    // Completa os lugares vazios com titulares companheiros do time de cada
    // lado. Era isso que faltava: a opção dos três não criava ninguém.
    private boolean prepareTableMesa(){
        if(currentTable==null) return false;
        if(onlineSolo){
            if(sideSeatCount(currentTable,0)>1||sideSeatCount(currentTable,1)>1){
                say(Speaker.NARRATOR,"Na mesa está escolhido jogar só com um, mas já tem mais de uma pessoa sentada de um lado. Troque nas Opções da mesa para jogar com os três titulares, ou comece outra mesa só com um de cada lado.");
                state=State.ONLINE_WAIT; showMenu(false); return false;
            }
            return true;
        }
        org.json.JSONObject patch=new org.json.JSONObject();
        try{
            for(int side=0;side<2;side++){
                String teamName=side==0?currentTable.optString("hostTeam"):currentTable.optString("guestTeam");
                Team team=findTeamByName(teamName);
                java.util.Set<String> inSeats=new java.util.HashSet<>();
                for(int i=side*3;i<side*3+3;i++){ org.json.JSONObject st=seatAt(currentTable,i); if(st!=null){ inSeats.add(st.optString("person")); inSeats.add(st.optString("displayName")); } }
                java.util.List<Player> candidates=new ArrayList<>();
                if(team!=null){ candidates.addAll(Arrays.asList(team.starters)); candidates.addAll(Arrays.asList(team.reserves)); }
                int cand=0;
                for(int seat=side*3;seat<side*3+3;seat++){
                    if(seatAt(currentTable,seat)!=null) continue;
                    String name="";
                    while(cand<candidates.size()){
                        Player pl=candidates.get(cand++);
                        if(!isPlaceholder(pl)&&!inSeats.contains(pl.name)){ name=pl.name; break; }
                    }
                    if(name.isEmpty()) name="Titular companheiro "+(seat%3+1)+" do "+teamName;
                    inSeats.add(name);
                    String uid="companion-"+side+"-"+seat+"-"+System.currentTimeMillis();
                    org.json.JSONObject seatObj=makeSeat(seat,side,uid,"companheiro",name,teamName,name,true,1);
                    seatObj.put("companion",true);
                    org.json.JSONObject seats=currentTable.optJSONObject("seats");
                    if(seats==null){ seats=new org.json.JSONObject(); currentTable.put("seats",seats); }
                    seats.put(String.valueOf(seat),seatObj);
                    patch.put("seats/"+seat,seatObj);
                }
            }
            currentTable.put("matchSolo",onlineSolo);
            currentTable.put("matchDurationIndex",onlineMatchDurationIndex);
            currentTable.put("playerCount",seatCount(currentTable));
            patch.put("matchSolo",onlineSolo); patch.put("matchDurationIndex",onlineMatchDurationIndex);
            patch.put("playerCount",seatCount(currentTable)); patch.put("updated",System.currentTimeMillis());
            http("PATCH",dbUrl("/tables/"+myTableId),patch.toString(),(c,b)->{});
        }catch(Exception ignored){}
        return sideSeatCount(currentTable,0)==3&&sideSeatCount(currentTable,1)==3;
    }
    private String onlineHalftimeSubstitutionText(){
        if(onlineSolo||currentTable==null) return "";
        StringBuilder out=new StringBuilder();
        try{
            for(int side=0;side<2;side++){
                String teamName=side==0?currentTable.optString("hostTeam"):currentTable.optString("guestTeam");
                Team team=findTeamByName(teamName); if(team==null) continue;
                java.util.Set<String> inSeats=new java.util.HashSet<>();
                for(int i=side*3;i<side*3+3;i++){ org.json.JSONObject st=seatAt(currentTable,i); if(st!=null){ inSeats.add(st.optString("person")); inSeats.add(st.optString("displayName")); } }
                Player reserve=null;
                for(Player pl:team.reserves) if(!isPlaceholder(pl)&&!inSeats.contains(pl.name)){ reserve=pl; break; }
                if(reserve==null) continue;
                for(int seat=side*3;seat<side*3+3;seat++){
                    org.json.JSONObject st=seatAt(currentTable,seat);
                    if(st!=null&&st.optBoolean("companion")){
                        String outName=st.optString("displayName");
                        st.put("displayName",reserve.name); st.put("person",reserve.name);
                        st.put("uid","companion-"+side+"-"+seat+"-"+System.currentTimeMillis());
                        out.append(" Substituição no ").append(teamName).append(": sai ").append(outName).append(", entra ").append(reserve.name).append(", titular companheiro.");
                        break;
                    }
                }
            }
        }catch(Exception ignored){}
        return out.toString();
    }
    private void startTableMatch(){
        if(!iAmHost||currentTable==null){ say(Speaker.NARRATOR,"Só quem criou a mesa começa a partida."); return; }
        // Confere a mesa de novo antes de decidir, sem apagar bot recém-adicionado.
        http("GET",dbUrl("/tables/"+myTableId),null,(code,body)->{
            try{
                if(body!=null&&!body.equals("null")&&!body.isEmpty()){
                    org.json.JSONObject fresh=mergeLocalSeats(new org.json.JSONObject(body));
                    fresh.put("id",myTableId); currentTable=fresh;
                }
            }catch(Exception ignored){}
            beginTableMatch();
        });
    }
    private void beginTableMatch(){
        if(!sideHasPlayer(currentTable,0)||!sideHasPlayer(currentTable,1)){
            say(Speaker.NARRATOR,"Ainda falta alguém ou um bot do outro lado. Convide um jogador ou adicione bot à sua mesa.");
            state=State.ONLINE_WAIT; showMenu(false); return;
        }
        if(!prepareTableMesa()) return;
        requestMatchStart(()->{
            state=State.ONLINE_MATCH; publishPresence();
            try{
                currentTable.put("status","playing"); currentTable.put("scoreHost",0); currentTable.put("scoreGuest",0);
                currentTable.put("turn",0); currentTable.put("half",1); currentTable.put("eventSeq",0);
                currentTable.put("attackSeatBySide0",-1); currentTable.put("attackSeatBySide1",-1);
                currentTable.put("seatGoals",new org.json.JSONObject()); currentTable.put("seatDefenses",new org.json.JSONObject());
            }catch(Exception ignored){}
            http("PATCH",dbUrl("/tables/"+myTableId),"{\"status\":\"playing\",\"scoreHost\":0,\"scoreGuest\":0,\"turn\":0,\"half\":1,\"eventSeq\":0,\"matchSolo\":"+(onlineSolo?"true":"false")+",\"matchDurationIndex\":"+onlineMatchDurationIndex+",\"playerCount\":"+seatCount(currentTable)+",\"updated\":"+System.currentTimeMillis()+"}",(c,b)->{});
            scheduleOnlineClock();
            String mesaText=onlineSolo?"Jogar só com um: uma pessoa de cada lado, sem companheiros e sem substituição.":"Jogar com os três titulares de cada lado: você e dois companheiros em quadra, e três do outro lado, com substituição no intervalo. Se só você estiver com bots no seu lado, você ataca e defende pelos três titulares. Com duas pessoas no mesmo time, o bot ataca e defende por ele mesmo.";
            say(Speaker.NARRATOR,"Começa a partida na sua mesa, "+seatCount(currentTable)+" jogadores. "+mesaText+" Tempo: "+matchDurationLabelFor(onlineMatchDurationIndex)+". Relógio ligado. Toque com dois dedos para pausar e voltar aos menus. Toque com três dedos para entrar na voz ao vivo ou silenciar o microfone.");
            int first=nextAttackSeat(0);
            hostWriteEvent("attack",first,"Começa a partida online. "+currentTable.optString("hostTeam")+" contra "+currentTable.optString("guestTeam")+". "+mesaText+" Tempo: "+matchDurationLabelFor(onlineMatchDurationIndex)+". Jogadores: "+tablePlayersSpoken(currentTable)+".");
            updateScreen();
        },()->{ state=State.ONLINE_WAIT; showMenu(false); },"partida online");
    }
    private org.json.JSONObject mergeLocalSeats(org.json.JSONObject fetched){
        // Uma leitura atrasada do Firebase não pode apagar bots que o dono
        // acabou de adicionar (bug dos três bots): preserva os lugares
        // locais que ainda não apareceram na leitura.
        if(fetched==null||currentTable==null||!iAmHost) return fetched;
        try{
            org.json.JSONObject seats=fetched.optJSONObject("seats");
            if(seats==null){
                seats=new org.json.JSONObject();
                org.json.JSONArray arr=fetched.optJSONArray("seats");
                if(arr!=null) for(int i=0;i<Math.min(6,arr.length());i++){ org.json.JSONObject seat=arr.optJSONObject(i); if(seat!=null)seats.put(String.valueOf(i),seat); }
                fetched.put("seats",seats);
            }
            for(int i=0;i<6;i++){
                org.json.JSONObject local=seatAt(currentTable,i);
                if(local!=null&&seats.optJSONObject(String.valueOf(i))==null) seats.put(String.valueOf(i),local);
            }
            if(fetched.optString("guestTeam").isEmpty()&&!currentTable.optString("guestTeam").isEmpty()){
                fetched.put("guestTeam",currentTable.optString("guestTeam"));
                fetched.put("guestUser",currentTable.optString("guestUser"));
                fetched.put("guestDisplayName",currentTable.optString("guestDisplayName"));
            }
            fetched.put("playerCount",seatCount(fetched));
        }catch(Exception ignored){}
        return fetched;
    }
    private void pollTable(){
        if(myTableId.isEmpty()||pollInFlight) return;
        pollInFlight=true;
        final String tid=myTableId;
        http("GET",dbUrl("/tables/"+tid),null,(code,body)->{
            pollInFlight=false;
            if(!tid.equals(myTableId)) return;
            try{
                if(body==null||body.equals("null")||body.isEmpty()){
                    if(state==State.ONLINE_WAIT||state==State.ONLINE_MATCH) leaveCurrentTable(true);
                    return;
                }
                org.json.JSONObject t=mergeLocalSeats(new org.json.JSONObject(body)); t.put("id",tid);
                int fetchedSeq=t.optInt("eventSeq",0);
                int localSeq=currentTable==null?-1:currentTable.optInt("eventSeq",0);
                if(iAmHost&&currentTable!=null&&fetchedSeq<localSeq){
                    // Não deixa uma leitura atrasada apagar o evento mais novo do host.
                    t.put("eventSeq",localSeq); t.put("event",currentTable.optJSONObject("event"));
                    t.put("phase",currentTable.optString("phase")); t.put("status",currentTable.optString("status"));
                    t.put("scoreHost",currentTable.optInt("scoreHost")); t.put("scoreGuest",currentTable.optInt("scoreGuest"));
                    t.put("turn",currentTable.optInt("turn")); t.put("half",currentTable.optInt("half",1));
                }
                boolean wasWaiting=state==State.ONLINE_WAIT||state==State.ONLINE_FRIENDS||state==State.ONLINE_PROFILE||state==State.ONLINE_CHAT||state==State.ONLINE_PLAYERS||state==State.ONLINE_RANKING;
                currentTable=t;
                if(wasWaiting&&"playing".equals(t.optString("status"))&&!iAmHost&&!iAmSpectator){
                    requestMatchStart(()->{
                        state=State.ONLINE_MATCH; publishPresence();
                        say(Speaker.NARRATOR,"A partida começou na mesa "+t.optString("name")+". "+(t.optBoolean("matchSolo")?"Jogar só com um de cada lado.":"Jogar com os três titulares de cada lado. Se só você estiver com bots no seu lado, você ataca e defende pelos três titulares. Com duas pessoas no mesmo time, o bot ataca e defende por ele mesmo.")+" Tempo: "+matchDurationLabelFor(t.optInt("matchDurationIndex",1))+". Jogadores: "+tablePlayersSpoken(t)+". Toque com dois dedos para pausar e voltar aos menus. Toque com três dedos para entrar na voz ao vivo ou silenciar o microfone.");
                        lastEventSeq=-1; pollTable(); updateScreen();
                    },()->leaveCurrentTable(true),"partida online");
                    return;
                }
                if(state==State.ONLINE_WAIT||state==State.ONLINE_FRIENDS||state==State.ONLINE_PROFILE||state==State.ONLINE_CHAT||state==State.ONLINE_PLAYERS||state==State.ONLINE_RANKING){ updateScreen(); return; }
                if(state!=State.ONLINE_MATCH&&state!=State.PAUSED) return;
                if(iAmHost&&!iAmSpectator){
                    org.json.JSONObject actions=t.optJSONObject("actions");
                    if(actions!=null){
                        java.util.Iterator<String> it=actions.keys();
                        while(it.hasNext()){
                            String uid=it.next(); org.json.JSONObject a=actions.optJSONObject(uid); if(a==null)continue;
                            int seq=a.optInt("seq",-1);
                            int evSeq=a.optInt("evSeq",-999);
                            if(evSeq!=-999){
                                // Correção anti-travamento: a ação vale pelo
                                // evento atual, não pelo contador do aparelho.
                                // Quem reabriu o app recomeça o contador e a
                                // defesa era ignorada para sempre.
                                if(evSeq!=currentTable.optInt("eventSeq",0)) continue;
                                String key=uid+"|"+evSeq+"|"+a.optString("type");
                                if(processedOnlineActions.contains(key)) continue;
                                processedOnlineActions.add(key);
                                lastActionSeqByUid.put(uid,seq);
                                hostPlayerAction(uid,a.optString("type"),a.optInt("zone",1),a.optInt("force",1),a.optInt("throwType",1));
                                return;
                            }
                            if(seq>lastActionSeqByUid.getOrDefault(uid,-1)){
                                lastActionSeqByUid.put(uid,seq);
                                hostPlayerAction(uid,a.optString("type"),a.optInt("zone",1),a.optInt("force",1),a.optInt("throwType",1));
                                return;
                            }
                        }
                    }
                    org.json.JSONObject ga=t.optJSONObject("guestAction");
                    if(ga!=null&&ga.optInt("seq",-1)>lastActionSeqByUid.getOrDefault(t.optString("guestUid"),-1)){
                        lastActionSeqByUid.put(t.optString("guestUid"),ga.optInt("seq"));
                        hostPlayerAction(t.optString("guestUid"),ga.optString("type"),ga.optInt("zone",1),ga.optInt("force",1),ga.optInt("throwType",1));
                        return;
                    }
                    long now=System.currentTimeMillis();
                    if("defend".equals(currentTable.optString("phase"))&&onlineDefendDeadline>0&&now>onlineDefendDeadline){
                        onlineDefendDeadline=0; hostResolveDefense(-1); return;
                    }
                    if("attack".equals(currentTable.optString("phase"))&&onlineAttackDeadline>0&&now>onlineAttackDeadline){
                        onlineAttackDeadline=0;
                        int atkSeat=currentTable.optInt("attackerSeat",0);
                        org.json.JSONObject atk=seatAt(currentTable,atkSeat);
                        if(atk!=null&&(!atk.optBoolean("bot")||!seatPlaysAlone(atkSeat))) hostBotAttack(atkSeat,true);
                        return;
                    }
                }
                org.json.JSONObject ev=t.optJSONObject("event");
                if(ev!=null&&ev.optInt("seq",-1)>lastEventSeq){
                    lastEventSeq=ev.optInt("seq");
                    onOnlineEvent(t,ev);
                } else if("finished".equals(t.optString("status"))&&!"finished".equals(onlinePhase)){
                    onlinePhase="finished";
                    say(Speaker.NARRATOR,"A mesa foi encerrada. Placar: "+onlineScoreText()+" Toque no centro para voltar aos menus.");
                    recordMyStats(t);
                }
            }catch(Exception ignored){}
        });
    }
    private int nextAttackSeat(int side){
        int start=side==0?0:3;
        int last=currentTable==null?-1:currentTable.optInt(side==0?"attackSeatBySide0":"attackSeatBySide1",-1);
        for(int k=1;k<=3;k++){
            int seat=start+((last-start+k)%3+3)%3;
            if(seatAt(currentTable,seat)!=null){
                try{ currentTable.put(side==0?"attackSeatBySide0":"attackSeatBySide1",seat); }catch(Exception ignored){}
                return seat;
            }
        }
        return start;
    }
    private int defenderSeatForZone(int defendingSide,int zone){
        int seat=(defendingSide==0?0:3)+Math.max(0,Math.min(2,zone));
        if(seatAt(currentTable,seat)!=null) return seat;
        int start=defendingSide==0?0:3;
        for(int i=start;i<start+3;i++) if(seatAt(currentTable,i)!=null) return i;
        return seat;
    }
    // Correção de Kauã (17/12/2026 à noite): jogando com os três, se só uma
    // pessoa está com bots no lado dela, ela ataca e defende pelos três
    // titulares — os bots não jogam sozinhos. Com duas pessoas no mesmo
    // time, cada pessoa joga por si e o bot ataca e defende por ele mesmo.
    // Bot também joga sozinho quando o lado inteiro é de bots.
    private int controllerSeatFor(int seat){
        org.json.JSONObject st=seatAt(currentTable,seat);
        if(st==null||!st.optBoolean("bot")) return seat;
        int start=seat<3?0:3, humanSeat=-1, humans=0;
        for(int i=start;i<start+3;i++){ org.json.JSONObject o=seatAt(currentTable,i); if(o!=null&&!o.optBoolean("bot")){ humans++; humanSeat=i; } }
        return humans==1?humanSeat:seat;
    }
    private boolean seatPlaysAlone(int seat){ return controllerSeatFor(seat)==seat; }
    private boolean iControlSeat(int seat){ return !iAmSpectator&&mySeat>=0&&controllerSeatFor(seat)==mySeat; }
    private String controllerUidFor(int seat){
        org.json.JSONObject c=seatAt(currentTable,controllerSeatFor(seat));
        return c==null?"":c.optString("uid");
    }
    private void hostWriteEvent(String phase,int attackerSeat,String text){
        if(currentTable==null) return;
        try{
            int seq=currentTable.optInt("eventSeq",0)+1;
            int attackerSide=attackerSeat<3?0:1;
            int defenderSeat=currentTable.optInt("defenderSeat",defenderSeatForZone(1-attackerSide,currentTable.optInt("defenseZone",1)));
            org.json.JSONObject atk=seatAt(currentTable,attackerSeat);
            org.json.JSONObject def=seatAt(currentTable,defenderSeat);
            currentTable.put("eventSeq",seq); currentTable.put("phase",phase);
            currentTable.put("attackerSeat",attackerSeat); currentTable.put("defenderSeat",defenderSeat);
            currentTable.put("attacker",attackerSide==0?"host":"guest");
            currentTable.put("defender",attackerSide==0?"guest":"host");
            currentTable.put("updated",System.currentTimeMillis());
            org.json.JSONObject ev=new org.json.JSONObject();
            ev.put("seq",seq); ev.put("phase",phase); ev.put("attackerSeat",attackerSeat); ev.put("defenderSeat",defenderSeat);
            ev.put("attackerUid",controllerUidFor(attackerSeat)); ev.put("defenderUid",controllerUidFor(defenderSeat)); ev.put("attackerControllerSeat",controllerSeatFor(attackerSeat)); ev.put("defenderControllerSeat",controllerSeatFor(defenderSeat));
            ev.put("text",text);
            ev.put("scoreHost",currentTable.optInt("scoreHost")); ev.put("scoreGuest",currentTable.optInt("scoreGuest"));
            ev.put("turn",currentTable.optInt("turn")); ev.put("half",currentTable.optInt("half",1));
            ev.put("defenseZone",currentTable.optInt("defenseZone",1)); ev.put("defensePos",currentTable.optInt("defensePos",4));
            ev.put("attackForce",currentTable.optInt("attackForce",1)); ev.put("throwType",currentTable.optInt("throwType",1));
            ev.put("goalFor",pendingGoalFor); ev.put("goalSeat",currentTable.optInt("goalSeat",-1)); pendingGoalFor="";
            currentTable.put("event",ev);
            org.json.JSONObject patch=new org.json.JSONObject();
            patch.put("eventSeq",seq); patch.put("phase",phase); patch.put("attackerSeat",attackerSeat); patch.put("defenderSeat",defenderSeat);
            patch.put("attacker",currentTable.optString("attacker")); patch.put("defender",currentTable.optString("defender"));
            patch.put("scoreHost",currentTable.optInt("scoreHost")); patch.put("scoreGuest",currentTable.optInt("scoreGuest"));
            patch.put("turn",currentTable.optInt("turn")); patch.put("half",currentTable.optInt("half",1));
            patch.put("defenseZone",currentTable.optInt("defenseZone",1)); patch.put("defensePos",currentTable.optInt("defensePos",4));
            patch.put("attackForce",currentTable.optInt("attackForce",1)); patch.put("throwType",currentTable.optInt("throwType",1));
            patch.put("attackSeatBySide0",currentTable.optInt("attackSeatBySide0",-1)); patch.put("attackSeatBySide1",currentTable.optInt("attackSeatBySide1",-1));
            patch.put("seatGoals",currentTable.optJSONObject("seatGoals")==null?new org.json.JSONObject():currentTable.optJSONObject("seatGoals"));
            patch.put("seatDefenses",currentTable.optJSONObject("seatDefenses")==null?new org.json.JSONObject():currentTable.optJSONObject("seatDefenses"));
            patch.put("status",currentTable.optString("status","playing")); patch.put("updated",System.currentTimeMillis()); patch.put("event",ev);
            if(currentTable.optJSONObject("seats")!=null) patch.put("seats",currentTable.optJSONObject("seats"));
            patch.put("matchSolo",currentTable.optBoolean("matchSolo")); patch.put("matchDurationIndex",currentTable.optInt("matchDurationIndex",onlineMatchDurationIndex));
            patch.put("playerCount",seatCount(currentTable));
            http("PATCH",dbUrl("/tables/"+myTableId),patch.toString(),(c,b)->{});
            lastEventSeq=seq;
            onOnlineEvent(currentTable,ev);
            maybeBotTurn(phase,attackerSeat,defenderSeat,seq);
        }catch(Exception ignored){}
    }
    private void maybeBotTurn(String phase,int attackerSeat,int defenderSeat,int seq){
        if(!iAmHost||currentTable==null) return;
        // Correção anti-travamento: além do polling, um vigia por relógio
        // garante que ataque/defesa nunca fiquem presos esperando para
        // sempre (polling parado, pausa do dono ou timer perdido).
        if("attack".equals(phase)){
            org.json.JSONObject atk=seatAt(currentTable,attackerSeat);
            if(atk!=null&&atk.optBoolean("bot")&&seatPlaysAlone(attackerSeat)){
                onlineAttackDeadline=0;
                handler.postDelayed(()->{ if(currentTable!=null&&currentTable.optInt("eventSeq",0)==seq&&"attack".equals(currentTable.optString("phase"))) hostBotAttack(attackerSeat,false); },4200); // ritmo normal: bot arremessa depois do árbitro
                handler.postDelayed(()->{ if(iAmHost&&currentTable!=null&&currentTable.optInt("eventSeq",0)==seq&&"attack".equals(currentTable.optString("phase"))) hostBotAttack(attackerSeat,true); },15000);
            } else {
                onlineAttackDeadline=System.currentTimeMillis()+45000;
                handler.postDelayed(()->{ if(iAmHost&&currentTable!=null&&currentTable.optInt("eventSeq",0)==seq&&"attack".equals(currentTable.optString("phase"))){ onlineAttackDeadline=0; hostBotAttack(attackerSeat,true); } },45500);
            }
        } else if("defend".equals(phase)){
            org.json.JSONObject def=seatAt(currentTable,defenderSeat);
            if(def!=null&&def.optBoolean("bot")&&seatPlaysAlone(defenderSeat)){
                onlineDefendDeadline=0;
                handler.postDelayed(()->{ if(currentTable!=null&&currentTable.optInt("eventSeq",0)==seq&&"defend".equals(currentTable.optString("phase"))) hostBotDefend(defenderSeat); },2400); // depois que a bola termina de tocar
                handler.postDelayed(()->{ if(iAmHost&&currentTable!=null&&currentTable.optInt("eventSeq",0)==seq&&"defend".equals(currentTable.optString("phase"))) hostBotDefend(defenderSeat); },7000);
            } else if(onlineDefendDeadline>0){
                long wait=Math.max(500,onlineDefendDeadline-System.currentTimeMillis()+300);
                handler.postDelayed(()->{ if(iAmHost&&currentTable!=null&&currentTable.optInt("eventSeq",0)==seq&&"defend".equals(currentTable.optString("phase"))){ onlineDefendDeadline=0; hostResolveDefense(-1); } },wait);
            }
        }
    }
    private void hostBotAttack(int seat,boolean timeout){
        org.json.JSONObject bot=seatAt(currentTable,seat); if(bot==null) return;
        int level=bot.optInt("level",1);
        int zone=random.nextInt(3);
        int force=level==0?(random.nextBoolean()?0:1):level==2?(random.nextBoolean()?2:1):1;
        int type=random.nextBoolean()?0:1;
        hostAttackFromSeat(seat,zone,force,type,timeout);
    }
    private void hostBotDefend(int seat){
        org.json.JSONObject bot=seatAt(currentTable,seat); if(bot==null) return;
        int level=bot.optInt("level",1);
        int zone=currentTable.optInt("defenseZone",1);
        double p=level==0?0.45:level==2?0.85:0.65;
        int defendZone=random.nextDouble()<p?zone:(zone+(random.nextBoolean()?1:2))%3;
        hostResolveDefense(defendZone);
    }
    private void onOnlineEvent(org.json.JSONObject t,org.json.JSONObject ev){
        String phase=ev.optString("phase"), text=ev.optString("text");
        int attackerSeat=ev.optInt("attackerSeat",0), defenderSeat=ev.optInt("defenderSeat",3);
        onlineDefenseZone=ev.optInt("defenseZone",1); onlineDefensePos=ev.optInt("defensePos",4);
        clearSpeech(); defenseCueSeq++;
        String goalFor=ev.optString("goalFor","");
        if(goalFor.isEmpty()&&ev.optInt("goalSeat",-1)>=0) goalFor=ev.optInt("goalSeat")<3?"host":"guest";
        String spokenText=text;
        if(!goalFor.isEmpty()||text.contains("Gol do")||text.contains("É gol")){
            boolean mineGoal;
            if(iAmSpectator) mineGoal=goalFor.equals("host");
            else mineGoal=(mySide==0&&goalFor.equals("host"))||(mySide==1&&goalFor.equals("guest"));
            goalSound(mineGoal);
            String scoringTeam="host".equals(goalFor)?t.optString("hostTeam"):t.optString("guestTeam");
            String goalHead=iAmSpectator?("Gol do "+scoringTeam+"! "):mineGoal?("Gol do seu time! Gol do "+scoringTeam+"! "):("Gol do adversário. Gol do "+scoringTeam+". Não foi gol seu. ");
            spokenText=goalHead+text+" Placar: "+t.optString("hostTeam")+" "+ev.optInt("scoreHost")+", "+t.optString("guestTeam")+" "+ev.optInt("scoreGuest")+".";
        } else if(text.contains("Defesa")) bodyThud();
        final int evSeq=ev.optInt("seq",-1);
        if("defend".equals(phase)){
            // Correção de Kauã: bola em todo arremesso online, para todo
            // mundo na mesa (quem arremessou, quem defende, companheiros e
            // espectador), não só para quem defende e não só no gol. Quem
            // arremessou neste aparelho já ouviu a bola no toque, então não
            // toca de novo para essa pessoa.
            boolean iThrewHere=iControlSeat(attackerSeat)&&lastLocalBallZone==onlineDefenseZone&&System.currentTimeMillis()-lastLocalBallAt<3500;
            if(!iThrewHere){
                int f=ev.optInt("attackForce",1);
                floorDrag();
                if(iControlSeat(defenderSeat)){
                    defenseCue(onlineDefenseZone,f==2?1700:f==0?2400:2000,ev.optInt("throwType",1),f);
                    vibrateSide(onlineDefenseZone);
                } else {
                    ballSound(onlineDefenseZone,f==2?900:f==0?1400:1100,ev.optInt("throwType",1),f);
                }
            }
            final String defendText=spokenText;
            final boolean iDefend=iControlSeat(defenderSeat);
            final String defendInstruction="Defenda"+(defenderSeat==mySeat?"!":" por "+seatSpoken(seatAt(currentTable,defenderSeat))+", pelos três titulares!")+" Bola "+positionPhrase(onlineDefenseZone,onlineDefensePos)+". Toque na "+sideName(onlineDefenseZone)+"!";
            // Uma bola sozinha primeiro; o anúncio vem depois dela, uma vez.
            handler.postDelayed(()->{ if(state==State.ONLINE_MATCH&&lastEventSeq==evSeq){ say(Speaker.NARRATOR,defendText); if(iDefend) say(Speaker.NARRATOR,defendInstruction); } },1600);
        } else {
            say(Speaker.NARRATOR,spokenText);
        }
        if("finished".equals(phase)||"finished".equals(t.optString("status"))){
            onlinePhase="finished"; whistleLong(3);
            if(botRotationHasNext()) say(Speaker.NARRATOR,"Fim da rodada. Placar final: "+onlineScoreText()+" O próximo bot é "+botRotationNextName()+". A próxima rodada começa sozinha em alguns segundos, ou toque no centro para começar já. Toque na esquerda ou na direita para voltar aos menus.");
            else say(Speaker.NARRATOR,"Fim da partida online. Placar final: "+onlineScoreText()+" Toque no centro para voltar aos menus.");
            recordMyStats(t); scheduleBotRotationNext(); updateScreen(); return;
        }
        final int seq=ev.optInt("seq",-1);
        if(iAmSpectator){
            onlinePhase="spectate";
            if("attack".equals(phase)&&onlineRefereePlayedForSeq!=seq){ onlineRefereePlayedForSeq=seq; refereeSilenceSequence(()->{},true); }
            updateScreen(); return;
        }
        if("attack".equals(phase)){
            // Correção de Kauã: "Quiet please", apito e "Play" da CBDV em
            // toda vez de atacar (minha, do outro jogador ou do bot), uma
            // vez por evento. Antes só tocava na minha vez e ainda podia
            // ser cortado da fila pelo evento seguinte.
            boolean myTurn=iControlSeat(attackerSeat);
            // Correção anti-travamento: a vez de atacar já aceita toque no
            // anúncio, sem ficar "esperando o lance" durante o árbitro.
            if(myTurn){ onlinePhase="attack"; onlineActionSentForSeq=-1;
                // Fala curta e na hora: toque já vale, sem esperar o árbitro
                // nem ouvir a explicação longa a cada vez de atacar.
                vibrate(60);
                say(Speaker.NARRATOR,"Sua vez de atacar"+(attackerSeat==mySeat?". Toque ou deslize.":" com "+seatSpoken(seatAt(currentTable,attackerSeat))+", pelos três titulares. Toque ou deslize."));
                updateScreen();
            }
            if(onlineRefereePlayedForSeq!=seq){
                onlineRefereePlayedForSeq=seq;
                refereeSilenceSequence(()->{},true);
            }
            if(!myTurn){
                onlinePhase="wait";
                org.json.JSONObject who=seatAt(t,attackerSeat);
                say(Speaker.NARRATOR,"Esperando "+(who==null?"o lance":seatSpoken(who))+".");
            }
        } else if("defend".equals(phase)&&iControlSeat(defenderSeat)){
            onlinePhase="defend"; onlineActionSentForSeq=-1;
            updateScreen();
        } else if("defend".equals(phase)){
            onlinePhase="wait";
        } else {
            onlinePhase="wait";
            org.json.JSONObject who=seatAt(t,"attack".equals(phase)?attackerSeat:defenderSeat);
            say(Speaker.NARRATOR,"Esperando "+(who==null?"o lance":seatSpoken(who))+".");
        }
        updateScreen();
    }
    private void sendOnlineAction(String type,int zone,int force,int throwType){
        if(onlineActionSentForSeq==lastEventSeq) return;
        onlineActionSentForSeq=lastEventSeq;
        sendOnlineActionRetry(type,zone,force,throwType,lastEventSeq,0);
    }
    private void sendOnlineActionRetry(String type,int zone,int force,int throwType,int evSeq,int attempt){
        myActionSeq++;
        String body="{\"seq\":"+myActionSeq+",\"evSeq\":"+evSeq+",\"type\":\""+type+"\",\"zone\":"+zone+",\"force\":"+force+",\"throwType\":"+throwType+",\"seat\":"+mySeat+",\"ts\":"+System.currentTimeMillis()+"}";
        http("PUT",dbUrl("/tables/"+myTableId+"/actions/"+fbUid),body,(c,b)->{
            // Correção anti-travamento: se o envio falhar, reenvia em vez
            // de a defesa/arremesso sumirem e o lance ficar preso.
            if((c<200||c>=300)&&attempt<3&&lastEventSeq==evSeq)
                handler.postDelayed(()->sendOnlineActionRetry(type,zone,force,throwType,evSeq,attempt+1),700);
        });
    }
    private void onlineAttackTouch(int zone){
        onlinePhase="wait"; floorDrag(); ballSound(zone,throwForce==2?700:throwForce==0?1200:900,throwType,throwForce);
        if(iAmHost) hostAttackFromSeat(currentTable==null?mySeat:currentTable.optInt("attackerSeat",mySeat),zone,throwForce,throwType,false);
        else {
            sendOnlineAction("attack",zone,throwForce,throwType);
            handler.postDelayed(()->say(Speaker.NARRATOR,"Você arremessou para a "+sideName(zone)+". Esperando a defesa."),1950);
        }
        updateScreen();
    }
    private void onlineDefendTouch(int zone){
        defenseCueSeq++; onlinePhase="wait";
        if(iAmHost) hostResolveDefense(zone);
        else { sendOnlineAction("defend",zone,1,1); say(Speaker.NARRATOR,"Você defendeu na "+sideName(zone)+"."); }
        updateScreen();
    }
    private void hostPlayerAction(String uid,String type,int zone,int force,int throwType){
        if(currentTable==null) return;
        int attackerSeat=currentTable.optInt("attackerSeat",0), defenderSeat=currentTable.optInt("defenderSeat",3);
        org.json.JSONObject atk=seatAt(currentTable,attackerSeat), def=seatAt(currentTable,defenderSeat);
        if("attack".equals(type)&&"attack".equals(currentTable.optString("phase"))&&atk!=null&&uid.equals(controllerUidFor(attackerSeat))){
            hostAttackFromSeat(attackerSeat,zone,force,throwType,false);
        } else if("defend".equals(type)&&"defend".equals(currentTable.optString("phase"))&&def!=null&&uid.equals(controllerUidFor(defenderSeat))){
            onlineDefendDeadline=0; hostResolveDefense(zone);
        }
    }
    private void hostAttackFromSeat(int seat,int zone,int force,int throwType,boolean timeout){
        if(currentTable==null||!"attack".equals(currentTable.optString("phase"))) return;
        try{
            int side=seat<3?0:1;
            int defenderSeat=defenderSeatForZone(1-side,zone);
            currentTable.put("defenseZone",zone); currentTable.put("defensePos",positionForSide(zone));
            currentTable.put("attackForce",force); currentTable.put("throwType",throwType);
            currentTable.put("defenderSeat",defenderSeat);
            org.json.JSONObject atk=seatAt(currentTable,seat), def=seatAt(currentTable,defenderSeat);
            onlineAttackDeadline=0;
            onlineDefendDeadline=def!=null&&def.optBoolean("bot")&&seatPlaysAlone(defenderSeat)?0:System.currentTimeMillis()+(force==2?10000:force==0?14000:12000);
            String who=atk==null?"Jogador":seatSpoken(atk);
            String defWho=def==null?"a defesa":seatSpoken(def);
            hostWriteEvent("defend",seat,(timeout?"Tempo esgotado, arremesso automático. ":"")+who+" arremessa "+throwTypeName(throwType)+" com "+forceName(force)+" para a "+sideName(zone)+"! Bola "+positionPhrase(zone,currentTable.optInt("defensePos"))+". Defende "+defWho+".");
        }catch(Exception ignored){}
    }
    private void bumpSeatStat(String field,int seat){
        try{
            org.json.JSONObject m=currentTable.optJSONObject(field);
            if(m==null){ m=new org.json.JSONObject(); currentTable.put(field,m); }
            m.put(String.valueOf(seat),m.optInt(String.valueOf(seat),0)+1);
        }catch(Exception ignored){}
    }
    private void hostResolveDefense(int defendZone){
        if(currentTable==null||!"defend".equals(currentTable.optString("phase"))) return;
        try{
            int attackerSeat=currentTable.optInt("attackerSeat",0);
            int defenderSeat=currentTable.optInt("defenderSeat",3);
            int zone=currentTable.optInt("defenseZone",1);
            boolean hostAttacking=attackerSeat<3;
            org.json.JSONObject atk=seatAt(currentTable,attackerSeat), def=seatAt(currentTable,defenderSeat);
            String atkName=atk==null?"atacante":seatSpoken(atk);
            String defName=def==null?"defensor":seatSpoken(def);
            String atkTeam=hostAttacking?currentTable.optString("hostTeam"):currentTable.optString("guestTeam");
            int turn=currentTable.optInt("turn")+1; currentTable.put("turn",turn);
            String result; boolean goal=false, defense=false;
            int atkForce=currentTable.optInt("attackForce",1);
            double roll=random.nextDouble();
            boolean breakthrough=defendZone==zone&&atkForce==2&&roll<0.16;
            double foulP=atkForce==2?0.075:atkForce==0?0.03:0.05;
            double goalP=atkForce==2?0.86:atkForce==0?0.62:0.78;
            currentTable.put("goalSeat",-1);
            if(defendZone==zone&&!breakthrough){
                defense=true; bumpSeatStat("seatDefenses",defenderSeat);
                result="Defesa de "+defName+" na "+sideName(zone)+"! Parou o arremesso com "+forceName(atkForce)+" de "+atkName+" com o corpo, bola dominada!";
            } else if(!breakthrough&&roll<foulP){
                whistleLong(1); result="Falta no arremesso com "+forceName(atkForce)+" de "+atkName+". Árbitro marca e o jogo já continua.";
            } else if(breakthrough||roll<goalP){
                goal=true; pendingGoalFor=hostAttacking?"host":"guest"; currentTable.put("goalSeat",attackerSeat); bumpSeatStat("seatGoals",attackerSeat);
                if(hostAttacking) currentTable.put("scoreHost",currentTable.optInt("scoreHost")+1);
                else currentTable.put("scoreGuest",currentTable.optInt("scoreGuest")+1);
                result="Gol do "+atkTeam+"! É gol de "+atkName+" com "+forceName(atkForce)+"! A bola foi na "+sideName(zone)+" e "+defName+(breakthrough?" tocou, mas a bola forte furou a defesa.":defendZone<0?" não chegou a tempo.":" defendeu para outro lado.");
                if(atk!=null&&atk.optBoolean("bot")&&seatPlaysAlone(attackerSeat)) result+=" "+botPhraseFor(atk.optString("displayName"),true);
            } else if(roll<goalP+0.12){
                postClang(); result="Na trave! O arremesso com "+forceName(atkForce)+" de "+atkName+" bate na trave e sai.";
            } else {
                result="Bola fora. O arremesso com "+forceName(atkForce)+" de "+atkName+" passou raspando o gol.";
            }
            if(defense&&def!=null&&def.optBoolean("bot")&&seatPlaysAlone(defenderSeat)) result+=" "+botPhraseFor(def.optString("displayName"),false);
            int sh=currentTable.optInt("scoreHost"), sg=currentTable.optInt("scoreGuest");
            String score=" Placar: "+currentTable.optString("hostTeam")+" "+sh+", "+currentTable.optString("guestTeam")+" "+sg+".";
            if(onlineTimeExpired||turn>=24||Math.abs(sh-sg)>=10){
                currentTable.put("status","finished");
                stopOnlineClock();
                hostWriteEvent("finished",attackerSeat,(onlineTimeExpired?"Tempo esgotado. Acabou o tempo da partida de "+matchDurationLabelFor(onlineMatchDurationIndex)+". ":"")+result+score+(Math.abs(sh-sg)>=10?" Mercy rule, diferença de dez gols.":""));
                return;
            }
            int nextSide=hostAttacking?1:0;
            int nextSeat=nextAttackSeat(nextSide);
            if(currentTable.optInt("half",1)==1&&matchHalvesFor(onlineMatchDurationIndex)==2&&(onlineHalfExpired||turn==12)){
                currentTable.put("half",2);
                String subs=onlineHalftimeSubstitutionText();
                scheduleOnlineSecondHalfClock();
                hostWriteEvent("attack",nextSeat,result+score+" Fim do primeiro tempo. Intervalo entre os tempos, troca de lado."+subs+" Começa o segundo tempo, relógio ligado: "+matchDurationLabelFor(onlineMatchDurationIndex)+".");
                return;
            }
            hostWriteEvent("attack",nextSeat,result+score+(defense?" Contra-ataque do outro lado, defesa desarrumada! Vai rápido!":""));
        }catch(Exception ignored){}
    }
    private String botPhraseFor(String name,boolean scored){
        for(int c=0;c<botCategories.length;c++) for(String[] theme:botThemeBots[c]) for(String n:theme) if(n.equals(name)){
            String savedName=botName, savedCat=botCategoryName;
            botName=name; botCategoryName=botCategories[c];
            String phrase=botPhrase(scored);
            botName=savedName; botCategoryName=savedCat;
            return "Bot "+name+" fala: "+phrase;
        }
        return "";
    }
    private void recordMyStats(org.json.JSONObject t){
        if(t==null||iAmSpectator||mySeat<0||fbUid.isEmpty()) return;
        String tid=t.optString("id",myTableId);
        org.json.JSONObject rot=t.optJSONObject("botRotation");
        if(rot!=null) tid=tid+"-rodada"+rot.optInt("index",0);
        if(tid.equals(statsRecordedForTable)) return;
        statsRecordedForTable=tid;
        String doneKey="statsDone-"+tid;
        SharedPreferences prefs=getSharedPreferences("goalball",MODE_PRIVATE);
        if(prefs.getBoolean(doneKey,false)) return;
        prefs.edit().putBoolean(doneKey,true).apply();
        int sh=t.optInt("scoreHost"), sg=t.optInt("scoreGuest");
        boolean win=(mySide==0&&sh>sg)||(mySide==1&&sg>sh);
        boolean draw=sh==sg;
        org.json.JSONObject goals=t.optJSONObject("seatGoals"), defenses=t.optJSONObject("seatDefenses");
        final int myGoals=goals==null?0:goals.optInt(String.valueOf(mySeat),0);
        final int myDefenses=defenses==null?0:defenses.optInt(String.valueOf(mySeat),0);
        http("GET",dbUrl("/profiles/"+fbUid),null,(code,body)->{
            org.json.JSONObject stats=new org.json.JSONObject();
            try{ org.json.JSONObject p=new org.json.JSONObject(body); org.json.JSONObject old=p.optJSONObject("stats"); if(old!=null) stats=old; }catch(Exception ignored){}
            try{
                stats.put("matches",stats.optInt("matches")+1);
                if(win) stats.put("wins",stats.optInt("wins")+1);
                else if(draw) stats.put("draws",stats.optInt("draws")+1);
                else stats.put("losses",stats.optInt("losses")+1);
                stats.put("goals",stats.optInt("goals")+myGoals);
                stats.put("defenses",stats.optInt("defenses")+myDefenses);
                org.json.JSONObject patch=new org.json.JSONObject(); patch.put("stats",stats);
                patch.put("username",onlineUser); patch.put("displayName",myDisplayName());
                http("PATCH",dbUrl("/profiles/"+fbUid),patch.toString(),(c,b)->{});
            }catch(Exception ignored){}
        });
    }

    @Override protected void onPause(){ super.onPause(); handler.removeCallbacks(idleRepeat); clearSpeech(); try{ if(refereeDirectPlayer!=null){ refereeDirectPlayer.stop(); refereeDirectPlayer.release(); refereeDirectPlayer=null; } }catch(Exception ignored){} }
    @Override protected void onDestroy(){ try{ handler.removeCallbacks(readerGateWatcher); }catch(Exception ignored){} try{ if(accessibilityManager!=null){ if(touchExplorationListener!=null) accessibilityManager.removeTouchExplorationStateChangeListener(touchExplorationListener); if(accessibilityStateListener!=null) accessibilityManager.removeAccessibilityStateChangeListener(accessibilityStateListener); } }catch(Exception ignored){} try{ leaveLiveVoice(false); if(liveVoiceView!=null) liveVoiceView.destroy(); }catch(Exception ignored){} try{ if(onlineActive&&!fbUid.isEmpty()) http("DELETE",dbUrl("/presence/"+fbUid),null,(c,b)->{}); }catch(Exception ignored){} try{ if(tts!=null){tts.stop();tts.shutdown();} }catch(Exception ignored){} super.onDestroy(); }
}
