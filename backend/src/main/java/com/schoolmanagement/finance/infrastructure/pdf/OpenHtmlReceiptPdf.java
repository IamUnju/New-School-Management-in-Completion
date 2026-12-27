package com.schoolmanagement.finance.infrastructure.pdf;

import com.schoolmanagement.finance.application.port.ReceiptPdfPort;
import com.schoolmanagement.shared.pdf.HtmlPdfRenderer;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Payment receipt (A5 portrait). */
@Component
class OpenHtmlReceiptPdf implements ReceiptPdfPort {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final ZoneId ZONE = ZoneId.of("Africa/Dar_es_Salaam");

    private final HtmlPdfRenderer renderer;

    OpenHtmlReceiptPdf(HtmlPdfRenderer renderer) {
        this.renderer = renderer;
    }

    @Override
    public byte[] render(Receipt r) {
        Map<String, Object> v = new HashMap<>();
        v.put("r", r);
        v.put("issuedAt", WHEN.format(r.issuedAt().atZoneSameInstant(ZONE)));
        v.put("amount", money(r.amount()));
        v.put("credit", money(r.credit()));
        v.put("balance", money(r.balanceAfter()));
        v.put("lines", r.lines().stream().map(l -> Map.of("invoice", l.invoiceNumber(), "description", l.description(),
                "amount", money(l.amount()))).toList());
        v.put("reversed", "REVERSED".equals(r.status()));
        return renderer.render("receipt", v);
    }

    static String money(BigDecimal value) {
        DecimalFormat format = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.ROOT));
        return format.format(value == null ? BigDecimal.ZERO : value);
    }
}
