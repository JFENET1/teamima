"""python ajustar_decoder.py MINUTOS: afina o descompressor TAESD com as nossas fotos (encoder congelado)."""
import sys,time,copy,torch,numpy as np,torch.nn as nn,torch.nn.functional as F
from PIL import Image; from safetensors.torch import load_file,save_file; from huggingface_hub import hf_hub_download
from taesd import decoder
D="/opt/tm/data/"; MIN=float(sys.argv[1]); torch.manual_seed(0); CL=torch.channels_last
z=torch.load(D+"lat.pt")["z"].float(); x=np.load(D+"x128.npy",mmap_mode="r"); N=len(z)
p=torch.randperm(N); val=p[:192]; tr=p[192:]
w=load_file(hf_hub_download("timm/vgg16.tv_in1k","model.safetensors")); vgg=nn.ModuleDict(); c=3
for i,o in ((0,64),(2,64),(5,128),(7,128),(10,256)):
    vgg[str(i)]=nn.Conv2d(c,o,3,padding=1); vgg[str(i)].load_state_dict({"weight":w[f"features.{i}.weight"],"bias":w[f"features.{i}.bias"]}); c=o
vgg=vgg.to(memory_format=CL).requires_grad_(False); M=torch.tensor([.485,.456,.406]).view(1,3,1,1); S=torch.tensor([.229,.224,.225]).view(1,3,1,1)
def feats(a):
    a=(a-M)/S; r=[]
    for i in ("0","2","5","7","10"):
        if i in("5","10"): a=F.max_pool2d(a,2)
        a=F.relu(vgg[i](a)); 
        if i in("2","7","10"): r.append(a/(a.pow(2).sum(1,keepdim=True).sqrt()+1e-6))
    return r
def perda(y,t):
    with torch.no_grad(): ft=feats(t)
    per=sum((a-b).pow(2).sum(1).mean() for a,b in zip(feats(y),ft)); return (y-t).abs().mean(),per
def lote(ix): return z[ix],(torch.from_numpy(np.stack([x[int(i)] for i in ix])).permute(0,3,1,2).float()/255).contiguous(memory_format=CL)
def avaliar(m):
    with torch.inference_mode(): r=[[float(k) for k in perda(m(a).clamp(0,1),b)] for a,b in (lote(val[i:i+32]) for i in range(0,192,32))]
    return np.mean(r,0).round(4)
d=decoder(D+"taesd_decoder.safetensors"); orig=copy.deepcopy(d); d=d.to(memory_format=CL); ema=copy.deepcopy(d); base=avaliar(orig); print("original L1/perceptual",base,flush=True)
opt=torch.optim.AdamW(d.parameters(),lr=2e-4,betas=(.9,.99),weight_decay=0); t0=time.time(); k=0; B=12; pr=t0+120
while (f:=(time.time()-t0)/60/MIN)<1:
    a,b=lote(tr[torch.randint(len(tr),(B,))]); l1,per=perda(d(a),b); (l1+.35*per).backward()
    nn.utils.clip_grad_norm_(d.parameters(),1.); 
    for g in opt.param_groups: g["lr"]=3e-4*min(1,(k+1)/50)*(.05+.95*(1-f))
    opt.step(); opt.zero_grad(set_to_none=True); k+=1
    with torch.no_grad(): torch._foreach_lerp_(list(ema.parameters()),list(d.parameters()),1-min(.995,(k+1)/(k+10)))
    if time.time()>pr: print(f"{k} passos {k*B/(time.time()-t0):.0f} img/s {(time.time()-t0)/60:.1f}min",avaliar(ema),flush=True); pr=time.time()+180
r=avaliar(ema); print("final",r)
with torch.inference_mode(): a,b=lote(val[:12]); g=torch.cat([torch.cat(list(q),2) for q in (b,orig(a).clamp(0,1),ema(a).clamp(0,1))],1)
Image.fromarray((g.permute(1,2,0)*255).byte().numpy()).save("/opt/tm/dec.png"); save_file({a:b.contiguous() for a,b in ema.state_dict().items()},D+"decoder_teamima.safetensors"); print("ok")
