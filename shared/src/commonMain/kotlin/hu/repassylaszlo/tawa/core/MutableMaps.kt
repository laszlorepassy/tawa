package hu.repassylaszlo.tawa.core

/** Adds [amount] to the count under [key], as `merge(key, amount, Int::plus)` does on the JVM. */
internal fun <K> MutableMap<K, Int>.addTo(key: K, amount: Int) {
    this[key] = (this[key] ?: 0) + amount
}
