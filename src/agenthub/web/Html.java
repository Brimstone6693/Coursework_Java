package agenthub.web;

import agenthub.db.Values;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

/**
 * Вёрстка: каркас страницы, повторяющиеся блоки и форматирование значений.
 * Стили лежат здесь же одной константой, чтобы проект не зависел от статики.
 */
public final class Html {

    private static final Locale RU = Locale.forLanguageTag("ru-RU");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter DATETIME =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private Html() {
    }

    // ------------------------------------------------------------- каркас

    public static String page(String title, Map<String, Object> user, String active, String body) {
        return "<!DOCTYPE html><html lang='ru'><head><meta charset='UTF-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<title>" + esc(title) + " — AgentHub</title><style>" + CSS + "</style></head><body>"
                + "<header class='topbar'><div class='wrap topbar-in'>"
                + "<a class='brand' href='/catalog'><span class='brand-mark'>&#9670;</span>"
                + "<span>AgentHub<small>маркетплейс ИИ-агентов</small></span></a>"
                + "<nav class='nav'>" + nav(user, active) + "</nav>"
                + "<div class='user-chip'>" + userChip(user) + "</div></div></header>"
                + "<main><div class='wrap page'>" + body + "</div></main>"
                + "<footer class='footer'><div class='wrap'>"
                + "<span>AgentHub · курсовая работа · Java + JDBC</span>"
                + "<span>6 таблиц · 7 бизнес-процессов</span></div></footer></body></html>";
    }

    private static String nav(Map<String, Object> user, String active) {
        StringBuilder html = new StringBuilder();
        html.append(link("/catalog", "Каталог", "catalog".equals(active)));
        if (user != null) {
            if ("BUYER".equals(Values.str(user, "role"))) {
                html.append(link("/orders", "Мои заказы", "orders".equals(active)));
            }
            if (Auth.isSeller(user)) {
                html.append(link("/seller", "Кабинет продавца", "seller".equals(active)));
            }
            if (Auth.isAdmin(user)) {
                html.append(link("/admin", "Админ-панель", "admin".equals(active)));
            }
        }
        return html.toString();
    }

    private static String link(String href, String label, boolean active) {
        return "<a href='" + href + "'" + (active ? " class='active'" : "") + ">" + label + "</a>";
    }

    private static String userChip(Map<String, Object> user) {
        if (user == null) {
            return "<a class='btn outline sm' href='/login'>Вход</a>"
                    + "<a class='btn primary sm' href='/register'>Регистрация</a>";
        }
        return "<span class='ava'>" + esc(Web.firstLetter(Values.str(user, "full_name"))) + "</span>"
                + "<span class='who'><b>" + esc(Values.str(user, "full_name")) + "</b><span>"
                + esc(roleLabel(Values.str(user, "role"))) + "</span></span>"
                + "<a class='btn ghost sm' href='/logout'>Выйти</a>";
    }

    // ------------------------------------------------------------- элементы формы

    public static String field(String label, String name, String value, String type) {
        return "<label class='lbl'>" + label + "</label><input class='field' type='" + type
                + "' name='" + name + "' value='" + esc(value == null ? "" : value) + "'>";
    }

    public static String passwordField(String label, String name) {
        return "<label class='lbl'>" + label + "</label>"
                + "<input class='field' type='password' name='" + name + "' required>";
    }

    public static String kpi(String label, String value) {
        return "<div class='card kpi'><div class='hint'>" + label + "</div><div class='v'>"
                + esc(value) + "</div></div>";
    }

    public static String error(String message) {
        return "<div class='flash err'>" + esc(message) + "</div>";
    }

    // ------------------------------------------------------------- статусы

    public static String statusBadge(String status) {
        String css = "badge";
        String label = status;
        if ("ACTIVE".equals(status)) {
            css += " green";
            label = "Активен";
        } else if ("COMPLETED".equals(status)) {
            css += " green";
            label = "Завершён";
        } else if ("AWAITING_PAYMENT".equals(status) || "CREATED".equals(status)) {
            css += " amber";
            label = "Ожидает оплаты";
        } else if ("PAID".equals(status)) {
            css += " amber";
            label = "Оплачен";
        } else if ("CANCELLED".equals(status)) {
            css += " gray";
            label = "Отменён";
        } else if ("REJECTED".equals(status)) {
            css += " red";
            label = "Отклонён";
        } else if ("PUBLISHED".equals(status)) {
            css += " green";
            label = "Опубликован";
        } else if ("PENDING".equals(status)) {
            css += " amber";
            label = "На проверке";
        } else if ("EXPIRED".equals(status) || "CLOSED".equals(status)) {
            css += " gray";
            label = "Закрыта";
        } else if ("REFUNDED".equals(status)) {
            css += " red";
            label = "Возврат";
        }
        return "<span class='" + css + "'>" + esc(label) + "</span>";
    }

    public static String moderationBadge(String status) {
        if ("APPROVED".equals(status)) {
            return "<span class='badge green'>Одобрено</span>";
        }
        if ("PENDING".equals(status)) {
            return "<span class='badge amber'>На модерации</span>";
        }
        if ("REJECTED".equals(status)) {
            return "<span class='badge red'>Отклонено</span>";
        }
        return "<span class='badge gray'>Черновик</span>";
    }

    public static String moderationLabel(String status) {
        if ("APPROVED".equals(status)) {
            return "одобрено";
        }
        if ("PENDING".equals(status)) {
            return "на модерации";
        }
        if ("REJECTED".equals(status)) {
            return "отклонено";
        }
        return "черновик";
    }

    public static String verificationLabel(String status) {
        if ("APPROVED".equals(status)) {
            return "Подтверждён";
        }
        if ("PENDING".equals(status)) {
            return "На проверке";
        }
        if ("REJECTED".equals(status)) {
            return "Отклонён";
        }
        return "Не подана";
    }

    public static String roleLabel(String role) {
        if ("SELLER".equals(role)) {
            return "Продавец";
        }
        if ("ADMIN".equals(role)) {
            return "Администратор";
        }
        return "Покупатель";
    }

    public static String priceUnit(String priceModel) {
        if ("SUBSCRIPTION".equals(priceModel)) {
            return "в месяц";
        }
        if ("PER_REQUEST".equals(priceModel)) {
            return "за запрос";
        }
        return "единоразово";
    }

    public static String validPriceModel(String value) {
        if ("SUBSCRIPTION".equals(value) || "PER_REQUEST".equals(value)) {
            return value;
        }
        return "ONE_TIME";
    }

    // ------------------------------------------------------------- форматирование

    public static String money(BigDecimal value) {
        if (value == null) {
            return "—";
        }
        DecimalFormat format = new DecimalFormat("#,##0", new DecimalFormatSymbols(RU));
        return format.format(value) + " \u20BD";
    }

    public static String ratingText(BigDecimal value) {
        if (value == null || value.compareTo(BigDecimal.ZERO) == 0) {
            return "—";
        }
        return value.setScale(1, RoundingMode.HALF_UP).toPlainString();
    }

    public static String stars(int rating) {
        StringBuilder html = new StringBuilder("<span class='stars'>");
        for (int i = 1; i <= 5; i++) {
            html.append(i <= rating ? "&#9733;" : "&#9734;");
        }
        return html.append("</span>").toString();
    }

    public static String fmtDate(LocalDateTime value) {
        return value == null ? "—" : DATE.format(value);
    }

    public static String fmtDateTime(LocalDateTime value) {
        return value == null ? "—" : DATETIME.format(value);
    }

    /** Фон «обложки» карточки: зависит от категории, чтобы каталог был живее. */
    public static String gradient(Map<String, Object> agent) {
        String[] palette = {
            "linear-gradient(135deg,#3b82f6,#1d4ed8)",
            "linear-gradient(135deg,#8b5cf6,#6d28d9)",
            "linear-gradient(135deg,#f59e0b,#d97706)",
            "linear-gradient(135deg,#10b981,#047857)",
            "linear-gradient(135deg,#06b6d4,#0e7490)",
            "linear-gradient(135deg,#6366f1,#4338ca)",
        };
        int index = Math.abs(Values.str(agent, "category").hashCode()) % palette.length;
        return palette[index];
    }

    public static String glyph(Map<String, Object> agent) {
        String category = Values.str(agent, "category");
        if ("Юристы".equals(category)) {
            return "&#9878;";
        }
        if ("Аналитика".equals(category)) {
            return "&#128202;";
        }
        if ("Маркетинг".equals(category)) {
            return "&#9997;";
        }
        if ("HR".equals(category)) {
            return "&#128100;";
        }
        if ("Финансы".equals(category)) {
            return "&#129534;";
        }
        if ("Поддержка".equals(category)) {
            return "&#127911;";
        }
        return "&#129302;";
    }

    /** Экранирование HTML: всё, что пришло от пользователя, выводится через него. */
    public static String esc(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    // ------------------------------------------------------------- стили

    private static final String CSS =
        "*{box-sizing:border-box}body{margin:0;background:#f6f8fc;color:#0f172a;"
        + "font:15px/1.55 -apple-system,'Segoe UI',Roboto,Arial,sans-serif}"
        + "a{color:inherit;text-decoration:none}h1,h2,h3{margin:0;line-height:1.2}"
        + ".wrap{max-width:1120px;margin:0 auto;padding:0 22px}.page{padding:26px 0 60px}"
        + ".topbar{position:sticky;top:0;z-index:20;background:#fffffff0;border-bottom:1px solid #e5e9f2}"
        + ".topbar-in{height:60px;display:flex;align-items:center;gap:22px}"
        + ".brand{display:flex;gap:9px;align-items:center;font-weight:700}"
        + ".brand small{display:block;font-size:10px;color:#64748b;font-weight:500}"
        + ".brand-mark{width:31px;height:31px;border-radius:9px;color:#fff;display:grid;place-items:center;"
        + "background:linear-gradient(140deg,#4f46e5,#7c3aed)}"
        + ".nav{display:flex;gap:4px;flex:1;flex-wrap:wrap}"
        + ".nav a{padding:8px 12px;border-radius:9px;font-size:14px;color:#334155}"
        + ".nav a:hover{background:#eef2f9}.nav a.active{background:#eef2ff;color:#4338ca;font-weight:600}"
        + ".user-chip{display:flex;gap:8px;align-items:center;font-size:13px}"
        + ".ava{width:31px;height:31px;border-radius:50%;background:linear-gradient(140deg,#a78bfa,#6366f1);"
        + "color:#fff;display:grid;place-items:center;font-size:12px;font-weight:700;flex:none}"
        + ".who b{display:block;font-size:12.5px}.who span{font-size:11px;color:#64748b}"
        + ".page-head{display:flex;justify-content:space-between;align-items:flex-end;gap:16px;"
        + "margin-bottom:18px;flex-wrap:wrap}.page-head h1{font-size:25px}"
        + ".sub,.hint{color:#64748b;font-size:13px}.sub{margin-top:5px}"
        + ".card{background:#fff;border:1px solid #e5e9f2;border-radius:15px;box-shadow:0 1px 2px #0f172a10}"
        + ".panel{padding:20px}.panel-head{display:flex;justify-content:space-between;align-items:center;"
        + "padding:14px 20px;border-bottom:1px solid #eef2f9}.panel-head h3{font-size:15px}"
        + ".sect{font-size:11.5px;font-weight:700;letter-spacing:.06em;text-transform:uppercase;"
        + "color:#64748b;margin-bottom:10px}"
        + ".btn{display:inline-flex;align-items:center;justify-content:center;gap:6px;padding:9px 15px;"
        + "border:1px solid transparent;border-radius:10px;background:#fff;color:#0f172a;font:inherit;"
        + "font-size:13.5px;font-weight:600;cursor:pointer;white-space:nowrap}"
        + ".btn.primary{background:linear-gradient(140deg,#4f46e5,#7c3aed);color:#fff}"
        + ".btn.outline{border-color:#e5e9f2}.btn.ghost{background:transparent;color:#334155}"
        + ".btn.green{background:#0f9d68;color:#fff}.btn.danger{background:#feecec;color:#dc2626}"
        + ".btn.sm{padding:6px 11px;font-size:12.5px;border-radius:8px}.btn.block{width:100%;margin-top:8px}"
        + ".field{width:100%;border:1px solid #e5e9f2;border-radius:9px;padding:9px 11px;font:inherit;"
        + "font-size:13.5px;background:#fff}.field:focus{outline:none;border-color:#4f46e5}"
        + "textarea.field{min-height:84px;resize:vertical}.field.sm{padding:6px 9px;font-size:12.5px}"
        + ".lbl{display:block;font-size:12.5px;font-weight:600;margin:10px 0 5px}"
        + ".stack{display:grid;gap:12px}.row{display:flex;gap:8px;align-items:center;flex-wrap:wrap}"
        + ".right{text-align:right}.actions{display:flex;gap:6px;justify-content:flex-end;flex-wrap:wrap}"
        + ".catalog{display:grid;grid-template-columns:250px 1fr;gap:20px;align-items:start}"
        + ".filters{position:sticky;top:76px;padding:4px 16px 16px}"
        + ".group{padding:12px 0;border-bottom:1px solid #eef2f9}.group:last-child{border:0}"
        + ".grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(250px,1fr));gap:16px}"
        + ".agent{display:flex;flex-direction:column;overflow:hidden;transition:.15s}"
        + ".agent:hover{transform:translateY(-2px);box-shadow:0 12px 30px #0f172a1a}"
        + ".thumb{height:82px;padding:11px 14px;display:flex;align-items:flex-end;gap:8px;color:#fff;"
        + "font-size:10.5px;font-weight:700;letter-spacing:.05em;text-transform:uppercase}"
        + ".glyph{font-size:17px}.agent-body{padding:12px 14px 14px;display:flex;flex-direction:column;"
        + "gap:6px;flex:1}.agent-body h3{font-size:14.5px}"
        + ".desc{font-size:12.6px;color:#64748b;margin:0;display:-webkit-box;-webkit-line-clamp:2;"
        + "-webkit-box-orient:vertical;overflow:hidden}"
        + ".meta{display:flex;justify-content:space-between;align-items:center;gap:8px;margin-top:auto;"
        + "padding-top:10px;border-top:1px solid #eef2f9;font-size:12.5px}"
        + ".price{font-weight:700;font-size:14px}.price small{font-weight:500;color:#64748b;font-size:11px}"
        + ".rating{color:#64748b}.pager{display:flex;justify-content:center;gap:6px;margin-top:20px}"
        + ".pager a,.pager span{min-width:33px;height:33px;display:grid;place-items:center;"
        + "border:1px solid #e5e9f2;border-radius:9px;background:#fff;font-size:13px;font-weight:600}"
        + ".pager .on{background:#4f46e5;border-color:#4f46e5;color:#fff}"
        + ".crumbs{font-size:12.5px;color:#64748b;margin-bottom:12px}"
        + ".detail{display:grid;grid-template-columns:1fr 320px;gap:20px;align-items:start}"
        + ".hero{border-radius:15px;padding:22px;color:#fff}.hero .cat{font-size:11px;text-transform:uppercase;"
        + "letter-spacing:.07em;opacity:.9}.hero h1{font-size:24px;margin:7px 0 8px}"
        + ".hero p{margin:0;font-size:13.6px;opacity:.94}"
        + ".hero-stats{display:flex;gap:22px;margin-top:14px;font-size:11.5px;opacity:.9}"
        + ".hero-stats b{display:block;font-size:17px}"
        + ".buy{position:sticky;top:76px}.amount{font-size:27px;font-weight:750;letter-spacing:-.03em}"
        + ".amount small{font-size:13px;font-weight:500;color:#64748b}"
        + ".hr{height:1px;background:#eef2f9;margin:13px 0}"
        + ".review{display:flex;gap:11px;padding:12px 0;border-bottom:1px solid #eef2f9}"
        + ".review:last-child{border:0}.review p{margin:4px 0 0;font-size:13.2px;color:#334155}"
        + ".stars{color:#f59e0b;letter-spacing:-.5px}"
        + ".sandbox{display:grid;grid-template-columns:1fr 280px;gap:18px;align-items:start}"
        + ".chat{display:flex;flex-direction:column;height:500px}"
        + ".chat-log{flex:1;overflow-y:auto;padding:16px 18px;display:flex;flex-direction:column;gap:10px}"
        + ".msg{max-width:78%}.msg .bubble{padding:10px 13px;border-radius:13px;background:#eef2f9;"
        + "font-size:13.5px;white-space:pre-wrap}.msg.me{margin-left:auto}"
        + ".msg.me .bubble{background:linear-gradient(140deg,#4f46e5,#7c3aed);color:#fff}"
        + ".chat-input{display:flex;gap:8px;padding:12px 16px;border-top:1px solid #eef2f9}"
        + ".stat{display:flex;justify-content:space-between;font-size:13px;margin-bottom:6px;color:#64748b}"
        + ".bar{height:6px;border-radius:6px;background:#eef2f9;overflow:hidden;margin-bottom:12px}"
        + ".bar i{display:block;height:100%;background:linear-gradient(90deg,#4f46e5,#7c3aed)}"
        + ".checkout{display:grid;grid-template-columns:1fr 320px;gap:20px;align-items:start}"
        + ".steps{display:flex;gap:10px;margin-bottom:16px;font-size:12.5px;color:#64748b;flex-wrap:wrap}"
        + ".step{padding:5px 11px;border-radius:8px;background:#eef2f9}.step.on{background:#eef2ff;color:#4338ca}"
        + ".step.done{background:#e7f8f0;color:#0f9d68}"
        + ".pay{display:flex;gap:10px;align-items:center;padding:12px 14px;border:1.5px solid #e5e9f2;"
        + "border-radius:12px}.pay:has(input:checked){border-color:#4f46e5;background:#eef2ff}"
        + ".sum{display:flex;justify-content:space-between;font-size:13.4px;padding:5px 0;color:#64748b}"
        + ".sum b{color:#0f172a}.sum.total{border-top:1px solid #eef2f9;margin-top:8px;padding-top:11px;"
        + "font-size:16px;font-weight:700;color:#0f172a}"
        + ".tbl{width:100%;border-collapse:collapse}.tbl th{text-align:left;font-size:11px;"
        + "text-transform:uppercase;letter-spacing:.05em;color:#64748b;padding:10px 16px;"
        + "border-bottom:1px solid #eef2f9}.tbl td{padding:12px 16px;border-bottom:1px solid #eef2f9;"
        + "font-size:13.2px;vertical-align:top}.tbl tr:last-child td{border:0}"
        + ".kpi-row{display:grid;grid-template-columns:repeat(auto-fit,minmax(160px,1fr));gap:14px;"
        + "margin-bottom:18px}.kpi{padding:16px}.kpi .v{font-size:22px;font-weight:750;margin-top:3px}"
        + ".split{display:grid;grid-template-columns:1fr 1fr;gap:18px;margin-bottom:18px}"
        + ".flash{padding:12px 15px;border-radius:11px;font-size:13.5px;margin-bottom:14px}"
        + ".flash.ok{background:#e7f8f0;color:#0b6b47}.flash.err{background:#feecec;color:#a11919}"
        + ".flash.warn{background:#fef4e4;color:#b45309}.flash.info{background:#e8f0fe;color:#1e40af}"
        + ".badge{display:inline-flex;align-items:center;gap:5px;padding:3px 9px;border-radius:7px;"
        + "font-size:11.5px;font-weight:650}.badge.green{background:#e7f8f0;color:#0f9d68}"
        + ".badge.amber{background:#fef4e4;color:#b45309}.badge.red{background:#feecec;color:#dc2626}"
        + ".badge.gray{background:#eef2f9;color:#64748b}"
        + ".tabs{display:flex;gap:3px;border-bottom:1px solid #e5e9f2;margin-bottom:18px;flex-wrap:wrap}"
        + ".tabs a{padding:10px 14px;font-size:13.5px;font-weight:600;color:#64748b;"
        + "border-bottom:2px solid transparent;margin-bottom:-1px}"
        + ".tabs a.on{color:#4338ca;border-bottom-color:#4f46e5}"
        + ".tabs .count{display:inline-grid;place-items:center;min-width:18px;height:18px;padding:0 5px;"
        + "margin-left:6px;border-radius:9px;background:#eef2f9;font-size:11px}"
        + ".log{display:flex;gap:10px;padding:7px 0;border-bottom:1px solid #eef2f9;font-size:12.6px}"
        + ".log:last-child{border:0}.red{color:#dc2626}"
        + ".empty{padding:34px 20px;text-align:center;color:#64748b;font-size:13.2px}"
        + ".auth{max-width:400px;margin:20px auto}.auth h1{font-size:22px}"
        + ".demo{line-height:1.7;margin-top:14px}"
        + ".footer{border-top:1px solid #e5e9f2;padding:16px 0;margin-top:24px}"
        + ".footer .wrap{display:flex;justify-content:space-between;font-size:12px;color:#64748b}"
        + "@media(max-width:980px){.catalog,.detail,.checkout,.sandbox,.split{grid-template-columns:1fr}"
        + ".filters,.buy{position:static}}";
}
