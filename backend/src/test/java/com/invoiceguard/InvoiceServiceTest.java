package com.invoiceguard;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class InvoiceServiceTest {
    private InvoiceRepository repo;
    private AIExtractionService ai;
    private InvoiceService service;
    private final Map<Long,Invoice> records = new LinkedHashMap<>();
    private long nextId = 1;

    @BeforeEach void setup() {
        repo=mock(InvoiceRepository.class);
        ai=mock(AIExtractionService.class);
        service=new InvoiceService(repo,ai,new ValidationService(),JsonMapper.builder().build());
        when(repo.findById(anyLong())).thenAnswer(a->Optional.ofNullable(records.get(a.<Long>getArgument(0))));
        when(repo.findByFileHash(anyString())).thenAnswer(a->records.values().stream().filter(i->Objects.equals(i.fileHash,a.getArgument(0))).toList());
        when(repo.findByBusinessKey(anyString())).thenAnswer(a->records.values().stream().filter(i->Objects.equals(i.businessKey,a.getArgument(0))).toList());
        when(repo.saveAndFlush(any(Invoice.class))).thenAnswer(a->{
            Invoice i=a.getArgument(0);
            if(i.id==null){i.id=nextId++;i.version=0L;}else i.version++;
            records.put(i.id,i);
            return i;
        });
    }

    private InvoiceData data(String number) {
        return new InvoiceData("Metro Office Supplies",number,LocalDate.of(2026,12,20),LocalDate.of(2027,1,20),"GBP",
            List.of(new InvoiceData.Line("Chairs",new BigDecimal("5"),new BigDecimal("100"),new BigDecimal("500"))),
            new BigDecimal("500"),new BigDecimal("100"),new BigDecimal("600"),List.of());
    }
    private MockMultipartFile file(String name,String body) {
        return new MockMultipartFile("file",name,"application/pdf",("%PDF-"+body).getBytes(java.nio.charset.StandardCharsets.US_ASCII));
    }
    private InvoiceService.View upload(String body,String number) throws Exception {
        when(ai.extract(any(byte[].class),eq("application/pdf"))).thenReturn(data(number));
        return service.upload(file(body+".pdf",body));
    }

    @Test void duplicateFileReusesExtractionAndBlocksApproval() throws Exception {
        var first=upload("original","INV-1042");
        var second=service.upload(file("copy.pdf","original"));
        assertEquals("READY",first.status());
        assertEquals("DUPLICATE",second.status());
        verify(ai,times(1)).extract(any(byte[].class),eq("application/pdf"));
        var e=assertThrows(ResponseStatusException.class,()->service.approve(second.id(),new InvoiceService.Approval(second.version(),true)));
        assertEquals(409,e.getStatusCode().value());
    }
    @Test void normalizedDuplicateCannotBeHiddenByEditingNumber() throws Exception {
        upload("original","INV-1042");
        var duplicate=upload("different-layout","inv 1042");
        assertEquals("DUPLICATE",duplicate.status());
        var edited=service.edit(duplicate.id(),new InvoiceService.Edit(duplicate.version(),data("new-number")));
        assertEquals("DUPLICATE",edited.status());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.approve(edited.id(),new InvoiceService.Approval(edited.version(),true))).getStatusCode().value());
    }
    @Test void needsHumanConfirmationAndApprovedRecordsAreImmutable() throws Exception {
        var record=upload("first","INV-101");
        assertEquals(400,assertThrows(ResponseStatusException.class,()->service.approve(record.id(),new InvoiceService.Approval(record.version(),false))).getStatusCode().value());
        var approved=service.approve(record.id(),new InvoiceService.Approval(record.version(),true));
        assertEquals("APPROVED",approved.status());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.edit(approved.id(),new InvoiceService.Edit(approved.version(),data("OTHER")))).getStatusCode().value());
    }
    @Test void retryUsesSameRecordAfterProviderFailure() throws Exception {
        when(ai.extract(any(byte[].class),eq("application/pdf"))).thenThrow(new AIExtractionService.ExtractionException("Gemini HTTP 503")).thenReturn(data("INV-101"));
        var failed=service.upload(file("test.pdf","document"));
        assertEquals("FAILED",failed.extractionState());
        assertNull(failed.data().total());
        var retried=service.retry(failed.id(),failed.version());
        assertEquals(failed.id(),retried.id());
        assertEquals("AI_EXTRACTED",retried.extractionState());
        assertEquals("READY",retried.status());
        assertEquals(1,records.size());
    }
    @Test void rejectsStaleEdits() throws Exception {
        var first=upload("original","INV-101");
        var latest=service.edit(first.id(),new InvoiceService.Edit(first.version(),data("INV-102")));
        assertNotEquals(first.version(),latest.version());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.edit(first.id(),new InvoiceService.Edit(first.version(),data("INV-103")))).getStatusCode().value());
    }
}
