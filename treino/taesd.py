"""TAESD (madebyollin, licença MIT): autoencoder pronto, foto <-> latente 8x menor."""
import torch, torch.nn as nn
from safetensors.torch import load_file
C = lambda a, b, **k: nn.Conv2d(a, b, 3, padding=1, **k)
class Block(nn.Module):
    def __init__(s, n=64):
        super().__init__(); s.conv = nn.Sequential(C(n,n), nn.ReLU(), C(n,n), nn.ReLU(), C(n,n)); s.act = nn.ReLU()
    def forward(s, x): return s.act(s.conv(x) + x)
class Clamp(nn.Module):
    def forward(s, x): return torch.tanh(x / 3) * 3
def encoder(path):
    d = lambda: C(64, 64, stride=2, bias=False)
    m = nn.Sequential(C(3,64), Block(), d(), Block(), Block(), Block(), d(), Block(), Block(), Block(),
                      d(), Block(), Block(), Block(), C(64,4))
    m.load_state_dict(load_file(path)); return m.eval()
def decoder(path):
    u = lambda: [nn.Upsample(scale_factor=2), C(64, 64, bias=False)]
    m = nn.Sequential(Clamp(), C(4,64), nn.ReLU(), Block(), Block(), Block(), *u(), Block(), Block(), Block(), *u(),
                      Block(), Block(), Block(), *u(), Block(), C(64,3))
    m.load_state_dict(load_file(path)); return m.eval()
