"""Exporta encoder e CLIP para ONNX (rodar uma vez antes de preparar.py)."""
import sys,time,torch,numpy as np,onnxruntime as ort,warnings; warnings.filterwarnings("ignore"); sys.path.insert(0,sys.path[0])
from taesd import encoder
from transformers import CLIPModel
D="/opt/tm/data/"; e=encoder(D+"taesd_encoder.safetensors")
c=CLIPModel.from_pretrained("openai/clip-vit-base-patch32",attn_implementation="eager").eval()
class V(torch.nn.Module):
    def __init__(s): super().__init__(); s.c=c
    def forward(s,x): return s.c.visual_projection(s.c.vision_model(pixel_values=x).pooler_output)
dyn=dict(dynamo=False,opset_version=17,input_names=["x"],output_names=["y"],dynamic_axes={"x":{0:"b"},"y":{0:"b"}})
torch.onnx.export(e,(torch.rand(2,3,128,128),),D+"enc.onnx",**dyn); torch.onnx.export(V().eval(),(torch.rand(2,3,224,224),),D+"clip.onnx",**dyn)
