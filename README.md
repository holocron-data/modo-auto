# Modo auto

Una tablet Samsung vieja como tablero de un Chevrolet Corsa Classic, sin tocar el auto. Es la pantalla de inicio de la tablet: abre Waze, Maps y Spotify con botones grandes, y encima de cualquier app muestra la velocidad, el límite de la calle y una alerta por si el que maneja se duerme.

| | |
|---|---|
| ![¿Quién maneja?](capturas/quien.png) | ![Inicio](capturas/inicio.png) |
| ![En viaje](capturas/viaje.png) | ![Velocidad máxima superada](capturas/velocidad.png) |
| ![Alerta de sueño](capturas/sueno.png) | ![¿Estás estacionando?](capturas/estacionar.png) |

Está hecha para una Galaxy Tab A 8" 2019 (SM-T290, Android 11, 2 GB, solo wifi) con un parlante Bluetooth. Es Java sin Gradle ni Android Studio: se compila con un guion.

> **Es un proyecto casero, no un sistema de seguridad.** La alerta de sueño puede fallar y el límite de velocidad es orientativo. No reemplazan dormir, mirar los carteles ni prestar atención. Por ahora se probó en casa, con viajes simulados.

## Qué hace

- **Enchufás la tablet:** se prende y pregunta **¿Quién maneja?** a pantalla completa, mientras Waze se carga atrás. Al contestar empieza a contar el viaje y aparece el inicio: hora, clima, localidad y botones grandes de Waze, Maps y Spotify.
- **¿A dónde vamos?:** decís el destino y se abre en Waze. **Casa** usa la dirección guardada en Waze; el botón de al lado va directo a tu destino frecuente.
- **Sobre las otras apps:** el velocímetro redondo y la cápsula con hora, clima, localidad, tiempo de viaje, internet y batería. Tocarlos vuelve al inicio; arrastrándolos se mueven, y cada app recuerda su propio lugar: pueden ir en un lado en Waze y en otro en Spotify. Tres toques seguidos sobre uno proponen cerrarlo; con algo cerrado, tres toques en cualquier lado proponen mostrarlo. Al pasar por el inicio vuelven los dos. Con una ruta en marcha tapan parte del cartel de giros y del aviso de GPS de Waze.
- **Límite de velocidad:** el número chico dentro del velocímetro. Si lo pasás, se pone rojo. Sale de OpenStreetMap, está guardado en la app (La Plata a San Pedro) y no necesita internet. Es orientativo: manda el cartel. Donde no hay dato, no aparece.
- **Estacioné** (en el inicio, o el botón redondo de la cápsula, que pregunta antes): guarda el lugar y crea un evento en el Calendario de Google: con aviso si maneja el primero, con invitación si maneja el segundo. Después pausa la música, cierra Waze, Maps y Spotify y bloquea la tablet. También pregunta **¿Estás estacionando?** una vez por viaje, después de haber andado, a los 3 minutos quieto o al apagar el auto.
- **Pantalla:** en viaje no se apaga sola. Si apretás bloquear, pregunta **¿Estás estacionando?** y espera la respuesta: con «Sí» manda el lugar; con «Sí» o «No» cierra todo y bloquea. Si apretás bloquear otra vez sin contestar, se apaga y no cierra nada.
- **Desbloquear:** el inicio se ve también con la tablet bloqueada, y ahí los gestos no andan. Después de elegir quién maneja pide el PIN; si se lo salteó, está el botón del candado.
- **Actualizar:** aparece arriba cuando Waze, Maps o Spotify llevan un mes sin cambios.
- **Desenchufás:** espera 10 segundos (al dar arranque el encendedor se corta un instante), pausa la música y vuelve al inicio, así la pantalla se apaga sola.
- **Arriba:** el ícono del parlante se ve gris si está conectado, y rojo y tachado si no. Internet y la carga avisan en ámbar si faltan. Tocar cada aviso abre su ajuste.
- **Wifi:** abre la lista de redes sin salir del inicio, para engancharse a los datos del celular.
- **Ajustes (ícono de arriba a la derecha):** dice el modelo, si la tablet tiene GPS y qué falta.
- Usa colores oscuros o claros según el modo de la tablet (`adb shell cmd uimode night yes` la deja siempre oscura).

El parlante se reconecta solo al prenderlo: Android no deja que una app común lo fuerce.

## Privacidad

- La cámara se usa solo en viaje y se procesa adentro de la tablet. No guarda ni manda imágenes.
- La ubicación sale en tres casos: al clima (open-meteo.com) va la zona redondeada a unos 10 km; el nombre de la localidad lo resuelve el servicio de Google de la tablet; y al estacionar se crea el evento en tu calendario.
- A MediaPipe se le saca la pieza que manda estadísticas de uso a Google.

## Compilar

En una Mac con Apple Silicon:

    ./bajar-herramientas.sh   # una sola vez, ~390 MB, no instala nada en la Mac
    ./compilar.sh             # sale modo-auto.apk

La primera vez se crea `res/values/personal.xml` a partir de `personal.ejemplo.xml`: poné ahí los nombres, el mail y el destino frecuente. No se sube al repo. Requiere Android 9 o más nuevo, de 64 bits.

## Instalar

1. Pasá `modo-auto.apk` a la tablet (Drive, cable o mail) y abrilo. Android pide permitir la instalación desde esa app.
2. Abrí Modo auto → ícono de ajustes → **Permitir que se abra sola**.
3. Aceptá los permisos de ubicación, de calendario y de administrador del dispositivo (solo sirve para bloquear la pantalla; para desinstalar la app hay que sacarlo antes) y, en Ajustes → Aplicaciones → Modo auto → Permisos, elegí «Permitir siempre».
4. Ajustes → Notificaciones → Acceso a notificaciones → Modo auto. Es solo para tocar «Apagar» en el aviso de Waze: con una ruta en marcha no se cierra de otra forma.
5. Ajustes → Aplicaciones → Acceso especial → Acceso a datos de uso → Modo auto. Es solo para saber qué app está adelante y poner el velocímetro y la cápsula en el lugar de esa app; no guarda ni manda nada. Sin este permiso anda igual, con un solo lugar para todas. Por cable: `adb shell appops set ar.corsa.modoauto GET_USAGE_STATS allow`.
6. Ajustes → Batería: sacá a Modo auto de las apps que Samsung pone en suspensión.
7. Tocá el botón Inicio y elegí **Modo auto → Siempre**. Para volver atrás: Ajustes → Aplicaciones → Elegir aplicaciones predeterminadas.
8. Ajustes → Pantalla → Tiempo de espera: 30 segundos.

## Actualizar los límites de velocidad

`cd limites && rm -r crudo && python3 bajar.py` y volver a compilar. Datos © colaboradores de OpenStreetMap, licencia ODbL.

## Mapas sin internet

En Google Maps: foto de perfil → Mapas sin conexión. Conviene bajar la zona por donde andás; con wifi se renueva solo. Waze no permite bajar mapas.

## Probar sin salir

Le da a Modo auto un punto como si fuera el GPS, sin tocar la ubicación de la tablet:

    adb shell am broadcast -n ar.corsa.modoauto/.Simulacro --es lat -34.6037 --es lon -58.3816 --ei rumbo 0 --ei kmh 40

Después, `adb shell am force-stop ar.corsa.modoauto` y abrirla de nuevo, para que no quede ese lugar.

Para mostrarlo o filmarlo, `./demo.sh` recorre todo solo en un minuto y medio.

## Aviso de velocidad

Al pasar el límite que muestra el velocímetro hace un «pip pip» y muestra «Velocidad máxima superada» dos segundos y medio, una sola vez; vuelve a avisar si se bajó 3 km/h del límite y se lo pasó de nuevo. Sale por el parlante con el volumen de la música (`PipPip.java`).

## Alerta de sueño

Andando a más de 20 km/h, suena y tapa la pantalla con «¡Despertate!» si la cabeza pierde más del 40 % de su altura sobre los hombros durante 1,2 segundos, o si cabecea tres veces en un minuto. Un toque en cualquier parte la apaga.

**Cómo funciona.** La cámara delantera mira unas tres veces por segundo. El modelo de postura de MediaPipe ubica la nariz y los hombros, y la app aprende a qué altura llevás normalmente la cabeza. No mira los ojos.

**Por qué la postura y no la cara.** Probamos primero el detector de caras de la tablet y después el de MediaPipe: en las dos pruebas sonó en uno de cuatro cabeceos, porque al agachar la cabeza la cara desaparece antes de que se pueda medir la caída. Con la postura sonó en los tres cabeceos de la prueba, a poco más de un segundo de bajar la cabeza. También suena si mirás hacia abajo más de un segundo largo.

**Qué falta probar.** El 40 % quedó elegido repitiendo la grabación de esa prueba, que se hizo con un límite más sensible. Todo eso fue en casa, sentado frente a la tablet y con una sola persona. Falta en el auto, de noche y con anteojos de sol. Si no ve claro los hombros, no suena.

La **carita** (en el inicio y en la cápsula) es verde si te ve, gris si no y roja mientras suena. En el inicio, un toque apaga o prende la alerta, y apagada queda tachada.

**Embotellamiento.** A los 3 minutos quieto, si la cámara ve al conductor no pregunta «¿Estás estacionando?»; pregunta cuando deja de verlo 8 segundos. Está probado en la Mac con casos simulados, todavía no en la calle.

La lógica está en `Cabeceo.java` y `Asiento.java`; `./pruebas/probar.sh` la prueba en la Mac. `adb shell am start -n ar.corsa.modoauto/.Camara` muestra lo que ve la cámara y los números. En viaje, `adb shell am broadcast -n ar.corsa.modoauto/.Simulacro --ez sueno true` muestra la alerta sin sonido.

## Sin asistente

Mantener el gesto del centro abre el asistente (Gemini, dentro de la app de Google). Se saca en Ajustes → Aplicaciones → Aplicaciones predeterminadas → Asistente digital → **Ninguna**; por adb vuelve al reiniciar. No borrar la app de Google: entiende la voz de «¿A dónde vamos?».

## Vaciar la tablet

Con la tablet conectada por cable, `./apps-tablet.sh quitar` saca las apps de `apps-quitadas.txt` y `./apps-tablet.sh devolver` las repone.

## Pantalla limpia (por cable, una sola vez)

    # Modo auto como inicio
    adb shell cmd package set-home-activity ar.corsa.modoauto/.Inicio
    # Sin la barra de arriba (deslizando desde el borde aparece un momento)
    adb shell "settings put global policy_control 'immersive.status=*'"
    # Gestos desde abajo en vez de botones: izquierda recientes, centro inicio, derecha volver
    adb shell settings put global navigation_bar_gesture_detail_type 0
    adb shell settings put global navigation_bar_gesture_hint 0
    adb shell cmd overlay enable-exclusive --category com.samsung.internal.systemui.navbar.sec_gestural_no_hint
    # Siempre horizontal (si queda al revés en el soporte, 3 en vez de 1)
    adb shell settings put system accelerometer_rotation 0
    adb shell settings put system user_rotation 1

El otro modo de gestos de Samsung (deslizar desde los costados) no sirve: lleva a la pantalla de Samsung y no a Modo auto.

Para volver atrás: `settings delete global policy_control`, `accelerometer_rotation 1` y
`cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.threebutton`.

## Referencias y agradecimientos

Lo que usa la app:

| Proyecto | Para qué | Licencia |
|---|---|---|
| [MediaPipe](https://github.com/google-ai-edge/mediapipe) (Google) | Encontrar la cabeza y los hombros, con el modelo Pose Landmarker lite | Apache 2.0 |
| [LiteRT](https://github.com/google-ai-edge/LiteRT) (Google) | Correr ese modelo adentro de la tablet | Apache 2.0 |
| [Guava](https://github.com/google/guava), [Flogger](https://github.com/google/flogger) | Los necesita MediaPipe | Apache 2.0 |
| [Protocol Buffers](https://github.com/protocolbuffers/protobuf) | Lo necesita MediaPipe | BSD de 3 cláusulas |
| [OpenStreetMap](https://www.openstreetmap.org/copyright) | Los límites de velocidad | ODbL 1.0 |
| [Open-Meteo](https://open-meteo.com/) | El clima | CC BY 4.0 |

`assets/limites.bin` es una base derivada de OpenStreetMap: © colaboradores de OpenStreetMap, disponible bajo [ODbL](https://opendatacommons.org/licenses/odbl/1-0/). Se bajó con la [API Overpass](https://overpass-api.de/).

Lo que miramos para aprender, sin usar su código:

- [openpilot](https://github.com/commaai/openpilot) (comma.ai, MIT), por cómo encara la atención del conductor.

Y para compilar: [Eclipse Temurin](https://adoptium.net/) y el SDK de Android.

Waze, Google Maps, Spotify, Samsung y Chevrolet son marcas de sus dueños. Este proyecto no tiene relación con ellos.
