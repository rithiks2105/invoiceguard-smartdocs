package com.invoiceguard;
import jakarta.persistence.*;
import java.time.Instant;
@Entity
@Table(name="invoices",indexes={@Index(name="idx_file_hash",columnList="fileHash"),@Index(name="idx_business_key",columnList="businessKey")})
public class Invoice {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @Version public Long version;
    @Column(nullable=false) public String filename;
    @Column(nullable=false) public String mimeType;
    @Column(nullable=false,length=64) public String fileHash;
    @Column(length=64) public String businessKey;
    @Column(unique=true,length=64) public String approvedBusinessKey;
    @Column(unique=true,length=64) public String approvedFileHash;
    @Lob @Column(columnDefinition="LONGBLOB",nullable=false) public byte[] document;
    @Lob @Column(columnDefinition="LONGTEXT",nullable=false) public String extractedJson;
    @Lob @Column(columnDefinition="LONGTEXT",nullable=false) public String currentJson;
    @Column(nullable=false) public String extractionState;
    @Column(nullable=false) public Instant createdAt=Instant.now();
    public Instant updatedAt;
    public Instant approvedAt;
}
