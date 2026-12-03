package id.ngodeai.data

/** Helper URL gateway (trim trailing slash). */
object GatewayUrl {
    fun trimBase(b: String) = b.trim().trimEnd('/')
}
