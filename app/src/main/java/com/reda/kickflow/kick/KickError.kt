package com.reda.kickflow.kick

import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.ServerResponseException
import java.io.IOException
import kotlinx.serialization.SerializationException

sealed interface KickError {
    data object Network : KickError
    data class Http(val status: Int) : KickError
    data object Decode : KickError
    data object Unknown : KickError
}

class KickException(val error: KickError) : Exception(error.toString())

suspend fun <T> kickRequest(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (e: KickException) {
    Result.failure(e)
} catch (e: ClientRequestException) {
    Result.failure(KickException(KickError.Http(e.response.status.value)))
} catch (e: ServerResponseException) {
    Result.failure(KickException(KickError.Http(e.response.status.value)))
} catch (e: IOException) {
    Result.failure(KickException(KickError.Network))
} catch (e: SerializationException) {
    Result.failure(KickException(KickError.Decode))
} catch (e: Exception) {
    Result.failure(KickException(KickError.Unknown))
}

// The HTTP status behind a failed Kick request, if it was an HTTP failure.
val Throwable.httpStatus: Int?
    get() = ((this as? KickException)?.error as? KickError.Http)?.status
