package com.folypay.credit.core.contract;

import cn.hutool.crypto.digest.DigestUtil;
import com.folypay.credit.api.domain.RemoteRepayScheduleVo;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditApprovedOffer;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditCustomer;
import com.folypay.common.core.utils.StringUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** 根据已确认方案与合同快照生成墨西哥分期消费合同；相同快照始终得到同一正文与摘要。 */
public class MexicanInstallmentContractRenderer {

    private static final Locale ES_MX = Locale.forLanguageTag("es-MX");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public record ContractDocument(String htmlContent, String contentSha256) { }

    public ContractDocument render(CreditApply apply, CreditApprovedOffer offer, CreditContract contract,
                                   CreditCustomer customer, int contractVersion, JsonMapper jsonMapper) {
        List<RemoteRepayScheduleVo> schedule = repaymentPreview(offer, jsonMapper);
        String html = document(apply, offer, contract, customer, contractVersion, schedule);
        return new ContractDocument(html, DigestUtil.sha256Hex(html));
    }

    private List<RemoteRepayScheduleVo> repaymentPreview(CreditApprovedOffer offer, JsonMapper jsonMapper) {
        if (StringUtils.isBlank(offer.getRepaymentPreviewJson())) {
            return List.of();
        }
        try {
            return jsonMapper.readValue(offer.getRepaymentPreviewJson(),
                new TypeReference<List<RemoteRepayScheduleVo>>() { });
        } catch (RuntimeException exception) {
            return List.of();
        }
    }

    private String document(CreditApply apply, CreditApprovedOffer offer, CreditContract contract,
                            CreditCustomer customer, int version, List<RemoteRepayScheduleVo> schedule) {
        String currency = StringUtils.blankToDefault(offer.getCurrency(), "MXN");
        BigDecimal price = nullToZero(offer.getApprovedAmount()).add(nullToZero(offer.getDownPaymentAmount()));
        StringBuilder html = new StringBuilder(8192);
        html.append("<!doctype html><html lang=\"es-MX\"><head><meta charset=\"utf-8\"><title>Contrato de crédito al consumo a plazos</title>")
            .append("<style>body{font:14px/1.55 Arial,sans-serif;color:#172b4d;margin:24px;max-width:900px}h1{font-size:22px;text-align:center}h2{font-size:16px;margin-top:22px}table{width:100%;border-collapse:collapse;margin:10px 0}th,td{border:1px solid #cad3e1;padding:7px;text-align:left}th{background:#f4f7fb}td:last-child{text-align:right}.box{background:#f4f7fb;padding:12px;border-radius:8px}.note{color:#475467}</style></head><body>");
        html.append("<h1>CONTRATO DE CRÉDITO AL CONSUMO A PLAZOS</h1>")
            .append("<p><strong>Contrato:</strong> ").append(esc(contract.getContractNo()))
            .append(" · <strong>Versión:</strong> ").append(version)
            .append(" · <strong>Folio de solicitud:</strong> ").append(esc(apply.getApplyNo())).append("</p>");

        html.append("<h2>1. Partes</h2>");
        html.append("<p><strong>Cliente:</strong> ").append(esc(customer == null ? null : customer.getCustomerName()))
            .append("<br><strong>CURP:</strong> ").append(esc(customer == null ? null : customer.getCurp()))
            .append("<br><strong>RFC:</strong> ").append(esc(customer == null ? null : customer.getRfc()))
            .append("<br><strong>Domicilio:</strong> ").append(esc(address(customer))).append("</p>");
        html.append("<p><strong>Financiera:</strong> FolyPay, que opera la plataforma de financiamiento y celebrará esta operación conforme a las condiciones aprobadas para el pedido ")
            .append(esc(apply.getMallOrderNo())).append(".</p>");

        html.append("<h2>2. Bien y operación de crédito</h2>")
            .append("<p>El Cliente adquiere el bien identificado como <strong>").append(esc(apply.getGoodsName()))
            .append("</strong> mediante crédito para consumo a plazos. El precio total, el enganche y el monto financiado se detallan a continuación.</p>");
        table(html, new String[][]{
            {"Concepto", "Importe"},
            {"Precio del bien", money(price, currency)},
            {"Enganche", money(nullToZero(offer.getDownPaymentAmount()), currency)},
            {"Capital financiado", money(nullToZero(offer.getApprovedAmount()), currency)},
            {"Plazo", value(offer.getTerm()) + " meses"},
            {"Tasa anual ordinaria", percent(offer.getInterestRate())},
            {"CAT (costo anual total)", percent(offer.getCatRate())},
            {"Comisiones", money(nullToZero(offer.getFeeAmount()), currency)},
            {"IVA y otros impuestos", money(nullToZero(offer.getTaxAmount()), currency)},
            {"Total a pagar", money(nullToZero(offer.getTotalAmount()), currency)}
        });

        html.append("<h2>3. Programa de pagos</h2>");
        if (schedule.isEmpty()) {
            html.append("<p>El programa de pagos consta de ").append(value(offer.getTerm()))
                .append(" pagos mensuales. Los importes y fechas definitivos se muestran en la confirmación del plan.</p>");
        } else {
            table(html, scheduleRows(schedule, currency));
        }

        html.append("<h2>4. Condiciones y obligaciones</h2>")
            .append("<p><strong>Pago:</strong> El Cliente pagará el capital, intereses, comisiones, impuestos y demás conceptos en las fechas del programa de pagos, mediante los medios habilitados por FolyPay.</p>")
            .append("<p><strong>Liquidación anticipada:</strong> El Cliente podrá solicitar la liquidación anticipada del saldo conforme al cálculo vigente de la operación y a la legislación aplicable.</p>")
            .append("<p><strong>Incumplimiento:</strong> El retraso podrá generar cargos moratorios, gestiones de cobranza y consecuencias crediticias permitidas por la legislación mexicana aplicable. No se aplicarán cargos no pactados ni prohibidos.</p>")
            .append("<p><strong>Entrega:</strong> El bien se entregará en las condiciones y en el punto informados en el pedido. La confirmación de entrega y las evidencias forman parte del expediente de la operación.</p>")
            .append("<p><strong>Datos personales:</strong> El tratamiento de datos se realizará para integrar el expediente, administrar el crédito, prevenir fraude, cumplir obligaciones legales y atender la relación contractual, conforme a los avisos y autorizaciones otorgados por el Cliente.</p>")
            .append("<p><strong>Aceptación electrónica:</strong> El Cliente declara haber leído el presente contrato y haber revisado el capital, plazo, tasa, CAT, comisiones, impuestos, total a pagar y programa de pagos. La firma se integrará con la evidencia de firma que el Cliente cargue después de completar esta lectura.</p>")
            .append("<p><strong>Legislación:</strong> Este contrato se rige por la legislación de los Estados Unidos Mexicanos aplicable al crédito al consumo y a las operaciones celebradas por medios electrónicos.</p>");

        html.append("<div class=\"box\"><strong>Declaración de lectura:</strong> Confirmo que leí el contrato completo, comprendí sus condiciones económicas y acepto continuar con la firma electrónica de esta versión.</div>")
            .append("<p class=\"note\">Documento generado electrónicamente. Versión ").append(version)
            .append(" para el pedido ").append(esc(apply.getMallOrderNo())).append(".</p></body></html>");
        return html.toString();
    }

    private String[][] scheduleRows(List<RemoteRepayScheduleVo> schedule, String currency) {
        String[][] rows = new String[schedule.size() + 1][6];
        rows[0] = new String[]{"Pago", "Vencimiento", "Capital", "Intereses", "Comisiones e impuestos", "Total"};
        for (int index = 0; index < schedule.size(); index++) {
            RemoteRepayScheduleVo item = schedule.get(index);
            rows[index + 1] = new String[]{
                value(item.getPeriod()), date(item.getDueDate()), money(nullToZero(item.getPrincipal()), currency),
                money(nullToZero(item.getInterest()), currency),
                money(nullToZero(item.getFee()).add(nullToZero(item.getTax())), currency),
                money(nullToZero(item.getRemainAmount()), currency)
            };
        }
        return rows;
    }

    private void table(StringBuilder html, String[][] rows) {
        html.append("<table>");
        for (int row = 0; row < rows.length; row++) {
            html.append(row == 0 ? "<thead><tr>" : row == 1 ? "</thead><tbody><tr>" : "<tr>");
            for (String cell : rows[row]) {
                html.append(row == 0 ? "<th>" : "<td>").append(esc(cell))
                    .append(row == 0 ? "</th>" : "</td>");
            }
            if (row == rows.length - 1) {
                html.append("</tr></tbody>");
            } else {
                html.append("</tr>");
            }
        }
        html.append("</table>");
    }

    private String address(CreditCustomer customer) {
        if (customer == null) {
            return "Domicilio registrado en la solicitud";
        }
        String joined = String.join(", ", Stream.of(customer.getStreet(), customer.getColonia(),
            customer.getMunicipality(), customer.getState(), customer.getPostalCode())
            .filter(StringUtils::isNotBlank).toList());
        return joined.isBlank() ? "Domicilio registrado en la solicitud" : joined;
    }

    private String money(BigDecimal amount, String currency) {
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(ES_MX);
        DecimalFormat format = new DecimalFormat("#,##0.00", symbols);
        return "$" + format.format(nullToZero(amount)) + " " + esc(currency);
    }

    private String percent(BigDecimal rate) {
        if (rate == null) {
            return "No informado";
        }
        return rate.multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + "%";
    }

    private String date(LocalDateTime value) {
        return value == null ? "Por definir" : DATE.format(value);
    }

    private String value(Object value) {
        return value == null ? "No informado" : String.valueOf(value);
    }

    private BigDecimal nullToZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private String esc(Object value) {
        if (value == null) {
            return "No informado";
        }
        return String.valueOf(value).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
