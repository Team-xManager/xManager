package com.xc3fff0e.xmanager.core.network

import com.xc3fff0e.xmanager.data.download.LinkSigner
import okhttp3.Interceptor
import okhttp3.Response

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
