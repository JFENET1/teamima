"""Separa pesos (.bin, lidos direto do disco = menos memória) do desenho da rede (.onnx) e grava os vocabulários."""
import onnx,os,json,sentencepiece as sp,shutil
for f in ("texto","mtenc","mtdec","pintor"):
    for x in (f"fim/{f}.onnx",f"fim/{f}.bin"):
        if os.path.exists(x): os.remove(x)
    m=onnx.load(f"q8/{f}.onnx"); onnx.save(m,f"fim/{f}.onnx",save_as_external_data=True,location=f"{f}.bin",size_threshold=1024)
v=json.load(open("mt/vocab.json")); s=sp.SentencePieceProcessor(model_file="mt/source.spm")
with open("fim/mt.txt","w") as o:
    for i in range(s.get_piece_size()):
        p=s.id_to_piece(i)
        if not s.is_control(i) and not s.is_unknown(i) and p in v: o.write(f"S\t{p}\t{s.get_score(i):.5f}\t{v[p]}\n")
        elif not s.is_control(i) and not s.is_unknown(i): o.write(f"S\t{p}\t{s.get_score(i):.5f}\t{v['<unk>']}\n")
    for p,i in sorted(v.items(),key=lambda a:a[1]): o.write(f"T\t{p}\t{i}\n") if "\t" not in p and "\n" not in p else print("pulei",repr(p))
shutil.copy("sdxs/tokenizer/merges.txt","fim/merges.txt"); print("unk",v["<unk>"])
