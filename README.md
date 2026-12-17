# Manhunt GPT para Paper 26.4

Versión 1.0.1 · Java 25 · API de Paper 26.4 build 70 alfa · EPL-2.0

Reimplementación en Java de [Manhunt GPT de Enderman78908](https://www.curseforge.com/minecraft/data-packs/manhunt-datapack/files/7702496). El archivo de referencia publicado el 2 de marzo de 2026 es para Minecraft 1.21.11. El plugin funciona por su cuenta y no invoca funciones del datapack.

## Descargas

- [Plugin ManhuntGPT 1.0.1 (.jar)](downloads/v1.0.1/ManhuntGPT-1.0.1.jar) — versión actual para Paper 26.4.
- [Código fuente 1.0.1 (.zip)](downloads/v1.0.1/ManhuntGPT-Fuentes-1.0.1.zip).
- [Plugin ManhuntGPT 1.0.0 (.jar)](downloads/v1.0.0/ManhuntGPT-1.0.0.jar) — para Paper 26.4.
- [Código fuente 1.0.0 (.zip)](downloads/v1.0.0/ManhuntGPT-Fuentes-1.0.0.zip) — archivo original del código fuente del plugin.
- [Datapack original 1.21.11 (.zip)](datapack/ManhuntGPT-Original-1.21.11.zip) — versión histórica para Minecraft 1.21.11, independiente del plugin.

## Estructura del repositorio

| Ruta | Contenido |
| --- | --- |
| `src/main/java/` | Código fuente Java del plugin. |
| `src/main/resources/` | Configuración y descriptor de Paper. |
| `pruebas/` | Pruebas de compilación y simulación. |
| `compilar.sh` | Script de compilación para Linux. |
| `downloads/v1.0.1/` | JAR compilado y archivo ZIP de fuentes de la versión actual. |
| `downloads/v1.0.0/` | Versión anterior, conservada para volver atrás. |
| `datapack/1.21.11/` | Contenido del datapack original sin modificar. |
| `datapack/ManhuntGPT-Original-1.21.11.zip` | ZIP original sin modificar. |
| `LICENSE` | Licencia EPL-2.0. |

## Instalación

1. Usá un servidor Paper dedicado a Manhunt, con PvP, Nether y End habilitados y en modo supervivencia. Si usás Velocity, instalalo en el servidor de la modalidad. Los jugadores no necesitan mods.
2. Con el servidor apagado, hacé una copia de los mundos y sacá de la carpeta de datapacks cualquier versión previa de Manhunt. Copiá solo el JAR del plugin a `plugins/`.
3. Iniciá el servidor y revisá `plugins/ManhuntGPT/config.yml`. Reiniciá después de cambiarlo. No hace falta ejecutar funciones de inicialización.
4. Si querés ocultar las posiciones que muestra la barra localizadora de Minecraft, desactivala en la configuración de tu partida. El plugin no cambia las reglas globales.

**El inicio borra permanentemente los inventarios y avances de los participantes por defecto.** Esto también afecta la armadura y la mano secundaria. Una cancelación posterior al borrado no restaura los datos. Para conservarlos, configurá `borrar-inventarios: false` y `reiniciar-avances: false` antes de jugar. El plugin limpia efectos al iniciar y terminar, recupera salud y comida al asignar roles, y no cambia el terreno ni los cofres del Overworld o del Nether. **Por defecto se reinicia todo el End al comenzar cada partida confirmada** (`reiniciar-end: true`): se teletransporta al grupo fuera de la dimensión, se descarga y archiva únicamente el End vanilla y se vuelve a crear con el mismo nombre, semilla y clave `minecraft:the_end`. Se regeneran terreno, ciudades, cofres, islas, entidades, cristales, portales y batalla del dragón. Los cambios de jugadores en el End no pasan a la ronda siguiente. No borra inventarios ni avances si falla este reinicio. Si hay espectadores u otros jugadores en el End, cancela el inicio antes de efectuar el cambio. Las copias completas del End anterior quedan en `<level-name>/manhunt-end-backups/`; revisá el espacio que ocupan y borrá manualmente las copias que ya no necesites con el servidor apagado. No se toca ninguna otra dimensión ni el datapack histórico. Para conservar el End entre partidas, configurá `reiniciar-end: false`.

Además, para la meta 3, la opción `revivir-dragon: true` (predeterminada, incluso al actualizar desde 1.0.0) inicia la resurrección normal del dragón cuando un participante llega al End y el dragón ya está derrotado. No exige cristales, OP ni comandos; no reinicia un dragón vivo ni interrumpe una resurrección que ya está en curso. Si el corredor mata al dragón, se respeta la victoria y no se cierra inmediatamente el portal de salida: la próxima partida regenerará el End al empezar (o, con el reinicio completo deshabilitado, activará la resurrección al llegar). Si lo mata un cazador y la ronda sigue, el dragón podrá reaparecer durante la misma partida. Desactivá esta función con `revivir-dragon: false` en config.yml.

## Jugar

| Comando | Acción |
| --- | --- |
| `/mh goal 1` | Gana el corredor al entrar al Nether. |
| `/mh goal 2` | Gana al entrar al End. Es la meta inicial. |
| `/mh goal 3` | Gana si el servidor le atribuye la muerte del dragón. |
| `/mh start` | Propone una partida para los jugadores vivos conectados en ese servidor, excepto espectadores. Mínimo dos. |
| `/mh listo` | Confirma la participación y el reinicio de datos. Lo escribe cada participante, incluido el organizador. |
| `/mh cancelar` | Cancela una propuesta pendiente. Si se agota el plazo de 60 segundos, se cancela sola. |
| `/mh estado` | Consulta la fase, la meta y el corredor si ya fue elegido. |
| `/mh brujula` | Recupera el rastreador si sos cazador y tenés lugar. |
| `/mh stop` | Detiene la partida. Requiere manhunt.admin, disponible para OP por defecto. |

También se puede usar `/manhunt`. Los permisos `manhunt.start` y `manhunt.goal` están habilitados para todos por defecto, incluso jugadores sin OP; no hace falta configurarlos en LuckPerms. Si existe una denegación explícita de un plugin de permisos, se respeta. Se mantiene la confirmación del grupo para evitar borrados de progreso accidentales. Con `triggers: true`, el plugin registra o reutiliza los objetivos de tipo trigger `mh_goal` y `mh_start` del marcador principal. Se conservan `/trigger mh_goal set 2` y `/trigger mh_start`. Si ya los usa otro sistema, desactivá esta opción.

## Desarrollo de la partida

- La meta se fija al proponer la partida. Quienes entren más tarde no se añaden a la ronda. La instalación está pensada para un servidor dedicado, sin aislamiento de espectadores externos ni de otros mundos del mismo servidor.
- Tras la confirmación, espera 10 ticks y busca terreno en el Overworld dentro del borde y de un cuadrado de ±1.000.000 de bloques junto al origen (configurable). La carga de chunks es asíncrona. Si falla la búsqueda, cancela antes del borrado.
- Se prepara a los participantes antes de teletransportarlos al mismo sitio, uno por tick, sin pasar por las coordenadas 0, 70, 0. Una vez que todos están fuera del End, se regenera esa dimensión y después se borran inventarios y avances si están habilitados. Tras tres segundos, elige un corredor al azar. La ventaja inicial es de 400 ticks, equivalentes a 20 segundos a 20 TPS. Los cazadores no pueden desplazarse, saltar, atacar ni romper bloques durante ese lapso.
- Cada cazador recibe una brújula en la novena posición de la barra rápida si está libre. Se actualiza cada 10 ticks. En el mismo mundo apunta al corredor. En otro, apunta a la última salida que el corredor usó en el mundo del cazador. Si no hay una salida registrada indica «Sin rastro». No se modifica el spawn global.
- Los cazadores pueden morir y reaparecer en la zona de inicio con brújula. Si la columna deja de ser segura se busca una cercana en el mismo chunk. Cuando no hay ninguna se conserva el destino de reaparición normal. El plugin no sobrescribe la cama de cada jugador.
- Si el corredor muere por cualquier causa, ganan los cazadores. Si se desconecta, la partida se cancela. Los cazadores pueden reconectarse. Las partidas no se guardan entre reinicios.
- Para reproducir el inicio inmediato del datapack, cambiá `confirmacion: false`. Con el borrado activo, restringí el permiso de inicio a personas de confianza.

## Compilar en Debian

Con JDK 25 en el PATH y la carpeta libraries de una instalación de Paper 26.4 build 70 ya preparada, ejecutá desde el directorio del proyecto:

```bash
bash compilar.sh /ruta/absoluta/al/servidor/libraries
```

El script solo lee las dependencias y genera el JAR en el directorio del proyecto. No instala nada en el servidor. Los archivos de configuración y comandos están en `src/main/resources/`. El código incluye las reglas en Round.java, el rastreador en Tracker.java, el reinicio seguro de la dimensión en EndReset.java y la integración con Paper en Manhunt.java.

## Verificación y límites

- Se compiló con JDK 25 contra paper-api 26.4.build.70-alpha. CheckPaper.java usó el lector de plugins de la distribución Paper 26.4 build 70 para comprobar la versión, la clase principal, el descriptor, la configuración y los 21 manejadores de eventos.
- Smoke.java ejecutó partidas simuladas de dos jugadores con MockBukkit v26.3 4.134.1 y su API 26.3 de prueba. Se comprobaron la cancelación sin borrar, la limpieza de inventario, el teletransporte, el bloqueo y la liberación, el seguimiento, la reaparición, las tres metas, la derrota por muerte y la desconexión. También se verificaron los permisos de jugadores sin OP, el interruptor de resurrección, la reutilización del dragón derrotado, la protección frente a duplicados y que no se active fuera de una ronda de meta 3. Se usan aserciones Java habilitadas con -ea. El simulador sustituye la carga de terreno y el mantenimiento de chunks, no contiene avances y no implementa los triggers. Estas pruebas no se empaquetan en el JAR.
- EndResetPaper.java ejecutó dos reinicios consecutivos sobre una instancia descartable de Paper 26.4 build 70 real. Verificó la estructura de directorios de la dimensión, la nueva UUID, el mismo nombre, clave y semilla, el nuevo estado de la batalla, la regeneración de un bloque modificado, la conservación de Overworld/Nether y la copia del End anterior. También verificó que se rechazara el reinicio de Overworld y una descarga del End cancelada por otro plugin.
- Falta una partida completa en vivo con dos cuentas y comprobar visualmente la ceremonia de resurrección en un End real (la integración de la resurrección durante la ronda se simuló). Para comprobarla usá un mundo descartable con dos cuentas, obtené un avance y un objeto, seleccioná la meta con el trigger y verificá que solo se reinicien después de las confirmaciones. Comprobá la aguja antes y después de que el corredor cruce un portal, la reaparición de un cazador y la victoria de cada bando.
- Para restaurar un End archivado, detené Paper, mové la dimensión actual (`<level-name>/dimensions/minecraft/the_end`) fuera de `dimensions` y mové la copia elegida de `<level-name>/manhunt-end-backups/` a la ruta exacta de la dimensión. No lo hagas con Paper encendido. Para retirar el plugin, detené Paper y sacá el JAR. Los objetivos del marcador pueden permanecer y el terreno generado se conserva. Para recuperar progreso borrado necesitás la copia previa.

## Procedencia

La versión original se identifica con el archivo 7702496 del proyecto 1409775 de CurseForge. SHA-256 del ZIP publicado: `4e2b944709e82d1c3b8a1aad9cf49e732b9b9550176152c11b8c9d25ae980ed6`. Se incluye el texto de la licencia en LICENSE. Distribuí el código fuente junto al plugin si lo compartís.
