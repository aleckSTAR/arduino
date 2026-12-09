# Protocolo Bluetooth: App Android <-> Arduino

La comunicacion es **bidireccional**: la app envia comandos de texto y el Arduino
responde con texto. Todas las lineas terminan en `\n` (protocolo por lineas).

## Seguridad (handshake) - ISO 27000 / 27400
Antes de aceptar cualquier comando, el Arduino exige autenticacion:

- La app envia `AUTH:SIMON2026` justo despues de conectar.
- El Arduino responde `AUTH:OK` (correcto) o `AUTH:FAIL` (clave incorrecta).
- Si llega cualquier otro comando sin autenticar, el Arduino responde `ERROR:AUTH`.
- La clave (`CLAVE_SECRETA = "SIMON2026"`) esta en `simon_dice_bt.ino` y en
  `MainActivity.kt` (`claveSecreta`); deben coincidir.

## La app envia
| Comando  | Accion |
|----------|--------|
| `AUTH:SIMON2026` | Autenticarse (handshake de seguridad) |
| `G`      | Iniciar partida |
| `R`      | Reiniciar (nivel 1, velocidad normal) |
| `+`      | Subir un nivel |
| `-`      | Bajar un nivel |
| `L7`     | Fijar nivel N (letra L + numero) |
| `D1` / `D2` / `D3` | Fijar dificultad: `1` Normal, `2` Dificil, `3` Extremo |

## El Arduino responde
| Mensaje        | Significado |
|----------------|-------------|
| `AUTH:OK`      | Autenticacion correcta |
| `AUTH:FAIL`    | Clave incorrecta |
| `ERROR:AUTH`   | Comando rechazado por falta de autenticacion |
| `START`        | Partida iniciada |
| `RESET`        | Juego reiniciado |
| `NIVEL:7`      | Nivel actual |
| `DIFICULTAD:2` | Confirmacion de dificultad activa (`1`, `2` o `3`) |
| `RONDA_OK:3`   | El jugador supero la ronda/nivel 3 (suma ronda y puntos en la app) |
| `TIMEOUT`      | Se agoto el tiempo limite para responder (en Dificil o Extremo) |
| `SENSOR:512`   | Lectura del sensor (enviada cada 1000 ms) |
| `PERDISTE:4`   | El jugador perdio en ese nivel (para guardar la partida) |

## Sensor (lectura en vivo)
- El Arduino lee un **sensor analogico en `A0`** (LDR o potenciometro).
- Cada 1000 ms envia `SENSOR:valor` (0 - 1023) y la app lo muestra en vivo.

## Detalles tecnicos
- Perfil Bluetooth clasico SPP.
- UUID: `00001101-0000-1000-8000-00805F9B34FB`
- Baudios: `9600`
- Emparejar el HC-05 / HC-06 antes desde los ajustes de Bluetooth del movil.
- La velocidad de las luces se calcula sola: `velocidadLed = map(nivel, 1, 100, 700, 80)`.
- El juego al perder reinicia a nivel 1 y la app guarda el nivel alcanzado en SQLite.
