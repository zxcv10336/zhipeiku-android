#!/usr/bin/env python3
"""智配库图标 v2：活泼 / 二次元风。24 网格，胖圆造型 + 轻微倾斜 + 高光与星光点缀。
单色由 ImageView tint 上色；高光 / 星光 / 次要线条用 fillAlpha 做同色浅色层次。"""
import math, os, re, sys

OUT = sys.argv[1]
HI = 42   # 高光透明度 %
LO = 38   # 次要线条透明度 %

def f(v):
    return f"{v:.2f}".rstrip('0').rstrip('.')

def fmt(d):
    return re.sub(r"-?\d+\.\d+", lambda m: f(float(m.group())), d)

def circle(cx, cy, r):
    return f"M{f(cx-r)},{f(cy)} a{f(r)},{f(r)} 0 1,0 {f(2*r)},0 a{f(r)},{f(r)} 0 1,0 {f(-2*r)},0 Z"

def rrect(x, y, w, h, r):
    r = min(r, w/2, h/2)
    return (f"M{f(x+r)},{f(y)} h{f(w-2*r)} a{f(r)},{f(r)} 0 0,1 {f(r)},{f(r)} v{f(h-2*r)} a{f(r)},{f(r)} 0 0,1 {f(-r)},{f(r)} "
            f"h{f(-(w-2*r))} a{f(r)},{f(r)} 0 0,1 {f(-r)},{f(-r)} v{f(-(h-2*r))} a{f(r)},{f(r)} 0 0,1 {f(r)},{f(-r)} Z")

def poly(pts):
    return "M" + " L".join(f"{f(x)},{f(y)}" for x, y in pts) + " Z"

def rpoly(pts, r):
    """圆角多边形：单一闭合路径，每个顶点用二次贝塞尔倒角。"""
    n = len(pts); seg = []
    for i in range(n):
        p0, p1, p2 = pts[i-1], pts[i], pts[(i+1) % n]
        d1 = (p0[0]-p1[0], p0[1]-p1[1]); l1 = math.hypot(*d1) or 1
        d2 = (p2[0]-p1[0], p2[1]-p1[1]); l2 = math.hypot(*d2) or 1
        rr = min(r, l1/2, l2/2)
        seg.append(((p1[0]+d1[0]/l1*rr, p1[1]+d1[1]/l1*rr), (p1[0]+d2[0]/l2*rr, p1[1]+d2[1]/l2*rr)))
    out = f" M{f(seg[0][1][0])},{f(seg[0][1][1])}"
    for k in range(1, n+1):
        a, b = seg[k % n]; p = pts[k % n]
        out += f" L{f(a[0])},{f(a[1])} Q{f(p[0])},{f(p[1])} {f(b[0])},{f(b[1])}"
    return out + " Z"

def cut(body, *holes):
    """实心主体 + 镂空细节（evenOdd），镂空处透出底色形成浅色层次。"""
    return (fmt(body + "".join(holes)), "evenOdd")

def rot(pts, cx, cy, deg):
    a = math.radians(deg); c, s = math.cos(a), math.sin(a)
    return [(cx + (x-cx)*c - (y-cy)*s, cy + (x-cx)*s + (y-cy)*c) for x, y in pts]

def bar(x1, y1, x2, y2, w, alpha=None):
    dx, dy = x2-x1, y2-y1; L = math.hypot(dx, dy); nx, ny = -dy/L*w/2, dx/L*w/2
    r = w/2
    return [(fmt(poly([(x1+nx, y1+ny), (x2+nx, y2+ny), (x2-nx, y2-ny), (x1-nx, y1-ny)])), alpha),
            (fmt(circle(x1, y1, r)), alpha), (fmt(circle(x2, y2, r)), alpha)]

def sparkle(cx, cy, r, alpha=HI):
    k = r*0.38
    return fmt(poly([(cx, cy-r), (cx+k, cy-k), (cx+r, cy), (cx+k, cy+k), (cx, cy+r), (cx-k, cy+k), (cx-r, cy), (cx-k, cy-k)]))

def star(cx, cy, R, r, deg=0):
    pts = []
    for i in range(10):
        a = math.radians(-90 + deg + i*36); rr = R if i % 2 == 0 else r
        pts.append((cx + rr*math.cos(a), cy + rr*math.sin(a)))
    return pts

# name -> list of (pathData, alpha 或 "evenOdd")
I = {}
S = lambda d, a=None: (fmt(d), a)

# —— 返回 / 箭头：胖圆折线 + 惯性小点
I["ic_s_back"] = bar(15.5, 5, 8, 12, 3.4) + bar(8, 12, 15.5, 19, 3.4) + [S(circle(19.8, 12, 1.4), HI)]
I["ic_s_chevron"] = bar(9, 4.5, 16.5, 12, 3.2) + bar(16.5, 12, 9, 19.5, 3.2) + [S(circle(5, 12, 1.3), HI)]
# —— 关闭：胖 X + 星光
I["ic_s_close"] = bar(7, 7, 17, 17, 3.2) + bar(17, 7, 7, 17, 3.2) + [S(sparkle(20.6, 3.6, 2.0), HI)]
# —— 搜索：胖放大镜 + 镜片高光 + 星光
I["ic_s_search"] = [cut(circle(11, 10.5, 6.8), circle(11, 10.5, 3.7))] + [S(circle(8.8, 8.3, 1.3), HI)] \
    + bar(16.2, 15.7, 20.4, 19.9, 3.3) + [S(sparkle(20.6, 4, 2.0), HI)]
# —— 星标：胖五角星 + 高光
I["ic_s_star"] = [cut(rpoly(star(12.4, 12.6, 9.4, 4.8, -8), 1.7), circle(8.2, 8, 1.5))]
# —— 云朵：胖云 + 高光 + 小星
I["ic_s_cloud"] = [S(circle(8.4, 14.6, 4.6)), S(circle(13.6, 10.6, 5.8)), S(circle(17.6, 14.8, 4.0)), S(rrect(4.5, 14, 16.2, 5.2, 2.6))] \
    + [S(sparkle(21.4, 6.2, 2.0), HI)]
# —— 书本：打开的胖书 + 浅色文字行
I["ic_s_book"] = [cut(rrect(3, 5.2, 18, 14.6, 3.2), rrect(11.1, 6.8, 1.8, 11.4, 0.9),
                      rrect(5.2, 8.6, 4.2, 1.5, 0.75), rrect(14.6, 8.6, 4.2, 1.5, 0.75),
                      rrect(5.2, 11.6, 4.2, 1.5, 0.75), rrect(14.6, 11.6, 4.2, 1.5, 0.75),
                      rrect(5.2, 14.6, 4.2, 1.5, 0.75), rrect(14.6, 14.6, 4.2, 1.5, 0.75))]
# —— 文档：折角胖纸 + 浅色行
I["ic_s_doc"] = [cut(rpoly([(5, 3.5), (14.5, 3.5), (19, 8), (19, 20.5), (5, 20.5)], 2.4), poly([(14.5, 3.5), (19, 8), (14.5, 8)]),
                      rrect(8, 11.5, 8, 1.7, 0.85), rrect(8, 15, 8, 1.7, 0.85), rrect(8, 18.3, 5, 1.7, 0.85))]
# —— 目录：三条圆线，首条带圆点
I["ic_s_toc"] = [S(circle(5, 6.5, 1.7))] + bar(9, 6.5, 20, 6.5, 2.6) + bar(4, 12, 20, 12, 2.6) + bar(4, 17.5, 15.5, 17.5, 2.6)
# —— 我的：圆头 + 高光 + 身体
I["ic_s_user"] = [cut(circle(12, 8.2, 4.5), circle(10.2, 6.6, 1.3)),
                  S("M3.6,20.8 C3.6,15.8 7.4,13.8 12,13.8 C16.6,13.8 20.4,15.8 20.4,20.8 Z")]
# —— 首页：胖房子 + 浅色门 + 高光
I["ic_s_home"] = [cut(rpoly([(12, 3.2), (21.2, 10.8), (21.2, 20.6), (2.8, 20.6), (2.8, 10.8)], 2.2), rrect(9.6, 13.4, 4.8, 7.2, 1.6), circle(6.6, 10.6, 1.2))]
I["ic_s_house"] = I["ic_s_home"]
# —— 资讯：胖报纸 + 浅色图块与行
I["ic_s_news"] = [cut(rrect(3, 4.2, 18, 15.6, 3.2), rrect(6, 7.4, 6.4, 5.2, 1.4), rrect(14.4, 7.4, 3.6, 1.8, 0.9), rrect(14.4, 10.8, 3.6, 1.8, 0.9),
                      rrect(6, 14.8, 12, 1.8, 0.9))]
# —— 设置：浅色滑杆 + 带高光的圆钮
I["ic_s_settings"] = bar(4, 6.8, 20, 6.8, 2.3, LO) + bar(4, 12, 20, 12, 2.3, LO) + bar(4, 17.2, 20, 17.2, 2.3, LO) + [
    cut(circle(9, 6.8, 2.9), circle(8.1, 5.9, 0.9)), cut(circle(15.6, 12, 2.9), circle(14.7, 11.1, 0.9)), cut(circle(8, 17.2, 2.9), circle(7.1, 16.3, 0.9))]
# —— 收藏：胖心 + 高光 + 星
heart = "M12.6,20.8 C5.4,15.8 3.6,12.6 3.6,9.6 C3.6,6.9 5.8,4.9 8.3,4.9 C10.2,4.9 11.7,6 12.6,7.5 C13.5,6 15,4.9 16.9,4.9 C19.4,4.9 21.6,6.9 21.6,9.6 C21.6,12.6 19.8,15.8 12.6,20.8 Z"
I["ic_s_heart"] = [cut(heart, circle(7.4, 8.4, 1.5))] + [S(sparkle(21, 3.4, 1.8), HI)]
# —— 历史：胖时钟 + 高光 + 指针
I["ic_s_history"] = [cut(circle(12, 12.4, 8.8), circle(12, 12.4, 6.1), circle(7.6, 7.4, 1.2))] + bar(12, 12.4, 12, 8.2, 2.4) + bar(12, 12.4, 15.3, 14, 2.4)
# —— 信息：胖圆 + i
I["ic_s_info"] = [cut(circle(12, 12, 9.2), circle(12, 7.3, 1.5), rrect(10.7, 10.5, 2.6, 7.2, 1.3))] + [S(sparkle(21.2, 3.2, 1.7), HI)]
# —— 链接：斜着的两个胖环
def ring45(cx, cy, w, h, t):
    outer = rot([(cx-w/2, cy-h/2), (cx+w/2, cy-h/2), (cx+w/2, cy+h/2), (cx-w/2, cy+h/2)], cx, cy, 45)
    inner = rot([(cx-w/2+t, cy-h/2+t), (cx+w/2-t, cy-h/2+t), (cx+w/2-t, cy+h/2-t), (cx-w/2+t, cy+h/2-t)], cx, cy, 45)
    return cut(rpoly(outer, h/2 - 0.1), rpoly(inner, h/2 - t - 0.1))
I["ic_s_link"] = [ring45(8.8, 15.2, 7.6, 7.6, 2.1), ring45(15.2, 8.8, 7.6, 7.6, 2.1)] + [S(sparkle(21.8, 2.8, 1.6), HI)]
# —— 盾牌：胖盾 + 浅色勾 + 高光
I["ic_s_shield"] = [cut(rpoly([(12, 2.8), (20.2, 5.6), (20.2, 11.6), (17.6, 17.2), (12, 21.4), (6.4, 17.2), (2.8, 11.6), (2.8, 5.6)], 2.4),
                       poly([(7.2,12.2), (11,16), (16.8,9.4), (15.3,7.9), (11,13), (8.7,10.7)]), circle(6.4, 8, 1.1))]
# —— 天平：略歪的胖天平
I["ic_s_scale"] = [S("M2.4,12.4 A4.3,4.3 0 0,0 11,12.4 Z"), S("M13,12.4 A4.3,4.3 0 0,0 21.6,12.4 Z"), S(rrect(7.8, 19.6, 8.4, 2.4, 1.2))] \
    + bar(12, 3.8, 12, 19.8, 2.5) + bar(4.6, 6.4, 19.4, 6.4, 2.5) \
    + bar(6.7, 6.4, 4, 12.2, 1.3, LO) + bar(6.7, 6.4, 9.4, 12.2, 1.3, LO) + bar(17.3, 6.4, 14.6, 12.2, 1.3, LO) + bar(17.3, 6.4, 20, 12.2, 1.3, LO) \
    + [S(sparkle(21.2, 3.2, 1.7), HI)]
# —— 法槌：斜胖槌 + 手柄 + 底座 + 动感线
I["ic_s_gavel"] = [cut(rpoly(rot([(11.2, 4.6), (17.6, 4.6), (17.6, 14.6), (11.2, 14.6)], 14.4, 9.6, 45), 2.0), circle(16.4, 7.2, 1.1))] \
    + bar(12.4, 11.6, 5, 19, 2.7) + [S(rrect(12.4, 19.2, 8.8, 2.4, 1.2))] \
    + bar(18.6, 13.4, 20.8, 11.6, 1.3, LO) + bar(19.8, 16.8, 22, 15.8, 1.3, LO)
# —— 法院：胖屋顶 + 浅色柱 + 台阶
I["ic_s_court"] = [cut(rpoly([(2.6, 9.4), (12, 3.2), (21.4, 9.4)], 2.0), circle(8, 7.2, 1.0)), S(rrect(3, 9.4, 18, 2.4, 1.2)),
                   S(rrect(5, 12.8, 2.9, 5.4, 0.9), LO), S(rrect(9.55, 12.8, 2.9, 5.4, 0.9), LO), S(rrect(14.1, 12.8, 2.9, 5.4, 0.9), LO), S(rrect(18.3, 12.8, 2.9, 5.4, 0.9), LO),
                   S(rrect(2.6, 19.2, 18.8, 2.4, 1.2))]
# —— 发送：斜纸飞机 + 浅色尾迹
I["ic_s_send"] = [cut(rpoly([(2.6, 11.2), (21.6, 3.4), (14, 20.6), (11.4, 13.4)], 1.6), poly([(21.6, 3.4), (11.4, 13.4), (14.8, 10.6)]))] \
    + bar(3, 17.2, 6.4, 15.2, 1.4, LO) + bar(3.6, 20.6, 9, 18.2, 1.4, LO)
# —— 公文包：胖箱 + 浅色提手 + 锁扣
I["ic_s_brief"] = [cut(rrect(3, 7.6, 18, 13, 3.2), rrect(10.4, 11.4, 3.2, 3.6, 1.2)),
                   cut("M8.8,7.6 V5.4 A2,2 0 0,1 10.8,3.4 H13.2 A2,2 0 0,1 15.2,5.4 V7.6 Z", rrect(10.8, 5.2, 2.4, 2.4, 0.6))]
# —— 法规：胖圆环 + 中间星 + 星光
I["ic_s_coin"] = [cut(circle(12, 12, 9), circle(12, 12, 6.4))] + [S(rpoly(star(12, 12.2, 4.6, 2.3), 0.8))] + [S(sparkle(21.2, 3.4, 1.7), HI)]
# —— 字号：对话气泡里的 Aa
def barpoly(x1, y1, x2, y2, w):
    dx, dy = x2-x1, y2-y1; L = math.hypot(dx, dy); nx, ny = -dy/L*w/2, dx/L*w/2
    return poly([(x1+nx, y1+ny), (x2+nx, y2+ny), (x2-nx, y2-ny), (x1-nx, y1-ny)])
I["ic_s_aa"] = [cut(rpoly([(3, 4), (21, 4), (21, 17), (13.5, 17), (9.5, 21), (9.5, 17), (3, 17)], 3.2),
                    barpoly(6.2, 14.6, 9.4, 6.4, 2.0), barpoly(9.4, 6.4, 12.6, 14.6, 2.0), barpoly(7.2, 11.6, 11.6, 11.6, 1.8),
                    circle(16.6, 12.6, 2.4), barpoly(18.7, 10.6, 18.7, 14.8, 1.2)), S(circle(16.6, 12.6, 1.1))]

HEAD = ('<?xml version="1.0" encoding="utf-8"?>\n<vector xmlns:android="http://schemas.android.com/apk/res/android" '
        'android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">\n')
for name, parts in I.items():
    body = ""
    for d, a in parts:
        ft = ' android:fillType="evenOdd"' if a == "evenOdd" else ""
        al = f' android:fillAlpha="{a}"' if isinstance(a, int) else ""
        body += f'    <path android:pathData="{d}" android:fillColor="?attr/colorOnSurface"{al}{ft} />\n'
    open(os.path.join(OUT, name + ".xml"), "w", encoding="utf-8").write(HEAD + body + '</vector>\n')
print("generated", len(I))
