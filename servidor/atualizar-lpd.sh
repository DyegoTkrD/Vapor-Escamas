#!/usr/bin/env bash
# Compila o mod e troca os jars do mod e do GeckoLib no servidor de Minecraft da LPD, depois reinicia
# o container (PLAN-0013). Roda na máquina do Dyego; precisa do alias SSH "LPD". Outro host: HOST=... ./servidor/atualizar-lpd.sh
set -euo pipefail
cd "$(dirname "$0")/.."

HOST="${HOST:-LPD}"
DESTINO=/opt/vapor-escama-mc

prop() { sed -n "s/^$1=//p" gradle.properties; }
MOD_ID="$(prop mod_id)"
MOD="$MOD_ID-$(prop mod_version).jar"
GECKO="geckolib-neoforge-$(prop minecraft_version)-$(prop geckolib_version).jar"

JAVA_HOME="${JAVA_HOME:-$(brew --prefix openjdk@21)}"
export JAVA_HOME
./gradlew build modsServidor

for f in "$MOD" "$GECKO"; do
    [[ -f "build/mods-servidor/$f" ]] || { echo "falta build/mods-servidor/$f (versão no gradle.properties?)" >&2; exit 1; }
done

scp "build/mods-servidor/$MOD" "build/mods-servidor/$GECKO" "$HOST:$DESTINO/mods/"
# Tira as versões antigas: dois jars do mesmo mod derrubam o servidor na carga.
ssh "$HOST" "cd $DESTINO && find mods -maxdepth 1 \\( \\( -name '$MOD_ID-*.jar' ! -name '$MOD' \\) -o \\( -name 'geckolib-*.jar' ! -name '$GECKO' \\) \\) -print -delete && docker compose restart"
echo "Servidor reiniciado com $MOD e $GECKO. Log: ssh $HOST docker logs -f --tail 50 vapor-escama-mc"
