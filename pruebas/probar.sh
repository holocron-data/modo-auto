#!/bin/zsh
# Prueba en la Mac, sin tablet, la lógica del cabeceo, la de saber si el conductor sigue sentado y la de los usuarios.
set -euo pipefail
cd "${0:A:h}/.."
J=herramientas/jdk/Contents/Home/bin; D=$(mktemp -d); trap 'rm -rf $D' EXIT
$J/javac -encoding UTF-8 -Xlint:all -d $D src/ar/corsa/modoauto/{Cabeceo,Asiento,Exceso,Usuarios}.java pruebas/*.java
$J/java -cp $D ar.corsa.modoauto.CabeceoPrueba
$J/java -cp $D ar.corsa.modoauto.AsientoPrueba
$J/java -cp $D ar.corsa.modoauto.ExcesoPrueba
$J/java -cp $D ar.corsa.modoauto.UsuariosPrueba
