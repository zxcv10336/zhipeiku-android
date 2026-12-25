package io.github.zxcv10336.zhipeiku.data;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 本地规则引擎：用关键词加权匹配困境场景，输出法条、程序、证据与注意事项。 */
public class ScenarioEngine {
    private static ScenarioEngine instance;
    private final List<JSONObject> scenarios = new ArrayList<>();
    private final Map<String, JSONObject> byId = new LinkedHashMap<>();

    public static class Hit {
        public JSONObject scenario;
        public int score;
        public List<String> matched = new ArrayList<>();
    }

    private ScenarioEngine(Context ctx) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(ctx.getAssets().open("data/scenarios.json"), "UTF-8"))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            JSONArray arr = new JSONObject(sb.toString()).getJSONArray("scenarios");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                scenarios.add(o);
                byId.put(o.getString("id"), o);
            }
        } catch (Exception ignored) {}
    }

    public static synchronized ScenarioEngine get(Context ctx) {
        if (instance == null) instance = new ScenarioEngine(ctx.getApplicationContext());
        return instance;
    }

    public List<JSONObject> all() { return scenarios; }

    public JSONObject byId(String id) { return byId.get(id); }

    public List<String> groups() {
        LinkedHashMap<String, Boolean> g = new LinkedHashMap<>();
        for (JSONObject o : scenarios) g.put(o.optString("group"), true);
        return new ArrayList<>(g.keySet());
    }

    /** 关键词加权匹配，返回得分大于 0 的场景（按得分降序）。 */
    public List<Hit> analyze(String text) {
        List<Hit> hits = new ArrayList<>();
        if (text == null) text = "";
        String t = text.toLowerCase();
        for (JSONObject o : scenarios) {
            Hit h = new Hit();
            h.scenario = o;
            JSONArray kws = o.optJSONArray("keywords");
            if (kws != null) {
                for (int i = 0; i < kws.length(); i++) {
                    JSONArray k = kws.optJSONArray(i);
                    if (k == null || k.length() < 2) continue;
                    String kw = k.optString(0);
                    if (t.contains(kw)) {
                        h.score += k.optInt(1);
                        h.matched.add(kw);
                    }
                }
            }
            // 单个弱关键词（权重≤1）不足以判定情形，避免“社保”落到“未签合同”这类误判
            if (h.score >= 2) hits.add(h);
        }
        Collections.sort(hits, (a, b) -> b.score - a.score);
        return hits;
    }

    /** 把场景对象整理为分析结果 JSON（与 AI 输出结构一致）。 */
    public JSONObject resultFromScenario(JSONObject o) {
        JSONObject r = new JSONObject();
        try {
            r.put("summary", o.optString("summary"))
             .put("scenarioId", o.optString("id"))
             .put("scenarioName", o.optString("name"))
             .put("riskLevel", o.optInt("risk", 2))
             .put("laws", o.optJSONArray("laws"))
             .put("steps", o.optJSONArray("steps"))
             .put("evidence", o.optJSONArray("evidence"))
             .put("warnings", o.optJSONArray("warnings"))
             .put("limitation", o.optString("limitation"))
             .put("caseKeys", o.optJSONArray("caseKeys") == null ? new JSONArray() : o.optJSONArray("caseKeys"))
             .put("mode", "local");
        } catch (Exception ignored) {}
        return r;
    }

    public JSONObject analyzeToResult(String text) {
        List<Hit> hits = analyze(text);
        JSONObject r = new JSONObject();
        try {
            if (hits.isEmpty()) {
                r.put("summary", "未能从描述中识别出明确的困境类型。你可以补充时间、人物、对方行为和你的诉求，或在「常见困境」中选择最接近的场景；配置大模型后也可以获得更有针对性的分析。")
                 .put("laws", new JSONArray()).put("steps", new JSONArray()).put("evidence", new JSONArray())
                 .put("warnings", new JSONArray()).put("limitation", "").put("riskLevel", 1)
                 .put("mode", "local").put("candidates", new JSONArray());
                return r;
            }
            Hit top = hits.get(0);
            r = resultFromScenario(top.scenario);
            r.put("matched", new JSONArray(top.matched));
            JSONArray cand = new JSONArray();
            for (int i = 1; i < Math.min(hits.size(), 4); i++) {
                Hit h = hits.get(i);
                cand.put(new JSONObject().put("id", h.scenario.optString("id")).put("name", h.scenario.optString("name")).put("score", h.score));
            }
            r.put("candidates", cand);
            if (!top.matched.isEmpty()) {
                r.put("summary", "识别到的情形：" + top.scenario.optString("name") + "（依据关键词：" + String.join("、", top.matched) + "）。\n" + top.scenario.optString("summary"));
            }
        } catch (Exception ignored) {}
        return r;
    }
}
