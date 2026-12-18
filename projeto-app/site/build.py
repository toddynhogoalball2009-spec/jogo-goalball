#!/usr/bin/env python3
import json, re, pathlib
src = pathlib.Path.home()/"workspace/jogo-goalball-apk/app/src/main/java/br/kaua/goalball/MainActivity.java"
java = src.read_text(encoding="utf-8")
key = re.search(r'FB_API_KEY\s*=\s*"([^"]+)"', java).group(1)

def parse_args(s):
    args=[]; i=0
    while i < len(s):
        while i < len(s) and s[i] in ' ,\n\t': i+=1
        if i>=len(s): break
        if s[i]=='"':
            j=i+1; buf=''
            while j < len(s):
                if s[j]=='\\': buf+=s[j+1]; j+=2; continue
                if s[j]=='"': break
                buf+=s[j]; j+=1
            args.append(buf); i=j+1
        else:
            j=i
            while j < len(s) and s[j] not in ',)': j+=1
            tok=s[i:j].strip()
            if tok:
                try: args.append(int(tok))
                except: args.append(tok)
            i=j
    return args

def team_obj(argstr):
    a=parse_args(argstr)
    return {"name":a[0],"strength":a[1],"coach":a[2],"players":a[3:]}

lists={}; vars_={}
# process in source order
pattern=re.compile(
 r'(?:Team\s+(\w+)\s*=\s*team\((.*?)\)\s*;)'
 r'|(?:(\w+)\.add\(team\((.*?)\)\)\s*;)'
 r'|(?:(\w+)\.add\((\w+)\)\s*;)'
 r'|(?:addIfAbsent\((\w+),find\((\w+),"([^"]+)"\)\)\s*;)'
 r'|(?:addReserve\(find\((\w+),"([^"]+)"\),"([^"]+)"\)\s*;)', re.S)
for m in pattern.finditer(java):
    if m.group(1):
        vars_[m.group(1)]=team_obj(m.group(2))
    elif m.group(3):
        lists.setdefault(m.group(3),[]).append(team_obj(m.group(4)))
    elif m.group(5) and m.group(6) in vars_:
        lst=lists.setdefault(m.group(5),[])
        if all(t["name"]!=vars_[m.group(6)]["name"] for t in lst): lst.append(vars_[m.group(6)])
    elif m.group(7):
        src_list=lists.get(m.group(8),[])
        t=next((x for x in src_list if x["name"]==m.group(9)),None)
        if t:
            lst=lists.setdefault(m.group(7),[])
            if all(x["name"]!=t["name"] for x in lst): lst.append(t)
    elif m.group(10):
        # reserva real de transferência (addReserve no APK): entra também na web
        t=next((x for x in lists.get(m.group(10),[]) if x["name"]==m.group(11)),None)
        if t and m.group(12) not in t["players"]: t["players"].append(m.group(12))

comps=[
 ("Campeonato Brasileiro Série A 2027","serieA","fSerieA"),
 ("Campeonato Brasileiro Série B 2027","serieB","fSerieB"),
 ("Regional Centro-Norte","regCentroNorte","fRegCentroNorte"),
 ("Regional Sudeste 1","regSudeste1","fRegSudeste1"),
 ("Regional Sudeste 2","regSudeste2","fRegSudeste2"),
 ("Regional Sul","regSul","fRegSul"),
 ("Regional Nordeste","regNordeste","fRegNordeste"),
 ("Seleção Brasileira","brazilTeams","fBrazilTeams"),
 ("Mundial principal","seniorCountries","fSeniorCountries"),
 ("Mundial Juvenil","countries","fCountries"),
 ("Paralimpíada","paralympicCountries","fParalympicCountries"),
 ("Jogos Juvenis da CBDV","regionalYouth","fRegionalYouth"),
 ("Desafio de Seleções do CPB","brazilTeams","fBrazilTeams"),
]
data=[{"name":n,"masc":lists.get(a,[]),"fem":lists.get(b,[])} for n,a,b in comps]
for d in data: print(d["name"], len(d["masc"]), len(d["fem"]))
tpl=(pathlib.Path(__file__).parent/"template.html").read_text(encoding="utf-8")
photos={}
# Fotos com ressalva explícita de conferir/decidir antes de publicar ficam fora.
EXCLUDE_PHOTOS={"assiria-angelina-batista-da-silva.jpg","ana-helena-alves-faria.jpg","gecica-de-sousa-silva.jpg","ramine-nunes-dos-santos.jpg","sarah-trindade-costa.jpg","josue-cavajak-miranda.jpg","brunna-rayssa-pereira-do-nascimento.jpg","jurandir-pereira-da-silva.jpg","leticia-lombarde-vilela.jpg","graziele-mendes-marques.jpg"}
for r in json.loads((pathlib.Path.home()/"workspace/jogo-goalball-apk/photos-instagram/sources.json").read_text(encoding="utf-8")):
    if r["file"] in EXCLUDE_PHOTOS: continue
    import base64
    data_uri="data:image/jpeg;base64,"+base64.b64encode((pathlib.Path.home()/"workspace/jogo-goalball-apk/photos-instagram"/r["file"]).read_bytes()).decode()
    photos[r["name"].lower()]={"url":data_uri,"credit":f"Foto de perfil pública de {r['name']} no Instagram {r['instagram']}. Fonte: perfil público do atleta.","source":r["profile"]}
import base64 as _b64
trophy="data:image/png;base64,"+_b64.b64encode((pathlib.Path(__file__).parent/"trophy.png").read_bytes()).decode()
ball="data:audio/mpeg;base64,"+_b64.b64encode((pathlib.Path(__file__).parent/"audio/cbdv-bola-arremesso-gol.mp3").read_bytes()).decode()
referee="data:audio/mpeg;base64,"+_b64.b64encode((pathlib.Path(__file__).parent/"audio/referee-quiet-apito-play-cbdv.mp3").read_bytes()).decode()
out=tpl.replace("__DATA__",json.dumps(data,ensure_ascii=False)).replace("__FBKEY__",key).replace("__PHOTOS__",json.dumps(photos,ensure_ascii=False)).replace("__TROPHY__",trophy).replace("__BALL__",ball).replace("__REFEREE__",referee)
(pathlib.Path(__file__).parent/"index.html").write_text(out,encoding="utf-8")
print("index.html",len(out))
