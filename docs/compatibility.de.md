# Kompatibilität

Wiedergabe-Unterstützung der Desktop-App (libmpv/FFmpeg), gemessen mit der CI-Codec-Matrix an synthetischen Testmedien (`scripts/make-codec-samples.sh`, `c0replayer --codec-matrix`). Diese Seite wird von `scripts/make-compat-doc.py` erzeugt; aufgeführt sind nur gemessene Ergebnisse.

## Video-Codecs

| Format | Windows | Linux |
|---|---|---|
| H.264 8-Bit 4:2:0 | Unterstützt und getestet | Unterstützt und getestet |
| H.264 High 10 (10-Bit) | Unterstützt und getestet | Unterstützt und getestet |
| H.264 4:2:2 | Unterstützt und getestet | Unterstützt und getestet |
| H.264 4:4:4 | Unterstützt und getestet | Unterstützt und getestet |
| H.264 interlaced (Halbbilder) | Unterstützt und getestet | Unterstützt und getestet |
| HEVC 8-Bit | Unterstützt und getestet | Unterstützt und getestet |
| HEVC 10-Bit | Unterstützt und getestet | Unterstützt und getestet |
| AV1 | Unterstützt und getestet | Unterstützt und getestet |
| VP8 | Unterstützt und getestet | Unterstützt und getestet |
| VP9 8-Bit | Unterstützt und getestet | Unterstützt und getestet |
| VP9 10-Bit | Unterstützt und getestet | Unterstützt und getestet |
| MPEG-2 | Unterstützt und getestet | Unterstützt und getestet |
| MPEG-4 Part 2 | Unterstützt und getestet | Unterstützt und getestet |
| Theora | Unterstützt und getestet | Unterstützt und getestet |
| Motion JPEG | Unterstützt und getestet | Unterstützt und getestet |
| ProRes | Unterstützt und getestet | Unterstützt und getestet |

## Audio-Codecs

| Format | Windows | Linux |
|---|---|---|
| AAC | Unterstützt und getestet | Unterstützt und getestet |
| MP3 | Unterstützt und getestet | Unterstützt und getestet |
| AC-3 | Unterstützt und getestet | Unterstützt und getestet |
| E-AC-3 | Unterstützt und getestet | Unterstützt und getestet |
| Opus | Unterstützt und getestet | Unterstützt und getestet |
| Vorbis | Unterstützt und getestet | Unterstützt und getestet |
| FLAC | Unterstützt und getestet | Unterstützt und getestet |
| PCM | Unterstützt und getestet | Unterstützt und getestet |
| ALAC | Unterstützt und getestet | Unterstützt und getestet |
| DTS | Unterstützt und getestet | Unterstützt und getestet |

## Container

| Format | Windows | Linux |
|---|---|---|
| MP4 | Unterstützt und getestet | Unterstützt und getestet |
| Matroska (MKV) | Unterstützt und getestet | Unterstützt und getestet |
| WebM | Unterstützt und getestet | Unterstützt und getestet |
| MPEG-TS | Unterstützt und getestet | Unterstützt und getestet |
| QuickTime MOV | Unterstützt und getestet | Unterstützt und getestet |
| AVI | Unterstützt und getestet | Unterstützt und getestet |
| Ogg | Unterstützt und getestet | Unterstützt und getestet |
| FLV | Unterstützt und getestet | Unterstützt und getestet |

## Untertitel

| Format | Windows | Linux |
|---|---|---|
| SRT (eingebettet) | Unterstützt und getestet | Unterstützt und getestet |
| ASS/SSA (eingebettet) | Unterstützt und getestet | Unterstützt und getestet |
| WebVTT (eingebettet) | Unterstützt und getestet | Unterstützt und getestet |
| mov_text (eingebettet) | Unterstützt und getestet | Unterstützt und getestet |

## Testumgebung

- Windows: Windows Server 2025 amd64, mpv v0.42.0 (LGPL build), FFmpeg n9.0.3
- Linux: Linux amd64, mpv 0.37.0, FFmpeg 6.1.1-3ubuntu5

Hardware-Dekodierung, HDR-Ausgabe, Audio-Passthrough zum AV-Receiver und Google Cast sind auf echter Hardware verifiziert; die Unterstützung hängt weiterhin von Gerät, Treiber und Codec ab. Die Tabelle betrifft nur Wiedergabe mit Software-Dekodierung.

## Android

Noch nicht verifiziert. Die Wiedergabe nutzt Media3/MediaCodec, Codec- und Container-Unterstützung ist daher gerätespezifisch.
