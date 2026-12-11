# Voice Death 1.2 — HÍBRIDO (NeoForge 1.21.1)

Un solo .jar que funciona de dos maneras:

| Dónde lo instalas | Qué pasa |
|---|---|
| Solo en el PC de cada jugador (p. ej. servidor Aternos sin el mod) | Modo LOCAL: cada PC lanza sus retos. Para morir en un servidor, el jugador debe ser operador (/kill). En un mundo local no hace falta. |
| En el PC de los jugadores Y en el servidor | Modo SERVIDOR: retos sincronizados para todos, frase distinta por jugador, muerte sin ser operador, escudos y recompensas controlados por el servidor, marcador "Muertes por voz" en pantalla y registro en la carpeta del mundo. |

El modo se elige solo: si el servidor tiene el mod, avisa al cliente al entrar. Los canales de red son opcionales,
así que el mismo .jar no rompe nada en servidores que no lo tengan.

## Reconocimiento de voz: GRATIS, OFFLINE y sin límites (Vosk)
- Al compilar, Gradle descarga el motor Vosk y el modelo de español (~40 MB) y los mete dentro del .jar (~60 MB).
- Si no había internet al compilar, el mod los descarga solo la primera vez que se juega.
- Opcional: `engine = "deepgram"` en la config del cliente (online, necesita API key).

## Compilar (Java 21)
    ./gradlew build        (Windows: gradlew.bat build)
El .jar queda en build/libs/voicedeath-1.0.0.jar.
OJO: no pude compilarlo ni probarlo en mi entorno; si da errores, pégamelos (o logs/latest.log).

## Retos
Di tu frase · Minuto de silencio · Repite una palabra x3 · ¡Grita! · Cuenta del 1 al 10 ·
Nombra el objeto de tu mano (solo modo local, desactivado por defecto).

## Configuración
- Cliente: config/voicedeath-client.toml (motor, micrófono, HUD, sonidos, insultos; en modo local también retos y recompensas).
- Servidor: <mundo>/serverconfig/voicedeath-server.toml (tiempos, frases, palabras, recompensas, escudos, marcador).
- Los insultos SIEMPRE los vigila el cliente (es quien oye el micrófono).

## Extras
HUD con micrófono/volumen/escudos y barra de tiempo, sonidos, recompensas, escudos de voz, registro de muertes.
Comandos de cliente: /voicedeath test | challenge [tipo] | deaths | status

## Aternos
Según el soporte de Aternos, solo se pueden instalar mods de su biblioteca, así que este mod normalmente irá en modo LOCAL
(en el servidor pon NeoForge 1.21.1 + FallingTree; el mod, solo en los PCs, y los jugadores como operadores).
Si consigues subirlo al servidor, el modo SERVIDOR se activa solo.
