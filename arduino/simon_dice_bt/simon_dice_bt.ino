// ============================================================================
//  SIMON DICE + control por Bluetooth (HC-05 / HC-06)
//  Incluye: sensor (A0), autenticacion por clave y protocolo por lineas.
// ============================================================================

// ===== PINES =====
const int ledRojo = 2;
const int ledVerde = 3;
const int ledAzul = 4;
const int ledAmarillo = 5;

const int btnRojo = 6;
const int btnVerde = 7;
const int btnAzul = 8;
const int btnAmarillo = 9;

const int buzzer = 10;
const int sensorLuz = A0;   // sensor (LDR o potenciometro)

// ===== SEGURIDAD =====
// La app debe enviar "AUTH:SIMON2026" antes de poder mandar comandos.
const char* CLAVE_SECRETA = "SIMON2026";
bool autenticado = false;

// ===== MELODIA DE INICIO (piezo) =====
const int melodiaNotas[]      = {523, 659, 784, 1047, 784, 1047};
const int melodiaDuraciones[] = {200, 200, 200, 300, 200, 400};
const int melodiaLongitud     = 6;

// ===== ESTADO DEL JUEGO =====
int secuencia[100];
int nivel = 1;
int pasoUsuario = 0;

// ===== CONTROL REMOTO =====
int velocidadLed = 600;
int velocidadPausa = 200;
bool juegoActivo = false;

// ===== ENVIO PERIODICO DEL SENSOR =====
unsigned long ultimoEnvioSensor = 0;
const unsigned long INTERVALO_SENSOR = 1000; // ms

void setup() {
  pinMode(ledRojo, OUTPUT);
  pinMode(ledVerde, OUTPUT);
  pinMode(ledAzul, OUTPUT);
  pinMode(ledAmarillo, OUTPUT);

  pinMode(btnRojo, INPUT_PULLUP);
  pinMode(btnVerde, INPUT_PULLUP);
  pinMode(btnAzul, INPUT_PULLUP);
  pinMode(btnAmarillo, INPUT_PULLUP);

  pinMode(buzzer, OUTPUT);

  Serial.begin(9600);
  randomSeed(analogRead(A5));
}

void loop() {
  procesarComandos();
  enviarSensorSiToca();

  if (!juegoActivo) {
    delay(50);
    return;
  }

  secuencia[nivel - 1] = random(2, 6);
  mostrarSecuencia();

  pasoUsuario = 0;
  bool victoria = true;

  while (pasoUsuario < nivel) {
    procesarComandos();
    enviarSensorSiToca();

    int botonPresionado = leerBotones();
    if (botonPresionado != 0) {
      delay(20);
      botonPresionado = leerBotones();
      if (botonPresionado == 0) continue;

      if (botonPresionado == secuencia[pasoUsuario]) {
        encenderLed(botonPresionado, 200);
        pasoUsuario++;
      } else {
        victoria = false;
        break;
      }
      esperarSoltar();
    }
  }

  if (victoria) {
    secuenciaCorrecta();
    nivel++;
    if (nivel > 100) nivel = 100;
    enviarNivel();
  } else {
    secuenciaIncorrecta();
    // Avisamos a la app en que nivel se perdio (para guardar la partida)
    Serial.print(F("PERDISTE:"));
    Serial.println(nivel);
    nivel = 1;
    enviarNivel();
  }

  delay(500);
}

// Lee ordenes completas (terminadas en \n) que llegan por Bluetooth
void procesarComandos() {
  if (Serial.available() <= 0) return;

  String linea = Serial.readStringUntil('\n');
  linea.trim();
  if (linea.length() == 0) return;

  // --- Autenticacion ---
  if (linea.startsWith("AUTH:")) {
    String clave = linea.substring(5);
    if (clave == CLAVE_SECRETA) {
      autenticado = true;
      Serial.println(F("AUTH:OK"));
    } else {
      autenticado = false;
      Serial.println(F("AUTH:FAIL"));
    }
    return;
  }

  // --- Sin autenticacion no se acepta ningun comando ---
  if (!autenticado) {
    Serial.println(F("ERROR:AUTH"));
    return;
  }

  char cmd = linea.charAt(0);
  switch (cmd) {
    case 'G': case 'g':
      Serial.println(F("START"));
      melodiaInicio();
      juegoActivo = true;
      break;

    case 'R': case 'r':
      nivel = 1;
      velocidadLed = 600;
      velocidadPausa = 200;
      juegoActivo = true;
      Serial.println(F("RESET"));
      break;

    case '+':
      nivel++;
      if (nivel > 100) nivel = 100;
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
      if (n >= 1 && n <= 100) {
        nivel = n;
        ajustarVelocidad();
      }
      enviarNivel();
      break;
    }
  }
}

// Envia la lectura del sensor cada INTERVALO_SENSOR ms
void enviarSensorSiToca() {
  if (millis() - ultimoEnvioSensor < INTERVALO_SENSOR) return;
  ultimoEnvioSensor = millis();
  int valor = analogRead(sensorLuz);
  Serial.print(F("SENSOR:"));
  Serial.println(valor);
}

// A mas nivel, menos delay => luces mas rapidas
void ajustarVelocidad() {
  velocidadLed = map(nivel, 1, 100, 700, 80);
  velocidadPausa = velocidadLed / 2;
}

void enviarNivel() {
  Serial.print(F("NIVEL:"));
  Serial.println(nivel);
}

void mostrarSecuencia() {
  delay(500);
  for (int i = 0; i < nivel; i++) {
    encenderLed(secuencia[i], velocidadLed);
    delay(velocidadPausa);
  }
}

void encenderLed(int pinLed, int duracion) {
  digitalWrite(pinLed, HIGH);
  tone(buzzer, 300 + (pinLed * 150));
  delay(duracion);
  digitalWrite(pinLed, LOW);
  noTone(buzzer);
}

int leerBotones() {
  if (digitalRead(btnRojo) == LOW) return ledRojo;
  if (digitalRead(btnVerde) == LOW) return ledVerde;
  if (digitalRead(btnAzul) == LOW) return ledAzul;
  if (digitalRead(btnAmarillo) == LOW) return ledAmarillo;
  return 0;
}

void esperarSoltar() {
  while (leerBotones() != 0) {
    delay(10);
  }
}

// Reproduce la melodia de inicio con el piezo
void melodiaInicio() {
  for (int i = 0; i < melodiaLongitud; i++) {
    if (melodiaNotas[i] > 0) {
      tone(buzzer, melodiaNotas[i]);
      delay(melodiaDuraciones[i]);
      noTone(buzzer);
    } else {
      delay(melodiaDuraciones[i]); // silencio
    }
    delay(50);
  }
}

void secuenciaCorrecta() {
  digitalWrite(ledRojo, HIGH);
  digitalWrite(ledVerde, HIGH);
  digitalWrite(ledAzul, HIGH);
  digitalWrite(ledAmarillo, HIGH);
  tone(buzzer, 800);
  delay(300);
  digitalWrite(ledRojo, LOW);
  digitalWrite(ledVerde, LOW);
  digitalWrite(ledAzul, LOW);
  digitalWrite(ledAmarillo, LOW);
  noTone(buzzer);
}

void secuenciaIncorrecta() {
  for (int i = 0; i < 3; i++) {
    digitalWrite(ledRojo, HIGH);
    digitalWrite(ledVerde, HIGH);
    digitalWrite(ledAzul, HIGH);
    digitalWrite(ledAmarillo, HIGH);
    tone(buzzer, 100);
    delay(200);
    digitalWrite(ledRojo, LOW);
    digitalWrite(ledVerde, LOW);
    digitalWrite(ledAzul, LOW);
    digitalWrite(ledAmarillo, LOW);
    noTone(buzzer);
    delay(200);
  }
}
