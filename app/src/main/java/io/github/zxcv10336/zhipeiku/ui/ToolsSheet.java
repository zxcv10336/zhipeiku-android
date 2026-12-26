package io.github.zxcv10336.zhipeiku.ui;

import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import io.github.zxcv10336.zhipeiku.R;
import io.github.zxcv10336.zhipeiku.data.LLMClient;
import io.github.zxcv10336.zhipeiku.data.LawLibrary;

/**
 * 执法工具：办案期限计算、刑期与释放日、执法文书要点、办案助手。
 * 期限按「开始的日不算在期间以内」计算，结果附依据条文；节假日顺延由办案人自行核对。
 */
public class ToolsSheet extends Sheet {
    private static final SimpleDateFormat DF = new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA);
    private static final String RULE_NOTE = "计算规则（《刑事诉讼法》第105条）：期间以时、日、月计算，开始的时和日不算在期间以内；法定期间不包括路途上的时间；期满最后一日为节假日的，以节假日后的第一日为期满日期，但犯罪嫌疑人、被告人或者罪犯在押期间，应当至期满之日为止，不得因节假日而延长。";

    private static final String[][] PERIODS = {
            {"拘留后提请审查批准逮捕（一般）", "3", "《刑事诉讼法》第91条：公安机关对被拘留的人，认为需要逮捕的，应当在拘留后的3日以内提请人民检察院审查批准。"},
            {"拘留后提请批捕（特殊情况延长）", "7", "《刑事诉讼法》第91条：在特殊情况下，提请审查批准的时间可以延长1日至4日（此处按最长计）。"},
            {"拘留后提请批捕（流窜 / 多次 / 结伙作案）", "30", "《刑事诉讼法》第91条：对于流窜作案、多次作案、结伙作案的重大嫌疑分子，提请审查批准的时间可以延长至30日。"},
            {"检察院审查批准逮捕", "7", "《刑事诉讼法》第91条：人民检察院应当自接到公安机关提请批准逮捕书后的7日以内，作出批准逮捕或者不批准逮捕的决定。"},
            {"逮捕后侦查羁押期限", "60", "《刑事诉讼法》第156条：对犯罪嫌疑人逮捕后的侦查羁押期限不得超过2个月（此处按60日计）。"},
            {"侦查羁押期限延长（案情复杂）", "30", "《刑事诉讼法》第156条：案情复杂、期限届满不能终结的案件，可以经上一级人民检察院批准延长1个月（按30日计）。"},
            {"审查起诉期限", "30", "《刑事诉讼法》第172条：人民检察院对于监察机关、公安机关移送起诉的案件，应当在1个月以内作出决定（按30日计）。"},
            {"审查起诉期限延长（重大复杂）", "15", "《刑事诉讼法》第172条：重大、复杂的案件，可以延长15日。"},
            {"补充侦查期限（每次）", "30", "《刑事诉讼法》第175条：对于补充侦查的案件，应当在1个月以内补充侦查完毕，以2次为限；补充侦查完毕移送起诉后，重新计算审查起诉期限。"},
            {"一审审理期限", "60", "《刑事诉讼法》第208条：人民法院审理公诉案件，应当在受理后2个月以内宣判，至迟不得超过3个月。"},
            {"一审审理期限（至迟）", "90", "《刑事诉讼法》第208条：至迟不得超过3个月；对于可能判处死刑的案件或者附带民事诉讼的案件等，经批准可以延长3个月。"},
            {"上诉 / 抗诉期限（不服判决）", "10", "《刑事诉讼法》第230条：不服判决的上诉和抗诉的期限为10日，从接到判决书、裁定书的第二日起算。"},
            {"上诉 / 抗诉期限（不服裁定）", "5", "《刑事诉讼法》第230条：不服裁定的上诉和抗诉的期限为5日。"},
            {"治安案件办理期限", "30", "《治安管理处罚法》：公安机关办理治安案件的期限，自受理之日起不得超过30日；案情重大、复杂的，经上一级公安机关批准可以延长30日（该法 2025 年修订，自 2026 年 1 月 1 日起施行，引用前请核对条号）。"},
    };

    private static final String[][] TEMPLATES = {
            {"现场执法记录要点", "1. 时间、地点、天气、在场人员及身份核验情况；\n2. 事由：接警 / 巡查发现 / 群众举报，接报编号；\n3. 现场情况：人员、物品、痕迹的位置与状态的客观描述，避免评价性用语；\n4. 执法措施：口头警告、传唤、强制措施、扣押等，注明法律依据、实施时间与执行人；\n5. 告知情况：权利义务告知、通知家属、翻译或未成年人特殊程序；\n6. 证据：现场照片、录像、证人联系方式、扣押清单编号；\n7. 现场人员对记录的意见与签名，拒绝签名的原因；\n8. 执法记录仪编号与资料归档位置。"},
            {"询问 / 讯问提纲要点", "1. 身份核实：姓名、出生日期、身份证号、住址、联系方式、与前科及案件的关系；\n2. 权利告知：如实回答义务、申请回避、律师帮助（刑事案件）；\n3. 案件事实：按时间线问清「何时、何地、何人、何事、如何、为何」，每个情节追问细节来源；\n4. 主观明知：对行为性质、违禁品、被害人年龄等关键事实的认知；\n5. 行为后果：损害结果、金额、伤情的具体数据及来源；\n6. 证据核对：辨认物品、照片、聊天记录、监控片段；\n7. 结束：核对笔录，逐页签名捺印，注明讯问起止时间。"},
            {"行政处罚告知与听证要点", "1. 告知时机：作出处罚决定前，必须告知拟作出的处罚内容及事实、理由、依据；\n2. 告知方式：书面并送达，注明当事人陈述、申辩的权利和期限；\n3. 陈述申辩：必须充分听取，对提出的事实、理由和证据进行复核，成立的应予采纳；不得因申辩而加重处罚；\n4. 听证：符合听证条件（较大数额罚款、没收较大数额违法所得、降低资质等级、吊销许可证件、责令停产停业、限制从业等）的，告知听证权利及提出期限；\n5. 听证程序：提前通知时间地点、公开举行（涉及国家秘密、商业秘密或个人隐私除外）、笔录交当事人核对；\n6. 归档：告知书、送达回证、申辩笔录、复核意见、听证笔录一并入卷。"},
            {"监管场所谈话教育记录要点", "1. 基本情况：被监管人员姓名、编号、所在监区、入所时间、健康状况；\n2. 谈话起止时间、地点、民警姓名及记录人；\n3. 谈话事由：入所教育、违规处理、情绪波动、家庭变故、申诉控告；\n4. 主要内容：本人陈述要点、思想动态、诉求；\n5. 民警处置：告知事项、教育内容、需转办事项（医疗、心理、法律援助）；\n6. 后续：重点关注等级、下次谈话时间、通报监区及家属联系情况；\n7. 核对签名，拒绝签名注明原因。"},
            {"执法文书自查清单", "1. 文书名称、编号、文号是否与程序阶段一致；\n2. 当事人身份信息与身份证件一致，单位名称与营业执照一致；\n3. 事实叙述：时间、地点、行为、结果完整，金额与数量有据可查；\n4. 法律依据：法律名称、条款项序号准确，修订后是否仍为现行有效条文；\n5. 处罚 / 强制措施的种类和幅度在法定范围内，裁量理由已说明；\n6. 权利告知、送达回证、签收时间齐全；\n7. 期限：受理、告知、决定、送达各环节是否在法定期限内；\n8. 签名、印章、日期齐全，骑缝章、页码完整；\n9. 与案卷其他材料比对，无矛盾表述。"},
    };

    private final int tool;
    public ToolsSheet(int tool) { this.tool = tool; }

    @Override protected String title() { return new String[]{"办案期限计算", "刑期与释放日", "执法文书要点", "办案助手"}[tool]; }

    @Override protected void build(LinearLayout content) {
        switch (tool) {
            case 1: prison(content); break;
            case 2: templates(content); break;
            case 3: assistant(content); break;
            default: periods(content); break;
        }
    }

    // ---------- 通用控件 ----------
    private EditText dateField(LinearLayout content, String hint, String def) {
        EditText e = new EditText(c);
        e.setBackground(G.glass(c, 1, 18));
        e.setHint(hint); e.setHintTextColor(G.col(c, R.color.ink_3)); e.setTextColor(G.col(c, R.color.ink));
        e.setTextSize(15); e.setSingleLine(true); e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setTypeface(Th.typeface(false)); e.setText(def); e.setPadding(G.dp(c, 16), 0, G.dp(c, 16), 0);
        return e;
    }

    private TextView button(String text, Runnable onClick) {
        TextView b = G.text(c, text, 15, true, io.github.zxcv10336.zhipeiku.data.Account.contrastOn(G.col(c, R.color.accent)) < 0xFF808080 ? R.color.ink : android.R.color.white);
        b.setGravity(Gravity.CENTER); b.setBackground(G.tinted(c, R.color.accent, 18)); b.setForeground(G.ripple(c, 18));
        b.setOnClickListener(v -> onClick.run());
        return b;
    }

    private LinearLayout card() {
        LinearLayout box = G.col(c);
        G.glassView(box, 2, 20);
        G.pad(box, 16, 14, 16, 14);
        return box;
    }

    private void heading(LinearLayout content, String s, float mb) {
        TextView t = G.label(c, s);
        content.addView(t, G.lm(t, -1, -1, 0, 6, 0, mb));
    }

    private TextView note(LinearLayout box, String s) {
        TextView t = G.text(c, s, 12, false, R.color.ink_3);
        t.setLineSpacing(G.dp(c, 3), 1f);
        box.addView(t, G.lm(t, 0, -1, 0, 8, 0, 0));
        return t;
    }

    private Date parse(String s) {
        try { return DF.parse(s.trim()); } catch (Exception e) { return null; }
    }

    // ---------- 1. 办案期限 ----------
    private int periodIdx = 0;

    private void periods(LinearLayout content) {
        heading(content, "期限类型", 8);
        List<String> names = new ArrayList<>();
        for (String[] p : PERIODS) names.add(p[0]);
        content.addView(pills(c, names, 0, i -> { periodIdx = i; result.removeAllViews(); result.setVisibility(View.GONE); }));

        heading(content, "起始日期（送达 / 拘留 / 受理 / 接到文书之日）", 8);
        LinearLayout row = G.row(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        content.addView(row, G.lm(row, 0, -2, 0, 0, 0, 12));
        EditText date = dateField(content, "yyyy-MM-dd", DF.format(new Date()));
        date.setInputType(InputType.TYPE_CLASS_DATETIME | InputType.TYPE_DATETIME_VARIATION_DATE);
        row.addView(date, G.lm(date, 0, 46, 0, 0, 8, 0));
        TextView today = G.text(c, "今天", 13, true, R.color.accent);
        today.setPadding(G.dp(c, 12), G.dp(c, 10), G.dp(c, 12), G.dp(c, 10));
        today.setBackground(G.glass(c, 1, 14));
        today.setOnClickListener(v -> date.setText(DF.format(new Date())));
        row.addView(today, G.lm(today, -1, 46, 0, 0, 0, 0));

        TextView calc = button("计算到期日", null);
        content.addView(calc, G.lm(calc, 0, 48, 0, 2, 0, 12));

        result = G.col(c);
        result.setVisibility(View.GONE);
        content.addView(result, G.lm(result, 0, -2, 0, 0, 0, 0));

        TextView rule = G.text(c, RULE_NOTE, 12, false, R.color.ink_3);
        rule.setLineSpacing(G.dp(c, 3), 1f);
        content.addView(rule, G.lm(rule, 0, -1, 0, 4, 0, 0));

        calc.setOnClickListener(v -> {
            Date start = parse(date.getText().toString());
            if (start == null) { toast("请按 yyyy-MM-dd 填写起始日期"); return; }
            String[] p = PERIODS[periodIdx];
            int days = Integer.parseInt(p[1]);
            Calendar cal = Calendar.getInstance();
            cal.setTime(start);
            cal.add(Calendar.DAY_OF_MONTH, days); // 开始的日不算在内
            result.removeAllViews();
            result.setVisibility(View.VISIBLE);
            LinearLayout box = card();
            result.addView(box, G.lm(box, 0, -2, 0, 0, 0, 0));
            TextView big = G.text(c, DF.format(cal.getTime()), 28, true, R.color.accent);
            box.addView(big, G.lm(big, -1, -1, 0, 0, 0, 4));
            box.addView(G.text(c, p[0] + " · 共 " + days + " 日", 14, false, R.color.ink_2), G.lm(box, -1, -1, 0, 0, 0, 0));
            note(box, "依据：" + p[2]);
            note(box, "自 " + DF.format(start) + " 的次日起算，第 " + days + " 日 " + DF.format(cal.getTime()) + " 24 时届满。");
        });
    }

    private LinearLayout result;

    // ---------- 2. 刑期与释放日 ----------
    private int unitIdx = 0;

    private void prison(LinearLayout content) {
        heading(content, "刑期起算日（判决执行之日；执行前先行羁押的，羁押之日折抵）", 8);
        EditText start = dateField(content, "yyyy-MM-dd", DF.format(new Date()));
        start.setInputType(InputType.TYPE_CLASS_DATETIME | InputType.TYPE_DATETIME_VARIATION_DATE);
        content.addView(start, G.lm(start, 0, 46, 0, 0, 0, 12));

        heading(content, "刑期", 8);
        LinearLayout row = G.row(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        content.addView(row, G.lm(row, 0, -2, 0, 0, 0, 12));
        EditText term = dateField(content, "数值", "1");
        row.addView(term, G.lm(term, 0, 46, 0, 0, 8, 0));
        LinearLayout units = G.row(c);
        final String[] UNIT = {"年", "月", "日"};
        final TextView[] ut = new TextView[3];
        for (int i = 0; i < 3; i++) {
            final int k = i;
            TextView u = G.text(c, UNIT[i], 14, i == 0, R.color.ink);
            u.setGravity(Gravity.CENTER);
            u.setPadding(G.dp(c, 14), 0, G.dp(c, 14), 0);
            u.setBackground(G.glass(c, 1, 14));
            units.addView(u, G.lm(u, -1, 46, 0, 0, 6, 0));
            ut[i] = u;
            u.setOnClickListener(v -> {
                unitIdx = k;
                for (int j = 0; j < 3; j++) {
                    boolean on = j == unitIdx;
                    ut[j].setTextColor(on ? G.col(c, R.color.accent) : G.col(c, R.color.ink));
                    ut[j].setTypeface(Th.typeface(on));
                    ut[j].setBackground(on ? G.tinted(c, R.color.accent, 14) : G.glass(c, 1, 14));
                    ut[j].setTextColor(on ? (io.github.zxcv10336.zhipeiku.data.Account.contrastOn(G.col(c, R.color.accent)) < 0xFF808080 ? R.color.ink : android.R.color.white) : R.color.ink);
                }
            });
        }
        row.addView(units, G.lm(units, -1, -1, 0, 0, 0, 0));

        heading(content, "先行羁押天数（折抵）与减刑天数", 8);
        LinearLayout row2 = G.row(c);
        row2.setGravity(Gravity.CENTER_VERTICAL);
        content.addView(row2, G.lm(row2, 0, -2, 0, 0, 0, 12));
        EditText custody = dateField(content, "羁押天数", "0");
        EditText reduce = dateField(content, "减刑天数", "0");
        row2.addView(custody, G.lm(custody, 0, 46, 0, 0, 8, 0));
        row2.addView(reduce, G.lm(reduce, 0, 46, 0, 0, 0, 0));

        TextView calc = button("计算刑期届满日", null);
        content.addView(calc, G.lm(calc, 0, 48, 0, 2, 0, 12));
        result = G.col(c);
        result.setVisibility(View.GONE);
        content.addView(result, G.lm(result, 0, -2, 0, 0, 0, 0));
        TextView rule = G.text(c, "依据：《刑法》第44条（拘役）、第47条（有期徒刑）：羁押一日折抵刑期一日；第41条（管制）：羁押一日折抵刑期二日。减刑后的实际执行须符合第78条规定的最低执行期限。实际释放以执行机关依法核算的日期为准。", 12, false, R.color.ink_3);
        rule.setLineSpacing(G.dp(c, 3), 1f);
        content.addView(rule, G.lm(rule, 0, -1, 0, 4, 0, 0));

        calc.setOnClickListener(v -> {
            Date s = parse(start.getText().toString());
            int n, cd, rd;
            try { n = Integer.parseInt(term.getText().toString().trim()); cd = Integer.parseInt(custody.getText().toString().trim()); rd = Integer.parseInt(reduce.getText().toString().trim()); }
            catch (Exception e) { toast("请填写数字"); return; }
            if (s == null || n <= 0) { toast("请填写正确的起算日与刑期"); return; }
            Calendar cal = Calendar.getInstance();
            cal.setTime(s);
            if (unitIdx == 0) cal.add(Calendar.YEAR, n); else if (unitIdx == 1) cal.add(Calendar.MONTH, n); else cal.add(Calendar.DAY_OF_MONTH, n);
            cal.add(Calendar.DAY_OF_MONTH, -1); // 起算日计入刑期
            Date nominalEnd = cal.getTime();
            cal.add(Calendar.DAY_OF_MONTH, -(cd + rd));
            Date end = cal.getTime();
            result.removeAllViews();
            result.setVisibility(View.VISIBLE);
            LinearLayout box = card();
            result.addView(box, G.lm(box, 0, -2, 0, 0, 0, 0));
            box.addView(G.text(c, "刑期届满日（已折抵、已减刑）", 13, false, R.color.ink_2), G.lm(box, -1, -1, 0, 0, 0, 2));
            TextView big = G.text(c, DF.format(end), 28, true, R.color.accent);
            box.addView(big, G.lm(big, -1, -1, 0, 0, 0, 8));
            note(box, "刑期：" + DF.format(s) + " 至 " + DF.format(nominalEnd) + "（" + n + " " + UNIT[unitIdx] + "）");
            note(box, "先行羁押折抵 " + cd + " 日，减刑 " + rd + " 日，合计提前 " + (cd + rd) + " 日。");
        });
    }

    // ---------- 3. 文书要点 ----------
    private void templates(LinearLayout content) {
        TextView tip = G.text(c, "以下是各类执法记录与文书的要点清单，供自查与培训使用，不是法定格式；正式文书请以本机关现行格式文书为准。", 12, false, R.color.ink_3);
        tip.setLineSpacing(G.dp(c, 3), 1f);
        content.addView(tip, G.lm(tip, 0, -1, 0, 0, 0, 12));
        for (String[] t : TEMPLATES) {
            LinearLayout box = card();
            content.addView(box, G.lm(box, 0, -2, 0, 0, 0, 12));
            box.addView(G.text(c, t[0], 16, true, R.color.ink), G.lm(box, -1, -1, 0, 0, 0, 6));
            TextView body = G.text(c, t[1], 13, false, R.color.ink_2);
            body.setLineSpacing(G.dp(c, 4), 1f);
            body.setMaxLines(4);
            body.setEllipsize(TextUtils.TruncateAt.END);
            box.addView(body, G.lm(body, 0, -1, 0, 0, 0, 8));
            LinearLayout acts = G.row(c);
            box.addView(acts, G.lm(acts, 0, -2, 0, 0, 0, 0));
            final boolean[] expanded = {false};
            TextView more = G.text(c, "展开全文", 13, true, R.color.accent);
            more.setPadding(G.dp(c, 10), G.dp(c, 8), G.dp(c, 10), G.dp(c, 8));
            acts.addView(more, G.lm(more, -1, -1, 0, 0, 8, 0));
            more.setOnClickListener(v -> {
                expanded[0] = !expanded[0];
                body.setMaxLines(expanded[0] ? Integer.MAX_VALUE : 4);
                more.setText(expanded[0] ? "收起" : "展开全文");
            });
            TextView copy = G.text(c, "复制", 13, true, R.color.ink_2);
            copy.setPadding(G.dp(c, 10), G.dp(c, 8), G.dp(c, 10), G.dp(c, 8));
            acts.addView(copy, G.lm(copy, -1, -1, 0, 0, 0, 0));
            copy.setOnClickListener(v -> {
                android.content.ClipboardManager cm = (android.content.ClipboardManager) c.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(android.content.ClipData.newPlainText(t[0], t[1]));
                toast("已复制「" + t[0] + "」");
            });
        }
    }

    // ---------- 4. 办案助手 ----------
    private int kindIdx = 0;

    private void assistant(LinearLayout content) {
        TextView tip = G.text(c, "输入案情要点，助手会从全库条文中找出可能涉及的条款；配置了大模型接口时，还会给出办案程序、法定期限、证据清单与风险提示。结果仅供参考，不替代法制审核。", 12, false, R.color.ink_3);
        tip.setLineSpacing(G.dp(c, 3), 1f);
        content.addView(tip, G.lm(tip, 0, -1, 0, 0, 0, 10));
        List<String> kinds = Arrays.asList("刑事案件", "治安案件", "监管场所");
        content.addView(pills(c, kinds, 0, i -> kindIdx = i));

        EditText input = new EditText(c);
        input.setBackground(G.glass(c, 2, 20));
        input.setHint("例如：某人在高铁站拒不配合安检并推搡工作人员，致其轻微伤，现场有监控与两名证人…");
        input.setHintTextColor(G.col(c, R.color.ink_3)); input.setTextColor(G.col(c, R.color.ink));
        input.setTextSize(15); input.setGravity(Gravity.TOP); input.setMinLines(4); input.setTypeface(Th.typeface(false));
        input.setPadding(G.dp(c, 16), G.dp(c, 12), G.dp(c, 16), G.dp(c, 12));
        content.addView(input, G.lm(input, 0, -2, 0, 12, 0, 12));

        TextView go = button("开始分析", null);
        content.addView(go, G.lm(go, 0, 48, 0, 0, 0, 12));
        status = G.text(c, LLMClient.get(c).enabled() ? "已启用大模型分析" : "未配置大模型，将只做全库条文检索（可在「我的 → 大模型接口」配置）", 12, false, R.color.ink_2);
        content.addView(status, G.lm(status, 0, -1, 0, 0, 0, 8));
        result = G.col(c);
        result.setVisibility(View.GONE);
        content.addView(result, G.lm(result, 0, -2, 0, 0, 0, 0));

        go.setOnClickListener(v -> {
            String text = input.getText().toString().trim();
            if (text.length() < 6) { toast("把案情说得更具体一些（时间、地点、行为、后果）"); return; }
            go.setEnabled(false); go.setAlpha(0.6f);
            status.setText("正在检索全库条文…");
            result.removeAllViews(); result.setVisibility(View.VISIBLE);
            new Thread(() -> {
                JSONArray r = LawLibrary.get(c).retrieve(text, 12);
                if (c == null) return;
                requireActivity().runOnUiThread(() -> renderArticles(r, kinds.get(kindIdx)));
                if (!LLMClient.get(c).enabled()) { requireActivity().runOnUiThread(() -> { status.setText("已列出相关条文"); go.setEnabled(true); go.setAlpha(1f); }); return; }
                requireActivity().runOnUiThread(() -> status.setText("条文检索完成，正在结合大模型分析…"));
                StringBuilder ctx = new StringBuilder();
                for (int i = 0; i < r.length(); i++) {
                    JSONObject a = r.optJSONObject(i);
                    if (a != null) ctx.append("《").append(a.optString("lawName")).append("》").append(a.optString("text")).append('\n');
                }
                String sys = "你是中国大陆执法办案助手，面向基层民警与监管场所民警。请根据案情和下列条文，用简体中文分点回答：1) 可能涉嫌的罪名或违法行为及对应的法律条款（只引用下列条文或你确信的现行条文，不确定的注明「需核对」）；2) 本案应遵循的办案程序与强制措施要点；3) 各环节法定期限；4) 应固定的证据清单；5) 容易出错的程序风险提示。案情类型：" + kinds.get(kindIdx) + "。条文：\n" + ctx;
                LLMClient.get(c).ask(sys, "案情：" + text, (res, err) -> {
                    if (c == null) return;
                    requireActivity().runOnUiThread(() -> {
                        go.setEnabled(true); go.setAlpha(1f);
                        if (err != null) { status.setText("大模型调用失败：" + err.getMessage() + "（已保留条文检索结果）"); return; }
                        status.setText("大模型分析完成 · 仅供参考，不替代法制审核");
                        LinearLayout box = card();
                        box.addView(G.text(c, "综合分析", 16, true, R.color.ink), G.lm(box, -1, -1, 0, 0, 0, 8));
                        TextView t = G.text(c, res.optString("text"), 14, false, R.color.ink_2);
                        t.setLineSpacing(G.dp(c, 4), 1f);
                        t.setTextIsSelectable(true);
                        box.addView(t, G.lm(t, 0, -1, 0, 0, 0, 0));
                        result.addView(box, 0, G.lm(box, 0, -2, 0, 0, 0, 12));
                    });
                });
            }, "case-ai").start();
        });
    }

    private TextView status;

    private void renderArticles(JSONArray r, String kind) {
        LinearLayout box = card();
        box.addView(G.text(c, "相关条文（" + kind + "）", 16, true, R.color.ink), G.lm(box, -1, -1, 0, 0, 0, 6));
        int n = 0;
        for (int i = 0; i < r.length() && n < 8; i++) {
            JSONObject a = r.optJSONObject(i);
            if (a == null) continue;
            TextView t = G.text(c, "《" + a.optString("lawName") + "》 " + a.optString("text"), 13, false, R.color.ink_2);
            t.setLineSpacing(G.dp(c, 3), 1f);
            t.setTextIsSelectable(true);
            box.addView(t, G.lm(t, 0, -1, 0, 0, 0, 8));
            n++;
        }
        if (n == 0) box.addView(G.text(c, "没有检索到直接相关的条文，试试补充行为、对象、后果等关键词。", 13, false, R.color.ink_3));
        result.addView(box);
    }
}
