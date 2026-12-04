# QA de la candidata 0.7.0-preqa.7

Esta candidata junta **las cuarenta pasadas hechas desde `0.7.0-preqa.6`** mientras el propietario no podía hacer QA (pidió avanzar en bloques), más lo que reparó el recorrido real de esta candidata. Nada de `0.7.0-preqa.6` se quitó, y la QA de preqa.6 sigue sin hacerse: esta la reemplaza.

El propietario decidió que **la conversación sobre el diseño visual se hace durante este QA**, no antes.

## Candidata

| Pieza | Identidad | SHA-256 |
| --- | --- | --- |
| APK | `dnd-custom-aid-0.7.0-preqa.7-build-70700.apk` (versionName `0.7.0-preqa.7`, versionCode 70700) | `afd062f70c1d0678af1f92bee297989354137ee39a21e0e0aba44c5a7808b6f0` |
| Windows | `dnd-custom-aid-windows-0.7.6-preqa.7.zip` (packageVersion 0.7.6) | `1500155c4245cf99cb14114078798e5876ae14b40b5e27ca89bf46cc2a34dd57` |
| Fuente | rama `feature/dm-ux-redesign`, commit `b3decf3f` | — |
| Worker | `dnd-custom-aid-api` · **sin desplegar todavía** (ver «Lo que falta de tu lado») | — |

- Carpeta local: `D:\DnD_Aid\APKs\QA 0.7.0-preqa.7`.
- La evidencia del recorrido está en `verificacion\windows` y `verificacion\tablet` de esa carpeta. Muestra el set privado, así que no entra al repositorio.
- Instalación: como siempre, arrastrando el APK al emulador o al teléfono. No uses ADB.
- La candidata se reconstruyó con las reparaciones del recorrido **antes** de entregarla; la identidad 70700 nunca llegó a tus manos con el binario anterior.

## Qué cambió desde 0.7.0-preqa.6

### Preparar (Windows)

- **Copiar a otra campaña** lo preparado, y **«Duplicar»** para hacer una variante sin partir de cero. Un dungeon se copia o duplica **con sus zonas y pasadizos**.
- **Las escenas enlazan en un toque** a los PNJ y lugares que nombran en el texto («La escena los nombra: … · Enlazarlos»).
- **«Imprimir todo…»** también trae a los PNJ que la escena nombra o que están en su lugar, los nombrados primero.
- **Las listas leen los números como números**: «Zona 2» antes que «Zona 10», en tablet y Windows.
- **La copia de seguridad dice cuándo se guardó la última** y pide otra después de dos semanas. El diálogo de archivo sale al momento y la copia se guarda en segundo plano, diciéndolo.
- **La búsqueda de Preparar** recuerda lo escrito y «Qué se busca», y ya no pierde letras al escribir rápido en una campaña grande.

### En la mesa (tablet y Windows)

- **Combate:** PV temporales; aviso cuando se rompe la concentración; qué hace cada estado marcado (texto del SRD); **«Registro»** de lo que pasó, que al terminar puede quedar en las notas **con su fecha**; **«Ahora actúa»** dice lo que lleva la criatura; **la dificultad del combate preparado**, también con monstruos tomados del SRD en ese momento.
- **Escritorio:** **«Donde quedaste»** al abrir y **«Está por pasar»** con los relojes.
- **Relojes de la campaña:** son de la campaña (viajan en la copia de seguridad), dicen «3 de 6» o «¡Lleno!» y **preguntan antes de quitarse**.
- **Notas de la mesa:** se buscan, se borran, y **las de lo que tienes abierto salen primero**, con «Solo de …».
- **Mesa de Escena:** «Ahora está en…» para mover a un PNJ (sale del sitio viejo); la ficha del PNJ dice **dónde está**; la escena muestra **a quién nombra** aunque nadie lo haya enlazado.
- **Mesa de Dungeon:** el plano marca **lo ya recorrido**, y las zonas sin colocar ya no se amontonan.
- **Handouts:** «Enviar los N que faltan» y **«Dejar de enviar»** en un toque.
- **«Qué se busca»** se recuerda por campaña en cada aparato.
- **Tablet en vertical:** el panel lateral (Notas, Relojes…) se abre **encima** de la mesa en vez de apretarla.
- **«Sincronizar»** en la tablet dice qué espera.

### Reglas y contenido

- La revisión automática del SRD también revisa los **estados**, y una criatura del SRD dice **dónde comprobarla**.

## Cómo se verificó (AGENTS §6.4)

**Windows (binario de la candidata, carpeta de datos aparte `D:\DnD_Aid\datos_de_prueba_preqa7`, con el set cargado)** — al cerrar, `win-stop` confirmó que **tu carpeta real no cambió**. Además de los recorridos W1–W23 del 03-12-2026 ([VERIFICACION_WINDOWS_2026-12-03.md](VERIFICACION_WINDOWS_2026-12-03.md)):

| # | Prueba | Resultado |
| --- | --- | --- |
| W24 | La copia de seguridad dice su fecha, y sigue ahí al reabrir | VISTO FUNCIONANDO |
| W25 | Guardar la copia de una campaña grande | **FALLABA**: el diálogo tardaba más de 10 s en salir, sin nada en pantalla. **Reparado** (diálogo primero, copia en segundo plano con «Guardando la copia…») y **visto funcionando**: el diálogo salió en menos de 2 s |
| W26 | Escribir rápido en la búsqueda de Preparar | **FALLABA**: «Bellor» quedaba «Bello». **Reparado** (búsqueda en segundo plano) y **visto funcionando** |
| W27 | La búsqueda recuerda lo escrito y «Regla de la casa» | VISTO FUNCIONANDO: al abrir un resultado y volver, el texto sigue; la familia quedó en los ajustes del equipo |
| W28 | «La escena los nombra» y «Enlazarlos» | VISTO FUNCIONANDO: en la base, los lugares y PNJ quedaron enlazados a la escena |
| W29 | «Duplicar» un dungeon | VISTO FUNCIONANDO: «La Torre (copia)» con sus 13 zonas y sus pasadizos |
| W30 | «Copiar a otra campaña…» sin otra campaña | VISTO FUNCIONANDO: dice «No hay otra campaña en este aparato.» (el menú se abre arriba de la pantalla: cosmético, anotado) |
| W31 | Copiar un dungeon a otra campaña | **NO VERIFICADO POR EL AGENTE**: interrumpí el recorrido porque otra ventana tuya pasó al frente. Cubierto por pruebas automáticas |
| W32 | Combate en Windows (dificultad, registro con fecha, «Ahora actúa») | **NO VERIFICADO EN WINDOWS**: mismo motivo. Es el mismo código que la tablet, recorrido allá |

**Tablet (emulador Lenovo Tab P11, `-read-only -no-snapshot-save`, con el set):**

| # | Prueba | Resultado |
| --- | --- | --- |
| T1 | «Donde quedaste» en el Escritorio | VISTO FUNCIONANDO |
| T2 | Buscar escribiendo rápido | VISTO FUNCIONANDO |
| T3 | La ficha del PNJ dice dónde está | VISTO FUNCIONANDO: «Dónde está: Las Cortinas de Vapor» |
| T4 | La escena muestra a quién nombra | VISTO FUNCIONANDO: «La escena los nombra: … Talwen Fuso» |
| T5 | Notas «Solo de …» | VISTO FUNCIONANDO: «Solo de Filtro en Pórtico Bajo (1)» |
| T6 | Reloj lleno y quitar con pregunta | VISTO FUNCIONANDO: «¡Lleno! 4 de 4»; «Cancelar» lo deja, «Quitar» lo quita |
| T7 | Abrir Notas con la tablet en vertical | **FALLABA**: el panel apretaba la mesa hasta dejarla ilegible. **Reparado** (el panel se abre encima) y **visto funcionando**: la mesa queda igual debajo |
| T8 | Dificultad con un monstruo tomado del SRD en «Preparar» | **FALLABA**: decía «Sin VD en las criaturas». **Reparado** (y prueba automática: un Ogro con 2 PJ de nivel 3 da «Difícil para 2 PJ · 675 PX ajustados») y **visto funcionando** en la tablet: «Trivial para 5 PJ · 450 PX ajustados» con tus 5 PJ |
| T9 | «Ahora actúa» dice lo que lleva | VISTO FUNCIONANDO: el Ogro muestra «Garrote grande…» y «Jabalina…» |
| T10 | El registro guardado en las notas lleva la fecha | VISTO FUNCIONANDO: «Registro de Combate 1 · 4 dic 2026, 17:07», también en «Donde quedaste» |
| T11 | «Dejar de enviar» los handouts | VISTO FUNCIONANDO: «Enviar los 16 que faltan» → «Dejar de enviar los 16»; al cerrar y reabrir el panel sigue igual |
| T12 | Botones de PV en combate, con la tablet en vertical | **FALLABA**: «+5» quedaba fuera de la pantalla y «Fijar PV» se partía en una letra por línea; además decía «(1 líneas)». **Reparado** (las filas bajan a otra línea; prueba automática que falla sin el arreglo) y **visto funcionando** en la candidata final |

**Lo que el agente no puede verificar nunca** (queda para ti):
- la invitación de verdad a otra persona, con su cuenta;
- la sincronización real contra el servidor (el Worker todavía no tiene lo nuevo);
- las imágenes en R2 (el *bucket* no existe aún).

**Pruebas automáticas:** `:shared:desktopTest`, `:desktopApp:test` y `:androidApp:testDebugUnitTest` pasan completas; CI en verde sobre el commit de la guía.

## Lo que falta de tu lado (acciones en el proveedor)

Lo mismo que en preqa.6; nada nuevo:

1. **Aplicar la migración `0003`** en Neon (tabla de invitaciones). Pasos en [INVITACIONES.md](INVITACIONES.md).
2. **Desplegar el Worker** desde `D:\DnD_Aid\repo\backend` con `npx wrangler deploy`.
3. **Opcional: crear el *bucket*** `dnd-custom-aid-media`. Pasos en [IMAGENES_FUERA_DE_KV.md](IMAGENES_FUERA_DE_KV.md).

No compartas tokens ni cadenas de conexión: para avisar que quedó listo basta la línea final del despliegue.

## Ventana de QA

Ventana: artefacto **«QA Base DM preqa.7»** — https://claude.ai/artifact/THbzvy3hmcJPMrZLes13Ec — 41 pruebas, con el formato acordado:

- marcas **Bien · Bien, pero no lo esperado · En parte · Falla · No aplica**;
- «Comentario» y «Mis comentarios adicionales» en cada prueba;
- comentario general al final, y limpiar marcas por prueba, por sección y de todo.

Incluye las pruebas de preqa.6 que nunca se hicieron, y una sección **D · Diseño** para la conversación sobre el aspecto.
