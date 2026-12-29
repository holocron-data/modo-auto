#!/bin/zsh
# Uso: ./apps-tablet.sh quitar | devolver   (con la tablet conectada)
# "quitar" desinstala las de apps-quitadas.txt; "devolver" las reinstala desde la copia de fábrica de la tablet.
set -euo pipefail
cd "${0:A:h}"
case "${1:-}" in
  quitar) antes="pm uninstall --user 0" ;;
  devolver) antes="cmd package install-existing --user 0" ;;
  *) echo "Uso: $0 quitar|devolver"; exit 1 ;;
esac
{ while read -r app; do
    echo "echo -n '$app: '; $antes $app"
    [[ $1 == devolver ]] && echo "pm enable $app"
    true
  done < apps-quitadas.txt; } | herramientas/platform-tools/adb shell
