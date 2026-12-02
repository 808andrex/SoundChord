<div align="center">

<br/>
<br/>

<img src="Logo.png" alt="SoundChord app icon" width="200" />

# SoundChord

### Cliente Modular y Estético de YouTube Music

<br/>

[![Latest release](https://img.shields.io/github/v/release/808andrex/SoundChord?style=for-the-badge&labelColor=0d1117)](https://github.com/808andrex/SoundChord/releases)
[![License](https://img.shields.io/github/license/808andrex/SoundChord?style=for-the-badge&labelColor=0d1117)](https://github.com/808andrex/SoundChord/blob/main/LICENSE)
[![Downloads](https://img.shields.io/github/downloads/808andrex/SoundChord/total?style=for-the-badge&labelColor=0d1117)](https://github.com/808andrex/SoundChord/releases)
[![Platform](https://img.shields.io/badge/Android-10%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white&labelColor=0d1117)](https://github.com/808andrex/SoundChord/releases)

<br/>

[**English**](README.md) · [**Español**](README.es.md)

<br/>

[**Descargar APK**](#download) · [**Características**](#features) · [**Novedades v1.3.2**](#whats-new) · [**Arquitectura**](#architecture) · [**Créditos**](#contributing) · [**Privacidad**](#privacy) · [**Aviso Legal**](#disclaimer)

</div>

> [!IMPORTANT]
> SoundChord es una aplicación independiente de código abierto y no está afiliada, respaldada ni vinculada oficialmente con YouTube o Google.

---

<div align="center">

<h1><a id="features"></a>Características Destacadas</h1>

<table>
  <tr>
    <td width="50%" valign="top">

#### Reproducción y Audio
- **Streaming de Alta Fidelidad & USB DAC** — Búsqueda y reproducción desde YouTube Music con soporte para formatos sin pérdidas (FLAC / Lossless / DSD), salida *bit-perfect* USB DAC con memoria de volumen por dispositivo y códecs Bluetooth *lossless* (LDAC, LHDC, aptX Lossless).
- **Radio Global & Estaciones Personalizadas** — Emisoras organizadas por género y país con degradados vibrantes estilo Apple Music, rotación automática de servidores espejo, estaciones personalizadas, menús contextuales *Liquid Glass* e historial reciente.
- **AutoMix & Reproducción sin pausas (*Gapless*)** — Mezclas inteligentes emparejadas por tempo (BPM) y tonalidad con barra de progreso animada, fundido cruzado en siguiente/anterior y pausa automática en álbumes para conservar transiciones originales.
- **Reconocimiento musical (Shazam) + Historial** — Identificación de canciones en tiempo real mediante el micrófono con historial local persistente, buscador instantáneo y reproducción directa.
- **Sesiones Escuchar Juntos & Copias en Google Drive** — Control remoto en tiempo real entre dispositivos y respaldo opcional de tu historial *Replay*, playlists guardadas y ajustes en Google Drive.
- **Descargas Durables & Scrobbling Offline** — Recuperación automática de descargas pendientes, metadatos embebidos, integración de audio local y cola persistente offline para Last.fm y ListenBrainz.

    </td>
    <td width="50%" valign="top">

#### Experiencia e Interfaz
- **Inicio Híbrido Editorial & Integración con Apple Music** — Pantalla de Inicio híbrida con caché en Room que combina tu biblioteca y YouTube Music con estantes dinámicos por franja horaria, carrusel Hero animado (*Favorites Mix*, *Nueva música*, *Estación del usuario* y *Por descubrir*), importación directa de playlists de Apple Music e interruptor en vivo para alternar entre diseño Editorial y Clásico.
- **Explorar Renovado, Charts & Estados de Ánimo** — Pestaña *Explorar* con secciones por país (*Toda la gente está escuchando*, *Top 100 diario*, *Éxitos por ciudad*) y pantallas dedicadas para **Charts** en vivo y **Estados de ánimo y géneros**.
- **Diseño "Liquid Glass" & Animaciones estilo iOS** — Tarjetas flotantes translúcidas adaptativas a Tema Claro y Oscuro, portadas de álbum/lista a pantalla completa por defecto, portadas animadas, transiciones compartidas AGSL y Spotify Canvas.
- **Widgets de Inicio & Estadísticas Replay** — Widgets rediseñados al estilo Apple Music / iOS y pantalla de *Resumen / Replay* con filtro de periodos (*Semanal*, *Mensual*, *Anual*, *De siempre*).
- **Gestión Rápida de Cola y Playlists** — Creación y edición de playlists con selector de portada, guardado unificado `+` / `✓` conservando el curador original, selección múltiple y gestos al deslizar en la cola, e insignia circular de Aleatorio/Autoplay.
- **Letras Sincronizadas & Actualizador OTA Verificado** — Letras palabra por palabra estilo Apple Music (LRCLIB, BiniLyrics, Genius) y actualizador automático desde GitHub Releases con verificación SHA-256 y notas bilingües.

    </td>
  </tr>
</table>

</div>

---

<div align="center">

<h1><a id="whats-new"></a>Novedades en v1.3.2</h1>

</div>

- **Inicio Híbrido con Integración Editorial de Apple Music:** Nueva arquitectura híbrida con caché local en Room que combina los bloques de tu biblioteca y YouTube Music con estantes dinámicos por franja horaria, carrusel Hero animado (*Top selecciones para ti*), *Emisoras para ti*, *Playlists para ti*, *Imprescindibles* y el interruptor **Secciones editoriales** en Ajustes para alternar en tiempo real entre el diseño Editorial y el Inicio clásico v1.3.
- **Explorar Renovado, Charts en Vivo & Estados de Ánimo:** Nuevas secciones editoriales por país (*Toda la gente está escuchando*, *Top 100 diario*, *Éxitos por ciudad*, *Playlists actualizadas*, *Últimos lanzamientos*) junto con el menú *Más para explorar* y pantallas dedicadas para **Charts** (Top 50 canciones, Lista por ciudad, Top 100 de hoy, Top 30 álbumes) y **Estados de ánimo y géneros**.
- **Importación de Playlists de Apple Music, Portadas Animadas & Guardado Unificado:** Búsqueda e importación directa de playlists editoriales de Apple Music con emparejamiento preciso de pistas, portadas animadas y secciones relacionadas (*Videos*, *Más del artista*, *Aparece en*, *Quizás también te interese*) en álbumes y listas, además de guardado rápido `+` / `✓` con respaldo en Google Drive.
- **Selector de Periodos en Resumen / Replay & Ajustes Optimizados:** Cambio reactivo por periodo (*Semanal*, *Mensual*, *Anual*, *De siempre*) en *Resumen / Replay* excluyendo emisoras de radio y videoclips de los minutos escuchados, junto con la opción **Portada de álbum/lista a pantalla completa** activada por defecto.
- **Estabilidad de Audio, USB DAC & Seguridad (*BitChord v1.10.1*):** Unificación de controles externos sin reconstruir colas, corrección de deriva en USB DAC y memoria de volumen por dispositivo, soporte Bluetooth *lossless*, recuperación automática de descargas pendientes, cola offline para *scrobbling* y verificación SHA-256 de actualizaciones.

---

<div align="center">

<h1><a id="architecture"></a>Arquitectura y Stack Tecnológico</h1>

</div>

SoundChord está construido bajo una arquitectura **Kotlin Multiplatform / Android Modular** diseñada para mantener las funcionalidades propias desacopladas del núcleo de reproducción:

- **Lenguaje & UI:** Kotlin, Jetpack Compose, Material 3, Haze (Glassmorphism) y shaders AGSL nativos.
- **Motor de Audio:** Media3 / ExoPlayer con soporte para procesamiento de audio de alta resolución, salida *bit-perfect* USB DAC, AutoMix, crossfade dinámico, reproducción *gapless* y sesiones remotas.
- **Estructura Modular:**
  - `:app` — Punto de entrada Android, navegación principal, widgets, copias de seguridad en Google Drive, actualizador OTA verificado por SHA-256 y vistas específicas de plataforma.
  - `:shared` & `:sharedUi` — Lógica compartida, clientes API editoriales, componentes de interfaz del reproductor, animaciones, recursos multiplataforma y modelos de dominio.
  - `:soundchord:features` — Módulo dedicado para las extensiones exclusivas de SoundChord (*Radio Browser & Estaciones*, *Shazam & Historial*, diálogos *Liquid Glass* y selector de *Salida de audio*).

---

<div align="center">

<h1><a id="download"></a>Descargas (Versión 1.3.2)</h1>

<a href="https://github.com/808andrex/SoundChord/releases/latest" target="_blank" rel="noopener noreferrer"><img src="https://cdn.jsdelivr.net/gh/JMcrafter26/badges@main/src/assets/supported/android/cozy.svg" alt="Descargar SoundChord para Android" height="55"/></a>

Obtén el APK oficial firmado desde la sección de [Releases de GitHub](https://github.com/808andrex/SoundChord/releases/latest) (elige **`arm64-v8a`** para la mayoría de teléfonos Android modernos, o **`universal`** si desconoces tu arquitectura).

### ⚠️ Nota sobre la instalación (Play Protect)

Al instalar el APK por primera vez fuera de Google Play, Android puede mostrar la ventana *"Se recomienda analizar la app"* debido a que cada versión compilada genera una firma digital única:

1. Pulsa **Analizar app** para completar la verificación automática de seguridad de Google (recomendado).
2. Si prefieres omitir el análisis, toca en **Más detalles** y selecciona **Instalar de todos modos**.

*SoundChord es 100% seguro, de código abierto y sin rastreadores comerciales.*

</div>

---

<div align="center">

<h1><a id="contributing"></a>Créditos y Origen</h1>

SoundChord es un fork modular desarrollado por [808andrex](https://github.com/808andrex), basado originalmente en el proyecto de código abierto **BitChord** de [kushagrasinghx](https://github.com/kushagrasinghx).

Gracias a la comunidad de desarrolladores y proyectos open-source que hicieron posible este reproductor.

</div>

---

<div align="center">

<h1><a id="privacy"></a>Privacidad</h1>

SoundChord almacena tu historial *Replay*, descargas y preferencias de forma local en tu dispositivo. Las copias de seguridad opcionales en Google Drive utilizan únicamente el permiso limitado `drive.appdata` (`https://www.googleapis.com/auth/drive.appdata`) para almacenar los respaldos exclusivamente en la carpeta privada oculta de la aplicación (`appDataFolder`), sin acceso a tus archivos personales.

Consulta la [Política de Privacidad completa (`PRIVACY.md`)](https://github.com/808andrex/SoundChord/blob/main/PRIVACY.md) para más detalles.

</div>

---

<div align="center">

<h1><a id="disclaimer"></a>Aviso Legal</h1>

SoundChord es un cliente de audio de código abierto desarrollado estrictamente con fines educativos y de investigación personal.

- **Sin Alojamiento de Archivos:** SoundChord no aloja ni distribuye archivos de audio con derechos de autor. Funciona exclusivamente como un cliente para indexar la biblioteca local del teléfono o reproducir contenido mediante fuentes y APIs públicas.
- **Licencia Copyleft:** Publicado bajo la licencia **GNU General Public License v3.0 (GPLv3)**.

</div>
