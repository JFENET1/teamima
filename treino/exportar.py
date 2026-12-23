"""Checkpoint -> ONNX (usado igual no shell e no APK). Confere se o ONNX bate com o PyTorch."""
import torch, numpy as np, onnxruntime as ort, os, warnings; warnings.filterwarnings("ignore")
from modelo import *; from taesd import decoder
c=torch.load("/opt/tm/ck.pt"); m=Teamima().eval(); m.load_state_dict(c["ema"])
class Dec(nn.Module):
    def __init__(s):
        super().__init__(); s.d=decoder("/opt/tm/data/"+("decoder_teamima" if os.path.exists("/opt/tm/data/decoder_teamima.safetensors") else "taesd_decoder")+".safetensors"); s.register_buffer("mu",c["mu"]); s.register_buffer("sd",c["sd"])
    def forward(s,z): return s.d(z*s.sd+s.mu).clamp(0,1)
O=os.path.join(os.path.dirname(os.path.abspath(__file__)),"../app/src/main/assets/")
x=torch.randn(2,4,16,16); t=torch.tensor([.7,.3]); s=torch.tensor([1,0]); a=torch.tensor([4,0]); d=Dec().eval()
kw=dict(dynamo=False,opset_version=17)
torch.onnx.export(m,(x,t,s,a),O+"teamima.onnx",input_names=["x","t","suj","atr"],output_names=["v"],**kw)
torch.onnx.export(d,(x[:1],),O+"decoder.onnx",input_names=["z"],output_names=["img"],**kw)
import onnx
from onnx import numpy_helper as nh, helper as he, TensorProto as TP
g=onnx.load(O+"teamima.onnx"); novos=[]
for i in g.graph.initializer:
    if i.data_type==TP.FLOAT and np.prod(i.dims)>1000:
        n=i.name; i.CopyFrom(nh.from_array(nh.to_array(i).astype("f2"),n+"_h")); novos.append(he.make_node("Cast",[n+"_h"],[n],to=TP.FLOAT))
for k,n in enumerate(novos): g.graph.node.insert(k,n)
onnx.checker.check_model(g); onnx.save(g,O+"teamima.onnx")
with torch.no_grad():
    e1=np.abs(ort.InferenceSession(O+"teamima.onnx").run(None,dict(x=x.numpy(),t=t.numpy(),suj=s.numpy(),atr=a.numpy()))[0]-m(x,t,s,a).numpy()).max()
    e2=np.abs(ort.InferenceSession(O+"decoder.onnx").run(None,dict(z=x[:1].numpy()))[0]-d(x[:1]).numpy()).max()
print("passos de treino",c["st"],"diferenca ONNX x PyTorch",e1,e2); assert max(e1,e2)<1e-2
