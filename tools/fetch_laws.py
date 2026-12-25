#!/usr/bin/env python3
"""从 LawRefBook/Laws 仓库拉取现行有效法规与案例，生成 App 离线库。

输出（放到 app/src/main/assets/data/）：
  laws.json.gz    内置法规全文（宪法、法律、监察法规、司法解释、行政法规、案例）
  catalog.json.gz 全量目录索引（含部门规章、地方性法规未内置条目，供联网按需下载）

用法：python3 tools/fetch_laws.py [--refresh-db]
"""
import argparse
import gzip
import json
import os
import re
import sqlite3
import sys
import time
import urllib.parse
from concurrent.futures import ThreadPoolExecutor, as_completed

import requests

RAW = "https://raw.githubusercontent.com/LawRefBook/Laws/master/"
DB_URL = RAW + "db.sqlite3"
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
OUT = os.path.join(ROOT, "app", "src", "main", "assets", "data")
CACHE = os.path.join(HERE, "cache")
DB = os.path.join(HERE, "laws.sqlite3")

BUNDLE_LEVELS = ("宪法", "法律", "监察法规", "司法解释", "行政法规", "案例")
LEVEL_ORDER = {"宪法": 0, "法律": 1, "监察法规": 2, "行政法规": 3, "司法解释": 4, "案例": 5, "部门规章": 6}


def md_path(folder, name, filename, publish):
    base = filename or (f"{name}({publish})" if publish else name)
    return "/".join(urllib.parse.quote(s) for s in (folder, base + ".md"))


def clean_markdown(md):
    """把 markdown 压成 App 用的块列表：{"h": 级别(0=正文), "t": 文本}。"""
    md = re.sub(r"<!--.*?-->", "", md, flags=re.S)
    blocks = []
    for line in md.splitlines():
        s = line.strip()
        if not s or s.startswith("---"):
            continue
        m = re.match(r"^(#{1,6})\s*(.*)$", s)
        if m:
            blocks.append({"h": len(m.group(1)), "t": m.group(2).strip()})
            continue
        s = re.sub(r"\*\*(.+?)\*\*", r"\1", s)
        s = re.sub(r"\[\[?(.+?)\]\]?.*", r"\1", s)
        blocks.append({"h": 0, "t": s})
    return blocks


def fetch(path, retries=4):
    url = RAW + path
    for i in range(retries):
        try:
            r = requests.get(url, timeout=40, headers={"User-Agent": "Mozilla/5.0"})
            if r.status_code == 200:
                return r.text
            if r.status_code == 404:
                return None
        except requests.RequestException:
            pass
        time.sleep(1.5 * (i + 1))
    return None


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--refresh-db", action="store_true")
    ap.add_argument("--workers", type=int, default=12)
    args = ap.parse_args()

    os.makedirs(CACHE, exist_ok=True)
    os.makedirs(OUT, exist_ok=True)
    if args.refresh_db or not os.path.exists(DB):
        print("下载目录数据库 ...")
        r = requests.get(DB_URL, timeout=120, headers={"User-Agent": "Mozilla/5.0"})
        r.raise_for_status()
        with open(DB, "wb") as f:
            f.write(r.content)

    con = sqlite3.connect(DB)
    rows = con.execute(
        """select l.id, l.level, l.name, l.subtitle, l.filename, l.publish, l.valid_from, l.valid_to,
                  l.ver, l.tags, c.folder, c.name
           from law l join category c on c.id = l.category_id
           where l.valid_to = '2099-12-31' or l.level = '案例'"""
    ).fetchall()
    print("目录条目:", len(rows))

    catalog, jobs = [], []
    for (lid, level, name, subtitle, filename, publish, vfrom, vto, ver, tags, folder, catname) in rows:
        path = md_path(folder, name, filename, publish)
        item = {
            "id": lid, "level": level, "name": name,
            "title": subtitle or name, "publish": publish, "validFrom": vfrom,
            "category": catname or folder, "path": path,
            "builtin": level in BUNDLE_LEVELS,
        }
        catalog.append(item)
        if item["builtin"]:
            jobs.append(item)
    catalog.sort(key=lambda x: (LEVEL_ORDER.get(x["level"], 9), x["name"], x["publish"] or ""))

    laws, failed = {}, []
    cache_file = os.path.join(CACHE, "bundle.json")
    if os.path.exists(cache_file):
        with open(cache_file, encoding="utf-8") as f:
            laws = json.load(f)
        laws = {k: v for k, v in laws.items() if k in {j["id"] for j in jobs}}
    todo = [j for j in jobs if j["id"] not in laws]
    print("待下载:", len(todo))

    def work(j):
        return j, fetch(j["path"])

    done = 0
    with ThreadPoolExecutor(max_workers=args.workers) as ex:
        futs = [ex.submit(work, j) for j in todo]
        for fut in as_completed(futs):
            j, text = fut.result()
            done += 1
            if done % 100 == 0:
                print(f"  已下载 {done}/{len(todo)}")
            if text:
                laws[j["id"]] = {"blocks": clean_markdown(text), "chars": len(text)}
            else:
                failed.append(j["path"])
    if failed:
        print("下载失败:", len(failed))
        for p in failed[:20]:
            print("  ", p)

    with open(cache_file, "w", encoding="utf-8") as f:
        json.dump(laws, f, ensure_ascii=False)

    total = sum(v["chars"] for v in laws.values())
    print(f"内置法规 {len(laws)} 部，正文 {total/1024/1024:.1f} MB")

    # 按层级切块（每块约 600 KB 原文），App 按需解压，避免一次性占用内存
    files = {}
    for item in catalog:
        if item["id"] not in laws:
            item["file"] = None
            continue
        chunk_key = None
        for key in files:
            if key.startswith(item["level"] + "|") and files[key]["size"] < 600_000:
                chunk_key = key
                break
        if chunk_key is None:
            chunk_key = f"{item['level']}|{len([k for k in files if k.startswith(item['level'] + '|')]) + 1}"
            files[chunk_key] = {"size": 0, "laws": {}}
        files[chunk_key]["laws"][item["id"]] = laws[item["id"]]
        files[chunk_key]["size"] += laws[item["id"]]["chars"]
        item["file"] = "_".join(chunk_key.split("|"))
    for old in os.listdir(OUT):
        if old.startswith("laws_") and old.endswith(".json.dat"):
            os.remove(os.path.join(OUT, old))
    for key, data in files.items():
        fn = "_".join(key.split("|")) + ".json.dat"
        with gzip.open(os.path.join(OUT, fn), "wt", encoding="utf-8") as f:
            json.dump(data["laws"], f, ensure_ascii=False, separators=(",", ":"))
        print(fn, os.path.getsize(os.path.join(OUT, fn)) // 1024, "KB", len(data["laws"]), "部")
    with gzip.open(os.path.join(OUT, "catalog.json.dat"), "wt", encoding="utf-8") as f:
        json.dump(catalog, f, ensure_ascii=False, separators=(",", ":"))
    print("catalog.json.dat", os.path.getsize(os.path.join(OUT, "catalog.json.dat")) // 1024, "KB", len(catalog), "条")


if __name__ == "__main__":
    sys.exit(main())
