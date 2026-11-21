# APE 04 · Cliente JavaFX — Monitor de notificaciones de venta

Monitor de escritorio que muestra en tiempo casi real las notificaciones de la arquitectura multicanal (Actividad 9, pruebas **P21** y **P27**). Solo consume `GET /api/notificaciones` a través de **NGINX** (`http://127.0.0.1:8090`); **no** accede a RabbitMQ ni a MySQL.

## Por qué se construyó desde cero
La carpeta base `escritorioFX` pertenece a un deber anterior (consulta de vehículos con un token pegado a mano y llamadas directas al puerto 8092). No tenía login, sondeo ni manejo de errores, así que se creó un proyecto Maven nuevo con la misma tecnología (JavaFX + Jackson) adaptado al contrato de notificaciones.

## Requisitos y ejecución
- JDK 17 o superior (probado en JDK 21/25; compila con `--release 17`). OpenJFX 21 lo descarga Maven.
- Maven 3.9+.
- Backend levantado: NGINX (8090), API Java, notificaciones-service, RabbitMQ y MySQL.

```bash
mvn test          # pruebas JUnit (analizador JSON, deduplicación, maxId, retroceso, búsqueda, contrato HTTP)
mvn javafx:run    # abre la ventana
```

### Configuración (sin credenciales)
Copie `config.example.properties` como `config.properties` (junto al `pom.xml`) o use variables de entorno:

| Clave | Variable de entorno | Por defecto |
|---|---|---|
| `api.url` | `APE04_API_URL` | `http://127.0.0.1:8090` |
| `sondeo.segundos` | `APE04_SONDEO_S` | `4` (se limita entre 3 y 5) |

## Seguridad
- Login con `POST /oauth/token` (form-urlencoded) **sin** encabezado Authorization: NGINX agrega las credenciales del cliente.
- Las credenciales solo existen en el formulario; la contraseña se borra al enviarla.
- El token vive **solo en memoria** y se borra al cerrar sesión. Nunca se escribe en disco ni en el registro de actividad.
- `config.properties` está en `.gitignore`; solo se versiona el ejemplo.

## Funcionamiento
- **Primera carga:** `GET /api/notificaciones?limit=50`; se ordena por id y se guarda `maxId`.
- **Sondeo:** `GET /api/notificaciones?desdeId={maxId}&limit=100` cada 4 s, en un hilo de fondo. Hay una sola petición a la vez y el resultado se entrega en el hilo de JavaFX, así que la interfaz nunca se bloquea. Se detiene al cerrar sesión o la ventana y respeta la pausa.
- **Deduplicación por id** en el cliente. Las notificaciones nuevas entran arriba, resaltadas por 4 s, con el contador «N nuevas». La selección y la posición de desplazamiento se conservan.
- **Búsqueda (Ctrl+F):** un número encuentra esa venta, ese vehículo o esa notificación (por ejemplo `42`); un texto busca en el mensaje sin distinguir mayúsculas ni tildes. Se combina con el filtro de tipo y, si no hay coincidencias, se muestra un mensaje propio con «Limpiar búsqueda».
- **Por defecto se muestran solo las de VENTA** (llegan por RabbitMQ). El filtro «Tipo» permite ver REGISTRO, ACTUALIZACION y ELIMINACION (las envía la API Java por HTTP).
- `fechaUtc` llega sin «Z» pero está en UTC; se convierte a hora local.

### Estados (nunca se confunden)
| Estado | Cuándo | Qué ve el usuario |
|---|---|---|
| Vacío | 200 con `[]` | «Aún no hay notificaciones de venta» (no es un error) |
| Conectado (verde) | Última consulta correcta | Hora de la última respuesta |
| Reconectando (ámbar) | Red caída, 502/503 o tiempo agotado | Número de intento y espera de 4, 8, 16 y 30 s |
| Sin conexión (rojo) | 4 intentos fallidos o error no recuperable | Mensaje, código técnico y «Reintentar ahora»; los datos cargados se conservan |
| Sesión vencida | 401 | El sondeo se pausa, la tabla se conserva y se abre un diálogo de login para reanudar |
| En pausa | El usuario pulsó Pausar | «Sondeo en pausa» y botón Reanudar |

## Atajos
F5 actualizar ahora · Ctrl+F buscar · F1 ayuda y «Acerca de» · Ctrl+L cerrar sesión · Esc quitar la selección y cerrar el detalle · Tab recorre los controles en orden lógico.

## Heurísticas de Nielsen
| Heurística | Aplicación |
|---|---|
| Visibilidad del estado del sistema | Indicador de conexión, última actualización, cuenta regresiva al próximo sondeo y registro de actividad |
| Relación con el mundo real | Tipos en español con ícono, hora local, «Venta #42» en lugar de identificadores técnicos |
| Control y libertad | Pausar o reanudar, «Limpiar selección», Esc, filtro por tipo, «Ahora no» en el diálogo de sesión |
| Consistencia y estándares | Misma paleta, insignias y mensajes que Windows Forms, la PWA y React |
| Prevención de errores | Confirmación al cerrar sesión, validación del login, sondeo limitado a un intervalo de 3 a 5 s |
| Reconocer antes que recordar | Detalle con todos los campos, filtros visibles y atajos indicados en la barra inferior |
| Flexibilidad y eficiencia | Búsqueda por número de venta o texto; atajos F5, Ctrl+F, F1, Ctrl+L y Esc; navegación completa con teclado |
| Diseño estético y minimalista | Tarjetas con lo esencial, detalle solo al seleccionar y registro plegable |
| Ayudar a reconocer y recuperarse de errores | Lista vacía distinta de error, mensaje en español, código técnico y «Reintentar ahora» |
| Ayuda y documentación | Ventana de ayuda (F1) que explica la pantalla y cada estado de conexión |

**Accesibilidad:** foco siempre visible, textos accesibles en los controles con solo ícono y la información nunca depende solo del color (los estados llevan texto y las insignias, ícono y nombre).

**Diseño adaptable:** ventana mínima de 960×600. En ventanas anchas el detalle aparece al lado; en las angostas, debajo de la tabla. Bajo 1100 px los botones del encabezado muestran solo el ícono.

## Componentes y licencias
OpenJFX 21 (GPL + Classpath Exception) · Jackson Databind (Apache 2.0) · JUnit 5 (EPL 2.0, solo pruebas). Los íconos son trazos al estilo Lucide (ISC) dibujados con `SVGPath`, la misma familia de íconos de la PWA y React, sin librerías de interfaz comerciales.
