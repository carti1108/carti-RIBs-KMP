package com.carti.ribs.samples.multi.network.testing

import com.carti.ribs.samples.multi.network.HttpRequest
import com.carti.ribs.samples.multi.network.HttpResponse
import com.carti.ribs.samples.multi.network.HttpTransport

/** 받은 요청을 [requests]에 쌓고, 정해 둔 [response]를 돌려주거나 [failure]를 던지는 [HttpTransport]. */
class FakeHttpTransport(
    private val response: HttpResponse? = null,
    private val failure: Throwable? = null,
) : HttpTransport {
    private val recorded = mutableListOf<HttpRequest>()

    /** 받은 순서대로의 요청. */
    val requests: List<HttpRequest> get() = recorded.toList()

    override suspend fun send(request: HttpRequest): HttpResponse {
        recorded += request
        failure?.let { throw it }
        return checkNotNull(response) { "응답이나 실패 중 하나를 줘야 한다" }
    }
}
