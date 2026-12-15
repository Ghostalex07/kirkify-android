package com.ghostalex07.kirkify.data.remote.mapper

import com.ghostalex07.kirkify.domain.model.UploadError
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.ProtocolException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * Classifies transport failures. Coroutine cancellation is handled before this
 * mapper: it must propagate as CancellationException and is never converted
 * into a user-visible error.
 */
internal object NetworkFailureMapper {
    fun map(error: IOException): UploadError = when (error) {
        is SocketTimeoutException -> UploadError.RequestTimeout
        is InterruptedIOException -> UploadError.RequestTimeout
        is UnknownHostException -> UploadError.NetworkUnavailable
        is ConnectException -> UploadError.NetworkUnavailable
        is NoRouteToHostException -> UploadError.NetworkUnavailable
        is SSLException -> UploadError.UnknownError
        is ProtocolException -> UploadError.UnknownError
        is SocketException -> UploadError.NetworkUnavailable
        else -> UploadError.NetworkUnavailable
    }
}
