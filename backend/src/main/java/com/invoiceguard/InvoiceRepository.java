package com.invoiceguard;
import java.util.*;
import org.springframework.data.jpa.repository.*;
public interface InvoiceRepository extends JpaRepository<Invoice,Long> {
    List<Invoice> findAllByOrderByIdDesc();
    List<Invoice> findByFileHash(String hash);
    List<Invoice> findByBusinessKey(String key);
}
