package id.ngodeai.storage

/** Info platform minimal utk engine routing. */
expect class PlatformInfo {
    /** ABI yang didukung perangkat, urut preferensi (android) / kosong (lain). */
    fun supportedAbis(): List<String>
    fun name(): String
}
