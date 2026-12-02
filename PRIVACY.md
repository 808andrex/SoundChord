---
layout: default
title: Política de Privacidad / Privacy Policy — SoundChord
description: Política de Privacidad de SoundChord / SoundChord Privacy Policy
permalink: /PRIVACY.html
---

# Política de Privacidad / Privacy Policy

*Última actualización / Last updated: 24 de noviembre de 2024 / November 24, 2024*

---

## 🇪🇸 Español

SoundChord es un reproductor de música libre y de código abierto desarrollado por **808andrex**. La privacidad y el control total de tus datos son principios fundamentales en el diseño de esta aplicación.

### 1. Almacenamiento local de datos
- **Historial de reproducción y SoundChord Replay:** Todas las estadísticas de escucha, canciones reproducidas, listas de reproducción personalizadas y datos de Replay se calculan y almacenan **exclusivamente de forma local en tu dispositivo**.
- **Descargas y archivos multimedia:** La música, pistas descargadas, carátulas y archivos de caché se guardan en el almacenamiento interno de tu dispositivo.
- **Sin servidores propios:** SoundChord no cuenta con servidores centrales, bases de datos remotas ni servicios analíticos que recopilen, rastreen o almacenen información sobre tus hábitos de escucha o tu identidad.

### 2. Copias de seguridad en Google Drive (Opcional)
- La función de copia de seguridad y restauración en la nube mediante Google Drive es totalmente **opcional** y requiere tu autorización explícita.
- SoundChord solicita únicamente el permiso de alcance limitado `drive.appdata`:
  ```text
  https://www.googleapis.com/auth/drive.appdata
  ```
- **Alcance restringido (`appDataFolder`):** Este permiso almacena las copias de seguridad **única y exclusivamente** en la carpeta privada oculta de la aplicación (`appDataFolder`) dentro de tu Google Drive. SoundChord **no tiene acceso ni puede ver, leer, modificar o eliminar** ninguno de tus archivos personales, documentos, fotos o carpetas de tu cuenta de Google Drive.
- Las copias de seguridad se transfieren de forma cifrada mediante las APIs oficiales de Google directamente entre tu dispositivo y tu propia cuenta de almacenamiento.

### 3. Servicios de terceros y streaming
- **YouTube / YouTube Music:** Al buscar o reproducir contenido de streaming, las solicitudes se realizan directamente desde tu dispositivo a las APIs y servidores correspondientes. SoundChord no intermedia, no almacena ni analiza dicho tráfico.
- **Radio por Internet:** La sintonización de emisoras en vivo se conecta directamente a las transmisiones públicas de audio proporcionadas por las estaciones seleccionadas.
- **Sin rastreadores publicitarios:** SoundChord no incluye librerías de seguimiento publicitario (ad trackers), redes de anuncios ni kits de desarrollo de software (SDKs) de monetización.

### 4. No venta ni cesión de datos
SoundChord **no vende, no alquila, no monetiza ni comparte** ninguna clase de información personal o hábitos de uso con empresas externas, anunciantes ni intermediarios. Tus datos te pertenecen a ti.

### 5. Permisos del dispositivo
La aplicación solicita únicamente los permisos estrictamente necesarios para su funcionamiento esencial:
- **Internet y estado de red:** Para el streaming de música, radio en vivo, búsqueda y sincronización de copias de seguridad autorizadas.
- **Almacenamiento / Multimedia:** Para leer archivos de audio locales y almacenar pistas descargadas.
- **Notificaciones y servicio en primer plano:** Para mantener la reproducción multimedia activa en segundo plano con controles en el centro de notificaciones y la pantalla de bloqueo.
- **Bluetooth / Dispositivos cercanos:** Para detectar auriculares y dispositivos de audio externos.

### 6. Código abierto y transparencia
SoundChord es un proyecto de código abierto publicado bajo licencia GPL-3.0. Cualquier usuario o desarrollador puede auditar el código fuente completo, verificar su funcionamiento y comprobar que se respetan estas directrices de privacidad.

### 7. Contacto
Si tienes preguntas, dudas o sugerencias respecto a esta política de privacidad o sobre el funcionamiento de la aplicación, puedes contactarnos a través de:
- **Correo electrónico:** [808andrex@gmail.com](mailto:808andrex@gmail.com)
- **Repositorio oficial en GitHub:** [https://github.com/808andrex/SoundChord](https://github.com/808andrex/SoundChord)

---

## 🇬🇧 English

SoundChord is a free and open-source music player developed by **808andrex**. User privacy and full local control over your personal data are foundational principles of this application.

### 1. Local Data Storage
- **Playback History and SoundChord Replay:** All listening statistics, play counts, custom playlists, and Replay summaries are calculated and stored **exclusively and locally on your device**.
- **Downloads and Media:** Downloaded tracks, album artwork, and temporary cache files reside strictly on your device's local storage.
- **No Central Servers:** SoundChord does not operate telemetry servers, analytics backends, or remote databases to harvest, track, or monitor your listening habits or personal identity.

### 2. Google Drive Backups (Optional)
- Cloud backup and restore integration via Google Drive is entirely **optional** and requires your explicit consent.
- SoundChord requests only the narrow and limited `drive.appdata` OAuth scope:
  ```text
  https://www.googleapis.com/auth/drive.appdata
  ```
- **Strictly Scoped Access (`appDataFolder`):** This permission stores backups **solely and exclusively** in the application's hidden private folder (`appDataFolder`) on your Google Drive. SoundChord **has no access to and cannot view, read, modify, or delete** any of your personal files, documents, photos, or folders stored in your Google Drive.
- Backup transfers occur securely and encrypted via official Google APIs directly between your device and your personal cloud storage.

### 3. Third-Party Services and Streaming
- **YouTube / YouTube Music:** When searching or streaming music, network requests are dispatched directly from your device to the respective content servers. SoundChord does not proxy, inspect, or retain your streaming requests.
- **Internet Radio:** Tuning into live radio stations establishes a direct stream to public audio broadcasts hosted by the selected stations.
- **No Advertising Trackers:** SoundChord is free of commercial advertising trackers, profiling SDKs, and data broker analytics.

### 4. No Sale or Sharing of Personal Data
SoundChord **never sells, rents, leases, monetizes, or shares** your personal information, listening patterns, or device data with third parties, advertisers, or external organizations.

### 5. Device Permissions
SoundChord requests only permissions strictly essential for audio playback and app features:
- **Internet & Network State:** For music streaming, internet radio, search features, and authorized cloud backups.
- **Storage / Media Access:** To browse and play local audio files and cache downloaded songs.
- **Notifications & Foreground Service:** To maintain persistent playback controls in the status bar and lock screen.
- **Bluetooth / Nearby Devices:** To handle output routing to headphones, speakers, and car head units.

### 6. Open Source and Transparency
SoundChord is licensed under the GPL-3.0 open-source license. The complete codebase is publicly accessible for review and auditing by the community to verify its security and privacy commitments.

### 7. Contact Information
For questions, feedback, or inquiries regarding this privacy policy or the application, please reach out via:
- **Email:** [808andrex@gmail.com](mailto:808andrex@gmail.com)
- **Official GitHub Repository:** [https://github.com/808andrex/SoundChord](https://github.com/808andrex/SoundChord)
