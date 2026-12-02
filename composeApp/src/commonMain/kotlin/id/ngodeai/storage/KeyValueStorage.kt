package id.ngodeai.storage

/** Penyimpanan key-value sederhana; actual: SharedPreferences (android). */
interface KeyValueStorage {
    fun getString(key: String, def: String = ""): String
    fun putString(key: String, value: String)
}
