package com.example.sa4c.intelligence

enum class UserIntent {
    PYTHON_SYNTHESIS,
    PYTHON_ANALYZE,
    TEACH_KNOWLEDGE,
    KNOWLEDGE_QUERY,
    SYSTEM_INSPECT,
    CONVERSATIONAL
}

data class AnalyzedPrompt(
    val rawText: String,
    val normalizedTokens: List<String>,
    val isBengali: Boolean,
    val intent: UserIntent,
    val extractedCodeBlock: String?,
    val suggestedIdentifier: String
)

object BilingualNlpAnalyzer {

    private val stopWords = setOf(
        "the", "is", "are", "was", "were", "a", "an", "in", "on", "at", "to", "for",
        "of", "and", "or", "with", "me", "my", "please", "can", "you", "how", "what",
        "write", "create", "make", "give", "code", "script", "program", "using",
        "একটা", "একটি", "এবং", "বা", "কি", "কী", "আমি", "তুমি", "আপনি", "করে", "দাও", "দিন",
        "লিখো", "লিখে", "জন্য", "থেকে", "এই", "যে", "সেটা", "হবে", "কাজ", "করতে", "পারো"
    )

    private val bengaliMarkers = setOf(
        "kivabe", "korbo", "likho", "dao", "bujhao", "bhai", "tumi", "ami",
        "bangla", "shikh", "shikho", "mone", "rakho", "eta", "ki", "keno", "kothay"
    )

    private val pythonKeywords = setOf(
        "python", "পাইথন", "py", "def", "class", "sort", "search", "api", "fastapi", "flask",
        "pandas", "numpy", "sqlite", "json", "csv", "regex", "async", "asyncio", "decorator",
        "recursion", "fibonacci", "prime", "scrape", "scraper", "cli", "argparse", "pytest",
        "unittest", "hash", "sha256", "regression", "algorithm", "function", "loop", "dict",
        "list", "cache", "lru", "tree", "graph", "bfs", "dfs", "matrix", "file", "ফাইল",
        "কোড", "ফাংশন", "সর্ট", "স্ক্রিপ্ট", "ডাটাবেস", "লগ"
    )

    private val teachPrefixes = listOf(
        "remember:", "learn:", "train:", "note:", "save:",
        "মনে রাখো:", "শিখে রাখো:", "শিখো:", "নোট:"
    )

    private val debugKeywords = setOf(
        "debug", "fix", "error", "bug", "lint", "check", "analyze", "review", "explain",
        "ভুল", "ঠিক", "বাগ", "চেক", "বিশ্লেষণ", "বোঝাও"
    )

    private val systemKeywords = setOf(
        "status", "ram", "memory", "storage", "module", "modules", "offline", "health",
        "diagnostic", "hardware", "স্ট্যাটাস", "র‍্যাম", "মেমরি", "অফলাইন", "মডিউল"
    )

    fun analyze(input: String): AnalyzedPrompt {
        val trimmed = input.trim()
        val hasBengaliScript = trimmed.any { it in '\u0980'..'\u09FF' }
        val rawTokens = tokenize(trimmed)
        val hasBanglish = rawTokens.any { it in bengaliMarkers }
        val isBengali = hasBengaliScript || hasBanglish

        val codeBlock = extractCodeBlock(trimmed)
        val lower = trimmed.lowercase()

        val intent = when {
            teachPrefixes.any { lower.startsWith(it) } -> UserIntent.TEACH_KNOWLEDGE
            codeBlock != null && (rawTokens.any { it in debugKeywords } || looksLikePythonCode(codeBlock)) ->
                UserIntent.PYTHON_ANALYZE
            looksLikePythonCode(trimmed) && trimmed.contains("\n") -> UserIntent.PYTHON_ANALYZE
            rawTokens.any { it in pythonKeywords } || lower.contains("python") || lower.contains("পাইথন") ->
                UserIntent.PYTHON_SYNTHESIS
            rawTokens.any { it in systemKeywords } -> UserIntent.SYSTEM_INSPECT
            lower.endsWith("?") || rawTokens.size >= 4 -> UserIntent.KNOWLEDGE_QUERY
            else -> UserIntent.CONVERSATIONAL
        }

        val meaningful = rawTokens.filter { it !in stopWords && it.length > 1 }
        val identifier = meaningful
            .firstOrNull { it.all { ch -> ch in 'a'..'z' || ch == '_' } && it !in pythonKeywords }
            ?: "custom_task"

        return AnalyzedPrompt(
            rawText = trimmed,
            normalizedTokens = meaningful.ifEmpty { rawTokens },
            isBengali = isBengali,
            intent = intent,
            extractedCodeBlock = codeBlock ?: if (looksLikePythonCode(trimmed) && trimmed.contains("\n")) trimmed else null,
            suggestedIdentifier = identifier
        )
    }

    fun tokenize(text: String): List<String> {
        val splitCamel = text.replace(Regex("([a-z])([A-Z])"), "$1 $2")
        return Regex("[a-zA-Z0-9_\\u0980-\\u09FF]+")
            .findAll(splitCamel.lowercase())
            .map { it.value }
            .filter { it.isNotBlank() }
            .toList()
    }

    fun extractCodeBlock(text: String): String? {
        val fenced = Regex("```(?:python|py)?\\s*\\n([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
            .find(text)
        return fenced?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun looksLikePythonCode(text: String): Boolean {
        val lines = text.lines()
        val signals = listOf("def ", "class ", "import ", "from ", "for ", "while ", "if ", "print(", "return ")
        return lines.count { line -> signals.any { line.trimStart().startsWith(it) } } >= 1 &&
            (text.contains(":") || text.contains("import "))
    }
}
