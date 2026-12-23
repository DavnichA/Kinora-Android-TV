package app.kinora.tv.files

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.TransferListener
import java.io.IOException

/** Lets the player read network folders besides everything it can open itself. */
class MediaDataFactory(context: Context) : DataSource.Factory {
    private val standard = DefaultDataSource.Factory(context)

    override fun createDataSource(): DataSource = Routed(SmbData(), standard.createDataSource())

    private class Routed(private val smb: DataSource, private val standard: DataSource) : DataSource {
        private var current = standard

        override fun open(spec: DataSpec): Long {
            current = if (spec.uri.scheme == "smb") smb else standard
            return current.open(spec)
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int) = current.read(buffer, offset, length)
        override fun getUri(): Uri? = current.uri
        override fun getResponseHeaders() = current.responseHeaders
        override fun close() = current.close()
        override fun addTransferListener(listener: TransferListener) {
            smb.addTransferListener(listener)
            standard.addTransferListener(listener)
        }
    }
}

private class SmbData : BaseDataSource(true) {
    private var reader: Smb.Reader? = null
    private var uri: Uri? = null
    private var position = 0L
    private var left = 0L
    private var started = false

    override fun open(spec: DataSpec): Long {
        uri = spec.uri
        transferInitializing(spec)
        val r = try {
            Smb.Reader(spec.uri.toString())
        } catch (e: LoginNeeded) {
            throw DataSourceException(e, PlaybackException.ERROR_CODE_IO_NO_PERMISSION)
        } catch (e: IOException) {
            throw DataSourceException(e, PlaybackException.ERROR_CODE_IO_UNSPECIFIED)
        }
        reader = r
        if (spec.position > r.length) throw DataSourceException(PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE)
        position = spec.position
        left = r.length - position
        if (spec.length != C.LENGTH_UNSET.toLong()) left = minOf(left, spec.length)
        started = true
        transferStarted(spec)
        return left
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (left == 0L) return C.RESULT_END_OF_INPUT
        val n = try {
            reader!!.read(position, buffer, offset, minOf(length.toLong(), left).toInt())
        } catch (e: IOException) {
            throw DataSourceException(e, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED)
        }
        if (n < 0) return C.RESULT_END_OF_INPUT
        position += n
        left -= n
        bytesTransferred(n)
        return n
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        uri = null
        try {
            reader?.close()
        } catch (e: IOException) {
            throw DataSourceException(e, PlaybackException.ERROR_CODE_IO_UNSPECIFIED)
        } finally {
            reader = null
            if (started) {
                started = false
                transferEnded()
            }
        }
    }
}
