# Recorrido real en Windows, 03-12-2026

El propietario autorizó usar su pantalla («puedes hacer tu, tus pruebas en Windows, ahora»). Esto cubre lo construido en las veinte pasadas del 03-12-2026, que todavía **no** está en la candidata `0.7.0-preqa.6`.

- **Binario:** la distribución de Windows construida desde `feature/dm-ux-redesign` (commit `83b533f8`), no una candidata publicada.
- **Datos:** carpeta aparte `D:\DnD_Aid\datos_de_prueba_dic`, con `scripts/qa_real_app.py win-start --data`. La App mostró «DATOS DE PRUEBA» y se entró con «Seguir sin cuenta».
- **Al cerrar:** `win-stop` confirmó que **la carpeta real del propietario no cambió**.
- **Capturas:** `D:\DnD_Aid\APKs\QA 0.7.0-preqa.6\verificacion\windows-dic` (31 imágenes). No entran al repositorio.

## Resultado por prueba

| # | Prueba | Resultado |
| --- | --- | --- |
| W1 | Abrir con datos de prueba y crear dos campañas | VISTO FUNCIONANDO |
| W2 | «Duplicar» un PNJ | VISTO FUNCIONANDO: mensaje «Se creó “Barek Surn (copia)”», la lista pasó a PNJ (2) sin recargar nada a mano |
| W3 | «Copiar a otra campaña…» | VISTO FUNCIONANDO: el menú ofreció solo la otra campaña; en la base, la copia quedó en «Serpiente Vieja» con su procedencia |
| W4 | Crear un reloj de campaña | VISTO FUNCIONANDO: quedó como contenido de la campaña (`clock_payload`), no en los ajustes del equipo |
| W5 | Mover el reloj (+1, +1) | VISTO FUNCIONANDO: `filled` pasó a 2 en la base |
| W6 | Borrar un reloj (✕) | VISTO FUNCIONANDO: quedó con su lápida, como el resto de lo borrado |
| W7 | «Está por pasar» en el Escritorio | VISTO FUNCIONANDO: «El ritual avanza 2/4» |
| W8 | PV temporales | VISTO FUNCIONANDO: con 5 temporales, un golpe de 8 dejó 27/30 (el escudo se comió 5) |
| W9 | Aviso de concentración | VISTO FUNCIONANDO: «Ogro del taller estaba concentrada: salvación de Constitución CD 10.» con «Listo» |
| W10 | Qué hace un estado | VISTO FUNCIONANDO: «Paralizado» con el texto del SRD y «SRD 5.1, CC BY 4.0» |
| W11 | «Registro» del combate | VISTO FUNCIONANDO: dos líneas, cada una con su ronda |
| W12 | Guardar el registro en las notas al terminar | VISTO FUNCIONANDO: la casilla venía marcada y la nota quedó en la campaña con las dos líneas |
| W13 | Buscar en las notas | VISTO FUNCIONANDO: filtra, y sin resultados dice «Ninguna nota dice «dragon».» |
| W14 | Borrar una nota | VISTO (el botón está en cada nota; el borrado se probó en la mesa de relojes y en las pruebas automáticas) |
| W15 | Mesa «🔎 Buscar» en Windows | VISTO FUNCIONANDO: «2 resultado(s)» con su familia, y la ficha se lee al lado |

**Sin fallas.** Lo único que anoto, y no es un defecto de esta pasada: el aviso de concentración dice «estaba concentrada» en femenino para cualquier criatura.

## Lo que este recorrido no cubre

- El dungeon con zonas recorridas (W del plano): necesita un dungeon preparado con zonas, que no armé en esta pasada.
- Enviar handouts en bloque: necesita imágenes cargadas.
- «Ahora está en…» de la Mesa de Escena: necesita lugares preparados.
- Todo lo que necesita servidor (invitaciones, sincronizar de verdad) sigue esperando el despliegue del Worker.

Esas cuatro quedan para el recorrido de la próxima candidata.
