package io.github.zxcv10336.zhipeiku.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

/** 大模型分析（OpenAI 兼容的 chat/completions 接口：豆包、DeepSeek、通义、智谱、OpenAI 均可用）。 */
public class LLMClient {
    public static final String[][] PRESETS = {
            {"豆包 · 火山方舟", "https://ark.cn-beijing.volces.com/api/v3", "doubao-seed-1-6-250615"},
            {"DeepSeek", "https://api.deepseek.com/v1", "deepseek-chat"},
            {"通义千问", "https://dashscope.aliyuncs.com/compatible-mode/v1", "qwen-plus"},
            {"智谱 GLM", "https://open.bigmodel.cn/api/paas/v4", "glm-4-flash"},
            {"OpenAI", "https://api.openai.com/v1", "gpt-4o-mini"},
    };

    private final SharedPreferences p;
    private final ScenarioEngine engine;

    private LLMClient(Context ctx) {
        p = Store.get(ctx).prefs;
        engine = ScenarioEngine.get(ctx);
    }

    private static LLMClient instance;

    public static synchronized LLMClient get(Context ctx) {
        if (instance == null) instance = new LLMClient(ctx.getApplicationContext());
        return instance;
    }

    public android.content.SharedPreferences prefs() { return p; }

    public boolean enabled() {
        return p.getBoolean("ai_enabled", false) && !base().isEmpty() && !key().isEmpty() && !model().isEmpty();
    }

    public String base() { return strip(p.getString("ai_base", PRESETS[0][1])); }
    public String key() { return p.getString("ai_key", "").trim(); }
    public String model() { return p.getString("ai_model", PRESETS[0][2]).trim(); }
    public String provider() { return p.getString("ai_provider", PRESETS[0][0]); }

    private static String strip(String s) {
        String t = s.trim();
        while (t.endsWith("/")) t = t.substring(0, t.length() - 1);
        return t;
    }

    public interface AIResult {
        void onResult(JSONObject result, Exception error);
    }

    /** 描述困境 → 结构化分析。失败时回调 error，由界面回退到本地规则结果。 */
    public void analyze(String text, JSONObject localRef, String retrievedContext, AIResult cb) {
        analyze(text, localRef, retrievedContext, ScenarioEngine.looksLikePrison(text), cb);
    }

    /** 狱内执法视角：从事件定性、民警权限、程序、权利保障、现场处置、报告、自身风险多角度分析。 */
    public void analyze(String text, JSONObject localRef, String retrievedContext, boolean prison, AIResult cb) {
        if (!enabled()) { cb.onResult(null, new Exception("未配置大模型")); return; }
        if (prison) { analyzePrison(text, localRef, retrievedContext, cb); return; }
        StringBuilder sys = new StringBuilder();
        sys.append("你是中国法律实务助手。用户会描述一个现实法律困境，请基于中国大陆现行有效法律给出可操作的分析。")
           .append("只输出一个 JSON 对象，不要输出 Markdown 代码块或其他文字。字段：\n")
           .append("summary(字符串，150字内的总体判断)，scenarioId(字符串，若属于下列场景之一则填其id，否则填\"\"：")
           .append(sceneIds()).append(")，riskLevel(整数1-3，1=可自行协商处理，2=建议咨询专业人士，3=紧急或可能涉及刑事责任)，")
           .append("laws(数组，每项{law:法规简称,article:条号整数,note:适用说明}，最多6条，条号必须准确，不确定就填0)，")
           .append("steps(字符串数组，按顺序的处理步骤，4-7条)，evidence(字符串数组，应准备的证据，4-7条)，")
           .append("warnings(字符串数组，风险提示与常见误区，3-5条)，limitation(字符串，时效/期限提示)。\n")
           .append("参考：本地规则引擎给出的初步匹配如下，法条引用优先采用其中的条目，可补充但不得编造条号：\n")
           .append(localRef == null ? "" : localRef.toString());
        if (retrievedContext != null && !retrievedContext.isEmpty()) {
            sys.append("\n以下是从法规库全文检索到的相关条文，请优先据此引用（保留原有条号），与本地参考冲突时以条文原文为准：\n")
               .append(retrievedContext);
        }
        JSONObject body = new JSONObject();
        try {
            JSONArray msgs = new JSONArray();
            msgs.put(new JSONObject().put("role", "system").put("content", sys.toString()));
            msgs.put(new JSONObject().put("role", "user").put("content", "困境描述：" + text));
            body.put("model", model()).put("messages", msgs).put("temperature", 0.2).put("stream", false);
        } catch (Exception ignored) {}
        Net.postJson(base() + "/chat/completions", body.toString(), (resp, err) -> {
            if (err != null) { cb.onResult(null, err); return; }
            try {
                JSONObject o = new JSONObject(resp);
                String content = o.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content");
                JSONObject parsed = extract(content);
                if (parsed == null) {
                    parsed = new JSONObject().put("mode", "ai_text").put("text", content);
                } else {
                    parsed.put("mode", "ai");
                }
                cb.onResult(parsed, null);
            } catch (Exception e) {
                cb.onResult(null, e);
            }
        });
    }

    private void analyzePrison(String text, JSONObject localRef, String retrievedContext, AIResult cb) {
        StringBuilder sys = new StringBuilder();
        sys.append("你是中国监狱人民警察的执法分析助手。用户是监狱民警，会描述工作中实际遇到的情况（涉及罪犯、家属、同事或自身）。")
           .append("请站在监狱民警的角度，基于中国大陆现行有效的《刑法》《刑事诉讼法》《监狱法》《人民警察法》及司法部规定，从多个角度给出可以直接执行的分析。")
           .append("只输出一个 JSON 对象，不要输出 Markdown 代码块或其他文字。字段：\n")
           .append("summary(字符串，200字内：这是什么性质的事件、最要紧的三件事)，")
           .append("riskLevel(整数1-3，1=按常规程序办理，2=需报告并注意程序，3=紧急/可能涉刑或涉事故)，")
           .append("issues(数组，每项{aspect:角度, text:分析}，角度从“事件定性/罪犯法律责任/民警职权与程序/罪犯权利保障/事故与责任”中按需选取，3-6条)，")
           .append("laws(数组，每项{law:法规简称,article:条号整数,note:适用说明}，最多8条，条号必须准确，不确定填0)，")
           .append("onsite(字符串数组，现场处置步骤，按时间顺序，每条以“时间：动作”格式，如“0–1分钟：…”，5-8条)，")
           .append("medical(字符串数组，涉及人员受伤、突发疾病、自伤、中毒、烧伤、触电、中暑等情形时的现场医学处置步骤，按“看到什么 → 立刻做什么”写，含止血、心肺复苏、固定、体位、禁忌与送医红线，3-6条；不涉及人身伤害时给空数组)，")
           .append("reports(字符串数组，需要报告或报请的对象、时限和内容，2-4条)，")
           .append("evidence(字符串数组，需要固定的证据与记录，4-7条)，")
           .append("selfRisk(字符串数组，民警自身容易踩的红线与防范，3-5条)，")
           .append("warnings(字符串数组，常见误区与注意事项，3-5条)，")
           .append("limitation(字符串，相关期限/时效提示)。\n")
           .append("要求：区分“罪犯违纪”与“又犯罪”的处理路径；民警使用戒具、警械、搜查、惩戒必须写明法律依据和审批程序；")
           .append("不得建议任何法外处置、体罚、变相处罚或隐瞒事故的内容；条号只引用你确定的内容。\n")
           .append("医学处置只能是现场第一时间的急救措施（压迫止血、心肺复苏、固定、体位、降温、冲洗、不催吐不塞物等），必须同时提示呼叫急救与送医；不得给出用药剂量、不得建议由民警实施超出急救范围的医疗操作。\n")
           .append("参考：本地规则引擎匹配到的狱内执法场景如下，法条与处置要点可优先采用，可补充但不得编造条号：\n")
           .append(localRef == null ? "" : localRef.toString());
        if (retrievedContext != null && !retrievedContext.isEmpty()) {
            sys.append("\n以下是从法规库全文检索到的相关条文，引用时以条文原文为准：\n").append(retrievedContext);
        }
        JSONObject body = new JSONObject();
        try {
            JSONArray msgs = new JSONArray();
            msgs.put(new JSONObject().put("role", "system").put("content", sys.toString()));
            msgs.put(new JSONObject().put("role", "user").put("content", "情况描述：" + text));
            body.put("model", model()).put("messages", msgs).put("temperature", 0.2).put("stream", false);
        } catch (Exception ignored) {}
        Net.postJson(base() + "/chat/completions", body.toString(), (resp, err) -> {
            if (err != null) { cb.onResult(null, err); return; }
            try {
                String content = new JSONObject(resp).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content");
                JSONObject parsed = extract(content);
                if (parsed == null) parsed = new JSONObject().put("mode", "ai_text").put("text", content);
                else {
                    parsed.put("mode", "ai").put("prison", true);
                    for (String k : new String[]{"issues", "onsite", "reports", "selfRisk", "medical"}) if (!parsed.has(k)) parsed.put(k, new JSONArray());
                }
                cb.onResult(parsed, null);
            } catch (Exception e) { cb.onResult(null, e); }
        });
    }

    /** 多轮追问：system + 历史轮次（[{role,content}]，不含 system），返回 {mode:"ai_text", text}。 */
    public void chat(String system, JSONArray turns, AIResult cb) {
        if (!enabled()) { cb.onResult(null, new Exception("未配置大模型")); return; }
        JSONObject body = new JSONObject();
        try {
            JSONArray msgs = new JSONArray();
            msgs.put(new JSONObject().put("role", "system").put("content", system));
            for (int i = 0; i < turns.length(); i++) msgs.put(turns.getJSONObject(i));
            body.put("model", model()).put("messages", msgs).put("temperature", 0.2).put("stream", false);
        } catch (Exception ignored) {}
        Net.postJson(base() + "/chat/completions", body.toString(), (resp, err) -> {
            if (err != null) { cb.onResult(null, err); return; }
            try {
                String content = new JSONObject(resp).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content");
                cb.onResult(new JSONObject().put("mode", "ai_text").put("text", content), null);
            } catch (Exception e) { cb.onResult(null, e); }
        });
    }

    /** 自由问答：system + user，返回 {mode:"ai_text", text}。失败回调 error。 */
    public void ask(String system, String user, AIResult cb) {
        if (!enabled()) { cb.onResult(null, new Exception("未配置大模型")); return; }
        JSONObject body = new JSONObject();
        try {
            JSONArray msgs = new JSONArray();
            msgs.put(new JSONObject().put("role", "system").put("content", system));
            msgs.put(new JSONObject().put("role", "user").put("content", user));
            body.put("model", model()).put("messages", msgs).put("temperature", 0.2).put("stream", false);
        } catch (Exception ignored) {}
        Net.postJson(base() + "/chat/completions", body.toString(), (resp, err) -> {
            if (err != null) { cb.onResult(null, err); return; }
            try {
                String content = new JSONObject(resp).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content");
                cb.onResult(new JSONObject().put("mode", "ai_text").put("text", content), null);
            } catch (Exception e) { cb.onResult(null, e); }
        });
    }

    public void test(AIResult cb) {
        if (!enabled()) { cb.onResult(null, new Exception("请先填写接口地址、密钥和模型")); return; }
        JSONObject body = new JSONObject();
        try {
            JSONArray msgs = new JSONArray();
            msgs.put(new JSONObject().put("role", "user").put("content", "只回复两个字：正常"));
            body.put("model", model()).put("messages", msgs).put("max_tokens", 10);
        } catch (Exception ignored) {}
        Net.postJson(base() + "/chat/completions", body.toString(), (resp, err) -> {
            if (err != null) { cb.onResult(null, err); return; }
            try {
                String content = new JSONObject(resp).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content");
                cb.onResult(new JSONObject().put("text", content), null);
            } catch (Exception e) {
                cb.onResult(null, e);
            }
        });
    }

    private String sceneIds() {
        StringBuilder sb = new StringBuilder();
        for (JSONObject o : engine.all()) sb.append(o.optString("id")).append("=").append(o.optString("name")).append("；");
        return sb.toString();
    }

    private static JSONObject extract(String content) {
        try {
            int s = content.indexOf('{');
            int e = content.lastIndexOf('}');
            if (s < 0 || e <= s) return null;
            JSONObject o = new JSONObject(content.substring(s, e + 1));
            if (!o.has("summary")) return null;
            if (!o.has("laws")) o.put("laws", new JSONArray());
            if (!o.has("steps")) o.put("steps", new JSONArray());
            if (!o.has("evidence")) o.put("evidence", new JSONArray());
            if (!o.has("warnings")) o.put("warnings", new JSONArray());
            if (!o.has("limitation")) o.put("limitation", "");
            return o;
        } catch (Exception e) {
            return null;
        }
    }
}
