package com.bulent.smartnote.pdf

/**
 * **Deneysel.** PDF içerik akışındaki metin gösterim operatörlerini (`Tj`, `TJ`, `'`, `"`) yeniden
 * yazarak mevcut metni değiştirmeyi dener. Ticari SDK olmadan "metin düzenleme" mümkün mü sorusunun
 * ölçülebilir cevabı için yazıldı (ADR-0004).
 *
 * Bu sınıf yalnızca **dize değiştirir**; satır akışını, punto/konum hesabını veya font alt kümesini
 * yeniden kurmaz. Bilinen sınırlar (hepsi testlerle veya açıkça belgelenmiştir):
 *
 * - Yalnız tek baytlık kodlamalar (WinAnsi/Standard/MacRoman) güvenilir; Type0/Identity-H
 *   (gömülü alt küme fontlar) baytları glyph kimliğidir, dize eşleşmesi anlamsızdır.
 * - Metin `TJ` dizisinde birden çok parçaya bölünmüşse (ör. `[(Do) (nya)] TJ`) eşleşmez; yalnız
 *   tek dize içindeki eşleşmeler değişir.
 * - Yerine yazılan metin **ASCII** olmalıdır; Türkçe karakterler mevcut fontun alt kümesinde
 *   bulunmuyorsa doğru çizilmez (bu yüzden sessizce kabul edilmez, çağıran uyarır).
 * - Metin sığmazsa satır taşar; kaydırma/yeniden akıtma yoktur. Bu, "bozuk belge" riskinin
 *   kaynağıdır ve ürün arayüzünde vaat edilmez.
 * - Satır içi görüntü (`BI ... ID ... EI`) içeren sayfa atlanır: ikili veri metin olarak
 *   yorumlanırsa akış bozulur.
 *
 * Bu yüzden sınıf üretim yoluna bağlanmadan önce gerçek dosyalarda doğrulanmalıdır; şu an
 * yalnız `pdf` modülünün deneme kodudur ve arayüzden çağrılmaz.
 */
internal object PdfContentTextRewriter {

    data class Rewrite(val content: String, val replacements: Int)

    fun replace(content: String, target: String, replacement: String): Rewrite {
        require(target.isNotEmpty()) { "Aranan metin boş olamaz" }
        val items = tokenize(content)
        var count = 0
        val pending = ArrayList<Int>()

        items.forEachIndexed { index, item ->
            if (item.kind != Kind.OPERATOR) {
                pending += index
                return@forEachIndexed
            }
            when (item.raw) {
                "Tj", "'", "\"" -> {
                    count += replaceLastString(items, pending, target, replacement)
                }
                "TJ" -> {
                    count += replaceInLastArray(items, pending, target, replacement)
                }
            }
            pending.clear()
        }

        return Rewrite(items.joinToString(separator = "") { it.raw }, count)
    }

    private fun replaceLastString(
        items: List<Item>,
        pending: List<Int>,
        target: String,
        replacement: String,
    ): Int {
        val index = pending.lastOrNull { items[it].kind == Kind.STRING } ?: return 0
        return rewriteString(items[index], target, replacement)
    }

    private fun replaceInLastArray(
        items: List<Item>,
        pending: List<Int>,
        target: String,
        replacement: String,
    ): Int {
        val open = pending.lastOrNull { items[it].kind == Kind.ARRAY_OPEN } ?: return 0
        var count = 0
        for (position in pending.indices) {
            val itemIndex = pending[position]
            if (itemIndex <= open) continue
            val item = items[itemIndex]
            if (item.kind == Kind.ARRAY_CLOSE) break
            if (item.kind == Kind.STRING) count += rewriteString(item, target, replacement)
        }
        return count
    }

    private fun rewriteString(item: Item, target: String, replacement: String): Int {
        val text = item.text ?: return 0
        if (!text.contains(target)) return 0
        val occurrences = countOccurrences(text, target)
        item.raw = "(" + escape(text.replace(target, replacement)) + ")"
        return occurrences
    }

    private fun countOccurrences(text: String, target: String): Int {
        var count = 0
        var from = 0
        while (true) {
            val index = text.indexOf(target, from)
            if (index < 0) return count
            count++
            from = index + target.length
        }
    }

    /** PDF dize sabitinde `\`, `(` ve `)` kaçışlanır; yazdırılamayan baytlar sekizli yazılır. */
    private fun escape(text: String): String = buildString(text.length + 8) {
        text.forEach { char ->
            when {
                char == '\\' || char == '(' || char == ')' -> append('\\').append(char)
                char.code in 32..126 -> append(char)
                else -> append('\\').append(char.code.toString(8).padStart(3, '0'))
            }
        }
    }

    // --- sözlükçü (lexer) ---

    private enum class Kind { STRING, ARRAY_OPEN, ARRAY_CLOSE, OPERATOR, OTHER }

    private class Item(val kind: Kind, var raw: String, val text: String?)

    private fun tokenize(source: String): List<Item> {
        val items = ArrayList<Item>()
        var i = 0
        val length = source.length
        while (i < length) {
            val char = source[i]
            when {
                char == '%' -> {
                    var end = i
                    while (end < length && source[end] != '\n' && source[end] != '\r') end++
                    items += Item(Kind.OTHER, source.substring(i, end), null)
                    i = end
                }
                char == '(' -> {
                    val (text, end) = readLiteral(source, i)
                    items += Item(Kind.STRING, source.substring(i, end), text)
                    i = end
                }
                char == '<' && i + 1 < length && source[i + 1] == '<' -> {
                    items += Item(Kind.OTHER, "<<", null)
                    i += 2
                }
                char == '>' && i + 1 < length && source[i + 1] == '>' -> {
                    items += Item(Kind.OTHER, ">>", null)
                    i += 2
                }
                char == '<' -> {
                    var end = i + 1
                    while (end < length && source[end] != '>') end++
                    val hex = source.substring(i + 1, minOf(end, length))
                    val rawEnd = minOf(end + 1, length)
                    items += Item(Kind.STRING, source.substring(i, rawEnd), decodeHex(hex))
                    i = rawEnd
                }
                char == '[' -> {
                    items += Item(Kind.ARRAY_OPEN, "[", null)
                    i++
                }
                char == ']' -> {
                    items += Item(Kind.ARRAY_CLOSE, "]", null)
                    i++
                }
                char == '/' -> {
                    var end = i + 1
                    while (end < length && isRegular(source[end])) end++
                    items += Item(Kind.OTHER, source.substring(i, end), null)
                    i = end
                }
                isOperatorStart(char) -> {
                    var end = i
                    while (end < length && isOperatorChar(source[end])) end++
                    items += Item(Kind.OPERATOR, source.substring(i, end), null)
                    i = end
                }
                else -> {
                    items += Item(Kind.OTHER, char.toString(), null)
                    i++
                }
            }
        }
        return items
    }

    private fun readLiteral(source: String, start: Int): Pair<String, Int> {
        val builder = StringBuilder()
        var i = start + 1
        var depth = 0
        val length = source.length
        while (i < length) {
            val char = source[i]
            when {
                char == '\\' -> {
                    if (i + 1 >= length) return builder.toString() to length
                    when (val escaped = source[i + 1]) {
                        'n' -> { builder.append('\n'); i += 2 }
                        'r' -> { builder.append('\r'); i += 2 }
                        't' -> { builder.append('\t'); i += 2 }
                        'b' -> { builder.append('\b'); i += 2 }
                        'f' -> { builder.append('\u000C'); i += 2 }
                        '(', ')', '\\' -> { builder.append(escaped); i += 2 }
                        '\r' -> i += if (i + 2 < length && source[i + 2] == '\n') 3 else 2
                        '\n' -> i += 2
                        in '0'..'7' -> {
                            var octal = ""
                            var cursor = i + 1
                            while (cursor < length && octal.length < 3 && source[cursor] in '0'..'7') {
                                octal += source[cursor]
                                cursor++
                            }
                            builder.append((octal.toInt(8) and 0xFF).toChar())
                            i = cursor
                        }
                        else -> { builder.append(escaped); i += 2 }
                    }
                }
                char == '(' -> { depth++; builder.append(char); i++ }
                char == ')' -> {
                    if (depth == 0) return builder.toString() to i + 1
                    depth--
                    builder.append(char)
                    i++
                }
                else -> { builder.append(char); i++ }
            }
        }
        return builder.toString() to length
    }

    private fun decodeHex(hex: String): String {
        val digits = hex.filterNot { it.isWhitespace() }
        val builder = StringBuilder(digits.length / 2)
        var index = 0
        while (index + 1 < digits.length) {
            val value = digits.substring(index, index + 2).toIntOrNull(16) ?: return builder.toString()
            builder.append(value.toChar())
            index += 2
        }
        if (index < digits.length) {
            // Tek haneli son grup: PDF tek haneyi 0 ile tamamlar.
            val value = (digits[index].toString() + "0").toIntOrNull(16)
            if (value != null) builder.append(value.toChar())
        }
        return builder.toString()
    }

    private fun isOperatorStart(char: Char): Boolean = char.isLetter() || char == '*' || char == '\'' || char == '"'

    private fun isOperatorChar(char: Char): Boolean = isOperatorStart(char)

    private fun isRegular(char: Char): Boolean =
        !char.isWhitespace() && char !in "()<>[]{}/%"
}
