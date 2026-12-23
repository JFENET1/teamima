#!/bin/bash
# Mantém o servidor e o Tailscale de pé. Rode de novo sempre que a máquina voltar.
cd "$(dirname "$0")"; PY=${TEAMIMA_PY:-/opt/tm/venv/bin/python}
while :; do
  bash /opt/tm/ts/sobe.sh
  curl -s -m 20 -o /dev/null http://127.0.0.1:8088/api/saude || { pgrep -f "site/servidor.py 8088" >/dev/null || HF_HUB_OFFLINE=1 setsid nohup "$PY" "$PWD/../site/servidor.py" 8088 >> /opt/tm/site.log 2>&1 < /dev/null & sleep 25; }
  sleep 15
done
