package id.ngodeai.data

/** Helper URL gateway (trim trailing slash). */
object GatewayUrl {
    fun trimBase(b: String) = b.trim().trimEnd('/')
}

/** Pasangan kredensial aktif. */
data class ProviderCreds(val apiKey: String, val baseUrl: String)
