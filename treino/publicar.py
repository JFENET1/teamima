"""python publicar.py VERSAO -> monta a pasta modelo/ (o que o app baixa) e grava a versão dentro do APK."""
import sys,json,hashlib,os,shutil
R=os.path.join(os.path.dirname(os.path.abspath(__file__)),".."); AS=R+"/app/src/main/assets/"; OUT=sys.argv[2] if len(sys.argv)>2 else R+"/modelo"
v=int(sys.argv[1]); os.makedirs(OUT,exist_ok=True); arq=[]
for n in ("teamima.onnx","decoder.onnx","vocab.txt"):
    b=open(AS+n,"rb").read(); h=hashlib.sha256(b).hexdigest(); a,e=n.split("."); u=f"{a}-{h[:12]}.{e}"; open(f"{OUT}/{u}","wb").write(b)
    arq.append(dict(nome=n,url=u,tamanho=len(b),sha256=h))
# guarda os 3 últimos modelos: quem leu um modelo.json em cache ainda consegue baixar
usados={a["url"] for a in arq}
for f in sorted((f for f in os.listdir(OUT) if f.startswith("teamima-") and f not in usados),key=lambda f:-os.path.getmtime(f"{OUT}/{f}"))[2:]: os.remove(f"{OUT}/{f}")
j=json.dumps(dict(versao=v,arquivos=arq),indent=1); open(OUT+"/modelo.json","w").write(j)
if len(sys.argv)<3: open(AS+"modelo.json","w").write(j)
print(j)
