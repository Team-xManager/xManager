package com.xc3fff0e.xmanager.core.network

import com.xc3fff0e.xmanager.data.download.LinkSigner
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Adds a short-lived signature to every request that goes to the xManager
 * download host, so the bucket behind it is never served to an unsigned URL.
 *
 * Signing happens here rather than at each call site: catalogue fetches, build
 * downloads, resume requests, HEAD probes and the supporters roster all use the
 * one shared client, so none of them can be forgotten.
 */
class LinkSigningInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val signed = LinkSigner.sign(original.url.toString())
        if (signed == original.url.toString()) return chain.proceed(original)

        val rewritten = original.newBuilder()
            .url(signed)
            .build()
        return chain.proceed(rewritten)
    }
}
