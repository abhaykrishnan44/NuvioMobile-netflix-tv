#!/usr/bin/env python3
"""Parse per-profile Netflix viewing history CSV files into local JSON seeds.

Usage:
    python3 tools/parse_netflix_csv.py
    python3 tools/parse_netflix_csv.py "netflix view data/aa1.csv" --out tools/profile_seeds
"""

from __future__ import annotations

import argparse
import csv
import json
import re
from collections import defaultdict
from datetime import datetime
from pathlib import Path
from typing import Any

SEASON_RE = re.compile(
    r"^(?:Season|Series|Part|Volume|Vol\.?|Book|Chapter|Collection|S)\s*(\d+)$",
    re.IGNORECASE,
)
YEAR_RE = re.compile(r"^(19|20)\d{2}$")
EPISODE_NUM_RE = re.compile(r"^(?:Episode|Ep\.?)\s*(\d+)\b", re.IGNORECASE)
LIMITED_RE = re.compile(r"^(?:Limited Series|Miniseries)$", re.IGNORECASE)


def parse_netflix_date(raw: str) -> str:
    raw = raw.strip()
    if not raw:
        return ""
    for fmt in ("%m/%d/%y", "%m/%d/%Y", "%d/%m/%y", "%d/%m/%Y", "%Y-%m-%d"):
        try:
            return datetime.strptime(raw, fmt).strftime("%Y-%m-%d")
        except ValueError:
            continue
    return raw


def classify_title(raw_title: str) -> dict[str, Any]:
    title = raw_title.strip()
    parts = [p.strip() for p in title.split(": ")]

    if len(parts) >= 3:
        # Check if the second-to-last or second segment is a season/limited/year marker.
        for idx in range(1, len(parts) - 1):
            seg = parts[idx]
            m_season = SEASON_RE.match(seg)
            if m_season:
                show = ": ".join(parts[:idx])
                ep_title = ": ".join(parts[idx + 1 :])
                ep_match = EPISODE_NUM_RE.match(ep_title)
                return {
                    "type": "series",
                    "show": show,
                    "season": int(m_season.group(1)),
                    "season_label": seg,
                    "episode_number": int(ep_match.group(1)) if ep_match else None,
                    "episode_title": ep_title,
                    "raw_title": title,
                }
            if LIMITED_RE.match(seg):
                show = ": ".join(parts[:idx])
                ep_title = ": ".join(parts[idx + 1 :])
                ep_match = EPISODE_NUM_RE.match(ep_title)
                return {
                    "type": "series",
                    "show": show,
                    "season": 1,
                    "season_label": seg,
                    "limited_series": True,
                    "episode_number": int(ep_match.group(1)) if ep_match else None,
                    "episode_title": ep_title,
                    "raw_title": title,
                }
            if YEAR_RE.match(seg):
                show = ": ".join(parts[:idx])
                ep_title = ": ".join(parts[idx + 1 :])
                return {
                    "type": "series",
                    "show": show,
                    "season": int(seg),
                    "season_label": seg,
                    "episode_number": None,
                    "episode_title": ep_title,
                    "raw_title": title,
                }

        # Fallback: treat leading segments as show (useful for "Cyberpunk: Edgerunners: Let You Down")
        show = ": ".join(parts[:-1])
        ep_title = parts[-1]
        return {
            "type": "series",
            "show": show,
            "season": None,
            "season_label": None,
            "episode_number": None,
            "episode_title": ep_title,
            "raw_title": title,
        }

    if len(parts) == 2:
        # Two-part titles can be either "Show: Episode" (common for anime) or "Movie: Subtitle".
        # Mark as candidate_series initially; grouped post-pass resolves single vs multi-episode.
        return {
            "type": "ambiguous",
            "prefix": parts[0],
            "suffix": parts[1],
            "raw_title": title,
        }

    return {
        "type": "movie",
        "title": title,
        "raw_title": title,
    }


def parse_csv_file(csv_path: Path, profile_id: str | None = None) -> dict[str, Any]:
    pid = profile_id or csv_path.stem
    rows: list[tuple[dict[str, Any], str]] = []

    with csv_path.open("r", encoding="utf-8-sig", newline="") as f:
        reader = csv.DictReader(f)
        for row in reader:
            raw_title = (row.get("Title") or "").strip()
            if not raw_title:
                continue
            date_iso = parse_netflix_date(row.get("Date") or "")
            rows.append((classify_title(raw_title), date_iso))

    # Count prefixes for ambiguous "Prefix: Suffix" titles so multi-entry shows
    # (e.g. anime without "Season 1") group cleanly as series.
    prefix_counts: dict[str, int] = defaultdict(int)
    known_shows: set[str] = set()
    for item, _ in rows:
        if item["type"] == "series":
            known_shows.add(item["show"].lower())
        elif item["type"] == "ambiguous":
            prefix_counts[item["prefix"].lower()] += 1

    series_map: dict[str, dict[str, Any]] = {}
    movies_map: dict[str, dict[str, Any]] = {}
    dates: list[str] = []

    for item, date_iso in rows:
        if date_iso:
            dates.append(date_iso)

        item_type = item["type"]
        if item_type == "ambiguous":
            pfx_key = item["prefix"].lower()
            if prefix_counts[pfx_key] >= 2 or pfx_key in known_shows:
                item_type = "series"
                item = {
                    "type": "series",
                    "show": item["prefix"],
                    "season": None,
                    "season_label": None,
                    "episode_number": None,
                    "episode_title": item["suffix"],
                    "raw_title": item["raw_title"],
                }
            else:
                item_type = "movie"
                item = {
                    "type": "movie",
                    "title": item["raw_title"],
                    "raw_title": item["raw_title"],
                }

        if item_type == "series":
            show_name = item["show"]
            entry = series_map.setdefault(
                show_name,
                {
                    "title": show_name,
                    "watch_count": 0,
                    "last_watched": date_iso,
                    "first_watched": date_iso,
                    "seasons_seen": set(),
                    "episodes": [],
                },
            )
            entry["watch_count"] += 1
            if date_iso:
                if not entry["last_watched"] or date_iso > entry["last_watched"]:
                    entry["last_watched"] = date_iso
                if not entry["first_watched"] or date_iso < entry["first_watched"]:
                    entry["first_watched"] = date_iso
            if item.get("season") is not None:
                entry["seasons_seen"].add(item["season"])
            entry["episodes"].append(
                {
                    "season": item.get("season"),
                    "season_label": item.get("season_label"),
                    "episode_number": item.get("episode_number"),
                    "episode_title": item.get("episode_title"),
                    "date": date_iso,
                    "raw_title": item["raw_title"],
                }
            )
        else:
            movie_title = item["title"]
            entry = movies_map.setdefault(
                movie_title,
                {
                    "title": movie_title,
                    "watch_count": 0,
                    "last_watched": date_iso,
                    "first_watched": date_iso,
                    "dates": [],
                },
            )
            entry["watch_count"] += 1
            if date_iso:
                entry["dates"].append(date_iso)
                if not entry["last_watched"] or date_iso > entry["last_watched"]:
                    entry["last_watched"] = date_iso
                if not entry["first_watched"] or date_iso < entry["first_watched"]:
                    entry["first_watched"] = date_iso

    series_list = []
    for s in series_map.values():
        s["seasons_seen"] = sorted(s["seasons_seen"])
        s["episodes"].sort(key=lambda e: e["date"] or "", reverse=True)
        series_list.append(s)
    series_list.sort(key=lambda s: (s["last_watched"] or "", s["watch_count"]), reverse=True)

    movies_list = sorted(
        movies_map.values(),
        key=lambda m: (m["last_watched"] or "", m["watch_count"]),
        reverse=True,
    )

    dates_sorted = sorted(dates)
    return {
        "schema_version": 1,
        "source": "netflix_csv",
        "source_file": csv_path.name,
        "profile_id": pid,
        "summary": {
            "total_rows": len(rows),
            "unique_series": len(series_list),
            "unique_movies": len(movies_list),
            "date_min": dates_sorted[0] if dates_sorted else None,
            "date_max": dates_sorted[-1] if dates_sorted else None,
        },
        "series": series_list,
        "movies": movies_list,
    }


def main() -> None:
    parser = argparse.ArgumentParser(description="Parse Netflix viewing history CSVs per profile.")
    parser.add_argument(
        "inputs",
        nargs="*",
        help="CSV files or directories (defaults to 'netflix view data').",
    )
    parser.add_argument(
        "--out",
        default="tools/profile_seeds",
        help="Output directory for per-profile JSON files.",
    )
    args = parser.parse_args()

    input_paths: list[Path] = []
    if args.inputs:
        for raw in args.inputs:
            p = Path(raw)
            if p.is_dir():
                input_paths.extend(sorted(p.glob("*.csv")))
            elif p.is_file():
                input_paths.append(p)
    else:
        default_dir = Path("netflix view data")
        if default_dir.is_dir():
            input_paths.extend(sorted(default_dir.glob("*.csv")))

    if not input_paths:
        raise SystemExit("No CSV files found.")

    out_dir = Path(args.out)
    out_dir.mkdir(parents=True, exist_ok=True)

    index: list[dict[str, Any]] = []
    for csv_path in input_paths:
        data = parse_csv_file(csv_path)
        out_file = out_dir / f"{data['profile_id']}.json"
        out_file.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
        index.append(
            {
                "profile_id": data["profile_id"],
                "file": out_file.name,
                **data["summary"],
            }
        )
        s = data["summary"]
        print(
            f"{csv_path.name} -> {out_file} "
            f"(rows={s['total_rows']}, series={s['unique_series']}, movies={s['unique_movies']}, "
            f"range={s['date_min']}..{s['date_max']})"
        )

    index_file = out_dir / "index.json"
    index_file.write_text(json.dumps({"profiles": index}, indent=2) + "\n", encoding="utf-8")
    print(f"Wrote index -> {index_file}")


if __name__ == "__main__":
    main()
