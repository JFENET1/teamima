"""Codifica as fotos espelhadas (espelhar o latente direto estraga a imagem)."""
import numpy as np,torch,onnxruntime as ort
D="/opt/tm/data/"; x=np.load(D+"x128.npy",mmap_mode="r"); e=ort.InferenceSession(D+"enc.onnx"); r=[]
for i in range(0,len(x),64): r.append(torch.from_numpy(e.run(None,{"x":np.ascontiguousarray(np.array(x[i:i+64])[:,:,::-1].transpose(0,3,1,2)).astype("f4")/255})[0]).half())
torch.save(torch.cat(r),D+"latf.pt"); print("espelhadas",sum(map(len,r)))
