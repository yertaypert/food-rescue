package com.yertaypert.foodrescue.di

import com.yertaypert.foodrescue.BuildConfig
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit

class NetworkModuleTest {
    private val requests = mutableListOf<Request>()

    // Exercise Retrofit's real request construction and Gson conversion without sending traffic.
    private fun Retrofit.respondWith(json: String): Retrofit {
        val client = (callFactory() as OkHttpClient).newBuilder().addInterceptor { chain ->
            val request = chain.request()
            requests.add(request)
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(200).message("OK").body(ResponseBody.create(null, json)).build()
        }.build()
        return newBuilder().client(client).build()
    }

    @Test fun photonUsesItsOwnHostTimeoutAndUserAgent() = runBlocking {
        val retrofit = NetworkModule.providePhotonRetrofit()
        assertEquals(3000, (retrofit.callFactory() as OkHttpClient).callTimeoutMillis())
        val json = requireNotNull(javaClass.getResource("/photon/photon-abay-pin.json")).readText()
        val api = NetworkModule.providePhotonApi(retrofit.respondWith(json))
        val query = "Абая 44 Almaty"
        assertTrue(api.suggest(query).matches().isNotEmpty())
        assertTrue(api.reverse(43.24, 76.94).matches().isNotEmpty())
        for (request in requests) {
            assertEquals("photon.komoot.io", request.url().host())
            assertEquals("FoodRescue/${BuildConfig.VERSION_NAME}", request.header("User-Agent"))
            assertNull(request.url().queryParameter("apiKey"))
        }
        val (suggest, reverse) = requests.map { it.url() }
        assertEquals("/api/", suggest.encodedPath())
        assertEquals(query, suggest.queryParameter("q"))
        assertEquals(listOf("street", "house"), suggest.queryParameterValues("layer"))
        assertEquals("/reverse", reverse.encodedPath())
        assertEquals("43.24", reverse.queryParameter("lat"))
        assertEquals("76.94", reverse.queryParameter("lon"))
    }

    @Test fun geoapifyUsesItsOwnHostKeyAndResponseFormat() = runBlocking {
        val json = """
            {"results":[{"city":"Almaty","country_code":"kz","formatted":"Abay 44",
              "street":"Abay","housenumber":"44","lat":43.24,"lon":76.94,"distance":12}]}
        """.trimIndent()
        val api = NetworkModule.provideGeoapifyApi(NetworkModule.provideGeoapifyRetrofit().respondWith(json))
        val query = "Абай 44"
        val match = api.suggest(query, "test-key").results.orEmpty().single().toMatch()
        assertEquals("Abay 44", match?.location?.displayName)
        val pin = api.reverse(43.24, 76.94, "test-key").results.orEmpty().single()
        assertEquals(match, pin.toMatch())
        for (request in requests) {
            assertEquals("api.geoapify.com", request.url().host())
            assertEquals("test-key", request.url().queryParameter("apiKey"))
            assertEquals("json", request.url().queryParameter("format"))
        }
        val (suggest, reverse) = requests.map { it.url() }
        assertEquals("/v1/geocode/autocomplete", suggest.encodedPath())
        assertEquals(query, suggest.queryParameter("text"))
        assertEquals("countrycode:kz", suggest.queryParameter("filter"))
        assertEquals("/v1/geocode/reverse", reverse.encodedPath())
        assertEquals("43.24", reverse.queryParameter("lat"))
        assertEquals("76.94", reverse.queryParameter("lon"))
    }
}
