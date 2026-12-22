# Menú estilo Wii para Android TV

Propuesta de pantalla de inicio con canales en una rejilla de 4×3, barra inferior curva con reloj y fecha, y botones
redondos. Es una app aparte y ligera (unos 28 KB): no cambia nada de `launcher/`.

![Menú estilo Wii en un TV BOX con Android 10](captura.jpg)

*Captura real a 1280×720, con el hueco de una app tapado.*

## Qué hace

- Muestra las apps instaladas como canales, con su banner de TV o con su icono y su nombre. Admite varias páginas.
- **OK** abre el canal. **OK mantenido** o **Menú** permite moverlo, quitarlo del inicio o ver su información.
- Botones: todas las apps, red y ajustes.
- **OK mantenido** (o **Menú**) sobre el engranaje abre el inicio original o quita este.
- Funciona con mando; también tiene código para ratón y pantalla táctil.
- Java puro, sin dependencias, sin servicios en segundo plano y sin permiso de internet.

## Compilar (Windows)

Hace falta Android Studio, la plataforma 34 y build-tools 36.0.0:

```powershell
powershell -ExecutionPolicy Bypass -File menu-wii\compilar.ps1
```

La primera vez crea `firma.jks`, una clave local que no se sube. Consérvala: Android exige la misma firma para
actualizar la app.

## Instalar

```powershell
adb install -r menu-wii\inicio-canales.apk
adb shell cmd package set-home-activity --user 0 casa.inicio.canales/.HomeActivity
```

No hace falta desactivar el inicio original. Conviene dejarlo activo: si desinstalas esta app, la tele puede volver a él.

```powershell
adb uninstall casa.inicio.canales
```

## Probado

En un TV BOX con Android 10, 1 GB de RAM y salida a 1280×720, con teclas enviadas por ADB: navegación, mover, quitar y
volver a poner canales, todas las apps, red, ajustes, abrir el inicio original y arrancar con él tras reiniciar.

Sin probar: el mando físico, el ratón, la pantalla táctil, varias páginas y otras teles.

El orden inicial y los nombres en español de algunas apps están en `App.java`.

Proyecto independiente, sin relación con Nintendo. No incluye imágenes, sonidos ni tipografías de la consola.
