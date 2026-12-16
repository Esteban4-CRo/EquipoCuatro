# Reglas del agente — DogApp 2.0 (Miniproyecto 2 · Sprint 1)

> Fuente de verdad: `HU_miniproyectoDogApp_Pro2.pdf` (HU 0.1, 1.0, 2.0, 3.0, 4.0, 5.0 y rúbrica).
> Si algo de este archivo contradice el PDF, gana el PDF, salvo lo listado en §13 «Ambigüedades resueltas».
> Requisito adicional del equipo: **toda la UI usa Data Binding**.

---

## 1. Cómo trabajar

1. Este proyecto **evoluciona el código del Miniproyecto 1** (MVVM + Repository, Room, Retrofit/Dog CEO, Data Binding). No generes un proyecto nuevo ni reestructures por gusto: modifica lo existente y respeta los nombres de paquetes, clases y convenciones que ya hay.
2. Trabaja **una HU y un criterio a la vez**, en este orden: base técnica (§2–§8) → HU 0.1 → HU 1.0 → HU 2.0 → HU 3.0 → HU 4.0 → HU 5.0 → limpieza (§11) → pruebas faltantes (§12).
3. Antes de tocar archivos, di en pocas líneas qué vas a cambiar y por qué. Antes de **borrar** algo o **agregar una dependencia** que no esté en §2, pide confirmación.
4. Al terminar cada HU, deja un resumen de 3–5 líneas en lenguaje sencillo: qué se hizo, en qué archivos y cómo fluye el dato (Vista → ViewModel → Repository → Firebase/API). Cualquier integrante tiene que poder explicarlo en la sustentación.
5. Textos visibles: copia **exactamente** los textos de las HU (mayúsculas y tildes incluidas) en `strings.xml`. Nada de strings quemados en XML ni en Kotlin.
6. No inventes funcionalidades que las HU no piden (logout, sesión persistente, búsqueda, filtros, diálogos extra…). Si crees que hace falta algo, propónlo y espera.
7. Si un criterio es ambiguo y no está resuelto en §13, pregunta en vez de suponer.

---

## 2. Stack obligatorio

| Área | Usar | Prohibido |
|---|---|---|
| Lenguaje / UI | Kotlin + layouts XML con **Data Binding** | Jetpack Compose, `findViewById`, synthetics (`kotlin-android-extensions`), modificar vistas desde el Fragment cuando se puede enlazar en XML |
| Arquitectura | MVVM + Repository (interfaz + implementación) | Lógica de negocio en Fragments/Activities; Firebase o Retrofit llamados desde ViewModel o Fragment |
| DI | Dagger Hilt (`@HiltAndroidApp`, `@AndroidEntryPoint`, `@HiltViewModel`, módulos en `di/`) | Instanciar repositorios o servicios a mano |
| Navegación | Una sola Activity + Navigation Component + Safe Args | Una Activity por pantalla, `Intent` entre pantallas |
| Datos | Firebase Authentication (email/contraseña) + Cloud Firestore, con `kotlinx-coroutines-play-services` (`await()`) | **Room** (se elimina, §11), SharedPreferences como base de datos |
| Red | Retrofit + Gson converter, base URL `https://dog.ceo/api/` | Volley, `HttpURLConnection` |
| Imágenes | Glide, siempre a través de `@BindingAdapter` | |
| Asincronía | Coroutines (`viewModelScope`), `LiveData` para lo que observa el layout, `Flow` en repositorios | `GlobalScope`, `runBlocking` en código de la app |
| Pruebas | JUnit 4, Mockito + mockito-kotlin, `androidx.arch.core:core-testing`, `kotlinx-coroutines-test` | Pruebas que usen Firebase o red real |

Configuración mínima en `app/build.gradle.kts` (si el proyecto usa `libs.versions.toml`, usa sus alias; no subas versiones mayores sin preguntar):

```kotlin
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("kotlin-kapt")                          // lo necesitan Data Binding y Hilt
    id("kotlin-parcelize")
    id("com.google.dagger.hilt.android")
    id("com.google.gms.google-services")
    id("androidx.navigation.safeargs.kotlin")
}

android {
    buildFeatures { dataBinding = true }
}

kapt { correctErrorTypes = true }
```

Permiso `INTERNET` en el `AndroidManifest.xml`. Tema de la app: un tema **claro** `NoActionBar` (p. ej. `Theme.Material3.Light.NoActionBar`); ninguna pantalla muestra ActionBar, todas las barras superiores son layouts propios.

---

## 3. Estructura y responsabilidades

```
<paquete.base>/
├── DogApp.kt                    @HiltAndroidApp
├── MainActivity.kt              @AndroidEntryPoint; solo contiene el NavHostFragment
├── di/                          FirebaseModule, NetworkModule, RepositoryModule
├── data/
│   ├── model/                   Cita, BreedsResponse, BreedImageResponse
│   ├── remote/                  DogApiService
│   └── repository/              AuthRepository(+Impl), CitaRepository(+Impl), DogRepository(+Impl)
├── ui/
│   ├── splash/  login/  home/  nuevacita/  detalle/  editarcita/
│   └── common/                  BindingAdapters.kt, Event.kt, Resource.kt
└── util/                        constantes (nombres de colecciones, etc.)
```

- **Fragment**: infla el binding, asigna `viewModel` y `lifecycleOwner`, observa eventos de una sola vez (navegar, Toast). Nada más.
- **ViewModel**: estado del formulario, validaciones, llamadas a repositorios y eventos. **No** recibe `Context`, `View`, `Toast` ni clases de Firebase; solo interfaces de repositorio (así se prueba con Mockito).
- **Repository**: único lugar que habla con Firebase y Retrofit. Interfaz en `repository/`, implementación `…Impl` enlazada con `@Binds` en `RepositoryModule`. Devuelve `Resource<T>` o `Flow`; nunca deja escapar excepciones al ViewModel.

```kotlin
sealed class Resource<out T> {
    data class Success<T>(val data: T) : Resource<T>()
    data class Error(val message: String? = null) : Resource<Nothing>()
}

class Event<out T>(private val content: T) {
    private var handled = false
    fun getContentIfNotHandled(): T? = if (handled) null else { handled = true; content }
    fun peekContent(): T = content
}
```

> Se usa `Resource` propio y no `kotlin.Result` porque `Result` es una *inline class* y da problemas al mockearla con Mockito.

Interfaces de repositorio:

```kotlin
interface AuthRepository {
    suspend fun login(email: String, password: String): Resource<Unit>
    suspend fun registrar(email: String, password: String): Resource<Unit>
}

interface CitaRepository {
    fun observarCitas(): Flow<List<Cita>>
    suspend fun obtenerCita(id: String): Resource<Cita>
    suspend fun crearCita(cita: Cita): Resource<Unit>
    suspend fun actualizarCita(cita: Cita): Resource<Unit>
    suspend fun eliminarCita(id: String): Resource<Unit>
}

interface DogRepository {
    suspend fun obtenerRazas(): Resource<List<String>>
    suspend fun obtenerImagenPorRaza(raza: String): Resource<String>
}
```

---

## 4. Reglas de Data Binding (obligatorias)

1. **Todos** los layouts de pantalla, de ítem y de toolbar (`fragment_*.xml`, `item_cita.xml`, `layout_toolbar.xml`) tienen raíz `<layout>` con bloque `<data>`.
2. En cada Fragment:
   ```kotlin
   _binding = FragmentLoginBinding.inflate(inflater, container, false)
   binding.viewModel = viewModel
   binding.lifecycleOwner = viewLifecycleOwner   // sin esto el XML no se actualiza
   ```
   y `_binding = null` en `onDestroyView()`.
3. Campos de formulario con **binding bidireccional** a `MutableLiveData<String>`: `android:text="@={viewModel.nombreMascota}"`. Spinner de síntomas: `android:entries="@array/sintomas"` + `android:selectedItemPosition="@={viewModel.sintomaPosicion}"`.
4. Estado de botones desde el ViewModel: `android:enabled="@{viewModel.formularioValido}"`.
5. Clics como lambdas en XML: `android:onClick="@{() -> viewModel.onGuardarClick()}"` (botones y FAB). En la lista, `item_cita.xml` tiene variables `cita` y `listener`: `android:onClick="@{() -> listener.onClick(cita)}"`.
6. Datos de pantalla enlazados, nunca asignados desde el Fragment: `android:text="@{viewModel.cita.raza}"`, `android:text="@{@string/turno_formato(cita.turno)}"`, `android:text="@{@string/propietario_formato(viewModel.cita.nombrePropietario)}"`.
7. Loading: `<import type="android.view.View"/>` y `android:visibility="@{viewModel.cargando ? View.VISIBLE : View.GONE}"`.
8. Toolbar reutilizable `layout_toolbar.xml` con variables `titulo` (`String`) y `onAtras` (`android.view.View.OnClickListener`), incluida con `<include layout="@layout/layout_toolbar" app:titulo="@{…}" app:onAtras="@{onAtras}"/>`. El Fragment asigna `binding.onAtras = View.OnClickListener { findNavController().navigateUp() }` porque navegar es responsabilidad del Fragment.
9. Lo que el XML no hace solo va en `ui/common/BindingAdapters.kt` como funciones top-level:
   ```kotlin
   @BindingAdapter("imagenUrl")
   fun cargarImagen(view: ImageView, url: String?) {
       Glide.with(view).load(url)
           .placeholder(R.drawable.img_placeholder_perro)
           .error(R.drawable.img_placeholder_perro)
           .into(view)
   }

   @BindingAdapter("imagenCircularUrl")
   fun cargarImagenCircular(view: ImageView, url: String?) {
       Glide.with(view).load(url).circleCrop()
           .placeholder(R.drawable.img_placeholder_perro)
           .error(R.drawable.img_placeholder_perro)
           .into(view)
   }

   @BindingAdapter("sugerenciasRazas")
   fun setSugerenciasRazas(view: AutoCompleteTextView, razas: List<String>?) {
       if (razas.isNullOrEmpty()) return
       view.setAdapter(ArrayAdapter(view.context, android.R.layout.simple_dropdown_item_1line, razas))
       view.threshold = 2
   }

   @BindingAdapter("negritaSiHabilitado")
   fun setNegritaSiHabilitado(view: TextView, habilitado: Boolean) {
       view.typeface = Typeface.create(view.typeface, if (habilitado) Typeface.BOLD else Typeface.NORMAL)
   }
   ```
10. Expresiones en XML simples: como máximo un ternario o una llamada. La lógica va en el ViewModel.

---

## 5. Patrón de ViewModel

```kotlin
@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    val email = MutableLiveData("")
    val password = MutableLiveData("")

    val formularioValido = MediatorLiveData<Boolean>().apply {
        value = false
        addSource(email) { value = camposLlenos() }
        addSource(password) { value = camposLlenos() }
    }

    private val _cargando = MutableLiveData(false)
    val cargando: LiveData<Boolean> = _cargando

    private val _evento = MutableLiveData<Event<LoginEvento>>()
    val evento: LiveData<Event<LoginEvento>> = _evento

    fun camposLlenos(): Boolean =
        !email.value.isNullOrBlank() && !password.value.isNullOrBlank()

    fun onLoginClick() {
        if (!camposLlenos() || _cargando.value == true) return
        viewModelScope.launch {
            _cargando.value = true
            val r = authRepository.login(email.value!!.trim(), password.value!!)
            _cargando.value = false
            _evento.value = Event(
                if (r is Resource.Success) LoginEvento.IrAHome else LoginEvento.LoginIncorrecto
            )
        }
    }
}

sealed class LoginEvento {
    object IrAHome : LoginEvento()
    object LoginIncorrecto : LoginEvento()
    object ErrorRegistro : LoginEvento()
}
```

- La validación vive en funciones públicas puras (`camposLlenos()`) que usan tanto el `MediatorLiveData` como el clic: así se prueban sin observers.
- Toast y navegación salen como `Event` (una `sealed class` por pantalla); el Fragment traduce el evento a `getString(R.string.…)` y muestra el Toast o navega.
- `cargando` también bloquea el doble clic mientras hay una operación en curso.

---

## 6. Firebase

### Authentication
- `login` → `signInWithEmailAndPassword(email, password).await()`.
- `registrar` → `createUserWithEmailAndPassword(email, password).await()`.
- Cualquier excepción → `Resource.Error`.

### Firestore
Colección `citas`, un documento por cita:

```kotlin
@Parcelize
data class Cita(
    @DocumentId val id: String = "",
    val turno: Long = 0,
    val nombreMascota: String = "",
    val raza: String = "",
    val nombrePropietario: String = "",
    val telefono: String = "",
    val sintoma: String = "",
    val imagenUrl: String = ""
) : Parcelable
```

Los valores por defecto son obligatorios para que Firestore pueda deserializar.

**Turno (#1, #2…)**: reemplaza el ID autoincremental que daba Room. Se guarda un contador en `contadores/citas` (campo `ultimoTurno`) y se incrementa en una transacción. Igual que el autoincremento, un turno eliminado no se reutiliza.

```kotlin
override suspend fun crearCita(cita: Cita): Resource<Unit> = try {
    val contadorRef = db.collection("contadores").document("citas")
    val citaRef = db.collection("citas").document()
    db.runTransaction { tx ->
        val turno = (tx.get(contadorRef).getLong("ultimoTurno") ?: 0L) + 1
        tx.set(contadorRef, mapOf("ultimoTurno" to turno))
        tx.set(citaRef, cita.copy(turno = turno))
    }.await()
    Resource.Success(Unit)
} catch (e: Exception) {
    Resource.Error(e.message)
}
```

Lista en tiempo real, ordenada por turno:

```kotlin
override fun observarCitas(): Flow<List<Cita>> = callbackFlow {
    val registro = db.collection("citas").orderBy("turno")
        .addSnapshotListener { snap, error ->
            if (error != null) { close(error); return@addSnapshotListener }
            trySend(snap?.toObjects(Cita::class.java).orEmpty())
        }
    awaitClose { registro.remove() }
}
```

- Actualizar: `db.collection("citas").document(cita.id).set(cita).await()` (conserva `turno` y `sintoma` porque vienen en el objeto).
- Eliminar: `db.collection("citas").document(id).delete().await()`.
- Reglas de seguridad en la consola: solo usuarios autenticados.

```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /{document=**} {
      allow read, write: if request.auth != null;
    }
  }
}
```

---

## 7. Dog CEO API (Retrofit)

```kotlin
interface DogApiService {
    @GET("breeds/list/all")
    suspend fun obtenerRazas(): BreedsResponse              // message: Map<String, List<String>>

    @GET("breed/{raza}/images/random")
    suspend fun obtenerImagenRaza(@Path("raza") raza: String): BreedImageResponse   // message: URL

    @GET("breeds/image/random")
    suspend fun obtenerImagenAleatoria(): BreedImageResponse
}
```

- Lista de razas = `message.keys.sorted()`. Se cachea en memoria en `DogRepositoryImpl` para no pedirla cada vez que se abre un formulario.
- Imagen: `obtenerImagenRaza(raza.trim().lowercase())`. Si falla (por ejemplo, una raza escrita a mano que no existe devuelve 404), usar `obtenerImagenAleatoria()`. Si eso también falla, guardar `imagenUrl = ""` y Glide muestra el placeholder.
- La URL se obtiene **al crear o al editar** y se guarda en Firestore. Home y Detalle solo la leen, así la foto no cambia cada vez que se abre la lista.

---

## 8. Navegación (`nav_graph.xml`)

| Desde | Disparador | Destino | Back stack |
|---|---|---|---|
| splash | pasan 5 s | login | `popUpTo splash inclusive` → atrás en Login sale de la app (HU 0.1 C5) |
| login | login o registro exitoso | home | `popUpTo login inclusive` → atrás en Home sale de la app (HU 2.0 C1) |
| home | FAB "+" | nuevaCita | — |
| home | clic en ítem | detalle (`citaId: String`) | — |
| nuevaCita | flecha atrás / guardado OK | home | `navigateUp()` |
| detalle | flecha atrás / eliminado OK | home | `navigateUp()` |
| detalle | FAB editar | editarCita (`cita: Cita`, Parcelable) | — |
| editarCita | flecha atrás | detalle | `navigateUp()` |
| editarCita | edición OK | home | `popBackStack(R.id.homeFragment, false)` |

---

## 9. Checklist por Historia de Usuario

### HU 0.1 · Ventana Splash
- [ ] Fondo azul oscuro (`@color/azul_oscuro`), sin ActionBar ni barras propias. Recomendado ocultar las barras del sistema mientras dura (`WindowInsetsControllerCompat`) y restaurarlas al salir.
- [ ] Ícono **animado** en el centro (Lottie, AnimatedVectorDrawable u ObjectAnimator; no tiene que ser el mismo perro del PDF).
- [ ] Texto "DogApp" blanco debajo del ícono.
- [ ] Se muestra 5 s y navega a Login. El temporizador vive en `SplashViewModel` (`delay(5000)` + `Event`), así rotar la pantalla no lo reinicia y se puede probar con `advanceTimeBy`.
- [ ] Atrás en Login sale al escritorio (§8).
- Nota: es una pantalla propia; no confundir con la SplashScreen API de Android 12+.

### HU 1.0 · Ventana Login y Registro
- [ ] Fondo gris oscuro, sin toolbar.
- [ ] Cabeza de perro arriba a la derecha, PNG/WebP con fondo transparente. Adaptable a cualquier pantalla con `ConstraintLayout` (`layout_constraintWidth_percent` + `adjustViewBounds="true"`), sin anchos fijos en dp.
- [ ] "DogApp" blanco bold, centrado bajo la imagen, con fuente externa en `res/font` (p. ej. Lilita One de Google Fonts).
- [ ] Campo Email: `TextInputLayout` OutlinedBox, hint "Email" blanco que sube al enfocar, borde blanco al enfocar, texto blanco, `inputType="textEmailAddress"`, `maxLength="40"`.
- [ ] Campo Password: hint "Password" blanco con el mismo comportamiento de foco, `inputType="numberPassword"`, `maxLength="6"` (no deja escribir el séptimo dígito).
- [ ] Ícono de la app propio (adaptive icon en `mipmap-anydpi-v26`, normal y round) con un perro, y `android:label="dogApp"`. Prohibido dejar el ícono por defecto de Android Studio.
- [ ] Botón "Login" naranja con bordes redondeados; deshabilitado si Email o Password están vacíos; habilitado → texto blanco bold (`negritaSiHabilitado` + selector de color de texto).
- [ ] Login con Firebase Auth: éxito → Home; fallo → Toast "Login incorrecto".
- [ ] Texto que funciona como botón "Regístrate", blanco, en la parte inferior; deshabilitado (p. ej. `alpha` 0.5) si algún campo está vacío.
- [ ] Registro: usuario ya existente u otro error → Toast "Error en el registro"; éxito → Home.

### HU 2.0 · Home Administrador de Citas
- [ ] Atrás sale al escritorio, no al login (§8).
- [ ] Fondo blanco. Header gris oscuro con **solo la esquina inferior izquierda** curva (shape con `bottomLeftRadius`). Título "Administrador de Citas" blanco bold a la izquierda, centrado verticalmente; a la derecha la misma imagen del login con "DogApp" debajo.
- [ ] `RecyclerView` + `ListAdapter` + `DiffUtil`; `item_cita.xml` con Data Binding.
- [ ] Ítem: `MaterialCardView` blanco, esquinas redondeadas y elevación; foto circular a la izquierda (`app:imagenCircularUrl`); al centro nombre de la mascota (bold) y síntoma; arriba a la derecha el turno `#N` en rosado.
- [ ] FAB `#F05861` con "+" blanco, abajo a la derecha → Nueva Cita.
- [ ] Clic en un ítem → Detalle con su `citaId`.
- [ ] Lista desde Firestore en tiempo real (`observarCitas().asLiveData()`), ordenada por turno, con loading durante la primera carga.

### HU 3.0 · Ventana Nueva Cita
- [ ] Fondo blanco; toolbar propia gris oscuro con **ambas esquinas inferiores** curvas; título "Nueva Cita" blanco bold centrado; flecha atrás rosada `#F05861` → Home.
- [ ] Campos `TextInputLayout` OutlinedBox, hint gris que sube al enfocar y borde morado al enfocar (estilo común `Widget.DogApp.TextInputLayout.Formulario`):
    - "Nombre de la Mascota": texto, `maxLength="15"`.
    - "Raza": `MaterialAutoCompleteTextView`, sugerencias desde 2 letras con las razas de `breeds/list/all` (Retrofit), vía `app:sugerenciasRazas="@{viewModel.razas}"`.
    - "Nombre del Propietario": texto, `maxLength="30"`.
    - "Teléfono": `inputType="number"` (solo dígitos), `maxLength="10"`.
- [ ] Spinner con primer ítem "Síntomas" y luego, quemados en un `string-array`: Solo duerme, No come, Fractura extremidad, Tiene pulgas, Tiene garrapatas, Bota demasiado pelo.
- [ ] Botón "Guardar Cita" `#F05861`, redondeado, con ícono a la izquierda; deshabilitado si falta alguno de los 4 campos de texto; habilitado → texto blanco bold. **El síntoma no entra en la condición de habilitado.**
- [ ] Los 4 campos llenos pero el síntoma en la posición 0 → Toast "Selecciona un síntoma" y no guarda.
- [ ] Guardar: obtener `imagenUrl` de la raza (§7) → `crearCita` con turno (§6) → volver a Home, donde aparece la cita. Loading y bloqueo de doble clic mientras guarda.

### HU 4.0 · Ventana Detalle de la Cita
- [ ] Toolbar como la de Nueva Cita, con el nombre de la mascota como título; flecha rosada → Home.
- [ ] `MaterialCardView` con elevación y esquinas redondeadas que contiene la foto (con margen interno), **superpuesta** sobre la parte superior de la tarjeta blanca de información (más elevación que la de abajo).
- [ ] Tarjeta de información blanca y redondeada: turno `#N` arriba a la derecha (rosado), raza en negro bold, síntoma, línea delgada rosada, "Propietario: …" y "Teléfono: …" (strings con formato).
- [ ] FAB rosado con ícono de eliminar, abajo a la izquierda → borra en Firestore y vuelve a Home, donde ya no aparece. Sin diálogo de confirmación (es opcional).
- [ ] FAB azul oscuro con ícono de editar, abajo a la derecha → Editar Cita, pasando la `Cita`.
- [ ] Los datos se leen de Firestore con `obtenerCita(citaId)`.

### HU 5.0 · Ventana Editar Cita
- [ ] Toolbar igual, título "Editar Cita"; flecha rosada → Detalle de esa misma cita.
- [ ] Campos precargados con la `Cita` recibida desde Detalle (Safe Args): mismos 4 campos, hints, límites y autocompletado de raza que en Nueva Cita. No hay campo de síntoma: se conserva el que tenía.
- [ ] Botón "Editar Cita" `#F05861`, redondeado, con ícono de lápiz a la izquierda; deshabilitado si falta algún campo; habilitado → texto blanco bold.
- [ ] Editar: si la raza cambió, pedir una nueva `imagenUrl` (§7); `actualizarCita` conservando `id`, `turno` y `sintoma` → Home, donde se ve la cita modificada.

---

## 10. Recursos compartidos

- `colors.xml` (definir una vez y reutilizar): `rosado` = `#F05861`, `gris_oscuro` (login, header, toolbars), `azul_oscuro` (splash, FAB editar), `naranja_login`, `morado_foco`, `gris_hint`, `blanco`, `negro`. Solo `#F05861` viene dado en el PDF; los demás se ajustan a los pantallazos.
- `strings.xml`: todos los textos de las HU, más `turno_formato` = `#%1$d`, `propietario_formato` = `Propietario: %1$s`, `telefono_formato` = `Teléfono: %1$s` y el `string-array` `sintomas`.
- `themes.xml`: estilos para los dos tipos de `TextInputLayout` (login blanco / formulario morado) y para el botón principal, en vez de repetir atributos en cada layout.
- Drawables: `bg_header_home` (curva inferior izquierda), `bg_toolbar` (curvas inferiores), cabeza de perro con fondo transparente, placeholder, `ic_add`, `ic_save`, `ic_edit`, `ic_delete`, `ic_arrow_back`.

---

## 11. Limpieza (Criterio General)

Las funciones de la v1 que cambian dejan código muerto, y la HU pide eliminarlo:

- Room completo: `@Entity`, `@Dao`, `RoomDatabase`, convertidores, los providers de Hilt que los creaban y las dependencias `room-*` (incluido su `kapt`).
- Cualquier pantalla, clase, layout, recurso o dependencia de la v1 que ninguna HU de la v2 use.
- Procedimiento: listar lo que se va a borrar → pedir confirmación → borrar → compilar → pasar *Analyze › Inspect Code* y *Refactor › Remove Unused Resources*.

---

## 12. Pruebas unitarias

- Carpeta `app/src/test/`, un archivo por ViewModel. La rúbrica exige tests en al menos el 50 % de los métodos de los ViewModels; la meta del agente es **todos los métodos públicos**.
- Mínimo a cubrir: login éxito/fallo, registro éxito/fallo, `camposLlenos()` de cada formulario, síntoma no seleccionado, guardar cita éxito/fallo, carga de razas, eliminar, editar (con y sin cambio de raza) y el temporizador del splash.
- Repositorios siempre mockeados (`mock<AuthRepository>()`), nunca Firebase ni red real.
- `./gradlew testDebugUnitTest` debe pasar antes de cada commit.

```kotlin
class MainDispatcherRule(
    private val dispatcher: TestDispatcher = UnconfinedTestDispatcher()
) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}

class LoginViewModelTest {
    @get:Rule val instantRule = InstantTaskExecutorRule()
    @get:Rule val mainRule = MainDispatcherRule()

    private val authRepository: AuthRepository = mock()
    private lateinit var viewModel: LoginViewModel

    @Before fun setUp() { viewModel = LoginViewModel(authRepository) }

    @Test fun `login fallido emite LoginIncorrecto`() = runTest {
        whenever(authRepository.login("a@b.com", "123456")).thenReturn(Resource.Error())
        viewModel.email.value = "a@b.com"
        viewModel.password.value = "123456"

        viewModel.onLoginClick()

        assertEquals(LoginEvento.LoginIncorrecto, viewModel.evento.value?.peekContent())
    }
}
```

---

## 13. Ambigüedades del PDF ya resueltas

| Tema | Qué dice el PDF | Decisión |
|---|---|---|
| Turno | HU 2.0 C3 habla del ID autogenerado de Room, pero C6 y toda la v2 usan Firestore | Contador `contadores/citas.ultimoTurno` incrementado en transacción y campo `turno` en cada cita (§6) |
| Imagen por raza | El enlace `breeds/image/random` da una raza cualquiera, pero se pide una imagen de la raza escogida | `breed/{raza}/images/random`; si falla, `breeds/image/random`; la URL se guarda en Firestore (§7) |
| Color del botón Login | El texto dice naranja; el pantallazo se ve coral | Un tono coral-naranja parecido al pantallazo en `@color/naranja_login` |
| Contraseña | Solo números, máximo 6 | Firebase Auth exige mínimo 6 caracteres: una contraseña más corta fallará y mostrará el Toast que corresponda. No se cambia la regla de habilitación de los botones |
| Síntoma vs botón Guardar | El botón depende de 4 campos; el síntoma se valida aparte | El síntoma no habilita el botón; se valida al pulsar con el Toast "Selecciona un síntoma" |
| Síntoma al editar | Editar Cita no muestra síntoma | Se conserva el síntoma original |
| Navegación de Editar | Flecha → Detalle; guardar → Home | Así, según §8 |
| Color del splash | El texto dice azul oscuro; el pantallazo se ve gris azulado | Un azul muy oscuro en `@color/azul_oscuro` |

---

## 14. Git, Jira y entrega

- Una rama por HU (`feature/hu-1.0-login`) y commits pequeños por criterio, con la clave de Jira al inicio: `DOG-12 HU1.0 C6: password numérico máx. 6`. Reemplaza `DOG` por la clave real del proyecto en Jira.
- La rúbrica revisa el trabajo en equipo en GitHub: el agente no hace push, merge a `main` ni `--force` sin que se lo pidan, y cada integrante hace commit de su parte.
- El repositorio se llama como el equipo (`equipoUno`, `equipoDos`, …).
- **Ningún commit después del 16/12/2026 a las 6:30 p. m.** (penalización de 0.2). Si la fecha del sistema está cerca o ya pasó, avisa antes de commitear.
- No subir `build/`, `.idea/` ni `local.properties`.

---

## 15. Definición de «hecho» por criterio

- [ ] Cumple el texto del criterio y se parece al pantallazo.
- [ ] Layout con Data Binding, textos en `strings.xml` y colores en `colors.xml`.
- [ ] Lógica en ViewModel/Repository, inyectada con Hilt.
- [ ] Test del método nuevo del ViewModel y `testDebugUnitTest` en verde.
- [ ] Compila y se probó en emulador o dispositivo.
- [ ] Commit con la clave de Jira; recordar al equipo mover la tarea a «Hecho» en Jira.
