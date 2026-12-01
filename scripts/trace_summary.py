#!/usr/bin/env python3
"""Fasst einen Perfetto-Trace aus scripts/device-journeys.sh zusammen (Triage nach .claude/skills/android-profiler):
Datenverlust, App-Starts, Main-Thread-Zustände und die teuersten Main-Thread-Slices der App.

Nutzung (CI, benötigt `pip install perfetto`): trace_summary.py <trace.pftrace> >> journey.md
"""
from __future__ import annotations

import sys

from perfetto.trace_processor import TraceProcessor

PKG = "com.c0replayer.mobile"


def rows(tp: TraceProcessor, sql: str):
    return list(tp.query(sql))


def main() -> int:
    tp = TraceProcessor(trace=sys.argv[1])
    print("\n## Perfetto-Auswertung (Emulator, Richtwerte)")
    loss = rows(tp, "SELECT name, value FROM stats WHERE severity IN ('data_loss','error') AND value > 0")
    print(f"- Datenverlust/Fehler im Trace: {', '.join(f'{r.name}={r.value}' for r in loss) or 'keine'}")
    try:
        starts = rows(tp, f"""
            INCLUDE PERFETTO MODULE android.startup.startups;
            SELECT package, startup_type, dur / 1e6 AS ms FROM android_startups""")
        for r in starts:
            print(f"- App-Start {r.package} ({r.startup_type}): {r.ms:.0f} ms")
        if not starts:
            print("- App-Start: im Trace nicht erkannt")
    except Exception as e:  # Stdlib-Modul fehlt in alten Trace-Processor-Versionen
        print(f"- App-Start: nicht auswertbar ({type(e).__name__})")
    try:
        brk = rows(tp, f"""
            INCLUDE PERFETTO MODULE android.startup.startups;
            SELECT s.name, COUNT(*) AS n, SUM(s.dur) / 1e6 AS total, MAX(s.dur) / 1e6 AS longest
            FROM android_startups st
            JOIN android_startup_processes sp USING (startup_id)
            JOIN process p ON p.upid = sp.upid
            JOIN thread t ON t.upid = p.upid AND t.tid = p.pid
            JOIN thread_track tt ON tt.utid = t.utid
            JOIN slice s ON s.track_id = tt.id AND s.ts BETWEEN st.ts AND st.ts + st.dur
            WHERE st.package = '{PKG}' AND s.depth <= 1
            GROUP BY s.name ORDER BY total DESC LIMIT 10""")
        if brk:
            print("- Main-Thread im Startfenster (teuerste Slices):")
            for r in brk:
                print(f"  - `{r.name[:80]}`: {r.n}×, gesamt {r.total:.0f} ms, längster {r.longest:.0f} ms")
    except Exception as e:
        print(f"- Start-Aufschlüsselung: nicht auswertbar ({type(e).__name__}: {str(e)[:120]})")
    diag = rows(tp, f"""
        SELECT (SELECT COUNT(*) FROM process WHERE name GLOB '{PKG}*') AS procs,
               (SELECT COUNT(*) FROM thread JOIN process USING (upid) WHERE process.name GLOB '{PKG}*') AS threads,
               (SELECT COUNT(*) FROM slice) AS slices""")[0]
    print(f"- Trace-Inhalt: {diag.procs} App-Prozess(e), {diag.threads} App-Threads, {diag.slices} Slices gesamt")
    states = rows(tp, f"""
        SELECT ts.state, SUM(ts.dur) / 1e6 AS ms FROM thread_state ts
        JOIN thread t USING (utid) JOIN process p USING (upid)
        WHERE p.name GLOB '{PKG}*' AND t.tid = p.pid GROUP BY ts.state ORDER BY ms DESC""")
    if states:
        print("- Main-Thread-Zustände: " + ", ".join(f"{r.state} {r.ms:.0f} ms" for r in states))
    top = rows(tp, f"""
        SELECT s.name, COUNT(*) AS n, SUM(s.dur) / 1e6 AS total, MAX(s.dur) / 1e6 AS longest FROM slice s
        JOIN thread_track tt ON s.track_id = tt.id JOIN thread t USING (utid) JOIN process p USING (upid)
        WHERE p.name GLOB '{PKG}*' AND t.tid = p.pid AND s.depth = 0
        GROUP BY s.name ORDER BY total DESC LIMIT 8""")
    if top:
        print("- Teuerste Main-Thread-Slices:")
        for r in top:
            print(f"  - `{r.name[:80]}`: {r.n}×, gesamt {r.total:.0f} ms, längster {r.longest:.0f} ms")
    # Aufschlüsselung des längsten Main-Thread-Frames: teuerste Unter-Slices (exklusive Zeit) aller Ebenen.
    worst = rows(tp, f"""
        SELECT s.id, s.dur / 1e6 AS ms FROM slice s JOIN thread_track tt ON s.track_id = tt.id
        JOIN thread t USING (utid) JOIN process p USING (upid)
        WHERE p.name GLOB '{PKG}*' AND t.tid = p.pid AND s.name LIKE 'Choreographer#doFrame%'
        ORDER BY s.dur DESC LIMIT 1""")
    if worst:
        inner = rows(tp, f"""
            SELECT d.name, COUNT(*) AS n,
                   SUM(d.dur - COALESCE((SELECT SUM(c.dur) FROM slice c WHERE c.parent_id = d.id), 0)) / 1e6 AS self_ms
            FROM descendant_slice({worst[0].id}) d GROUP BY d.name ORDER BY self_ms DESC LIMIT 12""")
        st = rows(tp, f"""
            SELECT ts.state, SUM(MIN(ts.ts + ts.dur, f.ts + f.dur) - MAX(ts.ts, f.ts)) / 1e6 AS ms
            FROM slice f JOIN thread_track tt ON f.track_id = tt.id JOIN thread_state ts ON ts.utid = tt.utid
            WHERE f.id = {worst[0].id} AND ts.ts < f.ts + f.dur AND ts.ts + ts.dur > f.ts
            GROUP BY ts.state ORDER BY ms DESC""")
        print(f"- Längster Frame ({worst[0].ms:.0f} ms), Main-Thread-Zustände darin: "
              + ", ".join(f"{r.state} {r.ms:.0f} ms" for r in st))
        sleeps = rows(tp, f"""
            SELECT ts.dur / 1e6 AS ms, ts.blocked_function AS fn, wt.name AS waker, wp.name AS waker_proc,
                   (SELECT GROUP_CONCAT(name, ' > ') FROM (
                        SELECT ws.name FROM slice ws JOIN thread_track wtt ON ws.track_id = wtt.id
                        WHERE wtt.utid = ts.waker_utid AND ws.ts <= ts.ts + ts.dur AND ws.ts + ws.dur >= ts.ts + ts.dur
                        ORDER BY ws.depth)) AS waker_slices
            FROM slice f JOIN thread_track tt ON f.track_id = tt.id JOIN thread_state ts ON ts.utid = tt.utid
            LEFT JOIN thread wt ON wt.utid = ts.waker_utid LEFT JOIN process wp ON wp.upid = wt.upid
            WHERE f.id = {worst[0].id} AND ts.state = 'S' AND ts.ts >= f.ts AND ts.ts < f.ts + f.dur
            ORDER BY ts.dur DESC LIMIT 3""")
        for r in sleeps:
            print(f"  Schlafphase {r.ms:.0f} ms, geweckt von `{r.waker}` ({r.waker_proc}); "
                  f"Funktion: {r.fn or '?'}; Weck-Thread in: {(r.waker_slices or '-')[:200]}")
        if sleeps:
            busy = rows(tp, f"""
                WITH w AS (
                    SELECT ts.ts AS s, ts.ts + ts.dur AS e FROM slice f JOIN thread_track tt ON f.track_id = tt.id
                    JOIN thread_state ts ON ts.utid = tt.utid
                    WHERE f.id = {worst[0].id} AND ts.state = 'S' AND ts.ts >= f.ts AND ts.ts < f.ts + f.dur
                    ORDER BY ts.dur DESC LIMIT 1)
                SELECT t.name AS thread, sl.name, SUM(MIN(sl.ts + sl.dur, w.e) - MAX(sl.ts, w.s)) / 1e6 AS ms
                FROM w, slice sl JOIN thread_track tt ON sl.track_id = tt.id JOIN thread t USING (utid)
                JOIN process p USING (upid)
                WHERE p.name GLOB '{PKG}*' AND t.tid != p.pid AND sl.depth <= 2
                  AND sl.ts < w.e AND sl.ts + sl.dur > w.s
                GROUP BY t.name, sl.name ORDER BY ms DESC LIMIT 10""")
            print("  Aktiv in anderen App-Threads während der längsten Schlafphase:")
            for r in busy:
                print(f"    - {r.thread}: `{r.name[:90]}` {r.ms:.0f} ms")
        print("  Teuerste Unter-Slices nach Eigenzeit:")
        for r in inner:
            print(f"  - `{r.name[:90]}`: {r.n}×, Eigenzeit {r.self_ms:.0f} ms")
    long_frames = rows(tp, f"""
        SELECT COUNT(*) AS n FROM slice s JOIN thread_track tt ON s.track_id = tt.id
        JOIN thread t USING (utid) JOIN process p USING (upid)
        WHERE p.name GLOB '{PKG}*' AND t.tid = p.pid AND s.name LIKE 'Choreographer#doFrame%' AND s.dur > 100e6""")
    print(f"- Main-Thread-Frames > 100 ms: {long_frames[0].n if long_frames else 0}")
    tp.close()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
