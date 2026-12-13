package com.ai7en.filenger.ui.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.buildAnnotatedString

/** Цвета подсветки; берутся из темы приложения, чтобы читаться на любом фоне. */
class HlColors(val keyword: Color, val string: Color, val comment: Color, val number: Color, val tag: Color)

/** Лёгкая подсветка без разбора грамматики: комментарии, строки, числа, ключевые слова, теги. */
object SyntaxHighlighter {
    class Lang(
        val line: List<String> = emptyList(),
        val blockStart: String? = null,
        val blockEnd: String? = null,
        val keywords: Set<String> = emptySet(),
        val quotes: String = "\"'",
        val markup: Boolean = false,
    )

    private fun kw(s: String) = s.split(' ').filter { it.isNotEmpty() }.toSet()

    private val cLike = kw("if else for while do switch case break continue return new delete class struct enum union typedef static const void int long short char float double unsigned signed bool true false null nullptr this sizeof namespace using template typename public private protected virtual override final try catch throw include define")
    private val jvm = kw("package import class interface object fun val var if else when for while do return break continue is in as try catch finally throw null true false this super public private protected internal open abstract override final static void int long short byte char float double boolean new extends implements enum data sealed companion suspend inline const lateinit by init typealias")
    private val js = kw("var let const function return if else for while do switch case break continue new delete typeof instanceof class extends import export from default async await try catch finally throw null undefined true false this super yield static get set of in interface type enum implements public private protected readonly")
    private val py = kw("def class return if elif else for while in not and or is import from as try except finally raise with lambda pass break continue None True False self yield global nonlocal async await del assert")
    private val sh = kw("if then else elif fi for while do done case esac function return in echo export local exit set unset source cd")
    private val css = kw("important inherit initial none auto")
    private val json = kw("true false null")
    private val ini = emptySet<String>()

    fun langFor(ext: String): Lang? = when (ext.lowercase()) {
        "kt", "kts", "java", "gradle", "scala", "groovy" -> Lang(listOf("//"), "/*", "*/", jvm)
        "c", "h", "cpp", "hpp", "cc", "cs", "go", "rs", "swift", "dart", "m" -> Lang(listOf("//"), "/*", "*/", cLike)
        "js", "mjs", "ts", "tsx", "jsx" -> Lang(listOf("//"), "/*", "*/", js, "\"'`")
        "py", "pyw" -> Lang(listOf("#"), null, null, py)
        "sh", "bash", "zsh", "bat", "cmd" -> Lang(listOf("#", "REM "), null, null, sh)
        "json", "jsonc", "json5" -> Lang(emptyList(), null, null, json, "\"")
        "xml", "html", "htm", "svg", "xhtml", "plist", "manifest" -> Lang(emptyList(), "<!--", "-->", emptySet(), "\"'", markup = true)
        "css", "scss", "less" -> Lang(emptyList(), "/*", "*/", css)
        "ini", "cfg", "conf", "properties", "toml", "yml", "yaml", "env" -> Lang(listOf("#", ";"), null, null, ini)
        "sql" -> Lang(listOf("--"), "/*", "*/", kw("select from where insert into values update set delete create table drop alter join left right inner on group by order limit and or not null as distinct"))
        "lua" -> Lang(listOf("--"), null, null, kw("function end if then else elseif for while do return local nil true false and or not in repeat until"))
        else -> null
    }

    fun highlight(src: String, lang: Lang, c: HlColors): AnnotatedString = buildAnnotatedString {
        append(src)
        val n = src.length
        var i = 0
        fun span(style: SpanStyle, from: Int, to: Int) = addStyle(style, from, to)
        val comment = SpanStyle(color = c.comment, fontStyle = FontStyle.Italic)
        val string = SpanStyle(color = c.string)
        val number = SpanStyle(color = c.number)
        val keyword = SpanStyle(color = c.keyword)
        val tag = SpanStyle(color = c.tag)
        while (i < n) {
            val ch = src[i]
            if (lang.blockStart != null && src.startsWith(lang.blockStart, i)) {
                val e = src.indexOf(lang.blockEnd!!, i + lang.blockStart.length)
                val end = if (e < 0) n else e + lang.blockEnd.length
                span(comment, i, end); i = end; continue
            }
            val lc = lang.line.firstOrNull { src.startsWith(it, i) }
            if (lc != null) {
                val e = src.indexOf('\n', i)
                val end = if (e < 0) n else e
                span(comment, i, end); i = end; continue
            }
            if (lang.markup && ch == '<') {
                val e = src.indexOf('>', i)
                val end = if (e < 0) n else e + 1
                span(tag, i, end)
                // Значения в кавычках внутри тега красим как строки.
                var j = i
                while (j < end) {
                    if (src[j] == '"' || src[j] == '\'') {
                        val q = src.indexOf(src[j], j + 1)
                        val qe = if (q < 0 || q >= end) end else q + 1
                        span(string, j, qe); j = qe
                    } else j++
                }
                i = end; continue
            }
            if (!lang.markup && lang.quotes.indexOf(ch) >= 0) {
                var j = i + 1
                while (j < n && src[j] != ch) {
                    if (src[j] == '\\') j++
                    else if (src[j] == '\n' && ch != '`') break
                    j++
                }
                val end = minOf(n, j + 1)
                span(string, i, end); i = end; continue
            }
            if (!lang.markup && ch.isDigit() && (i == 0 || !(src[i - 1].isLetterOrDigit() || src[i - 1] == '_'))) {
                var j = i + 1
                while (j < n && (src[j].isLetterOrDigit() || src[j] == '.' || src[j] == '_')) j++
                span(number, i, j); i = j; continue
            }
            if (!lang.markup && (ch.isLetter() || ch == '_')) {
                var j = i + 1
                while (j < n && (src[j].isLetterOrDigit() || src[j] == '_')) j++
                if (lang.keywords.isNotEmpty() && src.substring(i, j) in lang.keywords) span(keyword, i, j)
                i = j; continue
            }
            i++
        }
    }
}
