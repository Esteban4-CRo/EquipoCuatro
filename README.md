# DogApp

Agenda veterinaria de la Universidad del Valle · Miniproyecto 2

Cada cuenta administra sus pacientes y turnos en Cloud Firestore. El acceso usa Firebase Authentication. Dog CEO proporciona el catálogo y las fotografías por raza.

## Integrantes

| Integrante | Código | GitHub |
|---|---|---|
| Esteban Campino Cadena | 2369228 | [Esteban4-CRo](https://github.com/Esteban4-CRo) |
| Gustavo Salazar Urrutia | 2460579 | [Miuted-wakeup](https://github.com/Miuted-wakeup) |
| Samuel Esteban Grajales | 2369226 | [saesgru1025-design](https://github.com/saesgru1025-design) |
| Juan Pablo Giraldo | 2369214 | [pablg23](https://github.com/pablg23) |
| Jhoan Munoz Alzate | 2369293 | [jhoanmunoz24](https://github.com/jhoanmunoz24) |

## Abrir y ejecutar

1. Clonar este repositorio y abrir su carpeta raíz en Android Studio.
2. Usar JDK 17 o superior como Gradle JDK; se puede seleccionar el JBR incluido en Android Studio. Instalar Android SDK 36 desde SDK Manager.
3. Sincronizar Gradle. El Wrapper fija Gradle 8.11.1; no se necesita instalar Gradle globalmente.
4. Ejecutar la configuración `app` en Android 8.0 (API 26) o superior.
5. Usar una cuenta de prueba del proyecto Firebase configurado en la aplicación. Para el alta se requieren conexión, autenticación por correo y contraseña habilitada y reglas de Firestore compatibles con las colecciones `citas` y `counters`.

## Funciones

| Historia | Implementación |
|---|---|
| HU 0.1 | Splash animado de cinco segundos. |
| HU 1.0 | Registro e ingreso mediante Firebase Authentication. |
| HU 2.0 | Agenda reactiva, tarjetas con fotografía circular, turno autogenerado, estado vacío y acceso a nueva cita. Atrás envía la tarea al fondo. |
| HU 3.0 | Campos con etiquetas flotantes y límites 15/30/10, autocompletado por prefijo de dos letras, seis síntomas y guardado validado. |
| HU 4.0 | Fotografía y ficha superpuestas, propietario, teléfono, turno, eliminación inmediata y acceso a edición. |
| HU 5.0 | Precarga, conservación del síntoma y turno, actualización de imagen solo al cambiar de raza y retorno a la agenda. |

Los formularios conservan su contenido al recrear la pantalla. Los botones de escritura se deshabilitan durante la operación para evitar duplicados. Una falla al obtener la foto no deja registros parciales. La sesión se conserva durante cambios de configuración y vuelve a requerir autenticación tras la muerte del proceso.

## Arquitectura

- XML, Data Binding y Navigation conectan las pantallas con los ViewModels.
- Hilt inyecta las dependencias desde NetworkModule, DatabaseModule y RepositoryModule.
- CitaRepositoryImpl coordina DogRemoteDataSource y FirestoreCitaDataSource. La transacción de alta actualiza la cita y el contador de la cuenta.
- StateFlow y LiveData exponen el estado de la interfaz. La agenda observa los cambios de Firestore.

## API y decisiones de implementación

- Catálogo: `GET https://dog.ceo/api/breeds/list/all`.
- Foto por raza: `GET https://dog.ceo/api/breed/{raza}/images/random`.
- Foto por subraza: `GET https://dog.ceo/api/breed/{raza}/{subraza}/images/random`.

El endpoint general `breeds/image/random` citado en el enunciado devuelve cualquier raza; se utiliza el endpoint específico para cumplir el requisito de correspondencia entre raza y foto. Véase la [documentación de Dog CEO](https://dog.ceo/dog-api/documentation/breed).

## Verificación

En Windows:

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
.\gradlew.bat connectedDebugAndroidTest
```

En macOS/Linux, usar `./gradlew`. La segunda orden requiere un dispositivo o emulador conectado. Consultar [docs/VALIDACION.md](docs/VALIDACION.md) para resultados, cobertura y comprobaciones pendientes en hardware real.

El APK se genera en `app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions compila, ejecuta las pruebas unitarias y Lint y publica el APK como artefacto de la ejecución. La versión de depuración sirve para instalar y sustentar el proyecto; no es una publicación firmada para Google Play.

## Nueva cita

[Validaciones y captura de MP2](docs/MP2-NUEVA-CITA.md). Los documentos y las capturas de MP1 describen la versión anterior con Room y biometría.

### HU-4.0: Ventana Detalle de la Cita
- Lectura en tiempo real del documento de la cita desde Cloud Firestore (`DetailFragment`).
- Visualización de foto de la mascota (Coil), turno, raza, síntoma y datos del propietario.
- Botones de acción para volver a Home, ir a Editar (HU-5.0) o eliminar el registro en Firestore.
