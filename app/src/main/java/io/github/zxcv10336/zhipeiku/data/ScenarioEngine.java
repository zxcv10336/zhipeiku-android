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

    public static final String PRISON_GROUP = "狱内执法";
    private static final String[] PRISON_WORDS = {"罪犯", "犯人", "监区", "狱内", "监狱", "民警", "服刑", "囚", "在押", "禁闭", "监室", "劳动现场", "包夹"};

    /** 自动判断描述是否属于狱内执法场景。 */
    public static boolean looksLikePrison(String text) {
        if (text == null) text = "";
        int n = 0;
        for (String w : PRISON_WORDS) if (text.contains(w)) n++;
        return n >= 1;
    }

    /** 关键词加权匹配，返回得分大于 0 的场景（按得分降序）。mode：auto / prison / general。 */
    public List<Hit> analyze(String text) { return analyze(text, "auto"); }

    public List<Hit> analyze(String text, String mode) {
        List<Hit> hits = new ArrayList<>();
        if (text == null) text = "";
        if (mode == null) mode = "auto";
        String t = text.toLowerCase();
        boolean prisonBias = "prison".equals(mode) || ("auto".equals(mode) && looksLikePrison(text));
        for (JSONObject o : scenarios) {
            boolean isPrison = PRISON_GROUP.equals(o.optString("group"));
            if ("prison".equals(mode) && !isPrison) continue;
            if ("general".equals(mode) && isPrison) continue;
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
            if (isPrison && prisonBias) h.score += 2;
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
             .put("issues", o.optJSONArray("issues") == null ? new JSONArray() : o.optJSONArray("issues"))
             .put("onsite", o.optJSONArray("onsite") == null ? new JSONArray() : o.optJSONArray("onsite"))
             .put("reports", o.optJSONArray("reports") == null ? new JSONArray() : o.optJSONArray("reports"))
             .put("selfRisk", o.optJSONArray("selfRisk") == null ? new JSONArray() : o.optJSONArray("selfRisk"))
             .put("medical", o.optJSONArray("medical") == null ? new JSONArray() : o.optJSONArray("medical"))
             .put("prison", PRISON_GROUP.equals(o.optString("group")))
             .put("mode", "local");
        } catch (Exception ignored) {}
        return r;
    }

    public JSONObject analyzeToResult(String text) { return analyzeToResult(text, "auto"); }

    public JSONObject analyzeToResult(String text, String mode) {
        List<Hit> hits = analyze(text, mode);
        JSONObject r = new JSONObject();
        try {
            if (hits.isEmpty()) {
                r.put("summary", "未能从描述中识别出明确的困境类型。你可以补充时间、人物、对方行为和你的诉求，或在「常见困境」中选择最接近的场景；配置大模型后也可以获得更有针对性的分析。")
                 .put("laws", new JSONArray()).put("steps", new JSONArray()).put("evidence", new JSONArray())
                 .put("warnings", new JSONArray()).put("limitation", "").put("riskLevel", 1)
                 .put("mode", "local").put("candidates", new JSONArray()).put("prison", "prison".equals(mode));
                if ("prison".equals(mode)) r.put("summary", "未能匹配到狱内执法场景。请补充时间、地点、涉及的罪犯或人员、现场行为和已经采取的措施；也可以从「狱警工具 → 监狱工作要点」按板块查看处置要点，或配置大模型后获得结合全库条文的分析。");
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
