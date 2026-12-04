# QA de la candidata 0.7.0-preqa.8

Esta candidata junta **todo lo de `0.7.0-preqa.7`** (cuya QA no se alcanzó a hacer: esta la reemplaza) **y las dos tandas de solidez** hechas después, sin funciones nuevas. Lo nuevo de esta guía, pedido por el propietario: **cada prueba dice en qué aparato y con qué cuenta se hace**, y los datos de rondas anteriores (el set Campus Celeste) se cargan en cada cuenta usando la integración real (Worker + Neon).

El propietario decidió que la conversación sobre el diseño visual se hace durante este QA, no antes.

## Candidata

| Pieza | Identidad | SHA-256 |
| --- | --- | --- |
| APK | `dnd-custom-aid-0.7.0-preqa.8-build-70800.apk` (versionName `0.7.0-preqa.8`, versionCode 70800) | `0ed5036fc51c19c7537211b8ce5c7d096855f3c6f019a76dc2a8773f6473ad80` |
| Windows | `dnd-custom-aid-windows-0.7.7-preqa.8.zip` (packageVersion 0.7.7) | `bb2ee3f3189762bcab1e199a41f398102184b9a0d7fa6ffad9feac97c5add678` |
| Fuente | rama `feature/dm-ux-redesign`, commit `d0c83391` | — |
| Worker DEV | `dnd-custom-aid-api`, versión `df24cdcb-52eb-4dd5-a2a3-edd696be0e97`, publicada por el agente el 2026-12-04 con permiso del propietario | — |
| Neon DEV | migración `0003_campaign_invitation.sql` **aplicada el 2026-12-04** por el agente con la llave que guardó el propietario (ver «Paso de Neon») | — |

- Carpeta local: `D:\DnD_Aid\APKs\QA 0.7.0-preqa.8`. Evidencia del recorrido en `verificacion\windows` y `verificacion\tablet`; muestra el set privado, así que no entra al repositorio.
- Instalación: arrastrando el APK al emulador o al teléfono, como siempre. No uses ADB.

## Qué cambió desde 0.7.0-preqa.7

- **Mensajes claros con archivos (Windows):** un archivo que no es paquete o copia lo dice en palabras; un PDF o copia que no se puede guardar dice por qué («está abierto en otro programa (por ejemplo, el lector de PDF)», «no hay permiso…», «falló el disco…»), sin la ruta ni el mensaje de Java.
- **La copia de seguridad nunca queda a medias:** se escribe aparte y reemplaza a la anterior solo cuando está completa.
- **Borrar el nombre y guardar** dice qué hacer, en español.
- **«Copiar a otra campaña…»** se abre bajo su botón.
- **Combate:** «0» ya no anota «recibe 0 de daño» (Daño y Curar piden más de 0) y «(1 línea)» va en singular.
- **Velocidad con tu set, en disco:** armar la copia 6 s → 0,6 s; buscar en toda la campaña 1 s → 0,06 s; cargar el paquete 11 s → 0,4 s.
- **Servidor:** el Worker ya tiene invitaciones, la página `/unirme`, el envío en lotes (la primera sincronización de un set grande pasa de ~1100 peticiones a ~11) y la ruta de traslado de imágenes.

## Quién usa qué

| Aparato | Cuenta | Papel | Para qué en este QA |
| --- | --- | --- | --- |
| **Windows** (App de PC) | **Gmail** | DM | Preparar, cargar el set, copias de seguridad, invitar, asignar PJ, mesas |
| **Tablet** (o su emulador) | **Gmail** | DM | Las mesas en vivo, combate, enviar handouts |
| **Teléfono** (o su emulador) | **Outlook** | Jugador | Unirse con el código, ver su PJ, recibir handouts |

Regla del propietario (AGENTS §9): Gmail es el DM y Outlook el jugador. Si un aparato quedó con la otra cuenta, usa «Cambiar usuario».

## Paso de Neon (una vez, antes de invitar)

**Hecho el 2026-12-04.** Salida del script: «Listo: la tabla campaign_invitation quedó creada en Neon (2 instrucciones)». Una segunda pasada: «ya estaba en Neon: no se cambió nada». Después el agente borró la variable `DND_NEON_MIGRATION_URL` del equipo. Lo que sigue queda como registro de cómo se hizo.

Las invitaciones necesitan una tabla nueva en Neon. El agente la crea con un script (`backend/scripts/apply-migration.mjs`) que lee la llave de una variable de Windows **sin mostrarla ni enviarla a nadie**; si la tabla ya existe, no cambia nada.

1. En el navegador, entra a **console.neon.tech** → el proyecto de DnD Custom Aid (el que usa el Worker) → **Connect** → copia la cadena de conexión del rol dueño (empieza con `postgresql://`). **No la pegues en el chat.**
2. En tu PowerShell, pega esto y, cuando lo pida, pega la cadena (no se verá al escribir):

```powershell
$k = Read-Host "Pega la cadena de Neon" -AsSecureString; [Environment]::SetEnvironmentVariable("DND_NEON_MIGRATION_URL", [Runtime.InteropServices.Marshal]::PtrToStringBSTR([Runtime.InteropServices.Marshal]::SecureStringToBSTR($k)), "User")
```

3. Avísale al agente «listo». Él corre el script; la única salida es «Listo: la tabla campaign_invitation quedó creada en Neon» (o que ya estaba). Después borra la variable.

- **Resultado esperado:** la tabla existe y las invitaciones funcionan sin volver a publicar el Worker.
- **Lo que nunca se comparte:** la cadena de conexión, la contraseña, tokens.
- **Para detenerse:** si Neon muestra otro proyecto, o el script dice «No se pudo aplicar», no reintentes: copia solo esa línea.
- **Costo:** ninguno; solo agrega una tabla vacía. Nada se borra.

## Preparar los datos en cada cuenta (una vez, en orden)

1. **Windows · Gmail.** Descomprime el ZIP en una carpeta nueva y abre `DnD Custom Aid.exe` (cierra antes la anterior). Entra sola con Gmail. **Campañas** → abre **Campus Celeste** (si no existe, créala) → «Elegir paquete y cargar» → `D:\DnD_Aid\Set de prueba Campus Celeste\paquete_campus_celeste.json`. Cargarlo otra vez no duplica nada. Luego **Sincronizar**.
2. **Tablet · Gmail.** Arrastra el APK. Entra con Gmail → **Sincronizar** → «Campus Celeste» aparece como **DM** con lo preparado.
3. **Teléfono · Outlook.** Arrastra el APK. Entra con Outlook.
4. **Windows · Gmail → invitar** (necesita el paso de Neon). **Jugadores de la campaña** → «Invitar a un jugador» → código de seis letras, enlace y QR.
5. **Teléfono · Outlook → unirse.** **Tus campañas → ＋ Unirme** → el código → «Campus Celeste» aparece como **Jugador**.
6. **Windows · Gmail → asignar un PJ.** **Personajes** → por ejemplo Eilixis → asígnalo a tu cuenta Outlook → **Sincronizar** en Windows y en el teléfono.

## Cómo se verificó (AGENTS §6.4)

**Windows** — el ZIP exacto, descomprimido aparte, con una carpeta de datos nueva (`D:\DnD_Aid\datos_de_prueba_preqa8`, «Seguir sin cuenta»). Al cerrar, `win-stop` confirmó que **tu carpeta real no cambió**. Capturas en `verificacion\windows` (w00–w26).

| # | Prueba | Resultado |
| --- | --- | --- |
| W33 | Elegir como paquete un archivo que no lo es | VISTO FUNCIONANDO: «ese archivo no es un paquete de contenido válido. Detalle para quien lo armó: …» |
| W34 | Cargar el set completo en una campaña nueva | VISTO FUNCIONANDO: 67 lugares, 103 PNJ, 14 criaturas, 11 encuentros, 40 escenas, 2 dungeons, 25 zonas, 22 handouts, 50 notas, 770 reglas y 4 PJ; menos de 5 s con el diálogo incluido |
| W35 | Guardar la copia de seguridad del set | VISTO FUNCIONANDO: menos de 2 s, 2,8 MB, «Última copia: … (hoy)», sin archivos temporales en la carpeta |
| W36 | Recuperar desde un archivo que no es copia | VISTO FUNCIONANDO: «Ese archivo no es una copia de seguridad de la App, o está dañado.» |
| W37 | «Copiar a otra campaña…» se abre bajo su botón | VISTO FUNCIONANDO |
| W31 | Copiar un dungeon a otra campaña (pendiente desde preqa.7) | VISTO FUNCIONANDO: en la base, «Otra mesa» tiene el dungeon con sus 13 zonas |
| W38 | Borrar el nombre de un PNJ y guardar | VISTO FUNCIONANDO: «El nombre del PNJ no puede quedar vacío.» y no se guardó nada |
| W32 | Combate en Windows (pendiente desde preqa.7) | VISTO FUNCIONANDO: dificultad «Trivial para 4 PJ · 450 PX ajustados», «Ahora actúa» con sus acciones |
| W39 | «0» en Daño | VISTO FUNCIONANDO: Daño y Curar apagados, PV sin cambio; con 7 de daño, 37/44 y «(1 línea)»; en la base la nota «Registro de Combate 1 · 4 dic 2026, 16:08 · Ronda 1 · … recibe 7 de daño», sin «0» |
| W40 | Buscar «Bellor» | VISTO FUNCIONANDO: el texto entero y el resultado al instante |

**Tablet** — emulador Lenovo Tab P11 (`-read-only -no-snapshot-save`), con la misma base del recorrido de Windows copiada dentro de la App. Capturas en `verificacion\tablet` (t00–t05).

| # | Prueba | Resultado |
| --- | --- | --- |
| T13 | Abrir con el set | VISTO FUNCIONANDO: los 4 PJ, las dos campañas como DM y «Donde quedaste» con el registro del combate de Windows |
| T14 | «0» en Daño, en vertical | VISTO FUNCIONANDO: Daño y Curar apagados, todos los botones de PV a la vista |
| T15 | Buscar «Bellor» | VISTO FUNCIONANDO |

Lo de preqa.7 (W24–W30, T1–T12) no cambió de código y queda como se vio allá ([QA_BASE_DM_0.7.0-preqa.7.md](QA_BASE_DM_0.7.0-preqa.7.md)).

**Lo que el agente no puede verificar** (queda para ti, y la ventana lo dice en cada prueba):
- todo lo que pasa con tus cuentas reales: entrar con Gmail u Outlook, sincronizar, invitar, unirse, asignar un PJ y recibir handouts en el teléfono;
- el emulador del agente es de solo lectura y nunca pulsa «Sincronizar», para no tocar tus cuentas.

**Servidor, comprobado desde afuera** (sin cuenta, sin cambiar nada): `/health` responde; `/unirme/ABCDEF` muestra la página; `/v1/content:batch` y `/v1/invitations/…` existen y piden cuenta.

**Pruebas automáticas:** `:shared:desktopTest`, `:desktopApp:test` y `:androidApp:testDebugUnitTest` pasan completas (906 pruebas).

## Ventana de QA

Artefacto **«QA Base DM preqa.8»** — https://claude.ai/artifact/7N1Jd6ujLtWqR9qbRK4HY5 — 54 pruebas, con las pruebas agrupadas por aparato y cuenta: A · Datos y cuentas, W · Windows con Gmail, T · Tablet con Gmail, F · Teléfono con Outlook, X · Entre aparatos, D · Diseño. Mismo formato acordado: marcas **Bien · Bien, pero no lo esperado · En parte · Falla · No aplica**, «Comentario» y «Mis comentarios adicionales» en cada prueba, comentario general, y limpiar marcas por prueba, sección o todo.
