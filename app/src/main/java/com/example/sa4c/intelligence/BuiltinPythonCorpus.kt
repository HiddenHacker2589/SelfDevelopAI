package com.example.sa4c.intelligence

import com.example.sa4c.database.KnowledgeChunkEntity
import com.example.sa4c.database.ProceduralSkillEntity

object BuiltinPythonCorpus {

    fun skills(now: Long): List<ProceduralSkillEntity> = listOf(
        skill(
            id = "py_quicksort",
            name = "QuickSort & Custom Key Sort",
            domain = "Algorithms",
            keywords = "python,sort,quicksort,sorting,list,algorithm,সর্ট,সর্টিং,অ্যালগরিদম",
            en = "In-memory functional QuickSort in Python 3 with generic comparable items and O(n log n) average time complexity.",
            bn = "পাইথন ৩-এ জেনেরিক QuickSort অ্যালগরিদম (গড় টাইম কমপ্লেক্সিটি O(n log n))।",
            code = """
                from typing import List, TypeVar

                T = TypeVar("T")

                def quicksort(arr: List[T]) -> List[T]:
                    if len(arr) <= 1:
                        return list(arr)
                    pivot = arr[len(arr) // 2]
                    left = [x for x in arr if x < pivot]
                    middle = [x for x in arr if x == pivot]
                    right = [x for x in arr if x > pivot]
                    return quicksort(left) + middle + quicksort(right)

                if __name__ == "__main__":
                    data = [34, 7, 23, 32, 5, 62]
                    print("Sorted:", quicksort(data))
            """.trimIndent(),
            now = now
        ),
        skill(
            id = "py_binary_search",
            name = "Binary Search (Iterative)",
            domain = "Algorithms",
            keywords = "python,binary,search,find,index,sorted,সার্চ,খোঁজা",
            en = "Iterative O(log n) binary search on a sorted list without recursion stack overhead.",
            bn = "সর্টেড লিস্টে O(log n) বাইনারি সার্চ ফাংশন।",
            code = """
                from typing import Sequence, TypeVar

                T = TypeVar("T")

                def binary_search(items: Sequence[T], target: T) -> int:
                    low, high = 0, len(items) - 1
                    while low <= high:
                        mid = (low + high) // 2
                        if items[mid] == target:
                            return mid
                        if items[mid] < target:
                            low = mid + 1
                        else:
                            high = mid - 1
                    return -1

                if __name__ == "__main__":
                    nums = [2, 5, 8, 12, 16, 23, 38, 56]
                    print("Index of 23:", binary_search(nums, 23))
            """.trimIndent(),
            now = now
        ),
        skill(
            id = "py_sqlite_repo",
            name = "SQLite3 Parameterized Repository",
            domain = "Database",
            keywords = "python,sqlite,sqlite3,database,db,sql,crud,insert,query,ডাটাবেস",
            en = "Safe SQLite3 repository using context managers and parameterized queries to prevent SQL injection.",
            bn = "নিরাপদ প্যারামিটারাইজড কোয়েরিসহ পাইথন SQLite3 ডাটাবেস CRUD রিপোজিটরি।",
            code = """
                import sqlite3
                from contextlib import contextmanager
                from typing import Iterator, List, Tuple

                class LocalStore:
                    def __init__(self, db_path: str = "sa4c_local.db") -> None:
                        self.db_path = db_path
                        self._init_schema()

                    @contextmanager
                    def _connect(self) -> Iterator[sqlite3.Connection]:
                        conn = sqlite3.connect(self.db_path)
                        try:
                            yield conn
                            conn.commit()
                        finally:
                            conn.close()

                    def _init_schema(self) -> None:
                        with self._connect() as conn:
                            conn.execute(
                                "CREATE TABLE IF NOT EXISTS notes (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, body TEXT NOT NULL)"
                            )

                    def add_note(self, title: str, body: str) -> int:
                        with self._connect() as conn:
                            cur = conn.execute("INSERT INTO notes (title, body) VALUES (?, ?)", (title, body))
                            return int(cur.lastrowid)

                    def list_notes(self) -> List[Tuple[int, str, str]]:
                        with self._connect() as conn:
                            return conn.execute("SELECT id, title, body FROM notes ORDER BY id DESC").fetchall()

                if __name__ == "__main__":
                    store = LocalStore(":memory:")
                    store.add_note("SA4C", "Offline SQLite storage verified")
                    print(store.list_notes())
            """.trimIndent(),
            now = now
        ),
        skill(
            id = "py_json_csv_etl",
            name = "JSON & CSV File Processor",
            domain = "File & Data",
            keywords = "python,json,csv,file,read,write,parse,etl,ফাইল,পড়া,লেখা",
            en = "Streaming CSV-to-JSON converter using Python's standard pathlib, csv, and json modules.",
            bn = "পাইথনের pathlib, csv এবং json মডিউল ব্যবহার করে ফাইল প্রসেসিং।",
            code = """
                import csv
                import json
                from pathlib import Path
                from typing import Any, Dict, List

                def csv_to_json(csv_path: Path, json_path: Path) -> int:
                    records: List[Dict[str, Any]] = []
                    with csv_path.open("r", encoding="utf-8", newline="") as f:
                        reader = csv.DictReader(f)
                        for row in reader:
                            records.append(dict(row))
                    json_path.write_text(json.dumps(records, indent=2, ensure_ascii=False), encoding="utf-8")
                    return len(records)

                if __name__ == "__main__":
                    print("Ready to convert CSV -> JSON with UTF-8 support.")
            """.trimIndent(),
            now = now
        ),
        skill(
            id = "py_asyncio_worker",
            name = "AsyncIO Concurrent Task Pool",
            domain = "Concurrency",
            keywords = "python,async,asyncio,await,concurrent,coroutine,task,queue,অ্যাসিংক",
            en = "Bounded concurrency runner with asyncio.Semaphore and timeout safety.",
            bn = "asyncio.Semaphore এবং টাইমআউট সুরক্ষাসহ কনকারেন্ট পাইথন টাস্ক রানার।",
            code = """
                import asyncio
                from typing import Awaitable, Callable, List, TypeVar

                T = TypeVar("T")

                async def run_bounded(
                    tasks: List[Callable[[], Awaitable[T]]],
                    max_concurrency: int = 4,
                    timeout_sec: float = 5.0
                ) -> List[T]:
                    sem = asyncio.Semaphore(max_concurrency)

                    async def _guarded(fn: Callable[[], Awaitable[T]]) -> T:
                        async with sem:
                            return await asyncio.wait_for(fn(), timeout=timeout_sec)

                    return await asyncio.gather(*(_guarded(t) for t in tasks))

                async def demo() -> None:
                    async def job(n: int) -> int:
                        await asyncio.sleep(0.05)
                        return n * n

                    results = await run_bounded([lambda i=i: job(i) for i in range(6)])
                    print("Squares:", results)

                if __name__ == "__main__":
                    asyncio.run(demo())
            """.trimIndent(),
            now = now
        ),
        skill(
            id = "py_decorator_retry",
            name = "Decorator & Exponential Backoff",
            domain = "Architecture",
            keywords = "python,decorator,retry,backoff,functools,wraps,ডেকোরেটর",
            en = "Reusable Python decorator preserving function metadata with functools.wraps and bounded retries.",
            bn = "functools.wraps ব্যবহার করে রিট্রাই ডেকোরেটর।",
            code = """
                import functools
                import time
                from typing import Callable, Tuple, Type, TypeVar

                F = TypeVar("F", bound=Callable[..., object])

                def retry(
                    attempts: int = 3,
                    delay_sec: float = 0.2,
                    exceptions: Tuple[Type[BaseException], ...] = (Exception,)
                ) -> Callable[[F], F]:
                    def decorator(func: F) -> F:
                        @functools.wraps(func)
                        def wrapper(*args, **kwargs):
                            last_err = None
                            for attempt in range(1, attempts + 1):
                                try:
                                    return func(*args, **kwargs)
                                except exceptions as exc:
                                    last_err = exc
                                    if attempt < attempts:
                                        time.sleep(delay_sec * attempt)
                            raise last_err  # type: ignore[misc]
                        return wrapper  # type: ignore[return-value]
                    return decorator
            """.trimIndent(),
            now = now
        ),
        skill(
            id = "py_lru_cache",
            name = "LRU Cache Implementation",
            domain = "Data Structures",
            keywords = "python,lru,cache,ordereddict,memory,memoize,ক্যাশ",
            en = "O(1) get/put Least Recently Used cache built with collections.OrderedDict.",
            bn = "OrderedDict দিয়ে তৈরি O(1) LRU ক্যাশ ইমপ্লিমেন্টেশন।",
            code = """
                from collections import OrderedDict
                from typing import Generic, Optional, TypeVar

                K = TypeVar("K")
                V = TypeVar("V")

                class LRUCache(Generic[K, V]):
                    def __init__(self, capacity: int = 128) -> None:
                        if capacity <= 0:
                            raise ValueError("Capacity must be positive")
                        self.capacity = capacity
                        self._store: OrderedDict[K, V] = OrderedDict()

                    def get(self, key: K) -> Optional[V]:
                        if key not in self._store:
                            return None
                        self._store.move_to_end(key)
                        return self._store[key]

                    def put(self, key: K, value: V) -> None:
                        if key in self._store:
                            self._store.move_to_end(key)
                        self._store[key] = value
                        if len(self._store) > self.capacity:
                            self._store.popitem(last=False)
            """.trimIndent(),
            now = now
        ),
        skill(
            id = "py_bfs_graph",
            name = "Graph BFS & Shortest Path",
            domain = "Algorithms",
            keywords = "python,graph,bfs,dfs,tree,path,shortest,queue,গ্রাফ",
            en = "Breadth-first search shortest path finder on an unweighted adjacency-list graph.",
            bn = "গ্রাফে শর্টেস্ট পাথ খোঁজার জন্য Breadth-First Search (BFS) অ্যালগরিদম।",
            code = """
                from collections import deque
                from typing import Dict, List, Optional

                def bfs_shortest_path(graph: Dict[str, List[str]], start: str, goal: str) -> Optional[List[str]]:
                    if start not in graph:
                        return None
                    queue = deque([[start]])
                    visited = {start}
                    while queue:
                        path = queue.popleft()
                        node = path[-1]
                        if node == goal:
                            return path
                        for neighbor in graph.get(node, []):
                            if neighbor not in visited:
                                visited.add(neighbor)
                                queue.append(path + [neighbor])
                    return None

                if __name__ == "__main__":
                    g = {"A": ["B", "C"], "B": ["D"], "C": ["D", "E"], "D": ["F"], "E": ["F"], "F": []}
                    print("Shortest path:", bfs_shortest_path(g, "A", "F"))
            """.trimIndent(),
            now = now
        ),
        skill(
            id = "py_regex_log_parser",
            name = "Regex Log & Pattern Extractor",
            domain = "Text Processing",
            keywords = "python,regex,re,parse,log,extract,pattern,email,ip,লগ,পার্স",
            en = "Compiled regular-expression log parser extracting timestamp, level, and message safely.",
            bn = "Regex ব্যবহার করে স্ট্রাকচার্ড লগ ফাইল পার্সিং।",
            code = """
                import re
                from dataclasses import dataclass
                from typing import Iterable, List

                LOG_PATTERN = re.compile(
                    r"^\\[(?P<ts>[^\\]]+)\\]\\s+(?P<level>INFO|WARN|ERROR|SECURITY)\\s+(?P<msg>.+)$"
                )

                @dataclass(frozen=True)
                class LogRecord:
                    timestamp: str
                    level: str
                    message: str

                def parse_logs(lines: Iterable[str]) -> List[LogRecord]:
                    parsed: List[LogRecord] = []
                    for line in lines:
                        match = LOG_PATTERN.match(line.strip())
                        if match:
                            parsed.append(LogRecord(**match.groupdict()))
                    return parsed
            """.trimIndent(),
            now = now
        ),
        skill(
            id = "py_cli_argparse",
            name = "Argparse CLI Application",
            domain = "Tooling",
            keywords = "python,cli,argparse,command,terminal,script,ফাইল,কমান্ড",
            en = "Clean Python CLI entry point using argparse subcommands and exit codes.",
            bn = "argparse দিয়ে তৈরি প্রফেশনাল পাইথন CLI টুল।",
            code = """
                import argparse
                from pathlib import Path

                def build_parser() -> argparse.ArgumentParser:
                    parser = argparse.ArgumentParser(description="SA4C Local Python Utility")
                    parser.add_argument("input", type=Path, help="Path to input file")
                    parser.add_argument("--count-lines", action="store_true", help="Print total line count")
                    return parser

                def main() -> int:
                    args = build_parser().parse_args()
                    if not args.input.exists():
                        print(f"File not found: {args.input}")
                        return 1
                    text = args.input.read_text(encoding="utf-8")
                    if args.count_lines:
                        print("Lines:", len(text.splitlines()))
                    else:
                        print("Characters:", len(text))
                    return 0

                if __name__ == "__main__":
                    raise SystemExit(main())
            """.trimIndent(),
            now = now
        ),
        skill(
            id = "py_unittest_suite",
            name = "Pytest / Unittest Verification",
            domain = "Testing",
            keywords = "python,test,unittest,pytest,assert,mock,verify,টেস্ট",
            en = "Zero-dependency unittest suite with parameterized subTest cases.",
            bn = "অতিরিক্ত লাইব্রেরি ছাড়াই পাইথন unittest টেস্ট স্যুট।",
            code = """
                import unittest

                def is_palindrome(text: str) -> bool:
                    cleaned = "".join(ch.lower() for ch in text if ch.isalnum())
                    return cleaned == cleaned[::-1]

                class TestPalindrome(unittest.TestCase):
                    def test_cases(self) -> None:
                        cases = [("racecar", True), ("A man a plan a canal Panama", True), ("sa4c", False)]
                        for text, expected in cases:
                            with self.subTest(text=text):
                                self.assertEqual(is_palindrome(text), expected)

                if __name__ == "__main__":
                    unittest.main()
            """.trimIndent(),
            now = now
        ),
        skill(
            id = "py_sha256_security",
            name = "SHA-256 & HMAC Integrity Check",
            domain = "Security",
            keywords = "python,hash,sha256,hmac,security,encrypt,verify,integrity,নিরাপত্তা,হ্যাশ",
            en = "Chunked SHA-256 file hashing and constant-time HMAC signature verification.",
            bn = "ফাইল ইন্টিগ্রিটি যাচাইয়ের জন্য SHA-256 এবং HMAC-SHA256।",
            code = """
                import hashlib
                import hmac
                from pathlib import Path

                def sha256_file(path: Path, chunk_size: int = 65536) -> str:
                    digest = hashlib.sha256()
                    with path.open("rb") as f:
                        while chunk := f.read(chunk_size):
                            digest.update(chunk)
                    return digest.hexdigest()

                def verify_hmac(secret: bytes, payload: bytes, expected_hex: str) -> bool:
                    computed = hmac.new(secret, payload, hashlib.sha256).hexdigest()
                    return hmac.compare_digest(computed, expected_hex)
            """.trimIndent(),
            now = now
        ),
        skill(
            id = "py_linear_regression",
            name = "Pure-Python Linear Regression",
            domain = "AI & Math",
            keywords = "python,ml,machine,learning,regression,linear,math,train,predict,মেশিন,লার্নিং",
            en = "Gradient-descent Linear Regression trained purely in standard Python with zero external ML libraries.",
            bn = "কোনো এক্সটার্নাল লাইব্রেরি ছাড়াই খাঁটি পাইথনে Linear Regression ট্রেনিং।",
            code = """
                from typing import Sequence, Tuple

                def fit_linear_regression(
                    xs: Sequence[float],
                    ys: Sequence[float],
                    lr: float = 0.01,
                    epochs: int = 1000
                ) -> Tuple[float, float]:
                    if len(xs) != len(ys) or not xs:
                        raise ValueError("xs and ys must be non-empty and equal length")
                    w, b = 0.0, 0.0
                    n = float(len(xs))
                    for _ in range(epochs):
                        dw = sum(-2.0 * x * (y - (w * x + b)) for x, y in zip(xs, ys)) / n
                        db = sum(-2.0 * (y - (w * x + b)) for x, y in zip(xs, ys)) / n
                        w -= lr * dw
                        b -= lr * db
                    return w, b

                if __name__ == "__main__":
                    w, b = fit_linear_regression([1, 2, 3, 4], [3, 5, 7, 9])
                    print(f"Learned: y = {w:.2f}x + {b:.2f}")
            """.trimIndent(),
            now = now
        ),
        skill(
            id = "py_prime_math",
            name = "Sieve of Eratosthenes & Fibonacci",
            domain = "Mathematics",
            keywords = "python,prime,fibonacci,math,sieve,number,factorial,প্রাইম,গণিত",
            en = "Fast Sieve of Eratosthenes for prime generation and O(n) iterative Fibonacci.",
            bn = "দ্রুত প্রাইম সংখ্যা বের করার Sieve of Eratosthenes এবং ফিবোনাচ্চি ফাংশন।",
            code = """
                from typing import List

                def primes_up_to(limit: int) -> List[int]:
                    if limit < 2:
                        return []
                    is_prime = [True] * (limit + 1)
                    is_prime[0] = is_prime[1] = False
                    for p in range(2, int(limit ** 0.5) + 1):
                        if is_prime[p]:
                            for multiple in range(p * p, limit + 1, p):
                                is_prime[multiple] = False
                    return [i for i, flag in enumerate(is_prime) if flag]

                def fibonacci(n: int) -> int:
                    a, b = 0, 1
                    for _ in range(n):
                        a, b = b, a + b
                    return a
            """.trimIndent(),
            now = now
        ),
        skill(
            id = "py_file_organizer",
            name = "Pathlib Directory & File Organizer",
            domain = "File & Data",
            keywords = "python,folder,directory,organize,pathlib,files,rename,ফাইল,ফোল্ডার",
            en = "Safe directory scanner and extension-based file organizer using pathlib.Path.",
            bn = "pathlib ব্যবহার করে নিরাপদ ফাইল ও ফোল্ডার অর্গানাইজার।",
            code = """
                from pathlib import Path
                from typing import Dict, List

                def group_files_by_extension(root: Path) -> Dict[str, List[Path]]:
                    grouped: Dict[str, List[Path]] = {}
                    for path in root.iterdir():
                        if path.is_file():
                            ext = path.suffix.lower().lstrip(".") or "no_extension"
                            grouped.setdefault(ext, []).append(path)
                    return grouped
            """.trimIndent(),
            now = now
        ),
        skill(
            id = "py_bm25_pure",
            name = "Pure-Python BM25 Text Search",
            domain = "AI & Retrieval",
            keywords = "python,bm25,tfidf,search,nlp,retrieval,rag,index,সার্চ",
            en = "Self-contained BM25 document ranker in pure Python for offline local retrieval.",
            bn = "অফলাইন লোকাল সার্চের জন্য খাঁটি পাইথনে BM25 র‍্যাঙ্কিং ইঞ্জিন।",
            code = """
                import math
                import re
                from collections import Counter
                from typing import List, Tuple

                def bm25_rank(query: str, docs: List[str], k1: float = 1.5, b: float = 0.75) -> List[Tuple[int, float]]:
                    tokenize = lambda s: re.findall(r"\\w+", s.lower())
                    q_terms = tokenize(query)
                    doc_tokens = [tokenize(d) for d in docs]
                    avgdl = sum(len(t) for t in doc_tokens) / max(len(doc_tokens), 1)
                    n_docs = len(doc_tokens)
                    scores: List[Tuple[int, float]] = []
                    for idx, tokens in enumerate(doc_tokens):
                        tf = Counter(tokens)
                        score = 0.0
                        for term in set(q_terms):
                            if tf[term] == 0:
                                continue
                            df = sum(1 for d in doc_tokens if term in d)
                            idf = math.log((n_docs - df + 0.5) / (df + 0.5) + 1.0)
                            score += idf * (tf[term] * (k1 + 1)) / (tf[term] + k1 * (1 - b + b * len(tokens) / avgdl))
                        scores.append((idx, score))
                    return sorted(scores, key=lambda x: x[1], reverse=True)
            """.trimIndent(),
            now = now
        )
    )

    fun chunks(now: Long): List<KnowledgeChunkEntity> = listOf(
        chunk(
            id = "core_sa4c_overview",
            title = "SA4C Autonomous Local-First Ecosystem",
            content = "SA4C is an independent, local-first, modular AI ecosystem coordinated by the Mother Engine (CoreEngineManager). It runs completely offline with SQLite persistence, RBAC permissions, self-diagnostics, Python code synthesis & static checking, and incremental BM25 self-training from local user files.",
            now = now
        ),
        chunk(
            id = "core_python_best_practices",
            title = "Python 3 Clean Code & Safety Rules",
            content = "Always prefer pathlib over os.path, use context managers (with) for files and SQLite connections, avoid mutable default arguments like [], never use bare except:, prefer is None over == None, and avoid eval() on untrusted input.",
            now = now
        ),
        chunk(
            id = "core_self_training_workflow",
            title = "SA4C Incremental Self-Training Pipeline",
            content = "SA4C learns from user-imported .py, .txt, .md, .json, and .csv files or direct chat instructions ('Remember:' / 'মনে রাখো:'). Content is SHA-256 deduplicated, checked for Python syntax quality, indexed into the local SQLite BM25 corpus, and Python functions/classes are extracted into reusable procedural skills with versioned rollback.",
            now = now
        ),
        chunk(
            id = "core_github_apk_build",
            title = "Building SA4C APK via GitHub Actions",
            content = "SA4C includes .github/workflows/build-apk.yml which decodes debug.keystore.base64, runs unit and Robolectric tests, executes ./gradlew assembleDebug, and publishes app-debug.apk as a downloadable GitHub Actions artifact.",
            now = now
        )
    )

    private fun skill(
        id: String,
        name: String,
        domain: String,
        keywords: String,
        en: String,
        bn: String,
        code: String,
        now: Long
    ) = ProceduralSkillEntity(
        skillId = id,
        name = name,
        domain = domain,
        keywordsCsv = keywords,
        pythonTemplate = code,
        explanationEn = en,
        explanationBn = bn,
        usageCount = 0,
        sourceName = "builtin.python.core",
        version = 1,
        createdAt = now
    )

    private fun chunk(
        id: String,
        title: String,
        content: String,
        now: Long
    ): KnowledgeChunkEntity {
        val tokens = BilingualNlpAnalyzer.tokenize("$title $content").distinct().joinToString(",")
        return KnowledgeChunkEntity(
            chunkId = id,
            sourceName = "builtin.python.core",
            sourceType = "BUILTIN_PYTHON",
            title = title,
            content = content,
            tokensCsv = tokens,
            codeSnippet = null,
            contentHash = "builtin_$id",
            reliabilityScore = 1.0f,
            version = 1,
            createdAt = now
        )
    }
}
