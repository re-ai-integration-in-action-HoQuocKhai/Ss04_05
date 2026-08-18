package com.example.etlworkflow.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "incident_reports")
public class IncidentReport {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String orderCode;
    private String licensePlate;
    private String incidentType;
    private String urgency;
    
    // Trạng thái thông báo cảnh báo: NOT_REQUIRED, PENDING, SUCCESS, FAILED
    @Column(nullable = false)
    private String notificationStatus;

    private LocalDateTime createdAt;

    public IncidentReport() {
        this.createdAt = LocalDateTime.now();
        this.notificationStatus = "NOT_REQUIRED"; // Mặc định
    }

    public Long getId() { return id; }
    
    public String getOrderCode() { return orderCode; }
    public void setOrderCode(String orderCode) { this.orderCode = orderCode; }

    public String getLicensePlate() { return licensePlate; }
    public void setLicensePlate(String licensePlate) { this.licensePlate = licensePlate; }

    public String getIncidentType() { return incidentType; }
    public void setIncidentType(String incidentType) { this.incidentType = incidentType; }

    public String getUrgency() { return urgency; }
    public void setUrgency(String urgency) { this.urgency = urgency; }

    public String getNotificationStatus() { return notificationStatus; }
    public void setNotificationStatus(String notificationStatus) { this.notificationStatus = notificationStatus; }
}
