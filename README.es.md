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
- **Radio Global & Estaciones Personalizadas** — Emisoras organizadas por género y país con degradados vibrantes estilo Apple Music, rotación automática de servidores espejo, estaciones personalizadas, menús contextuales *Liquid Glass* y desplazamiento fluido sin conflictos en el buscador.
- **AutoMix & Reproducción sin pausas (*Gapless*)** — Mezclas inteligentes emparejadas por tempo (BPM) y tonalidad con barra de progreso animada, fundido cruzado en siguiente/anterior y pausa automática en álbumes para conservar transiciones originales.
- **Reconocimiento musical (Shazam) + Historial** — Identificación de canciones en tiempo real mediante el micrófono con historial local persistente, buscador instantáneo y reproducción directa.
- **Sesiones Escuchar Juntos & Copias en Google Drive** — Control remoto en tiempo real entre dispositivos y respaldo opcional de tu historial *Replay*, playlists guardadas y ajustes en Google Drive.
- **Descargas Durables & Scrobbling Offline** — Recuperación automática de descargas pendientes, metadatos embebidos, integración de audio local y cola persistente offline para Last.fm y ListenBrainz.

    </td>
    <td width="50%" valign="top">

#### Experiencia e Interfaz
- **Inicio Híbrido Editorial & Explorar con Caché SWR** — Carga instantánea y sin parpadeos respaldada por Room y caché *Stale-While-Revalidate*, con carrusel Hero animado (*Replay '26*, *Favorites Mix*, *Nueva música*, *Estación del usuario* y *Por descubrir*), secciones por país en *Explorar* y pantallas dedicadas para **Charts** y **Estados de ánimo y géneros**.
- **Diseño Dual de Biblioteca (Apple Music & Clásico)** — Interruptor en vivo en Ajustes para alternar entre la Biblioteca clásica de SoundChord y un diseño limpio estilo Apple Music con navegación por categorías, acciones rápidas *Liquid Glass* (crear playlist e importación desde Spotify/Apple Music) y cuadrícula cronológica de *Agregadas Recientemente*.
- **SoundChord Replay '26 & Resumen Anual** — Resumen anual interactivo con tarjeta Hero animada, pantalla dedicada Replay 2026 (*Hora dorada*, rankings de canciones, fotos reales de artistas individuales) y guardado en un toque en Biblioteca y Google Drive con portada estática o animada.
- **Diseño "Liquid Glass" & Animaciones estilo iOS** — Tarjetas flotantes translúcidas adaptativas a Tema Claro y Oscuro, portadas de álbum/lista a pantalla completa por defecto, portadas animadas, transiciones compartidas AGSL y Spotify Canvas.
- **Gestión Rápida de Cola y Reordenamiento de Playlists** — Creación, edición y reordenamiento de canciones mediante arrastrar y soltar en playlists del usuario, filtrado exclusivo de canciones oficiales al añadir pistas y guardado unificado `+` / `✓`.
- **Letras Sincronizadas & Actualizador OTA Verificado** — Letras palabra por palabra estilo Apple Music (LRCLIB, BiniLyrics, Genius) y actualizador automático desde GitHub Releases con verificación SHA-256 y notas bilingües.

    </td>
  </tr>
</table>

</div>

---

<div align="center">

<h1><a id="whats-new"></a>Novedades en v1.3.2</h1>

</div>

- **SoundChord Replay '26 (Resumen Anual Interactivo):** Estrena una tarjeta Hero animada de *Replay '26* en Inicio y Explorar con rotación diaria, píldora de acceso rápido en Inicio, control remoto mediante *feature flags*, pantalla dedicada Replay 2026 (*Hora dorada*, rankings personales y *Top canciones de 2026*) y guardado en un toque en Biblioteca y Google Drive con portada estática o animada.
- **Diseño Alternativo de Biblioteca estilo Apple Music:** Nuevo interruptor en vivo en Ajustes para alternar en tiempo real entre la Biblioteca clásica de SoundChord y un diseño estilo Apple Music con lista vertical de categorías, filas condicionales (*Spotify*, *Guardado en caché*, *Estaciones Favoritas*), botones de acción rápida *Liquid Glass* y cuadrícula cronológica de *Agregadas Recientemente*.
- **Caché Persistente SWR & Resolución Mejorada de Portadas:** Incorporación de caché *Stale-While-Revalidate* para abrir **Explorar** al instante, ordenamiento dinámico diario en *Top 100 diario*, listas completas en los *Mixes* de canciones, fotografías reales de artistas individuales en *Top artistas* de Replay y conservación estricta de portadas oficiales y curadores en las playlists destacadas del Hero.
- **Reordenamiento Drag-and-Drop & Selector de Canciones Depurado:** Conectada la pantalla dedicada para **Reordenar canciones** mediante arrastrar y soltar en playlists editables del usuario, filtrado del selector **Añadir a la lista** para mostrar solo playlists propias editables, ocultación de opciones de edición en listas de solo lectura (*Replay '26* y *Apple Music*) y filtrado de videoclips en **Añadir canciones**.
- **Estabilidad de Interfaz & Corrección de Scroll en Radio:** Eliminado el bloqueo de interfaz (*ANR*) en la nueva Biblioteca estilo Apple Music moviendo las operaciones de disco y ensamblaje de estado fuera del hilo principal, y corregido el conflicto de *Pull-to-Refresh* al desplazarse por los resultados de búsqueda de **Radio**.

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
