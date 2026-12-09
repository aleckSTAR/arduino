#include <SoftwareSerial.h>

// --- MÓDULO BLUETOOTH (Pin 6 = TXD del módulo, Pin 7 = RXD del módulo) ---
// En SoftwareSerial(rxPin, txPin): el Arduino recibe por 6 y transmite por 7
SoftwareSerial btSerial(6, 7);

// --- SEGURIDAD (handshake con la app Android) ---
const char* CLAVE_SECRETA = "SIMON2026";
bool autenticado = false;

// --- MELODÍA DE INICIO: "ONE" DE METALLICA (SOLO LA RÁFAGA PESADA INICIAL) ---
const int melodiaNotas[] = {
  // Ráfagas de ametralladora y golpes de guitarra pesada
  82, 82, 82, 82, 82, 82, 165, 175,
  82, 82, 82, 82, 82, 82, 165, 196,
  82, 82, 82, 82, 82, 82, 165, 175,
  82, 82, 82, 82, 82, 82, 196, 175
};

const int melodiaDuraciones[] = {
  80, 80, 80, 80, 80, 80, 250, 250,
  80, 80, 80, 80, 80, 80, 250, 250,
  80, 80, 80, 80, 80, 80, 250, 250,
  80, 80, 80, 80, 80, 80, 250, 250
};

const int melodiaLongitud = 32;

// --- DEFINICIÓN DE PINES ---
const int btnAzul = 2;
const int btnAmarillo = 3;
const int btnVerde = 4;
const int btnRojo = 5;

const int ledAzul = 8;
const int ledAmarillo = 9;
const int ledVerde = 10;
const int ledRojo = 11;

const int buzzer = 12;

// --- VARIABLES DEL JUEGO ---
const int MAX_NIVEL = 100;
int secuencia[MAX_NIVEL];
int nivel = 1;
int pasoUsuario = 0;

// --- CONTROL REMOTO Y DIFICULTAD ---
// Dificultad: 1 = Normal, 2 = Dificil, 3 = Extremo
int dificultad = 2;
int velocidadLed = 400;
int velocidadPausa = 150;
unsigned long tiempoLimiteMs = 4000; // 0 = sin limite
bool juegoActivo = false;

void setup() {
  // Iniciar comunicación Bluetooth (9600 baudios es el estándar en módulos HC-05 / HC-06)
  btSerial.begin(9600);

  // Configurar botones como entrada con resistencia pull-up interna
  pinMode(btnAzul, INPUT_PULLUP);
  pinMode(btnAmarillo, INPUT_PULLUP);
  pinMode(btnVerde, INPUT_PULLUP);
  pinMode(btnRojo, INPUT_PULLUP);

  // Configurar LEDs y buzzer como salidas
  pinMode(ledAzul, OUTPUT);
  pinMode(ledAmarillo, OUTPUT);
  pinMode(ledVerde, OUTPUT);
  pinMode(ledRojo, OUTPUT);
  pinMode(buzzer, OUTPUT);

  // Inicializar generador aleatorio
  randomSeed(analogRead(A0));
  generarSecuenciaBase();
  ajustarVelocidad();

  // Reproducir la intro pesada sincronizada con las luces al encender
  melodiaInicio();
  delay(1000);
}

void generarSecuenciaBase() {
  int ledsDisponibles[] = {ledRojo, ledVerde, ledAmarillo, ledAzul};
  for (int i = 0; i < MAX_NIVEL; i++) {
    secuencia[i] = ledsDisponibles[random(0, 4)];
  }
}

void loop() {
  // Revisar si llega algún comando por Bluetooth
  procesarBluetooth();

  if (!juegoActivo) {
    delay(50);
    return;
  }

  ajustarVelocidad();

  // Guardamos un color aleatorio en la secuencia del nivel actual
  int ledsDisponibles[] = {ledRojo, ledVerde, ledAmarillo, ledAzul};
  secuencia[nivel - 1] = ledsDisponibles[random(0, 4)];

  // Mostramos la secuencia acumulada al jugador
  mostrarSecuencia();

  // Esperamos a que el usuario repita la secuencia
  pasoUsuario = 0;
  bool victoria = true;
  unsigned long inicioPaso = millis();

  while (pasoUsuario < nivel) {
    procesarBluetooth();
    if (!juegoActivo) return;

    if (tiempoLimiteMs > 0 && (millis() - inicioPaso >= tiempoLimiteMs)) {
      victoria = false;
      btSerial.println(F("TIMEOUT"));
      break;
    }

    int botonPresionado = leerBotones();

    if (botonPresionado != 0) {
      // Antirrebote rápido
      delay(20);
      botonPresionado = leerBotones();
      if (botonPresionado == 0) continue;

      // Feedback visual/sonoro de la pulsación del usuario
      encenderLedPulsado(botonPresionado, 180);

      // Verificamos si el botón presionado corresponde al LED correcto
      int ledCorrespondiente = obtenerLedCorrespondiente(botonPresionado);

      if (ledCorrespondiente == secuencia[pasoUsuario]) {
        pasoUsuario++;
        inicioPaso = millis();
      } else {
        victoria = false;
        break;
      }

      // Esperamos a que el usuario suelte el botón antes de seguir leyendo
      esperarSoltar();
    }
  }

  // --- COMPROBACIÓN DE RONDA ---
  if (victoria) {
    secuenciaCorrecta();
    btSerial.print(F("RONDA_OK:"));
    btSerial.println(nivel);
    nivel++;
    if (nivel > MAX_NIVEL) nivel = MAX_NIVEL;
    ajustarVelocidad();
    enviarNivel();
  } else {
    secuenciaIncorrecta();
    btSerial.print(F("PERDISTE:"));
    btSerial.println(nivel);
    nivel = 1;
    juegoActivo = false;
    ajustarVelocidad();
    enviarNivel();
  }

  delay(500);
}

// --- LECTURA DE COMANDOS POR BLUETOOTH (terminados en \n) ---
void procesarBluetooth() {
  if (btSerial.available() <= 0) return;

  String linea = btSerial.readStringUntil('\n');
  linea.trim();
  if (linea.length() == 0) return;

  // --- Autenticacion ---
  if (linea.startsWith("AUTH:")) {
    String clave = linea.substring(5);
    if (clave == CLAVE_SECRETA) {
      autenticado = true;
      btSerial.println(F("AUTH:OK"));
    } else {
      autenticado = false;
      btSerial.println(F("AUTH:FAIL"));
    }
    return;
  }

  // Permitir comandos directos de prueba ('m'/'M', 'r'/'R') o exigir AUTH para el resto
  char cmd = linea.charAt(0);
  if (!autenticado && cmd != 'm' && cmd != 'M' && cmd != 'r' && cmd != 'R') {
    btSerial.println(F("ERROR:AUTH"));
    return;
  }

  switch (cmd) {
    case 'G': case 'g':
      generarSecuenciaBase();
      btSerial.println(F("START"));
      melodiaInicio();
      juegoActivo = true;
      break;

    case 'M': case 'm':
      melodiaInicio();
      break;

    case 'R': case 'r':
      nivel = 1;
      generarSecuenciaBase();
      ajustarVelocidad();
      juegoActivo = false;
      btSerial.println(F("RESET"));
      enviarNivel();
      break;

    case '+':
      nivel++;
      if (nivel > MAX_NIVEL) nivel = MAX_NIVEL;
      ajustarVelocidad();
      enviarNivel();
      break;

    case '-':
      nivel--;
      if (nivel < 1) nivel = 1;
      ajustarVelocidad();
      enviarNivel();
      break;

    case 'L': case 'l': {
      int n = linea.substring(1).toInt();
      if (n >= 1 && n <= MAX_NIVEL) {
        nivel = n;
        ajustarVelocidad();
      }
      enviarNivel();
      break;
    }

    case 'D': case 'd': {
      int d = linea.substring(1).toInt();
      if (d >= 1 && d <= 3) {
        dificultad = d;
        ajustarVelocidad();
      }
      btSerial.print(F("DIFICULTAD:"));
      btSerial.println(dificultad);
      break;
    }
  }
}

void ajustarVelocidad() {
  if (dificultad == 1) {
    // Normal: velocidad clasica sin limite de tiempo
    velocidadLed = map(nivel, 1, MAX_NIVEL, 600, 120);
    velocidadPausa = velocidadLed / 2;
    tiempoLimiteMs = 0;
  } else if (dificultad == 2) {
    // Dificil: luces mas rapidas y 4 segundos por pulsacion
    velocidadLed = map(nivel, 1, MAX_NIVEL, 400, 70);
    velocidadPausa = velocidadLed / 3;
    tiempoLimiteMs = 4000;
  } else {
    // Extremo: muy rapido y 2.5 segundos por pulsacion
    velocidadLed = map(nivel, 1, MAX_NIVEL, 260, 45);
    velocidadPausa = velocidadLed / 3;
    tiempoLimiteMs = 2500;
  }
}

void enviarNivel() {
  btSerial.print(F("NIVEL:"));
  btSerial.println(nivel);
}

// --- REPRODUCIR LA MELODÍA DE INICIO ---
void melodiaInicio() {
  for (int i = 0; i < melodiaLongitud; i++) {
    int ledActual;
    int resto = i % 4;
    if (resto == 0) ledActual = ledRojo;
    else if (resto == 1) ledActual = ledVerde;
    else if (resto == 2) ledActual = ledAmarillo;
    else ledActual = ledAzul;

    digitalWrite(ledActual, HIGH);
    tone(buzzer, melodiaNotas[i]);

    delay(melodiaDuraciones[i] * 0.85);

    noTone(buzzer);
    digitalWrite(ledActual, LOW);

    // Pausa ultra corta en las ráfagas para que suene cortante como la batería
    if (i % 8 < 6) {
      delay(20);
    } else {
      delay(45);
    }
  }
}

// --- MOSTRAR LA SECUENCIA DE LUCES ---
void mostrarSecuencia() {
  delay(500);
  for (int i = 0; i < nivel; i++) {
    encenderLedSecuencia(secuencia[i], velocidadLed);
    delay(velocidadPausa);
  }
}

// --- ENCENDER LED DURANTE LA SECUENCIA ---
void encenderLedSecuencia(int pinLed, int duracion) {
  digitalWrite(pinLed, HIGH);
  int frecuenciaTono = 300;
  if (pinLed == ledRojo) frecuenciaTono = 200;
  else if (pinLed == ledVerde) frecuenciaTono = 300;
  else if (pinLed == ledAmarillo) frecuenciaTono = 400;
  else if (pinLed == ledAzul) frecuenciaTono = 500;

  tone(buzzer, frecuenciaTono);
  delay(duracion);
  digitalWrite(pinLed, LOW);
  noTone(buzzer);
}

// --- ENCENDER LED CUANDO EL USUARIO PRESIONA ---
void encenderLedPulsado(int pinBoton, int duracion) {
  int pinLedAsociado = obtenerLedCorrespondiente(pinBoton);
  digitalWrite(pinLedAsociado, HIGH);

  int frecuenciaTono = 300;
  if (pinBoton == btnRojo) frecuenciaTono = 200;
  else if (pinBoton == btnVerde) frecuenciaTono = 300;
  else if (pinBoton == btnAmarillo) frecuenciaTono = 400;
  else if (pinBoton == btnAzul) frecuenciaTono = 500;

  tone(buzzer, frecuenciaTono);
  delay(duracion);
  digitalWrite(pinLedAsociado, LOW);
  noTone(buzzer);
}

// --- MAPEO DE BOTÓN A SU LED CORRESPONDIENTE ---
int obtenerLedCorrespondiente(int pinBoton) {
  if (pinBoton == btnRojo) return ledRojo;
  if (pinBoton == btnVerde) return ledVerde;
  if (pinBoton == btnAmarillo) return ledAmarillo;
  if (pinBoton == btnAzul) return ledAzul;
  return 0;
}

// --- LECTURA DE ESTADO DE LOS BOTONES ---
int leerBotones() {
  if (digitalRead(btnRojo) == LOW) return btnRojo;
  if (digitalRead(btnVerde) == LOW) return btnVerde;
  if (digitalRead(btnAmarillo) == LOW) return btnAmarillo;
  if (digitalRead(btnAzul) == LOW) return btnAzul;
  return 0;
}

// --- ESPERAR A QUE SE SUELTE EL BOTÓN ---
void esperarSoltar() {
  while (leerBotones() != 0) {
    delay(10);
  }
}

// --- EFECTO DE ACIERTO DE RONDA ---
void secuenciaCorrecta() {
  digitalWrite(ledRojo, HIGH);
  digitalWrite(ledVerde, HIGH);
  digitalWrite(ledAmarillo, HIGH);
  digitalWrite(ledAzul, HIGH);
  tone(buzzer, 800);
  delay(300);
  digitalWrite(ledRojo, LOW);
  digitalWrite(ledVerde, LOW);
  digitalWrite(ledAmarillo, LOW);
  digitalWrite(ledAzul, LOW);
  noTone(buzzer);
}

// --- EFECTO DE DERROTA (GAME OVER) ---
void secuenciaIncorrecta() {
  for (int i = 0; i < 3; i++) {
    digitalWrite(ledRojo, HIGH);
    digitalWrite(ledVerde, HIGH);
    digitalWrite(ledAmarillo, HIGH);
    digitalWrite(ledAzul, HIGH);
    tone(buzzer, 120);
    delay(150);
    digitalWrite(ledRojo, LOW);
    digitalWrite(ledVerde, LOW);
    digitalWrite(ledAmarillo, LOW);
    digitalWrite(ledAzul, LOW);
    noTone(buzzer);
    delay(150);
  }
}
