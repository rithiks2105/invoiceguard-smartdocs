package com.invoiceguard;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
class ValidationServiceTest {
    ValidationService service=new ValidationService();
    BigDecimal n(String s){return new BigDecimal(s);}
    InvoiceData invoice(String number,String total,LocalDate due,List<String> notes){
        return new InvoiceData("Metro Office Supplies",number,LocalDate.of(2026,12,20),due,"GBP",List.of(new InvoiceData.Line("Chairs",n("5"),n("100"),n("500"))),n("500"),n("100"),n(total),notes);
    }
    @Test void cleanInvoice(){assertTrue(service.validate(invoice("INV-1042","600",LocalDate.of(2027,1,20),List.of())).isEmpty());}
    @Test void wrongTotal(){assertTrue(service.validate(invoice("INV-1042","650",LocalDate.of(2027,1,20),List.of())).stream().anyMatch(i->i.field().equals("total")));}
    @Test void missingNumber(){assertTrue(service.validate(invoice(null,"600",LocalDate.of(2027,1,20),List.of())).stream().anyMatch(i->i.field().equals("invoiceNumber")));}
    @Test void badDate(){assertTrue(service.validate(invoice("INV-1","600",LocalDate.of(2026,1,20),List.of())).stream().anyMatch(i->i.field().equals("dueDate")));}
    @Test void unclearScan(){assertTrue(service.validate(invoice("INV-1","600",LocalDate.of(2027,1,20),List.of("Blurred number"))).stream().anyMatch(i->i.field().equals("extraction")));}
    @Test void normalizedKey(){var a=invoice("INV-1042","600",LocalDate.of(2027,1,20),List.of());var b=invoice("inv 1042","600",LocalDate.of(2027,1,20),List.of());assertEquals(InvoiceService.businessKey(a),InvoiceService.businessKey(b));}
    @Test void punctuationOnlyNumber(){assertTrue(service.validate(invoice("---","600",LocalDate.of(2027,1,20),List.of())).stream().anyMatch(i->i.field().equals("invoiceNumber")));}
    @Test void lineAmountMismatch(){
        var d=invoice("INV-1","600",LocalDate.of(2027,1,20),List.of());
        d=new InvoiceData(d.vendorName(),d.invoiceNumber(),d.invoiceDate(),d.dueDate(),d.currency(),List.of(new InvoiceData.Line("Chairs",n("5"),n("100"),n("499"))),d.subtotal(),d.tax(),d.total(),List.of());
        var issues=service.validate(d);
        assertTrue(issues.stream().anyMatch(i->i.field().equals("lineItems[0]")));
        assertTrue(issues.stream().anyMatch(i->i.field().equals("subtotal")));
    }
    @Test void decimalArithmetic(){
        var d=new InvoiceData("Supplier","P-1",LocalDate.of(2026,12,20),LocalDate.of(2027,1,20),"GBP",List.of(new InvoiceData.Line("Item",n("3"),n("0.10"),n("0.30"))),n("0.30"),n("0.20"),n("0.50"),List.of());
        assertTrue(service.validate(d).isEmpty());
    }
    @Test void invalidCurrency(){
        var d=new InvoiceData("Supplier","P-1",LocalDate.of(2026,12,20),LocalDate.of(2027,1,20),"ABC",List.of(new InvoiceData.Line("Item",n("3"),n("0.10"),n("0.30"))),n("0.30"),n("0.20"),n("0.50"),List.of());
        assertTrue(service.validate(d).stream().anyMatch(i->i.field().equals("currency")));
    }
    @Test void rejectUnsupportedFile(){assertThrows(RuntimeException.class,()->InvoiceService.detect("not pdf".getBytes()));}
}
