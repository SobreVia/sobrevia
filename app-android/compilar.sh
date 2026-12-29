#!/bin/bash
# Testa e compila. Caminhos desta maquina ficam em ambiente.local (fora do Git).
cd "$(dirname "$0")" || exit 1
[ -f ambiente.local ] && . ./ambiente.local
extra=()
[ -n "$SAIDA_LOCAL" ] && extra=("-PsaidaLocal=$SAIDA_LOCAL" --project-cache-dir "$SAIDA_LOCAL/cache")
exec "${GRADLE:-gradle}" --console=plain --parallel "${extra[@]}" "${@:-testDebugUnitTest}" assembleDebug
