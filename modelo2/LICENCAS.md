# De onde vem a Teamima 2

A Teamima 2 **não foi treinada do zero por este projeto**. Ela é uma adaptação (convertida para ONNX e compactada para int8) de modelos abertos:

- **Gerador e leitor de texto:** [SDXS-512-DreamShaper](https://huggingface.co/IDKiro/sdxs-512-dreamshaper) (Song, Sun e Yin, 2024, arXiv 2403.16627), licença `openrail++`. Ele foi criado a partir do DreamShaper 8 (Lykon) e do Stable Diffusion 1.5, licença `creativeml-openrail-m`.
- **Decodificador:** [TAESD](https://huggingface.co/madebyollin/taesd) (Ollin Boer Bohan), licença MIT.
- **Tradutor português → inglês:** [opus-mt-ROMANCE-en](https://huggingface.co/Helsinki-NLP/opus-mt-ROMANCE-en) (Helsinki-NLP), licença Apache 2.0.

As licenças OpenRAIL têm **restrições de uso que continuam valendo** para quem usar ou redistribuir estes arquivos. O texto da OpenRAIL++-M está em `OPENRAIL++-M.md`.
