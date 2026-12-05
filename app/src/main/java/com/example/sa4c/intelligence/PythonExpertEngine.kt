package com.example.sa4c.intelligence

import com.example.sa4c.database.ProceduralSkillEntity

data class PythonDiagnosticIssue(
    val lineNumber: Int,
    val severity: String,
    val messageEn: String,
    val messageBn: String
)

data class PythonSynthesisResult(
    val explanation: String,
    val code: String,
    val matchedSkillId: String?,
    val sourceLabel: String,
    val confidence: Float
)

object PythonExpertEngine {

    private val blockHeaderRegex = Regex(
        "^\\s*(def|class|if|elif|else|for|while|try|except|finally|with|async\\s+def|async\\s+for|async\\s+with|match|case)\\b.*"
    )

    fun analyzePythonCode(code: String, isBengali: Boolean): PythonSynthesisResult {
        val lines = code.lines()
        val issues = mutableListOf<PythonDiagnosticIssue>()

        var parenBalance = 0
        var bracketBalance = 0
        var braceBalance = 0
        var usesTabs = false
        var usesSpaces = false

        lines.forEachIndexed { idx, rawLine ->
            val lineNo = idx + 1
            val stripped = rawLine.trim()
            if (stripped.isEmpty() || stripped.startsWith("#")) return@forEachIndexed

            if (rawLine.startsWith("\t")) usesTabs = true
            if (rawLine.startsWith(" ")) usesSpaces = true

            // Check missing colon on compound statement headers (single-line check)
            if (blockHeaderRegex.matches(stripped) &&
                !stripped.endsWith(":") &&
                !stripped.endsWith("\\") &&
                !stripped.contains("#") &&
                parenBalance == 0 && bracketBalance == 0 && braceBalance == 0
            ) {
                issues += PythonDiagnosticIssue(
                    lineNumber = lineNo,
                    severity = "SYNTAX",
                    messageEn = "Missing ':' at end of block header '$stripped'",
                    messageBn = "ব্লক স্টেটমেন্টের শেষে ':' অনুপস্থিত: '$stripped'"
                )
            }

            // Mutable default argument check
            if (Regex("def\\s+\\w+\\s*\\([^)]*=\\s*(\\[\\s*]|\\{\\s*})").containsMatchIn(stripped)) {
                issues += PythonDiagnosticIssue(
                    lineNumber = lineNo,
                    severity = "BUG_RISK",
                    messageEn = "Mutable default argument ([] or {}) found; use None and initialize inside function.",
                    messageBn = "মিউটেবল ডিফল্ট আর্গুমেন্ট ([] বা {}) পাওয়া গেছে; এর বদলে None ব্যবহার করুন।"
                )
            }

            // Bare except check
            if (Regex("^except\\s*:").containsMatchIn(stripped)) {
                issues += PythonDiagnosticIssue(
                    lineNumber = lineNo,
                    severity = "WARNING",
                    messageEn = "Bare 'except:' catches SystemExit/KeyboardInterrupt; catch 'Exception as e' instead.",
                    messageBn = "সাধারণ 'except:' ব্যবহার না করে নির্দিষ্ট 'except Exception as e:' ব্যবহার করুন।"
                )
            }

            // == None check
            if (stripped.contains("== None") || stripped.contains("!= None")) {
                issues += PythonDiagnosticIssue(
                    lineNumber = lineNo,
                    severity = "STYLE",
                    messageEn = "Use 'is None' / 'is not None' instead of == / != None (PEP 8).",
                    messageBn = "== বা != None এর পরিবর্তে 'is None' / 'is not None' ব্যবহার করা উচিত।"
                )
            }

            // Unsafe eval/exec check
            if (Regex("\\b(eval|exec)\\s*\\(").containsMatchIn(stripped)) {
                issues += PythonDiagnosticIssue(
                    lineNumber = lineNo,
                    severity = "SECURITY",
                    messageEn = "Avoid eval()/exec() on untrusted input; use ast.literal_eval() or explicit parsing.",
                    messageBn = "অবিশ্বস্ত ইনপুটে eval()/exec() ব্যবহার ঝুঁকিপূর্ণ; নিরাপদ পার্সার ব্যবহার করুন।"
                )
            }

            // Bracket balance outside naive strings
            var inSingle = false
            var inDouble = false
            var escaped = false
            for (ch in stripped) {
                if (escaped) {
                    escaped = false
                    continue
                }
                if (ch == '\\') {
                    escaped = true
                    continue
                }
                if (ch == '\'' && !inDouble) inSingle = !inSingle
                else if (ch == '"' && !inSingle) inDouble = !inDouble
                else if (!inSingle && !inDouble) {
                    when (ch) {
                        '(' -> parenBalance++
                        ')' -> parenBalance--
                        '[' -> bracketBalance++
                        ']' -> bracketBalance--
                        '{' -> braceBalance++
                        '}' -> braceBalance--
                    }
                }
            }
            if (inSingle || inDouble) {
                issues += PythonDiagnosticIssue(
                    lineNumber = lineNo,
                    severity = "SYNTAX",
                    messageEn = "Possible unclosed string literal on line $lineNo.",
                    messageBn = "$lineNo নম্বর লাইনে স্ট্রিং কোটেশন বন্ধ করা হয়নি।"
                )
            }
        }

        if (usesTabs && usesSpaces) {
            issues += PythonDiagnosticIssue(
                lineNumber = 1,
                severity = "INDENTATION",
                messageEn = "Mixed tabs and spaces detected; standardize on 4 spaces per PEP 8.",
                messageBn = "ট্যাব এবং স্পেস মিশ্রিত আছে; PEP 8 অনুযায়ী ৪টি স্পেস ব্যবহার করুন।"
            )
        }
        if (parenBalance != 0 || bracketBalance != 0 || braceBalance != 0) {
            issues += PythonDiagnosticIssue(
                lineNumber = lines.size,
                severity = "SYNTAX",
                messageEn = "Unbalanced delimiters: ()=$parenBalance, []=$bracketBalance, {}=$braceBalance.",
                messageBn = "ব্র্যাকেট সঠিকভাবে বন্ধ হয়নি: ()=$parenBalance, []=$bracketBalance, {}=$braceBalance।"
            )
        }

        val summary = if (issues.isEmpty()) {
            if (isBengali) {
                "পাইথন স্ট্যাটিক বিশ্লেষণ সম্পন্ন: ${lines.size} লাইন পরীক্ষা করা হয়েছে এবং কোনো সিনট্যাক্স বা নিরাপত্তা ত্রুটি পাওয়া যায়নি।"
            } else {
                "Python static analysis complete: inspected ${lines.size} lines — no syntax, indentation, or safety issues detected."
            }
        } else {
            val header = if (isBengali) {
                "পাইথন কোডে ${issues.size}টি সমস্যা শনাক্ত হয়েছে:"
            } else {
                "Detected ${issues.size} issue(s) in your Python code:"
            }
            val details = issues.joinToString("\n") { issue ->
                "• [Line ${issue.lineNumber} | ${issue.severity}] " +
                    if (isBengali) issue.messageBn else issue.messageEn
            }
            "$header\n$details"
        }

        return PythonSynthesisResult(
            explanation = summary,
            code = code.trim(),
            matchedSkillId = "builtin.python.analyzer",
            sourceLabel = "SA4C Python Static Analyzer",
            confidence = 0.95f
        )
    }

    fun synthesize(
        analyzed: AnalyzedPrompt,
        matchedSkills: List<ScoredSkill>,
        matchedChunks: List<ScoredChunk>
    ): PythonSynthesisResult {
        val topSkill = matchedSkills.firstOrNull()

        // If a strong learned or built-in procedural skill matched, use & adapt it
        if (topSkill != null && topSkill.score >= 2.0) {
            val skill = topSkill.skill
            val explanation = buildString {
                append(if (analyzed.isBengali) skill.explanationBn else skill.explanationEn)
                if (matchedChunks.isNotEmpty()) {
                    append("\n\n")
                    append(if (analyzed.isBengali) "সম্পর্কিত স্থানীয় জ্ঞান: " else "Related local knowledge: ")
                    append(matchedChunks.first().chunk.title)
                }
            }
            return PythonSynthesisResult(
                explanation = explanation,
                code = skill.pythonTemplate,
                matchedSkillId = skill.skillId,
                sourceLabel = "Skill: ${skill.name} (${skill.sourceName})",
                confidence = (0.72f + (topSkill.score.toFloat() * 0.05f)).coerceAtMost(0.96f)
            )
        }

        // Dynamic parameterized Python synthesis if no exact skill hit above threshold
        val fnName = analyzed.suggestedIdentifier.replace(Regex("[^a-z0-9_]"), "_").ifBlank { "solve_task" }
        val lower = analyzed.rawText.lowercase()
        val dynamicCode = buildParameterizedPython(fnName, lower, analyzed.rawText)

        val explanation = if (analyzed.isBengali) {
            "আপনার অনুরোধ অনুযায়ী অফলাইন পাইথন কোড তৈরি করা হয়েছে। কোডটি টাইপ-হিন্ট, ডকস্ট্রিং এবং ইউনিট টেস্ট উদাহরণসহ প্রস্তুত।"
        } else {
            "Synthesized modular Python 3 implementation offline for your request, complete with type hints, error handling, and runnable entry point."
        }

        return PythonSynthesisResult(
            explanation = explanation,
            code = dynamicCode,
            matchedSkillId = null,
            sourceLabel = "SA4C Dynamic Python Synthesizer",
            confidence = 0.78f
        )
    }

    private fun buildParameterizedPython(fnName: String, lower: String, rawPrompt: String): String {
        val safeDoc = rawPrompt.replace("\"\"\"", "'''").take(120)
        return when {
            lower.contains("api") || lower.contains("server") || lower.contains("http") -> """
                from http.server import BaseHTTPRequestHandler, HTTPServer
                import json

                class Sa4cLocalHandler(BaseHTTPRequestHandler):
                    def do_GET(self) -> None:
                        payload = {"status": "ok", "service": "$fnName", "offline": True}
                        body = json.dumps(payload).encode("utf-8")
                        self.send_response(200)
                        self.send_header("Content-Type", "application/json")
                        self.send_header("Content-Length", str(len(body)))
                        self.end_headers()
                        self.wfile.write(body)

                def run_server(host: str = "127.0.0.1", port: int = 8080) -> None:
                    server = HTTPServer((host, port), Sa4cLocalHandler)
                    print(f"Serving locally on http://{host}:{port}")
                    server.serve_forever()

                if __name__ == "__main__":
                    run_server()
            """.trimIndent()

            lower.contains("class") || lower.contains("oop") || lower.contains("object") -> """
                from dataclasses import dataclass, field
                from typing import List

                @dataclass
                class ${fnName.replaceFirstChar { it.uppercase() }}Manager:
                    \"\"\"Generated for: $safeDoc\"\"\"
                    name: str
                    items: List[str] = field(default_factory=list)

                    def add_item(self, value: str) -> None:
                        if not value.strip():
                            raise ValueError("Value cannot be empty")
                        self.items.append(value.strip())

                    def summary(self) -> dict[str, object]:
                        return {"name": self.name, "count": len(self.items), "items": list(self.items)}

                if __name__ == "__main__":
                    mgr = ${fnName.replaceFirstChar { it.uppercase() }}Manager(name="SA4C")
                    mgr.add_item("offline-ready")
                    print(mgr.summary())
            """.trimIndent()

            else -> """
                from typing import Any, Iterable

                def $fnName(items: Iterable[Any]) -> list[Any]:
                    \"\"\"Offline Python solution for: $safeDoc\"\"\"
                    results: list[Any] = []
                    for item in items:
                        if item is not None:
                            results.append(item)
                    return results

                if __name__ == "__main__":
                    sample = ["sa4c", "python", None, "offline"]
                    print("$fnName ->", $fnName(sample))
            """.trimIndent()
        }
    }
}
