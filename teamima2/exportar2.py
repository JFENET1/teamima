"""Exporta a base SDXS + tradutor para ONNX (fp32) e compacta para int8."""
import torch,sys,warnings; warnings.filterwarnings("ignore"); torch.set_num_threads(2)
from diffusers import UNet2DConditionModel,AutoencoderTiny,EulerDiscreteScheduler
from transformers import CLIPTextModel,MarianMTModel
sc=EulerDiscreteScheduler.from_pretrained("sdxs",subfolder="scheduler"); sc.set_timesteps(1); s0=float(sc.sigmas[0]); T=float(sc.timesteps[0]); I=float(sc.init_noise_sigma); print("sigma",s0,"t",T,"init",I)
class Pintor(torch.nn.Module):
    def __init__(s): super().__init__(); s.u=UNet2DConditionModel.from_pretrained("sdxs",subfolder="unet"); s.v=AutoencoderTiny.from_pretrained("sdxs",subfolder="vae"); s.u.set_attn_processor(__import__("diffusers").models.attention_processor.AttnProcessor2_0())
    def forward(s,z,emb):
        x=z*I; e=s.u(x/(s0**2+1)**.5,torch.tensor([T]),encoder_hidden_states=emb,return_dict=False)[0]
        return (s.v.decode(x-s0*e,return_dict=False)[0]/2+.5).clamp(0,1)
class Texto(torch.nn.Module):
    def __init__(s): super().__init__(); s.t=CLIPTextModel.from_pretrained("sdxs",subfolder="text_encoder",attn_implementation="eager",dtype=torch.float32)
    def forward(s,ids): return s.t(ids)[0]
mt=MarianMTModel.from_pretrained("mt",attn_implementation="eager",dtype=torch.float32).eval()
class Enc(torch.nn.Module):
    def __init__(s): super().__init__(); s.e=mt.model.encoder
    def forward(s,ids): return s.e(ids,attention_mask=torch.ones_like(ids))[0]
class Dec(torch.nn.Module):
    def __init__(s): super().__init__(); s.d=mt.model.decoder; s.h=mt.lm_head; s.b=mt.final_logits_bias
    def forward(s,ids,mem): return (s.h(s.d(input_ids=ids,encoder_hidden_states=mem,use_cache=False)[0][:,-1])+s.b)
O=dict(opset_version=17,dynamo=False)
q=sys.argv[1]
with torch.inference_mode():
    if q=="p": torch.onnx.export(Pintor().eval(),(torch.randn(1,4,64,64),torch.randn(1,77,768)),"ox/pintor.onnx",input_names=["z","emb"],output_names=["img"],**O)
    if q=="t": torch.onnx.export(Texto().eval(),(torch.randint(0,49000,(1,77)),),"ox/texto.onnx",input_names=["ids"],output_names=["emb"],**O)
    if q=="m":
        i=torch.randint(5,900,(1,7)); torch.onnx.export(Enc().eval(),(i,),"ox/mtenc.onnx",input_names=["ids"],output_names=["mem"],dynamic_axes=dict(ids={1:"n"},mem={1:"n"}),**O)
        torch.onnx.export(Dec().eval(),(i[:,:5],torch.randn(1,7,512)),"ox/mtdec.onnx",input_names=["ids","mem"],output_names=["log"],dynamic_axes=dict(ids={1:"k"},mem={1:"n"}),**O)
