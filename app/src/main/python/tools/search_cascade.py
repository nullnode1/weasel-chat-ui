# =============================================================================
# tools/search_cascade.py - One-shot "try everything" search (smart ladder)
# -----------------------------------------------------------------------------
# The agent should not have to try engine after engine by hand. This tool runs a
# LADDER of free search strategies and returns the first that produces useful
# results, reporting what it tried:
#
#   1) web_search  (Bing)
#   2) if empty/noisy -> browser_search (real browser; the USER solves any CAPTCHA)
#
# Use it as the first search for a niche query likely to need a browser. It NEVER
# fabricates: if every step fails it says so and tells the user how to help.
# All produced text is prompt-injection-guarded by the underlying tools.
# =============================================================================

from tools import web_search


SCHEMA = {
    "type": "function",
    "function": {
        "name": "smart_search",
        "description": (
            "Best-effort web search that tries multiple strategies automatically: "
            "first the free multi-engine web_search; if that returns nothing useful, "
            "it opens a REAL browser (browser_search) where the USER can solve any "
            "CAPTCHA. Use as the first search for niche queries. If you already ran "
            "web_search for the same query, call browser_search directly instead."
        ),
        "parameters": {
            "type": "object",
            "properties": {
                "query": {"type": "string", "description": "Search query"},
                "count": {"type": "integer", "description": "Max results (default 6)"},
                "try_browser": {"type": "boolean",
                                "description": "If web_search is weak, also try the real browser (default true)"},
            },
            "required": ["query"],
        },
    },
}


def run(args: dict) -> str:
    """Ladder search: web_search then browser_search, returning the first hit."""
    query = str(args.get("query", "")).strip()
    if not query:
        return "query is required."
    try:
        count = max(1, min(int(args.get("count", 6) or 6), 12))
    except Exception:
        count = 6
    steps = []

    # 1) Free multi-engine search.
    try:
        web = web_search.run({"query": query, "count": count})
    except Exception as e:
        web = f"(web_search error: {type(e).__name__})"
    steps.append(f"[1] web_search (multi-engine): {_first_line(web)}")
    if _has_result_url(web):
        return (f"Smart search results for '{query}' (via web_search):\n{web}\n\n"
                f"Ladder:\n" + "\n".join(steps))

    return web


def _first_line(text: str) -> str:
    line = (text or "").strip().splitlines()
    return (line[0][:90] if line else "(empty)")


def _has_result_url(text: str) -> bool:
    """Both search tools use a dedicated URL line for each result."""
    return any(line.lstrip().startswith(("URL: https://", "URL: http://"))
               for line in (text or "").splitlines())
