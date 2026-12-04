#!/usr/bin/env bash
# Erzeugt legale, synthetische Testmedien (ffmpeg lavfi: testsrc2 + sine, je 3 s, 320x240) fuer die
# Codec-/Container-Matrix (`c0replayer --codec-matrix <dir> <out.json>`). Schreibt <outdir>/manifest.tsv:
# id <TAB> kategorie <TAB> codec <TAB> container <TAB> datei <TAB> beschreibung. Datei "-" = uebersprungen.
# Eine nicht verfuegbare/fehlgeschlagene Kodierung wird als uebersprungen vermerkt, nie als Abbruch.
set -euo pipefail

out="${1:?usage: make-codec-samples.sh <outdir>}"
mkdir -p "$out"
out="$(cd "$out" && pwd)"
manifest="$out/manifest.tsv"
: > "$manifest"

ENCODERS="$(ffmpeg -hide_banner -encoders 2>/dev/null || true)"
MUXERS="$(ffmpeg -hide_banner -muxers 2>/dev/null || true)"
have_enc() { grep -Eq "^ [A-Z.]{6} $1( |$)" <<<"$ENCODERS"; }
have_mux() { grep -Eq "^ .E $1( |$)" <<<"$MUXERS"; }

V_IN=(-f lavfi -i "testsrc2=size=320x240:rate=25:duration=3")
A_IN=(-f lavfi -i "sine=frequency=440:sample_rate=48000:duration=3")
FF=(ffmpeg -hide_banner -loglevel error -y)

# add <id> <kategorie> <codec> <container> <datei> <beschreibung> <benoetigte-encoder|-> <ffmpeg-args...>
add() {
  local id="$1" cat="$2" codec="$3" cont="$4" file="$5" desc="$6" need="$7"
  shift 7
  local e
  if [ "$need" != "-" ]; then
    for e in $need; do
      if ! have_enc "$e"; then
        printf '%s\t%s\t%s\t%s\t-\t%s (Encoder %s fehlt)\n' "$id" "$cat" "$codec" "$cont" "$desc" "$e" >> "$manifest"
        return 0
      fi
    done
  fi
  rm -f "$out/$file"
  if "${FF[@]}" "$@" "$out/$file" 2>"$out/$id.err" && [ -s "$out/$file" ]; then
    rm -f "$out/$id.err"
    printf '%s\t%s\t%s\t%s\t%s\t%s\n' "$id" "$cat" "$codec" "$cont" "$file" "$desc" >> "$manifest"
  else
    rm -f "$out/$file"
    printf '%s\t%s\t%s\t%s\t-\t%s (Kodierung fehlgeschlagen)\n' "$id" "$cat" "$codec" "$cont" "$desc" >> "$manifest"
  fi
  return 0
}

# --- Video (jeweils mit AAC/MP3/Opus/... passend zum Container, hier meist stumm) ---
add v-h264-8 video h264 mp4 v-h264-8.mp4 "H.264 High 8-bit 4:2:0" libx264 "${V_IN[@]}" -c:v libx264 -preset ultrafast -pix_fmt yuv420p
add v-h264-10 video h264 mkv v-h264-10.mkv "H.264 High 10 (10-bit)" libx264 "${V_IN[@]}" -c:v libx264 -preset ultrafast -pix_fmt yuv420p10le
add v-h264-422 video h264 mkv v-h264-422.mkv "H.264 4:2:2" libx264 "${V_IN[@]}" -c:v libx264 -preset ultrafast -pix_fmt yuv422p
add v-h264-444 video h264 mkv v-h264-444.mkv "H.264 4:4:4" libx264 "${V_IN[@]}" -c:v libx264 -preset ultrafast -pix_fmt yuv444p
add v-h264-interlaced video h264 ts v-h264-interlaced.ts "H.264 interlaced" libx264 "${V_IN[@]}" -c:v libx264 -preset ultrafast -pix_fmt yuv420p -flags +ildct+ilme -x264opts tff=1
add v-hevc-8 video hevc mp4 v-hevc-8.mp4 "HEVC Main 8-bit" libx265 "${V_IN[@]}" -c:v libx265 -preset ultrafast -pix_fmt yuv420p -tag:v hvc1 -x265-params log-level=none
add v-hevc-10 video hevc mkv v-hevc-10.mkv "HEVC Main 10 (10-bit)" libx265 "${V_IN[@]}" -c:v libx265 -preset ultrafast -pix_fmt yuv420p10le -x265-params log-level=none
if have_enc libaom-av1; then
  add v-av1 video av1 mp4 v-av1.mp4 "AV1 (libaom)" libaom-av1 "${V_IN[@]}" -c:v libaom-av1 -cpu-used 8 -crf 40 -b:v 0 -pix_fmt yuv420p
else
  add v-av1 video av1 mp4 v-av1.mp4 "AV1 (SVT-AV1)" libsvtav1 "${V_IN[@]}" -c:v libsvtav1 -preset 12 -pix_fmt yuv420p
fi
add v-vp8 video vp8 webm v-vp8.webm "VP8" libvpx "${V_IN[@]}" -c:v libvpx -deadline realtime -cpu-used 8 -b:v 500k
add v-vp9-8 video vp9 webm v-vp9-8.webm "VP9 8-bit" libvpx-vp9 "${V_IN[@]}" -c:v libvpx-vp9 -deadline realtime -cpu-used 8 -b:v 500k -pix_fmt yuv420p
add v-vp9-10 video vp9 mkv v-vp9-10.mkv "VP9 Profile 2 (10-bit)" libvpx-vp9 "${V_IN[@]}" -c:v libvpx-vp9 -deadline realtime -cpu-used 8 -b:v 500k -pix_fmt yuv420p10le
add v-mpeg2 video mpeg2video ts v-mpeg2.ts "MPEG-2 Video" mpeg2video "${V_IN[@]}" -c:v mpeg2video -b:v 1M -pix_fmt yuv420p
add v-mpeg4 video mpeg4 avi v-mpeg4.avi "MPEG-4 Part 2" mpeg4 "${V_IN[@]}" -c:v mpeg4 -q:v 5 -pix_fmt yuv420p
add v-theora video theora ogg v-theora.ogv "Theora" libtheora "${V_IN[@]}" -c:v libtheora -q:v 5
add v-mjpeg video mjpeg avi v-mjpeg.avi "Motion JPEG" mjpeg "${V_IN[@]}" -c:v mjpeg -q:v 5 -pix_fmt yuvj420p
add v-prores video prores mov v-prores.mov "ProRes" prores_ks "${V_IN[@]}" -c:v prores_ks -profile:v 0 -pix_fmt yuv422p10le

# --- Audio (Containerwahl passend zum Codec) ---
add a-aac audio aac mp4 a-aac.m4a "AAC-LC" aac "${A_IN[@]}" -c:a aac -b:a 96k
add a-mp3 audio mp3 mp3 a-mp3.mp3 "MP3" libmp3lame "${A_IN[@]}" -c:a libmp3lame -b:a 96k
add a-ac3 audio ac3 mkv a-ac3.mka "AC-3 (Dolby Digital)" ac3 "${A_IN[@]}" -c:a ac3 -b:a 192k
add a-eac3 audio eac3 mkv a-eac3.mka "E-AC-3 (Dolby Digital Plus)" eac3 "${A_IN[@]}" -c:a eac3 -b:a 192k
add a-opus audio opus ogg a-opus.opus "Opus" libopus "${A_IN[@]}" -c:a libopus -b:a 64k
add a-vorbis audio vorbis ogg a-vorbis.ogg "Vorbis" libvorbis "${A_IN[@]}" -c:a libvorbis -q:a 3
add a-flac audio flac mkv a-flac.mka "FLAC" flac "${A_IN[@]}" -c:a flac
add a-pcm audio pcm_s16le mkv a-pcm.wav "PCM 16-bit" pcm_s16le "${A_IN[@]}" -c:a pcm_s16le
add a-alac audio alac mov a-alac.m4a "ALAC" alac "${A_IN[@]}" -c:a alac
add a-dts audio dts mkv a-dts.mka "DTS (Core)" dca "${A_IN[@]}" -strict -2 -c:a dca -b:a 768k

# --- Container (H.264 + AAC bzw. passende Codecs) ---
add c-mp4 container h264+aac mp4 c-mp4.mp4 "MP4" "libx264 aac" "${V_IN[@]}" "${A_IN[@]}" -c:v libx264 -preset ultrafast -pix_fmt yuv420p -c:a aac -shortest
add c-mkv container h264+aac mkv c-mkv.mkv "Matroska" "libx264 aac" "${V_IN[@]}" "${A_IN[@]}" -c:v libx264 -preset ultrafast -pix_fmt yuv420p -c:a aac -shortest
add c-webm container vp8+vorbis webm c-webm.webm "WebM" "libvpx libvorbis" "${V_IN[@]}" "${A_IN[@]}" -c:v libvpx -deadline realtime -cpu-used 8 -b:v 500k -c:a libvorbis -shortest
add c-ts container h264+aac ts c-ts.ts "MPEG-TS" "libx264 aac" "${V_IN[@]}" "${A_IN[@]}" -c:v libx264 -preset ultrafast -pix_fmt yuv420p -c:a aac -shortest
add c-mov container h264+aac mov c-mov.mov "QuickTime MOV" "libx264 aac" "${V_IN[@]}" "${A_IN[@]}" -c:v libx264 -preset ultrafast -pix_fmt yuv420p -c:a aac -shortest
add c-avi container mpeg4+mp3 avi c-avi.avi "AVI" "mpeg4 libmp3lame" "${V_IN[@]}" "${A_IN[@]}" -c:v mpeg4 -q:v 5 -c:a libmp3lame -shortest
add c-ogg container theora+vorbis ogg c-ogg.ogv "Ogg" "libtheora libvorbis" "${V_IN[@]}" "${A_IN[@]}" -c:v libtheora -q:v 5 -c:a libvorbis -shortest
add c-flv container h264+aac flv c-flv.flv "FLV" "libx264 aac" "${V_IN[@]}" "${A_IN[@]}" -c:v libx264 -preset ultrafast -pix_fmt yuv420p -c:a aac -shortest

# --- Untertitel (eingebettet bzw. extern) ---
cat > "$out/sub.srt" <<'SRT'
1
00:00:00,000 --> 00:00:02,500
C0rePlayer Test

SRT
cat > "$out/sub.vtt" <<'VTT'
WEBVTT

00:00.000 --> 00:02.500
C0rePlayer Test
VTT
cat > "$out/sub.ass" <<'ASS'
[Script Info]
ScriptType: v4.00+
PlayResX: 320
PlayResY: 240

[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Default,Arial,20,&H00FFFFFF,&H000000FF,&H00000000,&H00000000,0,0,0,0,100,100,0,0,1,1,0,2,10,10,10,1

[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
Dialogue: 0,0:00:00.00,0:00:02.50,Default,,0,0,0,,C0rePlayer Test
ASS
add s-srt subtitle srt mkv s-srt.mkv "SRT eingebettet (Matroska)" libx264 "${V_IN[@]}" -i "$out/sub.srt" -c:v libx264 -preset ultrafast -pix_fmt yuv420p -c:s srt
add s-ass subtitle ass mkv s-ass.mkv "ASS/SSA eingebettet (Matroska)" libx264 "${V_IN[@]}" -i "$out/sub.ass" -c:v libx264 -preset ultrafast -pix_fmt yuv420p -c:s ass
add s-webvtt subtitle webvtt mkv s-webvtt.mkv "WebVTT eingebettet (Matroska)" libx264 "${V_IN[@]}" -i "$out/sub.vtt" -c:v libx264 -preset ultrafast -pix_fmt yuv420p -c:s webvtt
add s-movtext subtitle mov_text mp4 s-movtext.mp4 "mov_text eingebettet (MP4)" libx264 "${V_IN[@]}" -i "$out/sub.srt" -c:v libx264 -preset ultrafast -pix_fmt yuv420p -c:s mov_text

echo "manifest: $(grep -vc $'\t-\t' "$manifest" || true) erzeugt, $(grep -c $'\t-\t' "$manifest" || true) uebersprungen"
