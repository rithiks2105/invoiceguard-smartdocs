package com.invoiceguard;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
public record InvoiceData(String vendorName, String invoiceNumber, LocalDate invoiceDate,
    LocalDate dueDate, String currency, List<Line> lineItems, BigDecimal subtotal,
    BigDecimal tax, BigDecimal total, List<String> extractionNotes) {
    public record Line(String description, BigDecimal quantity, BigDecimal unitPrice, BigDecimal amount) {}
}
