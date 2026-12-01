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
            SELECT startup_type, dur / 1e6 AS ms FROM android_startups WHERE package = '{PKG}'""")
        for r in starts:
            print(f"- App-Start ({r.startup_type}): {r.ms:.0f} ms")
        if not starts:
            print("- App-Start: im Trace nicht erkannt")
    except Exception as e:  # Stdlib-Modul fehlt in alten Trace-Processor-Versionen
        print(f"- App-Start: nicht auswertbar ({type(e).__name__})")
    states = rows(tp, f"""
        SELECT ts.state, SUM(ts.dur) / 1e6 AS ms FROM thread_state ts
        JOIN thread t USING (utid) JOIN process p USING (upid)
        WHERE p.name = '{PKG}' AND t.is_main_thread = 1 GROUP BY ts.state ORDER BY ms DESC""")
    if states:
        print("- Main-Thread-Zustände: " + ", ".join(f"{r.state} {r.ms:.0f} ms" for r in states))
    top = rows(tp, f"""
        SELECT s.name, COUNT(*) AS n, SUM(s.dur) / 1e6 AS total, MAX(s.dur) / 1e6 AS longest FROM slice s
        JOIN thread_track tt ON s.track_id = tt.id JOIN thread t USING (utid) JOIN process p USING (upid)
        WHERE p.name = '{PKG}' AND t.is_main_thread = 1 AND s.depth = 0
        GROUP BY s.name ORDER BY total DESC LIMIT 8""")
    if top:
        print("- Teuerste Main-Thread-Slices:")
        for r in top:
            print(f"  - `{r.name[:80]}`: {r.n}×, gesamt {r.total:.0f} ms, längster {r.longest:.0f} ms")
    long_frames = rows(tp, f"""
        SELECT COUNT(*) AS n FROM slice s JOIN thread_track tt ON s.track_id = tt.id
        JOIN thread t USING (utid) JOIN process p USING (upid)
        WHERE p.name = '{PKG}' AND t.is_main_thread = 1 AND s.name LIKE 'Choreographer#doFrame%' AND s.dur > 100e6""")
    print(f"- Main-Thread-Frames > 100 ms: {long_frames[0].n if long_frames else 0}")
    tp.close()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
