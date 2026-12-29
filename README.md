# Modo auto

Una tablet Samsung vieja como tablero de tu auto, sin tocarle nada. Es la pantalla de inicio de la tablet: una barra fija a la izquierda muestra la velocidad, el límite de la calle y los datos del viaje, y Waze, Maps o Spotify ocupan el resto. Además avisa si el que maneja se duerme.

| | |
|---|---|
| ![¿Quién maneja?](capturas/quien.png) | ![En claro](capturas/claro.png) |
| ![En viaje](capturas/viaje.png) | ![Velocidad máxima superada](capturas/velocidad.png) |
| ![Alerta de sueño](capturas/sueno.png) | ![¿Estás estacionando?](capturas/estacionar.png) |
| ![Bloqueada](capturas/bloqueada.png) | |

Está hecha para una Galaxy Tab A 8" 2019 (SM-T290, Android 11, 2 GB, solo wifi) con un parlante Bluetooth. Es Java sin Gradle ni Android Studio: se compila con un guion.

> **Es un proyecto casero, no un sistema de seguridad.** La alerta de sueño puede fallar y el límite de velocidad es orientativo. No reemplazan dormir, mirar los carteles ni prestar atención. Por ahora se probó en casa, con viajes simulados.

## Qué hace

- **Enchufás la tablet:** se prende, pide la clave si está bloqueada y pregunta **¿Quién maneja?** con el selector de cuentas de Google: muestra las de la tablet, con la última ya marcada, y deja agregar otra. Al aceptar empieza a contar el viaje y se abre Waze; al cancelar, sigue con la última. Se puede cambiar durante el viaje en los ajustes de la barra → **Cambiar de cuenta**. **Eliminar cuenta** abre las cuentas de la tablet, porque Android no deja que una app las borre: se quita de la tablet, no de Google. La cuenta define a qué calendario va el lugar del auto. **La sesión de Waze, Maps y Spotify no la puede cambiar una app**: para que cada persona abra las suyas, ver [Dos personas](#dos-personas-cada-una-con-sus-apps). Mientras el selector está abierto, ninguna app lo tapa: si Waze termina de cargar y se pone adelante, Modo auto lo trae de vuelta (con el permiso de Accesibilidad).
- **La barra de la izquierda queda siempre a la vista:** hora, clima, localidad, tiempo de viaje y velocímetro; abajo, los botones de Waze, Maps y Spotify y el de **estacionar o terminar el viaje**. La app elegida ocupa el resto de la pantalla y su botón queda marcado. **Waze y Maps nunca quedan juntos:** al abrir uno se cierra el otro, porque los dos usan el GPS y ocupan memoria. Spotify sigue atrás mientras suena; si no hay música, se cierra al pasar al mapa (con el permiso de Accesibilidad).
- **Cerrar una app:** se toca la rayita del centro, arriba de la ventana, y después la cruz del menú que aparece. Queda a la vista la que estaba atrás. Es el menú de Samsung: Modo auto solo se entera y desmarca el botón (con el permiso de Accesibilidad).
- **Si una app tapa la barra:** a veces Android la abre a todo el ancho. Modo auto la cierra y la vuelve a abrir en su lugar (con el permiso de Accesibilidad).
- **Carteles de Android:** si aparece uno detrás de las apps, Modo auto las achica para que se pueda contestar y después las vuelve a abrir.
- **Avisos, al pie de la barra:** la carita de la alerta de sueño, el parlante (rojo y tachado si no está conectado), internet y la batería (en ámbar si faltan) y los ajustes. Tocar cada uno abre lo suyo al lado de la barra.
- **Límite de velocidad:** el número chico dentro del velocímetro. Si lo pasás, se pone rojo. Sale de OpenStreetMap, está guardado en la app (La Plata a San Pedro) y no necesita internet. Es orientativo: manda el cartel. Donde no hay dato, no aparece.
- **Estacionar o terminar el viaje** (el botón con la P y la banderita): pregunta **¿Estás estacionando?** Con «Sí» guarda el lugar y crea un evento en el Calendario de Google de quien maneja, con aviso; si su cuenta no está en la tablet, le manda una invitación. Con «No» no guarda nada. Las dos pausan la música, cierran Waze, Maps y Spotify y bloquean la tablet. Tocando afuera de la pregunta, el viaje sigue. Al volver a abrir la tablet empieza otro viaje y pregunta quién maneja.
- **También pregunta sola**, una vez por viaje y después de haber andado: a los 3 minutos quieto o al apagar el auto.
- **Pantalla:** en viaje no se apaga sola. Si apretás bloquear, pregunta **¿Estás estacionando?** y espera la respuesta: con «Sí» manda el lugar; con «Sí» o «No» cierra todo y bloquea. Si apretás bloquear otra vez sin contestar, se apaga y no cierra nada.
- **Bloqueada:** el inicio se ve borroso, con un candado grande en el medio. Un toque en cualquier parte pide la clave.
- **Desenchufás:** espera 10 segundos (al dar arranque el encendedor se corta un instante), pausa la música y al minuto bloquea la tablet.
- **Claro u oscuro:** Modo auto sigue el modo de la tablet y arranca con el que esté puesto. Samsung no deja que una app lo cambie, así que en la barra, ajustes → **Pasar a claro** (o a oscuro) abre la pantalla donde se elige. Para que las apps lo sigan: en Waze, Ajustes → Visualización del mapa → Modo oscuro → **Mismos ajustes que en el teléfono**; en Maps, Configuración → App y visualización → Tema → **Usar el mismo tema que el dispositivo**. Spotify es siempre oscuro.
- **Actualizar:** aparece cuando Waze, Maps o Spotify llevan un mes sin cambios. También está en los ajustes de la barra.
- **Si la tablet no permite ventanas, o una app se abre a pantalla completa:** el velocímetro y una cápsula con los datos flotan encima. Un toque vuelve al inicio; arrastrándolos se mueven, y cada app recuerda su propio lugar. Tres toques seguidos sobre uno proponen cerrarlo; con algo cerrado, tres toques en cualquier lado proponen mostrarlo.

El parlante se reconecta solo al prenderlo: Android no deja que una app común lo fuerce.

## Privacidad

- La cámara se usa solo en viaje y se procesa adentro de la tablet. No guarda ni manda imágenes.
- La ubicación sale en tres casos: al clima (open-meteo.com) va la zona redondeada a unos 10 km; el nombre de la localidad lo resuelve el servicio de Google de la tablet; y al estacionar se crea el evento en tu calendario.
- El permiso de Accesibilidad deja ver y tocar toda la pantalla, así que conviene saber para qué se usa: buscar las ventanas abiertas y tocar «Minimizar» o «Cerrar aplicación» en su menú, y pasar al usuario de quien maneja tocando su nombre y «Cambiar a…» en los ajustes de la tablet. No lee el contenido de las apps, no guarda y no manda nada. Está todo en `Cerrador.java`, y se puede sacar cuando quieras.
- De la cuenta de Google, Modo auto recibe solo el nombre (el mail) y lo guarda en la tablet. La clave se escribe en la pantalla de Google.
- A MediaPipe se le saca la pieza que manda estadísticas de uso a Google.

## Compilar

En una Mac con Apple Silicon:

    ./bajar-herramientas.sh   # una sola vez, ~390 MB, no instala nada en la Mac
    ./compilar.sh             # sale modo-auto.apk

Requiere Android 9 o más nuevo, de 64 bits. No hay que cargar nombres ni mails: las cuentas se eligen en la tablet.

## Instalar

1. Pasá `modo-auto.apk` a la tablet (Drive, cable o mail) y abrilo. Android pide permitir la instalación desde esa app.
2. Abrí Modo auto → ícono de ajustes → **Permitir que se abra sola**.
3. Aceptá los permisos de ubicación, de calendario y de administrador del dispositivo (solo sirve para bloquear la pantalla; para desinstalar la app hay que sacarlo antes) y, en Ajustes → Aplicaciones → Modo auto → Permisos, elegí «Permitir siempre».
4. Ajustes → Notificaciones → Acceso a notificaciones → Modo auto. Es solo para tocar «Apagar» en el aviso de Waze: con una ruta en marcha no se cierra de otra forma.
5. Ajustes → Aplicaciones → Acceso especial → Acceso a datos de uso → Modo auto. Es solo para saber qué app está adelante cuando se abre a pantalla completa y poner el velocímetro y la cápsula en su lugar; no guarda ni manda nada. Sin este permiso anda igual, con un solo lugar para todas. Por cable: `adb shell appops set ar.corsa.modoauto GET_USAGE_STATS allow`.
6. Ajustes → Accesibilidad → Servicios instalados → Modo auto. Es para saber qué app está adelante, para correr las apps cuando tapan un cartel de Android, para pasar al usuario de quien maneja y para cerrarlas al estacionar: sin esto, Android las vuelve a abrir solas al desbloquear. Se saca en el mismo lugar.
7. Ajustes → Batería: sacá a Modo auto de las apps que Samsung pone en suspensión.
8. Tocá el botón Inicio y elegí **Modo auto → Siempre**. Para volver atrás: Ajustes → Aplicaciones → Elegir aplicaciones predeterminadas.
9. Ajustes → Pantalla → Tiempo de espera: 30 segundos.

## Dos personas, cada una con sus apps

Para que cada una tenga su propio Waze, Maps y Spotify hacen falta dos usuarios de Android (si la tablet los permite): se crean en Ajustes → Cuentas → Usuarios. Modo auto se instala y se configura en los dos.

Para que se pueda elegir a la otra persona en **¿Quién maneja?**, su cuenta de Google también tiene que estar en ese usuario. Al elegirla, Modo auto pasa solo al usuario de ella y abre sus apps, con una pantalla de carga en el medio. Si tiene clave, se la pide Android. Reconoce al usuario comparando su nombre con el mail (`Usuarios.java`): conviene ponerle el mismo nombre o apellido. Si ninguno coincide, sigue en el que está. Del otro lado no vuelve a preguntar, salvo que ese usuario tenga varias cuentas y todavía ninguna elegida.

Android no deja que una app cambie de usuario: Modo auto abre la lista en los ajustes y, con el permiso de Accesibilidad, toca el nombre y «Cambiar a…». A mano: en la barra, ajustes → **Cambiar de usuario**, o con la tablet bloqueada, deslizar desde arriba y tocar la carita.

El Modo auto del que no se usa se apaga: suelta el GPS, la cámara y la memoria.

**En una tablet de 2 GB va justo.** El otro usuario sigue ocupando memoria aunque no se use, y en la SM-T290 el Bluetooth se cayó varias veces al pasar de uno a otro, porque Android arranca uno por usuario. Se recupera solo, pero conviene cambiar con el auto quieto.

## Actualizar los límites de velocidad

`cd limites && rm -r crudo && python3 bajar.py` y volver a compilar. Datos © colaboradores de OpenStreetMap, licencia ODbL.

## Mapas y música sin internet

Se hace una vez en cada usuario de la tablet, con wifi.

En Google Maps: foto de perfil → Mapas sin conexión. Conviene bajar la zona por donde andás; con wifi se renueva solo. Waze no permite bajar mapas. Maps necesita además el permiso de ubicación.

En Spotify: Tu biblioteca → Tus me gusta → la flecha de descargar. Baja toda la lista y después suma sola cada canción nueva que marques. Hace falta Premium.

## Probar sin salir

Le da a Modo auto un punto como si fuera el GPS, sin tocar la ubicación de la tablet:

    adb shell am broadcast -n ar.corsa.modoauto/.Simulacro --es lat -34.6037 --es lon -58.3816 --ei rumbo 0 --ei kmh 40

Después, `adb shell am force-stop ar.corsa.modoauto` y abrirla de nuevo, para que no quede ese lugar. Android le saca el permiso de Accesibilidad a una app que se detiene así: hay que volver a activarlo (`demo.sh` lo repone solo).

Para mostrarlo o filmarlo, `./demo.sh` recorre todo solo en un minuto.

## Aviso de velocidad

Al pasar el límite que muestra el velocímetro hace un «pip pip» y muestra «Velocidad máxima superada» dos segundos y medio, una sola vez; vuelve a avisar si se bajó 3 km/h del límite y se lo pasó de nuevo. Sale por el parlante con el volumen de la música (`PipPip.java`).

## Alerta de sueño

Andando a más de 20 km/h, suena y tapa la pantalla con «¡Despertate!» si la cabeza pierde más del 40 % de su altura sobre los hombros durante 1,2 segundos, o si cabecea tres veces en un minuto. Un toque en cualquier parte la apaga.

**Cómo funciona.** La cámara delantera mira unas tres veces por segundo. El modelo de postura de MediaPipe ubica la nariz y los hombros, y la app aprende a qué altura llevás normalmente la cabeza. No mira los ojos.

**Por qué la postura y no la cara.** Probamos primero el detector de caras de la tablet y después el de MediaPipe: en las dos pruebas sonó en uno de cuatro cabeceos, porque al agachar la cabeza la cara desaparece antes de que se pueda medir la caída. Con la postura sonó en los tres cabeceos de la prueba, a poco más de un segundo de bajar la cabeza. También suena si mirás hacia abajo más de un segundo largo.

**Qué falta probar.** El 40 % quedó elegido repitiendo la grabación de esa prueba, que se hizo con un límite más sensible. Todo eso fue en casa, sentado frente a la tablet y con una sola persona. Falta en el auto, de noche y con anteojos de sol. Si no ve claro los hombros, no suena.

La **carita** (en la barra) es verde si te ve, gris si no y roja mientras suena. Un toque apaga o prende la alerta, y apagada queda tachada.

**Embotellamiento.** A los 3 minutos quieto, si la cámara ve al conductor no pregunta «¿Estás estacionando?»; pregunta cuando deja de verlo 8 segundos. Está probado en la Mac con casos simulados, todavía no en la calle.

La lógica está en `Cabeceo.java` y `Asiento.java`; `./pruebas/probar.sh` la prueba en la Mac. `adb shell am start -n ar.corsa.modoauto/.Camara` muestra lo que ve la cámara y los números. En viaje, `adb shell am broadcast -n ar.corsa.modoauto/.Simulacro --ez sueno true` muestra la alerta sin sonido, y con `--ez cargando true`, la pantalla de carga.

## Sin asistente

Mantener el gesto del centro abre el asistente (Gemini, dentro de la app de Google). Se saca en Ajustes → Aplicaciones → Aplicaciones predeterminadas → Asistente digital → **Ninguna**; por adb vuelve al reiniciar.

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
    # Siempre horizontal (si queda al revés en el soporte, 3 en vez de 1). Modo auto también lo pide mientras anda,
    # porque el ajuste se pierde al pasar de un usuario a otro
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

Waze, Google Maps, Spotify y Samsung son marcas de sus dueños. Este proyecto no tiene relación con ellos.
