package com.missedcall.reporter

/** Cleaning and validation of phone numbers typed by the user. */
object Recipients {
    enum class Error { EMPTY, INVALID, DUPLICATE }
    /** [numbers] are the cleaned non-empty numbers, [errors] maps the index in the raw list to its error. */
    data class Result(val numbers: List<String>, val errors: Map<Int, Error>) { val ok get() = errors.isEmpty() }

    fun clean(n: String) = n.replace(" ", "").replace("-", "")
    fun isValid(n: String) = Regex("^\\+?[0-9]{7,15}$").matches(clean(n))

    fun validate(raw: List<String>, requireOne: Boolean): Result {
        val errors = LinkedHashMap<Int, Error>()
        val seen = HashSet<String>()
        val numbers = ArrayList<String>()
        raw.forEachIndexed { i, r ->
            val n = clean(r)
            if (n.isEmpty()) return@forEachIndexed
            when {
                !isValid(n) -> errors[i] = Error.INVALID
                !seen.add(n) -> errors[i] = Error.DUPLICATE
                else -> numbers.add(n)
            }
        }
        if (requireOne && raw.none { clean(it).isNotEmpty() }) errors[0] = Error.EMPTY
        return Result(numbers, errors)
    }
}

/** Keeps a phone number reading left-to-right inside an Arabic sentence. */
fun showNum(s: String): String =
    if (s.any { it.isDigit() } && s.none { Character.isLetter(it) }) "\u202A" + s + "\u202C" else s
