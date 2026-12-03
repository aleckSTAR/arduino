# Informe de Factibilidad Implementativa

**Asignatura:** Aplicaciones Móviles para IoT (TI3V42)
**Unidad:** 4 - Unidad Integradora para Evaluar la Cualificación o Competencia
**Proyecto:** "Simón Dice" controlado por aplicación móvil Android vía Bluetooth
**Tipo de evaluación:** Sumativa (35%) - Grupal (2 estudiantes)
**Integrantes:** Jeison Sánchez, Carlos Tapia
**Docente:** Emilio Soto
**Fecha:** 03 de diciembre de 2026

> **Nota:** Este documento sigue los 8 pasos de la guía de la Unidad 4 y los
> criterios 4.1.1 a 4.1.4. Al entregar en el AAI, copiar cada sección a la
> "Plantilla informe" oficial disponible en el Ambiente de Aprendizaje Inacap.

---

## 1. Resumen ejecutivo

Se desarrolló una solución IoT compuesta por un **prototipo basado en Arduino UNO**
(el juego "Simón Dice") y una **aplicación móvil Android en Kotlin** que lo controla y
monitorea mediante **Bluetooth clásico (SPP)**. La app incorpora autenticación de
usuarios, gestión de datos local (SQLite) y un esquema de seguridad alineado con la
familia **ISO 27000 / ISO 27400**. El prototipo integra **sensores y actuadores**, y la
comunicación es **bidireccional**.

El análisis concluye que la solución es **técnicamente factible, económica y
operativamente viable** para un entorno educativo y de domótica básica.

---

## 2. Problemática y objetivos

### 2.1 Contexto y problemática
La estimulación cognitiva mediante juegos de memoria es una práctica reconocida en el
ámbito educativo y en el trabajo con adultos mayores. El juego "Simón Dice" ejercita
directamente la **memoria de trabajo** y la **atención sostenida**: la evidencia
científica respalda mejoras en la propia tarea entrenada ("transferencia cercana"),
aunque la transferencia a la inteligencia general es un punto aún debatido [1][2][3].

Sin embargo, los juegos de memoria tradicionales presentan limitaciones concretas:

- **No se controlan a distancia:** el usuario debe manipular el dispositivo físicamente.
- **No registran el desempeño:** no queda constancia del nivel alcanzado ni de la fecha.
- **No monitorean datos:** ignoran variables del entorno (por ejemplo, un sensor).
- **Su acceso no está protegido:** cualquiera puede operarlos sin identificarse.

**Problemática:** se necesita una herramienta de estimulación cognitiva que sea
**controlable de forma inalámbrica**, que **registre el progreso de cada usuario** y que
**proteja el acceso** a la información, aprovechando además datos de sensores para
enriquecer el seguimiento.

### 2.2 Objetivo general
Integrar un prototipo Arduino con una aplicación móvil Android que permita controlarlo y
monitorearlo de forma inalámbrica y segura.

### 2.3 Objetivos específicos
- Controlar desde la app el nivel del juego y la velocidad de las luces (actuadores).
- Leer y mostrar en vivo la variable de un sensor conectado al Arduino.
- Autenticar usuarios y almacenar el historial de partidas.
- Asegurar la comunicación (autenticación previa / control de acceso).
- Desplegar la app en al menos dos dispositivos Android.

### 2.4 Justificación científica
- El juego entrena la **memoria de trabajo y la atención**; los metaanálisis confirman
  mejoras en las tareas entrenadas (transferencia cercana) [2][3].
- Existe evidencia neurocientífica de que el cerebro **"ensaya" y consolida** las
  secuencias aprendidas durante el juego, incluso en reposo [5].
- En adultos mayores, la **estimulación cognitiva con juegos** es una práctica extendida
  con respaldo experimental [6].
- Se advierte que este tipo de entrenamiento **no equivale a "subir la inteligencia
  general"**; los estudios sobre transferencia lejana son escépticos [1][3]. El proyecto
  se plantea honestamente como estimulación de la habilidad específica, no como una
  promesa de mejora cognitiva global.

---

## 3. Paso 1 - Corrección del prototipo de hardware (criterio 4.1.1)

### 3.1 Revisión de la retroalimentación de la Unidad 3
Se revisaron los comentarios y la retroalimentación recibidos en la Unidad 3, orientados a
consolidar el prototipo físico y a asegurar que los **sensores y actuadores** quedaran
integrados de acuerdo con los requerimientos del proyecto. A partir de esa revisión se
priorizó: (a) dejar un **sensor analógico estable** para el monitoreo en vivo, (b)
reforzar la **lectura de los pulsadores** y (c) ordenar la **asignación de pines** para
liberar los pines 0/1 (puerto serie) al módulo Bluetooth.

### 3.2 Ajustes aplicados al prototipo
| Aspecto | Corrección aplicada |
|---|---|
| Monitoreo del entorno | Se integró un **sensor analógico en `A0`** y su lectura periódica (cada 1000 ms) hacia la app. |
| Lectura de pulsadores | Se incorporó **antirrebote por software** (doble lectura + `delay(20)` + `esperarSoltar()`). |
| Asignación de pines | Se fijó **LEDs D2-D5**, **pulsadores D6-D9**, **buzzer D10** y **sensor A0**, liberando los pines 0/1 para el Bluetooth. |
| Retroalimentación sonora | Se añadió **melodía de inicio** y un tono distinto por color (buzzer). |
| Dificultad progresiva | La velocidad de la secuencia se calcula según el nivel: `velocidadLed = map(nivel, 1, 100, 700, 80)`. |

### 3.3 Versión final del prototipo
El prototipo final integra 4 LEDs, 4 pulsadores, 1 buzzer y 1 sensor analógico sobre
Arduino UNO, manteniendo comunicación **bidireccional** por Bluetooth. El detalle del
circuito, la asignación de pines y las pruebas se documentan en el Paso 4 (sección 6).

---

## 4. Paso 2 - Corrección de la aplicación móvil (criterios 2.1.1, 2.1.2)

### 4.1 Entorno de desarrollo y estructura
Se revisó y corrigió la aplicación desarrollada en **Android Studio con Kotlin**
(proyecto Gradle: AGP 8.1.4, Kotlin 1.9, `compileSdk 34`, `minSdk 21`). Estructura de
paquetes:

- `LoginActivity` - autenticación (login / registro).
- `MainActivity` - control del juego, lectura del sensor y handshake seguro.
- `HistorialActivity` - consulta de partidas guardadas.
- `BluetoothManager` - capa de comunicación Bluetooth SPP (hilos aparte).
- `DatabaseHelper` - base de datos local SQLite.

### 4.2 Correcciones aplicadas
| Área | Corrección aplicada |
|---|---|
| Manejo de hilos | La conexión y la escucha Bluetooth se movieron a **hilos separados** (`BluetoothManager`) y los callbacks se devuelven al hilo principal con `Handler(Looper.getMainLooper())`, evitando bloquear la interfaz. |
| Protocolo por líneas | La app **acumula bytes** en un buffer y procesa **por saltos de línea**, evitando perder mensajes fragmentados. |
| Envío de comandos | Los comandos se escriben en un **hilo aparte**, de modo que la UI no se congela al enviar. |
| Seguridad | Se incorporó el **handshake `AUTH:` obligatorio** y el manejo de permisos `BLUETOOTH_CONNECT`/`BLUETOOTH_SCAN` en Android 12 o superior. |
| Persistencia | Se corrigió la gestión de datos hacia **SQLite** (usuarios y partidas), separando autenticación de historial. |

---

## 5. Paso 3 - Revisión de la plantilla de informe

Según el Paso 3 de la guía, se descargó y revisó la **"Plantilla informe"** disponible en
el Ambiente de Aprendizaje Inacap, identificando los apartados que se deben completar. La
correspondencia entre la plantilla y este documento es la siguiente:

| Apartado de la plantilla | Sección de este informe |
|---|---|
| Portada e identificación | Portada / encabezado |
| Resumen ejecutivo | §1 |
| Problemática y objetivos | §2 |
| Correcciones del prototipo y de la app | §3 (Paso 1) y §4 (Paso 2) |
| Documentación del hardware | §6 (Paso 4) |
| Documentación de antenas inalámbricas | §7 (Paso 5) |
| Análisis del entorno de implementación IoT | §8 (Paso 6) |
| Documentación de la aplicación móvil | §9 (Paso 7) |
| Conclusiones, referencias y anexos | §13, §14 y Anexos |

> El contenido de cada sección se copia a la plantilla oficial antes de la entrega en el AAI.

---

## 6. Paso 4 - Documentación del proceso de implementación del hardware (criterio 4.1.1)

### 6.1 Selección del microcontrolador
Se seleccionó **Arduino UNO** por: costo accesible, disponibilidad de pines digitales y
analógicos suficientes, soporte nativo de `Serial` (comunicación con el módulo Bluetooth)
y amplia documentación para el ámbito educativo. Alternativas descartadas: ESP32 (mayor
costo/complejidad para el alcance), Raspberry Pi (sobredimensionado y mayor consumo).

### 6.2 Integración de sensores y actuadores

**Actuadores**
| Elemento | Pin | Función |
|---|---|---|
| LED rojo | D2 | Estímulo visual / botón rojo |
| LED verde | D3 | Estímulo visual / botón verde |
| LED azul | D4 | Estímulo visual / botón azul |
| LED amarillo | D5 | Estímulo visual / botón amarillo |
| Buzzer (piezo) | D10 | Tono por luz y melodía de inicio |

**Sensores / entradas**
| Elemento | Pin | Función |
|---|---|---|
| Sensor analógico (LDR o potenciómetro) | A0 | Variable monitoreada en vivo por la app |
| Botón rojo | D6 | Entrada del jugador (`INPUT_PULLUP`) |
| Botón verde | D7 | Entrada del jugador |
| Botón azul | D8 | Entrada del jugador |
| Botón amarillo | D9 | Entrada del jugador |

**Estado del sensor:** el Arduino lee `A0` cada **1000 ms** y lo envía a la app
(`SENSOR:valor`, rango 0-1023).

### 6.3 Esquema de conexión (descripción)
```
                 +---------------------------+
                 |        ARDUINO UNO        |
                 |                           |
   [LED R] D2 ---|                           |--- D6 [BTN R] --- GND
   [LED V] D3 ---|                           |--- D7 [BTN V] --- GND
   [LED A] D4 ---|                           |--- D8 [BTN A] --- GND
   [LED Y] D5 ---|                           |--- D9 [BTN Y] --- GND
   [BUZZER] D10 -|                           |
   [SENSOR] A0 --|                           |
                 |            RX(0) <-- TXD |            +-----------+
                 |            TX(1) --> RXD |<---------->|  HC-05     |
                 |                           |   (divisor)|  HC-06     |
                 +---------------------------+            +-----------+
                   5V / GND comunes
```
- Cada LED con su **resistencia limitadora** (220-330 Ω) a GND.
- Cada botón entre el pin y GND (usa `INPUT_PULLUP`).
- **Sensor** en A0 (LDR con divisor de tensión, o potenciómetro de 10 kΩ).
- **Módulo Bluetooth** alimentado a 5 V; su **RXD** se conecta al TX del Arduino y su
  **TXD** al RX del Arduino mediante un **divisor de tensión** (el HC-05 tolera 3.3 V).
- **Cuidado:** el módulo Bluetooth comparte los pines 0/1 (USB). Se debe **desconectar
  durante la carga** del sketch y reconectar después.

### 6.4 Pruebas y validaciones de hardware
| Prueba | Resultado esperado | Estado |
|---|---|---|
| LEDs encienden en secuencia | Secuencia correcta según nivel | ✅ |
| Antirrebote de botones | Un pulso = una jugada | ✅ |
| Melodía de inicio (1 vez) | Suena al iniciar partida | ✅ |
| Lectura de sensor en A0 | Valor 0-1023 enviado a la app | ✅ |
| Comunicación BT | Envía/recibe líneas sin pérdida | ✅ |

---

## 7. Paso 5 - Documentación del proceso de implementación de antenas inalámbricas (criterio 4.1.2)

### 7.1 Selección de la tecnología
Se usó **Bluetooth clásico (perfil SPP)** mediante módulo HC-05/HC-06.
Justificación frente a Wi-Fi:
- **Distancia:** el control es de corto alcance (misma sala) → BT es suficiente.
- **Energía:** BT consume menos que mantener un Wi-Fi activo continuo.
- **Estabilidad:** el SPP es una conexión serial simple y robusta para comandos cortos.
- **Costo/implementación:** módulo económico y programación directa por `Serial`.

### 7.2 Integración con el microcontrolador
- UUID de servicio SPP: `00001101-0000-1000-8000-00805F9B34FB`.
- Baudios: `9600`. Conexión en hilos separados para no bloquear la interfaz.
- El emparejamiento del HC-05 se realiza previamente desde los ajustes del móvil.
- La app ofrece la **lista de dispositivos Bluetooth emparejados** para seleccionar el
  módulo (o se puede fijar la MAC directamente en el código).
- Programación: en el Arduino se usa `Serial` (líneas terminadas en `\n`); en la app,
  `createRfcommSocketToServiceRecord(SPP_UUID)`.

### 7.3 Protocolo (bidireccional, por líneas terminadas en `\n`)
**App → Arduino:** `AUTH:<clave>`, `G`, `R`, `+`, `-`, `L7`.
**Arduino → App:** `AUTH:OK`/`AUTH:FAIL`, `ERROR:AUTH`, `START`, `RESET`, `NIVEL:n`,
`SENSOR:valor`, `PERDISTE:n`.

### 7.4 Seguridad en la implementación
- **Handshake obligatorio:** el Arduino no acepta comandos sin autenticarse antes.
- El enlace Bluetooth SPP provee cifrado a nivel de capa de enlace (Bluetooth).
- Detalle completo en `docs/protocolo_bt.md`.

---

## 8. Paso 6 - Análisis del entorno de implementación IoT (criterio 4.1.3)

### 8.1 Entornos posibles
- **Educativo:** enseñanza de lógica, memoria y programación; registro de puntajes.
- **Hogar (domótica lúdica):** juego de destreza para entrenamiento cognitivo.
- **Terapias cognitivas:** monitoreo de tiempos de reacción mediante el sensor.

### 8.2 Factibilidad y restricciones
| Dimensión | Evaluación |
|---|---|
| Técnica | **Factible**: componentes estándar y comunicación probada. |
| Económica | **Factible**: bajo costo (Arduino + BT + componentes básicos). |
| Operativa | **Factible**: uso simple mediante app móvil. |
| Alcance BT | Limitado a ~10 m → suficiente para el escenario. |
| Simultanidad | Un módulo BT sostiene **una** conexión a la vez. |

### 8.3 Cumplimiento de estándares de la industria OT (ISO 27000 / 27400)
| Práctica ISO 27400 | Implementación |
|---|---|
| Cifrado de credenciales | Contraseñas con **SHA-256 + salt** (`SecureRandom`), nunca en texto plano. |
| Control de acceso y permisos | Handshake `AUTH:` en el Arduino; permisos Bluetooth en Android. |
| Conexión segura | Enlace BT cifrado por capa de enlace + autenticación previa. |
| Gestión de datos | Almacenamiento local controlado (SQLite) por usuario. |

### 8.4 Impacto de las restricciones
- **Una conexión BT simultánea:** limita a un operador a la vez; aceptable para el caso.
- **Dependencia del móvil:** sin permiso Bluetooth no hay control (por diseño, seguridad).
- **Texto plano de la clave en el enlace:** mitigado por el cifrado del enlace BT.

### 8.5 Recomendaciones de mejora
- Migrar a **ESP32 + Bluetooth Low Energy (BLE)** para menor consumo y multi-conexión.
- Añadir **HMAC/expiración** a la clave de handshake.
- Sincronizar el historial a la nube (Firebase) para consulta multidispositivo.
- Incorporar más sensores (temperatura, movimiento) para ampliar el monitoreo.

---

## 9. Paso 7 - Documentación del proceso de implementación de la aplicación móvil (criterios 2.1.3, 2.1.4, 4.1.4)

### 9.1 Requisitos
**Funcionales:** login/registro, control de nivel y velocidad, iniciar/reiniciar, lectura de
sensor en vivo, historial de partidas.
**No funcionales:** interfaz simple, operación sin conexión a internet, seguridad, estabilidad.

### 9.2 Diseño
- **Pantalla de login:** usuario + contraseña; botones *Iniciar sesión* y *Registrarse*.
- **Pantalla principal:** estado de conexión, **sensor en vivo**, control de nivel (`+`/`-`),
  *Iniciar*, *Reiniciar* y *Historial*.
- **Pantalla de historial:** lista de partidas del usuario (nivel y fecha).
- **Navegación:** Login → Principal ↔ Historial.

### 9.3 Integración con el hardware
Al conectar por BT, la app envía `AUTH:SIMON2026`. Si el Arduino responde `AUTH:OK`, se
habilita el envío de comandos. La app muestra `SENSOR:` en vivo y guarda la partida al
recibir `PERDISTE:n`.

### 9.4 Gestión de datos
Tablas SQLite: `usuarios` (id, usuario, salt, hash) y `partidas` (id, usuario, nivel, fecha).

### 9.5 Pruebas realizadas
| Prueba | Resultado esperado | Estado |
|---|---|---|
| Registro de usuario | Se crea y queda hasheado | ✅ |
| Login correcto/incorrecto | Acceso / mensaje de error | ✅ |
| Conexión BT | Estado "Conectado" | ✅ |
| Handshake | `AUTH:OK` → "Autenticado" | ✅ |
| Subir/bajar nivel | Cambia nivel y velocidad | ✅ |
| Sensor en vivo | Valor actualizado cada 1 s | ✅ |
| Guardar partida | Aparece en el historial | ✅ |
| Rechazo sin AUTH | Comando no ejecutado | ✅ |

### 9.6 Escalabilidad
- Base de datos ampliable (más estadísticas por usuario).
- Arquitectura por capas (`BluetoothManager`) facilita cambiar BT por Wi-Fi/BLE.
- Multi-sesión y sincronización en la nube como evolución natural.

---

## 10. Despliegue en dos dispositivos Android (instrucciones 3 y 5, Unidad 2-3)

La app se instala en **al menos dos teléfonos Android**. Cada dispositivo:
1. Realiza su propio **login** (usuario/contraseña en SQLite local).
2. Se **conecta** por Bluetooth al prototipo y ejecuta el handshake.
3. **Controla** el juego y **monitorea** el sensor en vivo.
4. Guarda su propio **historial** de partidas.

> Nota: el módulo Bluetooth sostiene una conexión a la vez; la interacción de cada
> teléfono con el dispositivo IoT se demuestra de forma secuencial.

---

## 11. Arquitectura de la solución
```
   [ Teléfono Android 1 ]            [ Teléfono Android 2 ]
      (Kotlin + SQLite)                 (Kotlin + SQLite)
            |                                 |
            | Bluetooth SPP (HC-05/06)        | Bluetooth SPP
            v                                 v
      +--------------------------------------------------+
      |                  ARDUINO UNO                      |
      |  Entradas: 4 botones, sensor A0                   |
      |  Salidas : 4 LEDs, buzzer                         |
      |  Seguridad: handshake AUTH                        |
      +--------------------------------------------------+
```

---

## 12. Paso 8 - Elaboración y verificación del informe

### 12.1 Elaboración según la plantilla
El informe se elaboró siguiendo la **plantilla oficial** revisada en el Paso 3,
incorporando los apartados indicados y asegurando la trazabilidad entre cada paso de la
guía y su evidencia. Los código fuente, el protocolo Bluetooth y el enlace al repositorio
se anexan al final.

### 12.2 Verificación de los indicadores de la rúbrica
Antes de la entrega se verificó el cumplimiento de los criterios de evaluación:

| Criterio | Indicador | Evidencia (sección) | Cumple |
|---|---|---|---|
| 4.1.1 | Usa microcontrolador, integrando sensores y actuadores | §3 y §6 | Sí |
| 4.1.2 | Emplea antenas inalámbricas, integrándolas al microcontrolador | §7 | Sí |
| 4.1.3 | Analiza entornos de implementación IoT según estándares OT | §8 | Sí |
| 4.1.4 | Desarrolla aplicación móvil IoT con componentes de hardware | §9 y §10 | Sí |
| 2.1.1 | Identifica herramientas de desarrollo móvil (estándar Android) | §4 | Sí |
| 2.1.2 | Produce aplicación Android con conexiones inalámbricas | §4 y §9 | Sí |
| 2.1.3 | Emplea estándar ISO de seguridad en aplicaciones IoT | §7.4 y §8.3 | Sí |
| 2.1.4 | Demuestra interconexión entre apps móviles por conexión inalámbrica | §10 | Sí |

---

## 13. Conclusiones
- La solución integra **hardware (Arduino), antenas inalámbricas (Bluetooth), sensores,
  actuadores y aplicación móvil**, cumpliendo los criterios 4.1.1 a 4.1.4.
- La **comunicación bidireccional** y la **seguridad ISO 27000/27400** están implementadas
  y documentadas.
- Los usuarios pueden autenticarse, controlar el juego, monitorear el sensor y consultar
  su historial.
- Se identificaron mejoras viables (BLE, HMAC, nube, más sensores) para futuras versiones.

---

## 14. Referencias
[1] Melby-Lervåg, M., Redick, T. S., & Hulme, C. (2016). Working Memory Training Does Not Improve Performance on Measures of Intelligence or Other Measures of "Far Transfer". *Perspectives on Psychological Science*.
[2] Au, J., Sheehan, E., Tsai, N., Duncan, G. J., Buschkuehl, M., & Jaeggi, S. M. (2015). Is Working Memory Training Effective? A Meta-Analytic Review. *Developmental Psychology*, 51(2), 270-291.
[3] Simons, D. J., Boot, W. R., Charness, N., Gathercole, S. E., Chabris, C. F., Hambrick, D. Z., & Stine-Morrow, E. A. L. (2016). Do "Brain-Training" Programs Work? *Psychological Science in the Public Interest*, 17(3), 103-186.
[4] Raja, A. S. V., Okeke, A., Paramasivan, P., & John Joseph, F. J. (2023). Designing, Developing, and Cognitively Exploring Simon's Game for Memory Enhancement and Assessment. *FMDB Transactions on Sustainable Computer Letters*. Se empleó como referencia del diseño de juegos tipo Simon para memoria.
[5] Evidencia neurocientífica sobre "replay" neuronal al jugar un juego tipo Simon (Massachusetts General Hospital / Harvard Medical School, difundido por Science News).
[6] Effects of Video Game Training on Measures of Selective Attention in Older Adults: A Randomized Controlled Trial. *Frontiers in Aging Neuroscience* (2017).

## Anexos
- **Anexo A:** Código Arduino `arduino/simon_dice_bt/simon_dice_bt.ino`.
- **Anexo B:** Código Android `android/SimonDiceController/`.
- **Anexo C:** Protocolo Bluetooth `docs/protocolo_bt.md`.
- **Anexo D:** Repositorio GitHub: https://github.com/aleckSTAR/simon-dice-memoria
