package com.example.POC.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "report")
public class Report {

    @Id
    @Column(name = "report_id")
    private Long reportId;                 // assigned ID 1..10000

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "report_status", length = 32)
    private String reportStatus;

    @Column(name = "agri_status", length = 32)
    private String agriStatus;

    @Column(name = "mfi_status", length = 32)
    private String mfiStatus;

    @Column(name = "commercial_status", length = 32)
    private String commercialStatus;

    public Report() {}
    public Report(Long reportId, Long userId, String reportStatus, String agriStatus, String mfiStatus, String commercialStatus) {
        this.reportId = reportId;
        this.userId = userId;
        this.reportStatus = reportStatus;
        this.agriStatus = agriStatus;
        this.mfiStatus = mfiStatus;
        this.commercialStatus = commercialStatus;
    }

    public Long getReportId() { return reportId; }
    public void setReportId(Long reportId) { this.reportId = reportId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getReportStatus() { return reportStatus; }
    public void setReportStatus(String reportStatus) { this.reportStatus = reportStatus; }
    public String getAgriStatus() { return agriStatus; }
    public void setAgriStatus(String agriStatus) { this.agriStatus = agriStatus; }
    public String getMfiStatus() { return mfiStatus; }
    public void setMfiStatus(String mfiStatus) { this.mfiStatus = mfiStatus; }
    public String getCommercialStatus() { return commercialStatus; }
    public void setCommercialStatus(String commercialStatus) { this.commercialStatus = commercialStatus; }
}
