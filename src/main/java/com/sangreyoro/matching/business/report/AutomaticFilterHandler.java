package com.sangreyoro.matching.business.report;

import com.sangreyoro.matching.domain.ModerationDecision;
import com.sangreyoro.matching.domain.Report;
import com.sangreyoro.matching.domain.ReportReason;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * CHAIN OF RESPONSIBILITY – Concrete Handler 1 (UC4-S4). Checks the reported content against a banned-word list
 * (English, Spanish, Turkish) and one simple rule (a spam report about content with a link). If the violation
 * is clear it hides the content and resolves the report; otherwise it passes the report on.
 */
public class AutomaticFilterHandler extends ReportHandler {
    static final List<String> BANNED_WORDS = List.of("idiot", "stupid", "scam", "free money", "idiota", "estúpido", "estafa",
            "aptal", "salak", "dolandırıcı");

    private final ModerationActions actions;
    private final Clock clock;

    public AutomaticFilterHandler(ModerationActions actions, Clock clock) {
        this.actions = actions;
        this.clock = clock;
    }

    @Override
    public String name() {
        return "Automatic filter";
    }

    @Override
    public void handle(Report r) {
        String text = actions.textOf(r.targetType(), r.targetId()).toLowerCase(Locale.ROOT);
        Optional<String> word = BANNED_WORDS.stream().filter(text::contains).findFirst();
        boolean spamLink = r.reason() == ReportReason.SPAM && (text.contains("http") || text.contains("www."));
        if (word.isPresent() || spamLink) {
            actions.hide(r.targetType(), r.targetId());
            r.close(ModerationDecision.HIDE_CONTENT, name(), clock.instant());
            r.log(name() + ": clear violation (" + word.map(w -> "banned word \"" + w + "\"").orElse("spam with a link")
                    + ") → content hidden, report resolved.");
        } else {
            r.log(name() + ": no clear violation → passed to the next handler.");
            passToNext(r);
        }
    }
}
