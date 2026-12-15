#!/usr/bin/env python3
import argparse
import datetime as dt
import posixpath
import re
import subprocess
import sys
import uuid
import zipfile
from pathlib import Path
from xml.etree import ElementTree as ET


ROOT = Path(__file__).resolve().parents[1]
DEFAULT_SOURCE = ROOT / "docs" / "exports" / "database_export.xlsx"
MAIN_NS = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
DOC_REL_NS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
PKG_REL_NS = "http://schemas.openxmlformats.org/package/2006/relationships"
NS = {"main": MAIN_NS}
STATUS_MAP = {
    "new": ("NEW", False),
    "review": ("REVIEW", False),
    "approved": ("APPROVED", False),
    "rejected": ("REJECTED", False),
    "enrolled": ("ENROLLED", False),
    "cancelled": ("ARCHIVED", True),
}


def column_index(reference):
    match = re.match(r"[A-Z]+", reference)
    if not match:
        raise ValueError(f"Invalid spreadsheet cell reference: {reference}")
    index = 0
    for character in match.group(0):
        index = index * 26 + ord(character) - ord("A") + 1
    return index - 1


def cell_value(cell, shared_strings):
    cell_type = cell.get("t")
    if cell_type == "inlineStr":
        return "".join(node.text or "" for node in cell.findall(".//main:t", NS)).strip()

    value = cell.find("main:v", NS)
    if value is None or value.text is None:
        return ""
    raw = value.text
    if cell_type == "s":
        return shared_strings[int(raw)].strip()
    return raw.strip()


def read_sheets(source):
    with zipfile.ZipFile(source) as workbook:
        names = set(workbook.namelist())
        shared_strings = []
        if "xl/sharedStrings.xml" in names:
            root = ET.fromstring(workbook.read("xl/sharedStrings.xml"))
            shared_strings = [
                "".join(node.text or "" for node in item.findall(".//main:t", NS)).strip()
                for item in root.findall("main:si", NS)
            ]

        relations = ET.fromstring(workbook.read("xl/_rels/workbook.xml.rels"))
        targets = {
            relation.attrib["Id"]: relation.attrib["Target"]
            for relation in relations.findall(f"{{{PKG_REL_NS}}}Relationship")
        }
        workbook_xml = ET.fromstring(workbook.read("xl/workbook.xml"))
        sheets = {}
        for sheet in workbook_xml.findall("main:sheets/main:sheet", NS):
            relation_id = sheet.attrib[f"{{{DOC_REL_NS}}}id"]
            target = targets[relation_id].lstrip("/")
            if not target.startswith("xl/"):
                target = posixpath.normpath(posixpath.join("xl", target))
            root = ET.fromstring(workbook.read(target))
            rows = []
            for row in root.findall(".//main:sheetData/main:row", NS):
                values = {}
                for cell in row.findall("main:c", NS):
                    values[column_index(cell.attrib["r"])] = cell_value(cell, shared_strings)
                if values:
                    width = max(values) + 1
                    rows.append([values.get(index, "") for index in range(width)])
            if rows:
                headers = rows[0]
                sheets[sheet.attrib["name"]] = [
                    dict(zip(headers, row + [""] * (len(headers) - len(row))))
                    for row in rows[1:]
                    if any(value for value in row)
                ]
        return sheets


def parse_date(value):
    try:
        return dt.datetime.fromisoformat(value).date()
    except ValueError:
        try:
            serial = float(value)
        except ValueError as error:
            raise ValueError(f"Invalid enrollment date in workbook: {value!r}") from error
        return (dt.datetime(1899, 12, 30) + dt.timedelta(days=serial)).date()


def sql_text(value):
    if value is None or value == "":
        return "NULL"
    if "\x00" in value:
        raise ValueError("Workbook contains a null character")
    return "'" + value.replace("'", "''") + "'"


def sql_timestamp(value):
    return "TIMESTAMP '" + value.isoformat() + " 00:00:00'"


def prepare_records(source):
    sheets = read_sheets(source)
    if "parents" not in sheets or "enrollments" not in sheets:
        raise ValueError("Workbook must contain 'parents' and 'enrollments' sheets")

    parents = {}
    for row in sheets["parents"]:
        parent_id = row.get("id", "").strip()
        if not parent_id:
            raise ValueError("A parent row is missing its id")
        parents[parent_id] = row

    records = []
    seen_ids = set()
    for row in sheets["enrollments"]:
        legacy_id = row.get("id", "").strip()
        parent_id = row.get("parent_id", "").strip()
        child_name = row.get("child_name", "").strip()
        if not legacy_id or not child_name or parent_id not in parents:
            raise ValueError("An enrollment row has a missing id, child name, or parent")
        if legacy_id in seen_ids:
            raise ValueError(f"Duplicate enrollment id in workbook: {legacy_id}")
        seen_ids.add(legacy_id)

        parent = parents[parent_id]
        parent_name = parent.get("name", "").strip()
        if not parent_name:
            raise ValueError(f"Parent {parent_id} is missing a name")
        status = row.get("status", "").strip().lower()
        if status not in STATUS_MAP:
            raise ValueError(f"Unsupported enrollment status in workbook: {status!r}")

        mapped_status, archived = STATUS_MAP[status]
        records.append({
            "id": str(uuid.uuid4()),
            "external_code": f"LEGACY-XLSX-{legacy_id}",
            "child_name": child_name,
            "parent_name": parent_name,
            "phone": parent.get("phone", "").strip(),
            "email": parent.get("email", "").strip(),
            "status": mapped_status,
            "archived": archived,
            "created_at": parse_date(row.get("created_at", "").strip()),
        })
    return records


def build_sql(records):
    values = []
    for row in records:
        values.append(
            "("
            + ", ".join((
                sql_text(row["id"]),
                sql_text(row["external_code"]),
                sql_text(row["child_name"]),
                sql_text(row["parent_name"]),
                sql_text(row["phone"]),
                sql_text(row["email"]),
                sql_text(row["status"]),
                "TRUE" if row["archived"] else "FALSE",
                sql_timestamp(row["created_at"]),
            ))
            + ")"
        )

    return f"""
BEGIN;

INSERT INTO kindergarten_backend.study_group (id, name, active, created_at)
VALUES ('00000000-0000-0000-0000-000000000001', 'Не распределена', TRUE, CURRENT_TIMESTAMP)
ON CONFLICT (name) DO NOTHING;

WITH source_rows (
    id, external_code, child_full_name, parent_full_name, phone, email,
    status, archived, created_at
) AS (
    VALUES {", ".join(values)}
), inserted AS (
    INSERT INTO kindergarten_backend.enrollment (
        id, external_code, child_full_name, parent_full_name, phone, email,
        group_id, status, priority_score, archived, has_medical_note,
        created_at, updated_at, version
    )
    SELECT
        source.id::uuid, source.external_code, source.child_full_name, source.parent_full_name,
        source.phone, source.email,
        (SELECT id FROM kindergarten_backend.study_group WHERE name = 'Не распределена'),
        source.status, 0, source.archived, FALSE,
        source.created_at, source.created_at, 0
    FROM source_rows source
    ON CONFLICT (external_code) DO NOTHING
    RETURNING 1
)
SELECT COUNT(*) FROM inserted;

COMMIT;
"""


def main():
    parser = argparse.ArgumentParser(
        description="Import the legacy Excel export into the Android API database."
    )
    parser.add_argument("--source", type=Path, default=DEFAULT_SOURCE)
    parser.add_argument("--dry-run", action="store_true", help="Validate and preview without writing.")
    args = parser.parse_args()

    source = args.source.expanduser().resolve()
    if not source.is_file():
        raise SystemExit(f"Workbook not found: {source}")

    records = prepare_records(source)
    if not records:
        raise SystemExit("The workbook contains no enrollment records.")

    if args.dry_run:
        print(f"Workbook is valid: {len(records)} enrollments are ready to import.")
        return

    command = [
        "docker", "compose", "--env-file", ".env", "-f", "backend/docker-compose.yml",
        "exec", "-T", "db", "sh", "-c",
        'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v ON_ERROR_STOP=1 -Atq',
    ]
    result = subprocess.run(
        command, cwd=ROOT, input=build_sql(records), text=True, capture_output=True, check=False
    )
    if result.returncode != 0:
        detail = result.stderr.splitlines()[0] if result.stderr.strip() else "psql returned an error"
        raise SystemExit(f"Database import failed: {detail}")

    try:
        inserted = int(result.stdout.strip())
    except ValueError as error:
        raise SystemExit("Database import completed without a valid inserted-row count.") from error
    print(f"Imported {inserted} new enrollments from {source.name} (of {len(records)} in the workbook).")


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, zipfile.BadZipFile, ET.ParseError) as error:
        print(f"Cannot import database export: {error}", file=sys.stderr)
        raise SystemExit(1) from error
