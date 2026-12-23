# Teamima

## Teamima 2: gera qualquer coisa

`./teamima "um gato usando roupa de astronauta na lua"` cria imagens de 512×512 a partir de pedidos livres em português. O app 2.0 baixa essa versão (cerca de 560 MB) uma vez e depois roda sem internet.

Ela usa uma **base aberta pronta**, não treinada por este projeto. As origens e licenças estão em [`modelo2/LICENCAS.md`](modelo2/LICENCAS.md). Um filtro de palavras recusa pedidos de conteúdo sexual; ele pode falhar.

## Site e servidor

`site/servidor.py` é o servidor (fila única, limites por pessoa, filtro de texto e de imagem com o modelo [Falconsai/nsfw_image_detection](https://huggingface.co/Falconsai/nsfw_image_detection), Apache 2.0) e `site/web/` é a página. `site/ligar.sh` mantém tudo de pé, e o Tailscale Funnel publica. O app 3.0 lê o endereço em `servidor.json`. Fonte da página: Gabarito (licença OFL).

## Teamima 1: treinada do zero

Tudo abaixo é sobre a versão treinada do zero aqui. No shell: `./teamima --antiga "gato laranja"`.

IA que gera imagens (128×128) a partir de texto em português: difusão (flow matching) com 13 milhões de parâmetros, treinada do zero em CPU. Roda no celular, sem servidor.

**Sabe fazer:** gato, cachorro, leão, tigre, raposa, leopardo, lobo, flor, montanha, praia, floresta, lago, neve, deserto, campo e cachoeira, com cores ou clima (`gato preto`, `praia ao pôr do sol`).

- `./teamima --antiga "gato laranja"`: gera no terminal (Python com numpy, pillow e onnxruntime; ajuste o caminho do Python no arquivo).
- `app/`: aplicativo Android (10+). A assinatura usa `teamima.keystore`, que não está aqui.
- `modelo/`: o que o app baixa. Ele lê `modelo.json` e troca de modelo quando `versao` aumenta.
- `treino/`: `acelerar.py`, `preparar.py`, `treinar.py MINUTOS`, `exportar.py`, `publicar.py VERSAO`. Os caminhos são de `/opt/tm`.

## Créditos
Treinada com fotos de AFHQ (CC BY-NC 4.0, **uso não comercial**), Oxford Flowers 102 e LHQ, rotuladas com o CLIP da OpenAI. O autoencoder é o [TAESD](https://github.com/madebyollin/taesd) (MIT), que veio pronto.
