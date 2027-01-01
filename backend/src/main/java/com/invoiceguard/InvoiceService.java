package com.invoiceguard;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.ObjectMapper;
import java.util.*;
import java.time.Instant;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
@Service
public class InvoiceService {
    private final InvoiceRepository repo; private final AIExtractionService ai; private final ValidationService validator; private final ObjectMapper json;
    public InvoiceService(InvoiceRepository repo,AIExtractionService ai,ValidationService validator,ObjectMapper json){this.repo=repo;this.ai=ai;this.validator=validator;this.json=json;}
    public record View(Long id,Long version,String filename,String mimeType,String status,String extractionState,InvoiceData data,InvoiceData originalData,List<ValidationService.Issue> issues,Instant createdAt,Instant updatedAt,Instant approvedAt){}
    public record Edit(Long version,InvoiceData data){}
    public record Approval(Long version,boolean confirmed){}
    public View upload(MultipartFile file) throws Exception {
        byte[] bytes=file.getBytes();
        String mime=detect(bytes);
        if(bytes.length>8*1024*1024) throw bad("Maximum size is 8 MB.");
        Invoice i=new Invoice();i.filename=Optional.ofNullable(file.getOriginalFilename()).orElse("invoice").replaceAll("[\\\\/\\p{Cntrl}]","_");
        if(i.filename.length()>200)i.filename=i.filename.substring(0,200);
        i.mimeType=mime;i.fileHash=hash(bytes);i.document=bytes;
        InvoiceData d;
        var previous=repo.findByFileHash(i.fileHash).stream().filter(x->"AI_EXTRACTED".equals(x.extractionState)).findFirst();
        if(previous.isPresent()){
            d=read(previous.get().extractedJson);i.extractionState="AI_EXTRACTED";
        }else d=extract(i);
        i.extractedJson=json.writeValueAsString(d);i.currentJson=i.extractedJson;i.businessKey=businessKey(d);
        return view(repo.saveAndFlush(i));
    }
    private InvoiceData extract(Invoice i){
        try{
            InvoiceData data=ai.extract(i.document,i.mimeType);
            i.extractionState="AI_EXTRACTED";
            return data;
        }catch(Exception e){
            if(e instanceof InterruptedException) Thread.currentThread().interrupt();
            String detail = e instanceof AIExtractionService.ExtractionException ? e.getMessage()
                : e instanceof java.net.http.HttpTimeoutException ? "AI request timed out."
                : e instanceof java.io.IOException ? "Could not communicate with AI provider."
                : "AI response could not be processed.";
            i.extractionState="FAILED";
            return new InvoiceData(null,null,null,null,null,List.of(),null,null,null,
                List.of(detail+" No values were guessed. Retry or enter verified values manually."));
        }
    }
    @Transactional public View retry(long id,Long version){
        Invoice i=find(id);ensureEditable(i,version);
        if(!"FAILED".equals(i.extractionState)||i.updatedAt!=null)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Retry is available only on failed, unedited extractions.");
        InvoiceData d=extract(i);
        i.currentJson=json.writeValueAsString(d);i.businessKey=businessKey(d);
        if("AI_EXTRACTED".equals(i.extractionState))i.extractedJson=i.currentJson;
        return view(repo.saveAndFlush(i));
    }
    @Transactional(readOnly=true) public List<View> list(){return repo.findAllByOrderByIdDesc().stream().map(this::view).toList();}
    @Transactional(readOnly=true) public View get(long id){return view(find(id));}
    @Transactional(readOnly=true) public Invoice document(long id){return find(id);}
    @Transactional public View edit(long id,Edit edit){
        Invoice i=find(id);ensureEditable(i,edit.version());
        if(edit.data()==null)throw bad("Invoice data required.");
        i.currentJson=json.writeValueAsString(edit.data());i.businessKey=businessKey(edit.data());i.updatedAt=Instant.now();
        return view(repo.saveAndFlush(i));
    }
    @Transactional public View approve(long id,Approval approval){
        Invoice i=find(id);ensureEditable(i,approval.version());
        if(!approval.confirmed())throw bad("Confirm that you checked the original invoice.");
        View current=view(i);
        if(!current.issues().isEmpty())throw new ResponseStatusException(HttpStatus.CONFLICT,"Resolve all validation issues before approval.");
        if(i.extractionState.equals("FAILED") && i.updatedAt==null)throw bad("Enter verified values first.");
        i.approvedAt=Instant.now();i.approvedBusinessKey=i.businessKey;i.approvedFileHash=i.fileHash;
        return view(repo.saveAndFlush(i));
    }
    private void ensureEditable(Invoice i,Long version){
        if(i.approvedAt!=null)throw new ResponseStatusException(HttpStatus.CONFLICT,"Approved invoices are immutable.");
        if(!Objects.equals(i.version,version))throw new ResponseStatusException(HttpStatus.CONFLICT,"Invoice changed. Refresh before editing.");
    }
    private View view(Invoice i){
        InvoiceData d=read(i.currentJson);
        List<ValidationService.Issue> issues=new ArrayList<>(validator.validate(d));
        if(i.approvedAt==null){
            Set<Long> duplicateIds=new LinkedHashSet<>();
            repo.findByFileHash(i.fileHash).stream().filter(x->earlier(i,x)).forEach(x->duplicateIds.add(x.id));
            // Do not allow an edit to hide an already-matching extracted invoice number.
            Set<String> keys=new LinkedHashSet<>();
            keys.add(i.businessKey);
            keys.add(businessKey(read(i.extractedJson)));
            for(String key:keys) if(key!=null)
                repo.findByBusinessKey(key).stream().filter(x->earlier(i,x)).forEach(x->duplicateIds.add(x.id));
            if(!duplicateIds.isEmpty())issues.add(new ValidationService.Issue("duplicate","Matches existing invoice(s) "+duplicateIds+". Approval blocked.","BLOCK"));
        }
        String status=i.approvedAt!=null?"APPROVED":issues.stream().anyMatch(x->x.severity().equals("BLOCK"))?"DUPLICATE":issues.isEmpty()?"READY":"NEEDS_REVIEW";
        return new View(i.id,i.version,i.filename,i.mimeType,status,i.extractionState,d,read(i.extractedJson),issues,i.createdAt,i.updatedAt,i.approvedAt);
    }
    private boolean earlier(Invoice i,Invoice x){return !Objects.equals(i.id,x.id)&&(x.id<i.id||x.approvedAt!=null);}
    private Invoice find(long id){return repo.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Invoice not found."));}
    private InvoiceData read(String value){return json.readValue(value,InvoiceData.class);}
    static String businessKey(InvoiceData d){
        String vendor=normalize(d.vendorName()),number=normalize(d.invoiceNumber());
        if(vendor.isEmpty()||number.isEmpty())return null;
        return hash((vendor+"|"+number).getBytes(StandardCharsets.UTF_8));
    }
    private static String normalize(String s){return s==null?"":Normalizer.normalize(s,Normalizer.Form.NFKC).toUpperCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]","");}
    static String hash(byte[] b){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));}catch(Exception e){throw new IllegalStateException(e);}}
    static String detect(byte[] b){
        if(b.length>=5&&new String(b,0,5,StandardCharsets.US_ASCII).equals("%PDF-"))return "application/pdf";
        if(b.length>=8&&(b[0]&255)==137&&b[1]==80&&b[2]==78&&b[3]==71&&b[4]==13&&b[5]==10&&b[6]==26&&b[7]==10)return "image/png";
        if(b.length>=3&&(b[0]&255)==255&&(b[1]&255)==216&&(b[2]&255)==255)return "image/jpeg";
        throw bad("Only PDF, PNG and JPEG documents are supported.");
    }
    private static ResponseStatusException bad(String s){return new ResponseStatusException(HttpStatus.BAD_REQUEST,s);}
}
