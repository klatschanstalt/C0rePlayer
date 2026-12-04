# Kompatibilität

Wiedergabe-Unterstützung der Desktop-App (libmpv/FFmpeg), gemessen mit der CI-Codec-Matrix an synthetischen Testmedien (`scripts/make-codec-samples.sh`, `c0replayer --codec-matrix`). Diese Seite wird von `scripts/make-compat-doc.py` erzeugt; aufgeführt sind nur gemessene Ergebnisse.

## Video-Codecs

| Format | Windows | Linux |
|---|---|---|
| H.264 8-Bit 4:2:0 | Noch nicht verifiziert | Noch nicht verifiziert |
| H.264 High 10 (10-Bit) | Noch nicht verifiziert | Noch nicht verifiziert |
| H.264 4:2:2 | Noch nicht verifiziert | Noch nicht verifiziert |
| H.264 4:4:4 | Noch nicht verifiziert | Noch nicht verifiziert |
| H.264 interlaced (Halbbilder) | Noch nicht verifiziert | Noch nicht verifiziert |
| HEVC 8-Bit | Noch nicht verifiziert | Noch nicht verifiziert |
| HEVC 10-Bit | Noch nicht verifiziert | Noch nicht verifiziert |
| AV1 | Noch nicht verifiziert | Noch nicht verifiziert |
| VP8 | Noch nicht verifiziert | Noch nicht verifiziert |
| VP9 8-Bit | Noch nicht verifiziert | Noch nicht verifiziert |
| VP9 10-Bit | Noch nicht verifiziert | Noch nicht verifiziert |
| MPEG-2 | Noch nicht verifiziert | Noch nicht verifiziert |
| MPEG-4 Part 2 | Noch nicht verifiziert | Noch nicht verifiziert |
| Theora | Noch nicht verifiziert | Noch nicht verifiziert |
| Motion JPEG | Noch nicht verifiziert | Noch nicht verifiziert |
| ProRes | Noch nicht verifiziert | Noch nicht verifiziert |

## Audio-Codecs

| Format | Windows | Linux |
|---|---|---|
| AAC | Noch nicht verifiziert | Noch nicht verifiziert |
| MP3 | Noch nicht verifiziert | Noch nicht verifiziert |
| AC-3 | Noch nicht verifiziert | Noch nicht verifiziert |
| E-AC-3 | Noch nicht verifiziert | Noch nicht verifiziert |
| Opus | Noch nicht verifiziert | Noch nicht verifiziert |
| Vorbis | Noch nicht verifiziert | Noch nicht verifiziert |
| FLAC | Noch nicht verifiziert | Noch nicht verifiziert |
| PCM | Noch nicht verifiziert | Noch nicht verifiziert |
| ALAC | Noch nicht verifiziert | Noch nicht verifiziert |
| DTS | Noch nicht verifiziert | Noch nicht verifiziert |

## Container

| Format | Windows | Linux |
|---|---|---|
| MP4 | Noch nicht verifiziert | Noch nicht verifiziert |
| Matroska (MKV) | Noch nicht verifiziert | Noch nicht verifiziert |
| WebM | Noch nicht verifiziert | Noch nicht verifiziert |
| MPEG-TS | Noch nicht verifiziert | Noch nicht verifiziert |
| QuickTime MOV | Noch nicht verifiziert | Noch nicht verifiziert |
| AVI | Noch nicht verifiziert | Noch nicht verifiziert |
| Ogg | Noch nicht verifiziert | Noch nicht verifiziert |
| FLV | Noch nicht verifiziert | Noch nicht verifiziert |

## Untertitel

| Format | Windows | Linux |
|---|---|---|
| SRT (eingebettet) | Noch nicht verifiziert | Noch nicht verifiziert |
| ASS/SSA (eingebettet) | Noch nicht verifiziert | Noch nicht verifiziert |
| WebVTT (eingebettet) | Noch nicht verifiziert | Noch nicht verifiziert |
| mov_text (eingebettet) | Noch nicht verifiziert | Noch nicht verifiziert |

## Testumgebung

Noch keine Messung vorhanden.

Hardware-Dekodierung, HDR und Audio-Passthrough hängen von Gerät, Treiber und Codec ab und sind noch nicht verifiziert; die Tabelle betrifft nur Wiedergabe mit Software-Dekodierung.

## Android

Noch nicht verifiziert. Die Wiedergabe nutzt Media3/MediaCodec, Codec- und Container-Unterstützung ist daher gerätespezifisch.
