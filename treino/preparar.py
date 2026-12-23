import io, os, sys, time, numpy as np, torch, pyarrow.parquet as pq
os.environ["HF_HUB_DISABLE_XET"]="1"  # servidor Xet pode estar bloqueado
from multiprocessing import Pool
from PIL import Image
sys.path.insert(0, sys.path[0]); from vocab import *
D = "/opt/tm/data/"
def one(k):
    im = Image.open(io.BytesIO(raw[k])).convert("RGB"); w,h = im.size; s=min(w,h)
    im = im.crop(((w-s)//2,(h-s)//2,(w+s)//2,(h+s)//2))
    X[k]=np.asarray(im.resize((128,128),Image.LANCZOS)); Y[k]=np.asarray(im.resize((224,224),Image.BICUBIC))
if __name__=="__main__":
    t0=time.time()
    if not os.path.exists(D+"dom.npy"):
        raw=[]; dom=[]
        for f in ["afhq0","afhq1","flowers","land0","land1"]:
            t=pq.read_table(D+f+".parquet"); raw+=[x["bytes"] for x in t["image"].to_pylist()]
            dom+= [int(c) for c in t["class"].to_pylist()] if f[0]=="a" else [3 if f=="flowers" else 4]*len(t)
        dom=np.array(dom); print(len(raw),np.bincount(dom))
        # memmap: os 4 processos gravam direto no disco, sem duplicar tudo na RAM
        mm=lambda n,k: np.lib.format.open_memmap(D+n,"w+","uint8",(len(raw),k,k,3))
        X=mm("x128.npy",128); Y=mm("y224.npy",224)
        with Pool(4) as p:
            for _ in p.imap_unordered(one,range(len(raw)),chunksize=64): pass
        X.flush(); Y.flush(); np.save(D+"dom.npy",dom); del raw; print("imgs",time.time()-t0,flush=True)
    x=np.load(D+"x128.npy",mmap_mode="r"); y=np.load(D+"y224.npy",mmap_mode="r"); dom=np.load(D+"dom.npy")
    from transformers import CLIPModel, CLIPTokenizerFast
    n="openai/clip-vit-base-patch32"; clip=CLIPModel.from_pretrained(n).eval(); tok=CLIPTokenizerFast.from_pretrained(n)
    M=torch.tensor([.48145466,.4578275,.40821073]).view(3,1,1); SD=torch.tensor([.26862954,.26130258,.27577711]).view(3,1,1)
    L=[];E=[]
    import onnxruntime as ort   # ~1.5x mais rápido que o PyTorch nesta CPU (enc.onnx/clip.onnx: exportados por acelerar.py)
    enc_o=ort.InferenceSession(D+"enc.onnx"); clip_o=ort.InferenceSession(D+"clip.onnx")
    with torch.inference_mode():
        for i in range(0,len(x),64):
            b=np.array(x[i:i+64]).transpose(0,3,1,2).astype("f4")/255
            L.append(torch.from_numpy(enc_o.run(None,{"x":b})[0]).half())
            v=((torch.from_numpy(np.array(y[i:i+64])).permute(0,3,1,2).float()/255-M)/SD).numpy()
            E.append(torch.nn.functional.normalize(torch.from_numpy(clip_o.run(None,{"x":v})[0]),dim=-1))
            if i%1600==0: print(i,time.time()-t0,flush=True)
        L=torch.cat(L);E=torch.cat(E)
        def zs(idx,frases):
            k=tok(frases,padding=True,return_tensors="pt")
            w=torch.nn.functional.normalize(clip.text_projection(clip.text_model(**k).pooler_output),dim=-1)
            p=(100*E[idx]@w.T).softmax(-1).max(-1); return p.values.numpy(),p.indices.numpy()
        s=np.zeros(len(x),int); a=np.zeros(len(x),int)
        s[dom==0]=S["gato"]; s[dom==1]=S["cachorro"]; s[dom==3]=S["flor"]
        for d,lst in ((2,SELV),(4,PAIS)):
            ix=np.where(dom==d)[0]; _,k=zs(ix,["a photo of "+dict(SUJ)[n] for n in lst]); s[ix]=[S[lst[j]] for j in k]
        for nome,cores in CORES.items():
            ix=np.where(s==S[nome])[0]; en=dict(SUJ)[nome][2:]
            p,k=zs(ix,[f"a photo of a {dict(ATR)[c]} {en}" for c in cores]); a[ix]=np.where(p>.4,[A[cores[j]] for j in k],0)
        ix=np.where(dom==4)[0]; p,k=zs(ix,["a landscape photo, "+dict(ATR)[c] for c in CLIMA]); a[ix]=np.where(p>.4,[A[CLIMA[j]] for j in k],0)
    torch.save(dict(z=L,s=torch.tensor(s),a=torch.tensor(a)),D+"lat.pt")
    print("z media/desvio",L.float().mean((0,2,3)),L.float().std((0,2,3)))
    for i,(n,_) in enumerate(SUJ): print(n,(s==i).sum(),{ATR[j][0]:int(((s==i)&(a==j)).sum()) for j in range(len(ATR)) if ((s==i)&(a==j)).any()})
    # folha de conferência: 8 exemplos por sujeito
    rng=np.random.default_rng(0); rows=[]
    for i in range(1,len(SUJ)):
        ix=np.where(s==i)[0]; rows.append(np.concatenate(x[rng.choice(ix,8,replace=len(ix)<8)][:,::2,::2],1))
    Image.fromarray(np.concatenate(rows)).save(D+"folha.png"); print("fim",time.time()-t0)
