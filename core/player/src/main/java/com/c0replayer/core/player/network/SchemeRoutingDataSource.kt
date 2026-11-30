package com.c0replayer.core.player.network

import android.net.Uri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener

/**
 * Leitet `udp://`/`rtp://` an [UdpStreamDataSource] weiter, alles andere an [upstream] (HTTP mit
 * Download-Cache). Die Wahl fällt erst beim Öffnen, weil ExoPlayer DataSources vor der URI erzeugt.
 */
@UnstableApi
class SchemeRoutingDataSourceFactory(private val upstream: DataSource.Factory) : DataSource.Factory {
    override fun createDataSource(): DataSource = SchemeRoutingDataSource(upstream)
}

@UnstableApi
private class SchemeRoutingDataSource(private val upstream: DataSource.Factory) : DataSource {
    private val listeners = mutableListOf<TransferListener>()
    private var active: DataSource? = null

    override fun addTransferListener(transferListener: TransferListener) {
        listeners += transferListener
        active?.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        check(active == null) { "DataSource bereits geöffnet" }
        val source = if (UdpStreamDataSource.handles(dataSpec.uri.scheme)) UdpStreamDataSource() else upstream.createDataSource()
        listeners.forEach(source::addTransferListener)
        active = source
        return source.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        checkNotNull(active) { "DataSource nicht geöffnet" }.read(buffer, offset, length)

    override fun getUri(): Uri? = active?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = active?.responseHeaders ?: emptyMap()

    override fun close() {
        val source = active ?: return
        try {
            source.close()
        } finally {
            active = null
        }
    }
}
