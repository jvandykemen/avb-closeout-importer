
from __future__ import annotations

import os
import re
from dataclasses import dataclass, field
from typing import Dict, List, Optional, Tuple

import mysql.connector
from flask import Flask, render_template, request
from openpyxl import load_workbook
from openpyxl.worksheet.worksheet import Worksheet



DB_CONFIG = {
    "host":     os.environ.get("DB_HOST", "localhost"),
    "port":     int(os.environ.get("DB_PORT", "3306")),
    "user":     os.environ.get("DB_USER", "avb_user"),
    "password": os.environ.get("DB_PASSWORD", "avb_pass"),
    "database": os.environ.get("DB_NAME", "avb"),
}

REQUIRED_HEADERS: Dict[str, str] = {
    "SKU":                            "avb_sku",
    "Brand":                          "avb_brand",
    "Product Linq ID":                "linq_id",
    "CLOSEOUT_ID":                    "closeout_id",
    "CLOSEOUT_TYPE":                  "closeout_type",
    "Active Inactive Status-Default": "avb_status",
}

HEADER_SCAN_DEPTH = 25  

UPSERT_SQL = 
    INSERT INTO avb_closeout
        (avb_sku, closeout_id, linq_id, avb_status, closeout_type, avb_brand)
    VALUES (%s, %s, %s, %s, %s, %s)
    ON DUPLICATE KEY UPDATE
        closeout_id   = VALUES(closeout_id),
        linq_id       = VALUES(linq_id),
        avb_status    = VALUES(avb_status),
        closeout_type = VALUES(closeout_type),
        avb_brand     = VALUES(avb_brand)




@dataclass
class RowError:
    sheet: str
    row: int          
    column: str
    kind: str         
    message: str


@dataclass
class SheetResult:
    name: str
    status: str                     
    reason: Optional[str] = None
    missing_headers: List[str] = field(default_factory=list)
    valid_rows: int = 0
    errors: List[RowError] = field(default_factory=list)


@dataclass
class ImportResult:
    records: list = field(default_factory=list)
    sheet_results: List[SheetResult] = field(default_factory=list)
    imported_count: int = 0
    db_error: Optional[str] = None

    @property
    def success(self) -> bool:
        return self.db_error is None

    @property
    def row_errors(self) -> List[RowError]:
        return [e for sr in self.sheet_results for e in sr.errors]

    @property
    def skipped_sheets(self) -> List[SheetResult]:
        return [sr for sr in self.sheet_results if sr.status == "SKIPPED"]

    @property
    def processed_sheets(self) -> List[SheetResult]:
        return [sr for sr in self.sheet_results if sr.status == "PROCESSED"]



def _normalize(value) -> str:
    if value is None:
        return ""
    return re.sub(r"\s+", " ", str(value).strip().lower())


def _effective_value(ws: Worksheet, row: int, col: int) -> Optional[str]:
    
    val = ws.cell(row=row, column=col).value
    if val is not None and str(val).strip() != "":
        return val

    for rng in ws.merged_cells.ranges:
        if rng.min_row <= row <= rng.max_row and rng.min_col <= col <= rng.max_col:
            return ws.cell(row=rng.min_row, column=rng.min_col).value
    return val


def _find_header_row(ws: Worksheet) -> Optional[Tuple[int, Dict[str, int]]]:
   
    normalized_required = {_normalize(h): h for h in REQUIRED_HEADERS}
    max_row = min(ws.max_row or 0, HEADER_SCAN_DEPTH)
    for r in range(1, max_row + 1):
        matches: Dict[str, int] = {}
        for c in range(1, (ws.max_column or 0) + 1):
            val = _effective_value(ws, r, c)
            canonical = normalized_required.get(_normalize(val))
            if canonical and canonical not in matches:
                matches[canonical] = c
        if len(matches) == len(REQUIRED_HEADERS):
            return r, matches
    return None


def _parse_linq_id(raw) -> Optional[int]:
    if raw is None:
        return None
    if isinstance(raw, (int, float)):
        if float(raw).is_integer():
            return int(raw)
        return None
    s = str(raw).strip().replace(",", "")
    if not s:
        return None
    if s.endswith(".0"):
        s = s[:-2]
    try:
        return int(s)
    except ValueError:
        return None


def parse_workbook(file_stream) -> ImportResult:
    """Parse the uploaded .xlsx stream into records + per-sheet results."""
    wb = load_workbook(file_stream, data_only=True, read_only=False)
    result = ImportResult()

    for ws in wb.worksheets:
        if ws.max_row is None or ws.max_row == 0:
            result.sheet_results.append(
                SheetResult(name=ws.title, status="SKIPPED", reason="Sheet is empty"))
            continue

        header = _find_header_row(ws)
        if not header:
            result.sheet_results.append(SheetResult(
                name=ws.title,
                status="SKIPPED",
                reason="Required headers not found",
                missing_headers=list(REQUIRED_HEADERS.keys()),
            ))
            continue

        header_row, col_map = header
        sr = SheetResult(name=ws.title, status="PROCESSED")

        for r in range(header_row + 1, ws.max_row + 1):
            row_record, row_errors = _parse_data_row(ws, r, col_map)
            if row_errors:
                for e in row_errors:
                    e.sheet = ws.title
                    sr.errors.append(e)
            elif row_record is not None:
                result.records.append(row_record)
                sr.valid_rows += 1

        result.sheet_results.append(sr)

    return result


def _parse_data_row(ws: Worksheet, row: int, col_map: Dict[str, int]
                    ) -> Tuple[Optional[tuple], List[RowError]]:
    raw = {name: _effective_value(ws, row, col) for name, col in col_map.items()}

    if all(v is None or str(v).strip() == "" for v in raw.values()):
        return None, []

    errors: List[RowError] = []

    def check_missing(name: str):
        v = raw[name]
        if v is None or str(v).strip() == "":
            errors.append(RowError("", row, name, "MISSING", "value is empty"))

    for name in REQUIRED_HEADERS:
        check_missing(name)

    linq_id = None
    linq_raw = raw["Product Linq ID"]
    if linq_raw is not None and str(linq_raw).strip() != "":
        linq_id = _parse_linq_id(linq_raw)
        if linq_id is None:
            errors.append(RowError("", row, "Product Linq ID", "FORMAT",
                                   f'expected integer but got "{str(linq_raw).strip()}"'))

    if errors:
        return None, errors

    record = (
        str(raw["SKU"]).strip(),
        str(raw["CLOSEOUT_ID"]).strip(),
        linq_id,
        str(raw["Active Inactive Status-Default"]).strip(),
        str(raw["CLOSEOUT_TYPE"]).strip(),
        str(raw["Brand"]).strip(),
    )
    return record, []


def upsert_records(records: list) -> int:
    if not records:
        return 0
    conn = mysql.connector.connect(**DB_CONFIG)
    try:
        cur = conn.cursor()
        cur.executemany(UPSERT_SQL, records)
        conn.commit()
        return len(records)
    finally:
        conn.close()


app = Flask(__name__)
app.config["MAX_CONTENT_LENGTH"] = 25 * 1024 * 1024 


@app.get("/")
def upload_form():
    return render_template("upload.html")


@app.post("/import")
def do_import():
    file = request.files.get("file")
    if file is None or file.filename == "":
        return render_template("upload.html", error="No file was uploaded."), 400
    if not file.filename.lower().endswith(".xlsx"):
        return render_template(
            "upload.html",
            error=f"Only .xlsx files are supported (got: {file.filename})"), 400

    result = parse_workbook(file.stream)

    if result.records:
        try:
            result.imported_count = upsert_records(result.records)
        except mysql.connector.Error as e:
            result.db_error = str(e)

    return render_template("result.html", result=result, filename=file.filename)


if __name__ == "__main__":
    port = int(os.environ.get("SERVER_PORT", "5000"))
    app.run(host="0.0.0.0", port=port)
