"""Mobile tool registry."""
import traceback
from tools import web_search, page_reader, site_search, page_snapshot, forum_search, wikipedia, file_search, extract_links, topic_hunt, archive_lookup, search_cascade, save_report, sitemap

_MODULES = {
    "web_search": web_search,
    "read_page": page_reader,
    "search_site": site_search,
    "snapshot_page": page_snapshot,
    "forum_search": forum_search,
    "wikipedia": wikipedia,
    "file_search": file_search,
    "extract_links": extract_links,
    "topic_hunt": topic_hunt,
    "archive_lookup": archive_lookup,
    "smart_search": search_cascade,
    "save_report": save_report,
    "sitemap": sitemap,
}

def execute(name: str, args: dict) -> str:
    """Run a tool by name. Never crashes the agent.

    On failure, return the exception type and the failing source line so the
    reason is visible (still a short, LLM-friendly string).
    """
    module = _MODULES.get(name)
    if module is None:
        return f"Unknown tool: {name} (available: {', '.join(_MODULES)})"
    try:
        return module.run(args or {})
    except Exception as e:
        tb = traceback.extract_tb(e.__traceback__)
        where = f" at {tb[-1].filename.split('/')[-1]}:{tb[-1].lineno}" if tb else ""
        return f"TOOL ERROR ({name}) {type(e).__name__}{where}: {e}"


def list_tool_names() -> list:
    """List tool names."""
    return list(_MODULES.keys())

