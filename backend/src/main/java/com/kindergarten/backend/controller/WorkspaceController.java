package com.kindergarten.backend.controller;

import com.kindergarten.backend.dto.EnrollmentRecord;
import com.kindergarten.backend.dto.EnrollmentRecordRequest;
import com.kindergarten.backend.dto.ParentRecord;
import com.kindergarten.backend.dto.ParentRequest;
import com.kindergarten.backend.dto.BybitPaymentResponse;
import com.kindergarten.backend.service.WorkspaceService;
import com.kindergarten.backend.service.BybitPayService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/workspace")
public class WorkspaceController {
    private final WorkspaceService service;
    private final BybitPayService paymentService;

    public WorkspaceController(
            WorkspaceService service,
            BybitPayService paymentService) {
        this.service = service;
        this.paymentService = paymentService;
    }

    @org.springframework.beans.factory.annotation.Value("${app.bybit-pay.preview:true}")
    private boolean paymentPreview;

    @org.springframework.beans.factory.annotation.Autowired
    private com.kindergarten.backend.config.BybitPayProperties paymentConfig;

    @org.springframework.beans.factory.annotation.Autowired
    private com.kindergarten.backend.service.BybitPayClient bybitClient;

    @GetMapping("/bybit/connection-check")
    public java.util.Map<String, Object> checkBybitConnection() {
        return bybitClient.checkConnection();
    }

    @GetMapping("/payment-settings")
    public java.util.Map<String, Object> paymentSettings() {
        return java.util.Map.of("preview", paymentPreview, "amount", paymentConfig.amount(),
                "currency", paymentConfig.currency());
    }

    @GetMapping("/parents")
    public List<ParentRecord> parents() {
        return service.parents();
    }

    @PostMapping("/parents")
    public ResponseEntity<ParentRecord> createParent(@Valid @RequestBody ParentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createParent(request));
    }

    @PutMapping("/parents/{id}")
    public ParentRecord updateParent(@PathVariable int id, @Valid @RequestBody ParentRequest request) {
        return service.updateParent(id, request);
    }

    @DeleteMapping("/parents/{id}")
    public ResponseEntity<Void> deleteParent(@PathVariable int id) {
        service.deleteParent(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/enrollments")
    public List<EnrollmentRecord> enrollments(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo) {
        return service.enrollments(q, status, dateFrom, dateTo);
    }

    @PostMapping("/enrollments")
    public ResponseEntity<EnrollmentRecord> createEnrollment(@Valid @RequestBody EnrollmentRecordRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createEnrollment(request));
    }

    @PostMapping("/enrollments/{id}/payment")
    public BybitPaymentResponse startPayment(@PathVariable int id, jakarta.servlet.http.HttpServletRequest request,
            @RequestHeader(value = "X-Device-ID", defaultValue = "web") String device) {
        return paymentService.startPayment(id, device, java.util.Objects.toString(request.getHeader("User-Agent"), "unknown"), request.getRemoteAddr());
    }

    @GetMapping("/payments/{paymentId}")
    public BybitPaymentResponse paymentStatus(@PathVariable UUID paymentId) {
        return paymentService.refreshPayment(paymentId);
    }

    @PutMapping("/enrollments/{id}")
    public EnrollmentRecord updateEnrollment(
            @PathVariable int id, @Valid @RequestBody EnrollmentRecordRequest request) {
        return service.updateEnrollment(id, request);
    }

    @DeleteMapping("/enrollments/{id}")
    public ResponseEntity<Void> deleteEnrollment(@PathVariable int id) {
        service.deleteEnrollment(id);
        return ResponseEntity.noContent().build();
    }
}
