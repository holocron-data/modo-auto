"""Baja de OpenStreetMap las calles con límite de velocidad y arma assets/limites.bin para la app.

Uso: python3 bajar.py   (lo ya bajado queda en crudo/ y no se vuelve a pedir)
Datos: © colaboradores de OpenStreetMap, licencia ODbL.
"""
import json, math, os, re, struct, time, urllib.parse, urllib.request

SUR, NORTE, OESTE, ESTE = -35.10, -33.60, -60.00, -57.70   # La Plata a San Pedro
MOSAICO, CELDA, LARGO_MAX = 0.25, 0.005, 0.003              # en grados
SERVIDORES = ["https://overpass-api.de/api/interpreter", "https://overpass.kumi.systems/api/interpreter"]
CALLES = "^(motorway|trunk|primary|secondary|tertiary|unclassified|residential|living_street|motorway_link|trunk_link|primary_link|secondary_link|tertiary_link)$"


def bajar(sur, oeste):
    archivo = f"crudo/{sur:.2f}_{oeste:.2f}.json"
    if os.path.exists(archivo):
        return json.load(open(archivo))
    caja = f"{sur},{oeste},{sur + MOSAICO},{oeste + MOSAICO}"
    consulta = f'[out:json][timeout:90];way["highway"~"{CALLES}"]["maxspeed"]({caja});out tags geom qt;'
    for intento in range(6):
        try:
            pedido = urllib.request.Request(SERVIDORES[intento % 2],
                urllib.parse.urlencode({"data": consulta}).encode(), {"User-Agent": "limites-tablero/1.0"})
            datos = json.load(urllib.request.urlopen(pedido, timeout=120))
            if "remark" in datos:
                raise RuntimeError(datos["remark"])
            calles = [(c["id"], c["tags"]["maxspeed"], [(p["lat"], p["lon"]) for p in c["geometry"]])
                      for c in datos["elements"]]
            json.dump(calles, open(archivo, "w"))
            time.sleep(1)
            return calles
        except Exception as falla:
            print(archivo, "reintento:", falla, flush=True)
            time.sleep(10 * (intento + 1))
    raise SystemExit("No se pudo bajar " + archivo)


def limite(texto):
    numero = re.match(r"\d+", texto)
    return int(numero.group()) if numero and 10 <= int(numero.group()) <= 130 else None


def main():
    os.makedirs("crudo", exist_ok=True)
    filas, columnas = round((NORTE - SUR) / CELDA), round((ESTE - OESTE) / CELDA)
    celdas, vistas = {}, set()
    for f in range(round((NORTE - SUR) / MOSAICO)):
        for c in range(math.ceil((ESTE - OESTE) / MOSAICO - 1e-9)):
            sur, oeste = round(SUR + f * MOSAICO, 2), round(OESTE + c * MOSAICO, 2)
            if sur >= -33.86 and oeste >= -58.51:
                continue  # Delta y Uruguay: no hacen falta.
            for calle, texto, puntos in bajar(sur, oeste):
                kmh = limite(texto)
                if kmh is None or calle in vistas:
                    continue
                vistas.add(calle)
                for (a, b), (d, e) in zip(puntos, puntos[1:]):
                    partes = max(1, math.ceil(max(abs(a - d), abs(b - e)) / LARGO_MAX))
                    for i in range(partes):
                        p = (a + (d - a) * i / partes, b + (e - b) * i / partes)
                        q = (a + (d - a) * (i + 1) / partes, b + (e - b) * (i + 1) / partes)
                        fila = int(((p[0] + q[0]) / 2 - SUR) / CELDA)
                        col = int(((p[1] + q[1]) / 2 - OESTE) / CELDA)
                        if 0 <= fila < filas and 0 <= col < columnas:
                            y, x = SUR + fila * CELDA, OESTE + col * CELDA
                            celdas.setdefault(fila * columnas + col, []).append(struct.pack(">hhhhB",
                                *(round(v * 1e5) for v in (p[0] - y, p[1] - x, q[0] - y, q[1] - x)), kmh))
        print("fila", f + 1, "calles", len(vistas), flush=True)
    os.makedirs("../assets", exist_ok=True)
    with open("../assets/limites.bin", "wb") as salida:
        salida.write(struct.pack(">dddii", SUR, OESTE, CELDA, filas, columnas))
        total = 0
        for i in range(filas * columnas):
            salida.write(struct.pack(">i", total))
            total += len(celdas.get(i, ()))
        salida.write(struct.pack(">i", total))
        for i in range(filas * columnas):
            salida.write(b"".join(celdas.get(i, ())))
    print("tramos", total, "MB", round(os.path.getsize("../assets/limites.bin") / 1e6, 1))


main()
