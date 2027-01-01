package com.invoiceguard;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

/** Defense in depth for the hosted, synthetic-only prototype. Not production authentication. */
@Component
public class DemoPolicy extends OncePerRequestFilter {
    private static final Set<String> FIXTURES = Set.of(
        "6593c2b35fcbf7289475cd4e802e96bffd3af316a28cc5e818769fe2db9f57e9",
        "f28203bdadad95aa30244edfcbc0c6190d2221e485c1aaa92fc1c7106befc1f0",
        "320398cdc63b640b29be408a8f84ed7168196b3073fc34089ef6892c59138db9",
        "443ba033ba51d0a26d91c37cd6d4b241fb87e9e3c4ee041e849d8a69ebb445cc",
        "0614879f423a9cd45fd3fc7a166b0d8343cb40ed086294b7a143c0b3823bc38e",
        "c5f97f2fae2718432d7cf18680dfde138f550dbfbf62bda43461f9265db4fd9a",
        "318ab37f4b3e85429072f400870058506b6dfccc08fe5518928275237a14e559"
    );
    private final boolean enabled;
    private final byte[] expected;
    private final AtomicInteger attempts = new AtomicInteger();

    public DemoPolicy(@Value("${invoiceguard.demo.enabled:false}") boolean enabled,
                      @Value("${invoiceguard.demo.password:}") String password) {
        this.enabled = enabled;
        if (enabled && password.length() < 16)
            throw new IllegalStateException("Hosted demo requires DEMO_ACCESS_PASSWORD (at least 16 characters).");
        expected = ("reviewer:" + password).getBytes(StandardCharsets.UTF_8);
    }

    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                            FilterChain chain) throws ServletException, IOException {
        if (!enabled || (request.getRequestURI().equals("/health") && request.getMethod().equals("GET"))) {
            chain.doFilter(request,response); return;
        }
        String auth = request.getHeader("Authorization");
        boolean valid = false;
        if (auth != null && auth.startsWith("Basic ")) {
            try { valid = MessageDigest.isEqual(expected, Base64.getDecoder().decode(auth.substring(6))); }
            catch (IllegalArgumentException ignored) {}
        }
        if (!valid) {
            response.setHeader("WWW-Authenticate", "Basic realm=\"InvoiceGuard synthetic demo\"");
            response.setStatus(401); return;
        }
        response.setHeader("Cache-Control","no-store");
        // Reject cross-origin browser mutations; this shared demo uses only its same-origin UI.
        String origin = request.getHeader("Origin");
        if (!Set.of("GET","HEAD","OPTIONS").contains(request.getMethod())
                && origin != null && !origin.equals("https://" + request.getServerName())
                && !origin.equals("http://" + request.getServerName() + ":" + request.getServerPort())) {
            response.sendError(403,"Cross-origin mutation rejected."); return;
        }
        chain.doFilter(request,response);
    }

    public void checkUpload(byte[] bytes) {
        if (enabled && !FIXTURES.contains(InvoiceService.hash(bytes)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Hosted demo accepts only the supplied synthetic sample files.");
        checkAttempt();
    }

    public void checkAttempt() {
        if (enabled && attempts.incrementAndGet() > 40)
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Demo request budget reached for this server session.");
    }
}
