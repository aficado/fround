# UX_UI_SPEC.md — Guía de Diseño, Copy y Calidad Visual (Fround)

Especificación UX/UI basada en `example.webp`, estándares de reproductores nativos Android de referencia (**Oto Music**, **Auxio**, **Musicolet**) y las guías `impeccable` (`operate` + `clarify`) y `ui-ux-pro-max` (`pro-rules` nativo).

---

## 1. Reglas Estrictas de Copy (Cero Jerga Técnica ni Notas Internas)

La interfaz habla al usuario final, nunca al desarrollador ni al documento de requisitos.

**PROHIBIDO escribir en la UI visible:**
- `"100% offline"`, `"Sin anuncios"`, `"Sin telemetría"`, `"Offline • N temas"`, `"Sesión limpia al iniciar"`.
- `"Sin duplicados"`, `"Una canción no se puede repetir dentro de la misma lista"`.
- `"SAF"`, `"carpeta manual"`, `"carpetas manuales"`, `"carpeta nativa"`, `"También se indexan..."`, listas de nombres de carpetas como párrafo instructivo.
- `"MVP"`, `"Ronda 1C"`, `"Android 12+"` en etiquetas de opciones.
- Plurales rotos (`"1 temas"`, `"1 canciones"`): usar siempre singular/plural correcto (`"1 canción"` / `"N canciones"`).

**Glosario oficial de copy (consistente en toda la app):**

| Pantalla | Elemento | Texto exacto |
|---|---|---|
| Top Bar (`Inicio`) | Título / Subtítulo | `Fround` / `N canciones` (sin pill verde ni "Offline") |
| `Inicio` | Tarjeta aleatoria | `Aleatorio` · `N canciones · X MB` · botón `Ordenar` |
| `Inicio` | Secciones | `Escuchado recientemente` (`Ver todo`) · `Canciones` |
| `Inicio` | Estado vacío | `Sin canciones` · `Añade música a tu dispositivo o selecciona una carpeta.` |
| `Carpetas` | Encabezado / Acción | `Carpetas` (sin subtítulo técnico) · botón `+ Añadir carpeta` |
| `Carpetas` | Bloque añadidas | `Carpetas añadidas` (solo visible si hay ≥1) |
| `Carpetas` | Estado vacío | `Sin carpetas con música` · botón `Añadir carpeta` |
| `Listas` | Encabezado / Acción | `Listas` (sin subtítulo "Sin duplicados") · botón `+ Nueva lista` |
| `Listas` | Estado vacío | `Sin listas todavía` · `Organiza tus canciones en listas personalizadas.` · botón `Crear lista` |
| `Ecualizador` | Placeholder temporal | `Ecualizador` · `Próximamente` |
| `Ajustes` | Sección 1: `Apariencia` | `Tema`: `Oscuro`, `Claro`, `Sistema`, `Dinámico` (mostrar `Dinámico` solo en API 31+) |
| `Ajustes` | Sección 2: `Biblioteca` | Filas limpias estilo Android nativo:<br>1. `Añadir carpeta` (`Incluir música de otra ubicación`)<br>2. `Escanear biblioteca` (`Buscar nuevas canciones`)<br>3. Lista de carpetas añadidas (solo si hay ≥1, con botón quitar) |
| `Ajustes` | Sección 3: `Acerca de` | `Fround` · `Versión 1.0` (una sola fila limpia, sin propaganda ni reglas internas) |

---

## 2. Sistema de Color Semántico (Oscuro + Claro + Dinámico)

**PROHIBIDO hardcodear `ObsidianBg`, `ObsidianCard`, `ObsidianBorder`, `TextPrimary` o `TextSecondary` directamente en pantallas o componentes compartidos.** Todos los componentes deben leer de `MaterialTheme.colorScheme` para que al cambiar entre `Oscuro`, `Claro`, `Sistema` y `Dinámico` mantengan contraste ≥4.5:1 en texto y ≥3:1 en bordes/iconos:

| Rol semántico | Modo Oscuro (`example.webp`) | Modo Claro |
|---|---|---|
| `background` | `#0E1015` (Obsidiana) | `#F7F8FA` |
| `surface` | `#141821` (Bottom/Top bars) | `#FFFFFF` |
| `surfaceContainer` / `surfaceVariant` | `#1B202C` (Tarjetas) | `#EEF1F6` |
| `surfaceContainerHigh` | `#222838` (Controles/pills) | `#E2E7F0` |
| `outlineVariant` | `#2A3142` (Bordes finos 1dp) | `#D5DCE6` |
| `onBackground` / `onSurface` | `#F8FAFC` | `#0F172A` |
| `onSurfaceVariant` | `#94A3B8` | `#475569` |
| `primary` | `#38BDF8` (Cian) | `#0284C7` |
| `secondary` | `#8B5CF6` (Violeta) | `#7C3AED` |

Solo los elementos de marca sobre gradiente (`FroundAccentGradient` del emblema, botón Play circular de NowPlaying y barra de progreso del MiniPlayer) usan el gradiente cian→violeta con icono blanco fijo (`Color.White`).

---

## 3. Estándares de Layout e Interacción (Oto Music / Auxio / Pro Rules)

- **Ritmo de espaciado**: múltiplos de `4dp / 8dp` (`16dp` márgenes laterales, `12dp` entre tarjetas, `8dp` entre elementos internos).
- **Áreas táctiles**: mínimo `48dp × 48dp` en todos los botones de icono y filas clicables.
- **Settings nativo**: filas de lista limpias (icono `22dp` izquierda + título `14.5sp Medium` + subtítulo opcional `12sp` + control derecho) separadas por `HorizontalDivider` fino dentro de tarjetas agrupadas (sin botones pill apretados ni bloques de texto explicativo).
- **Scroll unificado en `Inicio`**: `ShuffleActionCard`, `Escuchado recientemente` y la lista `Canciones` conviven en un solo `LazyColumn` para aprovechar 100% de la pantalla al desplazarse.
- **Safe areas**: `FroundBottomBar` extiende su fondo hasta el borde inferior (`background(surface)` antes de `navigationBarsPadding()`) para que nunca se vea una franja de otro color detrás de la barra de gestos.
- **Feedback sobrio**: sin emojis en la interfaz; iconos vectoriales consistentes (`Icons.Rounded.*` / `Icons.AutoMirrored.Rounded.*`).
