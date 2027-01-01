package com.invoiceguard;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import java.util.*;
@RestController
@RequestMapping("/api/invoices")
public class InvoiceController {
    private final InvoiceService service;
    private final DemoPolicy demo;
    public InvoiceController(InvoiceService service,DemoPolicy demo){this.service=service;this.demo=demo;}
    @PostMapping("/upload") public InvoiceService.View upload(@RequestParam("file") MultipartFile file)throws Exception{demo.checkUpload(file.getBytes());return service.upload(file);}
    @GetMapping public List<InvoiceService.View> list(){return service.list();}
    @GetMapping("/{id}") public InvoiceService.View get(@PathVariable long id){return service.get(id);}
    @PutMapping("/{id}") public InvoiceService.View edit(@PathVariable long id,@RequestBody InvoiceService.Edit edit){return service.edit(id,edit);}
    @PostMapping("/{id}/retry-extraction") public InvoiceService.View retry(@PathVariable long id,@RequestBody InvoiceService.Edit request){demo.checkAttempt();return service.retry(id,request.version());}
    @PostMapping("/{id}/approve") public InvoiceService.View approve(@PathVariable long id,@RequestBody InvoiceService.Approval approval){return service.approve(id,approval);}
    @GetMapping("/{id}/document") public ResponseEntity<byte[]> document(@PathVariable long id){
        Invoice i=service.document(id);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(i.mimeType)).header("X-Content-Type-Options","nosniff").header("Cache-Control","no-store").body(i.document);
    }
    @ExceptionHandler(ResponseStatusException.class) public ResponseEntity<Map<String,String>> invalid(ResponseStatusException e){return ResponseEntity.status(e.getStatusCode()).body(Map.of("message",Objects.requireNonNullElse(e.getReason(),"Request failed.")));}
    @ExceptionHandler({DataIntegrityViolationException.class,ObjectOptimisticLockingFailureException.class}) public ResponseEntity<Map<String,String>> conflict(){return ResponseEntity.status(409).body(Map.of("message","Invoice changed or duplicate approval detected. Refresh and review."));}
}
