# Teamima

IA que gera imagens (128×128) a partir de texto em português: difusão (flow matching) com 13 milhões de parâmetros, treinada do zero em CPU. Roda no celular, sem servidor.

**Sabe fazer:** gato, cachorro, leão, tigre, raposa, leopardo, lobo, flor, montanha, praia, floresta, lago, neve, deserto, campo e cachoeira, com cores ou clima (`gato preto`, `praia ao pôr do sol`).

- `./teamima "gato laranja"`: gera no terminal (Python com numpy, pillow e onnxruntime; ajuste o caminho do Python no arquivo).
- `app/`: aplicativo Android (10+). A assinatura usa `teamima.keystore`, que não está aqui.
- `modelo/`: o que o app baixa. Ele lê `modelo.json` e troca de modelo quando `versao` aumenta.
- `treino/`: `acelerar.py`, `preparar.py`, `treinar.py MINUTOS`, `exportar.py`, `publicar.py VERSAO`. Os caminhos são de `/opt/tm`.

## Créditos
Treinada com fotos de AFHQ (CC BY-NC 4.0, **uso não comercial**), Oxford Flowers 102 e LHQ, rotuladas com o CLIP da OpenAI. O autoencoder é o [TAESD](https://github.com/madebyollin/taesd) (MIT), que veio pronto.
