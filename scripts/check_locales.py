"""Validate translation coverage without network or credentials."""
from pathlib import Path
import json
import re

main = Path(__file__).resolve().parents[1] / "app/src/main"
locale = main / "assets/locale"
source = (main / "java/app/weasel/Languages.kt").read_text(encoding="utf-8")
rows = source.split('private val words="""', 1)[1].split('"""', 1)[0].strip().splitlines()
assert len(rows) == 20 and len({len(row.split("|")) for row in rows}) == 1
expected = None
for i in range(1, 20):
    path = locale / f"{i}.json"
    entries = json.loads(path.read_text(encoding="utf-8"))
    if expected is None:
        expected = set(entries)
    assert set(entries) == expected, (path, expected ^ set(entries))
    assert all(isinstance(value, str) and value.strip() for value in entries.values()), path
    assert "Modelsiz web araması" in entries
    print(path.name, len(entries))
known = expected | set(rows[0].split("|"))
for path in (main / "java/app/weasel").glob("*.kt"):
    literals = re.findall(r'(?:notice|panel|tr|label|field|choice|shortcut)\((?:"[a-z0-9]+",\s*)?"([^"\n$]+)"', path.read_text(encoding="utf-8"))
    for text in literals:
        if re.search("[ğışçöüĞİŞÇÖÜ]", text) and "·" not in text:
            assert text in known, (path, text)
print("Locale checks passed")
