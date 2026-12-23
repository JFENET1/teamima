"""Teamima: U-Net de difusão (flow matching) em latentes 4x16x16, pesos iniciados do zero."""
import math, torch, torch.nn as nn, torch.nn.functional as F
from vocab import SUJ, ATR
class Res(nn.Module):
    def __init__(s, i, o, e):
        super().__init__()
        s.n1=nn.GroupNorm(16,i); s.c1=nn.Conv2d(i,o,3,padding=1); s.n2=nn.GroupNorm(16,o); s.c2=nn.Conv2d(o,o,3,padding=1)
        s.e=nn.Linear(e,2*o); s.k=nn.Conv2d(i,o,1) if i!=o else nn.Identity()
        nn.init.zeros_(s.c2.weight); nn.init.zeros_(s.c2.bias)
    def forward(s,x,e):
        h=s.c1(F.silu(s.n1(x))); a,b=s.e(e)[:,:,None,None].chunk(2,1)
        return s.k(x)+s.c2(F.silu(s.n2(h)*(1+a)+b))
class Att(nn.Module):
    def __init__(s,c,h=4):
        super().__init__(); s.h=h; s.n=nn.GroupNorm(16,c); s.q=nn.Conv2d(c,3*c,1); s.o=nn.Conv2d(c,c,1)
        nn.init.zeros_(s.o.weight); nn.init.zeros_(s.o.bias)
    def forward(s,x):
        B,C,H,W=x.shape; q,k,v=s.q(s.n(x)).reshape(B,3,s.h,C//s.h,H*W).transpose(3,4).unbind(1)
        return x+s.o(F.scaled_dot_product_attention(q,k,v).transpose(2,3).reshape(B,C,H,W))
class Teamima(nn.Module):
    def __init__(s,ch=(96,192,288),e=384):
        super().__init__(); a,b,c=ch
        s.t=nn.Sequential(nn.Linear(128,e),nn.SiLU(),nn.Linear(e,e)); s.es=nn.Embedding(len(SUJ),e); s.ea=nn.Embedding(len(ATR),e)
        s.i=nn.Conv2d(4,a,3,padding=1); s.pos=nn.Parameter(torch.zeros(1,a,16,16))
        s.d1=Res(a,a,e); s.d2=Res(a,a,e); s.w1=nn.Conv2d(a,b,3,2,1)
        s.d3=Res(b,b,e); s.a3=Att(b); s.d4=Res(b,b,e); s.a4=Att(b); s.w2=nn.Conv2d(b,c,3,2,1)
        s.m1=Res(c,c,e); s.ma=Att(c); s.m2=Res(c,c,e); s.mb=Att(c); s.m3=Res(c,c,e)
        s.u1=nn.Conv2d(c,b,3,padding=1); s.r1=Res(2*b,b,e); s.b1=Att(b); s.r2=Res(2*b,b,e); s.b2=Att(b)
        s.u2=nn.Conv2d(b,a,3,padding=1); s.r3=Res(2*a,a,e); s.r4=Res(2*a,a,e)
        s.n=nn.GroupNorm(16,a); s.o=nn.Conv2d(a,4,3,padding=1); nn.init.zeros_(s.o.weight); nn.init.zeros_(s.o.bias)
        s.register_buffer("f",torch.exp(torch.linspace(0,math.log(1000),64)))
    def forward(s,x,t,suj,atr):
        p=t[:,None]*s.f[None]*math.pi/2
        e=F.silu(s.t(torch.cat([p.sin(),p.cos()],1))+s.es(suj)+s.ea(atr))
        x=s.i(x)+s.pos; h1=s.d1(x,e); h2=s.d2(h1,e)
        h3=s.a3(s.d3(s.w1(h2),e)); h4=s.a4(s.d4(h3,e))
        m=s.m3(s.mb(s.m2(s.ma(s.m1(s.w2(h4),e)),e)),e)
        x=s.u1(F.interpolate(m,scale_factor=2.0,mode="nearest"))
        x=s.b1(s.r1(torch.cat([x,h4],1),e)); x=s.b2(s.r2(torch.cat([x,h3],1),e))
        x=s.u2(F.interpolate(x,scale_factor=2.0,mode="nearest"))
        x=s.r4(torch.cat([s.r3(torch.cat([x,h2],1),e),h1],1),e)
        return s.o(F.silu(s.n(x)))
def amostrar(m,z,suj,atr,passos=20,cfg=3.0):
    """Euler de t=1 (ruído) a t=0 (imagem), com classifier-free guidance."""
    n0=torch.zeros_like(suj); ts=torch.linspace(1,0,passos+1)
    for a,b in zip(ts[:-1],ts[1:]):
        t=torch.full((len(z),),float(a)); c=m(z,t,suj,atr); u=m(z,t,n0,n0); z=z+(b-a)*(u+cfg*(c-u))
    return z
