#!/bin/bash
# Publica um modelo novo a cada INTERVALO segundos (padrão 300) enquanto o treino roda, e o final quando ele termina.
cd "$(dirname "$0")/.."; PY=/opt/tm/venv/bin/python; ult=0
publicar(){
  c=$(stat -c %Y /opt/tm/ck.pt); [ "$c" = "$ult" ] && { echo "$(date +%T) sem modelo novo"; return; }
  v=$(( $(grep -oP '"versao": \K\d+' modelo/modelo.json) + 1 ))
  r=$($PY treino/exportar.py 2>&1 | tail -1); case "$r" in "passos de treino"*) ;; *) echo "exportar falhou: $r"; return;; esac
  $PY treino/publicar.py $v >/dev/null && git add -A modelo app/src/main/assets treino && git commit -qm "Modelo $v (${r%% diferenca*})

Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_0175cQDd7GAhsuLJSmsnfn2D"
  for i in 2 4 8 16 0; do git push -q origin main 2>/tmp/push.err && { ult=$c; echo "$(date +%T) publicado modelo $v: $r"; return; }; sleep $i; done; echo "push falhou: $(tail -1 /tmp/push.err)"
}
while :; do
  fim=0; grep -q "^ok" /opt/tm/treino.log && fim=1
  t=$(date +%s); publicar; [ $fim = 1 ] && { echo "FINAL publicado"; exit; }
  while [ $(( $(date +%s) - t )) -lt "${INTERVALO:-300}" ] && ! grep -q "^ok" /opt/tm/treino.log; do sleep 3; done
done
