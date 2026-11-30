package com.c0replayer.core.parsers.xmltv

/**
 * Zaehler fuer beim XMLTV-Parsen verworfene Programme.
 * [skipped]: absichtlich uebersprungen (kein Kanal/Titel); [failed]: Zeit fehlt oder ist nicht parsebar.
 */
class XmltvParseStats {
    var skipped: Int = 0
    var failed: Int = 0
}
