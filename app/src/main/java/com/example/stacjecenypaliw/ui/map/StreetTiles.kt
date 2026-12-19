package com.example.stacjecenypaliw.ui.map

import android.content.Context
import android.graphics.drawable.Drawable
import okhttp3.OkHttpClient
import okhttp3.Request
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.modules.*
import org.osmdroid.tileprovider.tilesource.ITileSource
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

// osmdroid zarządza kolejką, limitami OSM i pamięcią na dysku.
// Ograniczamy czas pojedynczego żądania, aby nie zatrzymało następnych.
internal class StreetTiles(context: Context) : MapTileProviderBasic(context, TileSourceFactory.MAPNIK) {
    override fun createDownloaderProvider(network: INetworkAvailablityCheck, source: ITileSource) =
        super.createDownloaderProvider(network, source).apply { setTileDownloader(Download) }

    private object Download : TileDownloader() {
        private val client = OkHttpClient.Builder().connectTimeout(3, TimeUnit.SECONDS)
            .callTimeout(8, TimeUnit.SECONDS).build()
        @Volatile private var pauseUntil = 0L

        override fun downloadTile(index: Long, redirects: Int, url: String,
            cache: IFilesystemCache, source: OnlineTileSourceBase): Drawable? {
            val now = System.currentTimeMillis()
            if (now < pauseUntil) return null
            val req = Request.Builder().url(url)
                .header("User-Agent", Configuration.getInstance().userAgentValue).build()
            try {
                client.newCall(req).execute().use { response ->
                    if (response.code() == 429 || response.code() == 403) {
                        val seconds = response.header("Retry-After")?.toLongOrNull() ?: 300L
                        pauseUntil = now + seconds.coerceAtLeast(60L) * 1000L
                    }
                    if (!response.isSuccessful || response.body()?.contentType()?.type() != "image") return null
                    val bytes = response.body()?.bytes() ?: return null
                    val tile = source.getDrawable(bytes.inputStream()) ?: return null
                    val expires = source.tileSourcePolicy.computeExpirationTime(
                        response.header("Expires"), response.header("Cache-Control"), now)
                    cache.saveFile(source, index, bytes.inputStream(), expires)
                    return tile
                }
            } catch (_: IOException) {
                return null
            }
        }
    }
}
