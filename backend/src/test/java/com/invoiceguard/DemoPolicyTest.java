package com.invoiceguard;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.server.ResponseStatusException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;

class DemoPolicyTest {
    private static final String PASSWORD = "sample-test-password-not-a-secret";
    @Test void hostedModeRequiresPassword() {
        assertThrows(IllegalStateException.class, () -> new DemoPolicy(true,""));
    }
    @Test void blocksUnauthenticatedRequests() throws Exception {
        var request = new MockHttpServletRequest("GET","/api/invoices");
        var response = new MockHttpServletResponse();
        new DemoPolicy(true,PASSWORD).doFilter(request,response,(r,s)->fail("Unauthenticated request passed"));
        assertEquals(401,response.getStatus());
        assertNotNull(response.getHeader("WWW-Authenticate"));
    }
    @Test void authenticatesReviewer() throws Exception {
        var request = new MockHttpServletRequest("GET","/api/invoices");
        request.addHeader("Authorization","Basic "+Base64.getEncoder().encodeToString(("reviewer:"+PASSWORD).getBytes(StandardCharsets.UTF_8)));
        var response = new MockHttpServletResponse();
        new DemoPolicy(true,PASSWORD).doFilter(request,response,(r,s)->s.getWriter().write("allowed"));
        assertEquals("allowed",response.getContentAsString());
    }
    @Test void fixtureAndRequestBudget() throws Exception {
        var policy = new DemoPolicy(true,PASSWORD);
        assertThrows(ResponseStatusException.class,()->policy.checkUpload("unapproved document".getBytes(StandardCharsets.UTF_8)));
        // In the Docker build, sample files are copied into the resources directory.
        Path fixture = Path.of("../sample-invoices/01-clean.pdf");
        if (!Files.exists(fixture)) fixture = Path.of("src/main/resources/static/samples/01-clean.pdf");
        assertDoesNotThrow(()->policy.checkAttempt());
        policy.checkUpload(Files.readAllBytes(fixture));
        for(int i=0;i<38;i++) policy.checkAttempt();
        assertEquals(429,assertThrows(ResponseStatusException.class,policy::checkAttempt).getStatusCode().value());
    }
    @Test void everyBundledInvoiceIsAllowed() throws Exception {
        var policy = new DemoPolicy(true,PASSWORD);
        Path directory = Path.of("../sample-invoices");
        if (!Files.isDirectory(directory)) directory = Path.of("src/main/resources/static/samples");
        // Explicitly check each fixture, including the differently formatted duplicate.
        String[] names = {
            "01-clean.pdf", "02-exact-duplicate.pdf", "03-duplicate-reformatted.pdf",
            "04-total-mismatch.pdf", "05-missing-number.pdf", "06-date-conflict.pdf",
            "07-multipage.pdf", "08-low-resolution-scan.jpg"
        };
        for (String name : names) {
            byte[] bytes = Files.readAllBytes(directory.resolve(name));
            assertDoesNotThrow(() -> policy.checkUpload(bytes), name);
        }
    }
    @Test void localModeIsUnchanged() {
        var policy = new DemoPolicy(false,"");
        assertDoesNotThrow(()->policy.checkUpload("another document".getBytes(StandardCharsets.UTF_8)));
    }
}
