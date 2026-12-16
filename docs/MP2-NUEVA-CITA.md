# MP2 · Nueva Cita

Responsable: Esteban Campino Cadena (Esteban4-CRo). Historia: [SCRUM-89](https://dogapp22.atlassian.net/browse/SCRUM-89). Revisión: 10 de diciembre de 2026.

## Alcance del cambio

Parto de la integración de Firebase y del formulario existentes en `main` (`63c6684`). Refuerzo el envío de Nueva Cita: valido los datos también en el ViewModel, bloqueo un segundo envío después de completarse el primero y limpio los errores al reintentar. Mantengo el aviso «Selecciona un síntoma» cuando los cuatro campos están completos y falta esa selección.

En la interfaz incorporo los contadores de nombre y propietario, sitúo la ayuda de raza junto a su campo, uso teclado numérico para el teléfono y muestro «Guardando cita…» durante el envío. El formulario se comparte con Edición; los límites y las protecciones de guardado se aplican también allí.

## Correspondencia con mis tareas

| Tarea | Implementación y evidencia |
|---|---|
| SCRUM-90 · Toolbar | Se conserva la toolbar compartida; la prueba Android comprueba el título y el regreso a Home. |
| SCRUM-91 y SCRUM-93 · Nombre y propietario | Límites de 15 y 30 caracteres, contadores visibles y prueba de truncamiento en Android. |
| SCRUM-92 · Raza | Se conserva Retrofit y `PrefixBreedAdapter` con umbral de dos letras. Las pruebas del ViewModel cubren catálogo fallido, reintento y rechazo de una raza desconocida. |
| SCRUM-94 · Teléfono | Teclado numérico, filtro de dígitos y límite de diez caracteres; validación adicional ante valores restaurados inválidos. |
| SCRUM-95 y SCRUM-97 · Síntomas | Se conserva el catálogo fijo; un síntoma ausente o ajeno al catálogo impide guardar. El aviso requerido se comprueba en Android. |
| SCRUM-96 y SCRUM-98 · Botón | Se mantiene el estilo coral con texto blanco y negrita. La habilitación depende de los cuatro campos válidos, sin exigir síntoma hasta pulsar. Se bloquea durante y después del guardado exitoso. |
| SCRUM-99 · Guardado | Se mantiene `CitaRepository` → `FirestoreCitaDataSource` y su turno transaccional. Las pruebas del ViewModel verifican espera, éxito, error, reintento y prevención de envíos repetidos. |
| SCRUM-100 · Fotografía | Se conserva la obtención de imagen por raza antes de persistir. Las pruebas existentes del repositorio cubren la ruta de imagen y la ausencia de escrituras parciales si falla la API. |

## Verificación realizada

- 34 pruebas JVM aprobadas, incluidas siete nuevas de `FormViewModelTest`.
- `NewAppointmentTest` aprobado en DogApp_API34, Android 14: límites, habilitación, conservación de campos al recrear la actividad, aviso de síntoma obligatorio y regreso.
- `assembleDebug` correcto; `lintDebug` sin errores y con 20 advertencias.
- Captura revisada visualmente: etiquetas, contadores, ayuda de raza, botón y mensaje no se superponen.

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
.\gradlew.bat connectedDebugAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=com.dogapp.NewAppointmentTest'
```

Las pruebas JVM usan un repositorio simulado o almacenamiento en memoria. La prueba Android abre el formulario mediante una sesión de prueba y no escribe citas. Estos resultados no acreditan una escritura real ni las reglas desplegadas de Firestore. Queda pendiente comprobar, con una cuenta autenticada, el alta en Firebase y su aparición en Home, así como teléfono físico, TalkBack y tamaños adicionales.

![Nueva Cita: campos completos y aviso de síntoma obligatorio](screenshots/mp2/nueva-cita.png)
