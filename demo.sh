#!/bin/zsh
# Recorrido simulado para filmar o mostrar (un minuto y medio; termina bloqueada). La tablet tiene que estar desbloqueada y por cable.
# «./demo.sh preparar» la deja quieta en «¿Quién maneja?» y «./demo.sh seguir» larga el resto.
# Crea de verdad el evento «El auto está estacionado acá» en el calendario de la tablet.
cd "${0:A:h}"
ADB=herramientas/platform-tools/adb
$ADB shell sh -s -- "${1:-todo}" <<'TABLET'
LAT=-34.602049; LON=-58.381486; RUMBO=358
andar() { for v in "$@"; do am broadcast -n ar.corsa.modoauto/.Simulacro --es lat $LAT --es lon $LON --ei rumbo $RUMBO --ei kmh $v >/dev/null; sleep 0.6; done; }
# «input tap» tarda un segundo por toque: los tres seguidos van juntos en un guion de monkey.
# monkey pone la tablet vertical al terminar: se lo corta antes, mientras espera.
tres() {
    { echo "type= raw events"; echo "count= 1"; echo "speed= 1.0"; echo "start data >>"
      for i in 1 2 3; do
          for accion in 0 1; do echo "DispatchPointer(0,0,$accion,$1,$2,1.0,1.0,0,1.0,1.0,0,0)"; echo "UserWait(70)"; done
      done; echo "UserWait(60000)"; } >/data/local/tmp/toques
    desde=$(date "+%m-%d %H:%M:%S.000")
    monkey -f /data/local/tmp/toques 1 >/dev/null 2>&1 &
    n=0; while [ "$(logcat -d -T "$desde" | grep -c 'ViewPostIme pointer 1')" -lt 3 ] && [ $n -lt 12 ]; do sleep 0.5; n=$((n+1)); done
    kill -9 $!; wait $! 2>/dev/null; rm /data/local/tmp/toques; sleep 1
}

if dumpsys window | grep -q isKeyguardShowing=true; then echo "Está bloqueada: desbloqueala y volvé a probar"; exit 1; fi
if [ "$1" != seguir ]; then
    am force-stop com.waze; am force-stop ar.corsa.modoauto
    am start -n ar.corsa.modoauto/.Inicio >/dev/null 2>&1; sleep 4
    echo "Lista en «¿Quién maneja?»"
    [ "$1" = preparar ] && exit
    sleep 8
fi

echo "1. Maneja el primero";                  input tap 340 550; sleep 5
echo "2. Waze";                         input tap 220 550; sleep 7
echo "3. Acelera";                      andar 0 8 16 24 31 38 44 49 53 57 59
echo "4. Se pasa del límite";           andar 63 67 71 74 74 74
echo "5. Baja la velocidad";            andar 68 61 54 48 45 45
echo "6. Tres toques: cerrar";          tres 262 110; input tap 893 400; sleep 2
echo "7. Tres toques: volver a mostrar"; tres 1120 300; input tap 893 400; sleep 2
echo "8. Vuelve al inicio";             input tap 640 40; sleep 3
echo "9. Al destino frecuente";                  input tap 840 188; sleep 13
echo "10. Estacionar";                  andar 20 8 0; input tap 1010 40; sleep 4
echo "11. Sí: manda el lugar, cierra todo y bloquea"; input tap 925 400; sleep 10
echo "Fin: ya podés cortar"; sleep 3
am force-stop com.waze; am force-stop ar.corsa.modoauto
TABLET
