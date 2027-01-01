package com.invoiceguard;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.stereotype.Service;
@Service
public class ValidationService {
    static final BigDecimal TOLERANCE = new BigDecimal("0.01");
    public record Issue(String field, String message, String severity) {}
    public List<Issue> validate(InvoiceData d) {
        List<Issue> issues = new ArrayList<>();
        required(issues,"vendorName",d.vendorName());
        required(issues,"invoiceNumber",d.invoiceNumber());
        if(d.vendorName()!=null&&!d.vendorName().isBlank()&&!d.vendorName().matches("(?s).*[\\p{L}\\p{N}].*"))flag(issues,"vendorName","Supplier must contain letters or digits.");
        if(d.invoiceNumber()!=null&&!d.invoiceNumber().isBlank()&&!d.invoiceNumber().matches("(?s).*[\\p{L}\\p{N}].*"))flag(issues,"invoiceNumber","Invoice number must contain letters or digits.");
        required(issues,"invoiceDate",d.invoiceDate());
        required(issues,"dueDate",d.dueDate());
        required(issues,"currency",d.currency());
        if(d.currency()!=null&&!d.currency().isBlank()){
            try{Currency.getInstance(d.currency());}
            catch(IllegalArgumentException e){flag(issues,"currency","Use a valid ISO 4217 currency code.");}
        }
        if(d.invoiceDate()!=null && d.dueDate()!=null && d.dueDate().isBefore(d.invoiceDate())) flag(issues,"dueDate","Due date is before invoice date.");
        money(issues,"subtotal",d.subtotal()); money(issues,"tax",d.tax()); money(issues,"total",d.total());
        if(d.subtotal()!=null && d.tax()!=null && d.total()!=null && differs(d.subtotal().add(d.tax()),d.total()))
            flag(issues,"total","Subtotal plus tax is "+d.subtotal().add(d.tax()).toPlainString()+", not "+d.total().toPlainString()+".");
        if(d.lineItems()==null || d.lineItems().isEmpty()) flag(issues,"lineItems","No line items found.");
        else {
            BigDecimal sum=BigDecimal.ZERO; boolean complete=true; int i=0;
            for(InvoiceData.Line line:d.lineItems()){
                String f="lineItems["+(i++)+"]";
                if(line==null){flag(issues,f,"Missing line.");complete=false;continue;}
                required(issues,f+".description",line.description());
                money(issues,f+".quantity",line.quantity()); money(issues,f+".unitPrice",line.unitPrice()); money(issues,f+".amount",line.amount());
                if(line.quantity()!=null && line.unitPrice()!=null && line.amount()!=null && differs(line.quantity().multiply(line.unitPrice()),line.amount())) flag(issues,f,"Quantity × unit price does not match line amount.");
                if(line.amount()==null) complete=false; else sum=sum.add(line.amount());
            }
            if(complete && d.subtotal()!=null && differs(sum,d.subtotal())) flag(issues,"subtotal","Line items sum to "+sum.toPlainString()+".");
        }
        if(d.extractionNotes()!=null) for(String note:d.extractionNotes()) if(note!=null && !note.isBlank()) flag(issues,"extraction",note);
        return issues;
    }
    private void required(List<Issue> issues,String field,Object value){if(value==null || value instanceof String s && s.isBlank()) flag(issues,field,"Required field missing.");}
    private void money(List<Issue> issues,String field,BigDecimal value){required(issues,field,value);if(value!=null && value.signum()<0) flag(issues,field,"Negative values require separate credit-note review.");}
    private boolean differs(BigDecimal a,BigDecimal b){return a.subtract(b).abs().compareTo(TOLERANCE)>0;}
    private void flag(List<Issue> issues,String field,String message){issues.add(new Issue(field,message,"REVIEW"));}
}
