package com.expensetracker.mail;

import com.expensetracker.analysis.dto.CategoryBreakdown;
import com.expensetracker.analysis.dto.MonthlyReport;
import com.expensetracker.budget.dto.BudgetAlert;
import com.expensetracker.common.Money;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Builds the emails. Email clients ignore &lt;style&gt; blocks, so styles are inline.
 * Every user-supplied value (names, category names...) is HTML-escaped: otherwise a
 * name like "&lt;script&gt;" would be injected into the email (HTML injection).
 */
@Component
public class EmailTemplates {

    private static final DateTimeFormatter MONTH_NAME = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    private final AppMailProperties properties;

    public EmailTemplates(AppMailProperties properties) {
        this.properties = properties;
    }

    public EmailMessage verifyEmail(String to, String name, String token, long validHours) {
        String link = properties.link("/verify-email.html?token=" + token);
        return new EmailMessage(to, "Confirm your email address",
                layout("Confirm your email", """
                        <p>Hi %s,</p>
                        <p>Welcome to Expense Tracker! Please confirm that this is your email address.</p>
                        %s
                        <p style="color:#59636e">The link works for %d hours. If you didn't sign up, ignore this email.</p>
                        """.formatted(esc(name), button(link, "Confirm email"), validHours)),
                "Hi %s,\n\nConfirm your email address: %s\n\nThe link works for %d hours.".formatted(name, link, validHours));
    }

    public EmailMessage resetPassword(String to, String name, String token, long validMinutes) {
        String link = properties.link("/reset-password.html?token=" + token);
        return new EmailMessage(to, "Reset your password",
                layout("Reset your password", """
                        <p>Hi %s,</p>
                        <p>Someone (hopefully you) asked to reset your password.</p>
                        %s
                        <p style="color:#59636e">The link works for %d minutes and only once.
                        If you didn't ask for this, you can ignore this email: your password stays the same.</p>
                        """.formatted(esc(name), button(link, "Choose a new password"), validMinutes)),
                "Hi %s,\n\nReset your password: %s\n\nThe link works for %d minutes.".formatted(name, link, validMinutes));
    }

    public EmailMessage passwordChanged(String to, String name) {
        return new EmailMessage(to, "Your password was changed",
                layout("Password changed", """
                        <p>Hi %s,</p>
                        <p>The password for your Expense Tracker account was just changed, and all devices were logged out.</p>
                        <p><b>Wasn't you?</b> Use "Forgot password" on the login page right away.</p>
                        """.formatted(esc(name))),
                "Hi %s,\n\nYour password was just changed and all devices were logged out.\nWasn't you? Use 'Forgot password' right away.".formatted(name));
    }

    public EmailMessage budgetExceeded(String to, String name, BudgetAlert alert) {
        return new EmailMessage(to, "Budget exceeded: " + alert.budgetName(),
                layout("Expenditure exceeded!", """
                        <p>Hi %s,</p>
                        <p style="font-size:16px;color:#b42318"><b>%s</b></p>
                        <table style="border-collapse:collapse;margin:12px 0">%s%s%s</table>
                        """.formatted(esc(name), esc(alert.message()),
                        row("Limit", Money.format(alert.limit())), row("Spent", Money.format(alert.spent())),
                        row("Used", alert.percentUsed() + "%"))),
                "Hi %s,\n\n%s".formatted(name, alert.message()));
    }

    public EmailMessage monthlyReport(String to, String name, MonthlyReport report) {
        String month = MONTH_NAME.format(YearMonth.parse(report.month()));
        var s = report.summary();
        String highlights = report.highlights().stream().map(h -> "<li>" + esc(h) + "</li>").collect(Collectors.joining());
        String categories = report.byCategory().stream().limit(5)
                .map(EmailTemplates::categoryRow).collect(Collectors.joining());
        String html = layout("Your " + month + " summary", """
                <p>Hi %s, here's how %s went.</p>
                <table style="border-collapse:collapse;margin:8px 0 16px">%s%s%s%s</table>
                <h3 style="margin:16px 0 6px;color:#1f4e79">Highlights</h3><ul>%s</ul>
                <h3 style="margin:16px 0 6px;color:#1f4e79">Top categories</h3>
                <table style="border-collapse:collapse">%s</table>
                %s
                """.formatted(esc(name), month,
                row("Income", Money.format(s.totalIncome())), row("Expenses", Money.format(s.totalExpenses())),
                row("Net savings", Money.format(s.netSavings())),
                row("Savings rate", s.savingsRatePercent() == null ? "-" : s.savingsRatePercent() + "%"),
                highlights, categories,
                button(properties.link("/analysis.html?month=" + report.month()), "Open full report")));
        String text = "Hi %s, here's how %s went.\n\nIncome: %s\nExpenses: %s\nNet savings: %s\n\n%s".formatted(
                name, month, Money.format(s.totalIncome()), Money.format(s.totalExpenses()), Money.format(s.netSavings()),
                String.join("\n", report.highlights()));
        return new EmailMessage(to, "Your " + month + " summary", html, text);
    }

    // ------------------------------------------------------------------ building blocks

    private static String layout(String title, String body) {
        return """
                <div style="font-family:Segoe UI,Arial,sans-serif;max-width:560px;margin:0 auto;color:#1f2328;font-size:14px">
                  <div style="background:#1f4e79;color:#fff;padding:16px 20px;border-radius:6px 6px 0 0">
                    <div style="font-size:12px;opacity:.8">Expense Tracker</div>
                    <div style="font-size:20px;font-weight:600">%s</div>
                  </div>
                  <div style="border:1px solid #d0d7de;border-top:0;padding:16px 20px;border-radius:0 0 6px 6px">%s</div>
                </div>
                """.formatted(esc(title), body);
    }

    private static String button(String href, String label) {
        return "<p><a href=\"%s\" style=\"display:inline-block;background:#1f6feb;color:#fff;padding:10px 18px;border-radius:6px;text-decoration:none\">%s</a></p>"
                .formatted(esc(href), esc(label));
    }

    private static String row(String label, String value) {
        return "<tr><td style=\"padding:4px 16px 4px 0;color:#59636e\">%s</td><td style=\"padding:4px 0;font-weight:600\">%s</td></tr>"
                .formatted(esc(label), esc(value));
    }

    private static String categoryRow(CategoryBreakdown c) {
        return "<tr><td style=\"padding:3px 8px 3px 0\"><span style=\"display:inline-block;width:10px;height:10px;border-radius:2px;background:%s\"></span></td>"
                .formatted(esc(c.color()))
                + "<td style=\"padding:3px 16px 3px 0\">%s</td><td style=\"padding:3px 8px 3px 0;text-align:right\">%s</td><td style=\"color:#59636e\">%s%%</td></tr>"
                .formatted(esc(c.name()), Money.format(c.total()), c.percentOfSpending());
    }

    static String esc(String value) {
        return value == null ? "" : HtmlUtils.htmlEscape(value);
    }
}
