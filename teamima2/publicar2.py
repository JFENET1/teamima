"""python publicar2.py PASTA VERSAO -> modelo2/: a Teamima 2 em pedaços de 48 MB (o GitHub não aceita arquivo acima de 100 MB)."""
import sys,json,hashlib,os,shutil
P,V=sys.argv[1],int(sys.argv[2]); O=os.path.join(os.path.dirname(os.path.abspath(__file__)),"..","modelo2"); os.makedirs(O,exist_ok=True); H=lambda b:hashlib.sha256(b).hexdigest(); arq=[]; uso={"modelo.json","LICENCAS.md","OPENRAIL++-M.md"}
for n in ("mtenc.onnx","mtenc.bin","mtdec.onnx","mtdec.bin","texto.onnx","texto.bin","pintor.onnx","pintor.bin"):
    b=open(f"{P}/{n}","rb").read(); ps=[]
    for k in range(0,len(b),48<<20):
        c=b[k:k+(48<<20)]; h=H(c); u=f"{n}.{k//(48<<20):02d}-{h[:10]}"; uso.add(u); open(f"{O}/{u}","wb").write(c); ps.append(dict(url=u,tamanho=len(c),sha256=h))
    arq.append(dict(nome=n,tamanho=len(b),sha256=H(b),partes=ps))
for f in os.listdir(O):
    if f not in uso: os.remove(f"{O}/{f}")
json.dump(dict(versao=V,arquivos=arq),open(O+"/modelo.json","w"),indent=1); print(len(arq),"arquivos",sum(a["tamanho"] for a in arq)>>20,"MB")
