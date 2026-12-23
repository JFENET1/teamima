"""python treinar.py MINUTOS [MINUTOS_TOTAIS]  -> continua do checkpoint se existir."""
import sys,time,os,math,copy,torch,numpy as np
from PIL import Image
from modelo import *; from vocab import *; from taesd import decoder
D="/opt/tm/data/"; CK="/opt/tm/ck.pt"; MIN=float(sys.argv[1]); TOTAL=float(sys.argv[2]) if len(sys.argv)>2 else MIN
torch.manual_seed(int(time.time()))
d=torch.load(D+"lat.pt"); mu=d["z"].float().mean((0,2,3),keepdim=True); sd=d["z"].float().std((0,2,3),keepdim=True)
Z=torch.stack([d["z"],torch.load(D+"latf.pt") if os.path.exists(D+"latf.pt") else d["z"]]).float(); Z=(Z-mu)/sd; S_,A_=d["s"],d["a"]; N=len(S_)
w=(1/torch.bincount(S_,minlength=len(SUJ)).clamp(min=1).float()).sqrt()[S_]   # equilibra um pouco as classes raras
m=Teamima().to(memory_format=torch.channels_last); ema=copy.deepcopy(m).eval(); print("parametros",sum(p.numel() for p in m.parameters())/1e6,"M")
opt=torch.optim.AdamW(m.parameters(),lr=6e-4,betas=(.9,.99),weight_decay=.01); st=0; gasto=0.; LR=6e-4
if os.path.exists(CK):
    c=torch.load(CK); m.load_state_dict(c["m"]); ema.load_state_dict(c["ema"]); opt.load_state_dict(c["opt"]); st=c["st"]; gasto=c["gasto"]
    if gasto>=c.get("total",120)-1: gasto=0.; LR=3e-4; print("novo ciclo a partir do passo",st)   # ciclo anterior terminou
    else: LR=c.get("LR",LR)
F_=D+"decoder_teamima.safetensors"; dec=decoder(F_ if os.path.exists(F_) else D+"taesd_decoder.safetensors")
PED=[("gato","laranja"),("gato","preto"),("cachorro","marrom"),("leao","vazio"),("tigre","vazio"),("raposa","vazio"),("flor","vermelho"),("flor","amarelo"),
     ("montanha","dia"),("praia","pordosol"),("floresta","nublado"),("neve","vazio")]
def salvar():
    with torch.inference_mode():
        g=torch.Generator().manual_seed(1); z=torch.randn(36,4,16,16,generator=g)
        s=torch.tensor([S[a] for a,_ in PED]*3); a=torch.tensor([A[b] for _,b in PED]*3)
        x=dec(amostrar(ema,z,s,a)*sd+mu).clamp(0,1).permute(0,2,3,1).reshape(3,12,128,128,3).permute(0,2,1,3,4).reshape(384,1536,3)
    Image.fromarray((x*255).byte().numpy()).save("/opt/tm/amostra.png")
    torch.save(dict(m=m.state_dict(),ema=ema.state_dict(),opt=opt.state_dict(),st=st,gasto=gasto+(time.time()-t0)/60,mu=mu,sd=sd,total=TOTAL,LR=LR),CK+".tmp"); os.replace(CK+".tmp",CK)
t0=time.time(); B=96; ac=0; k=0; prox=t0+300
while (time.time()-t0)/60<MIN:
    ix=torch.multinomial(w,B,replacement=True); x=Z[torch.randint(0,2,(B,)),ix]; s=S_[ix].clone(); a=A_[ix].clone()
    a[torch.rand(B)<.15]=0; q=torch.rand(B)<.1; s[q]=0; a[q]=0
    t=torch.sigmoid(torch.randn(B)); n=torch.randn_like(x); tt=t[:,None,None,None]
    loss=F.mse_loss(m(((1-tt)*x+tt*n).contiguous(memory_format=torch.channels_last),t,s,a),n-x)
    opt.zero_grad(set_to_none=True); loss.backward(); torch.nn.utils.clip_grad_norm_(m.parameters(),1.)
    fr=min(1,(gasto+(time.time()-t0)/60)/TOTAL); lr=LR*min(1,(st+1)/500)*(.05+.95*.5*(1+math.cos(math.pi*fr)))
    for g in opt.param_groups: g["lr"]=lr
    opt.step(); st+=1; k+=1; ac+=loss.item(); e=min(.9995,(st+1)/(st+10))
    with torch.no_grad(): torch._foreach_lerp_(list(ema.parameters()),list(m.parameters()),1-e)
    if k%100==0: print(f"passo {st} perda {ac/100:.4f} lr {lr:.1e} {k*B/(time.time()-t0):.0f} img/s {(time.time()-t0)/60:.1f}min",flush=True); ac=0
    if time.time()>prox: salvar(); prox=time.time()+300
salvar(); print("ok",st)
