#!/bin/zsh
# Recorrido simulado para filmar o mostrar (un minuto; termina bloqueada). La tablet tiene que estar desbloqueada y por cable.
# «./demo.sh preparar» la deja quieta en «¿Quién maneja?» y «./demo.sh seguir» larga el resto.
# Crea de verdad el evento «El auto está estacionado acá» en el calendario de la tablet.
cd "${0:A:h}"
ADB=herramientas/platform-tools/adb
$ADB shell sh -s -- "${1:-todo}" <<'TABLET'
ACCESIBILIDAD=$(settings get secure enabled_accessibility_services)
detener() { # Al detenerla, Android le saca el permiso de Accesibilidad: se deja como estaba.
    am force-stop com.waze; am force-stop ar.corsa.modoauto
    [ "$ACCESIBILIDAD" = null ] || settings put secure enabled_accessibility_services "$ACCESIBILIDAD"
}
LAT=-34.602049; LON=-58.381486; RUMBO=358
andar() { for v in "$@"; do am broadcast -n ar.corsa.modoauto/.Simulacro --es lat $LAT --es lon $LON --ei rumbo $RUMBO --ei kmh $v >/dev/null; sleep 0.6; done; }
if dumpsys window | grep -q isKeyguardShowing=true; then echo "Está bloqueada: desbloqueala y volvé a probar"; exit 1; fi
if [ "$1" != seguir ]; then
    detener
    am start -n ar.corsa.modoauto/.Inicio >/dev/null 2>&1; sleep 4
    echo "Lista en «¿Quién maneja?»"
    [ "$1" = preparar ] && exit
    sleep 8
fi

echo "1. Sigue la última cuenta: se abre Waze"; input keyevent KEYCODE_BACK; sleep 8
echo "2. Acelera";                      andar 0 8 16 24 31 38 44 49 53 57 59
echo "3. Se pasa del límite";           andar 63 67 71 74 74 74
echo "4. Baja la velocidad";            andar 68 61 54 48 45 45
echo "5. Spotify";                      input tap 100 500; sleep 4
echo "6. Maps";                         input tap 100 407; sleep 4
echo "7. Vuelve a Waze";                input tap 100 330; sleep 4
echo "8. Estacionar";                   andar 20 8 0; input tap 100 616; sleep 4
echo "9. Sí: manda el lugar, cierra todo y bloquea"; input tap 1018 408; sleep 10
echo "Fin: ya podés cortar"; sleep 3
detener
TABLET
