# Diagnostico del escaneo de MediaStore — WAV de testdata

Diagnóstico (solo lectura, sin cambios de código) del porqué los WAV de
`testdata/audio/` en `/sdcard/Music` no aparecían en la lista de la app.

- **Entorno**: emulador `pixel_api35` (API 35), app `com.example.musicapp`
  (debug), corpus: `05_con_tags.wav`, `11_Artista - Titulo.wav` y
  `tone60.wav` en `/sdcard/Music`.
- **Fecha**: 2026-12-08.

## 1. Estado encontrado (as-is)

### Consulta directa a MediaStore (adb, como shell)

```
adb shell content query --uri content://media/external/audio/media \
  --projection _id:_display_name:is_music:is_ringtone:is_notification:is_alarm:is_podcast:mime_type
```

```
Row: 0 _id=1000000018, _display_name=05_con_tags.wav,      is_music=NULL, is_ringtone=NULL, is_notification=NULL, is_alarm=NULL, is_podcast=NULL, mime_type=audio/x-wav
Row: 1 _id=1000000019, _display_name=11_Artista - Titulo.wav, is_music=NULL, is_ringtone=NULL, is_notification=NULL, is_alarm=NULL, is_podcast=NULL, mime_type=audio/x-wav
Row: 2 _id=1000000024, _display_name=tone60.wav,           is_music=1, is_ringtone=0, is_notification=0, is_alarm=0, is_podcast=0, mime_type=audio/x-wav
```

### Lista de la app (logcat, tag `MediaScan`)

Escaneo de la app a las 00:57:34 (los WAV ya llevaban ~74 min en MediaStore):

```
D MediaScan: scan: canción id=1000000024 'tone60' - <unknown> [Music] 60000 ms
I MediaScan: scan: 1 canción(es) encontradas en MediaStore
```

### Forense de las filas

Columnas adicionales de las dos filas de testdata vs `tone60.wav`:

| Columna | 05_con_tags.wav | 11_Artista - Titulo.wav | tone60.wav |
|---|---|---|---|
| `is_pending` | **1** | **1** | 0 |
| `is_music` | NULL | NULL | 1 |
| `duration` | NULL | NULL | 60000 |
| `date_modified` | NULL | NULL | 1796619173 |
| `owner_package_name` | com.android.shell | com.android.shell | com.android.shell |
| `date_added` | 2026-12-07 23:43 (74 min antes del escaneo) | ídem | 2026-12-06 22:52 |

Los archivos WAV en disco son válidos (RIFF/WAVE, PCM 22050 Hz mono 16-bit;
5 s y 3 s). Un escaneo de MediaProvider real rellena `duration`, `is_music`
y `date_modified`; estas filas tienen todo NULL, de modo que **no fueron
creadas por un escaneo**: son inserciones manuales (`content insert`, como
`com.android.shell`) que quedaron pendientes de publicar.

## 2. Respuestas

1. **¿Los WAV están en MediaStore?** Sí: las tres filas existen en
   `content://media/external/audio/media`. Pero las dos de testdata estaban
   con `IS_PENDING=1`.
2. **¿Cuáles filas aparecen en la consulta pero no en la app, o al revés?**
   - En la consulta (adb) pero **no** en la app: `05_con_tags.wav` y
     `11_Artista - Titulo.wav`.
   - En la app pero no en la consulta: ninguna (la app solo mostraba
     `tone60.wav`, que también está en la consulta).
   - **Causa**: con scoped storage, una fila `IS_PENDING=1` solo es visible
     para la app que la creó (`com.android.shell`). `adb shell content query`
     las ve porque corre como shell (propietaria) y con privilegios;
     `com.example.musicapp` no las ve. **No es un filtro de la app**:
     `MediaStoreScanner` consulta sin `selection` y devuelve toda fila visible.
3. **¿Aparecen tonos o notificaciones del sistema en la lista?** No. En este
   AVD la vista de audio externo solo contiene esos tres archivos: no hay
   ninguna fila con `is_ringtone=1`, `is_notification=1` ni `is_alarm=1`.
   (En un dispositivo real sí suelen indexarse `/Ringtones`, `/Notifications`
   y `/Alarms` con esas banderas; hoy la app no tiene ningún filtro, así que
   esas filas aparecerían si existieran.)

## 3. Acción tomada para desbloquear la verificación (estado del dispositivo, no código)

Se reindexaron los dos archivos con el broadcast de escaneo:

```
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE \
  -d file:///sdcard/Music/05_con_tags.wav
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE \
  -d "file:///sdcard/Music/11_Artista - Titulo.wav"
```

Resultado: MediaProvider publicó y escaneó las filas
(`is_pending=0`, `is_music=1`, `duration=5000` y `3000`). Escaneo siguiente
de la app: **3 canciones, coincidencia exacta con la consulta**:

```
D MediaScan: scan: canción id=1000000018 '05_con_tags' - <unknown> [Music] 5000 ms
D MediaScan: scan: canción id=1000000019 '11_Artista - Titulo' - <unknown> [Music] 3000 ms
D MediaScan: scan: canción id=1000000024 'tone60' - <unknown> [Music] 60000 ms
I MediaScan: scan: 3 canción(es) encontradas en MediaStore
```

## 4. Implicación para el futuro cambio de filtro

- La desaparición de los WAV de testdata **no** se debe a un filtro de la app
  sino al estado del dispositivo (filas pendientes de otro owner). Queda
  resuelto reindexándolas.
- El escaneo actual no filtra nada: mostraría cualquier fila visible,
  incluidos hipotéticos tonos/notificaciones del sistema. Un filtro
  (`is_music=1` o exclusión por `is_ringtone`/`is_notification`/`is_alarm`)
  solo tendrá efecto cuando existan filas así; la propuesta se decidirá
  aparte.