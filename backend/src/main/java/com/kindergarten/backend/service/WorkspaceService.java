package com.kindergarten.backend.service;

import com.kindergarten.backend.dto.EnrollmentRecord;
import com.kindergarten.backend.dto.EnrollmentRecordRequest;
import com.kindergarten.backend.dto.ParentRecord;
import com.kindergarten.backend.dto.ParentRequest;
import com.kindergarten.backend.error.ResourceNotFoundException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class WorkspaceService {
    private static final String SCHEMA = "public.";
    private final JdbcTemplate jdbc;

    public WorkspaceService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public List<ParentRecord> parents() {
        return jdbc.query("SELECT id, name, email, phone FROM " + SCHEMA + "parents ORDER BY id",
                (rs, row) -> new ParentRecord(rs.getInt("id"), rs.getString("name"),
                        rs.getString("email"), rs.getString("phone")));
    }

    @Transactional
    public ParentRecord createParent(ParentRequest request) {
        int id = jdbc.queryForObject("SELECT COALESCE(MAX(id), 0) + 1 FROM " + SCHEMA + "parents", Integer.class);
        jdbc.update("INSERT INTO " + SCHEMA + "parents (id, name, email, phone) VALUES (?, ?, ?, ?)",
                id, request.name().trim(), request.email().trim().toLowerCase(), request.phone().trim());
        return new ParentRecord(id, request.name().trim(), request.email().trim().toLowerCase(), request.phone().trim());
    }

    @Transactional
    public ParentRecord updateParent(int id, ParentRequest request) {
        int changed = jdbc.update("UPDATE " + SCHEMA + "parents SET name = ?, email = ?, phone = ? WHERE id = ?",
                request.name().trim(), request.email().trim().toLowerCase(), request.phone().trim(), id);
        if (changed == 0) throw new ResourceNotFoundException("Родитель не найден");
        return new ParentRecord(id, request.name().trim(), request.email().trim().toLowerCase(), request.phone().trim());
    }

    @Transactional
    public void deleteParent(int id) {
        Integer linkedEnrollments = jdbc.queryForObject(
                "SELECT COUNT(*) FROM " + SCHEMA + "enrollments WHERE parent_id = ?", Integer.class, id);
        if (linkedEnrollments != null && linkedEnrollments > 0) {
            throw new IllegalArgumentException("Нельзя удалить родителя, пока с ним связаны заявления");
        }
        int changed = jdbc.update("DELETE FROM " + SCHEMA + "parents WHERE id = ?", id);
        if (changed == 0) throw new ResourceNotFoundException("Родитель не найден");
    }

    @Transactional(readOnly = true)
    public List<EnrollmentRecord> enrollments(String search, String status, LocalDate dateFrom, LocalDate dateTo) {
        StringBuilder sql = new StringBuilder(
                """
                SELECT e.id, e.child_name, e.parent_id, e.created_at, e.status,
                       p.status AS payment_status,
                       p.amount AS payment_amount
                FROM public.enrollments e
                LEFT JOIN public.enrollment_payments p ON p.enrollment_id = e.id
                WHERE 1=1
                """);
        List<Object> args = new ArrayList<>();
        if (search != null && !search.isBlank()) {
            sql.append(" AND (LOWER(e.child_name) LIKE ? OR CAST(e.parent_id AS VARCHAR) = ? OR CAST(e.created_at AS VARCHAR) = ? OR LOWER(e.status) LIKE ?)");
            String pattern = "%" + search.trim().toLowerCase() + "%";
            args.add(pattern);
            args.add(search.trim());
            args.add(search.trim());
            args.add(pattern);
        }
        if (status != null && !status.isBlank()) {
            sql.append(" AND e.status = ?");
            args.add(status);
        }
        if (dateFrom != null) {
            sql.append(" AND e.created_at >= ?");
            args.add(Date.valueOf(dateFrom));
        }
        if (dateTo != null) {
            sql.append(" AND e.created_at <= ?");
            args.add(Date.valueOf(dateTo));
        }
        sql.append(" ORDER BY e.id");
        return jdbc.query(sql.toString(), (rs, row) -> new EnrollmentRecord(
                rs.getInt("id"), rs.getString("child_name"), rs.getInt("parent_id"),
                rs.getDate("created_at").toLocalDate(), rs.getString("status"),
                rs.getString("payment_status"), rs.getBigDecimal("payment_amount")), args.toArray());
    }

    @Transactional
    public EnrollmentRecord createEnrollment(EnrollmentRecordRequest request) {
        int id = jdbc.queryForObject("SELECT COALESCE(MAX(id), 0) + 1 FROM " + SCHEMA + "enrollments", Integer.class);
        jdbc.update("INSERT INTO " + SCHEMA
                        + "enrollments (id, child_name, parent_id, created_at, status) VALUES (?, ?, ?, ?, ?)",
                id, request.childName().trim(), request.parentId(), Date.valueOf(request.createdAt()), request.status());
        return new EnrollmentRecord(id, request.childName().trim(), request.parentId(),
                request.createdAt(), request.status(), null, null);
    }

    @Transactional
    public EnrollmentRecord updateEnrollment(int id, EnrollmentRecordRequest request) {
        int changed = jdbc.update("UPDATE " + SCHEMA
                        + "enrollments SET child_name = ?, parent_id = ?, created_at = ?, status = ? WHERE id = ?",
                request.childName().trim(), request.parentId(), Date.valueOf(request.createdAt()), request.status(), id);
        if (changed == 0) throw new ResourceNotFoundException("Заявление не найдено");
        return new EnrollmentRecord(id, request.childName().trim(), request.parentId(),
                request.createdAt(), request.status(), null, null);
    }

    @Transactional
    public void deleteEnrollment(int id) {
        Integer blockingPayments = jdbc.queryForObject(
                """
                SELECT
                    (SELECT COUNT(*) FROM public.enrollment_payments
                     WHERE enrollment_id = ? AND status <> 'canceled')
                    +
                    (SELECT COUNT(*) FROM public.demo_enrollment_payments
                     WHERE enrollment_id = ? AND status <> 'canceled')
                """,
                Integer.class, id, id);
        if (blockingPayments != null && blockingPayments > 0) {
            throw new IllegalArgumentException("Нельзя удалить заявление с активным или завершённым платежом");
        }
        jdbc.update("DELETE FROM public.demo_enrollment_payments WHERE enrollment_id = ?", id);
        jdbc.update("DELETE FROM public.enrollment_payments WHERE enrollment_id = ?", id);
        int changed = jdbc.update("DELETE FROM " + SCHEMA + "enrollments WHERE id = ?", id);
        if (changed == 0) throw new ResourceNotFoundException("Заявление не найдено");
    }
}
