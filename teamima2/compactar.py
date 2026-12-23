"""Pesos em int8 por canal (cálculo em fp32): 4x menor quase sem perder qualidade. quant.py ENTRADA SAIDA"""
import onnx,numpy as np,sys
from onnx import numpy_helper as h,helper as H
m=onnx.load(sys.argv[1]); g=m.graph; I={i.name:i for i in g.initializer}
for n in list(g.node):                      # Constant -> initializer
    if n.op_type=="Constant" and n.attribute[0].name=="value":
        t=n.attribute[0].t
        if len(t.raw_data)>4096: t2=onnx.TensorProto(); t2.CopyFrom(t); t2.name=n.output[0]; g.initializer.append(t2); I[t2.name]=t2; g.node.remove(n)
uso={}
for n in g.node:
    for k,i in enumerate(n.input): uso.setdefault(i,[]).append((n.op_type,k))
novos=[]
for i in list(g.initializer):
    if i.data_type not in(1,10) or len(i.dims)<2: continue
    w=h.to_array(i).astype("f4")
    if w.size<4096: continue
    ops={o for o,_ in uso.get(i.name,[])}; ax=0 if ops&{"Conv","Gather"} else w.ndim-1
    r=tuple(k for k in range(w.ndim) if k!=ax); s=np.maximum(np.abs(w).max(r),1e-12)/127; sh=[1]*w.ndim; sh[ax]=-1
    q=np.clip(np.rint(w/s.reshape(sh)),-127,127).astype("i1"); nm=i.name; g.initializer.remove(i)
    g.initializer.extend([h.from_array(q,nm+"_q"),h.from_array(s.astype("f4"),nm+"_s"),h.from_array(np.zeros(len(s),"i1"),nm+"_z")])
    novos.append(H.make_node("DequantizeLinear",[nm+"_q",nm+"_s",nm+"_z"],[nm],axis=ax))
for n in reversed(novos): g.node.insert(0,n)
onnx.save(m,sys.argv[2]); print(sys.argv[2],len(novos),"pesos compactados")
