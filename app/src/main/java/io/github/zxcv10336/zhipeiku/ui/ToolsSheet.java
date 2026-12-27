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
            {"【刑罚执行】对罪犯禁闭的最长期限", "15", "《监狱法》第58条：对罪犯处以禁闭的期限为7天以上15天以下（此处按最长15日计）。"},
            {"【刑罚执行】对罪犯禁闭的最短期限", "7", "《监狱法》第58条：对罪犯处以禁闭的期限为7天以上15天以下（此处按最短7日计）。"},
            {"【劳动生产】罪犯工伤认定申请（参照）", "30", "《监狱法》第73条：罪犯在劳动中致伤、致残或者死亡的，由监狱参照国家劳动保险的有关规定处理；《工伤保险条例》第17条：用人单位应当自事故伤害发生之日起30日内提出工伤认定申请（参照适用）。"},
            {"【监管】判决生效后交付执行的法律文书送达", "10", "《刑事诉讼法》第264条：罪犯被交付执行刑罚的时候，应当由交付执行的人民法院在判决生效后十日内将有关的法律文书送达公安机关、监狱或者其他执行机关。"},
            {"【监管】收监后向罪犯家属发出通知书", "5", "《监狱法》第20条：罪犯入监后，监狱应当通知罪犯家属。通知书应当自收监之日起五日内发出。"},
            {"【监管】法院对减刑、假释建议的审核裁定", "30", "《刑事诉讼法》第273条：人民法院应当自收到减刑建议书之日起一个月内予以审核裁定（按30日计）；案情复杂或者情况特殊的，可以延长一个月。"},
            {"【监管】减刑、假释审核裁定延长", "60", "《刑事诉讼法》第273条：案情复杂或者情况特殊的，可以延长一个月（1个月 + 延长1个月，合计按60日计）。"},
            {"【监管】死刑缓期执行期间", "730", "《刑法》第50条：判处死刑缓期执行的，死刑缓期执行期间为二年（按730日计），自判决确定之日起计算。"},
            {"【监管】无期徒刑的假释考验期", "3650", "《刑法》第83条：无期徒刑的假释考验期限为十年（按3650日计），从假释之日起计算。"},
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
            {"减刑、假释提请材料自查要点", "1. 罪犯基本信息：姓名、编号、原判罪名、原判刑期、刑期起止、羁押折抵；\n2. 执行情况：已执行时间、剩余刑期，是否达到法定最低实际执行期限（《刑法》第78条、第81条）；\n3. 悔改表现：认罪悔罪、遵守监规、接受教育改造、参加劳动与学习的计分考核记录；\n4. 奖惩记录：表扬、记功、处罚及其与提请幅度的对应关系；\n5. 假释的另需评估：再犯罪危险、社区矫正机构意见、罪犯居住地与家庭帮教条件；\n6. 不得假释情形排查：累犯，因故意杀人、强奸、抢劫、绑架、放火、爆炸、投放危险物质或有组织暴力性犯罪被判十年以上有期徒刑、无期徒刑的；\n7. 提请程序：监区集体评议、监狱审核、公示、检察机关意见、提请文书与卷宗目录；\n8. 幅度核对：减刑后实际执行刑期不得少于法定下限，减刑间隔期符合规定。"},
            {"狱内突发事件处置记录要点", "1. 发生时间、地点（监区、楼层、监控编号）、发现人与报告时间；\n2. 当事人：罪犯编号、涉事人数、伤情与医疗处置记录；\n3. 起因与经过：按时间线客观记录，注明监控画面与证人；\n4. 处置措施：口头制止、使用约束带 / 警械的依据与经过（《人民警察使用警械和武器条例》《监狱法》第45条），使用后通知家属与检察监督的情况；\n5. 隔离、禁闭等措施的审批人与期限；\n6. 证据固定：监控导出、伤情照片、证人笔录、物证扣押清单；\n7. 报告与通报：上报监狱值班领导、驻监检察室、上级机关的时间与方式；\n8. 后续处理：立案 / 处罚决定、心理干预、家属告知、整改措施。"},
            {"现场执法记录要点", "1. 时间、地点、天气、在场人员及身份核验情况；\n2. 事由：接警 / 巡查发现 / 群众举报，接报编号；\n3. 现场情况：人员、物品、痕迹的位置与状态的客观描述，避免评价性用语；\n4. 执法措施：口头警告、传唤、强制措施、扣押等，注明法律依据、实施时间与执行人；\n5. 告知情况：权利义务告知、通知家属、翻译或未成年人特殊程序；\n6. 证据：现场照片、录像、证人联系方式、扣押清单编号；\n7. 现场人员对记录的意见与签名，拒绝签名的原因；\n8. 执法记录仪编号与资料归档位置。"},
            {"询问 / 讯问提纲要点", "1. 身份核实：姓名、出生日期、身份证号、住址、联系方式、与前科及案件的关系；\n2. 权利告知：如实回答义务、申请回避、律师帮助（刑事案件）；\n3. 案件事实：按时间线问清「何时、何地、何人、何事、如何、为何」，每个情节追问细节来源；\n4. 主观明知：对行为性质、违禁品、被害人年龄等关键事实的认知；\n5. 行为后果：损害结果、金额、伤情的具体数据及来源；\n6. 证据核对：辨认物品、照片、聊天记录、监控片段；\n7. 结束：核对笔录，逐页签名捺印，注明讯问起止时间。"},
            {"行政处罚告知与听证要点", "1. 告知时机：作出处罚决定前，必须告知拟作出的处罚内容及事实、理由、依据；\n2. 告知方式：书面并送达，注明当事人陈述、申辩的权利和期限；\n3. 陈述申辩：必须充分听取，对提出的事实、理由和证据进行复核，成立的应予采纳；不得因申辩而加重处罚；\n4. 听证：符合听证条件（较大数额罚款、没收较大数额违法所得、降低资质等级、吊销许可证件、责令停产停业、限制从业等）的，告知听证权利及提出期限；\n5. 听证程序：提前通知时间地点、公开举行（涉及国家秘密、商业秘密或个人隐私除外）、笔录交当事人核对；\n6. 归档：告知书、送达回证、申辩笔录、复核意见、听证笔录一并入卷。"},
            {"监管场所谈话教育记录要点", "1. 基本情况：被监管人员姓名、编号、所在监区、入所时间、健康状况；\n2. 谈话起止时间、地点、民警姓名及记录人；\n3. 谈话事由：入所教育、违规处理、情绪波动、家庭变故、申诉控告；\n4. 主要内容：本人陈述要点、思想动态、诉求；\n5. 民警处置：告知事项、教育内容、需转办事项（医疗、心理、法律援助）；\n6. 后续：重点关注等级、下次谈话时间、通报监区及家属联系情况；\n7. 核对签名，拒绝签名注明原因。"},
            {"执法文书自查清单", "1. 文书名称、编号、文号是否与程序阶段一致；\n2. 当事人身份信息与身份证件一致，单位名称与营业执照一致；\n3. 事实叙述：时间、地点、行为、结果完整，金额与数量有据可查；\n4. 法律依据：法律名称、条款项序号准确，修订后是否仍为现行有效条文；\n5. 处罚 / 强制措施的种类和幅度在法定范围内，裁量理由已说明；\n6. 权利告知、送达回证、签收时间齐全；\n7. 期限：受理、告知、决定、送达各环节是否在法定期限内；\n8. 签名、印章、日期齐全，骑缝章、页码完整；\n9. 与案卷其他材料比对，无矛盾表述。"},
    };

    private final int tool;
    public ToolsSheet(int tool) { this.tool = Math.max(0, Math.min(8, tool)); }

    @Override protected String title() { return new String[]{"办案期限计算", "刑期与释放日", "执法文书要点", "办案助手", "减刑假释校验", "罪名与红线速查", "监狱工作要点", "数罪并罚计算", "现场急救"}[tool]; }

    @Override protected void build(LinearLayout content) {
        switch (tool) {
            case 1: prison(content); break;
            case 2: templates(content, null); break;
            case 3: assistant(content); break;
            case 4: parole(content); break;
            case 5: crimes(content); break;
            case 6: prisonGuides(content); break;
            case 7: multiSentence(content); break;
            case 8: firstAid(content); break;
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

    private static final String[][] MORE_TEMPLATES = {
            {"罪犯会见、通信办理要点", "监管", "1. 通信：《监狱法》第47条，罪犯在服刑期间可以与他人通信，来往信件应当经过监狱检查；发现有碍罪犯改造内容的信件可以扣留，罪犯写给监狱的上级机关和司法机关的信件不受检查；\n2. 会见：第48条，罪犯在监狱服刑期间，按照规定可以会见亲属、监护人；核实会见人身份与关系证明，登记备案；\n3. 物品钱款：第49条，罪犯收受物品和钱款应当经监狱批准、检查，按规定登记入账；\n4. 特殊情形：禁闭、严管、病号、涉外及涉恐罪犯的会见通信按专项规定审批；\n5. 记录：会见登记、信件检查记录、扣留审批手续归档。"},
            {"刑满释放办理要点", "监管", "1. 按期释放：《监狱法》第35条，罪犯服刑期满，监狱应当按期释放并发给释放证明书；\n2. 核对：刑期起止、羁押折抵、减刑裁定是否已全部落实，释放日期由两名以上民警复核；\n3. 文书：释放证明书、判决书与减刑裁定书复印件、户籍迁移与身份办理指引；\n4. 衔接：第36条，释放后由公安机关凭释放证明书办理户籍登记；第37条，对丧失劳动能力又无法定赡养、扶养人和基本生活来源的，由当地人民政府予以救济；第38条，刑释人员依法享有与其他公民平等的权利；\n5. 交接：路费、途中安全、重点人员与家属、司法所的衔接与帮教告知；\n6. 归档：释放审批表、释放证明书存根、交接记录。"},
            {"值班交接班记录要点", "监管", "1. 交接时间、交班与接班民警姓名、警号；\n2. 在押人数：实有、出监（就医、提审、探亲）、入监、隔离、禁闭人数逐项核对；\n3. 重点人员：病号、情绪异常、涉诉涉访、独居、新入监罪犯的情况与关注要求；\n4. 当日事件：违规、处罚、伤情、设备故障、待办事项及已完成进度；\n5. 钥匙、警械、器械、对讲机、监控设备的数量与状态核对签字；\n6. 未办结事项：责任人与时限，接班民警确认签字。"},
            {"狱内又犯罪案件移送要点", "监管", "1. 管辖：《监狱法》第60条，对罪犯在监狱内犯罪的案件由监狱进行侦查；\n2. 现场保护与证据固定：监控导出、伤情鉴定、物证扣押、证人笔录，案发后立即进行；\n3. 强制措施：隔离、禁闭的审批与期限，符合条件时依法办理；\n4. 侦查终结：《刑事诉讼法》相关程序，写出起诉意见书，连同案卷材料、证据一并移送人民检察院；\n5. 从重情节：《监狱法》第59条，罪犯在服刑期间故意犯罪的，依法从重处罚；\n6. 通报：驻监检察室、上级监狱管理机关，按规定的时限与方式报告。"},
    };

    private static final String[][] CRIMES = {
            {"罪犯在狱内可能触犯", "破坏监管秩序罪", "第315条", "依法被关押的罪犯殴打监管人员、组织其他被监管人破坏监管秩序、聚众闹事扰乱正常监管秩序，或殴打、体罚、指使他人殴打体罚其他被监管人，情节严重的，处三年以下有期徒刑。"},
            {"罪犯在狱内可能触犯", "脱逃罪", "第316条第1款", "依法被关押的罪犯、被告人、犯罪嫌疑人脱逃的，处五年以下有期徒刑或者拘役。"},
            {"罪犯在狱内可能触犯", "组织越狱罪 · 暴动越狱罪 · 聚众持械劫狱罪", "第317条", "组织越狱的首要分子和积极参加的，处五年以上有期徒刑，其他参加的处五年以下有期徒刑或者拘役；暴动越狱或者聚众持械劫狱的首要分子和积极参加的，处十年以上有期徒刑或者无期徒刑，情节特别严重的处死刑。"},
            {"罪犯在狱内可能触犯", "故意伤害罪 · 故意杀人罪", "第234条", "狱内发生的伤害、杀害其他罪犯或民警的案件，依照刑法分则相应条文定罪处罚，并与破坏监管秩序罪等从一重处断。"},
            {"民警自身红线", "虐待被监管人罪", "第248条", "监管人员对被监管人进行殴打或者体罚虐待，情节严重的，处三年以下有期徒刑或者拘役；情节特别严重的，处三年以上十年以下有期徒刑。致人伤残、死亡的，依照故意伤害罪、故意杀人罪定罪从重处罚。指使被监管人殴打、体罚虐待其他被监管人的，同样处罚。"},
            {"民警自身红线", "私放在押人员罪 · 失职致使在押人员脱逃罪", "第400条", "司法工作人员私放在押的犯罪嫌疑人、被告人或者罪犯的，处五年以下有期徒刑或者拘役，情节严重的处五年以上十年以下有期徒刑；由于严重不负责任，致使在押人员脱逃，造成严重后果的，处三年以下有期徒刑或者拘役，造成特别严重后果的，处三年以上十年以下有期徒刑。"},
            {"民警自身红线", "徇私舞弊减刑、假释、暂予监外执行罪", "第401条", "司法工作人员徇私舞弊，对不符合减刑、假释、暂予监外执行条件的罪犯予以减刑、假释或者暂予监外执行的，处三年以下有期徒刑或者拘役；情节严重的，处三年以上七年以下有期徒刑。"},
            {"民警自身红线", "滥用职权罪 · 玩忽职守罪", "第397条", "国家机关工作人员滥用职权或者玩忽职守，致使公共财产、国家和人民利益遭受重大损失的，处三年以下有期徒刑或者拘役；情节特别严重的，处三年以上七年以下有期徒刑。徇私舞弊犯前款罪的，从重处罚。"},
    };

    /** 打开刑法并定位到指定条文。 */
    private void openCriminalLaw(String article) {
        JSONObject law = null;
        for (JSONObject o : LawLibrary.get(c).catalog()) {
            if ("刑法".equals(o.optString("name")) && ("法律".equals(o.optString("level")) || law == null)) { law = o; }
        }
        if (law == null) { toast("法规库里没有找到刑法"); return; }
        android.content.Intent i = new android.content.Intent(c, LawReaderActivity.class);
        i.putExtra("lawId", law.optString("id"));
        i.putExtra("find", article);
        startActivity(i);
    }

    private void crimes(LinearLayout content) {
        TextView tip = G.text(c, "以下为条文要点的摘要，便于快速判断性质；点「查看条文」会打开《刑法》原文并定位到对应条款，引用时以原文为准。", 12, false, R.color.ink_3);
        tip.setLineSpacing(G.dp(c, 3), 1f);
        content.addView(tip, G.lm(tip, 0, -1, 0, 0, 0, 10));
        String group = "";
        for (String[] cr : CRIMES) {
            if (!group.equals(cr[0])) {
                group = cr[0];
                heading(content, group, 8);
            }
            LinearLayout box = card();
            content.addView(box, G.lm(box, 0, -2, 0, 0, 0, 12));
            LinearLayout head = G.row(c);
            head.setGravity(Gravity.CENTER_VERTICAL);
            box.addView(head, G.lm(head, 0, -2, 0, 0, 0, 6));
            TextView name = G.text(c, cr[1], 16, true, R.color.ink);
            head.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView art = G.text(c, "刑法 " + cr[2], 12, true, R.color.accent);
            head.addView(art, G.lm(art, -1, -2, 8, 0, 0, 0));
            TextView body = G.text(c, cr[3], 13, false, R.color.ink_2);
            body.setLineSpacing(G.dp(c, 4), 1f);
            body.setTextIsSelectable(true);
            box.addView(body, G.lm(body, 0, -1, 0, 0, 0, 8));
            TextView open = G.text(c, "查看条文", 13, true, R.color.accent);
            open.setPadding(G.dp(c, 10), G.dp(c, 8), G.dp(c, 10), G.dp(c, 8));
            open.setBackground(G.glass(c, 1, 14));
            final String a = cr[2].contains("第") ? cr[2].substring(0, cr[2].indexOf("条") + 1) : cr[2];
            open.setOnClickListener(v -> openCriminalLaw(a));
            box.addView(open, G.lm(open, -2, -2, 0, 0, 0, 0));
        }
    }

    private static final String[][] GUIDE_TEMPLATES = {
            {"收监审查与不予收监处理要点", "刑罚执行", "1. 文书核对：判决书、裁定书、执行通知书、起诉书副本、结案登记表等是否齐全，刑期起止与羁押折抵是否明确；\n2. 身体检查：《监狱法》第17条，收监时应当对罪犯进行身体检查；\n3. 不予收监：《监狱法》第17条，经检查有严重疾病需要保外就医的、怀孕或者正在哺乳自己婴儿的妇女，可以暂不收监，由交付执行的人民法院决定暂予监外执行；\n4. 罪犯生活不能自理、适用暂予监外执行不致危害社会的，按规定程序办理；\n5. 人身与物品检查、个人财产登记、照相与信息录入；\n6. 通知家属：《监狱法》第20条，自收监之日起五日内发出通知书；\n7. 档案：收监登记表、体检表、物品清单、暂不收监文书归档。"},
            {"暂予监外执行提请与收监要点", "刑罚执行", "1. 条件：《刑事诉讼法》第265条，患有严重疾病需要保外就医、怀孕或者正在哺乳自己婴儿的妇女、生活不能自理且适用暂予监外执行不致危害社会；对适用保外就医可能有社会危险性的罪犯，或者自伤自残的罪犯，不得保外就医；\n2. 程序：在监狱服刑期间由监狱审查同意后提请省级监狱管理机关批准，并抄送人民检察院；\n3. 保证人：需要保证人的，核实保证人条件与保证书；\n4. 收监情形：《刑事诉讼法》第268条，不符合条件、严重违反规定、暂予监外执行情形消失而刑期未满的，及时收监；\n5. 期限与矫正：暂予监外执行期间计入刑期，由社区矫正机构负责矫正；\n6. 检察监督：批准决定、收监决定均需通报检察机关。"},
            {"罪犯申诉、控告、检举处理要点", "刑罚执行", "1. 《监狱法》第24条：对罪犯提出的申诉、控告、检举材料，监狱应当及时转递，不得扣押；\n2. 登记：收到时间、材料形式、去向、转递时间与经办人；\n3. 罪犯写给监狱上级机关或司法机关的信件不受检查（《监狱法》第47条）；\n4. 配合处理：人民检察院、人民法院处理罪犯申诉、控告时，监狱应当配合提供材料；\n5. 罪犯的检举涉及狱内案件线索的，按狱内侦查程序登记初查；\n6. 不得因罪犯申诉、控告而对其处罚，防止打击报复。"},
            {"入监教育与评估要点", "教育改造", "1. 基本信息与犯罪史、身体状况、心理测评、文化程度与职业技能摸底；\n2. 入监教育内容：监规纪律、权利义务、认罪悔罪、服刑指导与改造规划；\n3. 评估：危险程度、心理状况、改造难度，确定分管分押与重点关注等级；\n4. 个别谈话：建立首份个别教育档案，明确包教民警；\n5. 衔接：与送押单位、家属、原判法院核对材料，办理接见告知；\n6. 归档：入监教育考核结果、评估表、心理测报告入卷。"},
            {"个别教育与心理危机干预记录要点", "教育改造", "1. 谈话起止时间、地点、包教民警与记录人；\n2. 触发事由：违规、情绪异常、家庭变故、涉诉涉访、人际冲突；\n3. 罪犯陈述要点与情绪、睡眠、饮食等状态观察；\n4. 危机信号：自伤自残倾向、绝望言语、拒绝进食等，立即上报并采取监护措施；\n5. 处置：心理疏导、转介心理矫治部门、医疗会诊、调整劳动岗位；\n6. 后续：重点关注等级、下次谈话时间、通报监区与家属联系情况。"},
            {"出监教育与释放衔接评估要点", "教育改造", "1. 出监教育内容：政策前途教育、就业指导、社会适应、心理健康教育；\n2. 改造质量评估：服刑表现、计分考核、奖惩记录、职业技能证书；\n3. 危险性与再犯风险评估，重点人员列为重点帮教对象；\n4. 衔接：向罪犯居住地司法所、公安机关书面告知，落实帮教与安置帮教衔接；\n5. 文书：刑满释放证明、评估意见、职业技能证明材料；\n6. 回访与统计：出监评估结果归档，按规定报送上级机关。"},
            {"教育改造工作台账清单", "教育改造", "1. 年度、季度教育改造计划与总结；\n2. 入监教育、出监教育名册与考核记录；\n3. 思想、文化、职业技术教育的课程表、教案、考勤与成绩；\n4. 个别教育谈话记录与包教民警分工表；\n5. 心理测评、心理咨询与危机干预记录；\n6. 监区文化活动、亲情帮教、社会帮教记录；\n7. 教育经费、设施设备与教材台账。"},
            {"狱内案件线索登记与初查要点", "狱内侦查", "1. 线索来源：罪犯检举、民警发现、监控巡查、信访件、检察机关移送；\n2. 登记：时间、地点、人员、线索内容、可靠性初判、登记人；\n3. 初查：不暴露意图的前提下核实线索，调取监控、核对人员位置；\n4. 立案：达到立案条件的按《刑事诉讼法》规定立案侦查，制作立案文书；\n5. 线索处置：不予立案的说明理由并留档；涉及民警违纪的移交纪检监察；\n6. 保密：知悉范围最小化，防止串供、毁证、打击报复。"},
            {"狱内案件证据固定清单", "狱内侦查", "1. 现场：照片、录像、绘图、勘验笔录；\n2. 物证：作案工具、血迹、衣物等提取、封装、扣押清单与保管链；\n3. 电子证据：监控录像导出并记录导出人、时间、设备编号；\n4. 言词证据：被害人陈述、证人证言、犯罪嫌疑人讯问笔录，注明起止时间；\n5. 鉴定：伤情鉴定、精神病鉴定、DNA 等送检记录；\n6. 辨认笔录、侦查实验等；\n7. 全部材料按诉讼卷宗目录归档，随案移送。"},
            {"劳动现场安全管理要点", "劳动生产", "1. 岗前教育：安全操作规程、危险源告知、防护用品佩戴；\n2. 工具管理：进出清点、编号登记、领用签字，锐器与易燃易爆物品专人保管；\n3. 现场巡查：民警带队、定岗定位、禁止串岗，监控无死角；\n4. 特种作业：持证上岗、设备定期检验，罪犯不得从事规定的禁忌作业；\n5. 劳动时间：《监狱法》第71条，参照国家有关劳动工时的规定执行，保障休息日；\n6. 收工：清点人数与工具，工完场净，水电气关闭检查签字。"},
            {"罪犯工伤处置记录要点", "劳动生产", "1. 现场救护与送医时间、医疗机构诊断结论；\n2. 事故报告：按规定时限上报监狱安全生产管理部门与上级机关；\n3. 证据固定：现场照片、设备状态、证人证言、监控录像；\n4. 认定与处理：《监狱法》第73条参照国家劳动保险规定处理，参照《工伤保险条例》规定的期限提出认定申请；\n5. 家属告知与会见安排；\n6. 整改：事故原因分析、责任认定、整改措施与复查记录。"},
            {"劳动报酬与劳动保护要点", "劳动生产", "1. 《监狱法》第72条：对参加劳动的罪犯，应当按照有关规定给予报酬并执行国家有关劳动保护的规定；\n2. 报酬核算：劳动定额、计分考核、发放标准与公示，发放记录由罪犯签字确认；\n3. 劳动保护：防护用品、职业健康检查、有害岗位轮换；\n4. 禁止事项：不得安排超时劳动、不得使用罪犯从事禁忌作业；\n5. 台账：报酬发放表、劳保用品领用表、职业健康档案。"},
    };

    private void prisonGuides(LinearLayout content) {
        TextView tip = G.text(c, "按监狱工作的四个板块整理的要点清单：刑罚执行、教育改造、狱内侦查、劳动生产，加上日常管理。供自查与培训使用，不是法定格式。", 12, false, R.color.ink_3);
        tip.setLineSpacing(G.dp(c, 3), 1f);
        content.addView(tip, G.lm(tip, 0, -1, 0, 0, 0, 10));
        final String[] TAGS = {"全部", "刑罚执行", "教育改造", "狱内侦查", "劳动生产", "日常管理"};
        List<String[]> all = new ArrayList<>(Arrays.asList(GUIDE_TEMPLATES));
        for (String[] t : MORE_TEMPLATES) all.add(t);
        final LinearLayout[] holder = new LinearLayout[1];
        holder[0] = G.col(c);
        final int[] sel = {0};
        java.util.function.Consumer<Integer> draw = idx -> {
            holder[0].removeAllViews();
            String tag = idx == 0 ? null : TAGS[idx];
            for (String[] t : all) {
                String tg = t.length > 2 ? t[2] : "日常管理";
                if (tag != null && !tag.equals(tg)) continue;
                addTemplateCard(holder[0], t);
            }
        };
        content.addView(pills(c, Arrays.asList(TAGS), 0, i -> { sel[0] = i; draw.accept(i); }), G.lm(content, 0, -2, 0, 0, 0, 12));
        content.addView(holder[0], G.lm(holder[0], 0, -2, 0, 0, 0, 0));
        draw.accept(0);
    }

    private void addTemplateCard(LinearLayout content, String[] t) {
        LinearLayout box = card();
        content.addView(box, G.lm(box, 0, -2, 0, 0, 0, 12));
        if (t.length > 2) {
            TextView tg = G.text(c, t[2], 11, true, R.color.accent);
            box.addView(tg, G.lm(tg, -1, -1, 0, 0, 0, 4));
        }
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
        more.setOnClickListener(v -> { expanded[0] = !expanded[0]; body.setMaxLines(expanded[0] ? Integer.MAX_VALUE : 4); more.setText(expanded[0] ? "收起" : "展开全文"); });
        TextView copy = G.text(c, "复制", 13, true, R.color.ink_2);
        copy.setPadding(G.dp(c, 10), G.dp(c, 8), G.dp(c, 10), G.dp(c, 8));
        acts.addView(copy, G.lm(copy, -1, -1, 0, 0, 0, 0));
        copy.setOnClickListener(v -> {
            android.content.ClipboardManager cm = (android.content.ClipboardManager) c.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText(t[0], t[1]));
            toast("已复制「" + t[0] + "」");
        });
    }

    // ---------- 9. 现场急救 ----------
    private String aidGroup = "";
    private String aidQuery = "";

    private void firstAid(LinearLayout content) {
        TextView tip = G.text(c, "现场第一时间的处置常识：先看判断依据，再按步骤做，最后核对「不能做」和送医红线。急救是争取时间，不是替代医疗；做了处置同样要报告并送医。", 12, false, R.color.ink_3);
        tip.setLineSpacing(G.dp(c, 3), 1f);
        content.addView(tip, G.lm(tip, 0, -1, 0, 0, 0, 10));

        EditText search = searchBox("搜索：出血、骨折、窒息、烧伤、中暑…");
        content.addView(search, G.lm(search, 0, 46, 0, 0, 0, 10));

        final String[] groups = io.github.zxcv10336.zhipeiku.data.FirstAid.groups();
        List<String> names = new ArrayList<>();
        names.add("全部");
        names.addAll(Arrays.asList(groups));
        content.addView(pills(c, names, 0, i -> { aidGroup = i == 0 ? "" : names.get(i); if (aidRedraw != null) aidRedraw.run(); }), G.lm(content, 0, -2, 0, 0, 0, 12));

        final LinearLayout holder = G.col(c);
        content.addView(holder, G.lm(holder, 0, -2, 0, 0, 0, 20));

        final Runnable[] draw = new Runnable[1];
        draw[0] = () -> {
            holder.removeAllViews();
            List<String[]> list = io.github.zxcv10336.zhipeiku.data.FirstAid.search(aidQuery, aidGroup);
            if (list.isEmpty()) {
                TextView e = G.text(c, "没有匹配的条目，换个词试试", 14, false, R.color.ink_2);
                G.pad(e, 4, 16, 4, 16);
                holder.addView(e);
                return;
            }
            for (String[] it : list) aidCard(holder, it);
        };
        this.aidRedraw = draw[0];
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int cc) {}
            @Override public void afterTextChanged(android.text.Editable s) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int cc) { aidQuery = s.toString().trim(); draw[0].run(); }
        });
        draw[0].run();
    }

    private Runnable aidRedraw;

    private void aidCard(LinearLayout content, String[] it) {
        LinearLayout box = card();
        content.addView(box, G.lm(box, 0, -2, 0, 0, 0, 12));
        TextView tg = G.text(c, it[1], 11, true, R.color.accent);
        box.addView(tg, G.lm(tg, -1, -1, 0, 0, 0, 4));
        box.addView(G.text(c, it[0], 16, true, R.color.ink), G.lm(box, -1, -1, 0, 0, 0, 6));

        TextView judge = G.text(c, "判断：" + it[2], 13, false, R.color.ink_2);
        judge.setLineSpacing(G.dp(c, 4), 1f);
        box.addView(judge, G.lm(judge, 0, -1, 0, 0, 0, 8));

        LinearLayout detail = G.col(c);
        box.addView(detail, G.lm(detail, 0, -2, 0, 0, 0, 8));
        TextView stepT = G.text(c, "立即这样做", 12, true, R.color.ink_3);
        detail.addView(stepT, G.lm(stepT, -1, -1, 0, 0, 0, 4));
        TextView steps = G.text(c, it[3], 14, false, R.color.ink);
        steps.setLineSpacing(G.dp(c, 5), 1f);
        detail.addView(steps, G.lm(steps, 0, -1, 0, 0, 0, 10));

        LinearLayout noBox = G.col(c);
        G.glassView(noBox, 1, 16);
        G.pad(noBox, 12, 10, 12, 10);
        detail.addView(noBox, G.lm(noBox, 0, -1, 0, 0, 0, 10));
        noBox.addView(G.text(c, "绝对不能做", 12, true, R.color.danger), G.lm(noBox, -1, -1, 0, 0, 0, 4));
        TextView no = G.text(c, it[4], 13, false, R.color.ink_2);
        no.setLineSpacing(G.dp(c, 4), 1f);
        noBox.addView(no);

        LinearLayout goBox = G.row(c);
        G.pad(goBox, 0, 2, 0, 0);
        goBox.addView(G.text(c, "送医红线", 12, true, R.color.warn), G.lm(goBox, -2, -2, 0, 0, 8, 0));
        TextView go = G.text(c, it[5], 13, false, R.color.ink_2);
        go.setLineSpacing(G.dp(c, 4), 1f);
        goBox.addView(go, new LinearLayout.LayoutParams(0, -2, 1f));
        detail.addView(goBox);
        detail.setVisibility(View.GONE);

        LinearLayout acts = G.row(c);
        box.addView(acts, G.lm(acts, 0, -2, 0, 0, 0, 0));
        TextView more = G.text(c, "展开步骤", 13, true, R.color.accent);
        more.setPadding(G.dp(c, 10), G.dp(c, 8), G.dp(c, 10), G.dp(c, 8));
        acts.addView(more, G.lm(more, -1, -1, 0, 0, 8, 0));
        final boolean[] ex = {false};
        more.setOnClickListener(v -> {
            ex[0] = !ex[0];
            detail.setVisibility(ex[0] ? View.VISIBLE : View.GONE);
            more.setText(ex[0] ? "收起" : "展开步骤");
        });
        TextView copy = G.text(c, "复制", 13, true, R.color.ink_2);
        copy.setPadding(G.dp(c, 10), G.dp(c, 8), G.dp(c, 10), G.dp(c, 8));
        acts.addView(copy, G.lm(copy, -1, -1, 0, 0, 0, 0));
        copy.setOnClickListener(v -> {
            android.content.ClipboardManager cm = (android.content.ClipboardManager) c.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            String all = it[0] + "\n判断：" + it[2] + "\n立即这样做：\n" + it[3] + "\n绝对不能做：" + it[4] + "\n送医红线：" + it[5];
            cm.setPrimaryClip(android.content.ClipData.newPlainText(it[0], all));
            toast("已复制「" + it[0] + "」");
        });
    }

    // ---------- 8. 数罪并罚 ----------
    private int msKind = 0;

    private void multiSentence(LinearLayout content) {
        TextView tip = G.text(c, "按《刑法》第69条、第70条、第71条估算数罪并罚后的执行区间。并罚决定刑期由法院在法定幅度内裁量，这里给出的是下限与上限。", 12, false, R.color.ink_3);
        tip.setLineSpacing(G.dp(c, 3), 1f);
        content.addView(tip, G.lm(tip, 0, -1, 0, 0, 0, 10));
        content.addView(pills(c, Arrays.asList("判决宣告后发现漏罪（第70条）", "刑罚执行中又犯罪（第71条）"), 0, i -> msKind = i));
        heading(content, "原判刑期（年）与已执行（年）", 8);
        LinearLayout row = G.row(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        content.addView(row, G.lm(row, 0, -2, 0, 0, 0, 12));
        EditText a = dateField(content, "原判刑期", "10");
        EditText e = dateField(content, "已执行", "3");
        a.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        row.addView(a, G.lm(a, 0, 46, 0, 0, 8, 0));
        row.addView(e, G.lm(e, 0, 46, 0, 0, 0, 0));
        heading(content, "新判决刑期（年）", 8);
        EditText b = dateField(content, "漏罪或又犯罪的判决刑期", "5");
        b.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        content.addView(b, G.lm(b, 0, 46, 0, 0, 0, 12));
        TextView calc = button("计算执行区间", null);
        content.addView(calc, G.lm(calc, 0, 48, 0, 2, 0, 12));
        result = G.col(c);
        result.setVisibility(View.GONE);
        content.addView(result, G.lm(result, 0, -2, 0, 0, 0, 0));
        TextView rule = G.text(c, "依据：《刑法》第69条——有期徒刑总和刑期不满35年的，最高不能超过20年；总和刑期在35年以上的，最高不能超过25年。第70条（漏罪）——先并后减，已经执行的刑期计算在新判决决定的刑期以内。第71条（又犯罪）——先减后并，把前罪未执行的刑期与新罪判决的刑期并罚。", 12, false, R.color.ink_3);
        rule.setLineSpacing(G.dp(c, 3), 1f);
        content.addView(rule, G.lm(rule, 0, -1, 0, 4, 0, 0));
        calc.setOnClickListener(v -> {
            try {
                double A = Double.parseDouble(a.getText().toString().trim()), E = Double.parseDouble(e.getText().toString().trim()), B = Double.parseDouble(b.getText().toString().trim());
                if (A <= 0 || B <= 0 || E < 0) throw new Exception();
                double base = msKind == 0 ? A : Math.max(0, A - E);
                double sum = base + B, cap = sum >= 35 ? 25 : 20;
                double lo = Math.max(base, B), hi = Math.min(sum, cap);
                double served = msKind == 0 ? E : 0;
                result.removeAllViews(); result.setVisibility(View.VISIBLE);
                LinearLayout box = card();
                result.addView(box, G.lm(box, 0, -2, 0, 0, 0, 0));
                String name = msKind == 0 ? "漏罪并罚（先并后减）" : "又犯罪并罚（先减后并）";
                box.addView(G.text(c, name, 13, false, R.color.ink_2), G.lm(box, -1, -1, 0, 0, 0, 2));
                TextView big = G.text(c, fmt(lo - served) + " 至 " + fmt(hi - served), 26, true, R.color.accent);
                box.addView(big, G.lm(big, -1, -1, 0, 0, 0, 6));
                note(box, "法院新决定执行的刑期区间：" + fmt(lo) + " 至 " + fmt(hi) + "（并罚上限 " + (int) cap + " 年）。");
                note(box, msKind == 0 ? "已执行的 " + fmt(E) + " 计入新决定的刑期，罪犯还需执行的时间如上。" : "前罪未执行 " + fmt(A - E) + " 与新罪 " + fmt(B) + " 并罚，新决定执行的刑期从并罚决定之日起计算。");
            } catch (Exception ex) { toast("请填写正确的数字"); }
        });
    }

    // ---------- 3. 文书要点 ----------
    private void templates(LinearLayout content, String onlyTag) {
        TextView tip = G.text(c, "以下是各类执法记录与文书的要点清单，供自查与培训使用，不是法定格式；正式文书请以本机关现行格式文书为准。", 12, false, R.color.ink_3);
        tip.setLineSpacing(G.dp(c, 3), 1f);
        content.addView(tip, G.lm(tip, 0, -1, 0, 0, 0, 12));
        List<String[]> all = new ArrayList<>(Arrays.asList(TEMPLATES));
        all.addAll(Arrays.asList(MORE_TEMPLATES));
        for (String[] t : all) {
            if (onlyTag != null && !onlyTag.equals(t.length > 2 ? t[2] : "通用")) continue;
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
        List<String> kinds = Arrays.asList("刑罚执行", "教育改造", "狱内侦查", "劳动生产", "刑事案件", "治安案件");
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
                String sys = "你是中国大陆执法办案助手，面向基层民警与监管场所民警。请根据案情和下列条文（涉及服刑罪犯时优先依据《监狱法》《刑事诉讼法》执行编、《监狱提请减刑假释工作程序规定》《监狱教育改造工作规定》《人民警察使用警械和武器条例》；劳动生产事项参照《监狱法》劳动改造章节与国家劳动安全规定），用简体中文分点回答：1) 可能涉嫌的罪名或违法行为及对应的法律条款（只引用下列条文或你确信的现行条文，不确定的注明「需核对」）；2) 本案应遵循的办案程序与强制措施要点；3) 各环节法定期限；4) 应固定的证据清单；5) 容易出错的程序风险提示。案情类型：" + kinds.get(kindIdx) + "。条文：\n" + ctx;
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

    // ---------- 5. 减刑假释校验 ----------
    private int paroleKind = 0;

    private void parole(LinearLayout content) {
        TextView tip = G.text(c, "按《刑法》第78条、第81条核对最低实际执行期限，判断罪犯当前是否达到依法提请减刑、假释的时限条件。是否「确有悔改表现」等实体条件仍需按考核证据审查。", 12, false, R.color.ink_3);
        tip.setLineSpacing(G.dp(c, 3), 1f);
        content.addView(tip, G.lm(tip, 0, -1, 0, 0, 0, 10));
        final String[] KINDS = {"有期徒刑", "无期徒刑", "死缓"};
        content.addView(pills(c, Arrays.asList(KINDS), 0, i -> paroleKind = i));

        heading(content, "原判刑期（有期徒刑填年数；无期、死缓不必填）", 8);
        EditText term = dateField(content, "如 12", "12");
        content.addView(term, G.lm(term, 0, 46, 0, 0, 0, 12));
        heading(content, "已实际执行（年，可填小数，如 6.5）", 8);
        EditText done = dateField(content, "如 6.5", "6.5");
        done.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        content.addView(done, G.lm(done, 0, 46, 0, 0, 0, 12));

        TextView calc = button("校验时限条件", null);
        content.addView(calc, G.lm(calc, 0, 48, 0, 2, 0, 12));
        result = G.col(c);
        result.setVisibility(View.GONE);
        content.addView(result, G.lm(result, 0, -2, 0, 0, 0, 0));
        TextView rule = G.text(c, "依据：《刑法》第78条——减刑以后实际执行的刑期不能少于：有期徒刑原判刑期的二分之一；无期徒刑十三年；死缓缓期执行期满依法减为无期徒刑的不能少于十五年，减为二十五年有期徒刑的不能少于二十年。第81条——假释的最低执行期限同上；累犯及因故意杀人、强奸、抢劫、绑架、放火、爆炸、投放危险物质或有组织暴力性犯罪被判十年以上有期徒刑、无期徒刑的不得假释。", 12, false, R.color.ink_3);
        rule.setLineSpacing(G.dp(c, 3), 1f);
        content.addView(rule, G.lm(rule, 0, -1, 0, 4, 0, 0));

        calc.setOnClickListener(v -> {
            double d;
            try { d = Double.parseDouble(done.getText().toString().trim()); } catch (Exception e) { toast("请填写已执行年数"); return; }
            double min;
            String basis;
            try {
                if (paroleKind == 0) {
                    double t = Double.parseDouble(term.getText().toString().trim());
                    if (t <= 0) throw new Exception();
                    min = t / 2; basis = "原判有期徒刑 " + fmt(t) + "，最低实际执行 " + fmt(min) + "（原判的二分之一）";
                } else if (paroleKind == 1) { min = 13; basis = "无期徒刑，最低实际执行 13 年"; }
                else { min = 15; basis = "死缓减为无期徒刑的，最低实际执行 15 年；减为 25 年有期徒刑的，最低 20 年（此处按 15 年下限计）"; }
            } catch (Exception e) { toast("请填写正确的原判刑期"); return; }
            boolean ok = d >= min;
            result.removeAllViews(); result.setVisibility(View.VISIBLE);
            LinearLayout box = card();
            result.addView(box, G.lm(box, 0, -2, 0, 0, 0, 0));
            TextView big = G.text(c, ok ? "已达到法定最低执行期限" : "尚未达到，还差 " + fmt(min - d), 22, true, ok ? R.color.ok : R.color.warn);
            box.addView(big, G.lm(big, -1, -1, 0, 0, 0, 8));
            note(box, basis);
            note(box, "已实际执行 " + fmt(d) + "。" + (ok ? "可以依法启动提请程序，仍需审查悔改表现、奖惩记录与公示、检察监督等条件。" : "达到最低执行期限前不得提请减刑、假释。"));
        });
    }

    private static String fmt(double y) {
        int yy = (int) y; int mm = (int) Math.round((y - yy) * 12);
        if (mm == 12) { yy++; mm = 0; }
        return (yy > 0 ? yy + " 年 " : "") + mm + " 个月";
    }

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
