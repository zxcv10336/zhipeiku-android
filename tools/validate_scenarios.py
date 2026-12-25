#!/usr/bin/env python3
"""校验 scenarios.json 中每条法条引用在离线法规库中真实存在。"""
import gzip
import json
import os
import re

HERE = os.path.dirname(os.path.abspath(__file__))
DATA = os.path.join(os.path.dirname(HERE), "app", "src", "main", "assets", "data")
DIG = "零一二三四五六七八九"


def cn(n):
    if n < 10:
        return DIG[n]
    if n < 20:
        return "十" + (DIG[n % 10] if n % 10 else "")
    if n < 100:
        return DIG[n // 10] + "十" + (DIG[n % 10] if n % 10 else "")
    if n < 1000:
        h, r = divmod(n, 100)
        s = DIG[h] + "百"
        if r == 0:
            return s
        if r < 10:
            return s + "零" + DIG[r]
        if r < 20:
            return s + "一十" + (DIG[r % 10] if r % 10 else "")
        return s + cn(r)
    h, r = divmod(n, 1000)
    s = DIG[h] + "千"
    if r == 0:
        return s
    if r < 100:
        return s + "零" + cn(r)
    return s + cn(r)


cat = json.load(gzip.open(os.path.join(DATA, "catalog.json.gz"), "rt", encoding="utf-8"))
laws = {}
for fn in {c["file"] for c in cat if c.get("file")}:
    laws.update(json.load(gzip.open(os.path.join(DATA, fn + ".json.gz"), "rt", encoding="utf-8")))
sc = json.load(open(os.path.join(DATA, "scenarios.json"), encoding="utf-8"))
bad = 0
for s in sc["scenarios"]:
    for ref in s["laws"]:
        name, n = ref["law"], ref["art"]
        cands = [c for c in cat if c["builtin"] and (c["name"] or "") == name]
        if not cands:
            cands = [c for c in cat if c["builtin"] and (c["name"] or "").startswith(name)]
        hit = None
        for c in cands:
            if c["id"] not in laws:
                continue
            text = "\n".join(b["t"] for b in laws[c["id"]]["blocks"])
            if any(line.startswith("第" + cn(n) + "条") for line in text.split("\n")):
                hit = c["name"]
                break
        if not hit:
            bad += 1
            print(f"缺失: {s['id']} -> {name} 第{n}条 (候选 {[c['name'] for c in cands][:3]})")
    for k in s.get("caseKeys", []):
        if not any(k in ((c["name"] or "") + (c.get("title") or "")) for c in cat if c["level"] == "案例"):
            print(f"案例关键字无匹配: {s['id']} -> {k}")
print("引用总数:", sum(len(s["laws"]) for s in sc["scenarios"]), "缺失:", bad)
