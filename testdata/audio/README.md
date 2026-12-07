# Audio de prueba

Copia aquí tus propios archivos (grabaciones personales, música de dominio público o
material con licencia que te permita usar). **No se descarga audio con copyright.**

Nombres sugeridos y qué cubre cada uno:

## Formatos con metadatos completos (título, artista, álbum, carátula)
- `01_con_tags.mp3`
- `02_con_tags.flac`
- `03_con_tags.ogg`
- `04_con_tags.m4a`
- `05_con_tags.wav` (WAV casi nunca lleva tags; sirve como caso "sin tags")

## Formatos sin metadatos / nombres sucios (para probar fallback)
- `06_sin_tags.mp3`
- `07_sin_tags.flac`
- `08_sin_tags.ogg`
- `09_sin_tags.m4a`
- `10_sin_tags.wav`

## Casos límite útiles para el escaneo
- `11_artista - titulo.mp3` (nombre tipo "Artista - Título")
- `12_ñandú_áéíóú_中文.mp3` (Unicode en el nombre)
- `13_muy_larga_..._.flac` (nombre largo)
- `14_duracion_corta.ogg` (menos de 5 s)
- `15_duracion_larga.mp3` (más de 10 min)
- `16_cover_incrustada.m4a` (carátula embebida)
- `17_album_grande.flac` (álbum/artist con acentos)

## Letras sincronizadas
- `01_con_tags.lrc` (debe llamarse igual que el audio, cambiando solo la extensión)
- `06_sin_tags.lrc`
- `letra_desincronizada.lrc` (timestamps fuera de orden, para probar robustez)

Formato LRC mínimo:

```lrc
[ar:Artista]
[ti:Título]
[00:00.00]Primera línea
[00:03.50]Segunda línea
```

## Carpetas opcionales para probar el escaneo recursivo
- `subcarpeta/18_anidado.mp3`
- `subcarpeta/19_anidado.flac`
