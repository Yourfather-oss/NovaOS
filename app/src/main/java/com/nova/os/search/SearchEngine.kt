package com.nova.os.search

/** A searchable thing. [key] is whatever the caller needs to act on the hit (package name, task id...). */
data class Candidate(val label: String, val key: String, val kind: Kind, val boost: Int = 0)

enum class Kind { App, Task }

data class Hit(val candidate: Candidate, val score: Int)

object SearchEngine {

    /**
     * Ranks candidates against [query]. Higher score is better; non-matches are dropped.
     * Order of preference: exact > prefix > word-prefix > substring > in-order letters (fuzzy).
     */
    fun rank(query: String, items: List<Candidate>, limit: Int = 24): List<Hit> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return items.mapNotNull { c ->
            val s = score(q, c.label.lowercase())
            if (s <= 0) null else Hit(c, s + c.boost)
        }.sortedWith(compareByDescending<Hit> { it.score }.thenBy { it.candidate.label.lowercase() })
            .take(limit)
    }

    internal fun score(q: String, label: String): Int {
        if (label == q) return 1000
        if (label.startsWith(q)) return 800 - (label.length - q.length).coerceAtMost(100)
        val words = label.split(' ', '-', '_', '.')
        if (words.any { it.startsWith(q) }) return 600
        if (label.contains(q)) return 400
        // fuzzy: every query letter appears in order; tighter spans score higher
        var li = 0
        var first = -1
        var last = -1
        for (ch in q) {
            if (ch == ' ') continue
            val idx = label.indexOf(ch, li)
            if (idx < 0) return 0
            if (first < 0) first = idx
            last = idx
            li = idx + 1
        }
        val span = last - first + 1
        val tight = (q.count { it != ' ' }.toFloat() / span)
        return if (tight >= 0.5f) 100 + (tight * 100).toInt() else 0
    }
}

/** Tiny arithmetic evaluator for the inline calculator: + - * / ^ % parentheses, decimals, unary minus. */
object Calc {
    fun eval(input: String): Double? {
        val s = input.replace(" ", "").replace("×", "*").replace("÷", "/").replace(",", ".")
        if (s.isEmpty() || s.none { it.isDigit() }) return null
        if (s.none { it in "+-*/^%" }) return null // a bare number is not worth showing
        return try {
            val p = Parser(s)
            val v = p.expr()
            if (p.pos != s.length || v.isNaN() || v.isInfinite()) null else v
        } catch (e: Exception) {
            null
        }
    }

    fun format(v: Double): String =
        if (v == Math.rint(v) && Math.abs(v) < 1e15) v.toLong().toString()
        else "%.10f".format(java.util.Locale.US, v).trimEnd('0').trimEnd('.')

    private class Parser(val s: String) {
        var pos = 0
        fun expr(): Double {
            var v = term()
            while (pos < s.length && (s[pos] == '+' || s[pos] == '-')) {
                val op = s[pos++]
                val r = term()
                v = if (op == '+') v + r else v - r
            }
            return v
        }
        fun term(): Double {
            var v = power()
            while (pos < s.length && (s[pos] == '*' || s[pos] == '/' || s[pos] == '%')) {
                val op = s[pos++]
                val r = power()
                v = when (op) { '*' -> v * r; '/' -> v / r; else -> v % r }
            }
            return v
        }
        fun power(): Double {
            val b = unary()
            if (pos < s.length && s[pos] == '^') { pos++; return Math.pow(b, power()) }
            return b
        }
        fun unary(): Double {
            if (pos < s.length && s[pos] == '-') { pos++; return -unary() }
            if (pos < s.length && s[pos] == '+') { pos++; return unary() }
            return atom()
        }
        fun atom(): Double {
            if (pos < s.length && s[pos] == '(') {
                pos++
                val v = expr()
                if (pos >= s.length || s[pos] != ')') throw IllegalStateException("missing )")
                pos++
                return v
            }
            val start = pos
            while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
            if (start == pos) throw IllegalStateException("number expected")
            return s.substring(start, pos).toDouble()
        }
    }
}
