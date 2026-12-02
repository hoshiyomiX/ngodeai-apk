package id.ngodeai.storage

/** Penyimpanan key-value sederhana; actual: SharedPreferences (android). */
expect class KeyValueStorage {
    fun getString(key: String, def: String = ""): String
    fun putString(key: String, value: String)
}
